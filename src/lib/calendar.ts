import type { Post } from "./project";
export function finishTime(p: Post) {
  return Date.parse(p.info?.end || "") || p.start + 3600000;
}
export function eventStatus(p: Post, now: number) {
  if (p.info?.status === "Cancelled") return "Cancelled";
  if (p.start > now) return "Upcoming";
  return finishTime(p) > now ? "Live now" : "Past";
}
export function campusDate(time: number) {
  return new Date(time).toLocaleDateString("en-GB", {
    day: "numeric",
    month: "short",
    year: "numeric",
  });
}
