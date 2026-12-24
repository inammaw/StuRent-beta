-- Privileged attributes are separate from student-editable profile/post JSON.
alter table public.posts add column spotlight uuid references public.messages(id) on delete set null,
  add column inherited_cover text;
alter table public.profiles add column alumni_year integer;
alter table public.market_requests add column completed_at timestamptz,
  add column rating smallint check (rating between 1 and 5);
create index market_reviewed on public.market_requests(post_id) where rating is not null;

create function campus_private.community_action(op text, subject uuid, target uuid, score integer)
returns void language plpgsql security definer set search_path='' as $$
declare
  who uuid:=auth.uid();
  campus uuid:=public.my_college_id();
  item public.posts%rowtype;
begin
  if campus is null then raise exception 'Membership required'; end if;
  if op in ('graduate','restore') then
    if not exists(select from public.profiles where id=who and campus_admin) then raise exception 'Administrator required'; end if;
    update public.profiles set alumni_year=case when op='graduate' then extract(year from now() at time zone 'Asia/Kolkata')::integer end
    where id=subject and college_id=campus and not campus_admin and ((op='graduate' and alumni_year is null) or (op='restore' and alumni_year is not null))
      and (op='restore' or (details->>'year'='4' and details->>'semester'='8'));
    if not found then raise exception 'Check student status'; end if;
    insert into campus_private.admin_log(campus,actor,action,subject) values(campus,who,case when op='graduate' then 'Graduation confirmed' else 'Student status restored' end,subject);
    return;
  end if;
  select * into item from public.posts where id=subject and college_id=campus and not hidden for update;
  if not found then raise exception 'Unavailable'; end if;
  if item.kind='club' and op='spotlight' and (item.author_id=who or campus_private.is_member(subject,true)) then
    if target is not null and not exists(select from public.messages where id=target and club_id=subject and announcement is not null)
    then raise exception 'Announcement unavailable'; end if;
    update public.posts set spotlight=target where id=subject;
  elsif item.kind='club' and op='handover' and item.author_id=who and target<>who then
    delete from public.club_members where club_id=subject and profile_id=target and role='leader'
      and exists(select from public.profiles where id=target and college_id=campus);
    if not found then raise exception 'Choose an existing admin'; end if;
    update public.posts set author_id=target,
      inherited_cover=case when image_path like campus::text||'/'||who::text||'/%' then image_path
        when image_path=inherited_cover then inherited_cover end where id=subject;
    insert into public.club_members(club_id,profile_id,role) values(subject,who,'leader')
      on conflict(club_id,profile_id) do update set role='leader';
  elsif item.kind='market' and op='complete' and item.author_id=who then
    update public.market_requests set completed_at=now(),updated_at=now()
      where post_id=subject and id=target and status='accepted' and completed_at is null;
    if not found then raise exception 'No active transaction'; end if;
    update public.posts set info=info||'{"status":"Sold"}'::jsonb where id=subject;
  elsif item.kind='market' and op='rate' and score between 1 and 5 then
    update public.market_requests set rating=score,updated_at=now()
      where post_id=subject and id=target and requester_id=who and status='accepted' and completed_at is not null and rating is null;
    if not found then raise exception 'Feedback unavailable'; end if;
  else raise exception 'Action unavailable'; end if;
end $$;
create function public.community_action(op text,subject uuid,target uuid default null,score integer default null)
returns void language sql security invoker set search_path='' as $$
 select campus_private.community_action(op,subject,target,score)
$$;
create function campus_private.seller_summary(seller uuid) returns jsonb language sql stable security definer set search_path='' as $$
 select jsonb_build_object('average',round(avg(r.rating),1),'total',count(*)) from public.market_requests r join public.posts p on p.id=r.post_id
 where p.author_id=seller and p.college_id=public.my_college_id() and p.kind='market' and not p.hidden and r.rating is not null
$$;
create function public.seller_summary(seller uuid) returns jsonb language sql stable security invoker set search_path='' as $$
 select campus_private.seller_summary(seller)
$$;
revoke execute on function campus_private.community_action(text,uuid,uuid,integer), public.community_action(text,uuid,uuid,integer), campus_private.seller_summary(uuid),public.seller_summary(uuid) from public,anon;
grant execute on function campus_private.community_action(text,uuid,uuid,integer), public.community_action(text,uuid,uuid,integer), campus_private.seller_summary(uuid),public.seller_summary(uuid) to authenticated;

-- Keep inherited club covers and additional product images scoped to visible records.
create policy campus_extra_photos on storage.objects for select to authenticated using (
 bucket_id='campus-images' and split_part(name,'/',1)=public.my_college_id()::text and exists(
  select from public.posts p where
  (p.kind='club' and p.inherited_cover=objects.name and p.image_path=objects.name)
  or (p.kind='market' and p.author_id::text=objects.owner_id and (p.info->>'photo2'=objects.name or p.info->>'photo3'=objects.name))
 )
);

-- Only one ephemeral typing signal per sender. No draft contents are sent.
create table public.chat_typing (
 sender uuid primary key references public.profiles on delete cascade,
 recipient uuid not null references public.profiles on delete cascade,
 touched timestamptz not null default now()
);
alter table public.chat_typing enable row level security;
revoke all on public.chat_typing from public,anon,authenticated;
grant select on public.chat_typing to authenticated;
create policy typing_recipient on public.chat_typing for select to authenticated using (
 recipient=(select auth.uid()) and touched>now()-interval '6 seconds' and campus_private.allowed_dm(sender) and exists (select from public.profiles where id=sender and college_id=public.my_college_id())
);
create function campus_private.signal_typing(peer uuid) returns void language plpgsql security definer set search_path='' as $$
begin
 if peer<>auth.uid() and campus_private.allowed_dm(peer) and exists(select from public.profiles where id=peer and college_id=public.my_college_id()) then
  insert into public.chat_typing(sender,recipient) values(auth.uid(),peer)
   on conflict(sender) do update set recipient=peer,touched=now() where public.chat_typing.touched<now()-interval '2 seconds';
 end if;
end $$;
create function public.signal_typing(peer uuid) returns void language sql security invoker set search_path='' as $$ select campus_private.signal_typing(peer) $$;
revoke execute on function public.signal_typing(uuid),campus_private.signal_typing(uuid) from public,anon;
grant execute on function public.signal_typing(uuid),campus_private.signal_typing(uuid) to authenticated;
alter publication supabase_realtime add table public.chat_typing;
select cron.schedule('cambuzz-clear-typing','* * * * *',$job$delete from public.chat_typing where touched<now()-interval '6 seconds'$job$);
