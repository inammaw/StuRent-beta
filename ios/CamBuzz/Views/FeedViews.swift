import SwiftUI

// MARK: - Shared pieces

struct MetaLine: View {
    let icon: String
    let text: String

    var body: some View {
        HStack(spacing: 5) {
            Image(systemName: icon).font(.system(size: 11)).foregroundStyle(CB.muted)
            Text(text).font(.cb(12)).foregroundStyle(CB.muted).lineLimit(1)
            Spacer(minLength: 0)
        }
    }
}

struct RemoteImage: View {
    let url: String

    var body: some View {
        AsyncImage(url: URL(string: url)) { image in
            image.resizable().scaledToFill()
        } placeholder: {
            CB.surfaceVariant
        }
    }
}

struct PostCard: View {
    @EnvironmentObject var vm: AppModel
    let post: Post
    var compact: Bool = false

    @ViewBuilder
    var body: some View {
        if let state = vm.state {
            let author = state.person(post.owner)
            if post.kind == "Hive" {
                hiveCard(state: state, author: author)
            } else {
                catalogCard(state: state, author: author)
            }
        }
    }

    private func hiveCard(state: AppState, author: Person?) -> some View {
        let liked = vm.hasMark(post.id, "like")
        let likeCount = state.marks.filter { $0.post == post.id && $0.kind == "like" }.count
        let saved = vm.hasMark(post.id, "save")
        return Card(action: { vm.openPost(post) }) {
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 10) {
                    AvatarView(person: author, size: 38)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(author?.name ?? "Student").font(.cb(14, .semibold)).foregroundStyle(CB.ink)
                        Text("\(CBDate.formatDate(post.created)) · \(subtitle())")
                            .font(.cb(12)).foregroundStyle(CB.muted).lineLimit(1)
                    }
                    Spacer()
                    Button {
                        vm.toggleMark(post, "save")
                    } label: {
                        Image(systemName: saved ? "bookmark.fill" : "bookmark")
                            .font(.system(size: 17))
                            .foregroundStyle(saved ? CB.purple : CB.muted)
                            .frame(width: 34, height: 34)
                    }
                    .buttonStyle(.plain)
                }
                if author?.official == true && post.iv("pinned") == "true" {
                    Text("📌 Official announcement").font(.cb(13, .semibold)).foregroundStyle(CB.purple)
                }
                Text(post.title).font(.cb(18, .bold)).foregroundStyle(CB.ink).multilineTextAlignment(.leading)
                Text(post.body)
                    .font(.cb(14))
                    .foregroundStyle(CB.ink)
                    .lineLimit(compact ? 4 : nil)
                    .multilineTextAlignment(.leading)
                if let image = post.image, !image.isEmpty {
                    RemoteImage(url: image)
                        .frame(maxWidth: .infinity)
                        .frame(height: 190)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                }
                HStack(spacing: 14) {
                    Button {
                        vm.toggleMark(post, "like")
                    } label: {
                        HStack(spacing: 6) {
                            Image(systemName: liked ? "heart.fill" : "heart")
                                .foregroundStyle(liked ? Color(hex: 0xCC4629) : CB.muted)
                            Text("\(likeCount)").font(.cb(14, .semibold)).foregroundStyle(CB.muted)
                        }
                    }
                    .buttonStyle(.plain)
                    Button("View post") { vm.openPost(post) }
                        .font(.cb(14, .semibold))
                        .foregroundStyle(CB.purple)
                        .buttonStyle(.plain)
                    Spacer()
                }
                .padding(.top, 2)
            }
            .padding(14)
        }
    }

    private func subtitle() -> String {
        if let board = post.iv("board") {
            if let report = post.iv("reportType") { return "\(board) \(report)" }
            return board
        }
        return post.tag
    }

    private func catalogCard(state: AppState, author: Person?) -> some View {
        let saved = vm.hasMark(post.id, "save")
        return Card(action: { vm.openPost(post) }) {
            VStack(alignment: .leading, spacing: 0) {
                ZStack(alignment: .topLeading) {
                    CoverView(url: post.image, pic: post.pic)
                        .frame(maxWidth: .infinity)
                        .frame(height: 150)
                        .clipped()
                    if post.start > 0 {
                        VStack(spacing: 0) {
                            Text(CBDate.monthShort(post.start).uppercased())
                                .font(.cb(10, .semibold)).foregroundStyle(CB.muted)
                            Text("\(CBDate.dayOfMonth(post.start))")
                                .font(.cb(16, .bold)).foregroundStyle(CB.ink)
                        }
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(CB.surface, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .padding(10)
                    }
                    HStack {
                        Spacer()
                        Button {
                            vm.toggleMark(post, "save")
                        } label: {
                            Image(systemName: saved ? "bookmark.fill" : "bookmark")
                                .font(.system(size: 15))
                                .foregroundStyle(saved ? CB.purple : CB.muted)
                                .padding(8)
                                .background(CB.surface.opacity(0.92), in: Circle())
                        }
                        .buttonStyle(.plain)
                        .padding(8)
                    }
                }
                VStack(alignment: .leading, spacing: 4) {
                    TagPill(text: post.tag, pic: post.pic)
                    Text(post.title)
                        .font(.cb(18, .bold))
                        .foregroundStyle(CB.ink)
                        .multilineTextAlignment(.leading)
                    if post.kind == "Market" {
                        if let price = post.iv("price"), !price.isEmpty {
                            Text("₹\(price)").font(.cb(16, .semibold)).foregroundStyle(CB.purple)
                        } else {
                            Text("Contact for terms").font(.cb(16, .semibold)).foregroundStyle(CB.purple)
                        }
                        Text([post.iv("condition"), post.iv("status") ?? "Available"].compactMap { $0 }.joined(separator: " · "))
                            .font(.cb(12)).foregroundStyle(CB.muted)
                        Text("\(post.iv("listingType") ?? "Selling") · \(author?.name ?? "Student")")
                            .font(.cb(12)).foregroundStyle(CB.muted)
                        if !post.place.isEmpty {
                            MetaLine(icon: "mappin", text: post.place)
                        }
                    } else if post.kind == "Clubs" {
                        let member = vm.joined(post)
                        Text(member ? "Joined" : "\(post.iv("access") ?? "Open") recruitment")
                            .font(.cb(14, .semibold)).foregroundStyle(CB.ink)
                        if let meeting = CBDate.parse(post.iv("meeting")), meeting > CBDate.nowMs() {
                            Text("Next · \(CBDate.formatDateTime(meeting))")
                                .font(.cb(12)).foregroundStyle(CB.muted)
                        }
                        let members = vm.clubMembers(post)
                        MetaLine(icon: "person.2", text: "\(members) \(members == 1 ? "member" : "members")")
                        if !post.place.isEmpty { MetaLine(icon: "mappin", text: post.place) }
                    } else {
                        let status = post.eventStatus()
                        if status == "Cancelled" {
                            Text("Cancelled").font(.cb(14, .semibold)).foregroundStyle(CB.error)
                        }
                        MetaLine(icon: "clock", text: "\(CBDate.formatDateTime(post.start)) · \(status)")
                        if !post.place.isEmpty { MetaLine(icon: "mappin", text: post.place) }
                    }
                }
                .padding(12)
            }
        }
    }
}

// MARK: - My Hive

struct HiveHomeScreen: View {
    @EnvironmentObject var vm: AppModel

    @ViewBuilder
    var body: some View {
        if let state = vm.state {
            let posts = state.posts.filter { !$0.privateGroup }
            let now = CBDate.nowMs()
            let events = posts
                .filter { $0.kind == "Events" && $0.start > now && $0.iv("status") != "Cancelled" }
                .sorted { $0.start < $1.start }
            let today = posts
                .filter { p in
                    p.kind == "Events" && p.finishTime() > now
                        && (p.start <= now || CBDate.dayKey(p.start) == CBDate.dayKey(now))
                        && p.eventStatus(now) != "Cancelled"
                }
                .sorted { a, b in
                    let ga = vm.hasMark(a.id, "going")
                    let gb = vm.hasMark(b.id, "going")
                    if ga != gb { return ga }
                    return a.start < b.start
                }
            let feed = filteredFeed(state: state, posts: posts)
            let clubs = posts.filter { $0.kind == "Clubs" }
            let me = state.person(state.me)
            let firstName = (me?.name ?? "Student").split(separator: " ").first.map(String.init) ?? "Student"

            ScrollView {
                LazyVStack(spacing: 10) {
                    greetingCard(state: state, firstName: firstName)
                    shortcuts
                    if !today.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            SectionHeading(title: "Today on campus")
                            ForEach(today.prefix(3)) { post in
                                Card(action: { vm.openPost(post) }) {
                                    HStack(spacing: 10) {
                                        Text(post.start <= now ? "Live now" : CBDate.formatTime(post.start))
                                            .font(.cb(14, .bold))
                                            .foregroundStyle(CB.purple)
                                            .frame(width: 72, alignment: .leading)
                                        VStack(alignment: .leading, spacing: 1) {
                                            Text(post.title).font(.cb(14, .semibold)).foregroundStyle(CB.ink).lineLimit(1)
                                            Text(post.place + (vm.hasMark(post.id, "going") ? " · Going" : ""))
                                                .font(.cb(12)).foregroundStyle(CB.muted).lineLimit(1)
                                        }
                                        Spacer()
                                        Image(systemName: "arrow.right").font(.system(size: 13)).foregroundStyle(CB.muted)
                                    }
                                    .padding(12)
                                }
                            }
                        }
                    }
                    SectionHeading(title: "Upcoming events", actionTitle: "View all") {
                        vm.eventView = "Upcoming"
                        vm.tab("Events")
                    }
                    if events.isEmpty {
                        Card(action: { vm.compose("Events") }) {
                            HStack(spacing: 8) {
                                Image(systemName: "plus").foregroundStyle(CB.ink)
                                Text("Add an event").font(.cb(14, .semibold)).foregroundStyle(CB.ink)
                                Spacer()
                            }
                            .padding(16)
                        }
                    } else {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(alignment: .top, spacing: 10) {
                                ForEach(events.prefix(4)) { post in
                                    PostCard(post: post).frame(width: 270)
                                }
                            }
                        }
                    }
                    SectionHeading(title: "Campus feed", actionTitle: "View all") { vm.tab("Feed") }
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(["Latest", "For you", "My department"], id: \.self) { tab in
                                Chip(title: tab, selected: vm.feedTab == tab) { vm.feedTab = tab }
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    if feed.isEmpty {
                        EmptyState(text: vm.feedTab == "Latest" ? "Share the first college update." : "No matching posts. Check your interests and department in your profile.")
                    } else {
                        ForEach(feed.prefix(5)) { post in
                            PostCard(post: post, compact: true)
                        }
                    }
                    SectionHeading(title: "Campus clubs", actionTitle: "View all") { vm.tab("Clubs") }
                    if clubs.isEmpty {
                        EmptyState(text: "No clubs yet. Start the first one.")
                    } else {
                        ForEach(clubs.prefix(5)) { post in
                            Card(action: { vm.openPost(post) }) {
                                HStack(spacing: 10) {
                                    CoverView(url: post.image, pic: post.pic)
                                        .frame(width: 52, height: 52)
                                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                    VStack(alignment: .leading, spacing: 1) {
                                        Text(post.title).font(.cb(14, .semibold)).foregroundStyle(CB.ink).lineLimit(1)
                                        Text(post.tag).font(.cb(12)).foregroundStyle(CB.muted)
                                    }
                                    Spacer()
                                    Image(systemName: "arrow.right").font(.system(size: 13)).foregroundStyle(CB.muted)
                                }
                                .padding(10)
                            }
                        }
                    }
                    SoftButton(title: "+ Start a club", fullWidth: true) { vm.compose("Clubs") }
                        .padding(.top, 4)
                }
                .padding(.horizontal, 14)
                .padding(.top, 10)
                .padding(.bottom, 20)
            }
        }
    }

    private func greetingCard(state: AppState, firstName: String) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 6) {
                    Button {
                        vm.openProfile(state.me)
                    } label: {
                        HStack(spacing: 6) {
                            Image(systemName: "graduationcap.fill").font(.system(size: 13)).foregroundStyle(CB.muted)
                            Text(state.hive).font(.cb(15, .bold)).foregroundStyle(CB.muted).lineLimit(1)
                        }
                    }
                    .buttonStyle(.plain)
                    (Text("What’s ").foregroundColor(CB.ink) + Text("buzzing?").foregroundColor(CB.purple))
                        .font(.cb(34, .black))
                        .kerning(-2)
                    Text("\(firstName), see what is buzzing on campus today.")
                        .font(.cb(14))
                        .foregroundStyle(CB.muted)
                }
                Spacer()
                Text("🐝").font(.system(size: 58))
            }
            PrimaryButton(title: "Create post", fullWidth: true) { vm.compose("Hive") }
        }
        .padding(18)
        .background(CB.surface, in: RoundedRectangle(cornerRadius: 26, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).stroke(CB.border, lineWidth: 1))
    }

    private var shortcuts: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                SoftButton(title: "Events") { vm.tab("Events") }
                SoftButton(title: "Clubs") { vm.tab("Clubs") }
                SoftButton(title: "Marketplace") { vm.tab("Market") }
                SoftButton(title: "Messages") { vm.tab("Inbox") }
            }
        }
    }

    private func filteredFeed(state: AppState, posts: [Post]) -> [Post] {
        let list = posts.filter { $0.kind == "Hive" }.sorted { $0.created > $1.created }
        let me = state.person(state.me)
        switch vm.feedTab {
        case "For you":
            let interests = (me?.details["interests"] ?? "").lowercased().split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
            return list.filter { p in
                if p.iv("pinned") == "true" || p.owner == state.me { return true }
                let hay = "\(p.tag) \(p.title) \(p.body)".lowercased()
                return interests.contains { hay.contains($0) }
            }
        case "My department":
            guard let dept = me?.details["department"], !dept.isEmpty else { return [] }
            return list.filter { state.person($0.owner)?.details["department"] == dept }
        default:
            return list
        }
    }
}

// MARK: - Feed tab

struct FeedScreen: View {
    @EnvironmentObject var vm: AppModel
    @State private var query = ""
    @State private var filter = "All"

    @ViewBuilder
    var body: some View {
        if let state = vm.state {
            let posts = state.posts.filter { $0.kind == "Hive" && !$0.privateGroup }
            let tags = ["All", "Mine"] + uniqueTags(posts)
            let me = state.person(state.me)
            let needle = query.trimmingCharacters(in: .whitespaces).lowercased()
            let feed = posts.sorted { a, b in
                let pa = a.iv("pinned") == "true" && state.person(a.owner)?.official == true
                let pb = b.iv("pinned") == "true" && state.person(b.owner)?.official == true
                if pa != pb { return pa }
                return a.created > b.created
            }.filter { p in
                switch vm.feedTab {
                case "For you":
                    let interests = (me?.details["interests"] ?? "").lowercased().split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
                    if p.iv("pinned") == "true" || p.owner == state.me { return true }
                    let hay = "\(p.tag) \(p.title) \(p.body)".lowercased()
                    return interests.contains { hay.contains($0) }
                case "My department":
                    guard let dept = me?.details["department"], !dept.isEmpty else { return false }
                    return state.person(p.owner)?.details["department"] == dept
                default:
                    return true
                }
            }.filter { p in
                switch filter {
                case "All": return true
                case "Mine": return p.owner == state.me || vm.hasMark(p.id, "like")
                default: return p.tag == filter
                }
            }.filter { p in
                needle.isEmpty || "\(p.title) \(p.body) \(p.tag) \(p.place)".lowercased().contains(needle)
            }

            ScrollView {
                LazyVStack(spacing: 10) {
                    HStack {
                        Text("Campus feed").font(.cb(28, .black)).kerning(-1.2).foregroundStyle(CB.ink)
                        Spacer()
                        PrimaryButton(title: "Create post") { vm.compose("Hive") }
                    }
                    SearchBox(placeholder: "Search campus feed", text: $query)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(["Latest", "For you", "My department"], id: \.self) { tab in
                                Chip(title: tab, selected: vm.feedTab == tab) { vm.feedTab = tab }
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(tags, id: \.self) { tag in
                                Chip(title: tag, selected: filter == tag) { filter = tag }
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    if feed.isEmpty {
                        EmptyState(text: posts.isEmpty ? "Share the first college update." : "No matching posts.")
                    } else {
                        ForEach(feed) { post in PostCard(post: post) }
                    }
                }
                .padding(.horizontal, 14)
                .padding(.top, 10)
                .padding(.bottom, 20)
            }
        }
    }
}

func uniqueTags(_ posts: [Post]) -> [String] {
    var seen = Set<String>()
    var out: [String] = []
    for post in posts where !post.tag.isEmpty && seen.insert(post.tag).inserted {
        out.append(post.tag)
    }
    return out
}

// MARK: - Events

struct EventsScreen: View {
    @EnvironmentObject var vm: AppModel
    @State private var query = ""
    @State private var filter = "All"

    @ViewBuilder
    var body: some View {
        if let state = vm.state {
            let all = state.posts.filter { $0.kind == "Events" && !$0.privateGroup }
            let tags = ["All", "Mine"] + uniqueTags(all)
            let needle = query.trimmingCharacters(in: .whitespaces).lowercased()
            let list = all
                .filter { $0.eventStatus() == vm.eventView }
                .filter { p in
                    switch filter {
                    case "All": return true
                    case "Mine": return p.owner == state.me || vm.hasMark(p.id, "going")
                    default: return p.tag == filter
                    }
                }
                .filter { p in
                    needle.isEmpty || "\(p.title) \(p.body) \(p.tag) \(p.place)".lowercased().contains(needle)
                }
                .sorted { a, b in
                    vm.eventView == "Past" ? a.start > b.start : a.start < b.start
                }

            ScrollView {
                LazyVStack(spacing: 10) {
                    HStack {
                        Text("Events").font(.cb(28, .black)).kerning(-1.2).foregroundStyle(CB.ink)
                        Spacer()
                        PrimaryButton(title: "Add event") { vm.compose("Events") }
                    }
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(["Upcoming", "Live now", "Past", "Cancelled"], id: \.self) { view in
                                Chip(title: view, selected: vm.eventView == view) { vm.eventView = view }
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    SearchBox(placeholder: "Search Events", text: $query)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(tags, id: \.self) { tag in
                                Chip(title: tag, selected: filter == tag) { filter = tag }
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    if list.isEmpty {
                        EmptyState(text: "No \(vm.eventView.lowercased()) events here yet.")
                    } else {
                        ForEach(list) { post in PostCard(post: post) }
                    }
                }
                .padding(.horizontal, 14)
                .padding(.top, 10)
                .padding(.bottom, 20)
            }
        }
    }
}

// MARK: - Clubs

struct ClubsScreen: View {
    @EnvironmentObject var vm: AppModel
    @State private var query = ""
    @State private var filter = "All"

    @ViewBuilder
    var body: some View {
        if let state = vm.state {
            let all = state.posts.filter { $0.kind == "Clubs" && !$0.privateGroup }
            let tags = ["All", "Mine"] + uniqueTags(all)
            let needle = query.trimmingCharacters(in: .whitespaces).lowercased()
            let list = all
                .filter { p in
                    needle.isEmpty || "\(p.title) \(p.body) \(p.tag) \(p.place)".lowercased().contains(needle)
                }
                .filter { p in
                    switch filter {
                    case "All": return true
                    case "Mine": return p.owner == state.me || vm.hasMark(p.id, "join")
                    default: return p.tag == filter
                    }
                }
            let mine = list.filter { vm.joined($0) }
            let discover = list.filter { !vm.joined($0) }

            ScrollView {
                LazyVStack(spacing: 10) {
                    HStack {
                        Text("Clubs").font(.cb(28, .black)).kerning(-1.2).foregroundStyle(CB.ink)
                        Spacer()
                        PrimaryButton(title: "Start club") { vm.compose("Clubs") }
                    }
                    SearchBox(placeholder: "Search Clubs", text: $query)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(tags, id: \.self) { tag in
                                Chip(title: tag, selected: filter == tag) { filter = tag }
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    if !mine.isEmpty {
                        SectionHeading(title: "Your clubs")
                        ForEach(mine) { post in PostCard(post: post, compact: true) }
                    }
                    SectionHeading(title: "Discover clubs")
                    if discover.isEmpty {
                        EmptyState(text: "No other clubs match yet.")
                    } else {
                        ForEach(discover) { post in PostCard(post: post, compact: true) }
                    }
                }
                .padding(.horizontal, 14)
                .padding(.top, 10)
                .padding(.bottom, 20)
            }
        }
    }
}

// MARK: - Marketplace

struct MarketScreen: View {
    @EnvironmentObject var vm: AppModel
    @State private var query = ""
    @State private var availableOnly = false
    @State private var listingFilter = "All"

    @ViewBuilder
    var body: some View {
        if let state = vm.state {
            let all = state.posts.filter { $0.kind == "Market" && !$0.privateGroup }
            let needle = query.trimmingCharacters(in: .whitespaces).lowercased()
            let mode = vm.marketMode
            let filtered = all.filter { p in
                switch mode {
                case "Sell": return p.owner == state.me
                case "Requests": return state.requests.contains { $0.postId == p.id }
                case "Wanted": return p.owner != state.me && p.iv("listingType") == "Wanted"
                default: return p.owner != state.me && p.iv("listingType") != "Wanted"
                }
            }.filter { p in
                (!availableOnly || (p.iv("status") ?? "Available") == "Available")
                    && (listingFilter == "All" || (p.iv("listingType") ?? "Selling") == listingFilter)
                    && (needle.isEmpty || "\(p.title) \(p.body) \(p.tag) \(p.place)".lowercased().contains(needle))
            }
            let list: [Post]
            switch vm.marketSort {
            case "Oldest":
                list = filtered.sorted { $0.created < $1.created }
            case "Price low to high":
                list = filtered.sorted { priceValue($0) < priceValue($1) }
            case "Price high to low":
                list = filtered.sorted { priceValue($0) > priceValue($1) }
            default:
                list = filtered.sorted { $0.created > $1.created }
            }

            ScrollView {
                LazyVStack(spacing: 10) {
                    HStack {
                        Text("Marketplace").font(.cb(28, .black)).kerning(-1.2).foregroundStyle(CB.ink)
                        Spacer()
                        PrimaryButton(title: "List item") { vm.compose("Market") }
                    }
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(["Buy", "Wanted", "Sell", "Requests"], id: \.self) { item in
                                Chip(title: item, selected: mode == item) { vm.setMarketMode(item) }
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    SearchBox(placeholder: "Search Marketplace", text: $query)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(["All", "Selling", "Renting", "Service", "Wanted"], id: \.self) { item in
                                Chip(title: item, selected: listingFilter == item) { listingFilter = item }
                            }
                            Chip(title: availableOnly ? "Available only ✓" : "Available only", selected: availableOnly) {
                                availableOnly.toggle()
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(["Newest", "Oldest", "Price low to high", "Price high to low"], id: \.self) { item in
                                Chip(title: item, selected: vm.marketSort == item) { vm.marketSort = item }
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    if list.isEmpty {
                        EmptyState(text: emptyText(mode))
                    } else {
                        ForEach(list) { post in PostCard(post: post) }
                    }
                }
                .padding(.horizontal, 14)
                .padding(.top, 10)
                .padding(.bottom, 20)
            }
        }
    }

    private func priceValue(_ post: Post) -> Double {
        Double(post.iv("price") ?? "") ?? 0
    }

    private func emptyText(_ mode: String) -> String {
        switch mode {
        case "Sell": return "You have no listings yet. List an item for your campus."
        case "Requests": return "No requests on your listings yet."
        default: return "No listings here yet."
        }
    }
}
