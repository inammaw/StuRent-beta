import assert from "node:assert/strict";
import { setTimeout as delay } from "node:timers/promises";
Object.assign(process.env, {
  PORT: "3068",
  HOST: "127.0.0.1",
  ORIGIN: "http://127.0.0.1:3068",
});
const request = global.fetch;
let running = 0,
  concurrent = false;
global.fetch = async (input, options) => {
  const url = new URL(new Request(input, options).url);
  const table = url.pathname.split("/").pop();
  if (table === "user") {
    await delay(100);
    return Response.json({ id: "student" });
  }
  if (++running > 1 && table === "private_details") concurrent = true;
  await delay(100);
  running--;
  if (table === "profiles" && url.searchParams.has("id"))
    return Response.json([
      { college_id: "college", campus_admin: false, colleges: { name: "QA" } },
    ]);
  if (table === "colleges") return Response.json({ name: "QA" });
  if (table === "private_details")
    return Response.json([{ fields: { course: "private" } }]);
  return Response.json([]);
};
await import("../server.mjs");
try {
  for (let i = 0; i < 3; i++) {
    const start = performance.now();
    const res = await request(process.env.ORIGIN + "/api/state", {
      headers: { Authorization: "Bearer fixture" },
    });
    const data = await res.json();
    assert.equal(res.status, 200);
    assert.equal(data.hive, "QA");
    assert.equal(data.privateFields.course, "private");
    console.log(
      "Simulated state load (100ms per external call)",
      Math.round(performance.now() - start),
      "ms",
    );
  }
  assert.ok(concurrent, "private fields must load alongside campus records");
} catch (error) {
  console.error(error);
  process.exit(1);
}
process.exit(0);
