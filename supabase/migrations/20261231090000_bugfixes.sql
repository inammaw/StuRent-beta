-- Escape LIKE wildcards when searching college admin candidates.
create or replace function campus_private.college_control(op text, args jsonb) returns jsonb language plpgsql security definer set search_path='' as $$
declare
 cid uuid:=(args->>'college')::uuid; rid uuid:=(args->>'request')::uuid; nominee uuid:=(args->>'student')::uuid;
 n text:=regexp_replace(trim(args->>'name'),'[[:space:]]+',' ','g'); loc text:=trim(args->>'city');
 site text:=coalesce(trim(args->>'website'),''); mail text:=lower(trim(args->>'email'));
 pattern text; detail_text text; old public.colleges%rowtype;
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
  pattern:='%'||replace(replace(replace(left(coalesce(args->>'search',''),60),'\','\\'),'%','\%'),'_','\_')||'%';
  return coalesce((select jsonb_agg(to_jsonb(t)) from (select id,display_name,username from public.profiles where college_id=cid
   and (coalesce(username,'') ilike pattern escape '\' or display_name ilike pattern escape '\')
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
