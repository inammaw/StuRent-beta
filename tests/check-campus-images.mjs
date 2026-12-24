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
let avatar, details, fields;
global.fetch = async (input, opts) => {
  const r = new Request(input, opts);
  const path = new URL(r.url).pathname;
  if (path === "/auth/v1/user") return Response.json({ id: "student" });
  if (path === "/rest/v1/profiles") {
    if (r.method === "PATCH") {
      ({ avatar_path: avatar, details } = await r.json());
      return new Response(null, { status: 204 });
    }
    return Response.json([
      { id: "student", college_id: "college", avatar_path: avatar },
    ]);
  }
  if (path === "/rest/v1/private_details" && r.method === "POST") {
    fields = (await r.json()).fields;
    return new Response(null, { status: 201 });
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
    year: "3",
    semester: "5",
    department: "Math",
    roll: "R35",
    instagram: "@cam.buzz",
    portfolio: "example.org",
    title: "Books",
    body: "Study",
    tag: "Math",
    place: "Library",
    start: new Date(Date.now() + 86400000).toISOString(),
  }))
    body.set(k, v);
  body.set("image", blob, "picture.png");
  if (kind === "Market") {
    body.set("photo2", blob, "side.png");
    body.set("photo3", blob, "back.png");
  }
  const res = await raw(
    process.env.ORIGIN + "/api/" + (kind === "profile" ? "profile" : "post"),
    { method: "POST", headers, body },
  );
  assert.equal(res.status, 200, await res.text());
}
const state = await (
  await raw(process.env.ORIGIN + "/api/state", { headers })
).json();
assert.equal(keys.size, 6);
assert.equal(details.instagram, "https://instagram.com/cam.buzz");
assert.equal(details.portfolio, "https://example.org/");
assert.equal(details.semester, "5");
assert.equal(details.roll, undefined);
assert.equal(fields.roll, "R35");
for (const bad of [
  "https://github.com.bad.example/name",
  "javascript:alert(1)",
]) {
  const body = new FormData();
  body.set("name", "Student");
  body.set("github", bad);
  assert.equal(
    (
      await raw(process.env.ORIGIN + "/api/profile", {
        method: "POST",
        headers,
        body,
      })
    ).status,
    400,
  );
}
assert.equal(state.posts.length, 3);
assert.equal(state.posts.find((p) => p.kind === "Market").gallery.length, 2);
assert.match(state.people[0].avatar, /signed\/college\/student\/avatars\/sb-/);
for (const post of state.posts)
  assert.match(post.image, /signed\/college\/student\/sb-/);
console.log(
  "PASS: profile, event, club and marketplace upload and retrieval with simulated private Supabase storage",
);
process.exit();
