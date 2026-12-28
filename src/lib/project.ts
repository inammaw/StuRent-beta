export const url =
  import.meta.env.VITE_SUPABASE_URL ||
  "https://fflzxjtlrknrpyxndvfk.supabase.co";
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
export type Person = {
  alumni_year?: number;
  student_verified?: boolean;
  username?: string;
  id: string;
  name: string;
  photo?: number;
  avatar?: string;
  official?: boolean;
  details?: Record<string, string>;
};
export type Post = {
  spotlight?: string;
  gallery?: string[];
  privateGroup?: boolean;
  locked?: boolean;
  info?: Record<string, string>;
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
  announcement?: string;
  local?: boolean;
  pending?: boolean;
  failed?: boolean;
  id: string;
  sender: string;
  document?: string;
  recipient?: string;
  club?: string;
  time: number;
  seen: boolean;
  image?: string;
  reply?: string;
  body: string;
};
export type Mark = {
  role?: string;
  time?: number;
  uid: string;
  post: string;
  kind: string;
};
export type Activity = {
  parent?: string;
  id: string;
  actor: string;
  target?: string;
  post?: string;
  kind: string;
  body: string;
  created_at: string;
};
export type State = {
  admin?: boolean;
  requests?: {
    id: string;
    post_id: string;
    requester_id: string;
    rating?: number;
    completed_at?: string;
    note: string;
    status: string;
    updated_at?: string;
    created_at: string;
  }[];
  privateFields?: Record<string, string>;
  activity?: Activity[];
  more?: boolean;
  pending?: string[];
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
