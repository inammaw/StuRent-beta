import http from "node:http";
import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import { randomBytes, createHash, scrypt, timingSafeEqual } from "node:crypto";
import { promisify } from "node:util";
const db = new DatabaseSync(process.env.DB || "hive.sqlite");
const run = (q, ...args) => db.prepare(q).run(...args);
const all = (q, ...args) => db.prepare(q).all(...args);
const one = (q, ...args) => db.prepare(q).get(...args);
const random = () => randomBytes(24).toString("hex");
const digest = (s) => createHash("sha256").update(s).digest("hex");
const day = 86400000;
const origin =
  process.env.ORIGIN ||
  (process.env.CODEX_PREVIEW_HOST
    ? "https://" + process.env.CODEX_PREVIEW_HOST
    : "");
db.exec(`PRAGMA journal_mode=WAL;
CREATE TABLE IF NOT EXISTS users(id INTEGER PRIMARY KEY,hive TEXT,name TEXT,email TEXT UNIQUE,salt TEXT,hash TEXT,photo INTEGER,seen INTEGER DEFAULT 0);
CREATE TABLE IF NOT EXISTS invites(code TEXT PRIMARY KEY,hive TEXT,expires INTEGER);
CREATE TABLE IF NOT EXISTS sessions(token TEXT PRIMARY KEY,uid INTEGER,expires INTEGER);
CREATE TABLE IF NOT EXISTS posts(id INTEGER PRIMARY KEY AUTOINCREMENT,owner INTEGER,kind TEXT,title TEXT,body TEXT,tag TEXT,place TEXT,start INTEGER,pic INTEGER,created INTEGER);
CREATE TABLE IF NOT EXISTS marks(uid INTEGER,post INTEGER,kind TEXT,PRIMARY KEY(uid,post,kind));
CREATE TABLE IF NOT EXISTS messages(id INTEGER PRIMARY KEY,sender INTEGER,recipient INTEGER,club INTEGER,body TEXT,time INTEGER,seen INTEGER DEFAULT 0);
CREATE INDEX IF NOT EXISTS hive_users ON users(hive);
CREATE INDEX IF NOT EXISTS inbox ON messages(recipient);
CREATE INDEX IF NOT EXISTS rooms ON messages(club);`);
function atomic(fn) {
  db.exec("BEGIN IMMEDIATE");
  try {
    const value = fn();
    db.exec("COMMIT");
    return value;
  } catch (e) {
    db.exec("ROLLBACK");
    throw e;
  }
}
if (process.argv[2] === "invite") {
  const name = process.argv[3]?.trim();
  if (!name || name.startsWith("@") || name.length > 90)
    throw Error("Supply the exact college name");
  const code = random();
  run(
    "INSERT INTO invites VALUES(?,?,?)",
    digest(code),
    name,
    Date.now() + 7 * day,
  );
  console.log(code);
  process.exit();
}
const add = (id, kind, title, body, tag, place, start, pic) =>
  run(
    "INSERT INTO posts(owner,kind,title,body,tag,place,start,pic,created) VALUES(?,?,?,?,?,?,?,?,?)",
    id,
    kind,
    title,
    body,
    tag,
    place,
    start,
    pic,
    Date.now(),
  ).lastInsertRowid;
function demo(offset) {
  const h = "@" + random();
  const student = (n, p) =>
    run("INSERT INTO users(hive,name,photo) VALUES(?,?,?)", h, n, p)
      .lastInsertRowid;
  const me = student("Maya Thomas", 7),
    a = student("Arjun Nair", 6),
    b = student("Diya Roy", null);
  function event(d, hour, tag, title, place, body, pic) {
    const date = new Date(Date.now() + day * d - offset * 60000);
    date.setUTCHours(hour, 0, 0, 0);
    date.setUTCMinutes(offset);
    add(a, "Events", title, body, tag, place, +date, pic);
  }
  event(
    1,
    18,
    "Music",
    "Indie Night Live",
    "Open Air Theatre",
    "Three student bands, one stage. Bring your friends and your college ID. Entry is free.",
    0,
  );
  event(
    3,
    16,
    "Sports",
    "Inter-Dept Football Cup",
    "Main Ground",
    "Cheer for your department or message the organizer to register a team of seven.",
    4,
  );
  event(
    5,
    10,
    "Tech",
    "Hack the Hive",
    "Innovation Lab",
    "Build something useful for campus in a day. Bring a laptop. Teams form at the venue.",
    9,
  );
  event(
    7,
    11,
    "Sports",
    "Basketball Tryouts",
    "Indoor Court",
    "All years are welcome. Bring court shoes.",
    1,
  );
  const club = add(
    b,
    "Clubs",
    "Shutter Club",
    "Join our Sunday photo walks. Phone cameras welcome.",
    "Photography",
    "Library steps",
    0,
    8,
  );
  add(
    a,
    "Clubs",
    "Code Collective",
    "Weekly workshops and open project nights.",
    "Tech",
    "Lab 2",
    0,
    9,
  );
  add(
    b,
    "Clubs",
    "The Writers’ Room",
    "Bring a draft or just come to listen.",
    "Writing",
    "Room 12",
    0,
    5,
  );
  add(
    a,
    "Market",
    "Engineering Mathematics",
    "Second edition, lightly used. Meet at the library.",
    "Books",
    "₹250",
    0,
    5,
  );
  add(
    b,
    "Market",
    "Scribe needed for finals",
    "Looking for a volunteer next Thursday morning.",
    "Scribes",
    "Volunteer",
    0,
    5,
  );
  add(
    b,
    "Hive",
    "Library hours extended for finals",
    "The reading room is now open until 10 pm on weekdays. Bring your ID after 6 pm.",
    "Update",
    "",
    0,
    null,
  );
  add(
    a,
    "Hive",
    "Anyone up for a photo walk?",
    "We’re meeting outside the library on Sunday morning. All cameras welcome!",
    "Community",
    "",
    0,
    null,
  );
  run("INSERT INTO marks VALUES(?,?,'join')", a, club);
  run(
    "INSERT INTO messages(sender,recipient,body,time) VALUES(?,?,?,?)",
    a,
    me,
    "Hey Maya! Are you coming to Indie Night?",
    Date.now(),
  );
  return me;
}
const fail = (message, status = 400) => {
  throw Object.assign(Error(message), { status });
};
const quotas = new Map();
function limit(key, max) {
  let q = quotas.get(key);
  if (!q || q.until < Date.now()) {
    q = { until: Date.now() + 60000, count: 0 };
    quotas.set(key, q);
  }
  if (++q.count > max) fail("Please wait a minute and try again.", 429);
}
setInterval(() => {
  for (const [k, q] of quotas) if (q.until < Date.now()) quotas.delete(k);
  run("DELETE FROM sessions WHERE expires<?", Date.now());
  run("DELETE FROM invites WHERE expires<?", Date.now());
  // A sample hive belongs to a single guest session.
  atomic(() => {
    const expired = all(
      "SELECT DISTINCT hive FROM users WHERE hive LIKE '@%' AND hive NOT IN (SELECT hive FROM users JOIN sessions ON uid=users.id)",
    );
    for (const { hive } of expired) {
      const guests = "(SELECT id FROM users WHERE hive=?)";
      run("DELETE FROM messages WHERE sender IN " + guests, hive);
      run("DELETE FROM marks WHERE uid IN " + guests, hive);
      run("DELETE FROM posts WHERE owner IN " + guests, hive);
      run("DELETE FROM users WHERE hive=?", hive);
    }
  });
}, 60000).unref();
function snapshot(u) {
  const people = all("SELECT id,name,photo FROM users WHERE hive=?", u.hive);
  const posts = all(
    `SELECT p.* FROM posts p JOIN users u ON p.owner=u.id WHERE u.hive=? ORDER BY p.id DESC`,
    u.hive,
  );
  const marks = all(
    `SELECT m.* FROM marks m JOIN users u ON m.uid=u.id WHERE u.hive=? AND (m.uid=? OR m.kind IN ('join','going','like'))`,
    u.hive,
    u.id,
  );
  const messages = all(
    `SELECT m.* FROM messages m JOIN users u ON m.sender=u.id WHERE u.hive=? AND (m.recipient=? OR (m.sender=? AND m.club IS NULL) OR m.club IN (SELECT id FROM posts WHERE owner=? UNION SELECT post FROM marks WHERE uid=? AND kind='join')) ORDER BY m.id`,
    u.hive,
    u.id,
    u.id,
    u.id,
    u.id,
  );
  return {
    me: u.id,
    hive: u.hive.startsWith("@") ? "Riverdale College" : u.hive,
    demo: u.hive.startsWith("@"),
    seen: u.seen,
    people,
    posts,
    marks,
    messages,
  };
}
async function api(req, res, path) {
  const token = digest(
    req.headers.cookie?.match(/(?:^|; *)sid=([a-f0-9]{48})(?:;|$)/)?.[1] || "",
  );
  let u = one(
    "SELECT users.* FROM sessions JOIN users ON uid=users.id WHERE token=? AND expires>?",
    token,
    Date.now(),
  );
  if (req.method === "GET" && path === "/api/state")
    return u ? snapshot(u) : {};
  if (
    req.method !== "POST" ||
    req.headers["content-type"] !== "application/json" ||
    req.headers.origin !== (origin || "http://" + req.headers.host)
  )
    fail("Request denied", 403);
  let raw = "",
    size = 0;
  req.setEncoding("utf8");
  for await (const chunk of req) {
    size += chunk.length;
    if (size > 8000) fail("Too much text", 413);
    raw += chunk;
  }
  let b;
  try {
    b = JSON.parse(raw);
  } catch {
    fail("Invalid JSON");
  }
  if (!b || typeof b !== "object") fail("Invalid form");
  const field = (k, n) => {
    if (typeof b[k] !== "string" || !b[k].trim() || b[k].length > n)
      fail("Check " + k);
    return b[k].trim();
  };
  const cookie = (id, age) =>
    res.setHeader(
      "Set-Cookie",
      "sid=" +
        id +
        "; Path=/; HttpOnly; SameSite=Lax; Max-Age=" +
        age +
        (origin.startsWith("https:") ? "; Secure" : ""),
    );
  if (path === "/api/logout") {
    run("DELETE FROM sessions WHERE token=?", token);
    cookie("", 0);
    return {};
  }
  if (["/api/demo", "/api/login", "/api/register"].includes(path)) {
    limit(req.socket.remoteAddress, 30);
    let uid;
    if (path === "/api/demo") {
      if (process.env.DEMO === "0") fail("Demo disabled", 403);
      const offset =
        Number.isInteger(b.offset) && Math.abs(b.offset) <= 840 ? b.offset : 0;
      uid = u?.hive.startsWith("@") ? u.id : atomic(() => demo(offset));
    } else {
      const email = field("email", 180).toLowerCase();
      if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email))
        fail("Enter a valid email");
      field("password", 200);
      const old = one("SELECT * FROM users WHERE email=?", email);
      const salt = old?.salt || random();
      const hash = await promisify(scrypt)(b.password, salt, 64);
      if (path === "/api/login") {
        if (!old || !timingSafeEqual(Buffer.from(old.hash), hash))
          fail("Check your email and password", 401);
        uid = old.id;
      } else {
        if (b.password.length < 12) fail("Use at least 12 characters");
        uid = atomic(() => {
          const code = digest(field("invite", 100));
          const invite = one(
            "SELECT * FROM invites WHERE code=? AND expires>?",
            code,
            Date.now(),
          );
          if (!invite || one("SELECT id FROM users WHERE email=?", email))
            fail("Check your invitation or sign in to your existing account");
          run("DELETE FROM invites WHERE code=?", code);
          return run(
            "INSERT INTO users(hive,name,email,salt,hash) VALUES(?,?,?,?,?)",
            invite.hive,
            field("name", 48),
            email,
            salt,
            hash,
          ).lastInsertRowid;
        });
      }
    }
    const sid = random();
    run("DELETE FROM sessions WHERE token=?", token);
    run(
      "INSERT INTO sessions VALUES(?,?,?)",
      digest(sid),
      uid,
      Date.now() + 7 * day,
    );
    cookie(sid, 604800);
    u = one("SELECT * FROM users WHERE id=?", uid);
    return snapshot(u);
  }
  if (!u) fail("Please sign in again.", 401);
  limit("user" + u.id, 90);
  const post =
    Number.isSafeInteger(b.post) &&
    one(
      "SELECT p.* FROM posts p JOIN users u ON p.owner=u.id WHERE p.id=? AND u.hive=?",
      b.post,
      u.hive,
    );
  if (path === "/api/post") {
    const kind = field("kind", 10);
    if (!["Events", "Clubs", "Market", "Hive"].includes(kind))
      fail("Choose a section");
    const date = kind === "Events" ? Date.parse(field("start", 40)) : 0;
    if (kind === "Events" && !(date > Date.now())) fail("Choose a future date");
    add(
      u.id,
      kind,
      field("title", 95),
      field("body", 1800),
      field("tag", 32),
      kind === "Hive" ? "" : field("place", 100),
      date,
      [0, 1, 4, 5, 8, 9].includes(b.pic) ? b.pic : 5,
    );
  } else if (path === "/api/seen") {
    run("UPDATE users SET seen=? WHERE id=?", Date.now(), u.id);
  } else if (path === "/api/message" || path === "/api/read") {
    const room =
      post?.kind === "Clubs" &&
      (post.owner === u.id ||
        one(
          "SELECT 1 FROM marks WHERE uid=? AND post=? AND kind='join'",
          u.id,
          post.id,
        ));
    const peer =
      Number.isSafeInteger(b.peer) &&
      one(
        "SELECT id FROM users WHERE hive=? AND id=? AND id!=?",
        u.hive,
        b.peer,
        u.id,
      );
    if (b.post != null ? !room : !peer) fail("Conversation unavailable", 403);
    if (path === "/api/read") {
      if (peer)
        run(
          "UPDATE messages SET seen=1 WHERE sender=? AND recipient=?",
          peer.id,
          u.id,
        );
    } else
      run(
        "INSERT INTO messages(sender,recipient,club,body,time) VALUES(?,?,?,?,?)",
        u.id,
        b.post == null ? peer.id : null,
        room ? post.id : null,
        field("body", 1400),
        Date.now(),
      );
  } else if (!post) fail("Post unavailable", 404);
  else if (path === "/api/delete" && post.owner === u.id)
    atomic(() => {
      run("DELETE FROM marks WHERE post=?", post.id);
      run("DELETE FROM messages WHERE club=?", post.id);
      run("DELETE FROM posts WHERE id=?", post.id);
    });
  else if (
    path === "/api/mark" &&
    [
      "save",
      { Events: "going", Clubs: "join", Hive: "like" }[post.kind],
    ].includes(field("kind", 10))
  ) {
    if (b.kind === "join" && post.owner === u.id) fail("Already a leader");
    if (b.kind === "going" && post.start < Date.now()) fail("Event has ended");
    if (b.active === true)
      run("INSERT OR IGNORE INTO marks VALUES(?,?,?)", u.id, post.id, b.kind);
    else
      run(
        "DELETE FROM marks WHERE uid=? AND post=? AND kind=?",
        u.id,
        post.id,
        b.kind,
      );
  } else fail("Action unavailable", 403);
  return snapshot(one("SELECT * FROM users WHERE id=?", u.id));
}
const types = {
  html: "text/html",
  js: "text/javascript",
  css: "text/css",
  woff2: "font/woff2",
  webp: "image/webp",
  svg: "image/svg+xml",
  txt: "text/plain",
};
http
  .createServer(async (req, res) => {
    res.setHeader(
      "Content-Security-Policy",
      "default-src 'self'; object-src 'none'; base-uri 'none'; form-action 'self'",
    );
    res.setHeader("X-Content-Type-Options", "nosniff");
    res.setHeader("Referrer-Policy", "same-origin");
    if (!process.env.CODEX_PREVIEW_HOST)
      res.setHeader("X-Frame-Options", "DENY");
    const path = req.url.split("?")[0];
    try {
      if (path.startsWith("/api/")) {
        res.setHeader("Cache-Control", "no-store");
        res.setHeader("X-Robots-Tag", "noindex");
        res.setHeader("Content-Type", "application/json");
        return res.end(JSON.stringify(await api(req, res, path)));
      }
      const file = path === "/" ? "index.html" : path.slice(1);
      if (!/^[\w-]+\.(html|css|js|woff2|svg|webp|txt)$/.test(file))
        fail("Missing", 404);
      let data;
      try {
        data = readFileSync(new URL("public/" + file, import.meta.url));
      } catch {
        fail("Missing", 404);
      }
      if (file === "index.html" && origin)
        data = data
          .toString()
          .replace(
            "<!--canonical-->",
            '<link rel="canonical" href="' + origin + '/">',
          );
      res.setHeader("Content-Type", types[file.split(".")[1]]);
      res.end(data);
    } catch (e) {
      res.statusCode = e.status || 500;
      res.end(JSON.stringify({ error: e.status ? e.message : "Server error" }));
    }
  })
  .listen(Number(process.env.PORT || 3000), "0.0.0.0");
