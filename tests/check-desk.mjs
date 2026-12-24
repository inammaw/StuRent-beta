import assert from "node:assert/strict";
import {
  attendance,
  boardInfo,
  gpa,
  safeLink,
  ended,
} from "../src/lib/desk.ts";

assert.match(attendance(6, 10, 75), /next 6 classes/);
assert.match(attendance(10, 10, 75), /3 classes can be missed/);
assert.match(attendance(9, 10, 100), /no longer possible/);
assert.match(attendance(0, 0, 75), /No classes/);
assert.throws(() => attendance(11, 10, 75));
assert.equal(gpa([]), "—");
assert.equal(
  gpa([
    { data: { credits: "3", points: "9" } },
    { data: { credits: "1", points: "7" } },
  ]),
  "8.50",
);
assert.equal(safeLink("http://example.com"), "");
assert.equal(safeLink("https://example.com"), "https://example.com/");
assert.equal(ended({ closed: "on" }), true);
assert.equal(ended({ due: "2000-01-01" }), true);
assert.equal(ended({ due: "2099-01-01" }), false);
assert.throws(() => boardInfo({ board: "Polls", options: "Monday\nMonday" }));
assert.equal(
  boardInfo({ board: "Polls", options: " Mon\r\n Tue " }).options,
  "Mon\nTue",
);
console.log("PASS planner, weighted grades, links, board expiry and polls");
