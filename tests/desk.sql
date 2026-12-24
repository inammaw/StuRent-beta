begin;
do $$
declare
  a uuid:=gen_random_uuid(); b uuid:=gen_random_uuid();
  c uuid:=gen_random_uuid(); poll uuid:=gen_random_uuid();
  doc text:=a::text||'/'||gen_random_uuid()::text||'.pdf'; msg uuid:=gen_random_uuid(); event uuid:=gen_random_uuid();
begin
  insert into public.colleges(id,name) values(c,'Desk QA');
  insert into auth.users(id,email,email_confirmed_at) values(a,a::text||'@example.invalid',now()),(b,b::text||'@example.invalid',now());
  insert into public.profiles(id,college_id,display_name) values (a,c,'QA owner'),(b,c,'QA student');
  insert into public.posts(id,college_id,author_id,kind,title,category,body,info,starts_at) values
    (poll,c,a,'hive','Poll','Art','Weekly',jsonb_build_object('board','Polls','options',E'Mon\nTue'),null),
    (event,c,a,'event','Music','Music','Live music','{}',now()+interval '1 hour');
  insert into public.messages(id,college_id,sender_id,recipient_id,body,attachment) values(msg,c,a,b,'Welcome',doc);
  perform set_config('request.jwt.claim.sub',b::text,true);
  set local role authenticated;
  perform set_config('request.jwt.claim.sub',a::text,true);
  insert into storage.objects(bucket_id,name) values ('campus-documents',doc);
  perform set_config('request.jwt.claim.sub',b::text,true);
  if not exists(select from storage.objects where bucket_id='campus-documents' and name=doc) then raise exception 'PDF unavailable';end if;
  insert into public.study_entries(section,label,data) values ('Tasks','QA homework','{}');
  insert into public.chat_reactions(message,emoji) values(msg,'👍');
  update public.chat_reactions set emoji='❤️' where message=msg;
  insert into public.poll_choices(post,choice) values(poll,'Mon');
  insert into public.event_rsvps(post_id,profile_id) values(event,b);
  insert into public.event_passes(post_id) values(event);
  update public.event_passes set checked_in=true where post_id=event;
  if found then raise exception 'Invalid check-in'; end if;
  perform set_config('request.jwt.claim.sub',a::text,true);
  if exists(select from public.study_entries where student=b) then raise exception 'Planner visibility';end if;
  if not exists(select from public.chat_reactions where message=msg and emoji='❤️') then raise exception 'Reaction failed';end if;
  if not exists(select from public.poll_choices where post=poll and choice='Mon') then raise exception 'Poll failed';end if;
  update public.event_passes set checked_in=true where post_id=event;
  if not found then raise exception 'Attendance failed';end if;
  update public.event_passes set checked_in=true where post_id=event;
  if found then raise exception 'Duplicate check-in';end if;
end $$;
rollback;
