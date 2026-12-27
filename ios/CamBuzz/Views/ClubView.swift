import SwiftUI

struct ClubView: View {
    @EnvironmentObject var vm: AppModel
    let clubId: String
    @State private var announceOpen = false
    @State private var headline = ""
    @State private var announcementBody = ""

    @ViewBuilder
    var body: some View {
        if let state = vm.state {
            if let club = state.posts.first(where: { $0.id == clubId }) {
                content(state: state, club: club)
            } else {
                EmptyState(text: "This club is no longer available.").padding(16)
            }
        }
    }

    private func content(state: AppState, club: Post) -> some View {
        let me = state.me
        let joined = vm.joined(club)
        let isLeader = vm.leads(club)
        let members = vm.clubMembers(club)
        let pending = vm.hasMark(club.id, "pending")
        let meeting = CBDate.parse(club.iv("meeting"))

        return ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                CoverView(url: club.image, pic: club.pic)
                    .frame(height: 190)
                    .frame(maxWidth: .infinity)
                    .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))

                VStack(alignment: .leading, spacing: 8) {
                    TagPill(text: club.tag, pic: club.pic)
                    Text(club.title).font(.cb(28, .black)).kerning(-1.2).foregroundStyle(CB.ink)
                    HStack(spacing: 12) {
                        Label("\(members) \(members == 1 ? "member" : "members")", systemImage: "person.2")
                            .font(.cb(13)).foregroundStyle(CB.muted)
                        if let meeting, meeting > CBDate.nowMs() {
                            Label("Next · \(CBDate.formatDateTime(meeting))", systemImage: "calendar")
                                .font(.cb(13)).foregroundStyle(CB.muted)
                        }
                    }
                    if !club.place.isEmpty {
                        Label(club.place, systemImage: "mappin").font(.cb(13)).foregroundStyle(CB.muted)
                    }
                    Text(club.body).font(.cb(16)).foregroundStyle(CB.ink)
                }

                HStack(spacing: 8) {
                    if club.owner == me || joined {
                        SoftButton(title: "Open club chat") { vm.openChat(peer: nil, room: club.id) }
                    }
                    if joined && club.owner != me {
                        SoftButton(title: "Leave club") { vm.toggleMark(club, "join") }
                    } else if pending {
                        SoftButton(title: "Application pending") { vm.toggleMark(club, "join") }
                    } else if !joined {
                        PrimaryButton(title: club.iv("access") == "Approval" ? "Request to join" : "Join club") {
                            vm.toggleMark(club, "join")
                        }
                    }
                    if isLeader {
                        SoftButton(title: "Announce") { announceOpen = true }
                    }
                }

                if let appUrl = club.iv("applicationUrl"), appUrl.hasPrefix("https://"), let url = URL(string: appUrl) {
                    Link("Recruitment form ↗", destination: url).font(.cb(14, .semibold)).foregroundStyle(CB.purple)
                }
                if let resUrl = club.iv("resourcesUrl"), resUrl.hasPrefix("https://"), let url = URL(string: resUrl) {
                    Link("Resource library ↗", destination: url).font(.cb(14, .semibold)).foregroundStyle(CB.purple)
                }

                let events = state.posts.filter { $0.kind == "Events" && $0.iv("organiser") == club.id }
                if !events.isEmpty {
                    SectionHeading(title: "Club events")
                    ForEach(events) { event in PostCard(post: event, compact: true) }
                }

                let related = state.posts.filter { $0.kind == "Hive" && $0.tag.lowercased() == club.tag.lowercased() && !$0.privateGroup }
                if !related.isEmpty {
                    SectionHeading(title: "Related posts")
                    ForEach(related.prefix(5)) { post in PostCard(post: post, compact: true) }
                }
            }
            .padding(.horizontal, 14)
            .padding(.top, 10)
            .padding(.bottom, 28)
        }
        .sheet(isPresented: $announceOpen) {
            announcementSheet(club: club)
        }
    }

    private func announcementSheet(club: Post) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Text("New announcement").font(.cb(21, .heavy)).foregroundStyle(CB.ink)
                    Spacer()
                    Button {
                        announceOpen = false
                    } label: {
                        Image(systemName: "xmark").font(.system(size: 15, weight: .semibold)).foregroundStyle(CB.ink)
                    }
                    .buttonStyle(.plain)
                }
                CBField(label: "Headline", text: $headline, maxLength: 90)
                CBField(label: "Message", text: $announcementBody, multiline: true, maxLength: 1200)
                if let error = vm.error {
                    Text(error).font(.cb(14)).foregroundStyle(CB.error)
                }
                PrimaryButton(title: vm.busy ? "Sending…" : "Post announcement", loading: vm.busy, fullWidth: true) {
                    let h = headline.trimmingCharacters(in: .whitespaces)
                    let b = announcementBody.trimmingCharacters(in: .whitespaces)
                    Task {
                        let ok = await vm.announce(clubId: club.id, headline: h, body: b)
                        if ok {
                            headline = ""
                            announcementBody = ""
                            announceOpen = false
                        }
                    }
                }
            }
            .padding(20)
        }
        .background(CB.surface.ignoresSafeArea())
        .presentationDetents([.large])
    }
}
