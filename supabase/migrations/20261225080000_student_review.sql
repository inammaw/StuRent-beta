-- Profiles are memberships. Never create a student profile until review succeeds.
drop function public.enroll(text,text);
drop function campus_private.enroll(text,text);
alter table public.profiles add column username text unique;

create table campus_private.applications (
  student uuid primary key references auth.users on delete cascade,
  request uuid not null default gen_random_uuid() unique,
  campus uuid not null references public.colleges,
  status text not null check(status in ('pending','approved','rejected')),
  submitted timestamptz not null default now(),
  full_name text, roll text, department text, study_year int, semester int,
  handle text unique check(handle ~ '^[a-z][a-z0-9_]{2,23}$'),
  invited boolean not null default false,
  photo text,
  check(status <> 'pending' or (photo is not null and handle is not null))
);
create index applications_queue on campus_private.applications(campus,status,submitted);
alter table campus_private.applications enable row level security;
revoke all on campus_private.applications from public,anon,authenticated;

create function campus_private.student_review(op text, payload jsonb) returns jsonb
language plpgsql security definer set search_path='' as $$
declare
  who uuid:=auth.uid();
  home uuid;
  admin boolean;
  a campus_private.applications%rowtype;
  handle_in text:=lower(trim(payload->>'username'));
  code text:=nullif(trim(payload->>'invite'),'');
  target uuid;
  result jsonb;
begin
  if who is null then raise exception 'Authentication required'; end if;
  select college_id,campus_admin into home,admin from public.profiles where id=who;
  if op='status' then
    select * into a from campus_private.applications where student=who;
    return jsonb_build_object('status',coalesce(a.status,'new'),'college',a.campus,
      'colleges',(select coalesce(jsonb_agg(jsonb_build_object('id',c.id,'name',c.name) order by c.name),'[]')
       from public.colleges c where exists(select from public.profiles p where p.college_id=c.id and p.campus_admin)));
  end if;
  if op in ('submit','claim') and (handle_in is null or handle_in !~ '^[a-z][a-z0-9_]{2,23}$') then
    raise exception 'Invalid username';
  end if;
  if op='claim' and home is not null then
    update public.profiles set username=handle_in where id=who and username is null;
    if not found then raise exception 'Username already assigned'; end if;
    insert into campus_private.applications(student,campus,status,handle)
      values(who,home,'approved',handle_in);
    return '{}'::jsonb;
  end if;
  if op='submit' and home is null then
    if not exists(select from auth.users where id=who and email_confirmed_at is not null) then
      raise exception 'Verify email first';
    end if;
    target:=(payload->>'college')::uuid;
    if not exists(select from public.profiles where college_id=target and campus_admin) then
      raise exception 'College unavailable';
    end if;
    delete from campus_private.applications where student=who and status='rejected';
    if exists(select from campus_private.applications where student=who) then raise exception 'Already submitted'; end if;
    if code is not null then
      delete from campus_private.invites where college_id=target and expires_at>now()
        and code_hash=sha256(convert_to(code,'UTF8'));
      if not found then raise exception 'Invalid invitation'; end if;
    end if;
    if not coalesce(
      length(trim(payload->>'name')) between 1 and 80 and
      length(trim(payload->>'roll')) between 1 and 40 and
      length(trim(payload->>'department')) between 1 and 100 and
      (payload->>'year')::int between 1 and 8 and
      (payload->>'semester')::int between 1 and 16 and
      length(payload->>'photo') between 40 and 700000 and
      left(payload->>'photo',5)='UklGR' and
      substring(decode(payload->>'photo','base64') from 9 for 4)=convert_to('WEBP','UTF8'),false)
      then raise exception 'Incomplete registration'; end if;
    insert into campus_private.applications(student,campus,status,full_name,roll,department,study_year,semester,handle,invited,photo)
      values(who,target,'pending',trim(payload->>'name'),trim(payload->>'roll'),trim(payload->>'department'),
        (payload->>'year')::int,(payload->>'semester')::int,handle_in,code is not null,payload->>'photo');
    return '{}'::jsonb;
  end if;
  if admin is not true then raise exception 'Campus administrator required'; end if;
  if op='queue' then
    select coalesce(jsonb_agg(jsonb_build_object('id',request,'name',full_name,'username',handle,'roll',roll,
      'department',department,'year',study_year,'semester',semester,'invited',invited,'submitted',submitted)
      order by submitted),'[]') into result from campus_private.applications where campus=home and status='pending';
    return result;
  end if;
  select * into a from campus_private.applications where request=(payload->>'id')::uuid
    and campus=home and status='pending' and student<>who for update;
  if not found then raise exception 'Request unavailable'; end if;
  if op='photo' then return to_jsonb(a.photo); end if;
  if op='approve' then
    insert into public.profiles(id,college_id,display_name,username)
      values(a.student,home,a.full_name,a.handle);
  elsif op is distinct from 'reject' then raise exception 'Unknown operation'; end if;
  update campus_private.applications set status=case when op='approve' then 'approved' else 'rejected' end,
    photo=null,handle=case when op='approve' then handle end,
    full_name=null,roll=null,department=null,study_year=null,semester=null
    where request=a.request;
  insert into campus_private.admin_log(campus,actor,action,subject)
    values(home,who,case when op='approve' then 'Student approved' else 'Registration rejected' end,a.student);
  return '{}'::jsonb;
end $$;
create function public.student_review(op text,payload jsonb default '{}') returns jsonb
language sql security invoker set search_path='' as $$select campus_private.student_review(op,payload)$$;
revoke execute on function public.student_review(text,jsonb),campus_private.student_review(text,jsonb) from public,anon;
grant execute on function public.student_review(text,jsonb),campus_private.student_review(text,jsonb) to authenticated;
