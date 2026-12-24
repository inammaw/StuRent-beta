-- Platform authority is independent of membership and of student-editable data.
create table campus_private.platform_owners(
 account uuid primary key references auth.users on delete restrict
);
create table campus_private.college_requests(
 id uuid primary key default gen_random_uuid(),
 name text not null, city text not null, website text not null, contact text not null,
 submitted timestamptz not null default now(), decision text check(decision in ('approved','declined')),
 decided timestamptz, college uuid references public.colleges
);
create table campus_private.platform_log(
 id bigint generated always as identity primary key, actor uuid not null, college uuid,
 action text not null, detail text, logged_at timestamptz not null default now()
);
alter table campus_private.platform_owners enable row level security;
alter table campus_private.college_requests enable row level security;
alter table campus_private.platform_log enable row level security;
revoke all on campus_private.platform_owners,campus_private.college_requests,campus_private.platform_log from public,anon,authenticated;
create index on campus_private.college_requests(submitted desc);
create unique index pending_college on campus_private.college_requests(lower(name),lower(city)) where decision is null;

alter table public.colleges add city text not null default '', add website text not null default '',
 add lifecycle text not null default 'open' check(lifecycle in ('open','paused','suspended'));
create unique index unique_campus_name on public.colleges(lower(trim(name)),lower(trim(city)));
alter table public.profiles add admin_until timestamptz;
update public.profiles set admin_until=now()+interval '1 year' where campus_admin;
create unique index one_admin on public.profiles(college_id) where campus_admin;
alter table campus_private.admin_invites add expires_at timestamptz not null default now()+interval '14 days';
create unique index one_nominee on campus_private.admin_invites(campus);
create function campus_private.admin_dates() returns trigger language plpgsql set search_path='' as $$
begin
 if not new.campus_admin then new.admin_until:=null;
 elsif new.admin_until is null then new.admin_until:=now()+interval '1 year'; end if;
 return new;
end $$;
create trigger admin_dates before insert or update of campus_admin on public.profiles
 for each row execute function campus_private.admin_dates();

create or replace function campus_private.membership() returns uuid
language sql stable security definer set search_path='' as $$
 select p.college_id from public.profiles p join public.colleges c on c.id=p.college_id
 where p.id=(select auth.uid()) and c.lifecycle<>'suspended'
$$;
create function campus_private.is_platform_owner() returns boolean language sql stable security definer set search_path='' as $$
 select exists(select from campus_private.platform_owners o join auth.users u on u.id=o.account
 where o.account=auth.uid() and u.email_confirmed_at is not null)
$$;
create function public.platform_access() returns boolean language sql stable security invoker set search_path='' as $$
 select campus_private.is_platform_owner()
$$;
create function campus_private.active_admin() returns boolean language sql stable security definer set search_path='' as $$
 select exists(select from public.profiles where id=auth.uid() and campus_admin and admin_until>now() and college_id=public.my_college_id())
$$;

-- Keep the existing reviewed enrollment and moderation logic behind term checks.
alter function campus_private.student_review(text,jsonb) rename to student_review_internal;
alter function campus_private.admin_op(text,uuid) rename to admin_op_internal;
alter function campus_private.community_action(text,uuid,uuid,integer) rename to community_action_internal;
revoke all on function campus_private.student_review_internal(text,jsonb),campus_private.admin_op_internal(text,uuid),
 campus_private.community_action_internal(text,uuid,uuid,integer) from public,anon,authenticated;
create function campus_private.admin_op(op text,subject uuid) returns jsonb language plpgsql security definer set search_path='' as $$
begin
 if not campus_private.active_admin() then raise exception 'Administrator required';end if;
 return campus_private.admin_op_internal(op,subject);
end $$;
create function campus_private.community_action(op text,subject uuid,target uuid,score integer) returns void language plpgsql security definer set search_path='' as $$
begin
 if op in ('graduate','restore') and not campus_private.active_admin() then raise exception 'Administrator required';end if;
 perform campus_private.community_action_internal(op,subject,target,score);
end $$;
create function campus_private.student_review(op text,payload jsonb) returns jsonb language plpgsql security definer set search_path='' as $$
declare who uuid:=auth.uid(); target uuid; a campus_private.applications%rowtype;
begin
 if who is null then raise exception 'Authentication required';end if;
 if op in ('submit','claim') then perform pg_advisory_xact_lock(hashtextextended(who::text,1)); end if;
 if op='status' then
  if exists(select from public.profiles where id=who) and public.my_college_id() is null then
   return jsonb_build_object('status','suspended','colleges','[]'::jsonb);
  end if;
  select * into a from campus_private.applications where student=who;
  return jsonb_build_object('status',coalesce(a.status,'new'),'college',a.campus,
   'collegeName',(select name from public.colleges where id=a.campus),
   'colleges',coalesce((select jsonb_agg(jsonb_build_object('id',c.id,'name',c.name,'city',c.city) order by c.name,c.city)
    from public.colleges c join public.profiles p on p.college_id=c.id
    where c.lifecycle='open' and p.campus_admin and p.admin_until>now()),'[]'::jsonb));
 elsif op='submit' then
  target:=(payload->>'college')::uuid;
  perform 1 from public.colleges c join public.profiles p on p.college_id=c.id
    where c.id=target and c.lifecycle='open' and p.campus_admin and p.admin_until>now() for share of c;
  if not found then raise exception 'College unavailable';end if;
 elsif op='claim' then
  if public.my_college_id() is null then raise exception 'Membership required';end if;
 elsif not campus_private.active_admin() then raise exception 'Campus administrator required';
 end if;
 return campus_private.student_review_internal(op,payload);
end $$;

-- Additional restrictions also apply to owner-only rows and authenticated direct API use.
do $$
declare t text;
begin
 foreach t in array array['profiles','posts','messages','activity','club_members','likes','post_saves','event_rsvps',
 'private_details','market_requests','study_entries','chat_reactions','poll_choices','event_passes','chat_typing']
 loop
 execute format('create policy active_campus on public.%I as restrictive for all to authenticated using ((select public.my_college_id()) is not null) with check ((select public.my_college_id()) is not null)',t);
 end loop;
end $$;
create policy active_campus_docs on storage.objects as restrictive for all to authenticated
 using(bucket_id not in ('campus-documents','campus-images') or (select public.my_college_id()) is not null)
 with check(bucket_id not in ('campus-documents','campus-images') or (select public.my_college_id()) is not null);
create function campus_private.same_thread(original uuid,peer uuid,room uuid) returns boolean language sql stable security definer set search_path='' as $$
 select exists(select from public.messages m where m.id=original and m.college_id=public.my_college_id()
 and ((room is not null and m.club_id=room) or (peer is not null and
 ((m.sender_id=auth.uid() and m.recipient_id=peer) or (m.sender_id=peer and m.recipient_id=auth.uid())))))
$$;
create policy same_chat_reply on public.messages as restrictive for insert to authenticated
 with check(reply is null or campus_private.same_thread(reply,recipient_id,club_id));

create function public.request_college(college_name text,city_name text,site text,email text) returns void
language plpgsql security definer set search_path='' as $$
declare n text:=regexp_replace(trim(college_name),'[[:space:]]+',' ','g'); loc text:=trim(city_name); sender text:=lower(trim(email));
begin
 if not coalesce(length(n) between 3 and 140 and length(loc) between 2 and 80 and length(site)<=240 and
   site ~ '^https://[A-Za-z0-9.-]+[.][A-Za-z]{2,}(/[^[:space:]]*)?$' and length(sender)<=254 and sender ~ '^[^@[:space:]]+@[^@[:space:]]+[.][^@[:space:]]+$',false)
 then raise exception 'Check request details';end if;
 perform pg_advisory_xact_lock(78140353);
 if (select count(*) from campus_private.college_requests where submitted>now()-interval '1 hour')>=100
 then raise exception 'Try again later';end if;
 if exists(select from public.colleges c where lower(c.name)=lower(n) and lower(c.city)=lower(loc))
 or exists(select from campus_private.college_requests where contact=sender and submitted>now()-interval '1 hour') then return;end if;
 insert into campus_private.college_requests(name,city,website,contact) values(n,loc,site,sender) on conflict do nothing;
end $$;

-- Called only from the owner's RPC or the verified nominee's own sign-in.
create function campus_private.appoint(cid uuid, nominee uuid) returns void language plpgsql security definer set search_path='' as $$
declare member_campus uuid;
begin
 perform 1 from public.colleges where id=cid for update;
 if not found then raise exception 'Unknown college';end if;
 perform pg_advisory_xact_lock(hashtextextended(nominee::text,1));
 if not exists(select from auth.users where id=nominee and email_confirmed_at is not null) then raise exception 'Verified email required';end if;
 select college_id into member_campus from public.profiles where id=nominee for update;
 if member_campus is not null and member_campus<>cid or exists(select from campus_private.applications where student=nominee and status='pending' and campus<>cid)
 then raise exception 'Nominee belongs to a different college';end if;
 update public.profiles set campus_admin=false,official=false where campus_admin and college_id=cid and id<>nominee;
 if member_campus is null then
  delete from campus_private.applications where student=nominee and status in ('rejected','pending');
  insert into public.profiles(id,display_name,college_id,campus_admin,official) values(nominee,'Campus administrator',cid,true,true);
 else
  update public.profiles set campus_admin=true,official=true,admin_until=now()+interval '1 year' where id=nominee and college_id=cid;
 end if;
 delete from campus_private.admin_invites where campus=cid;
 insert into campus_private.admin_log(campus,actor,action,subject) values(cid,auth.uid(),'Administrator appointed for one year',nominee);
 insert into campus_private.platform_log(actor,college,action,detail) values(auth.uid(),cid,'Appointed for one year',(select display_name from public.profiles where id=nominee));
end $$;
create or replace function campus_private.claim_admin() returns boolean language plpgsql security definer set search_path='' as $$
declare cid uuid; mail text;
begin
 select lower(email) into mail from auth.users where id=auth.uid() and email_confirmed_at is not null;
 select campus into cid from campus_private.admin_invites where address=mail and expires_at>now();
 if cid is null then return false;end if;
 perform 1 from public.colleges where id=cid for update;
 if not exists(select from campus_private.admin_invites where address=mail and campus=cid and expires_at>now())
 or exists(select from public.profiles where id=auth.uid() and college_id<>cid)
 or exists(select from campus_private.applications where student=auth.uid() and status='pending' and campus<>cid) then return false;end if;
 perform campus_private.appoint(cid,auth.uid());
 return true;
end $$;

create function campus_private.college_control(op text, args jsonb) returns jsonb language plpgsql security definer set search_path='' as $$
declare
 cid uuid:=(args->>'college')::uuid; rid uuid:=(args->>'request')::uuid; nominee uuid:=(args->>'student')::uuid;
 n text:=regexp_replace(trim(args->>'name'),'[[:space:]]+',' ','g'); loc text:=trim(args->>'city');
 site text:=coalesce(trim(args->>'website'),''); mail text:=lower(trim(args->>'email'));
 detail_text text; old public.colleges%rowtype;
begin
 if not campus_private.is_platform_owner() then raise exception 'Main administrator required';end if;
 if op='overview' then
  return jsonb_build_object(
   'colleges',coalesce((select jsonb_agg(jsonb_build_object('id',c.id,'name',c.name,'city',c.city,'website',c.website,'status',c.lifecycle,
     'students',(select count(*) from public.profiles where college_id=c.id),
     'pending',(select count(*) from campus_private.applications where campus=c.id and status='pending'),
     'admin',p.display_name,'email',u.email,'until',p.admin_until,'adminId',p.id,'reserved',i.address,'expires',i.expires_at) order by c.name,c.city)
     from public.colleges c left join public.profiles p on p.college_id=c.id and p.campus_admin and p.admin_until>now()
     left join auth.users u on u.id=p.id left join campus_private.admin_invites i on i.campus=c.id and i.expires_at>now()),'[]'::jsonb),
   'requests',coalesce((select jsonb_agg(to_jsonb(r) order by r.submitted) from campus_private.college_requests r where r.decision is null),'[]'::jsonb),
   'audit',coalesce((select jsonb_agg(to_jsonb(l) order by l.id desc) from (select a.id,c.name,a.action,a.detail,a.logged_at from campus_private.platform_log a left join public.colleges c on c.id=a.college order by a.id desc limit 100) l),'[]'::jsonb));
 end if;
 if op='candidates' then
  return coalesce((select jsonb_agg(to_jsonb(t)) from (select id,display_name,username from public.profiles where college_id=cid
   and (coalesce(username,'') ilike '%'||left(coalesce(args->>'search',''),60)||'%' or display_name ilike '%'||left(coalesce(args->>'search',''),60)||'%')
   order by display_name,id limit 25) t),'[]'::jsonb);
 end if;
 if op in ('approve','decline') then
  perform 1 from campus_private.college_requests where id=rid and decision is null for update;
  if not found then raise exception 'Request already reviewed';end if;
 end if;
 if op in ('create','approve','edit') then
  if not coalesce(length(n) between 3 and 140 and length(loc)<=80 and (op='edit' or length(loc)>=2) and length(site)<=240
   and (site='' or site ~ '^https://[A-Za-z0-9.-]+[.][A-Za-z]{2,}(/[^[:space:]]*)?$'),false) then raise exception 'Check college details';end if;
  if op='edit' then
   update public.colleges set name=n,city=loc,website=site where id=cid;
   if not found then raise exception 'Unknown college';end if;
  else
   insert into public.colleges(name,city,website) values(n,loc,site) returning id into cid;
  end if;
  detail_text:=n||' · '||loc;
 elsif op='decline' then
  select name into detail_text from campus_private.college_requests where id=rid;
  cid:=null;
 else
  select * into old from public.colleges where id=cid for update;
  if not found then raise exception 'Unknown college';end if;
  if op in ('open','paused','suspended') then
   update public.colleges set lifecycle=op where id=cid;
  elsif op='revoke' then
   update public.profiles set campus_admin=false,official=false where college_id=cid and campus_admin and id=nominee;
   if not found then raise exception 'Administrator changed. Refresh first';end if;
   delete from campus_private.admin_invites where campus=cid;
  elsif op='cancel' then
   delete from campus_private.admin_invites where campus=cid;
  elsif op='appoint' then
   if not exists(select from public.profiles where id=nominee and college_id=cid) then raise exception 'Select a member of this college';end if;
   perform campus_private.appoint(cid,nominee);
   return jsonb_build_object('id',cid);
  elsif op='reserve' then
   if mail is null or length(mail)>254 or mail !~ '^[^@[:space:]]+@[^@[:space:]]+[.][^@[:space:]]+$' then raise exception 'Enter a valid email';end if;
   if exists(select from auth.users u join public.profiles p on p.id=u.id where lower(u.email)=mail and p.college_id<>cid)
    or exists(select from auth.users u join campus_private.applications a on a.student=u.id where lower(u.email)=mail and a.campus<>cid and a.status='pending')
   then raise exception 'Nominee belongs to a different college';end if;
   delete from campus_private.admin_invites where campus=cid or expires_at<=now();
   insert into campus_private.admin_invites(address,campus) values(mail,cid);
   detail_text:=mail;
  else raise exception 'Unknown operation';end if;
 end if;
 if op in ('approve','decline') then
  update campus_private.college_requests set decision=case when op='approve' then 'approved' else 'declined' end,decided=now(),college=cid where id=rid;
 end if;
 insert into campus_private.platform_log(actor,college,action,detail) values(auth.uid(),cid,op,detail_text);
 return jsonb_build_object('id',cid);
end $$;
create function public.college_control(op text,args jsonb default '{}') returns jsonb language sql security invoker set search_path='' as $$
 select campus_private.college_control(op,args)
$$;
revoke all on function campus_private.admin_dates(),campus_private.active_admin(),campus_private.appoint(uuid,uuid) from public,anon,authenticated;
revoke all on function public.platform_access(),campus_private.is_platform_owner(),campus_private.college_control(text,jsonb),public.college_control(text,jsonb),
 campus_private.student_review(text,jsonb),campus_private.admin_op(text,uuid),campus_private.community_action(text,uuid,uuid,integer),campus_private.same_thread(uuid,uuid,uuid) from public,anon;
grant execute on function public.platform_access(),campus_private.is_platform_owner(),campus_private.college_control(text,jsonb),public.college_control(text,jsonb),
 campus_private.student_review(text,jsonb),campus_private.admin_op(text,uuid),campus_private.community_action(text,uuid,uuid,integer),campus_private.same_thread(uuid,uuid,uuid) to authenticated;
revoke all on function public.request_college(text,text,text,text) from public;
grant execute on function public.request_college(text,text,text,text) to anon,authenticated;

-- Expired permissions are denied immediately by RPCs. Clean up badges hourly.
select cron.schedule('cambuzz-expire-campus-admin','7 * * * *',$job$
 update public.profiles set campus_admin=false,official=false where campus_admin and admin_until<=now();
 delete from campus_private.admin_invites where expires_at<=now();
 delete from campus_private.college_requests where decided<now()-interval '90 days';
$job$);
