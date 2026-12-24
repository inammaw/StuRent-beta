import type { State, Post, Section } from "./project";
export function sample(): State {
  const posts: Post[] = [];
  function add(
    kind: Section,
    title: string,
    tag: string,
    place: string,
    pic: number,
    body: string,
    days = 0,
  ) {
    const date = new Date();
    date.setDate(date.getDate() + days);
    date.setHours(days === 1 ? 18 : 16, 0, 0, 0);
    posts.push({
      id: String(posts.length + 1),
      owner: posts.length % 2 ? "3" : "2",
      kind,
      title,
      tag,
      place: kind === "Market" ? "Library" : place,
      info:
        kind === "Market"
          ? {
              listingType: tag === "Books" ? "Selling" : "Wanted",
              status: "Available",
              price: tag === "Books" ? "250" : "",
              condition: tag === "Books" ? "Good" : "",
            }
          : undefined,
      pic,
      body,
      start: days ? +date : 0,
      created: Date.now(),
    });
  }
  add(
    "Events",
    "Indie Night Live",
    "Music",
    "Open Air Theatre",
    0,
    "Three student bands on one stage. Bring your college ID.",
    1,
  );
  add(
    "Events",
    "Inter-Dept Football Cup",
    "Sports",
    "Main Ground",
    4,
    "Register your team with the organizer.",
    3,
  );
  add(
    "Events",
    "Hack the Hive",
    "Tech",
    "Innovation Lab",
    9,
    "Build a campus project with your classmates.",
    5,
  );
  add(
    "Events",
    "Basketball Tryouts",
    "Sports",
    "Indoor Court",
    1,
    "All years welcome.",
    7,
  );
  add(
    "Clubs",
    "Shutter Club",
    "Photography",
    "Library steps",
    8,
    "Join our Sunday photo walks.",
  );
  add(
    "Clubs",
    "Code Collective",
    "Tech",
    "Lab 2",
    9,
    "Workshops and project nights.",
  );
  add(
    "Clubs",
    "The Writers’ Room",
    "Writing",
    "Room 12",
    5,
    "Bring a draft or come to listen.",
  );
  add(
    "Market",
    "Engineering Mathematics",
    "Books",
    "₹250",
    5,
    "Second edition. Meet at the library.",
  );
  add(
    "Market",
    "Scribe needed for finals",
    "Scribes",
    "Volunteer",
    5,
    "Looking for help on Thursday morning.",
  );
  add(
    "Hive",
    "Anyone up for a photo walk?",
    "Community",
    "",
    8,
    "Meet outside the library on Sunday morning. All cameras welcome!",
  );
  add(
    "Hive",
    "Library hours extended for finals",
    "Update",
    "",
    5,
    "The reading room is open until 10 pm on weekdays.",
  );
  return {
    me: "1",
    demo: true,
    media: false,
    hive: "Riverdale College",
    seen: 0,
    people: [
      { id: "1", name: "Maya Thomas", photo: 7 },
      { id: "2", name: "Arjun Nair", photo: 6 },
      { id: "3", name: "Diya Roy" },
    ],
    posts,
    marks: [],
    messages: [
      {
        id: "1",
        sender: "2",
        recipient: "1",
        body: "Hey Maya! Are you coming to Indie Night?",
        time: Date.now(),
        seen: false,
      },
    ],
  };
}
