create schema if not exists campus_private;
revoke all on schema campus_private from public, anon;
grant usage on schema campus_private to authenticated;
create table campus_private.invites(
  code_hash bytea primary key,
  college_id uuid not null references public.colleges on delete cascade,
  expires_at timestamptz not null default now()+interval '7 days'
);
alter table campus_private.invites enable row level security;
revoke all on campus_private.invites from public,anon,authenticated;
create unique index college_email_domain on public.colleges(lower(domain)) where domain is not null;

create function campus_private.membership() returns uuid
language sql stable security definer set search_path='' as $$
  select college_id from public.profiles where id=(select auth.uid())
$$;
create or replace function public.my_college_id() returns uuid
language sql stable security invoker set search_path='' as $$
  select campus_private.membership()
$$;
alter table public.profiles add column seen_at timestamptz;
create function campus_private.enroll(student text, code text) returns void
language plpgsql security definer set search_path='' as $$
declare
  student_id uuid := auth.uid();
  campus uuid;
  address text;
begin
  select email into address from auth.users where id=student_id and email_confirmed_at is not null;
  if address is null then raise exception 'Verify your email first'; end if;
  if nullif(trim(code),'') is null then
    select id into campus from public.colleges where lower(domain)=lower(split_part(address,'@',2));
  else
    delete from campus_private.invites where code_hash=sha256(convert_to(trim(code),'UTF8'))
      and expires_at>now() returning college_id into campus;
  end if;
  if campus is null then raise exception 'Use an approved college email or a valid invitation'; end if;
  insert into public.profiles(id,display_name,college_id) values(student_id,trim(student),campus);
end $$;
create function public.enroll(student text,code text) returns void
language sql security invoker set search_path='' as $$ select campus_private.enroll(student,code) $$;
revoke execute on all functions in schema campus_private from public, anon;
grant execute on all functions in schema campus_private to authenticated;
revoke execute on function public.enroll(text,text), public.my_college_id() from public,anon;
grant execute on function public.enroll(text,text), public.my_college_id() to authenticated;

create table public.likes(
  post_id uuid references public.posts on delete cascade,
  profile_id uuid references public.profiles on delete cascade,
  primary key(post_id,profile_id)
);
alter table public.likes enable row level security;
create policy likes_visible on public.likes for select to authenticated using
(exists(select 1 from public.posts where id=post_id));
create policy likes_create on public.likes for insert to authenticated with check
(profile_id=(select auth.uid()) and exists(select 1 from public.posts where id=post_id and kind='hive'));
create policy likes_delete on public.likes for delete to authenticated using(profile_id=(select auth.uid()));

revoke all on public.profiles,public.colleges,public.posts,public.club_members,public.event_rsvps,public.post_saves,public.likes,public.messages from public,anon,authenticated;
grant select on public.colleges,public.profiles,public.posts,public.club_members,public.event_rsvps,public.post_saves,public.likes,public.messages to authenticated;
grant update(seen_at) on public.profiles,public.messages to authenticated;
grant insert(college_id,author_id,kind,title,body,category,location,starts_at,image_path),delete on public.posts to authenticated;
grant insert(club_id,profile_id),delete on public.club_members to authenticated;
grant insert(post_id,profile_id),delete on public.likes,public.event_rsvps,public.post_saves to authenticated;
grant insert(college_id,sender_id,recipient_id,club_id,body) on public.messages to authenticated;
alter table public.posts add constraint valid_start check ((kind='event')=(starts_at is not null));
alter policy club_members_join_same_college on public.club_members with check
(profile_id=(select auth.uid()) and role='member' and exists(select 1 from public.posts where id=club_id and kind='club' and author_id<>(select auth.uid())));
create function public.in_club(room uuid) returns boolean language sql stable security invoker set search_path='' as $$
 select exists(select 1 from public.posts p where p.id=room and p.kind='club' and
 (p.author_id=(select auth.uid()) or exists(select 1 from public.club_members m where m.club_id=room and m.profile_id=(select auth.uid()))))
$$;
revoke execute on function public.in_club(uuid) from public,anon;
grant execute on function public.in_club(uuid) to authenticated;
alter policy messages_read_participant on public.messages using(
 college_id=(select public.my_college_id()) and
 ((club_id is null and (sender_id=(select auth.uid()) or recipient_id=(select auth.uid()))) or public.in_club(club_id)));
alter policy messages_send_same_college on public.messages with check(
 sender_id=(select auth.uid()) and college_id=(select public.my_college_id()) and
 (exists(select 1 from public.profiles p where p.id=recipient_id and p.id<>(select auth.uid())) or public.in_club(club_id)));
create index message_sender on public.messages(sender_id,created_at desc);
create index club_profile on public.club_members(profile_id);
create index post_author on public.posts(author_id);
create index saved_profile on public.post_saves(profile_id);
create index likes_profile on public.likes(profile_id);
create index rsvps_profile on public.event_rsvps(profile_id);
create index message_college on public.messages(college_id);
create index invite_college on campus_private.invites(college_id);
alter publication supabase_realtime add table public.messages,public.posts,public.club_members,public.likes,public.event_rsvps;
