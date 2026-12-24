import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
delete process.env.B2_BUCKET;
Object.assign(process.env, {
  HOST: "127.0.0.1",
  PORT: "3071",
  ORIGIN: "http://127.0.0.1:3071",
});
const raw = global.fetch,
  posts = [],
  keys = new Set();
let avatar;
global.fetch = async (input, opts) => {
  const r = new Request(input, opts);
  const path = new URL(r.url).pathname;
  if (path === "/auth/v1/user") return Response.json({ id: "student" });
  if (path === "/rest/v1/profiles") {
    if (r.method === "PATCH") {
      avatar = (await r.json()).avatar_path;
      return new Response(null, { status: 204 });
    }
    return Response.json([
      { id: "student", college_id: "college", avatar_path: avatar },
    ]);
  }
  if (path === "/rest/v1/posts") {
    if (r.method === "POST") {
      posts.push(await r.json());
      return new Response(null, { status: 201 });
    }
    return Response.json(posts);
  }
  if (path.startsWith("/storage/v1/object/")) {
    assert.equal(r.headers.get("authorization"), "Bearer test");
    if (path.includes("/sign/")) {
      const { paths } = await r.json();
      return Response.json(
        paths.map((path) => ({
          path,
          signedURL: keys.has(path) ? "/signed/" + path : null,
        })),
      );
    }
    assert.equal(r.headers.get("content-type"), "image/webp");
    const key = path.split("/campus-images/")[1];
    assert.match(key, /^college\/student\/(avatars\/)?sb-.*\.webp$/);
    keys.add(key);
    return Response.json({ Key: key });
  }
  return Response.json([]);
};
await import("../server.mjs");
const headers = { Authorization: "Bearer test", Origin: process.env.ORIGIN };
const blob = new Blob([await readFile("static/icon-192.png")], {
  type: "image/png",
});
for (const kind of ["Market", "Events", "Clubs", "profile"]) {
  const body = new FormData();
  for (const [k, v] of Object.entries({
    kind,
    name: "Test",
    title: "Books",
    body: "Study",
    tag: "Math",
    place: "Library",
    start: new Date(Date.now() + 86400000).toISOString(),
  }))
    body.set(k, v);
  body.set("image", blob, "picture.png");
  const res = await raw(
    process.env.ORIGIN + "/api/" + (kind === "profile" ? "profile" : "post"),
    { method: "POST", headers, body },
  );
  assert.equal(res.status, 200, await res.text());
}
const state = await (
  await raw(process.env.ORIGIN + "/api/state", { headers })
).json();
assert.equal(keys.size, 4);
assert.equal(state.posts.length, 3);
assert.match(state.people[0].avatar, /signed\/college\/student\/avatars\/sb-/);
for (const post of state.posts)
  assert.match(post.image, /signed\/college\/student\/sb-/);
console.log(
  "PASS: profile, event, club and marketplace upload and retrieval with simulated private Supabase storage",
);
process.exit();
