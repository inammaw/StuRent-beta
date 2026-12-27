import Foundation

typealias JSON = [String: Any]

private func isNullValue(_ value: Any?) -> Bool {
    value == nil || value is NSNull
}

/// Turns a JSON value into text. Numbers and booleans become strings, like the Android app.
func anyString(_ value: Any?) -> String? {
    guard let value, !(value is NSNull) else { return nil }
    if let text = value as? String { return text.isEmpty ? nil : text }
    if let number = value as? NSNumber {
        if CFGetTypeID(number) == CFBooleanGetTypeID() {
            return number.boolValue ? "true" : "false"
        }
        return number.stringValue
    }
    return nil
}

extension Dictionary where Key == String, Value == Any {
    func str(_ key: String) -> String? { anyString(self[key]) }
    func raw(_ key: String) -> String { anyString(self[key]) ?? "" }

    func bool(_ key: String) -> Bool {
        guard let value = self[key], !(value is NSNull) else { return false }
        if let number = value as? NSNumber {
            if CFGetTypeID(number) == CFBooleanGetTypeID() { return number.boolValue }
            return number.intValue != 0
        }
        if let text = value as? String {
            return text == "true" || text == "1" || text.lowercased() == "yes"
        }
        return false
    }

    func lng(_ key: String) -> Int64 {
        guard let value = self[key], !(value is NSNull) else { return 0 }
        if let number = value as? NSNumber { return number.int64Value }
        if let text = value as? String { return Int64(text) ?? 0 }
        return 0
    }

    func num(_ key: String) -> Int { Int(lng(key)) }
    func obj(_ key: String) -> JSON? { self[key] as? JSON }
    func arr(_ key: String) -> [Any] { self[key] as? [Any] ?? [] }

    func stringMap() -> [String: String] {
        var out: [String: String] = [:]
        for (key, value) in self {
            if value is JSON || value is [Any] || value is NSNull { continue }
            if let text = anyString(value) { out[key] = text }
        }
        return out
    }
}

func stringMapToJson(_ map: [String: String]) -> JSON {
    var out: JSON = [:]
    for (key, value) in map { out[key] = value }
    return out
}

// MARK: - Models

struct Person: Identifiable, Equatable {
    let id: String
    var name: String = "Student"
    var username: String? = nil
    var avatar: String? = nil
    var details: [String: String] = [:]
    var official: Bool = false
    var alumniYear: Int? = nil
    var studentVerified: Bool = false
}

func parsePerson(_ o: JSON) -> Person {
    Person(
        id: o.raw("id"),
        name: o.str("name") ?? "Student",
        username: o.str("username"),
        avatar: o.str("avatar"),
        details: o.obj("details")?.stringMap() ?? [:],
        official: o.bool("official"),
        alumniYear: o.obj("alumni_year") != nil ? o.num("alumni_year") : (isNullValue(o["alumni_year"]) ? nil : o.num("alumni_year")),
        studentVerified: o.bool("student_verified")
    )
}

struct Post: Identifiable, Equatable {
    let id: String
    var owner: String = ""
    var kind: String = ""
    var title: String = ""
    var body: String = ""
    var tag: String = ""
    var place: String = ""
    var start: Int64 = 0
    var created: Int64 = 0
    var pic: Int = 9
    var image: String? = nil
    var gallery: [String] = []
    var spotlight: String? = nil
    var privateGroup: Bool = false
    var locked: Bool = false
    var info: [String: String] = [:]

    func iv(_ key: String) -> String? {
        guard let v = info[key], !v.isEmpty else { return nil }
        return v
    }

    func finishTime() -> Int64 {
        if let end = iv("end"), let parsed = CBDate.parse(end), parsed > 0 { return parsed }
        return start + 3_600_000
    }

    func eventStatus(now: Int64 = CBDate.nowMs()) -> String {
        if iv("status") == "Cancelled" { return "Cancelled" }
        if start > now { return "Upcoming" }
        return finishTime() > now ? "Live now" : "Past"
    }
}

func parsePost(_ o: JSON) -> Post {
    var gallery: [String] = []
    for item in o.arr("gallery") {
        if let s = item as? String, !s.isEmpty { gallery.append(s) }
    }
    return Post(
        id: o.raw("id"),
        owner: o.raw("owner"),
        kind: o.raw("kind"),
        title: o.raw("title"),
        body: o.raw("body"),
        tag: o.raw("tag"),
        place: o.raw("place"),
        start: o.lng("start"),
        created: o.lng("created"),
        pic: o["pic"] == nil ? 9 : o.num("pic"),
        image: o.str("image"),
        gallery: gallery,
        spotlight: o.str("spotlight"),
        privateGroup: o.bool("privateGroup"),
        locked: o.bool("locked"),
        info: o.obj("info")?.stringMap() ?? [:]
    )
}

struct Message: Identifiable, Equatable {
    let id: String
    var sender: String = ""
    var body: String = ""
    var time: Int64 = 0
    var seen: Bool = false
    var recipient: String? = nil
    var club: String? = nil
    var announcement: String? = nil
    var image: String? = nil
    var document: String? = nil
    var audio: String? = nil
    var reply: String? = nil
}

func parseMessage(_ o: JSON) -> Message {
    Message(
        id: o.raw("id"),
        sender: o.raw("sender"),
        body: o.raw("body"),
        time: o.lng("time"),
        seen: o.bool("seen"),
        recipient: o.str("recipient"),
        club: o.str("club"),
        announcement: o.str("announcement"),
        image: o.str("image"),
        document: o.str("document"),
        audio: o.str("audio"),
        reply: o.str("reply")
    )
}

struct Mark: Equatable {
    var uid: String = ""
    var post: String = ""
    var kind: String = ""
    var role: String? = nil
    var time: Int64 = 0
}

func parseMark(_ o: JSON) -> Mark {
    Mark(uid: o.raw("uid"), post: o.raw("post"), kind: o.raw("kind"), role: o.str("role"), time: o.lng("time"))
}

struct Activity: Identifiable, Equatable {
    let id: String
    var actor: String = ""
    var target: String? = nil
    var post: String? = nil
    var kind: String = ""
    var body: String = ""
    var createdAt: String = ""
    var parent: String? = nil
}

func parseActivity(_ o: JSON) -> Activity {
    Activity(
        id: o.raw("id"),
        actor: o.raw("actor"),
        target: o.str("target"),
        post: o.str("post"),
        kind: o.raw("kind"),
        body: o.raw("body"),
        createdAt: o.str("created_at") ?? "",
        parent: o.str("parent")
    )
}

struct MarketRequest: Identifiable, Equatable {
    let id: String
    var postId: String = ""
    var requesterId: String = ""
    var note: String = ""
    var status: String = ""
    var rating: Int? = nil
    var completedAt: String? = nil
    var updatedAt: String? = nil
    var createdAt: String = ""
}

func parseRequest(_ o: JSON) -> MarketRequest {
    MarketRequest(
        id: o.raw("id"),
        postId: o.raw("post_id"),
        requesterId: o.raw("requester_id"),
        note: o.raw("note"),
        status: o.raw("status"),
        rating: isNullValue(o["rating"]) ? nil : o.num("rating"),
        completedAt: o.str("completed_at"),
        updatedAt: o.str("updated_at"),
        createdAt: o.str("created_at") ?? ""
    )
}

struct College: Identifiable, Equatable {
    let id: String
    var name: String
    var city: String?
}

struct Admission: Equatable {
    var status: String = "new"
    var college: String? = nil
    var collegeName: String? = nil
    var colleges: [College] = []
}

func parseAdmission(_ o: JSON) -> Admission {
    var colleges: [College] = []
    for item in o.arr("colleges") {
        guard let c = item as? JSON else { continue }
        colleges.append(College(id: c.raw("id"), name: c.raw("name"), city: c.str("city")))
    }
    return Admission(
        status: o.str("status") ?? "new",
        college: o.str("college"),
        collegeName: o.str("collegeName"),
        colleges: colleges
    )
}

struct AppState: Equatable {
    var me: String = ""
    var hive: String = ""
    var demo: Bool = false
    var media: Bool = false
    var seen: Int64 = 0
    var admin: Bool = false
    var people: [Person] = []
    var posts: [Post] = []
    var messages: [Message] = []
    var marks: [Mark] = []
    var activity: [Activity] = []
    var requests: [MarketRequest] = []
    var privateFields: [String: String] = [:]
    var more: Bool = false
    var pending: [String] = []
    var enroll: Bool = false
    var admission: Admission? = nil

    func person(_ id: String?) -> Person? {
        guard let id else { return nil }
        return people.first { $0.id == id }
    }

    func name(_ id: String?) -> String {
        person(id)?.name ?? "Student"
    }
}

func parseState(_ o: JSON) -> AppState {
    let people = o.arr("people").compactMap { ($0 as? JSON).map(parsePerson) }
    let posts = o.arr("posts").compactMap { ($0 as? JSON).map(parsePost) }
    let messages = o.arr("messages").compactMap { ($0 as? JSON).map(parseMessage) }
    let marks = o.arr("marks").compactMap { ($0 as? JSON).map(parseMark) }
    let activity = o.arr("activity").compactMap { ($0 as? JSON).map(parseActivity) }
    let requests = o.arr("requests").compactMap { ($0 as? JSON).map(parseRequest) }
    let pending = o.arr("pending").compactMap { $0 as? String }
    return AppState(
        me: o.raw("me"),
        hive: o.raw("hive"),
        demo: o.bool("demo"),
        media: o.bool("media"),
        seen: o.lng("seen"),
        admin: o.bool("admin"),
        people: people,
        posts: posts,
        messages: messages,
        marks: marks,
        activity: activity,
        requests: requests,
        privateFields: o.obj("privateFields")?.stringMap() ?? [:],
        more: o.bool("more"),
        pending: pending,
        enroll: o.bool("enroll"),
        admission: o.obj("application").map(parseAdmission)
    )
}

func mergePages(_ pages: [AppState]) -> AppState {
    guard var first = pages.first else { return AppState() }
    if pages.count == 1 { return first }

    func unique<T>(_ rows: [T], by key: (T) -> String) -> [T] {
        var seen = Set<String>()
        var out: [T] = []
        for row in rows where seen.insert(key(row)).inserted { out.append(row) }
        return out
    }

    var marksByKey: [String: Mark] = [:]
    for page in pages {
        for mark in page.marks { marksByKey["\(mark.post)/\(mark.uid)/\(mark.kind)"] = mark }
    }
    let mergedMessages = Array(unique(pages.flatMap { $0.messages.reversed() }, by: { $0.id }).reversed())

    first.more = false
    first.pending = []
    first.people = unique(pages.flatMap { $0.people }, by: { $0.id })
    first.posts = unique(pages.flatMap { $0.posts }, by: { $0.id })
    first.activity = unique(pages.flatMap { $0.activity }, by: { $0.id })
    first.requests = unique(pages.flatMap { $0.requests }, by: { $0.id })
    first.messages = mergedMessages
    first.marks = Array(marksByKey.values)
    return first
}

// MARK: - Dates

enum CBDate {
    static func nowMs() -> Int64 { Int64(Date().timeIntervalSince1970 * 1000) }

    private static let isoFull: ISO8601DateFormatter = {
        let f = ISO8601DateFormatter()
        f.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return f
    }()

    private static let isoPlain: ISO8601DateFormatter = {
        let f = ISO8601DateFormatter()
        f.formatOptions = [.withInternetDateTime]
        return f
    }()

    private static let localParser: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "yyyy-MM-dd'T'HH:mm:ss"
        return f
    }()

    static func parse(_ value: String?) -> Int64? {
        let raw = (value ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        if raw.isEmpty { return nil }
        if let d = isoFull.date(from: raw) { return Int64(d.timeIntervalSince1970 * 1000) }
        if let d = isoPlain.date(from: raw) { return Int64(d.timeIntervalSince1970 * 1000) }
        if let d = localParser.date(from: String(raw.prefix(19))) { return Int64(d.timeIntervalSince1970 * 1000) }
        return nil
    }

    static func iso(_ date: Date) -> String { isoPlain.string(from: date) }
    static func isoNow() -> String { isoPlain.string(from: Date()) }

    private static let dateFmt: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US")
        f.dateFormat = "d MMM yyyy"
        return f
    }()

    private static let dateTimeFmt: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US")
        f.dateFormat = "d MMM yyyy, h:mm a"
        return f
    }()

    private static let timeFmt: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US")
        f.dateFormat = "h:mm a"
        return f
    }()

    private static let monthFmt: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US")
        f.dateFormat = "MMM"
        return f
    }()

    private static let dayKeyFmt: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "yyyy-MM-dd"
        return f
    }()

    static func formatDate(_ ms: Int64) -> String {
        if ms <= 0 { return "" }
        return dateFmt.string(from: Date(timeIntervalSince1970: Double(ms) / 1000))
    }

    static func formatDateTime(_ ms: Int64) -> String {
        if ms <= 0 { return "" }
        return dateTimeFmt.string(from: Date(timeIntervalSince1970: Double(ms) / 1000))
    }

    static func formatTime(_ ms: Int64) -> String {
        if ms <= 0 { return "" }
        return timeFmt.string(from: Date(timeIntervalSince1970: Double(ms) / 1000))
    }

    static func monthShort(_ ms: Int64) -> String {
        monthFmt.string(from: Date(timeIntervalSince1970: Double(ms) / 1000))
    }

    static func dayOfMonth(_ ms: Int64) -> Int {
        Calendar.current.component(.day, from: Date(timeIntervalSince1970: Double(ms) / 1000))
    }

    static func dayKey(_ ms: Int64) -> String {
        dayKeyFmt.string(from: Date(timeIntervalSince1970: Double(ms) / 1000))
    }

    static func todayKey() -> String {
        dayKeyFmt.string(from: Date())
    }
}
