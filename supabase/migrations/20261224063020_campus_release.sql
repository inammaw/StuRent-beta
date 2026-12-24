-- Campus administration and private groups. No client grants on role or moderation columns.
alter table public.profiles add column campus_admin boolean not null default false;
alter table public.posts add column private_group boolean not null default false,
 add column locked boolean not null default false, add column hidden boolean not null default false;
alter table public.activity add column resolved_at timestamptz;
create table campus_private.admin_log (
 id bigint generated always as identity primary key, campus uuid not null, actor uuid not null,
 action text not null, subject uuid, logged_at timestamptz default now()
);
create index admin_log_campus on campus_private.admin_log(campus,logged_at desc);
create table campus_private.admin_invites (
 address text primary key, campus uuid not null references public.colleges on delete cascade);
revoke all on campus_private.admin_log,campus_private.admin_invites from public,anon,authenticated;
alter table campus_private.admin_log enable row level security;
alter table campus_private.admin_invites enable row level security;

create function campus_private.claim_admin() returns boolean language plpgsql security definer set search_path='' as $$
declare campus_id uuid;
begin
 delete from campus_private.admin_invites i using auth.users u where u.id=auth.uid()
 and u.email_confirmed_at is not null and lower(u.email)=i.address returning i.campus into campus_id;
 if campus_id is null then return false; end if;
 insert into public.profiles(id,display_name,college_id,campus_admin,official)
 values(auth.uid(),'Campus administrator',campus_id,true,true)
 on conflict(id) do update set campus_admin=true,official=true where profiles.college_id=campus_id;
 if not found then raise exception 'Campus mismatch'; end if;
 insert into campus_private.admin_log(campus,actor,action) values(campus_id,auth.uid(),'Admin activated');
 return true;
end $$;
create function public.claim_admin() returns boolean language sql security invoker set search_path='' as $$ select campus_private.claim_admin() $$;

create function campus_private.admin_op(op text, subject uuid) returns jsonb language plpgsql security definer set search_path='' as $$
declare campus_id uuid; invitation text;
begin
 select college_id into campus_id from public.profiles where id=auth.uid() and campus_admin;
 if campus_id is null then raise exception 'Administrator required'; end if;
 if op='overview' then
 return jsonb_build_object(
 'reports',coalesce((select jsonb_agg(r order by r.created_at desc) from (
 select a.id,a.body,a.created_at,a.target,a.post,a.actor,a.resolved_at from public.activity a join public.profiles p on p.id=a.actor
 where a.kind='report' and p.college_id=campus_id order by a.resolved_at nulls first,a.created_at desc limit 200) r),'[]'),
 'hidden',coalesce((select jsonb_agg(jsonb_build_object('id',id,'title',title)) from public.posts where college_id=campus_id and hidden and not private_group),'[]'),
 'audit',coalesce((select jsonb_agg(l order by l.logged_at desc) from (select actor,action,log.subject,logged_at from campus_private.admin_log log where campus=campus_id order by logged_at desc limit 60) l),'[]'),
 'invites',(select count(*) from campus_private.invites where college_id=campus_id and expires_at>now()));
 elsif op='Invite' then
 invitation:=replace(gen_random_uuid()::text,'-','');
 insert into campus_private.invites(code_hash,college_id) values(sha256(convert_to(invitation,'UTF8')),campus_id);
 elsif op in ('Verify','Unverify') then
 update public.profiles set official=(op='Verify') where college_id=campus_id and id=subject and not campus_admin;
 elsif op in ('Hide','Restore') then
 update public.posts set hidden=(op='Hide') where college_id=campus_id and id=subject and not private_group;
 elsif op in ('Resolve','Reopen') then
 update public.activity a set resolved_at=case when op='Resolve' then now() end
 where a.id=subject and a.kind='report' and exists(select from public.profiles p where p.id=a.actor and p.college_id=campus_id);
 else raise exception 'Unknown operation'; end if;
 if not found then raise exception 'Action unavailable'; end if;
 insert into campus_private.admin_log(campus,actor,action,subject) values(campus_id,auth.uid(),op,subject);
 return jsonb_build_object('code',invitation);
end $$;
create function public.admin_op(op text,subject uuid default null) returns jsonb language sql security invoker set search_path='' as $$ select campus_private.admin_op(op,subject) $$;

create function campus_private.is_member(room uuid,leader_only boolean default false) returns boolean language sql stable security definer set search_path='' as $$
 select exists(select from public.club_members where club_id=room and profile_id=auth.uid() and (role='leader' or (not leader_only and role='member')))
$$;
create policy visible_posts on public.posts as restrictive for select to authenticated using(
 not hidden and (not private_group or author_id=(select auth.uid()) or campus_private.is_member(id)));
create policy prevent_private_join on public.club_members as restrictive for insert to authenticated
 with check(exists(select from public.posts where id=club_id and not private_group));
create policy announcement_only on public.messages as restrictive for insert to authenticated with check(
 club_id is null or exists(select from public.posts p where p.id=club_id and (not p.locked or p.author_id=(select auth.uid()) or campus_private.is_member(p.id,true))));
create function campus_private.room_op(op text,room uuid,student uuid,title text) returns uuid language plpgsql security definer set search_path='' as $$
declare campus_id uuid:=public.my_college_id(); owner_id uuid; is_private boolean;
begin
 if campus_id is null then raise exception 'Enrollment required'; end if;
 if op='Create' then
 insert into public.posts(college_id,author_id,kind,title,body,category,private_group,image_path,info)
 values(campus_id,auth.uid(),'club',trim(title),'Only invited students can read this conversation.','Private group',true,'9','{"access":"Closed"}') returning id into room;
 return room;
 end if;
 select p.author_id,p.private_group into owner_id,is_private from public.posts p
 where p.id=room and p.college_id=campus_id and p.kind='club' and not p.hidden for update;
 if owner_id is null or (owner_id<>auth.uid() and not campus_private.is_member(room,true)) then raise exception 'Room admin required'; end if;
 if op in ('Lock','Unlock') then
 update public.posts set locked=(op='Lock') where id=room;
 elsif op='Add' and is_private and student<>owner_id and campus_private.allowed_dm(student) and exists(select from public.profiles where id=student and college_id=campus_id) then
 insert into public.club_members(club_id,profile_id) values(room,student);
 elsif op='Remove' then
 delete from public.club_members where club_id=room and profile_id=student and role<>'leader';
 elsif op='Approve' then
 update public.club_members set role='member' where club_id=room and profile_id=student and role='pending';
 else raise exception 'Action unavailable'; end if;
 if not found then raise exception 'Member unavailable'; end if;
 return room;
end $$;
create function public.room_op(op text,room uuid default null,student uuid default null,title text default null) returns uuid language sql security invoker set search_path='' as $$select campus_private.room_op(op,room,student,title)$$;

-- All request transitions lock the listing first and only one acceptance can exist.
alter table public.market_requests add column updated_at timestamptz not null default now();
create unique index one_acceptance on public.market_requests(post_id) where status='accepted';
revoke insert(post_id,requester_id,note),update(status) on public.market_requests from authenticated;
create function campus_private.trade(listing uuid,decision text,request_id uuid,note_text text) returns void language plpgsql security definer set search_path='' as $$
declare item public.posts%rowtype; buyer uuid; current_status text;
begin
 select * into item from public.posts where id=listing and college_id=public.my_college_id() and kind='market' and not hidden for update;
 if not found then raise exception 'Listing unavailable'; end if;
 if decision='pending' and item.author_id<>auth.uid() and coalesce(item.info->>'status','Available')='Available' and campus_private.allowed_dm(item.author_id) then
 insert into public.market_requests(post_id,requester_id,note) values(listing,auth.uid(),coalesce(note_text,''))
 on conflict(post_id,requester_id) do update set status='pending',note=excluded.note,created_at=now(),updated_at=now() where market_requests.status='cancelled';
 if not found then raise exception 'Already requested'; end if;
 return;
 end if;
 select requester_id,status into buyer,current_status from public.market_requests where post_id=listing and id=request_id;
 if not found or current_status<>'pending' then raise exception 'Request unavailable'; end if;
 if decision='cancelled' and buyer=auth.uid() then null;
 elsif decision in ('accepted','declined') and item.author_id=auth.uid() then
 if decision='accepted' then
 if coalesce(item.info->>'status','Available')<>'Available' then raise exception 'Listing unavailable'; end if;
 update public.posts set info=info||'{"status":"Reserved"}' where id=listing;
 update public.market_requests set status='declined',updated_at=now() where post_id=listing and id<>request_id and status='pending';
 end if;
 else raise exception 'Action unavailable'; end if;
 update public.market_requests set status=decision,updated_at=now() where id=request_id;
end $$;
create function public.trade(listing uuid,decision text,request_id uuid default null,note_text text default '') returns void language sql security invoker set search_path='' as $$select campus_private.trade(listing,decision,request_id,note_text)$$;
create function campus_private.prevent_relist() returns trigger language plpgsql security definer set search_path='' as $$
begin
 if new.kind='market' and coalesce(new.info->>'status','Available') not in ('Reserved','Sold') and exists(select from public.market_requests where post_id=new.id and status='accepted') then raise exception 'Already reserved'; end if;
 return new;
end $$;
create trigger prevent_relist before update of info on public.posts for each row execute function campus_private.prevent_relist();
alter publication supabase_realtime add table public.market_requests;
revoke execute on all functions in schema campus_private from public,anon;
revoke execute on function public.claim_admin(),public.admin_op(text,uuid),public.room_op(text,uuid,uuid,text),public.trade(uuid,text,uuid,text) from public,anon;
grant execute on function public.claim_admin(),public.admin_op(text,uuid),public.room_op(text,uuid,uuid,text),public.trade(uuid,text,uuid,text),campus_private.claim_admin(),campus_private.admin_op(text,uuid),campus_private.room_op(text,uuid,uuid,text),campus_private.trade(uuid,text,uuid,text),campus_private.is_member(uuid,boolean) to authenticated;
