import SwiftUI

private let portfolioFields = ["skills", "languages", "projects", "achievements", "certifications", "volunteering", "availability"]
private struct NetworkField {
    let key: String
    let label: String
}
// Domain allowlists mirror src/lib/profile.ts `networks`; a network with an
// empty list only needs to pass the generic HTTPS rules below.
private let networkDomains: [String: [String]] = [
    "instagram": ["instagram.com"],
    "twitter": ["x.com", "twitter.com"],
    "github": ["github.com"],
    "discord": ["discord.com", "discord.gg"],
    "linkedin": ["linkedin.com"],
    "portfolio": [],
]
private let networkFields: [NetworkField] = [
    NetworkField(key: "instagram", label: "Instagram"),
    NetworkField(key: "twitter", label: "X (Twitter)"),
    NetworkField(key: "github", label: "GitHub"),
    NetworkField(key: "discord", label: "Discord"),
    NetworkField(key: "linkedin", label: "LinkedIn"),
    NetworkField(key: "portfolio", label: "Portfolio"),
]

/// Same link rules as the web profile.ts and Android ProfileScreens.kt: accepts a
/// handle or a URL and returns only an HTTPS link on the network's allowed domains,
/// so a planted value in profiles.details can never open an arbitrary site.
private func profileUrl(_ key: String, _ value: String?) -> String? {
    var raw = value?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
    guard !raw.isEmpty, raw.count <= 256 else { return nil }
    guard !raw.contains(where: { $0.isWhitespace || $0 == "\\" }) else { return nil }
    let handleDomain: String?
    switch key {
    case "instagram": handleDomain = "instagram.com"
    case "twitter": handleDomain = "x.com"
    case "github": handleDomain = "github.com"
    default: handleDomain = nil
    }
    if let domain = handleDomain,
       raw.range(of: #"^@?[A-Za-z0-9_.-]+$"#, options: .regularExpression) != nil,
       (!raw.contains(".") || raw.hasPrefix("@")) {
        raw = domain + "/" + (raw.hasPrefix("@") ? String(raw.dropFirst()) : raw)
    }
    if raw.lowercased().hasPrefix("http://") { return nil }
    let candidate = raw.lowercased().hasPrefix("https://") ? raw : "https://" + raw
    guard candidate.count <= 256, let url = URL(string: candidate) else { return nil }
    guard url.scheme?.lowercased() == "https" else { return nil }
    var host = (url.host() ?? "").lowercased()
    if host.hasPrefix("www.") { host = String(host.dropFirst(4)) }
    guard !host.isEmpty, host.contains("."), url.user == nil, url.password == nil, url.port == nil else { return nil }
    let domains = networkDomains[key] ?? []
    if !domains.isEmpty && (!domains.contains(host) || url.path.isEmpty || url.path == "/") { return nil }
    return candidate
}

struct ProfileLink: Identifiable {
    let id: String
    let label: String
    let url: String
}

struct InfoTile: View {
    let icon: String
    let label: String
    let value: String
    var highlight: Bool = false

    var body: some View {
        VStack(alignment: .leading, spacing: 3) {
            Image(systemName: icon)
                .font(.system(size: 14))
                .foregroundStyle(highlight ? CB.inkFixed : CB.muted)
            Text(label).font(.cb(11, .semibold)).foregroundStyle(highlight ? CB.inkFixed.opacity(0.6) : CB.muted)
            Text(value).font(.cb(13, .bold)).foregroundStyle(highlight ? CB.inkFixed : CB.ink).lineLimit(2)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(12)
        .background(highlight ? CB.yellowSoft : CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    }
}

struct ProfileView: View {
    @EnvironmentObject var vm: AppModel
    let personId: String
    @State private var tab = "Posts"

    var body: some View {
        if let state = vm.state {
            if let person = state.person(personId) {
                content(state: state, person: person)
            } else {
                EmptyState(text: "This student is not available.").padding(16)
            }
        }
    }

    private func content(state: AppState, person: Person) -> some View {
        let own = personId == state.me
        let now = CBDate.nowMs()
        let posts = state.posts.filter { !$0.privateGroup }
        let tabs = ["Posts", "Listings", "Clubs"] + (own ? ["My events"] : [])
        let tabPosts: [Post]
        switch tab {
        case "My events":
            tabPosts = posts
                .filter { $0.kind == "Events" && $0.finishTime() > now && (vm.hasMark($0.id, "going") || $0.owner == personId) }
                .sorted { a, b in
                    let ca = a.eventStatus(now) == "Cancelled"
                    let cb = b.eventStatus(now) == "Cancelled"
                    if ca != cb { return !ca }
                    return a.start < b.start
                }
        case "Clubs":
            tabPosts = posts.filter { p in
                p.kind == "Clubs" && (p.owner == personId || state.marks.contains { $0.post == p.id && $0.kind == "join" && $0.uid == personId })
            }
        case "Listings":
            tabPosts = posts.filter { $0.owner == personId && $0.kind == "Market" }
        default:
            tabPosts = posts.filter { $0.owner == personId && ($0.kind == "Hive" || $0.kind == "Events") }
        }
        let interests = (person.details["interests"] ?? "").split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        let links: [ProfileLink] = networkFields.compactMap { entry in
            guard let url = profileUrl(entry.key, person.details[entry.key]) else { return nil }
            return ProfileLink(id: entry.key, label: entry.label, url: url)
        }

        return ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                // Banner and identity block
                VStack(spacing: -34) {
                    ZStack(alignment: .leading) {
                        LinearGradient(colors: [Color(hex: 0xFFE88A), CB.yellow], startPoint: .topLeading, endPoint: .bottomTrailing)
                        Text("🐝").font(.system(size: 74)).frame(maxWidth: .infinity, alignment: .trailing).padding(.trailing, 18)
                        HStack(spacing: 10) {
                            Image(systemName: "graduationcap.fill")
                                .font(.system(size: 17))
                                .foregroundStyle(CB.inkFixed)
                                .frame(width: 38, height: 38)
                                .background(Color.white.opacity(0.78), in: Circle())
                            VStack(alignment: .leading, spacing: 1) {
                                Text("CAMPUS")
                                    .font(.cb(11, .bold)).kerning(1.2).foregroundStyle(CB.inkFixed.opacity(0.55))
                                Text(state.hive).font(.cb(16, .heavy)).foregroundStyle(CB.inkFixed).lineLimit(1)
                            }
                        }
                        .padding(.leading, 16)
                    }
                    .frame(height: 150)
                    .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))

                    HStack(alignment: .bottom, spacing: 12) {
                        AvatarView(person: person, size: 78)
                            .padding(3)
                            .background(CB.surface, in: Circle())
                            .shadow(color: .black.opacity(0.12), radius: 6, y: 2)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(person.name)
                                .font(.cb(26, .heavy)).kerning(-0.8).foregroundStyle(CB.ink).lineLimit(2)
                            if let username = person.username, !username.isEmpty {
                                Text("@\(username)").font(.cb(14, .semibold)).foregroundStyle(CB.purple)
                            }
                            if let alumni = person.alumniYear {
                                Text("Alumni · Class of \(alumni)")
                                    .font(.cb(11, .semibold))
                                    .foregroundStyle(CB.onPrimaryContainer)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 2)
                                    .background(CB.primaryContainer, in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                            } else if person.official {
                                Text("Official account").font(.cb(12)).foregroundStyle(CB.muted)
                            } else if person.studentVerified {
                                Text("Verified student")
                                    .font(.cb(11, .semibold))
                                    .foregroundStyle(CB.onPrimaryContainer)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 2)
                                    .background(CB.primaryContainer, in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                            } else {
                                Text("Student").font(.cb(12)).foregroundStyle(CB.muted)
                            }
                            if let course = person.details["course"], !course.isEmpty {
                                Text(course).font(.cb(14)).foregroundStyle(CB.muted)
                            }
                        }
                        Spacer(minLength: 0)
                    }
                    .padding(.horizontal, 16)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .padding(.horizontal, 12)
                .padding(.top, 10)

                VStack(alignment: .leading, spacing: 12) {
                    if let bio = person.details["bio"], !bio.isEmpty {
                        Text(bio).font(.cb(16)).foregroundStyle(CB.ink)
                    }
                    if !interests.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                ForEach(interests, id: \.self) { interest in
                                    Chip(title: interest, selected: false) {}
                                }
                            }
                        }
                    }
                    ForEach(portfolioFields, id: \.self) { field in
                        if let value = person.details[field], !value.isEmpty {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(String(field.prefix(1)).uppercased() + String(field.dropFirst()))
                                    .font(.cb(13, .semibold)).foregroundStyle(CB.muted)
                                Text(value).font(.cb(14)).foregroundStyle(CB.ink)
                            }
                        }
                    }

                    // Action buttons
                    HStack(spacing: 8) {
                        if own {
                            SoftButton(title: "Settings") { vm.go(.settings) }
                            SoftButton(title: "Sign out") { vm.logout() }
                        } else {
                            PrimaryButton(title: "Message") { vm.openChat(peer: personId) }
                        }
                    }

                    // College details tiles
                    let dept = person.details["department"] ?? ""
                    let year = person.details["year"] ?? ""
                    let semester = person.details["semester"] ?? ""
                    let roll = own ? (state.privateFields["roll"] ?? "") : ""
                    if !dept.isEmpty || (!year.isEmpty && !semester.isEmpty) || !roll.isEmpty {
                        HStack(alignment: .top, spacing: 8) {
                            if !dept.isEmpty { InfoTile(icon: "graduationcap.fill", label: "Department", value: dept, highlight: true) }
                            if !year.isEmpty && !semester.isEmpty {
                                InfoTile(icon: "calendar", label: "Year", value: "Year \(year)")
                                InfoTile(icon: "calendar", label: "Semester", value: "Semester \(semester)")
                            }
                        }
                        if !roll.isEmpty {
                            InfoTile(icon: "lock.fill", label: "Roll number · Only me", value: roll)
                        }
                    }

                    if !links.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(links) { link in
                                    if let destination = URL(string: link.url) {
                                        Link(destination: destination) {
                                            Text(link.label)
                                                .font(.cb(13, .bold))
                                                .foregroundStyle(CB.ink)
                                                .padding(.horizontal, 12)
                                                .padding(.vertical, 8)
                                                .background(CB.surface, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                                                .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(CB.border, lineWidth: 1))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Tabs
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(tabs, id: \.self) { item in
                                Chip(title: item, selected: tab == item) { tab = item }
                            }
                        }
                    }
                    .padding(.top, 4)

                    if tabPosts.isEmpty {
                        EmptyState(text: "Nothing here yet.")
                    } else {
                        ForEach(tabPosts) { post in
                            PostCard(post: post, compact: true)
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 14)
                .padding(.bottom, 28)
            }
        }
    }
}

struct SettingsView: View {
    @EnvironmentObject var vm: AppModel
    @State private var showPassword = false
    @State private var password = ""
    @State private var confirm = ""
    @State private var localError = ""
    @State private var localNotice = ""
    @State private var deleteOpen = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                group("Appearance") {
                    HStack(spacing: 8) {
                        ForEach(["System", "Light", "Dark"], id: \.self) { option in
                            Chip(title: option, selected: vm.theme == option) { vm.setTheme(option) }
                        }
                    }
                }

                group("Account") {
                    VStack(alignment: .leading, spacing: 10) {
                        HStack(spacing: 8) {
                            SoftButton(title: showPassword ? "Close" : "Change password") {
                                showPassword.toggle()
                                localError = ""
                                localNotice = ""
                            }
                        }
                        if showPassword {
                            CBField(label: "New password", text: $password, secure: true, maxLength: 72)
                            CBField(label: "Confirm password", text: $confirm, secure: true, maxLength: 72)
                            PrimaryButton(title: vm.busy ? "Saving…" : "Set password", loading: vm.busy) {
                                localError = ""
                                localNotice = ""
                                if password != confirm {
                                    localError = "Passwords do not match. Please try again."
                                    return
                                }
                                Task {
                                    let ok = await vm.changePassword(password)
                                    if ok {
                                        password = ""
                                        confirm = ""
                                        showPassword = false
                                        localNotice = "Password updated."
                                    } else if let error = vm.error {
                                        localError = error
                                        vm.clearError()
                                    }
                                }
                            }
                        }
                        SoftButton(title: "Sign out other devices", enabled: !vm.busy) {
                            vm.clearError()
                            localNotice = ""
                            vm.signOutOtherDevices()
                        }
                        SoftButton(title: "Sign out", enabled: !vm.busy) { vm.logout() }
                        Button {
                            deleteOpen = true
                        } label: {
                            Text("Delete account").font(.cb(15, .bold)).foregroundStyle(CB.error)
                        }
                        .buttonStyle(.plain)
                    }
                }

                if let error = vm.error {
                    Text(error).font(.cb(14)).foregroundStyle(CB.error)
                }
                if !vm.feedback.isEmpty {
                    Text(vm.feedback).font(.cb(13)).foregroundStyle(CB.purple)
                }
                if !localError.isEmpty {
                    Text(localError).font(.cb(14)).foregroundStyle(CB.error)
                }
                if !localNotice.isEmpty {
                    Text(localNotice).font(.cb(13)).foregroundStyle(CB.purple)
                }

                Text("CamBuzz for iOS 1.0.0").font(.cb(12)).foregroundStyle(CB.muted).padding(.top, 8)
            }
            .padding(16)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .background(CB.bg)
        .confirmationDialog("Delete your account?", isPresented: $deleteOpen, titleVisibility: .visible) {
            Button("Delete account", role: .destructive) {
                Task { _ = await vm.deleteAccount() }
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("This removes your CamBuzz account and profile. This action cannot be undone.")
        }
    }

    private func group<Content: View>(_ title: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title).font(.cb(18, .bold)).foregroundStyle(CB.ink)
            content()
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(CB.surface, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).stroke(CB.border, lineWidth: 1))
    }
}
