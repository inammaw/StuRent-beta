alter table public.messages add column announcement text
  check (announcement is null or (club_id is not null and length(trim(announcement)) between 1 and 100));
grant insert(announcement) on public.messages to authenticated;
create policy leader_announcements on public.messages as restrictive for insert to authenticated
with check (announcement is null or
  exists (select from public.posts p where p.id=messages.club_id and p.kind='club' and p.author_id=(select auth.uid()))
  or exists (select from public.club_members m where m.club_id=messages.club_id and m.profile_id=(select auth.uid()) and m.role='leader')
);
