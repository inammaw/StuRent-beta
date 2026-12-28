package com.cambuzz.app.data

import org.json.JSONArray
import org.json.JSONObject

fun JSONObject.str(key: String): String? {
    if (!has(key) || isNull(key)) return null
    val v = opt(key) ?: return null
    if (v == JSONObject.NULL) return null
    return v.toString().takeIf { it.isNotEmpty() }
}

fun JSONObject.bool(key: String): Boolean = if (!has(key) || isNull(key)) false else optBoolean(key)
fun JSONObject.lng(key: String): Long = if (!has(key) || isNull(key)) 0L else optLong(key)
fun JSONObject.num(key: String): Int = if (!has(key) || isNull(key)) 0 else optInt(key)
fun JSONObject.obj(key: String): JSONObject? = if (!has(key) || isNull(key)) null else optJSONObject(key)
fun JSONObject.arr(key: String): JSONArray = if (!has(key) || isNull(key)) JSONArray() else (optJSONArray(key) ?: JSONArray())

fun JSONObject.stringMap(): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    val it = keys()
    while (it.hasNext()) {
        val k = it.next()
        val v = opt(k)
        if (v == null || v == JSONObject.NULL) continue
        if (v is JSONObject || v is JSONArray) continue
        out[k] = v.toString()
    }
    return out
}

fun stringMapToJson(map: Map<String, String>): JSONObject {
    val o = JSONObject()
    map.forEach { (k, v) -> o.put(k, v) }
    return o
}

data class Person(
    val id: String,
    val name: String,
    val username: String? = null,
    val avatar: String? = null,
    val details: Map<String, String> = emptyMap(),
    val official: Boolean = false,
    val alumniYear: Int? = null,
    val studentVerified: Boolean = false,
)

fun parsePerson(o: JSONObject) = Person(
    id = o.optString("id"),
    name = o.str("name") ?: "Student",
    username = o.str("username"),
    avatar = o.str("avatar"),
    details = o.obj("details")?.stringMap() ?: emptyMap(),
    official = o.bool("official"),
    alumniYear = if (o.has("alumni_year") && !o.isNull("alumni_year")) o.optInt("alumni_year") else null,
    studentVerified = o.bool("student_verified"),
)

data class Post(
    val id: String,
    val owner: String,
    val kind: String,
    val title: String,
    val body: String,
    val tag: String,
    val place: String,
    val start: Long,
    val created: Long,
    val pic: Int,
    val image: String?,
    val gallery: List<String>,
    val spotlight: String?,
    val privateGroup: Boolean,
    val locked: Boolean,
    val info: Map<String, String>,
) {
    fun iv(key: String): String? = info[key]?.takeIf { it.isNotEmpty() }
    fun finishTime(): Long {
        val end = iv("end")
        if (!end.isNullOrEmpty()) {
            val parsed = parseIso(end)
            if (parsed > 0) return parsed
        }
        return start + 3600000L
    }
    fun eventStatus(now: Long): String {
        if (iv("status") == "Cancelled") return "Cancelled"
        if (start > now) return "Upcoming"
        return if (finishTime() > now) "Live now" else "Past"
    }
}

fun parsePost(o: JSONObject): Post {
    val gallery = mutableListOf<String>()
    val g = o.arr("gallery")
    for (i in 0 until g.length()) {
        val s = g.optString(i)
        if (s.isNotEmpty()) gallery.add(s)
    }
    return Post(
        id = o.optString("id"),
        owner = o.optString("owner"),
        kind = o.optString("kind"),
        title = o.str("title") ?: "",
        body = o.str("body") ?: "",
        tag = o.str("tag") ?: "",
        place = o.str("place") ?: "",
        start = o.lng("start"),
        created = o.lng("created"),
        pic = o.num("pic"),
        image = o.str("image"),
        gallery = gallery,
        spotlight = o.str("spotlight"),
        privateGroup = o.bool("privateGroup"),
        locked = o.bool("locked"),
        info = o.obj("info")?.stringMap() ?: emptyMap(),
    )
}

data class Message(
    val id: String,
    val sender: String,
    val body: String,
    val time: Long,
    val seen: Boolean,
    val recipient: String?,
    val club: String?,
    val announcement: String?,
    val image: String?,
    val document: String?,
    val audio: String?,
    val reply: String?,
    val local: Boolean = false,
    val pending: Boolean = false,
    val failed: Boolean = false,
)

fun parseMessage(o: JSONObject) = Message(
    id = o.optString("id"),
    sender = o.optString("sender"),
    body = o.str("body") ?: "",
    time = o.lng("time"),
    seen = o.bool("seen"),
    recipient = o.str("recipient"),
    club = o.str("club"),
    announcement = o.str("announcement"),
    image = o.str("image"),
    document = o.str("document"),
    audio = o.str("audio"),
    reply = o.str("reply"),
)

data class Mark(
    val uid: String,
    val post: String,
    val kind: String,
    val role: String?,
    val time: Long,
)

fun parseMark(o: JSONObject) = Mark(
    uid = o.optString("uid"),
    post = o.optString("post"),
    kind = o.optString("kind"),
    role = o.str("role"),
    time = o.lng("time"),
)

data class Activity(
    val id: String,
    val actor: String,
    val target: String?,
    val post: String?,
    val kind: String,
    val body: String,
    val createdAt: String,
    val parent: String?,
)

fun parseActivity(o: JSONObject) = Activity(
    id = o.optString("id"),
    actor = o.optString("actor"),
    target = o.str("target"),
    post = o.str("post"),
    kind = o.optString("kind"),
    body = o.str("body") ?: "",
    createdAt = o.str("created_at") ?: "",
    parent = o.str("parent"),
)

data class MarketRequest(
    val id: String,
    val postId: String,
    val requesterId: String,
    val note: String,
    val status: String,
    val rating: Int?,
    val completedAt: String?,
    val updatedAt: String?,
    val createdAt: String,
)

fun parseRequest(o: JSONObject) = MarketRequest(
    id = o.optString("id"),
    postId = o.optString("post_id"),
    requesterId = o.optString("requester_id"),
    note = o.str("note") ?: "",
    status = o.optString("status"),
    rating = if (o.has("rating") && !o.isNull("rating")) o.optInt("rating") else null,
    completedAt = o.str("completed_at"),
    updatedAt = o.str("updated_at"),
    createdAt = o.str("created_at") ?: "",
)

data class College(val id: String, val name: String, val city: String?)

data class Admission(
    val status: String,
    val college: String?,
    val collegeName: String?,
    val colleges: List<College>,
)

fun parseAdmission(o: JSONObject): Admission {
    val colleges = mutableListOf<College>()
    val arr = o.arr("colleges")
    for (i in 0 until arr.length()) {
        val c = arr.optJSONObject(i) ?: continue
        colleges.add(College(c.optString("id"), c.str("name") ?: "", c.str("city")))
    }
    return Admission(
        status = o.str("status") ?: "new",
        college = o.str("college"),
        collegeName = o.str("collegeName"),
        colleges = colleges,
    )
}

data class Entry(
    val id: String,
    val label: String,
    val section: String,
    val data: Map<String, String>,
)

data class AppState(
    val me: String,
    val hive: String,
    val demo: Boolean,
    val media: Boolean,
    val seen: Long,
    val admin: Boolean,
    val people: List<Person>,
    val posts: List<Post>,
    val messages: List<Message>,
    val marks: List<Mark>,
    val activity: List<Activity>,
    val requests: List<MarketRequest>,
    val privateFields: Map<String, String>,
    val more: Boolean,
    val pending: List<String>,
    val enroll: Boolean,
    val admission: Admission?,
) {
    fun person(id: String?): Person? = people.firstOrNull { it.id == id }
    fun name(id: String?): String = person(id)?.name ?: "Student"
}

fun parseState(o: JSONObject): AppState {
    val people = mutableListOf<Person>()
    val peopleArr = o.arr("people")
    for (i in 0 until peopleArr.length()) peopleArr.optJSONObject(i)?.let { people.add(parsePerson(it)) }
    val posts = mutableListOf<Post>()
    val postsArr = o.arr("posts")
    for (i in 0 until postsArr.length()) postsArr.optJSONObject(i)?.let { posts.add(parsePost(it)) }
    val messages = mutableListOf<Message>()
    val msgArr = o.arr("messages")
    for (i in 0 until msgArr.length()) msgArr.optJSONObject(i)?.let { messages.add(parseMessage(it)) }
    val marks = mutableListOf<Mark>()
    val markArr = o.arr("marks")
    for (i in 0 until markArr.length()) markArr.optJSONObject(i)?.let { marks.add(parseMark(it)) }
    val activity = mutableListOf<Activity>()
    val actArr = o.arr("activity")
    for (i in 0 until actArr.length()) actArr.optJSONObject(i)?.let { activity.add(parseActivity(it)) }
    val requests = mutableListOf<MarketRequest>()
    val reqArr = o.arr("requests")
    for (i in 0 until reqArr.length()) reqArr.optJSONObject(i)?.let { requests.add(parseRequest(it)) }
    val pending = mutableListOf<String>()
    val pendArr = o.arr("pending")
    for (i in 0 until pendArr.length()) pending.add(pendArr.optString(i))
    return AppState(
        me = o.str("me") ?: "",
        hive = o.str("hive") ?: "",
        demo = o.bool("demo"),
        media = o.bool("media"),
        seen = o.lng("seen"),
        admin = o.bool("admin"),
        people = people,
        posts = posts,
        messages = messages,
        marks = marks,
        activity = activity,
        requests = requests,
        privateFields = o.obj("privateFields")?.stringMap() ?: emptyMap(),
        more = o.bool("more"),
        pending = pending,
        enroll = o.bool("enroll"),
        admission = o.obj("application")?.let { parseAdmission(it) },
    )
}

fun mergePages(pages: List<AppState>): AppState {
    val first = pages.first()
    if (pages.size == 1) return first
    fun <T> unique(rows: List<T>, id: (T) -> String): List<T> {
        val seen = HashSet<String>()
        val out = mutableListOf<T>()
        for (row in rows) {
            val key = id(row)
            if (seen.add(key)) out.add(row)
        }
        return out
    }
    val marks = LinkedHashMap<String, Mark>()
    for (page in pages) for (m in page.marks) marks[m.post + "/" + m.uid + "/" + m.kind] = m
    val mergedMessages = pages.flatMap { it.messages.reversed() }.let { unique(it) { m -> m.id } }.reversed()
    return first.copy(
        more = false,
        pending = emptyList(),
        people = unique(pages.flatMap { it.people }) { it.id },
        posts = unique(pages.flatMap { it.posts }) { it.id },
        activity = unique(pages.flatMap { it.activity }) { it.id },
        requests = unique(pages.flatMap { it.requests }) { it.id },
        messages = mergedMessages,
        marks = marks.values.toList(),
        admission = first.admission,
    )
}

private val isoZoned = Regex("(\\d{4}-\\d{2}-\\d{2})T(\\d{2}:\\d{2})(:\\d{2}(\\.\\d+)?)?(Z|[+-]\\d{2}:?\\d{2})?")

fun parseIso(value: String?): Long {
    val raw = value?.trim().orEmpty()
    if (raw.isEmpty()) return 0L
    return try {
        java.time.Instant.parse(raw).toEpochMilli()
    } catch (_: Exception) {
        try {
            java.time.OffsetDateTime.parse(raw).toInstant().toEpochMilli()
        } catch (_: Exception) {
            try {
                java.time.LocalDateTime.parse(raw.take(19)).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            } catch (_: Exception) {
                0L
            }
        }
    }
}

fun isoNow(): String = java.time.Instant.now().toString()

fun localDateKey(millis: Long): String {
    val d = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    return d.toString()
}

fun formatDate(millis: Long): String {
    if (millis <= 0) return ""
    val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH)
    return java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).format(fmt)
}

fun formatDateTime(millis: Long): String {
    if (millis <= 0) return ""
    val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", java.util.Locale.ENGLISH)
    return java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).format(fmt)
}

fun formatTime(millis: Long): String {
    if (millis <= 0) return ""
    val fmt = java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.ENGLISH)
    return java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).format(fmt)
}
