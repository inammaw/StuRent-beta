import Foundation

struct CamBuzzError: LocalizedError {
    let message: String
    let status: Int

    init(_ message: String, status: Int = 0) {
        self.message = message
        self.status = status
    }

    var errorDescription: String? { message }
}

struct UploadFile {
    let data: Data
    let mime: String
    let name: String
}

/// Talks to the same CamBuzz services as the web and Android apps.
final class ApiClient {
    static let supabaseURL = "https://fflzxjtlrknrpyxndvfk.supabase.co"
    static let supabaseKey = "sb_publishable_2xClmLuSsQXLnMAqLeeZSw_ywQcb-5i"
    static let apiBase = "https://sturent-beta.vercel.app"
    static let authRedirect = "com.cambuzz.app://auth-callback"

    private let defaults = UserDefaults.standard
    private let keychain = KeychainStore()
    private let session: URLSession
    private let cacheURL: URL
    private let cacheOwnerURL: URL

    private(set) var accessToken: String?
    private(set) var refreshToken: String?
    private(set) var userId: String?
    private(set) var email: String?
    private var expiresAt: Int64 = 0

    var signedIn: Bool { accessToken != nil }

    init() {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 45
        config.timeoutIntervalForResource = 120
        session = URLSession(configuration: config)

        let caches = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first
            ?? URL(fileURLWithPath: NSTemporaryDirectory())
        cacheURL = caches.appendingPathComponent("campus_state.json")
        cacheOwnerURL = caches.appendingPathComponent("campus_state_user")

        accessToken = takeSecret("access_token", old: "cambuzz_access_token")
        refreshToken = takeSecret("refresh_token", old: "cambuzz_refresh_token")
        userId = defaults.string(forKey: "cambuzz_user_id")
        email = defaults.string(forKey: "cambuzz_email")
        expiresAt = Int64(defaults.double(forKey: "cambuzz_expires_at"))
    }

    /// Reads a secret from the Keychain, moving it out of preferences on the first launch after
    /// this change so no plaintext copy is left behind.
    private func takeSecret(_ key: String, old: String) -> String? {
        if let stored = keychain.read(key) { return stored }
        guard let legacy = defaults.string(forKey: old), !legacy.isEmpty else { return nil }
        keychain.write(key, legacy)
        defaults.removeObject(forKey: old)
        return legacy
    }

    // MARK: - Session storage

    private func saveSession(_ o: JSON) throws {
        guard let token = o.str("access_token") else {
            throw CamBuzzError("Sign in did not return a session. Please try again.")
        }
        accessToken = token
        if let rt = o.str("refresh_token") { refreshToken = rt }
        if let user = o.obj("user") {
            if let id = user.str("id") { userId = id }
            if let mail = user.str("email") { email = mail }
        }
        let expiresIn = o.lng("expires_in") > 0 ? o.lng("expires_in") : 3600
        expiresAt = CBDate.nowMs() + expiresIn * 1000
        keychain.write("access_token", accessToken)
        keychain.write("refresh_token", refreshToken)
        defaults.set(userId, forKey: "cambuzz_user_id")
        defaults.set(email, forKey: "cambuzz_email")
        defaults.set(Double(expiresAt), forKey: "cambuzz_expires_at")
    }

    func clearSession() {
        accessToken = nil
        refreshToken = nil
        userId = nil
        email = nil
        expiresAt = 0
        keychain.clear()
        for key in ["cambuzz_user_id", "cambuzz_email", "cambuzz_expires_at",
                    "cambuzz_access_token", "cambuzz_refresh_token", "cambuzz_google_verifier"] {
            defaults.removeObject(forKey: key)
        }
        clearCachedState()
    }

    func saveGoogleVerifier(_ v: String) { keychain.write("google_verifier", v) }
    func googleVerifier() -> String? { keychain.read("google_verifier") }
    func clearGoogleVerifier() { keychain.delete("google_verifier") }

    // MARK: - Saved campus data

    private func saveCachedState(_ raw: Data) {
        try? raw.write(to: cacheURL)
        try? (userId ?? "").write(to: cacheOwnerURL, atomically: true, encoding: .utf8)
    }

    func loadCachedState() -> AppState? {
        guard let raw = try? Data(contentsOf: cacheURL),
              let obj = (try? JSONSerialization.jsonObject(with: raw)) as? JSON else { return nil }
        if let owner = try? String(contentsOf: cacheOwnerURL, encoding: .utf8), !owner.isEmpty, owner != (userId ?? "") {
            return nil
        }
        let state = parseState(obj)
        if state.enroll || state.me.isEmpty { return nil }
        return state
    }

    private func clearCachedState() {
        try? FileManager.default.removeItem(at: cacheURL)
        try? FileManager.default.removeItem(at: cacheOwnerURL)
    }

    // MARK: - Request plumbing

    private func errorText(_ status: Int, _ body: String) -> String {
        let obj = (try? JSONSerialization.jsonObject(with: Data(body.utf8))) as? JSON
        let text = obj?.str("error_description") ?? obj?.str("msg") ?? obj?.str("message") ?? obj?.str("error") ?? ""
        if text.isEmpty {
            return "The campus service did not respond. Please check your connection. (\(status))"
        }
        let lower = text.lowercased()
        if lower.contains("over_email_send_rate_limit") || status == 429 {
            return "Too many requests. Please wait before trying again."
        }
        if lower.contains("invalid_credentials") || lower.contains("invalid login credentials") || lower.contains("invalid credentials") {
            return "Email or password is incorrect."
        }
        if lower.contains("email not confirmed") { return "Verify your email with the code we sent you." }
        if lower.contains("otp_expired") { return "Invalid or expired code. Enter the latest code or request another." }
        if lower.contains("user not found") { return "Could not send a code. Check your email address or create an account." }
        if lower.contains("already registered") || lower.contains("already been registered") {
            return "This email already has an account. Sign in instead."
        }
        if lower.contains("password should be") { return "Choose a password with at least 12 characters." }
        if lower.contains("pkce") || lower.contains("invalid_grant") || lower.contains("code challenge") {
            return "Google sign-in expired or was interrupted. Please try again."
        }
        if lower.contains("provider is not enabled") || lower.contains("unsupported provider") {
            return "Google sign-in is not enabled for this project. Use email instead."
        }
        if status == 413 { return "Choose an image smaller than 8 MB." }
        return text
    }

    private func makeRequest(_ url: String, method: String = "GET", headers: [String: String] = [:], body: Data? = nil) -> URLRequest {
        var req = URLRequest(url: URL(string: url)!)
        req.httpMethod = method
        for (key, value) in headers { req.setValue(value, forHTTPHeaderField: key) }
        req.httpBody = body
        return req
    }

    private func exec(_ request: URLRequest) async throws -> Data {
        do {
            let (data, response) = try await session.data(for: request)
            let status = (response as? HTTPURLResponse)?.statusCode ?? 0
            if !(200...299).contains(status) {
                let body = String(data: data, encoding: .utf8) ?? ""
                throw CamBuzzError(errorText(status, body), status: status)
            }
            return data
        } catch let error as CamBuzzError {
            throw error
        } catch is CancellationError {
            throw CancellationError()
        } catch {
            if (error as? URLError)?.code == .cancelled { throw CancellationError() }
            throw CamBuzzError("Could not reach CamBuzz. Check your connection and try again.")
        }
    }

    private func jsonData(_ obj: JSON) -> Data {
        (try? JSONSerialization.data(withJSONObject: obj)) ?? Data("{}".utf8)
    }

    private func parseJSON(_ data: Data) -> JSON {
        (try? JSONSerialization.jsonObject(with: data)) as? JSON ?? [:]
    }

    // MARK: - Supabase Auth

    func signInPassword(email: String, password: String) async throws {
        let req = makeRequest(
            "\(Self.supabaseURL)/auth/v1/token?grant_type=password",
            method: "POST",
            headers: ["apikey": Self.supabaseKey, "Content-Type": "application/json; charset=utf-8"],
            body: jsonData(["email": email, "password": password])
        )
        try saveSession(parseJSON(try await exec(req)))
    }

    /// Returns true when a session is created right away, false when an email code is required.
    func signUp(email: String, password: String) async throws -> Bool {
        let req = makeRequest(
            "\(Self.supabaseURL)/auth/v1/signup",
            method: "POST",
            headers: ["apikey": Self.supabaseKey, "Content-Type": "application/json; charset=utf-8"],
            body: jsonData(["email": email, "password": password])
        )
        let res = parseJSON(try await exec(req))
        if res.str("access_token") != nil {
            try saveSession(res)
            return true
        }
        return false
    }

    func sendOtp(email: String) async throws {
        let req = makeRequest(
            "\(Self.supabaseURL)/auth/v1/otp",
            method: "POST",
            headers: ["apikey": Self.supabaseKey, "Content-Type": "application/json; charset=utf-8"],
            body: jsonData(["email": email, "create_user": false])
        )
        _ = try await exec(req)
    }

    func resendSignup(email: String) async throws {
        let req = makeRequest(
            "\(Self.supabaseURL)/auth/v1/resend",
            method: "POST",
            headers: ["apikey": Self.supabaseKey, "Content-Type": "application/json; charset=utf-8"],
            body: jsonData(["type": "signup", "email": email])
        )
        _ = try await exec(req)
    }

    func googleProviderEnabled() async throws -> Bool {
        let req = makeRequest(
            "\(Self.supabaseURL)/auth/v1/settings",
            headers: ["apikey": Self.supabaseKey]
        )
        let res = parseJSON(try await exec(req))
        return res.obj("external")?.bool("google") == true
    }

    func exchangePkce(code: String, verifier: String) async throws {
        let req = makeRequest(
            "\(Self.supabaseURL)/auth/v1/token?grant_type=pkce",
            method: "POST",
            headers: ["apikey": Self.supabaseKey, "Content-Type": "application/json; charset=utf-8"],
            body: jsonData(["auth_code": code, "code_verifier": verifier])
        )
        try saveSession(parseJSON(try await exec(req)))
    }

    func fetchUser() async throws {
        try await refreshIfNeeded()
        let req = makeRequest(
            "\(Self.supabaseURL)/auth/v1/user",
            headers: ["apikey": Self.supabaseKey, "Authorization": "Bearer \(accessToken ?? "")"]
        )
        let res = parseJSON(try await exec(req))
        if let id = res.str("id") { userId = id }
        if let mail = res.str("email") { email = mail }
        defaults.set(userId, forKey: "cambuzz_user_id")
        defaults.set(email, forKey: "cambuzz_email")
    }

    func verifyOtp(email: String, token: String) async throws {
        let req = makeRequest(
            "\(Self.supabaseURL)/auth/v1/verify",
            method: "POST",
            headers: ["apikey": Self.supabaseKey, "Content-Type": "application/json; charset=utf-8"],
            body: jsonData(["type": "email", "email": email, "token": token])
        )
        let res = parseJSON(try await exec(req))
        if res.str("access_token") == nil {
            throw CamBuzzError("Invalid or expired code. Enter the latest code or request another.")
        }
        try saveSession(res)
    }

    func refreshIfNeeded() async throws {
        guard accessToken != nil else { throw CamBuzzError("Sign in again to continue.", status: 401) }
        if CBDate.nowMs() < expiresAt - 60_000 { return }
        guard let rt = refreshToken else { throw CamBuzzError("Sign in again to continue.", status: 401) }
        let req = makeRequest(
            "\(Self.supabaseURL)/auth/v1/token?grant_type=refresh_token",
            method: "POST",
            headers: ["apikey": Self.supabaseKey, "Content-Type": "application/json; charset=utf-8"],
            body: jsonData(["refresh_token": rt])
        )
        do {
            try saveSession(parseJSON(try await exec(req)))
        } catch {
            clearSession()
            throw CamBuzzError("Sign in again to continue.", status: 401)
        }
    }

    func signOut() async {
        if let token = accessToken {
            let req = makeRequest(
                "\(Self.supabaseURL)/auth/v1/logout",
                method: "POST",
                headers: ["apikey": Self.supabaseKey, "Authorization": "Bearer \(token)"]
            )
            _ = try? await exec(req)
        }
        clearSession()
    }

    func signOutOthers() async throws {
        try await refreshIfNeeded()
        let req = makeRequest(
            "\(Self.supabaseURL)/auth/v1/logout?scope=others",
            method: "POST",
            headers: ["apikey": Self.supabaseKey, "Authorization": "Bearer \(accessToken ?? "")"]
        )
        _ = try await exec(req)
    }

    func updatePassword(_ password: String) async throws {
        try await refreshIfNeeded()
        let req = makeRequest(
            "\(Self.supabaseURL)/auth/v1/user",
            method: "PUT",
            headers: ["apikey": Self.supabaseKey, "Authorization": "Bearer \(accessToken ?? "")", "Content-Type": "application/json; charset=utf-8"],
            body: jsonData(["password": password])
        )
        _ = try await exec(req)
    }

    func resetPassword(email: String) async throws {
        let req = makeRequest(
            "\(Self.supabaseURL)/auth/v1/recover",
            method: "POST",
            headers: ["apikey": Self.supabaseKey, "Content-Type": "application/json; charset=utf-8"],
            body: jsonData(["email": email])
        )
        _ = try await exec(req)
    }

    // MARK: - Supabase data

    func rpc(_ name: String, params: JSON = [:]) async throws -> String {
        try await refreshIfNeeded()
        let req = makeRequest(
            "\(Self.supabaseURL)/rest/v1/rpc/\(name)",
            method: "POST",
            headers: ["apikey": Self.supabaseKey, "Authorization": "Bearer \(accessToken ?? "")", "Content-Type": "application/json; charset=utf-8"],
            body: jsonData(params)
        )
        return String(data: try await exec(req), encoding: .utf8) ?? ""
    }

    func rest(_ table: String, method: String = "GET", query: String = "", body: JSON? = nil, prefer: String? = nil) async throws -> String {
        try await refreshIfNeeded()
        var url = "\(Self.supabaseURL)/rest/v1/\(table)"
        if !query.isEmpty { url += "?\(query)" }
        var headers = ["apikey": Self.supabaseKey, "Authorization": "Bearer \(accessToken ?? "")"]
        if let prefer { headers["Prefer"] = prefer }
        var data: Data? = nil
        switch method.uppercased() {
        case "POST", "PATCH":
            headers["Content-Type"] = "application/json; charset=utf-8"
            data = jsonData(body ?? [:])
        default:
            break
        }
        let req = makeRequest(url, method: method.uppercased(), headers: headers, body: data)
        return String(data: try await exec(req), encoding: .utf8) ?? ""
    }

    // MARK: - CamBuzz campus API

    func loadState(offset: Int = 0, parts: [String]? = nil, thread: String? = nil, depth: Int? = nil) async throws -> AppState {
        try await refreshIfNeeded()
        var query = "offset=\(offset)"
        if let parts, !parts.isEmpty {
            query += "&parts=\(parts.joined(separator: ","))"
        }
        if let thread, !thread.isEmpty {
            let encoded = thread.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? thread
            query += "&thread=\(encoded)&depth=\(depth ?? 1_000_000)"
        }
        let req = makeRequest(
            "\(Self.apiBase)/api/state?\(query)",
            headers: ["Authorization": "Bearer \(accessToken ?? "")", "apikey": Self.supabaseKey]
        )
        let data = try await exec(req)
        if offset == 0 && (thread ?? "").isEmpty { saveCachedState(data) }
        return parseState(parseJSON(data))
    }

    func loadAllState(thread: String? = nil, depth: Int? = nil) async throws -> AppState {
        let first = try await loadState(thread: thread, depth: depth)
        if first.enroll { return first }
        var pages = [first]
        var batch = first
        var offset = 200
        while batch.more && offset < 40_000 {
            let next = try await loadState(offset: offset, parts: batch.pending, thread: thread, depth: depth)
            if next.enroll || next.me != first.me {
                throw CamBuzzError("Your campus access changed. Please reload.")
            }
            pages.append(next)
            batch = next
            offset += 200
        }
        return mergePages(pages)
    }

    func apiGet(_ action: String) async throws -> JSON {
        try await refreshIfNeeded()
        let req = makeRequest(
            "\(Self.apiBase)/api/\(action)",
            headers: ["Authorization": "Bearer \(accessToken ?? "")", "apikey": Self.supabaseKey]
        )
        let data = try await exec(req)
        return parseJSON(data)
    }

    func apiPost(_ action: String, body: JSON) async throws -> JSON {
        try await refreshIfNeeded()
        let req = makeRequest(
            "\(Self.apiBase)/api/\(action)",
            method: "POST",
            headers: ["Authorization": "Bearer \(accessToken ?? "")", "apikey": Self.supabaseKey, "Content-Type": "application/json; charset=utf-8"],
            body: jsonData(body)
        )
        return parseJSON(try await exec(req))
    }

    func apiMultipart(_ action: String, fields: [String: String], files: [String: UploadFile] = [:]) async throws -> JSON {
        try await refreshIfNeeded()
        let boundary = "CamBuzzBoundary\(UUID().uuidString)"
        var body = Data()
        for (key, value) in fields {
            body.append("--\(boundary)\r\n".data(using: .utf8)!)
            body.append("Content-Disposition: form-data; name=\"\(key)\"\r\n\r\n".data(using: .utf8)!)
            body.append(value.data(using: .utf8)!)
            body.append("\r\n".data(using: .utf8)!)
        }
        for (key, file) in files {
            body.append("--\(boundary)\r\n".data(using: .utf8)!)
            body.append("Content-Disposition: form-data; name=\"\(key)\"; filename=\"\(file.name)\"\r\n".data(using: .utf8)!)
            body.append("Content-Type: \(file.mime)\r\n\r\n".data(using: .utf8)!)
            body.append(file.data)
            body.append("\r\n".data(using: .utf8)!)
        }
        body.append("--\(boundary)--\r\n".data(using: .utf8)!)
        let req = makeRequest(
            "\(Self.apiBase)/api/\(action)",
            method: "POST",
            headers: [
                "Authorization": "Bearer \(accessToken ?? "")",
                "apikey": Self.supabaseKey,
                "Content-Type": "multipart/form-data; boundary=\(boundary)",
            ],
            body: body
        )
        return parseJSON(try await exec(req))
    }

    func downloadDocument(path: String) async throws -> Data {
        try await refreshIfNeeded()
        let encoded = path.split(separator: "/").map { part -> String in
            String(part).addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? String(part)
        }.joined(separator: "/")
        let req = makeRequest(
            "\(Self.supabaseURL)/storage/v1/object/authenticated/campus-documents/\(encoded)",
            headers: ["apikey": Self.supabaseKey, "Authorization": "Bearer \(accessToken ?? "")"]
        )
        let data = try await exec(req)
        if data.count < 5 || String(data: data.prefix(5), encoding: .utf8) != "%PDF-" {
            throw CamBuzzError("PDF unavailable")
        }
        return data
    }
}
