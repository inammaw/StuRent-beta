begin;
do $$
declare
  a uuid:=gen_random_uuid(); b uuid:=gen_random_uuid();
  c uuid:=gen_random_uuid(); club uuid:=gen_random_uuid();
  msg uuid:=gen_random_uuid(); listing uuid:=gen_random_uuid(); req uuid;
begin
  insert into public.colleges(id,name) values(c,'Community QA');
  insert into auth.users(id,email,email_confirmed_at) values(a,a::text||'@example.invalid',now()),(b,b::text||'@example.invalid',now());
  insert into public.profiles(id,college_id,display_name,campus_admin,details) values
    (a,c,'QA owner',true,'{}'),(b,c,'QA member',false,'{"semester":"8","year":"4"}');
  insert into public.posts(id,college_id,author_id,kind,title,category,body) values
    (club,c,a,'club','Art club','Art','Weekly'),(listing,c,a,'market','Book','Books','Good');
  insert into public.club_members(club_id,profile_id,role) values(club,b,'leader');
  insert into public.messages(id,college_id,sender_id,club_id,announcement,body) values(msg,c,a,club,'Hello','Welcome');
  perform set_config('request.jwt.claim.sub',a::text,true);
  set local role authenticated;
  perform public.community_action('graduate',b);
  if not exists(select from public.profiles where id=b and alumni_year is not null) then raise exception 'Graduation failed';end if;
  perform public.community_action('restore',b);
  perform public.community_action('spotlight',club,msg);
  perform public.community_action('handover',club,b);
  if not exists(select from public.posts where id=club and author_id=b and spotlight=msg) then raise exception 'Handover failed'; end if;
  insert into public.messages(college_id,sender_id,club_id,body) select c,a,club,'History '||i from generate_series(1,80) i;
  if (select count(*) from public.chat_window() where club_id=club) not between 61 and 62 then raise exception 'History limit failed';end if;
  if (select count(*) from public.chat_window(club,120) where club_id=club)<>81 then raise exception 'Older messages unavailable';end if;
  insert into public.activity(kind,post,body) values('report',club,'Review this') returning id into req;
  perform public.report_decision('Resolve',req,'Checked');
  if not exists(select from public.activity where id=req and resolved_at is not null) then raise exception 'Decision missing';end if;
  perform public.signal_typing(b);
  perform set_config('request.jwt.claim.sub',b::text,true);
  if not exists(select from public.chat_typing where sender=a) then raise exception 'Typing failed';end if;
  perform public.trade(listing,'pending');
  select id into req from public.market_requests where post_id=listing;
  perform set_config('request.jwt.claim.sub',a::text,true);
  perform public.trade(listing,'accepted',req);
  perform public.community_action('complete',listing,req);
  perform set_config('request.jwt.claim.sub',b::text,true);
  perform public.community_action('rate',listing,req,4);
  if (public.seller_summary(a)->>'average')::numeric<>4 then raise exception 'Rating failed';end if;
end $$;
select 'Community checks passed' as result;
rollback;
