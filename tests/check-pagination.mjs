import assert from "node:assert/strict";
import {
  mergePages,
  indexMarks,
  latestAnnouncements,
} from "../src/lib/campus.ts";

const origin = "http://127.0.0.1:3084";
Object.assign(process.env, { HOST: "127.0.0.1", PORT: "3084", ORIGIN: origin });
const request = global.fetch;
const calls = [];
global.fetch = async (input, options) => {
  const url = new URL(new Request(input, options).url);
  const table = url.pathname.split("/").pop();
  calls.push(table);
  if (table === "user") return Response.json({ id: "me" });
  if (table === "profiles" && url.searchParams.has("id"))
    return Response.json([{ college_id: "campus" }]);
  if (table === "colleges") return Response.json({ name: "Campus" });
  if (table === "private_details") return Response.json([]);
  const offset = Number(url.searchParams.get("offset"));
  const limit = Number(url.searchParams.get("limit"));
  const count =
    { profiles: 200, posts: 201, chat_window: 401, likes: 201 }[table] || 0;
  const rows = Array.from(
    { length: Math.max(0, Math.min(limit, count - offset)) },
    (_, i) => ({
      id: String(offset + i),
      kind: "hive",
      post_id: String(offset + i),
      profile_id: "me",
      body: "Text",
      author_id: "me",
      sender_id: "me",
      created_at: "2026-01-01",
    }),
  );
  return Response.json(rows);
};
await import("../server.mjs");
async function read(offset = 0, parts = []) {
  calls.length = 0;
  const res = await request(
    origin + "/api/state?offset=" + offset + "&parts=" + parts.join(","),
    { headers: { Authorization: "Bearer fixture" } },
  );
  assert.equal(res.status, 200);
  return res.json();
}
try {
  const first = await read();
  const initial = calls.length;
  assert.deepEqual(first.pending, ["posts", "messages", "likes"]);
  assert.equal(first.people.length, 200);
  const second = await read(200, first.pending);
  assert.deepEqual(second.pending, ["messages"]);
  assert.deepEqual(calls.slice().sort(), [
    "chat_window",
    "likes",
    "posts",
    "profiles",
    "user",
  ]);
  const third = await read(400, second.pending);
  assert.equal(third.more, false);
  assert.deepEqual(calls.slice().sort(), ["chat_window", "profiles", "user"]);
  second.posts.unshift(first.posts.at(-1));
  second.messages.push(first.messages[0]);
  second.marks.unshift(first.marks.at(-1));
  const all = mergePages([first, second, third]);
  assert.equal(all.posts.length, 201);
  assert.equal(all.marks.length, 201);
  assert.equal(indexMarks(all.marks).get("200")[0].kind, "like");
  assert.deepEqual(
    all.messages.map((m) => m.id),
    Array.from({ length: 401 }, (_, i) => String(400 - i)),
  );
  assert.equal(
    latestAnnouncements([
      { club: "1", announcement: "old" },
      { club: "1", announcement: "latest" },
    ]).get("1").announcement,
    "latest",
  );
  console.log(
    "PASS selective paging, exact boundaries and overlaps. Upstream calls by page:",
    initial,
    5,
    3,
  );
} catch (error) {
  console.error(error);
  process.exit(1);
}
process.exit(0);
