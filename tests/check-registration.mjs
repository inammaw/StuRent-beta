import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import sharp from "sharp";
Object.assign(process.env, {
  PORT: "3072",
  HOST: "127.0.0.1",
  ORIGIN: "http://127.0.0.1:3072",
});
const raw = global.fetch;
let submission;
global.fetch = async (input, opts) => {
  const req = new Request(input, opts);
  const path = new URL(req.url).pathname;
  if (path === "/auth/v1/user") return Response.json({ id: "new" });
  if (path === "/rest/v1/rpc/student_review") {
    const { op, payload } = await req.json();
    if (op === "status")
      return Response.json({
        status: submission ? "pending" : "new",
        colleges: [],
      });
    assert.equal(op, "submit");
    submission = payload;
    return Response.json({});
  }
  if (req.method === "GET" && path.startsWith("/rest/v1/"))
    return Response.json([]);
  throw Error(path);
};
await import("../server.mjs");
const headers = { Authorization: "Bearer new", Origin: process.env.ORIGIN };
const state = async () =>
  (await raw(process.env.ORIGIN + "/api/state", { headers })).json();
const send = (action, body) =>
  raw(process.env.ORIGIN + "/api/" + action, { method: "POST", headers, body });
try {
  assert.equal((await state()).application.status, "new");
  const body = new FormData();
  for (const [key, value] of Object.entries({
    college: crypto.randomUUID(),
    name: "Student",
    roll: "23",
    department: "CS",
    semester: "2",
    year: "1",
    username: "user23",
  }))
    body.set(key, value);
  assert.equal((await send("enroll", body)).status, 400);
  body.set("image", new Blob(["invalid"]), "fake.jpg");
  assert.equal((await send("enroll", body)).status, 400);
  body.set(
    "image",
    new Blob([await readFile("static/icon-192.png")]),
    "sample.png",
  );
  assert.equal((await send("enroll", body)).status, 200);
  assert.equal(submission.invite, "");
  assert.equal(
    (await sharp(Buffer.from(submission.photo, "base64")).metadata()).format,
    "webp",
  );
  const pending = await state();
  assert.equal(pending.application.status, "pending");
  assert.equal(pending.people, undefined);
  assert.equal((await send("post", body)).status, 403);
  console.log(
    "PASS: ID conversion, optional invitation, pending state and campus gate with simulated Supabase",
  );
  process.exit(0);
} catch (e) {
  console.error(e);
  process.exit(1);
}
