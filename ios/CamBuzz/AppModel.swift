import Foundation
import SwiftUI
import UIKit
import AuthenticationServices
import CryptoKit
import Security

enum Route: Equatable {
    case tab(String)
    case post(String)
    case club(String)
    case profile(String)
    case chat(peer: String?, room: String?)
    case compose(kind: String, board: String, editing: String?)
    case settings
}

struct Reaction: Equatable {
    let message: String
    let student: String
    let emoji: String
}

struct PollVote: Equatable {
    let student: String
    let choice: String
}

/// Main app model. Same flow and actions as the Android app.
@MainActor
final class AppModel: ObservableObject {
    let api = ApiClient()

    // App-wide state
    @Published var phase: String
    @Published var state: AppState?
    @Published var admission: Admission?
    @Published var busy = false
    @Published var refreshing = false
    @Published var error: String?
    @Published var notice: String?
    @Published var feedback = ""
    @Published var syncWarning: String?
    @Published var pendingEmail = ""
    @Published var googleAvailable = true

    // Navigation
    @Published var route: Route = .tab("Hive")
    @Published var stack: [Route] = []

    // View preferences
    @Published var feedTab = "Latest"
    @Published var eventView = "Upcoming"
    @Published var marketMode: String
    @Published var marketSort = "Newest"
    @Published var theme: String
    @Published var pollVotes: [String: [PollVote]] = [:]
    @Published var reactions: [Reaction] = []
    @Published var activeThread: String?

    private var refreshTask: Task<Void, Never>?
    private var otpSignup = false
    private let presenter = WebAuthPresenter()

    init() {
        let defaults = UserDefaults.standard
        theme = defaults.string(forKey: "cambuzz_theme") ?? "System"
        marketMode = defaults.string(forKey: "cambuzz_market_mode") ?? "Buy"
        phase = api.signedIn ? "loading" : "welcome"
    }

    var colorScheme: ColorScheme? {
        switch theme {
        case "Dark": return .dark
        case "Light": return .light
        default: return nil
        }
    }

    func start() async {
        guard api.signedIn else {
            phase = "welcome"
            return
        }
        if let cached = api.loadCachedState() {
            state = cached
            phase = "main"
            startAutoRefresh()
        }
        await perform { try await self.doConnect() }
    }

    // MARK: - Helpers

    private func message(_ err: Error) -> String {
        if let e = err as? CamBuzzError { return e.message }
        return err.localizedDescription
    }

    func clearError() { error = nil }
    func clearNotice() { notice = nil }

    /// Runs an action with busy and error handling.
    func perform(_ block: @escaping () async throws -> Void) async {
        if busy { return }
        busy = true
        error = nil
        do {
            try await block()
        } catch is CancellationError {
            if phase == "loading" { phase = "welcome" }
        } catch {
            self.error = message(error)
            if phase == "loading" { phase = "welcome" }
        }
        busy = false
    }

    func launch(_ block: @escaping () async throws -> Void) {
        Task { await self.perform(block) }
    }

    func onForeground() {
        guard phase == "main", api.signedIn, !busy, !refreshing else { return }
        Task {
            if (try? await self.refresh(silent: true)) != nil { self.syncWarning = nil }
        }
    }

    // MARK: - Navigation

    func go(_ next: Route) {
        if route != next { stack.append(route) }
        route = next
        error = nil
        notice = nil
    }

    func tab(_ page: String) {
        stack = []
        route = .tab(page)
        error = nil
        notice = nil
    }

    @discardableResult
    func back() -> Bool {
        guard let previous = stack.popLast() else { return false }
        route = previous
        error = nil
        notice = nil
        return true
    }

    func openPost(_ post: Post) {
        if post.privateGroup {
            openChat(peer: nil, room: post.id)
        } else if post.kind == "Clubs" {
            go(.club(post.id))
        } else {
            go(.post(post.id))
        }
    }

    func openClub(_ post: Post) { go(.club(post.id)) }
    func openProfile(_ id: String) { go(.profile(id)) }

    func openChat(peer: String?, room: String? = nil) {
        activeThread = peer ?? room
        reactions = []
        if case .chat = route {
            route = .chat(peer: peer, room: room)
        } else {
            go(.chat(peer: peer, room: room))
        }
        if let peer { markRead(peer) }
    }

    func compose(_ kind: String, board: String = "", editing: String? = nil) {
        go(.compose(kind: kind, board: board, editing: editing))
    }

    // MARK: - Connection and sync

    private func doConnect() async throws {
        let fromCache = state != nil && phase == "main"
        if !fromCache { phase = "loading" }
        error = nil
        let claim: String
        do {
            claim = try await api.rpc("claim_admin")
        } catch let e as CamBuzzError {
            if fromCache && e.status != 401 {
                syncWarning = "Could not sync. Check your connection."
                return
            }
            state = nil
            phase = "welcome"
            if e.status == 401 { throw e }
            throw CamBuzzError("Unable to verify campus access. Please sign in again.")
        }
        var next = try await api.loadAllState()
        let trimmed = claim.trimmingCharacters(in: .whitespacesAndNewlines)
        let claimed = trimmed == "true" || (trimmed.contains("{") && trimmed.contains("true"))
        if claimed && !next.admin { next = try await api.loadAllState() }
        if next.enroll {
            admission = next.admission
            state = nil
            phase = "registration"
            refreshTask?.cancel()
        } else {
            admission = nil
            state = next
            phase = "main"
            if !fromCache {
                stack = []
                route = .tab("Hive")
            }
            startAutoRefresh()
        }
    }

    private func startAutoRefresh() {
        refreshTask?.cancel()
        refreshTask = Task { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 25_000_000_000)
                guard let self, !Task.isCancelled else { return }
                guard self.phase == "main", !self.busy, !self.refreshing, self.api.signedIn else { continue }
                do {
                    try await self.refresh(silent: true)
                    self.syncWarning = nil
                } catch {
                    if Task.isCancelled { return }
                    try? await Task.sleep(nanoseconds: 3_000_000_000)
                    guard self.phase == "main", !self.busy, self.api.signedIn else { continue }
                    do {
                        try await self.refresh(silent: true)
                        self.syncWarning = nil
                    } catch {
                        if !Task.isCancelled { self.syncWarning = "Could not sync. Check your connection." }
                    }
                }
            }
        }
    }

    func refresh(silent: Bool = false) async throws {
        if phase != "main" { return }
        if refreshing {
            if silent { return }
            var waited = 0
            while refreshing && waited < 10_000 {
                try await Task.sleep(nanoseconds: 100_000_000)
                waited += 100
            }
            if refreshing { return }
        }
        refreshing = true
        defer { refreshing = false }
        let next = try await api.loadAllState()
        if next.enroll {
            admission = next.admission
            state = nil
            phase = "registration"
        } else {
            if let old = state, next.me != old.me { tab("Hive") }
            state = next
            syncWarning = nil
        }
    }

    func manualRefresh() {
        Task { await perform { try await self.refresh() } }
    }

    func retryConnect() {
        Task { await perform { try await self.doConnect() } }
    }

    private func afterSave() async {
        let owner = state?.me
        do {
            try await refresh()
        } catch {
            if owner != nil && state?.me == owner {
                syncWarning = "Saved. Reconnecting to refresh your campus…"
                Task {
                    try? await Task.sleep(nanoseconds: 1_600_000_000)
                    _ = try? await self.refresh(silent: true)
                }
            }
        }
    }

    // MARK: - Authentication

    func signInPassword(_ email: String, _ password: String) async {
        await perform {
            if email.trimmingCharacters(in: .whitespaces).isEmpty || password.isEmpty {
                throw CamBuzzError("Enter your email and password.")
            }
            try await self.api.signInPassword(email: email.trimmingCharacters(in: .whitespaces), password: password)
            try await self.doConnect()
        }
    }

    /// Returns true when an email code is needed to finish the sign-up.
    func signUpAccount(_ email: String, _ password: String, _ confirm: String) async -> Bool {
        var needsCode = false
        await perform {
            if !email.contains("@") { throw CamBuzzError("Enter a valid email address.") }
            if password.count < 12 { throw CamBuzzError("Choose a password with at least 12 characters.") }
            if password != confirm { throw CamBuzzError("Passwords do not match. Please try again.") }
            let address = email.trimmingCharacters(in: .whitespaces)
            let hasSession = try await self.api.signUp(email: address, password: password)
            if hasSession {
                try await self.doConnect()
            } else {
                needsCode = true
                self.otpSignup = true
                self.pendingEmail = address
            }
        }
        return needsCode && error == nil
    }

    func requestLoginCode(_ email: String) async {
        await perform {
            if !email.contains("@") { throw CamBuzzError("Enter a valid email address.") }
            let address = email.trimmingCharacters(in: .whitespaces)
            try await self.api.sendOtp(email: address)
            self.otpSignup = false
            self.pendingEmail = address
        }
    }

    func resendEmailCode() async {
        await perform {
            guard !self.pendingEmail.isEmpty else { throw CamBuzzError("Enter your email address first.") }
            if self.otpSignup {
                try await self.api.resendSignup(email: self.pendingEmail)
            } else {
                try await self.api.sendOtp(email: self.pendingEmail)
            }
            self.feedback = "New code requested. Use the latest email."
        }
    }

    func verifyEmailCode(_ email: String, _ token: String) async {
        await perform {
            var address = email.trimmingCharacters(in: .whitespaces)
            if address.isEmpty { address = self.pendingEmail }
            if address.isEmpty { throw CamBuzzError("Enter your email address first.") }
            let code = token.trimmingCharacters(in: .whitespaces)
            if code.count < 6 { throw CamBuzzError("Enter the latest code from your email.") }
            do {
                try await self.api.verifyOtp(email: address, token: code)
            } catch let e as CamBuzzError {
                if e.status == 403 || e.status == 400 || e.message.lowercased().contains("expired") || e.message.lowercased().contains("invalid") {
                    throw CamBuzzError("Invalid or expired code. Enter the latest code or request another.")
                }
                throw e
            }
            self.pendingEmail = ""
            try await self.doConnect()
        }
    }

    func recoverPassword(_ email: String) async {
        await perform {
            if !email.contains("@") { throw CamBuzzError("Enter a valid email address.") }
            try await self.api.resetPassword(email: email.trimmingCharacters(in: .whitespaces))
            self.feedback = "Check your email for the password reset link."
        }
    }

    // MARK: - Google sign-in

    private func randomVerifier() -> String {
        var bytes = [UInt8](repeating: 0, count: 48)
        _ = SecRandomCopyBytes(kSecRandomDefault, bytes.count, &bytes)
        return Data(bytes).base64URLEncoded()
    }

    private func sha256Base64Url(_ input: String) -> String {
        let digest = SHA256.hash(data: Data(input.utf8))
        return Data(digest).base64URLEncoded()
    }

    func signInWithGoogle() async {
        error = nil
        let verifier = randomVerifier()
        api.saveGoogleVerifier(verifier)
        var comps = URLComponents(string: "\(ApiClient.supabaseURL)/auth/v1/authorize")!
        comps.queryItems = [
            URLQueryItem(name: "provider", value: "google"),
            URLQueryItem(name: "redirect_to", value: ApiClient.authRedirect),
            URLQueryItem(name: "code_challenge", value: sha256Base64Url(verifier)),
            URLQueryItem(name: "code_challenge_method", value: "s256"),
        ]
        guard let url = comps.url else { return }
        do {
            let callback = try await startWebAuth(url)
            await perform { try await self.completeGoogleRedirect(callback) }
        } catch let e as CamBuzzError {
            self.error = e.message
        } catch {
            self.error = "Google sign-in was cancelled. Please try again."
        }
    }

    private func startWebAuth(_ url: URL) async throws -> URL {
        try await withCheckedThrowingContinuation { continuation in
            let session = ASWebAuthenticationSession(url: url, callbackURLScheme: "com.cambuzz.app") { callback, err in
                if let callback {
                    continuation.resume(returning: callback)
                } else if let err = err as? ASWebAuthenticationSessionError, err.code == .canceledLogin {
                    continuation.resume(throwing: CamBuzzError("Google sign-in was cancelled. Please try again."))
                } else {
                    continuation.resume(throwing: CamBuzzError("Google sign-in could not be completed. Please try again or use email."))
                }
            }
            session.presentationContextProvider = presenter
            session.prefersEphemeralWebBrowserSession = false
            if !session.start() {
                continuation.resume(throwing: CamBuzzError("Google sign-in could not be started. Please try again."))
            }
        }
    }

    private func completeGoogleRedirect(_ url: URL) async throws {
        let comps = URLComponents(url: url, resolvingAgainstBaseURL: false)
        var params: [String: String] = [:]
        for item in comps?.queryItems ?? [] { params[item.name] = item.value ?? "" }
        if let fragment = comps?.fragment {
            for part in fragment.split(separator: "&") {
                let pieces = part.split(separator: "=", maxSplits: 1).map(String.init)
                if pieces.count == 2 {
                    params[pieces[0]] = pieces[1].removingPercentEncoding ?? pieces[1]
                }
            }
        }
        let errorCode = params["error"] ?? ""
        let errorDescription = params["error_description"] ?? ""
        if !errorCode.isEmpty || !errorDescription.isEmpty {
            api.clearGoogleVerifier()
            let detail = String((errorDescription.isEmpty ? errorCode : errorDescription).prefix(140))
            let lower = "\(errorCode) \(detail)".lowercased()
            if lower.contains("access_denied") || lower.contains("cancel") {
                throw CamBuzzError("Google sign-in was cancelled. Please try again.")
            }
            if lower.contains("redirect") {
                throw CamBuzzError("Google sign-in could not return to the app. Check the Supabase redirect URL com.cambuzz.app://auth-callback. (\(detail))")
            }
            throw CamBuzzError("Google sign-in could not be completed. Please try again or use email. (\(detail))")
        }
        // Only the PKCE exchange is accepted. A token arriving in this deep link has nothing
        // to validate it against, so any app that can open the URL scheme could install its
        // own session. The verifier this app generated for the sign-in it started is the only
        // thing that proves the callback belongs to us.
        let code = params["code"] ?? ""
        let verifier = api.googleVerifier() ?? ""
        if !code.isEmpty && !verifier.isEmpty {
            try await api.exchangePkce(code: code, verifier: verifier)
        } else {
            api.clearGoogleVerifier()
            throw CamBuzzError("Google sign-in could not be completed. Please try again or use email.")
        }
        api.clearGoogleVerifier()
        _ = try? await api.fetchUser()
        try await doConnect()
    }

    // MARK: - Sign out

    func logout() {
        refreshTask?.cancel()
        Task {
            await self.api.signOut()
            self.resetToWelcome()
        }
    }

    func logoutNow() {
        refreshTask?.cancel()
        Task {
            await self.api.signOut()
            self.resetToWelcome()
        }
    }

    private func resetToWelcome() {
        state = nil
        admission = nil
        reactions = []
        pendingEmail = ""
        stack = []
        route = .tab("Hive")
        activeThread = nil
        busy = false
        phase = "welcome"
    }

    // MARK: - Registration

    func requestCollege(_ fields: [String: String]) async -> Bool {
        var ok = false
        await perform {
            do {
                _ = try await self.api.rpc("request_college", params: stringMapToJson(fields))
            } catch let e as CamBuzzError {
                if e.message == "Try again later" || e.message.lowercased().contains("too many") {
                    throw CamBuzzError("Too many requests. Please try again later.")
                }
                throw CamBuzzError("Check your college details and official website, then try again.")
            }
            ok = true
        }
        return ok && error == nil
    }

    func submitApplication(_ fields: [String: String], image: UIImage?) async {
        await perform {
            guard let image else { throw CamBuzzError("Choose a student ID photo.") }
            let year = fields["year"] ?? ""
            let semester = fields["semester"] ?? ""
            guard let y = Int(year), let s = Int(semester), (1...4).contains(y), (1...8).contains(s), (s + 1) / 2 == y else {
                throw CamBuzzError("Choose a matching year and semester.")
            }
            guard let data = image.preparedJPEG(maxSide: 1100, budget: 800_000) else {
                throw CamBuzzError("Could not read the photo. Choose another.")
            }
            var uploadFields = fields
            if (uploadFields["invite"] ?? "").isEmpty { uploadFields.removeValue(forKey: "invite") }
            do {
                _ = try await self.api.apiMultipart(
                    "enroll",
                    fields: uploadFields,
                    files: ["image": UploadFile(data: data, mime: "image/jpeg", name: "student-id.jpg")]
                )
            } catch let e as CamBuzzError {
                if e.status == 409 && e.message.lowercased().contains("username") {
                    throw CamBuzzError("Username unavailable. Choose a different username.")
                }
                if e.message.lowercased().contains("college unavailable") {
                    throw CamBuzzError("This college is not accepting applications. Refresh the list and try again.")
                }
                if e.message.lowercased().contains("invalid invitation") {
                    throw CamBuzzError("This invite is invalid or expired. Remove it to continue.")
                }
                throw e
            }
            let current = self.admission
            self.admission = Admission(
                status: "pending",
                college: fields["college"],
                collegeName: current?.colleges.first { $0.id == fields["college"] }?.name ?? current?.collegeName,
                colleges: current?.colleges ?? []
            )
        }
    }

    func checkApplication() {
        Task { await self.perform { try await self.doConnect() } }
    }

    // MARK: - Marks

    func hasMark(_ postId: String, _ kind: String) -> Bool {
        guard let s = state else { return false }
        return s.marks.contains { $0.uid == s.me && $0.post == postId && $0.kind == kind }
    }

    func toggleMark(_ post: Post, _ kind: String) {
        Task {
            await self.perform {
                let has = self.hasMark(post.id, kind)
                let pending = kind == "join" && post.iv("access") == "Approval" && !has
                let active = !has && !(kind == "join" && self.hasMark(post.id, "pending"))
                _ = try await self.api.apiPost("mark", body: [
                    "kind": kind,
                    "post": post.id,
                    "active": active,
                    "pending": pending,
                ])
                await self.afterSave()
            }
        }
    }

    func joined(_ post: Post) -> Bool {
        post.owner == state?.me || hasMark(post.id, "join")
    }

    func leads(_ post: Post) -> Bool {
        guard let s = state else { return false }
        if post.owner == s.me { return true }
        return s.marks.contains { $0.uid == s.me && $0.post == post.id && $0.role == "leader" }
    }

    func clubMembers(_ post: Post) -> Int {
        1 + (state?.marks.filter { $0.post == post.id && $0.kind == "join" }.count ?? 0)
    }

    // MARK: - Posts

    /// Validates and sends a post. The form fields are the same as the Android compose screen.
    func publishPost(kind: String, fields: RawFields, images: [String: UIImage?], editing: Post?) async -> Bool {
        if busy { return false }
        busy = true
        error = nil
        defer { busy = false }
        do {
            var form = fields.values
            let title = (form["title"] ?? "").trimmingCharacters(in: .whitespaces)
            let body = (form["body"] ?? "").trimmingCharacters(in: .whitespaces)
            let tag = (form["tag"] ?? "").trimmingCharacters(in: .whitespaces)
            if title.isEmpty || body.isEmpty || tag.isEmpty { throw CamBuzzError("Complete the required fields.") }
            form["title"] = title
            form["body"] = body
            form["tag"] = tag
            form["kind"] = kind
            if let editing { form["edit"] = editing.id }

            if kind != "Hive" {
                let place = (form["place"] ?? "").trimmingCharacters(in: .whitespaces)
                if place.isEmpty { throw CamBuzzError("Complete the required fields.") }
                form["place"] = place
            }
            if kind == "Events" {
                guard let startDate = fields.startDate, startDate.timeIntervalSince1970 * 1000 > Double(CBDate.nowMs()) else {
                    throw CamBuzzError("Choose a future date.")
                }
                form["start"] = CBDate.iso(startDate)
                if let endDate = fields.endDate {
                    if endDate <= startDate { throw CamBuzzError("End must follow start.") }
                    form["end"] = CBDate.iso(endDate)
                }
                if form["status"] == "Cancelled" { form["cancelledAt"] = CBDate.isoNow() }
            }
            if kind == "Clubs" {
                if let meeting = fields.meetingDate {
                    form["meeting"] = CBDate.iso(meeting)
                }
            }

            let present = images.filter { $0.value != nil }
            let count = max(1, present.count)
            let budget = (4 * 1024 * 1024) / count
            var uploads: [String: UploadFile] = [:]
            for (key, image) in present {
                guard let image, let data = image.preparedJPEG(maxSide: 1440, budget: budget) else {
                    throw CamBuzzError("Could not read the selected photo. Choose another.")
                }
                uploads[key] = UploadFile(data: data, mime: "image/jpeg", name: "\(key).jpg")
            }
            _ = try await api.apiMultipart("post", fields: form, files: uploads)
            await afterSave()
            return true
        } catch {
            self.error = message(error)
            return false
        }
    }

    struct RawFields {
        var values: [String: String] = [:]
        var startDate: Date? = nil
        var endDate: Date? = nil
        var meetingDate: Date? = nil

        subscript(key: String) -> String? {
            get { values[key] }
            set { values[key] = newValue }
        }
    }

    func deletePost(_ post: Post) async -> Bool {
        var ok = false
        await perform {
            _ = try await self.api.apiPost("delete", body: ["post": post.id])
            await self.afterSave()
            ok = true
        }
        return ok && error == nil
    }

    // MARK: - Messages

    func sendMessage(body: String, peer: String?, room: String?, reply: String?, image: UIImage?) async -> Bool {
        if busy { return false }
        busy = true
        error = nil
        defer { busy = false }
        do {
            var upload: UploadFile? = nil
            if let image {
                guard let data = image.preparedJPEG(maxSide: 1440, budget: 3_500_000) else {
                    throw CamBuzzError("Could not read the photo. Choose another.")
                }
                upload = UploadFile(data: data, mime: "image/jpeg", name: "photo.jpg")
            }
            let trimmed = body.trimmingCharacters(in: .whitespacesAndNewlines)
            if trimmed.isEmpty && upload == nil { return false }
            let text = trimmed.isEmpty ? "Photo" : trimmed
            if text.count > 1400 { throw CamBuzzError("Please shorten your message.") }
            var fields: [String: String] = ["body": text]
            if let peer { fields["peer"] = peer }
            if let room { fields["post"] = room }
            if let reply, !reply.isEmpty { fields["reply"] = reply }
            _ = try await api.apiMultipart("message", fields: fields, files: upload != nil ? ["image": upload!] : [:])
            await afterSave()
            return true
        } catch {
            self.error = message(error)
            return false
        }
    }

    func markRead(_ peer: String) {
        guard let s = state else { return }
        let hasUnread = s.messages.contains { $0.sender == peer && $0.recipient == s.me && !$0.seen }
        guard hasUnread else { return }
        Task {
            _ = try? await self.api.apiPost("read", body: ["peer": peer])
            await self.afterSave()
        }
    }

    func deleteMessage(_ id: String) {
        Task {
            await self.perform {
                _ = try await self.api.rest("messages", method: "DELETE", query: "id=eq.\(id)")
                await self.afterSave()
            }
        }
    }

    func loadReactions(_ ids: [String]) {
        guard !ids.isEmpty else {
            reactions = []
            return
        }
        let list = ids.suffix(100).joined(separator: ",")
        Task {
            do {
                let raw = try await self.api.rest("chat_reactions", method: "GET", query: "select=student,emoji,message&message=in.(\(list))")
                let arr = (try? JSONSerialization.jsonObject(with: Data(raw.utf8))) as? [Any] ?? []
                var out: [Reaction] = []
                for item in arr {
                    guard let o = item as? JSON else { continue }
                    out.append(Reaction(message: o.raw("message"), student: o.raw("student"), emoji: o.raw("emoji")))
                }
                self.reactions = out
            } catch {
                self.reactions = []
            }
        }
    }

    func react(_ messageId: String, _ emoji: String) {
        Task {
            guard let me = self.state?.me else { return }
            let mine = self.reactions.first { $0.message == messageId && $0.student == me }
            let remove = mine != nil && mine?.emoji == emoji
            do {
                if remove {
                    _ = try await self.api.rest("chat_reactions", method: "DELETE", query: "message=eq.\(messageId)&student=eq.\(me)")
                } else if mine != nil {
                    _ = try await self.api.rest("chat_reactions", method: "PATCH", query: "message=eq.\(messageId)&student=eq.\(me)", body: ["emoji": emoji])
                } else {
                    _ = try await self.api.rest("chat_reactions", method: "POST", body: ["message": messageId, "emoji": emoji, "student": me], prefer: "return=minimal")
                }
                self.reactions = self.reactions.filter { $0.message != messageId || $0.student != me }
                if !remove { self.reactions.append(Reaction(message: messageId, student: me, emoji: emoji)) }
            } catch {
                self.error = self.message(error)
            }
        }
    }

    // MARK: - Marketplace and community actions

    func requestListing(_ post: Post, note: String) {
        Task {
            await self.perform {
                guard let current = self.state else { return }
                if post.owner == current.me { return }
                if current.requests.contains(where: { $0.postId == post.id && $0.requesterId == current.me && $0.status != "cancelled" }) { return }
                if note.count > 500 { throw CamBuzzError("Please shorten your note.") }
                if (post.iv("status") ?? "Available") != "Available" { throw CamBuzzError("Listing unavailable") }
                _ = try await self.api.rpc("trade", params: [
                    "listing": post.id,
                    "decision": "pending",
                    "note_text": note.trimmingCharacters(in: .whitespacesAndNewlines),
                ])
                await self.afterSave()
            }
        }
    }

    func decideRequest(postId: String, requestId: String, status: String) {
        Task {
            await self.perform {
                _ = try await self.api.rpc("trade", params: [
                    "listing": postId,
                    "decision": status,
                    "request_id": requestId,
                ])
                await self.afterSave()
            }
        }
    }

    func community(op: String, subject: String, target: String? = nil, score: Int? = nil) {
        Task {
            await self.perform {
                var params: JSON = ["op": op, "subject": subject]
                params["target"] = target ?? NSNull()
                params["score"] = score ?? NSNull()
                _ = try await self.api.rpc("community_action", params: params)
                await self.afterSave()
            }
        }
    }

    func ownActivity(_ kind: String, target: String? = nil, post: String? = nil) -> Activity? {
        guard let current = state else { return nil }
        return current.activity.first { $0.kind == kind && $0.actor == current.me && $0.target == target && $0.post == post }
    }

    func act(_ kind: String, target: String? = nil, post: String? = nil, body: String = "") {
        Task {
            await self.perform {
                guard self.state?.me != nil else { return }
                let old = (kind == "report" || kind == "comment") ? nil : self.ownActivity(kind, target: target, post: post)
                if let old {
                    _ = try await self.api.rest("activity", method: "DELETE", query: "id=eq.\(old.id)")
                } else {
                    var row: JSON = ["kind": kind, "body": body]
                    row["target"] = target ?? NSNull()
                    row["post"] = post ?? NSNull()
                    _ = try await self.api.rest("activity", method: "POST", body: row, prefer: "return=minimal")
                }
                if kind == "report" { self.notice = "Report submitted for review." }
                await self.afterSave()
            }
        }
    }

    func announce(clubId: String, headline: String, body: String) async -> Bool {
        if busy { return false }
        busy = true
        error = nil
        defer { busy = false }
        do {
            let h = headline.trimmingCharacters(in: .whitespaces)
            let b = body.trimmingCharacters(in: .whitespaces)
            if h.isEmpty || b.isEmpty { throw CamBuzzError("Enter a headline and a message.") }
            _ = try await api.apiMultipart("message", fields: ["post": clubId, "announcement": h, "body": b])
            await afterSave()
            return true
        } catch {
            self.error = message(error)
            return false
        }
    }

    /// Creates a private group room and returns its id.
    func createRoom(title: String) async -> String? {
        if busy { return nil }
        busy = true
        error = nil
        defer { busy = false }
        do {
            let raw = try await api.rpc("room_op", params: [
                "op": "Create",
                "room": NSNull(),
                "student": NSNull(),
                "title": title.trimmingCharacters(in: .whitespaces),
            ])
            await afterSave()
            let id = raw.trimmingCharacters(in: .whitespacesAndNewlines).trimmingCharacters(in: CharacterSet(charactersIn: "\""))
            return id.isEmpty ? nil : id
        } catch {
            self.error = message(error)
            return nil
        }
    }

    // MARK: - Polls

    func loadPoll(_ postId: String) {
        Task {
            if let list = try? await self.fetchPoll(postId) {
                self.pollVotes[postId] = list
            }
        }
    }

    private func fetchPoll(_ postId: String) async throws -> [PollVote] {
        let raw = try await api.rest("poll_choices", method: "GET", query: "select=student,choice&post=eq.\(postId)")
        let arr = (try? JSONSerialization.jsonObject(with: Data(raw.utf8))) as? [Any] ?? []
        return arr.compactMap { item in
            guard let o = item as? JSON else { return nil }
            return PollVote(student: o.raw("student"), choice: o.raw("choice"))
        }
    }

    func votePoll(_ postId: String, choice: String) {
        Task {
            await self.perform {
                guard let me = self.state?.me else { return }
                let votes = self.pollVotes[postId] ?? []
                if let own = votes.first(where: { $0.student == me }) {
                    if own.choice == choice {
                        _ = try await self.api.rest("poll_choices", method: "DELETE", query: "post=eq.\(postId)&student=eq.\(me)")
                    }
                } else {
                    _ = try await self.api.rest("poll_choices", method: "POST", body: ["post": postId, "choice": choice], prefer: "return=minimal")
                }
                self.pollVotes[postId] = try await self.fetchPoll(postId)
            }
        }
    }

    // MARK: - Settings and account

    func changePassword(_ password: String) async -> Bool {
        var ok = false
        await perform {
            if password.count < 12 { throw CamBuzzError("Choose a password with at least 12 characters.") }
            try await self.api.updatePassword(password)
            ok = true
        }
        return ok && error == nil
    }

    func signOutOtherDevices() {
        Task {
            await self.perform {
                try await self.api.signOutOthers()
                self.feedback = "Other sessions signed out. Existing tokens expire automatically."
            }
        }
    }

    func deleteAccount() async -> Bool {
        var ok = false
        await perform {
            _ = try await self.api.rpc("close_account", params: ["confirmation": "DELETE"])
            await self.api.signOut()
            self.resetToWelcome()
            ok = true
        }
        return ok
    }

    func setTheme(_ value: String) {
        theme = value
        UserDefaults.standard.set(value, forKey: "cambuzz_theme")
    }

    func setMarketMode(_ value: String) {
        marketMode = value
        UserDefaults.standard.set(value, forKey: "cambuzz_market_mode")
    }
}

/// Opens the system sign-in sheet over the app window.
@MainActor
final class WebAuthPresenter: NSObject, ASWebAuthenticationPresentationContextProviding {
    func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap { $0.windows }
            .first { $0.isKeyWindow } ?? ASPresentationAnchor()
    }
}

extension Data {
    func base64URLEncoded() -> String {
        base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }
}

extension UIImage {
    /// Resizes and compresses a photo to JPEG under the byte budget.
    func preparedJPEG(maxSide: CGFloat, budget: Int) -> Data? {
        let longest = max(size.width, size.height)
        let scale = longest > maxSide ? maxSide / longest : 1
        let target = CGSize(width: max(1, (size.width * scale).rounded()), height: max(1, (size.height * scale).rounded()))
        let format = UIGraphicsImageRendererFormat.default()
        format.scale = 1
        format.opaque = true
        let resized = UIGraphicsImageRenderer(size: target, format: format).image { _ in
            draw(in: CGRect(origin: .zero, size: target))
        }
        var quality: CGFloat = 0.86
        var data = resized.jpegData(compressionQuality: quality)
        while let d = data, d.count > budget, quality > 0.35 {
            quality -= 0.1
            data = resized.jpegData(compressionQuality: quality)
        }
        return data
    }
}
