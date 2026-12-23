create extension if not exists pgcrypto;

create table public.colleges (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  domain text,
  created_at timestamptz not null default now()
);

create table public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  college_id uuid not null references public.colleges(id) on delete restrict,
  display_name text not null check (char_length(display_name) between 1 and 80),
  avatar_path text,
  created_at timestamptz not null default now()
);

create table public.posts (
  id uuid primary key default gen_random_uuid(),
  college_id uuid not null references public.colleges(id) on delete cascade,
  author_id uuid not null references public.profiles(id) on delete cascade,
  kind text not null check (kind in ('hive','event','club','market')),
  title text not null check (char_length(title) between 1 and 120),
  body text not null check (char_length(body) between 1 and 4000),
  category text not null check (char_length(category) between 1 and 40),
  location text,
  starts_at timestamptz,
  image_path text,
  created_at timestamptz not null default now()
);

create table public.club_members (
  club_id uuid not null references public.posts(id) on delete cascade,
  profile_id uuid not null references public.profiles(id) on delete cascade,
  role text not null default 'member' check (role in ('leader','member')),
  joined_at timestamptz not null default now(),
  primary key (club_id, profile_id)
);

create table public.post_saves (
  post_id uuid not null references public.posts(id) on delete cascade,
  profile_id uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (post_id, profile_id)
);

create table public.event_rsvps (
  post_id uuid not null references public.posts(id) on delete cascade,
  profile_id uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (post_id, profile_id)
);

create table public.messages (
  id uuid primary key default gen_random_uuid(),
  college_id uuid not null references public.colleges(id) on delete cascade,
  sender_id uuid not null references public.profiles(id) on delete cascade,
  recipient_id uuid references public.profiles(id) on delete cascade,
  club_id uuid references public.posts(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 2000),
  created_at timestamptz not null default now(),
  seen_at timestamptz,
  check ((recipient_id is not null) <> (club_id is not null))
);

create index posts_college_created on public.posts (college_id, created_at desc);
create index messages_recipient on public.messages (recipient_id, created_at desc);
create index messages_club on public.messages (club_id, created_at desc);
create index profiles_college on public.profiles (college_id);

alter table public.colleges enable row level security;
alter table public.profiles enable row level security;
alter table public.posts enable row level security;
alter table public.club_members enable row level security;
alter table public.post_saves enable row level security;
alter table public.event_rsvps enable row level security;
alter table public.messages enable row level security;

create or replace function public.my_college_id()
returns uuid
language sql
stable
security invoker
set search_path = public
as $$
  select college_id from public.profiles where id = (select auth.uid())
$$;

create policy colleges_read_member on public.colleges
for select to authenticated
using (id = (select public.my_college_id()));

create policy profiles_read_same_college on public.profiles
for select to authenticated
using (college_id = (select public.my_college_id()));

create policy profiles_update_self on public.profiles
for update to authenticated
using (id = (select auth.uid()))
with check (id = (select auth.uid()) and college_id = (select public.my_college_id()));

create policy posts_read_same_college on public.posts
for select to authenticated
using (college_id = (select public.my_college_id()));

create policy posts_create_same_college on public.posts
for insert to authenticated
with check (author_id = (select auth.uid()) and college_id = (select public.my_college_id()));

create policy posts_update_owner on public.posts
for update to authenticated
using (author_id = (select auth.uid()) and college_id = (select public.my_college_id()))
with check (author_id = (select auth.uid()) and college_id = (select public.my_college_id()));

create policy posts_delete_owner on public.posts
for delete to authenticated
using (author_id = (select auth.uid()) and college_id = (select public.my_college_id()));

create policy club_members_read_same_college on public.club_members
for select to authenticated
using (exists (select 1 from public.posts p where p.id = club_id and p.college_id = (select public.my_college_id())));

create policy club_members_join_same_college on public.club_members
for insert to authenticated
with check (profile_id = (select auth.uid()) and exists (select 1 from public.posts p where p.id = club_id and p.kind = 'club' and p.college_id = (select public.my_college_id())));

create policy club_members_leave_self on public.club_members
for delete to authenticated
using (profile_id = (select auth.uid()));

create policy post_saves_self on public.post_saves
for all to authenticated
using (profile_id = (select auth.uid()))
with check (profile_id = (select auth.uid()) and exists (select 1 from public.posts p where p.id = post_id and p.college_id = (select public.my_college_id())));

create policy event_rsvps_read_same_college on public.event_rsvps
for select to authenticated
using (exists (select 1 from public.posts p where p.id = post_id and p.college_id = (select public.my_college_id())));

create policy event_rsvps_self on public.event_rsvps
for all to authenticated
using (profile_id = (select auth.uid()))
with check (profile_id = (select auth.uid()) and exists (select 1 from public.posts p where p.id = post_id and p.kind = 'event' and p.college_id = (select public.my_college_id())));

create policy messages_read_participant on public.messages
for select to authenticated
using (
  sender_id = (select auth.uid())
  or recipient_id = (select auth.uid())
  or exists (select 1 from public.club_members cm where cm.club_id = messages.club_id and cm.profile_id = (select auth.uid()))
);

create policy messages_send_same_college on public.messages
for insert to authenticated
with check (
  sender_id = (select auth.uid())
  and college_id = (select public.my_college_id())
  and (
    (recipient_id is not null and exists (select 1 from public.profiles p where p.id = recipient_id and p.college_id = (select public.my_college_id())))
    or
    (club_id is not null and exists (select 1 from public.club_members cm where cm.club_id = messages.club_id and cm.profile_id = (select auth.uid())))
  )
);

create policy messages_seen_recipient on public.messages
for update to authenticated
using (recipient_id = (select auth.uid()))
with check (recipient_id = (select auth.uid()) and college_id = (select public.my_college_id()));

grant select, insert, update, delete on all tables in schema public to authenticated;
grant execute on function public.my_college_id() to authenticated;
