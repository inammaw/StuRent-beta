import SwiftUI

struct FactRow: View {
    let icon: String
    let title: String
    var subtitle: String? = nil

    var body: some View {
        HStack(spacing: 10) {
            Image(systemName: icon)
                .font(.system(size: 15))
                .foregroundStyle(CB.muted)
                .frame(width: 34, height: 34)
                .background(CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
            VStack(alignment: .leading, spacing: 1) {
                Text(title).font(.cb(14, .semibold)).foregroundStyle(CB.ink)
                if let subtitle, !subtitle.isEmpty {
                    Text(subtitle).font(.cb(12)).foregroundStyle(CB.muted)
                }
            }
            Spacer(minLength: 0)
        }
    }
}

struct PollSectionView: View {
    @EnvironmentObject var vm: AppModel
    let post: Post

    var body: some View {
        let me = vm.state?.me ?? ""
        let votes = vm.pollVotes[post.id] ?? []
        let own = votes.first { $0.student == me }
        let options = (post.iv("options") ?? "").split(separator: "\n").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        let closed = post.iv("closed") == "true" || ((post.iv("due") ?? "9999") < CBDate.todayKey())
        VStack(alignment: .leading, spacing: 6) {
            Text("Campus poll · \(votes.count) votes").font(.cb(14, .semibold)).foregroundStyle(CB.ink)
            ForEach(options, id: \.self) { option in
                let count = votes.filter { $0.choice == option }.count
                let mine = own?.choice == option
                SoftButton(
                    title: option + (mine ? " ✓ Undo" : "") + "  (\(count))",
                    selected: mine,
                    fullWidth: true,
                    enabled: !vm.busy && !closed && (own == nil || mine)
                ) {
                    vm.votePoll(post.id, choice: option)
                }
            }
            Text("Votes are visible to campus members.").font(.cb(12)).foregroundStyle(CB.muted)
            Button("Refresh votes") { vm.loadPoll(post.id) }
                .font(.cb(14, .semibold))
                .foregroundStyle(CB.purple)
                .buttonStyle(.plain)
        }
        .onAppear { vm.loadPoll(post.id) }
    }
}

struct PostDetailView: View {
    @EnvironmentObject var vm: AppModel
    let postId: String
    @State private var reportOpen = false
    @State private var reportReason = ""
    @State private var deleteOpen = false
    @State private var acceptTarget: MarketRequest?
    @State private var note = ""

    @ViewBuilder
    var body: some View {
        if let state = vm.state {
            if let post = state.posts.first(where: { $0.id == postId }) {
                content(state: state, post: post)
            } else {
                EmptyState(text: "This post is no longer available.")
                    .padding(16)
            }
        }
    }

    private func content(state: AppState, post: Post) -> some View {
        let now = CBDate.nowMs()
        let author = state.person(post.owner)
        let me = state.me
        let isMine = post.owner == me
        let images = ([post.image].compactMap { $0 }.filter { !$0.isEmpty } + post.gallery).reduce(into: [String]()) { acc, item in
            if !acc.contains(item) { acc.append(item) }
        }
        let eventEnd = CBDate.parse(post.iv("end"))

        return ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                if post.kind != "Hive" || !images.isEmpty {
                    ZStack(alignment: .bottomLeading) {
                        Group {
                            if images.count > 1 {
                                TabView {
                                    ForEach(images, id: \.self) { url in
                                        RemoteImage(url: url)
                                    }
                                }
                                .tabViewStyle(.page(indexDisplayMode: .always))
                            } else if let first = images.first {
                                RemoteImage(url: first)
                            } else {
                                CoverView(url: nil, pic: post.pic)
                            }
                        }
                        .frame(height: 220)
                        .clipped()

                        Text(post.tag.isEmpty ? post.kind : post.tag)
                            .font(.cb(13, .semibold))
                            .foregroundStyle(.white)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(Color.black.opacity(0.7), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                            .padding(12)
                    }
                    if post.start > 0 {
                        // Date badge sits over the image like the Android screen.
                        Color.clear.frame(height: 0)
                    }
                }

                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Button {
                            vm.openProfile(post.owner)
                        } label: {
                            HStack(spacing: 8) {
                                AvatarView(person: author, size: 38)
                                VStack(alignment: .leading, spacing: 1) {
                                    Text(author?.name ?? "Student").font(.cb(14, .semibold)).foregroundStyle(CB.ink)
                                    if let username = author?.username, !username.isEmpty {
                                        Text("@\(username)").font(.cb(12)).foregroundStyle(CB.muted)
                                    }
                                }
                            }
                        }
                        .buttonStyle(.plain)
                        Spacer()
                        if isMine && !post.privateGroup {
                            Button {
                                vm.compose(post.kind, board: post.iv("board") ?? "", editing: post.id)
                            } label: {
                                Image(systemName: "square.and.pencil").foregroundStyle(CB.ink)
                            }
                            .buttonStyle(.plain)
                        } else if !isMine {
                            Button {
                                reportOpen = true
                            } label: {
                                Image(systemName: "flag").foregroundStyle(CB.muted)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    if post.start > 0 {
                        Text(CBDate.formatDate(post.start)).font(.cb(12, .semibold)).foregroundStyle(CB.purple)
                    }
                    Text(post.title).font(.cb(28, .black)).kerning(-1.2).foregroundStyle(CB.ink)

                    if post.start > 0 || !post.place.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            if post.start > 0 {
                                let status = post.eventStatus(now)
                                FactRow(
                                    icon: "calendar",
                                    title: CBDate.formatDateTime(post.start),
                                    subtitle: status + (eventEnd != nil ? " · Ends \(CBDate.formatDateTime(eventEnd ?? 0))" : "")
                                )
                            }
                            if !post.place.isEmpty {
                                FactRow(icon: "mappin", title: post.place)
                            }
                        }
                    }

                    Text(post.body).font(.cb(16)).foregroundStyle(CB.ink)

                    if post.kind == "Events" { eventsSection(post: post, author: author, now: now) }
                    if post.kind == "Hive", let board = post.iv("board") { boardSection(post: post, board: board, isMine: isMine, now: now) }
                    if post.kind == "Market" { marketSection(state: state, post: post, author: author, isMine: isMine, me: me) }

                    marksRow(state: state, post: post)

                    if isMine && post.kind != "Hive" {
                        HStack(spacing: 8) {
                            PrimaryButton(title: post.kind == "Market" ? "Edit listing" : "Edit") {
                                vm.compose(post.kind, board: post.iv("board") ?? "", editing: post.id)
                            }
                            SoftButton(title: "Delete") { deleteOpen = true }
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 12)
                .padding(.bottom, 36)
            }
        }
        .alert("Report to campus admin", isPresented: $reportOpen) {
            TextField("Reason", text: $reportReason)
            Button("Report") {
                let reason = reportReason.trimmingCharacters(in: .whitespaces)
                if !reason.isEmpty { vm.act("report", post: post.id, body: reason) }
                reportReason = ""
            }
            Button("Cancel", role: .cancel) { reportReason = "" }
        } message: {
            Text("Tell the campus administrators what is wrong with this post.")
        }
        .confirmationDialog("Delete this post?", isPresented: $deleteOpen, titleVisibility: .visible) {
            Button("Delete", role: .destructive) {
                Task {
                    let ok = await vm.deletePost(post)
                    if ok {
                        if !vm.back() { vm.tab(post.kind == "Market" ? "Market" : "Hive") }
                    }
                }
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Delete this post and any associated club chat?")
        }
        .confirmationDialog(
            "Reserve this listing?",
            isPresented: Binding(get: { acceptTarget != nil }, set: { if !$0 { acceptTarget = nil } }),
            titleVisibility: .visible
        ) {
            if let target = acceptTarget {
                Button("Accept") {
                    vm.decideRequest(postId: post.id, requestId: target.id, status: "accepted")
                    acceptTarget = nil
                }
            }
            Button("Cancel", role: .cancel) { acceptTarget = nil }
        } message: {
            if let target = acceptTarget, let state = vm.state {
                Text("Reserve this listing for \(state.name(target.requesterId)) and decline all other pending requests?")
            }
        }
    }

    // MARK: - Sections

    @ViewBuilder
    private func eventsSection(post: Post, author: Person?, now: Int64) -> some View {
        let status = post.eventStatus(now)
        if status != "Cancelled" {
            let going = vm.hasMark(post.id, "going")
            let reminding = vm.ownActivity("reminder", post: post.id) != nil
            HStack(spacing: 8) {
                if going {
                    SoftButton(title: "Cancel RSVP") { vm.toggleMark(post, "going") }
                } else {
                    PrimaryButton(title: "RSVP") { vm.toggleMark(post, "going") }
                }
                SoftButton(title: reminding ? "Remove reminder" : "Remind me", selected: reminding) {
                    vm.act("reminder", post: post.id)
                }
            }
            .padding(.top, 4)
            if going {
                VStack(alignment: .leading, spacing: 2) {
                    Text("RSVP pass").font(.cb(13, .semibold)).foregroundStyle(CB.onPrimaryContainer)
                    Text(post.title).font(.cb(18, .bold)).foregroundStyle(CB.onPrimaryContainer)
                    Text("\(author?.name ?? "Student") · \(CBDate.formatDateTime(post.start))")
                        .font(.cb(12)).foregroundStyle(CB.onPrimaryContainer)
                    Text("Show this pass at check-in.").font(.cb(12)).foregroundStyle(CB.onPrimaryContainer)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(14)
                .background(CB.primaryContainer, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            }
            if let appUrl = post.iv("applicationUrl"), appUrl.hasPrefix("https://"), post.finishTime() > now, let url = URL(string: appUrl) {
                Link("External registration ↗", destination: url)
                    .font(.cb(14, .semibold))
                    .foregroundStyle(CB.purple)
                Text("RSVP separately in CamBuzz.").font(.cb(12)).foregroundStyle(CB.muted)
            }
            if let mapUrl = post.iv("mapUrl"), mapUrl.hasPrefix("https://"), let url = URL(string: mapUrl) {
                Link("Open venue map ↗", destination: url)
                    .font(.cb(14, .semibold))
                    .foregroundStyle(CB.purple)
            }
        } else {
            Text("This event was cancelled.").font(.cb(14, .semibold)).foregroundStyle(CB.error)
            if vm.hasMark(post.id, "going") {
                SoftButton(title: "Cancel RSVP") { vm.toggleMark(post, "going") }
            }
        }
    }

    @ViewBuilder
    private func boardSection(post: Post, board: String, isMine: Bool, now: Int64) -> some View {
        let closed = post.iv("closed") == "true" || ((post.iv("due") ?? "9999") < CBDate.dayKey(now))
        VStack(alignment: .leading, spacing: 6) {
            Text("\(board) \(closed ? "· Closed" : "")").font(.cb(16, .semibold)).foregroundStyle(CB.ink)
            let line = [post.iv("reportType"), post.iv("location"), post.iv("subject"), post.iv("skills"), post.iv("due")]
                .compactMap { $0 }.joined(separator: " · ")
            if !line.isEmpty {
                Text(line).font(.cb(14)).foregroundStyle(CB.muted)
            }
            if let resource = post.iv("resource"), resource.hasPrefix("https://"), let url = URL(string: resource) {
                Link("Open external resource ↗", destination: url)
                    .font(.cb(14, .semibold))
                    .foregroundStyle(CB.purple)
            }
            if board == "Polls" {
                PollSectionView(post: post)
            } else if !closed && !isMine {
                SoftButton(title: board == "Find a team" ? "Apply by message" : (board == "Lost & Found" ? "Contact privately" : "Enquire privately")) {
                    vm.openChat(peer: post.owner)
                }
            }
        }
        .padding(.top, 4)
    }

    @ViewBuilder
    private func marketSection(state: AppState, post: Post, author: Person?, isMine: Bool, me: String) -> some View {
        let requests = state.requests.filter { $0.postId == post.id }
        let myRequest = requests.first { $0.requesterId == me && $0.status != "cancelled" }
        let available = (post.iv("status") ?? "Available") == "Available"
        let wanted = post.iv("listingType") == "Wanted"
        VStack(alignment: .leading, spacing: 10) {
            VStack(alignment: .leading, spacing: 3) {
                Text(post.iv("price").map { "₹\($0)" } ?? "Contact for terms")
                    .font(.cb(21, .heavy)).foregroundStyle(CB.purple)
                Text([post.iv("listingType") ?? "Selling", post.iv("condition"), post.iv("status") ?? "Available"].compactMap { $0 }.joined(separator: " · "))
                    .font(.cb(14)).foregroundStyle(CB.ink)
                Text("Seller · \(author?.name ?? "Student")").font(.cb(12)).foregroundStyle(CB.muted)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(14)
            .background(CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 16, style: .continuous))

            if !isMine && available && myRequest == nil {
                CBField(
                    label: wanted ? "Your offer or note" : "Offer amount, rental dates or a note",
                    text: $note,
                    multiline: true,
                    maxLength: 400
                )
                PrimaryButton(title: wanted ? "Offer help" : "Request item") {
                    vm.requestListing(post, note: note)
                    note = ""
                }
            }

            if !requests.isEmpty {
                Text(isMine ? "Requests on this listing" : "Your request")
                    .font(.cb(16, .semibold)).foregroundStyle(CB.ink)
                ForEach(requests) { request in
                    VStack(alignment: .leading, spacing: 6) {
                        let who = request.requesterId == me ? "Your request" : state.name(request.requesterId)
                        let statusText = request.completedAt != nil ? "completed" : request.status
                        Text("\(who) · \(statusText)").font(.cb(14, .semibold)).foregroundStyle(CB.ink)
                        if !request.note.isEmpty {
                            Text(request.note).font(.cb(12)).foregroundStyle(CB.ink)
                        }
                        if let rating = request.rating {
                            Text("Rated \(rating)/5").font(.cb(12)).foregroundStyle(CB.purple)
                        }
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                if isMine && request.status == "pending" {
                                    SoftButton(title: "Message") { vm.openChat(peer: request.requesterId) }
                                    SoftButton(title: "Accept") { acceptTarget = request }
                                    SoftButton(title: "Decline") { vm.decideRequest(postId: post.id, requestId: request.id, status: "declined") }
                                }
                                if request.requesterId == me && request.status == "pending" {
                                    SoftButton(title: "Cancel request") { vm.decideRequest(postId: post.id, requestId: request.id, status: "cancelled") }
                                }
                                if (isMine || request.requesterId == me) && request.status == "accepted" && request.completedAt == nil {
                                    SoftButton(title: "Mark complete") { vm.community(op: "complete", subject: post.id, target: request.id) }
                                }
                                if !isMine && request.requesterId == me {
                                    SoftButton(title: "Message seller") { vm.openChat(peer: post.owner) }
                                }
                            }
                        }
                        if request.completedAt != nil && request.requesterId == me && request.rating == nil {
                            Text("Rate this exchange").font(.cb(13, .semibold)).foregroundStyle(CB.muted)
                            HStack(spacing: 4) {
                                ForEach(1...5, id: \.self) { n in
                                    Button("\(n) ★") {
                                        vm.community(op: "rate", subject: post.id, target: request.id, score: n)
                                    }
                                    .font(.cb(14, .semibold))
                                    .foregroundStyle(CB.purple)
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(12)
                    .background(CB.surface, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(CB.border, lineWidth: 1))
                }
            }
        }
        .padding(.top, 4)
    }

    @ViewBuilder
    private func marksRow(state: AppState, post: Post) -> some View {
        let saved = vm.hasMark(post.id, "save")
        if post.kind == "Hive" {
            let liked = vm.hasMark(post.id, "like")
            let likeCount = state.marks.filter { $0.post == post.id && $0.kind == "like" }.count
            HStack(spacing: 8) {
                SoftButton(title: (liked ? "♥ " : "♡ ") + "\(likeCount)", selected: liked) { vm.toggleMark(post, "like") }
                SoftButton(title: saved ? "Saved" : "Save for later", selected: saved) { vm.toggleMark(post, "save") }
            }
            .padding(.top, 6)
        } else {
            SoftButton(title: saved ? "Saved" : "Save for later", selected: saved) { vm.toggleMark(post, "save") }
                .padding(.top, 6)
        }
    }
}
