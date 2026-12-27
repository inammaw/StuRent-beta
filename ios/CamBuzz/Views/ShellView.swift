import SwiftUI

private let tabOrder = ["Hive", "Events", "Clubs", "Market", "Inbox"]
private struct TabEntry {
    let page: String
    let label: String
    let icon: String
}

private let tabItems: [TabEntry] = [
    TabEntry(page: "Hive", label: "My Hive", icon: "house.fill"),
    TabEntry(page: "Events", label: "Events", icon: "calendar"),
    TabEntry(page: "Clubs", label: "Clubs", icon: "person.3.fill"),
    TabEntry(page: "Market", label: "Marketplace", icon: "storefront.fill"),
    TabEntry(page: "Inbox", label: "Messages", icon: "envelope.fill"),
]

private func tabIndex(_ route: Route) -> Int {
    switch route {
    case .tab(let page) where page == "Feed" || page == "Saved": return 0
    case .tab(let page): return tabOrder.firstIndex(of: page) ?? 0
    default: return -1
    }
}

struct ShellView: View {
    @EnvironmentObject var vm: AppModel

    private var isChat: Bool {
        if case .chat = vm.route { return true }
        return false
    }

    var body: some View {
        ZStack {
            CB.bg.ignoresSafeArea()
            if vm.state == nil {
                LoadingView()
            } else {
                VStack(spacing: 0) {
                    topBar
                    if let warning = vm.syncWarning {
                        BannerView(text: warning, kind: "sync", retry: { vm.manualRefresh() })
                    }
                    if let error = vm.error {
                        BannerView(text: error, kind: "error", dismiss: { vm.clearError() })
                    }
                    if let notice = vm.notice {
                        BannerView(text: notice, kind: "notice", dismiss: { vm.clearNotice() })
                    }
                    if vm.busy {
                        ProgressView()
                            .progressViewStyle(.linear)
                            .tint(CB.yellow)
                    }
                    screen
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .transition(.opacity)
                        .id(routeKey)
                }
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    if !isChat && isRootTab {
                        BottomBarView()
                    }
                }
            }
        }
    }

    private var isRootTab: Bool {
        if case .tab = vm.route { return true }
        return false
    }

    private var routeKey: String {
        switch vm.route {
        case .tab(let page): return "tab-\(page)"
        case .post(let id): return "post-\(id)"
        case .club(let id): return "club-\(id)"
        case .profile(let id): return "profile-\(id)"
        case .chat(let peer, let room): return "chat-\(peer ?? "")-\(room ?? "")"
        case .compose(let kind, let board, let editing): return "compose-\(kind)-\(board)-\(editing ?? "")"
        case .settings: return "settings"
        }
    }

    @ViewBuilder
    private var screen: some View {
        switch vm.route {
        case .tab(let page):
            switch page {
            case "Feed": FeedScreen()
            case "Events": EventsScreen()
            case "Clubs": ClubsScreen()
            case "Market": MarketScreen()
            case "Inbox": InboxScreen()
            default: HiveHomeScreen()
            }
        case .post(let id): PostDetailView(postId: id)
        case .club(let id): ClubView(clubId: id)
        case .profile(let id): ProfileView(personId: id)
        case .chat(let peer, let room): ChatView(peer: peer, room: room)
        case .compose(let kind, let board, let editing): ComposeView(kind: kind, board: board, editing: editing)
        case .settings: SettingsView()
        }
    }

    @ViewBuilder
    private var topBar: some View {
        if let state = vm.state {
            VStack(spacing: 0) {
                HStack(spacing: 4) {
                    if isRootTab {
                        BrandMark().padding(.leading, 6)
                        Spacer()
                        Button {
                            vm.go(.settings)
                        } label: {
                            Image(systemName: "gearshape")
                                .font(.system(size: 19, weight: .medium))
                                .foregroundStyle(CB.ink)
                                .frame(width: 40, height: 40)
                        }
                        .buttonStyle(.plain)
                        Button {
                            vm.openProfile(state.me)
                        } label: {
                            AvatarView(person: state.person(state.me), size: 32)
                        }
                        .buttonStyle(.plain)
                        .padding(.trailing, 6)
                    } else {
                        Button {
                            if !vm.back() { vm.tab("Hive") }
                        } label: {
                            Image(systemName: "chevron.left")
                                .font(.system(size: 18, weight: .semibold))
                                .foregroundStyle(CB.ink)
                                .frame(width: 40, height: 40)
                        }
                        .buttonStyle(.plain)
                        Text(routeTitle(state))
                            .font(.cb(18, .bold))
                            .foregroundStyle(CB.ink)
                            .lineLimit(1)
                        Spacer()
                    }
                }
                .padding(.horizontal, 8)
                .padding(.vertical, 4)
                .background(CB.surface)
            }
        }
    }

    private func routeTitle(_ state: AppState) -> String {
        switch vm.route {
        case .post(let id): return state.posts.first { $0.id == id }?.title ?? "Post"
        case .club(let id): return state.posts.first { $0.id == id }?.title ?? "Club"
        case .profile(let id): return state.person(id)?.name ?? "Profile"
        case .chat(let peer, let room):
            if let room { return state.posts.first { $0.id == room }?.title ?? "Club chat" }
            return state.person(peer)?.name ?? "Messages"
        case .compose(let kind, _, let editing):
            switch kind {
            case "Events": return editing != nil ? "Edit event" : "Add event"
            case "Clubs": return editing != nil ? "Edit club" : "Start club"
            case "Market": return editing != nil ? "Edit listing" : "List item"
            default: return editing != nil ? "Edit post" : "Create post"
            }
        case .settings: return "Settings"
        case .tab: return "CamBuzz"
        }
    }
}

struct BottomBarView: View {
    @EnvironmentObject var vm: AppModel

    private var currentPage: String {
        if case .tab(let page) = vm.route { return page }
        return ""
    }

    private var selectedIndex: Int {
        let mapped = currentPage == "Feed" || currentPage == "Saved" ? "Hive" : currentPage
        return tabItems.firstIndex { $0.page == mapped } ?? 0
    }

    private var unread: Int {
        guard let state = vm.state else { return 0 }
        return state.messages.filter { $0.recipient == state.me && !$0.seen }.count
    }

    var body: some View {
        GeometryReader { geo in
            let slot = geo.size.width / CGFloat(tabItems.count)
            ZStack(alignment: .topLeading) {
                RoundedRectangle(cornerRadius: 999, style: .continuous)
                    .fill(CB.yellowSoft)
                    .frame(width: 48, height: 31)
                    .offset(x: slot * CGFloat(selectedIndex) + (slot - 48) / 2, y: 8)
                    .animation(.easeInOut(duration: 0.3), value: selectedIndex)
                HStack(spacing: 0) {
                    ForEach(tabItems, id: \.page) { item in
                        let selected = isSelected(item.page)
                        Button {
                            vm.tab(item.page)
                        } label: {
                            VStack(spacing: 2) {
                                ZStack(alignment: .topTrailing) {
                                    Image(systemName: item.icon)
                                        .font(.system(size: 18, weight: selected ? .semibold : .regular))
                                        .frame(width: 32, height: 21)
                                    if item.page == "Inbox" && unread > 0 {
                                        Text("\(unread)")
                                            .font(.system(size: 9, weight: .bold))
                                            .foregroundStyle(.white)
                                            .padding(.horizontal, 4)
                                            .padding(.vertical, 1)
                                            .background(CB.error, in: Capsule())
                                            .offset(x: 6, y: -5)
                                    }
                                }
                                .frame(height: 31)
                                Text(item.label)
                                    .font(.system(size: 10, weight: selected ? .bold : .medium))
                                    .lineLimit(1)
                            }
                            .foregroundStyle(selected ? CB.inkFixed : CB.muted)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 3)
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 8)
                .padding(.vertical, 5)
            }
            .background(CB.surface, in: RoundedRectangle(cornerRadius: 34, style: .continuous))
            .shadow(color: .black.opacity(0.12), radius: 10, x: 0, y: 4)
            .padding(.horizontal, 18)
            .padding(.top, 4)
        }
        .frame(height: 66)
        .background(CB.bg)
    }

    private func isSelected(_ page: String) -> Bool {
        let mapped = currentPage == "Feed" || currentPage == "Saved" ? "Hive" : currentPage
        return mapped == page
    }
}
