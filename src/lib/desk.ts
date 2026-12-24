export const boards = [
  "Lost & Found",
  "Find a team",
  "Study library",
  "Study groups",
  "Opportunities",
  "Campus directory",
  "Mentorship",
  "Polls",
  "Sports",
  "Giveaways",
  "Projects",
  "Carpool",
  "Questions",
];
export const tools = [
  "Timetable",
  "Tasks",
  "Attendance",
  "Grades",
  "Searches",
  "Stars",
];
export type Entry = {
  id: string;
  label: string;
  section: string;
  data: Record<string, string>;
};
export function attendance(a: number, n: number, target: number) {
  if (n < 0 || a < 0 || a > n || target <= 0 || target > 100)
    throw Error("Check attendance figures.");
  const pct = n ? ((a * 100) / n).toFixed(1) + "%" : "No classes yet";
  const need = target * n - 100 * a;
  return (
    pct +
    " · " +
    (!n
      ? "Mark your first class"
      : need <= 0
        ? Math.floor(-need / target) + " classes can be missed"
        : target === 100
          ? "100% is no longer possible"
          : "Attend the next " + Math.ceil(need / (100 - target)) + " classes")
  );
}
export function gpa(rows: Entry[]) {
  const credits = rows.reduce((sum, r) => sum + Number(r.data.credits), 0);
  return credits
    ? (
        rows.reduce(
          (sum, r) => sum + Number(r.data.credits) * Number(r.data.points),
          0,
        ) / credits
      ).toFixed(2)
    : "—";
}
export function safeLink(value?: string) {
  try {
    const u = new URL(value || "");
    return u.protocol === "https:" && !u.username && !u.password ? u.href : "";
  } catch {
    return "";
  }
}
export function dateKey(date: Date) {
  return [
    date.getFullYear(),
    String(date.getMonth() + 1).padStart(2, "0"),
    String(date.getDate()).padStart(2, "0"),
  ].join("-");
}
export function ended(info?: Record<string, string>) {
  return !!(info?.closed || (info?.due && info.due < dateKey(new Date())));
}
export function boardInfo(fields: Record<string, unknown>) {
  const out: Record<string, string> = {};
  if (!fields.board) return out;
  if (!boards.includes(String(fields.board)))
    throw Error("Select a valid campus board.");
  for (const key of [
    "board",
    "location",
    "skills",
    "resource",
    "due",
    "closed",
    "options",
    "subject",
    "reportType",
  ]) {
    const value = fields[key];
    if (typeof value === "string" && value.trim()) out[key] = value.trim();
  }
  if (out.resource && !safeLink(out.resource))
    throw Error("Enter an HTTPS link.");
  if (out.board === "Polls") {
    const list = (out.options || "")
      .split(/\r?\n/)
      .map((t) => t.trim())
      .filter(Boolean);
    if (
      list.length < 2 ||
      list.length > 6 ||
      list.some((x) => x.length > 64) ||
      new Set(list).size !== list.length
    )
      throw Error("Enter 2–6 distinct choices up to 64 characters each.");
    out.options = list.join("\n");
  }
  if (JSON.stringify(out).length > 1300)
    throw Error("Please shorten the board details.");
  return out;
}
