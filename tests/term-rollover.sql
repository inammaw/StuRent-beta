begin;
do $$
declare
  c uuid:=gen_random_uuid();
  s uuid:=gen_random_uuid();
  base jsonb:='{"year":"1","semester":"2","department":"CS"}';
  info jsonb;
begin
  insert into public.colleges(id,name) values(c,'Calendar QA');
  insert into auth.users(id,email,email_confirmed_at) values(s,s::text||'@example.invalid',now());
  insert into public.profiles(id,display_name,college_id,details,term_as_of)
    values(s,'Calendar QA',c,base,date '2027-01-05');
  if campus_private.roll_terms('2027-05-30',s)<>0 then raise exception 'early May';end if;
  if campus_private.roll_terms('2027-05-31',s)<>1 then raise exception 'missed May';end if;
  select details into info from public.profiles where id=s;
  if info<>base||'{"year":"2","semester":"3"}'::jsonb then raise exception 'incorrect May increment';end if;
  if campus_private.roll_terms('2027-05-31',s)<>0 then raise exception 'repeated May';end if;
  if campus_private.roll_terms('2027-11-30',s)<>0 then raise exception 'early Dec';end if;
  if campus_private.roll_terms('2027-12-01',s)<>1 then raise exception 'missed Dec';end if;
  if campus_private.roll_terms('2027-12-01',s)<>0 then raise exception 'repeated Dec';end if;
  select details into info from public.profiles where id=s;
  if info<>base||'{"year":"2","semester":"4"}'::jsonb then raise exception 'incorrect Dec increment';end if;
  perform campus_private.roll_terms('2029-06-02',s);
  select details into info from public.profiles where id=s;
  if info<>base||'{"year":"4","semester":"7"}'::jsonb then raise exception 'catch up';end if;
  perform campus_private.roll_terms('2029-12-01',s);
  select details into info from public.profiles where id=s;
  if info<>base||'{"year":"4","semester":"8"}'::jsonb then raise exception 'final December';end if;
  if campus_private.roll_terms('2030-05-31',s)<>0 then raise exception 'final May';end if;
  if not exists(select from public.profiles where id=s and details=info and college_id=c) then raise exception 'final account changed';end if;
  perform campus_private.roll_terms('2032-12-02',s);
  select details into info from public.profiles where id=s;
  if info<>base||'{"year":"4","semester":"8"}'::jsonb then raise exception 'cap';end if;
  if campus_private.roll_terms('2033-05-31',s)<>0 then raise exception 'advanced after final';end if;
  if campus_private.advance_term(base,'2027-05-31','2027-06-01')<>base then raise exception 'same day signup';end if;
  if campus_private.advance_term('{}','2027-01-01','2028-01-01')<>'{}'::jsonb then raise exception 'missing term';end if;
end $$;
select 'Calendar checks passed' result;
rollback;
