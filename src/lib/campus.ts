import type { Mark, Message, State } from "./project";

export function indexMarks(rows: Mark[]) {
  const byPost = new Map<string, Mark[]>();
  for (const row of rows) {
    const group = byPost.get(row.post);
    if (group) group.push(row);
    else byPost.set(row.post, [row]);
  }
  return byPost;
}

export function latestAnnouncements(messages: Message[]) {
  const byClub = new Map<string, Message>();
  for (const m of messages) if (m.club && m.announcement) byClub.set(m.club, m);
  return byClub;
}

// A new post can shift an offset while the client is still fetching pages.
// Keep the newest copy so keyed Svelte lists never receive duplicate rows.
export function mergePages(pages: State[]) {
  const first = pages[0];
  if (pages.length === 1) return first;
  function unique<T extends { id: string }>(rows: T[]) {
    const seen = new Set<string>();
    return rows.filter((row) => {
      if (seen.has(row.id)) return false;
      seen.add(row.id);
      return true;
    });
  }
  const marks = new Map<string, Mark>();
  for (const page of pages)
    for (const m of page.marks)
      marks.set(m.post + "/" + m.uid + "/" + m.kind, m);
  return {
    ...first,
    more: false,
    pending: [],
    people: unique(pages.flatMap((p) => p.people)),
    posts: unique(pages.flatMap((p) => p.posts)),
    activity: unique(pages.flatMap((p) => p.activity || [])),
    requests: unique(pages.flatMap((p) => p.requests || [])),
    messages: unique(
      pages.flatMap((p) => p.messages.slice().reverse()),
    ).reverse(),
    marks: [...marks.values()],
  };
}
