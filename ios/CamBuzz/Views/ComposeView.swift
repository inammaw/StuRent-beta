import SwiftUI
import PhotosUI

private let campusBoards = [
    "Lost & Found", "Find a team", "Study library", "Study groups", "Opportunities",
    "Campus directory", "Mentorship", "Polls", "Sports", "Giveaways", "Projects",
    "Carpool", "Questions",
]

private let marketTags = [
    "Textbooks", "Stationery", "Electronics", "Rental", "Services", "Help", "Homework",
    "Assignments", "Research papers", "Calculators", "Lab equipment", "Drawing instruments",
    "Uniforms", "Hostel essentials", "Furniture", "Sports equipment", "Tutoring",
    "Printing", "Project components", "Photography", "Free items", "Other",
]

private let coverOptions: [(String, String)] = [
    ("9", "Workshop"), ("0", "Music"), ("4", "Football"), ("1", "Basketball"), ("5", "Writing"), ("8", "Photography"),
]

struct ComposeView: View {
    @EnvironmentObject var vm: AppModel
    let kind: String
    let board: String
    let editing: String?

    @State private var loaded = false
    @State private var title = ""
    @State private var bodyText = ""
    @State private var tag = ""
    @State private var place = ""
    @State private var pic = 9
    @State private var boardValue = ""
    @State private var location = ""
    @State private var skills = ""
    @State private var resource = ""
    @State private var due = ""
    @State private var options = ""
    @State private var subject = ""
    @State private var reportType = ""
    @State private var startDate: Date? = nil
    @State private var endDate: Date? = nil
    @State private var meeting: Date? = nil
    @State private var status = "Scheduled"
    @State private var organiser = ""
    @State private var applicationUrl = ""
    @State private var resourcesUrl = ""
    @State private var mapUrl = ""
    @State private var access = "Open"
    @State private var listingType = "Selling"
    @State private var price = ""
    @State private var condition = "Good"
    @State private var marketStatus = "Available"
    @State private var pinned = false
    @State private var localError = ""

    @State private var coverItem: PhotosPickerItem?
    @State private var photo2Item: PhotosPickerItem?
    @State private var photo3Item: PhotosPickerItem?
    @State private var coverImage: UIImage?
    @State private var photo2Image: UIImage?
    @State private var photo3Image: UIImage?
    @State private var remove2 = false
    @State private var remove3 = false

    private var editingPost: Post? {
        vm.state?.posts.first { $0.id == editing }
    }

    private var myClubs: [Post] {
        guard let state = vm.state else { return [] }
        return state.posts.filter { $0.kind == "Clubs" && $0.owner == state.me }
    }

    private var me: Person? {
        vm.state?.person(vm.state?.me)
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                coverSection

                if kind == "Market" {
                    HStack(spacing: 10) {
                        productPhotoBox(
                            label: "Photo 2",
                            picker: $photo2Item,
                            picked: photo2Image,
                            existing: remove2 ? nil : editingPost?.gallery.first
                        ) {
                            remove2 = true
                            photo2Image = nil
                            photo2Item = nil
                        }
                        productPhotoBox(
                            label: "Photo 3",
                            picker: $photo3Item,
                            picked: photo3Image,
                            existing: remove3 ? nil : (editingPost?.gallery.count ?? 0) > 1 ? editingPost?.gallery[1] : nil
                        ) {
                            remove3 = true
                            photo3Image = nil
                            photo3Item = nil
                        }
                    }
                }

                if kind != "Hive" && coverImage == nil {
                    SelectField(label: "Default cover (used without a photo)", value: "\(pic)", options: coverOptions) { value in
                        pic = Int(value) ?? 9
                    }
                }

                if kind == "Hive" {
                    SelectField(label: "Board", value: boardValue, options: [("", "No board")] + campusBoards.map { ($0, $0) }) { boardValue = $0 }
                    if !boardValue.isEmpty {
                        boardFields
                    }
                    if me?.official == true {
                        Toggle(isOn: $pinned) {
                            Text("Pin official announcement").font(.cb(14)).foregroundStyle(CB.ink)
                        }
                        .tint(CB.yellow)
                    }
                }

                CBField(label: "Title", text: $title, maxLength: 95)

                if kind == "Market" {
                    SelectField(label: "Category", value: tag, options: marketTags.map { ($0, $0) }) { tag = $0 }
                    SelectField(label: "Listing type", value: listingType, options: ["Selling", "Renting", "Service", "Wanted"].map { ($0, $0) }) { listingType = $0 }
                    CBField(
                        label: priceLabel,
                        text: Binding(get: { price }, set: { price = String($0.filter { $0.isNumber }.prefix(7)) }),
                        keyboard: .numberPad
                    )
                    if listingType == "Selling" || listingType == "Renting" {
                        SelectField(label: "Condition", value: condition, options: ["New", "Good", "Worn", "Service"].map { ($0, $0) }) { condition = $0 }
                    }
                    SelectField(label: "Availability", value: marketStatus, options: ["Available", "Reserved", "Sold"].map { ($0, $0) }) { marketStatus = $0 }
                    CBField(label: "Pickup or exchange terms", text: $place, maxLength: 100)
                } else {
                    CBField(label: "Category", placeholder: "Sports, books, scribes…", text: $tag, maxLength: 32)
                }

                if kind == "Clubs" {
                    CBField(label: "Club recruitment form (https://…)", text: $applicationUrl, keyboard: .URL, capitalization: .never, maxLength: 300)
                    CBField(label: "Public resource library (https://…)", text: $resourcesUrl, keyboard: .URL, capitalization: .never, maxLength: 300)
                    CBDateField(label: "Next meeting (optional)", date: $meeting)
                    SelectField(label: "Recruitment", value: access, options: ["Open", "Approval", "Closed"].map { ($0, $0) }) { access = $0 }
                    CBField(label: "Location", text: $place, maxLength: 100)
                }

                if kind == "Events" {
                    SelectField(
                        label: "Host club",
                        value: organiser,
                        options: [("", "Independent event")] + myClubs.map { ($0.id, $0.title) }
                    ) { organiser = $0 }
                    CBField(label: "Registration form (https://…)", text: $applicationUrl, keyboard: .URL, capitalization: .never, maxLength: 300)
                    CBField(label: "Venue map link (https://…)", text: $mapUrl, keyboard: .URL, capitalization: .never, maxLength: 300)
                    CBDateField(label: "Starts", date: $startDate, clearable: false)
                    CBDateField(label: "Ends (optional)", date: $endDate)
                    SelectField(label: "Status", value: status, options: [("Scheduled", "Scheduled"), ("Cancelled", "Cancelled")]) { status = $0 }
                    CBField(label: "Location", text: $place, maxLength: 100)
                }

                CBField(label: "Description", text: $bodyText, multiline: true, maxLength: 1800)

                if !localError.isEmpty {
                    Text(localError).font(.cb(14)).foregroundStyle(CB.error)
                }
                if let error = vm.error {
                    Text(error).font(.cb(14)).foregroundStyle(CB.error)
                }

                PrimaryButton(
                    title: vm.busy ? "Publishing…" : (editing != nil ? "Save changes" : "Publish"),
                    loading: vm.busy,
                    fullWidth: true
                ) {
                    publish()
                }
                .padding(.top, 4)
            }
            .padding(16)
            .padding(.bottom, 24)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .background(CB.bg)
        .onAppear {
            if !loaded {
                loaded = true
                if boardValue.isEmpty { boardValue = board }
                if let post = editingPost { populate(post) }
            }
        }
        .onChange(of: coverItem) { item in
            Task {
                if let item, let data = try? await item.loadTransferable(type: Data.self), let image = UIImage(data: data) {
                    coverImage = image
                }
            }
        }
        .onChange(of: photo2Item) { item in
            Task {
                if let item, let data = try? await item.loadTransferable(type: Data.self), let image = UIImage(data: data) {
                    photo2Image = image
                    remove2 = false
                }
            }
        }
        .onChange(of: photo3Item) { item in
            Task {
                if let item, let data = try? await item.loadTransferable(type: Data.self), let image = UIImage(data: data) {
                    photo3Image = image
                    remove3 = false
                }
            }
        }
    }

    private var priceLabel: String {
        switch listingType {
        case "Renting": return "Daily rental in ₹"
        case "Wanted": return "Budget in ₹"
        case "Service": return "Rate in ₹"
        default: return "Price in ₹ (optional for exchanges)"
        }
    }

    private var coverSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            Group {
                if let coverImage {
                    Image(uiImage: coverImage).resizable().scaledToFill()
                } else {
                    CoverView(url: editingPost?.image, pic: pic)
                }
            }
            .frame(maxWidth: .infinity)
            .frame(height: 170)
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

            PhotosPicker(selection: $coverItem, matching: .images) {
                Text(coverButtonTitle)
                    .font(.cb(14, .bold))
                    .foregroundStyle(CB.ink)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 9)
                    .background(CB.surfaceVariant, in: Capsule())
            }
            .buttonStyle(.plain)
            Text("JPEG, PNG or WebP · Up to 8 MB").font(.cb(12)).foregroundStyle(CB.muted)
        }
        .padding(10)
        .background(CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
    }

    private var coverButtonTitle: String {
        let hasCover = coverImage != nil || (editingPost?.image ?? "").isEmpty == false
        switch kind {
        case "Events": return hasCover ? "Change poster" : "Add event poster"
        case "Clubs": return hasCover ? "Change image" : "Add club image"
        case "Market": return hasCover ? "Change photo" : "Add product photo"
        default: return hasCover ? "Change post image" : "Add post image"
        }
    }

    @ViewBuilder
    private var boardFields: some View {
        if boardValue == "Polls" {
            CBField(label: "Choices (one per line, 2–6)", text: $options, multiline: true, maxLength: 1000)
            CBField(label: "Close poll after (optional) YYYY-MM-DD", placeholder: "2027-01-31", text: $due, keyboard: .numbersAndPunctuation, capitalization: .never, maxLength: 10)
        } else {
            if boardValue == "Lost & Found" {
                SelectField(label: "Report type", value: reportType, options: [("Lost", "Lost"), ("Found", "Found")]) { reportType = $0 }
                CBField(label: "Location", text: $location, maxLength: 100)
            }
            if ["Find a team", "Study groups", "Projects", "Sports", "Carpool", "Giveaways", "Mentorship", "Opportunities"].contains(boardValue) {
                CBField(label: "Skills or requirements", text: $skills, maxLength: 120)
            }
            if ["Study library", "Study groups", "Campus directory", "Opportunities", "Mentorship", "Questions"].contains(boardValue) {
                CBField(label: "Subject", text: $subject, maxLength: 100)
            }
            CBField(label: "External resource link (https://…)", text: $resource, keyboard: .URL, capitalization: .never, maxLength: 300)
            CBField(label: "Close or due date (optional) YYYY-MM-DD", placeholder: "2027-01-31", text: $due, keyboard: .numbersAndPunctuation, capitalization: .never, maxLength: 10)
        }
    }

    @ViewBuilder
    private func productPhotoBox(label: String, picker: Binding<PhotosPickerItem?>, picked: UIImage?, existing: String?, onRemove: @escaping () -> Void) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Group {
                if let picked {
                    Image(uiImage: picked).resizable().scaledToFill()
                } else if let existing, !existing.isEmpty {
                    RemoteImage(url: existing)
                } else {
                    ZStack {
                        CB.surfaceVariant
                        Text(label).font(.cb(12, .semibold)).foregroundStyle(CB.muted)
                    }
                }
            }
            .frame(maxWidth: .infinity)
            .frame(height: 92)
            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))

            HStack {
                PhotosPicker(selection: picker, matching: .images) {
                    Text((picked != nil || existing != nil) ? "Change" : "Add")
                        .font(.cb(13, .bold)).foregroundStyle(CB.ink)
                }
                .buttonStyle(.plain)
                Spacer()
                if picked != nil || existing != nil {
                    Button("Remove", action: onRemove)
                        .font(.cb(13, .semibold)).foregroundStyle(CB.error).buttonStyle(.plain)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(8)
        .background(CB.surfaceVariant, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    }

    private func populate(_ post: Post) {
        let info = post.info
        title = post.title
        bodyText = post.body
        tag = post.tag
        place = post.place
        pic = post.pic
        boardValue = info["board"] ?? board
        location = info["location"] ?? ""
        skills = info["skills"] ?? ""
        resource = info["resource"] ?? ""
        due = info["due"] ?? ""
        options = info["options"] ?? ""
        subject = info["subject"] ?? ""
        reportType = info["reportType"] ?? ""
        status = info["status"] ?? "Scheduled"
        organiser = info["organiser"] ?? ""
        applicationUrl = info["applicationUrl"] ?? ""
        resourcesUrl = info["resourcesUrl"] ?? ""
        mapUrl = info["mapUrl"] ?? ""
        access = info["access"] ?? "Open"
        listingType = info["listingType"] ?? "Selling"
        price = info["price"] ?? ""
        condition = info["condition"] ?? "Good"
        marketStatus = info["status"] ?? "Available"
        pinned = info["pinned"] == "true" || info["pinned"] == "1"
        if post.start > 0 { startDate = Date(timeIntervalSince1970: Double(post.start) / 1000) }
        if let end = CBDate.parse(info["end"]) { endDate = Date(timeIntervalSince1970: Double(end) / 1000) }
        if let meet = CBDate.parse(info["meeting"]) { meeting = Date(timeIntervalSince1970: Double(meet) / 1000) }
    }

    private func publish() {
        localError = ""
        let titleText = title.trimmingCharacters(in: .whitespaces)
        let bodyValue = bodyText.trimmingCharacters(in: .whitespaces)
        let tagText = tag.trimmingCharacters(in: .whitespaces)
        if titleText.isEmpty || bodyValue.isEmpty || tagText.isEmpty {
            localError = "Complete the required fields."
            return
        }
        var fields = AppModel.RawFields()
        fields["title"] = titleText
        fields["body"] = bodyValue
        fields["tag"] = tagText

        if kind == "Hive" {
            if !boardValue.isEmpty {
                fields["board"] = boardValue
                if boardValue == "Polls" {
                    let list = options.split(separator: "\n").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
                    if list.count < 2 || list.count > 6 || list.contains(where: { $0.count > 64 }) || Set(list).count != list.count {
                        localError = "Enter 2–6 distinct choices up to 64 characters each."
                        return
                    }
                    fields["options"] = list.joined(separator: "\n")
                }
                if !location.trimmingCharacters(in: .whitespaces).isEmpty { fields["location"] = location.trimmingCharacters(in: .whitespaces) }
                if !skills.trimmingCharacters(in: .whitespaces).isEmpty { fields["skills"] = skills.trimmingCharacters(in: .whitespaces) }
                if !subject.trimmingCharacters(in: .whitespaces).isEmpty { fields["subject"] = subject.trimmingCharacters(in: .whitespaces) }
                if !reportType.isEmpty { fields["reportType"] = reportType }
                let res = resource.trimmingCharacters(in: .whitespaces)
                if !res.isEmpty {
                    if !res.hasPrefix("https://") { localError = "Enter an HTTPS link."; return }
                    fields["resource"] = res
                }
                let dueText = due.trimmingCharacters(in: .whitespaces)
                if !dueText.isEmpty { fields["due"] = dueText }
            }
            if me?.official == true && pinned { fields["pinned"] = "1" }
        } else {
            let placeText = place.trimmingCharacters(in: .whitespaces)
            if placeText.isEmpty { localError = "Complete the required fields."; return }
            fields["place"] = placeText
            fields["pic"] = "\(pic)"
        }

        switch kind {
        case "Events":
            guard let start = startDate else { localError = "Choose a future date."; return }
            if start.timeIntervalSince1970 * 1000 <= Double(CBDate.nowMs()) {
                localError = "Choose a future date."
                return
            }
            if let end = endDate, end <= start {
                localError = "End must follow start."
                return
            }
            fields.startDate = start
            fields.endDate = endDate
            fields["status"] = status
            if !organiser.isEmpty { fields["organiser"] = organiser }
            let app = applicationUrl.trimmingCharacters(in: .whitespaces)
            if !app.isEmpty {
                if !app.hasPrefix("https://") { localError = "Enter an HTTPS link for the registration form."; return }
                fields["applicationUrl"] = app
            }
            let map = mapUrl.trimmingCharacters(in: .whitespaces)
            if !map.isEmpty {
                if !map.hasPrefix("https://") { localError = "Enter an HTTPS link for the venue map."; return }
                fields["mapUrl"] = map
            }
        case "Clubs":
            fields["access"] = access
            if let meeting { fields.meetingDate = meeting }
            let app = applicationUrl.trimmingCharacters(in: .whitespaces)
            if !app.isEmpty {
                if !app.hasPrefix("https://") { localError = "Enter an HTTPS link for the recruitment form."; return }
                fields["applicationUrl"] = app
            }
            let res = resourcesUrl.trimmingCharacters(in: .whitespaces)
            if !res.isEmpty {
                if !res.hasPrefix("https://") { localError = "Enter an HTTPS link for the resource library."; return }
                fields["resourcesUrl"] = res
            }
        case "Market":
            fields["listingType"] = listingType
            fields["marketCategory"] = tag
            if !price.isEmpty { fields["price"] = price }
            if listingType == "Selling" || listingType == "Renting" { fields["condition"] = condition }
            fields["status"] = marketStatus
            if remove2 && photo2Image == nil { fields["removephoto2"] = "1" }
            if remove3 && photo3Image == nil { fields["removephoto3"] = "1" }
        default:
            break
        }

        if let post = editingPost, kind != "Hive", coverImage == nil, pic != post.pic {
            fields["coverChanged"] = "1"
        }

        var images: [String: UIImage?] = ["image": coverImage]
        if kind == "Market" {
            images["photo2"] = photo2Image
            images["photo3"] = photo3Image
        }

        let editingPost = self.editingPost
        Task {
            let ok = await vm.publishPost(kind: kind, fields: fields, images: images, editing: editingPost)
            guard ok else { return }
            switch kind {
            case "Market":
                vm.setMarketMode("Sell")
                vm.tab("Market")
            case "Events":
                vm.eventView = status == "Cancelled" ? "Cancelled" : "Upcoming"
                vm.tab("Events")
            case "Clubs":
                if editingPost != nil { vm.back() } else { vm.tab("Clubs") }
            default:
                vm.tab("Hive")
            }
        }
    }
}
