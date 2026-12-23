alter table public.profiles add column details jsonb default '{}' not null check(length(details::text)<3000), add column official boolean default false not null;
grant update(display_name,avatar_path,details) on public.profiles to authenticated;
alter table public.posts add column info jsonb default '{}' not null check(length(info::text)<2000);
grant insert(info),update(title,body,category,location,starts_at,image_path,info) on public.posts to authenticated;
alter table public.messages add column attachment text, add column reply uuid;
grant insert(attachment,reply) on public.messages to authenticated;
create table public.activity(
 id uuid primary key default gen_random_uuid(), actor uuid not null default auth.uid() references public.profiles on delete cascade,
 target uuid references public.profiles on delete cascade, post uuid references public.posts on delete cascade,
 kind text not null check(kind in ('block','mute','comment','report','reminder')),
 body text default '' not null check(length(body)<=1000), created_at timestamptz not null default now(),
 check(case when kind in ('comment','reminder') then post is not null when kind='block' then target is not null else target is not null or post is not null end));
create index activity_actor on public.activity(actor,kind);
create index activity_target on public.activity(target);
create index activity_post on public.activity(post);
alter table public.activity enable row level security;
revoke all on public.activity from public,anon,authenticated;
grant select,insert(target,post,kind,body),delete on public.activity to authenticated;
create policy own_activity on public.activity for select to authenticated using(actor=(select auth.uid()) or (kind='comment' and exists(select from public.posts where id=post)));
create policy add_activity on public.activity for insert to authenticated with check(actor=(select auth.uid()) and (target is null or exists(select from public.profiles where id=target)) and (post is null or exists(select from public.posts where id=post)));
create policy remove_activity on public.activity for delete to authenticated using(actor=(select auth.uid()) and kind<>'report');
create function campus_private.allowed_dm(other_id uuid) returns boolean language sql stable security definer set search_path='' as $$
 select not exists(select from public.activity where kind='block' and ((actor=auth.uid() and target=other_id) or (actor=other_id and target=auth.uid()))) $$;
create policy respect_blocks on public.messages as restrictive for insert to authenticated with check(recipient_id is null or campus_private.allowed_dm(recipient_id));
alter table public.club_members drop constraint club_members_role_check, add constraint club_members_role_check check(role in ('leader','member','pending'));
grant update(role),insert(role) on public.club_members to authenticated;
alter policy club_members_join_same_college on public.club_members with check(profile_id=(select auth.uid()) and exists(select from public.posts where id=club_id and kind='club' and author_id<>(select auth.uid()) and role=case coalesce(info->>'access','Open') when 'Open' then 'member' when 'Approval' then 'pending' else '-' end));
create policy manage_members on public.club_members for update to authenticated using(exists(select from public.posts where id=club_id and author_id=(select auth.uid())));
create policy remove_member on public.club_members for delete to authenticated using(exists(select from public.posts where id=club_id and author_id=(select auth.uid())));
create or replace function public.in_club(room uuid) returns boolean language sql stable security invoker set search_path='' as $$
 select exists(select from public.posts p where p.id=room and p.kind='club' and (p.author_id=(select auth.uid()) or exists(select from public.club_members m where m.club_id=room and m.profile_id=(select auth.uid()) and m.role<>'pending'))) $$;
grant delete on public.messages to authenticated;
create policy moderate on public.messages for delete to authenticated using(club_id is not null and (exists(select from public.posts where id=club_id and author_id=(select auth.uid())) or exists(select from public.club_members m where m.club_id=messages.club_id and m.profile_id=(select auth.uid()) and m.role='leader')));
create function campus_private.close_account(confirmation text) returns void language plpgsql security definer set search_path='' as $$
begin
 if confirmation is distinct from 'DELETE' or auth.uid() is null then raise exception 'Confirmation required'; end if;
 delete from auth.users where id=auth.uid();
end $$;
create function public.close_account(confirmation text) returns void language sql security invoker set search_path='' as $$ select campus_private.close_account(confirmation) $$;
revoke execute on function public.close_account(text),campus_private.close_account(text),campus_private.allowed_dm(uuid) from public,anon;
grant execute on function public.close_account(text),campus_private.close_account(text),campus_private.allowed_dm(uuid) to authenticated;
alter publication supabase_realtime add table public.activity,public.profiles;
