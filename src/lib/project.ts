export const url =
  import.meta.env.VITE_SUPABASE_URL || "https://fflzxjtlrknrpyxndvfk.supabase.co";
export const key =
  import.meta.env.VITE_SUPABASE_PUBLISHABLE_KEY ||
  "sb_publishable_2xClmLuSsQXLnMAqLeeZSw_ywQcb-5i";
export const sections = {
  Hive: "hive",
  Events: "event",
  Clubs: "club",
  Market: "market",
} as const;
export type Section = keyof typeof sections;
export type Person = { id: string; name: string; photo?: number };
export type Post = {
  id: string;
  owner: string;
  kind: Section;
  title: string;
  body: string;
  tag: string;
  place: string;
  start: number;
  created: number;
  pic: number;
  image?: string;
};
export type Message = {
  id: string;
  sender: string;
  recipient?: string;
  club?: string;
  time: number;
  seen: boolean;
  body: string;
};
export type Mark = { uid: string; post: string; kind: string };
export type State = {
  me: string;
  hive: string;
  demo: boolean;
  seen: number;
  people: Person[];
  posts: Post[];
  messages: Message[];
  marks: Mark[];
  media: boolean;
};
