import SwiftUI
import PhotosUI

struct InboxScreen: View {
    @EnvironmentObject var vm: AppModel
    @State private var query = ""
    @State private var directory = false
    @State private var newGroup = false
    @State private var groupName = ""

    var body: some View {
        if let state = vm.state {
            content(state: state)
        }
    }

    private func content(state: AppState) -> some View {
        let me = state.me
        var lastByKey: [String: Message] = [:]
        for m in state.messages {
            let key = m.club ?? (m.sender == me ? m.recipient : m.sender) ?? ""
            lastByKey[key] = m
        }
        let needle = query.trimmingCharacters(in: .whitespaces).lowercased()
        let rooms = state.posts
            .filter { $0.kind == "Clubs" && !$0.privateGroup && ($0.owner == me || vm.hasMark($0.id, "join")) }
            .filter { needle.isEmpty || $0.title.lowercased().contains(needle) }
            .sorted { (lastByKey[$0.id]?.time ?? 0) > (lastByKey[$1.id]?.time ?? 0) }
        let people = state.people
            .filter { $0.id != me }
            .filter { directory || !needle.isEmpty || lastByKey[$0.id] != nil }
            .filter { p in
                guard !needle.isEmpty else { return true }
                let user = (p.username ?? "").lowercased()
                return p.name.lowercased().contains(needle) || user.contains(needle.replacingOccurrences(of: "@", with: ""))
            }
            .sorted { (lastByKey[$0.id]?.time ?? 0) > (lastByKey[$1.id]?.time ?? 0) }

        return ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Text("Messages").font(.cb(28, .black)).kerning(-1.2).foregroundStyle(CB.ink)
                    Spacer()
                    SoftButton(title: directory ? "Recent" : "New message", selected: directory) {
                        directory.toggle()
                        query = ""
                    }
                }
                SearchBox(placeholder: directory ? "Name or @username" : "Name, @username or club", text: $query)
                HStack(spacing: 8) {
                    SoftButton(title: "+  New group", fullWidth: true) { newGroup = true }
                }
                if !directory {
                    sectionLabel("Groups & clubs")
                    if rooms.isEmpty {
                        SoftButton(title: "Explore clubs →", fullWidth: true) { vm.tab("Clubs") }
                    }
                    ForEach(rooms) { room in
                        let last = lastByKey[room.id]
                        threadRow(
                            person: nil,
                            title: room.title,
                            subtitle: last?.body ?? "Open group",
                            time: last?.time,
                            unread: 0
                        ) {
                            vm.openChat(peer: nil, room: room.id)
                        }
                    }
                }
                sectionLabel(directory ? "Classmates" : "Recent chats")
                if people.isEmpty {
                    EmptyState(text: needle.isEmpty ? "Choose New message to find a classmate." : "No matches.")
                }
                ForEach(people) { person in
                    let last = lastByKey[person.id]
                    let unread = state.messages.filter { $0.sender == person.id && $0.recipient == me && !$0.seen }.count
                    threadRow(person: person, title: person.name, subtitle: threadSubtitle(person: person, last: last), time: last?.time, unread: unread) {
                        vm.openChat(peer: person.id)
                    }
                }
            }
            .padding(.horizontal, 14)
            .padding(.top, 10)
            .padding(.bottom, 24)
        }
        .sheet(isPresented: $newGroup) {
            groupSheet
        }
    }

    private func threadSubtitle(person: Person, last: Message?) -> String {
        if let body = last?.body, !body.isEmpty { return body }
        if let username = person.username, !username.isEmpty { return "@\(username)" }
        return "Start a conversation"
    }

    private func sectionLabel(_ text: String) -> some View {
        Text(text.uppercased())
            .font(.cb(11, .bold))
            .kerning(0.7)
            .foregroundStyle(CB.muted)
            .padding(.top, 8)
    }

    private func threadRow(person: Person?, title: String, subtitle: String, time: Int64?, unread: Int, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                if let person {
                    AvatarView(person: person, size: 46)
                } else {
                    ZStack {
                        Circle().fill(CB.surfaceVariant)
                        Image(systemName: "person.3.fill").font(.system(size: 17)).foregroundStyle(CB.muted)
                    }
                    .frame(width: 46, height: 46)
                }
                VStack(alignment: .leading, spacing: 2) {
                    HStack {
                        Text(title).font(.cb(16, .bold)).foregroundStyle(CB.ink).lineLimit(1)
                        Spacer()
                        if let time {
                            Text(CBDate.formatTime(time)).font(.cb(11)).foregroundStyle(CB.muted)
                        }
                    }
                    HStack {
                        Text(subtitle).font(.cb(14)).foregroundStyle(CB.muted).lineLimit(1)
                        Spacer()
                        if unread > 0 {
                            Text("\(unread)")
                                .font(.cb(11, .bold))
                                .foregroundStyle(CB.inkFixed)
                                .padding(.horizontal, 7)
                                .padding(.vertical, 2)
                                .background(CB.yellowSoft, in: Capsule())
                        }
                    }
                }
            }
            .padding(.horizontal, 6)
            .padding(.vertical, 9)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private var groupSheet: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("New group").font(.cb(21, .heavy)).foregroundStyle(CB.ink)
                Spacer()
                Button {
                    newGroup = false
                } label: {
                    Image(systemName: "xmark").font(.system(size: 15, weight: .semibold)).foregroundStyle(CB.ink)
                }
                .buttonStyle(.plain)
            }
            CBField(label: "Group name", text: $groupName, maxLength: 80)
            Text("Only members can see this chat.").font(.cb(12)).foregroundStyle(CB.muted)
            PrimaryButton(
                title: "Create group",
                fullWidth: true
            ) {
                let title = groupName.trimmingCharacters(in: .whitespaces)
                Task {
                    if let id = await vm.createRoom(title: title) {
                        groupName = ""
                        newGroup = false
                        vm.openChat(peer: nil, room: id)
                    }
                }
            }
            .disabled(groupName.trimmingCharacters(in: .whitespaces).isEmpty || vm.busy)
            if let error = vm.error {
                Text(error).font(.cb(14)).foregroundStyle(CB.error)
            }
            Spacer()
        }
        .padding(20)
        .background(CB.surface.ignoresSafeArea())
        .presentationDetents([.medium, .large])
    }
}

struct ChatView: View {
    @EnvironmentObject var vm: AppModel
    let peer: String?
    let room: String?

    @State private var draft = ""
    @State private var replyTo: String?
    @State private var photoItem: PhotosPickerItem?
    @State private var attachment: UIImage?
    @State private var actionsFor: String?
    @State private var localError = ""

    var body: some View {
        if let state = vm.state {
            content(state: state)
        }
    }

    private func content(state: AppState) -> some View {
        let me = state.me
        let club = state.posts.first { $0.id == room }
        let other = state.person(peer)
        let conversation = state.messages.filter { m in
            if let room { return m.club == room }
            if let peer { return m.club == nil && (m.sender == peer || m.recipient == peer) }
            return false
        }
        let visible = Array(conversation.suffix(60))
        return VStack(spacing: 0) {
            header(state: state, club: club, other: other)
            ScrollViewReader { proxy in
                ScrollView {
                    LazyVStack(spacing: 3) {
                        if visible.isEmpty {
                            EmptyState(text: "Start the conversation.").padding(.horizontal, 4)
                        }
                        ForEach(visible.indices, id: \.self) { index in
                            bubble(
                                message: visible[index],
                                previous: index > 0 ? visible[index - 1] : nil,
                                conversation: conversation,
                                state: state,
                                me: me
                            )
                            .id(visible[index].id)
                        }
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 12)
                }
                .background(CB.surfaceContainer)
                .onAppear {
                    if let last = visible.last { proxy.scrollTo(last.id, anchor: .bottom) }
                    vm.loadReactions(visible.map { $0.id })
                }
                .onChange(of: visible.last?.id) { _ in
                    if let last = visible.last {
                        withAnimation { proxy.scrollTo(last.id, anchor: .bottom) }
                    }
                }
            }
            composer(state: state, club: club, other: other)
        }
        .onChange(of: photoItem) { item in
            guard let item else { return }
            Task {
                if let data = try? await item.loadTransferable(type: Data.self), let image = UIImage(data: data) {
                    attachment = image
                }
            }
        }
    }

    private func header(state: AppState, club: Post?, other: Person?) -> some View {
        HStack(spacing: 10) {
            Button {
                if let peer {
                    vm.openProfile(peer)
                } else if let club, !club.privateGroup {
                    vm.openClub(club)
                }
            } label: {
                HStack(spacing: 10) {
                    if let peer {
                        AvatarView(person: state.person(peer), size: 38)
                    } else {
                        Image(systemName: "person.3.fill")
                            .font(.system(size: 16))
                            .foregroundStyle(CB.ink)
                            .frame(width: 38, height: 38)
                            .background(CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                    }
                    VStack(alignment: .leading, spacing: 1) {
                        Text(club?.title ?? other?.name ?? "Student")
                            .font(.cb(16, .bold)).foregroundStyle(CB.ink).lineLimit(1)
                        Text(headerSubtitle(club: club, state: state))
                            .font(.cb(12)).foregroundStyle(CB.muted)
                    }
                }
            }
            .buttonStyle(.plain)
            Spacer()
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 6)
        .background(CB.surface)
    }

    private func headerSubtitle(club: Post?, state: AppState) -> String {
        guard let club else { return state.hive }
        if club.locked { return "Admins only" }
        if club.privateGroup { return "Private group" }
        return "Club room"
    }

    @ViewBuilder
    private func bubble(message m: Message, previous: Message?, conversation: [Message], state: AppState, me: String) -> some View {
        let mine = m.sender == me
        let newDay = previous == nil || CBDate.dayKey(previous?.time ?? 0) != CBDate.dayKey(m.time)
        let messageReactions = vm.reactions.filter { $0.message == m.id }

        VStack(spacing: 2) {
            if newDay {
                Text(CBDate.formatDate(m.time))
                    .font(.cb(11, .semibold))
                    .foregroundStyle(CB.muted)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 5)
                    .background(CB.surface, in: Capsule())
                    .overlay(Capsule().stroke(CB.border, lineWidth: 1))
                    .padding(.vertical, 6)
            }
            VStack(alignment: mine ? .trailing : .leading, spacing: 2) {
                VStack(alignment: .leading, spacing: 3) {
                    if room != nil {
                        Text(state.name(m.sender))
                            .font(.cb(13, .bold))
                            .foregroundStyle(mine ? CB.inkFixed.opacity(0.75) : CB.purple)
                    }
                    if let announcement = m.announcement, !announcement.isEmpty {
                        Text(announcement).font(.cb(14, .bold)).foregroundStyle(mine ? CB.inkFixed : CB.ink)
                    }
                    if let reply = m.reply, !reply.isEmpty {
                        let quoted = conversation.first { $0.id == reply }?.body ?? "Earlier message"
                        HStack(spacing: 0) {
                            Rectangle().fill(mine ? Color(hex: 0xA07C00) : Color(hex: 0xC99D12)).frame(width: 3)
                            Text(quoted)
                                .font(.cb(12))
                                .foregroundStyle(mine ? CB.inkFixed.opacity(0.85) : CB.muted)
                                .lineLimit(2)
                                .padding(.horizontal, 9)
                                .padding(.vertical, 6)
                        }
                        .fixedSize(horizontal: false, vertical: true)
                        .background(mine ? Color.white.opacity(0.35) : CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                    }
                    if let image = m.image, !image.isEmpty {
                        RemoteImage(url: image)
                            .frame(maxWidth: 240, maxHeight: 220)
                            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                    }
                    if !m.body.isEmpty && (m.audio ?? "").isEmpty {
                        Text(m.body)
                            .font(.cb(15))
                            .foregroundStyle(mine ? CB.inkFixed : CB.ink)
                    }
                    if let document = m.document, !document.isEmpty {
                        Text("PDF attachment · \(document.split(separator: "/").last.map(String.init) ?? "Document")")
                            .font(.cb(12, .semibold))
                            .foregroundStyle(mine ? CB.inkFixed : CB.purple)
                    }
                    HStack(spacing: 3) {
                        Spacer(minLength: 0)
                        Text(CBDate.formatTime(m.time))
                            .font(.system(size: 10))
                            .foregroundStyle(mine ? CB.inkFixed.opacity(0.6) : CB.muted)
                        if mine {
                            Text(m.seen ? "✓✓" : "✓")
                                .font(.system(size: 10, weight: .heavy))
                                .foregroundStyle(m.seen ? Color(hex: 0x165941) : CB.inkFixed.opacity(0.55))
                        }
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(mine ? CB.yellowSoft : CB.surface, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(mine ? Color.clear : CB.border, lineWidth: 1))
                .frame(maxWidth: 300, alignment: mine ? .trailing : .leading)
                .onTapGesture {
                    actionsFor = actionsFor == m.id ? nil : m.id
                }

                if !messageReactions.isEmpty {
                    let grouped = Dictionary(grouping: messageReactions, by: { $0.emoji })
                    HStack(spacing: 2) {
                        ForEach(Array(grouped.keys.sorted()), id: \.self) { emoji in
                            let count = grouped[emoji]?.count ?? 0
                            let owned = grouped[emoji]?.contains { $0.student == me } ?? false
                            Button {
                                vm.react(m.id, emoji)
                            } label: {
                                Text("\(emoji) \(count)")
                                    .font(.cb(12, .semibold))
                                    .foregroundStyle(owned ? CB.inkFixed : CB.muted)
                                    .padding(.horizontal, 6)
                                    .padding(.vertical, 3)
                                    .background(owned ? CB.yellowSoft : Color.clear, in: Capsule())
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 4)
                    .padding(.vertical, 2)
                    .background(CB.surface, in: Capsule())
                    .overlay(Capsule().stroke(CB.border, lineWidth: 1))
                }

                if actionsFor == m.id {
                    HStack(spacing: 4) {
                        Button {
                            replyTo = m.id
                            actionsFor = nil
                        } label: {
                            Label("Reply", systemImage: "arrowshape.turn.up.left.fill")
                                .font(.cb(12, .semibold))
                                .foregroundStyle(CB.muted)
                        }
                        .buttonStyle(.plain)
                        ForEach(["👍", "❤️", "😂", "🎉", "😮", "🙏"], id: \.self) { emoji in
                            Button {
                                vm.react(m.id, emoji)
                                actionsFor = nil
                            } label: {
                                Text(emoji).font(.system(size: 16))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.vertical, 3)
                }
            }
            .frame(maxWidth: .infinity, alignment: mine ? .trailing : .leading)
        }
    }

    @ViewBuilder
    private func composer(state: AppState, club: Post?, other: Person?) -> some View {
        let locked = club != nil && (club?.locked ?? false) && !(club.map { vm.leads($0) } ?? false)
        let isBlocked = (peer != nil) && vm.ownActivity("block", target: peer) != nil
        VStack(spacing: 6) {
            if let replyTo, let quoted = state.messages.first(where: { $0.id == replyTo }) {
                HStack(spacing: 8) {
                    Rectangle().fill(Color(hex: 0xC99D12)).frame(width: 3, height: 28)
                    Image(systemName: "arrowshape.turn.up.left.fill").font(.system(size: 11)).foregroundStyle(CB.muted)
                    Text("Replying to \(quoted.body.prefix(48))")
                        .font(.cb(12)).foregroundStyle(CB.muted).lineLimit(1)
                    Spacer()
                    Button {
                        self.replyTo = nil
                    } label: {
                        Image(systemName: "xmark").font(.system(size: 11, weight: .bold)).foregroundStyle(CB.muted)
                    }
                    .buttonStyle(.plain)
                }
                .padding(.horizontal, 8)
                .padding(.vertical, 6)
                .background(CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            }
            if attachment != nil {
                HStack {
                    Text("Photo selected").font(.cb(12)).foregroundStyle(CB.muted)
                    Spacer()
                    Button {
                        attachment = nil
                        photoItem = nil
                    } label: {
                        Image(systemName: "xmark").font(.system(size: 11, weight: .bold)).foregroundStyle(CB.muted)
                    }
                    .buttonStyle(.plain)
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            }
            if !localError.isEmpty {
                Text(localError).font(.cb(12)).foregroundStyle(CB.error).frame(maxWidth: .infinity, alignment: .leading)
            }
            if let error = vm.error {
                Text(error).font(.cb(12)).foregroundStyle(CB.error).frame(maxWidth: .infinity, alignment: .leading)
            }

            if locked {
                Text("Only admins can send messages in this room.")
                    .font(.cb(14)).foregroundStyle(CB.muted)
                    .frame(maxWidth: .infinity, alignment: .leading)
            } else if isBlocked, let peer {
                SoftButton(title: "Unblock to message") { vm.act("block", target: peer) }
            } else {
                HStack(alignment: .bottom, spacing: 8) {
                    PhotosPicker(selection: $photoItem, matching: .images) {
                        Image(systemName: "photo")
                            .font(.system(size: 18))
                            .foregroundStyle(CB.muted)
                            .frame(width: 38, height: 38)
                    }
                    .buttonStyle(.plain)

                    TextField("Message", text: $draft, axis: .vertical)
                        .font(.cb(15))
                        .foregroundStyle(CB.ink)
                        .lineLimit(1...4)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 9)
                        .background(CB.surface, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).stroke(CB.border, lineWidth: 1))

                    Button {
                        send()
                    } label: {
                        Image(systemName: "paperplane.fill")
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundStyle(.white)
                            .frame(width: 40, height: 40)
                            .background(CB.inkFixed, in: Circle())
                            .opacity(canSend ? 1 : 0.4)
                    }
                    .buttonStyle(.plain)
                    .disabled(!canSend)
                }
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 8)
        .background(CB.surfaceContainer)
    }

    private var canSend: Bool {
        !vm.busy && (!draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || attachment != nil)
    }

    private func send() {
        guard canSend else { return }
        localError = ""
        let text = draft
        let image = attachment
        let reply = replyTo
        Task {
            let ok = await vm.sendMessage(body: text, peer: peer, room: room, reply: reply, image: image)
            if ok {
                draft = ""
                replyTo = nil
                attachment = nil
                photoItem = nil
            } else if let error = vm.error {
                localError = error
                vm.clearError()
            }
        }
    }
}
