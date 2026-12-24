-- A public badge reflects an administrator's approval, not the presence of a username.
alter table public.profiles add column student_verified boolean not null default false;
update public.profiles p set student_verified=true where exists (
  select from campus_private.admin_log l where l.subject=p.id and l.campus=p.college_id and l.action='Student approved'
);
create function campus_private.confirm_badge() returns trigger language plpgsql security invoker set search_path='' as $$
begin
  update public.profiles set student_verified=true where id=new.student and college_id=new.campus;
  return new;
end $$;
revoke execute on function campus_private.confirm_badge() from public,anon,authenticated;
create trigger approve_student_badge after update of status on campus_private.applications
 for each row when (old.status='pending' and new.status='approved') execute function campus_private.confirm_badge();

-- Keep moderator notes in the private admin log, outside the student report.
create function campus_private.report_decision(operation text,report_id uuid,reason text)
returns void language plpgsql security definer set search_path='' as $$
begin
  if operation is null or operation not in ('Resolve','Reopen') or reason is null or length(trim(reason)) not between 1 and 240 then
    raise exception 'Choose a decision and explain it';
  end if;
  perform campus_private.admin_op(operation,report_id);
  update campus_private.admin_log set action=operation||' · '||trim(reason)
    where id=currval(pg_get_serial_sequence('campus_private.admin_log','id')) and subject=report_id and actor=auth.uid();
end $$;
create function public.report_decision(operation text,report_id uuid,reason text)
returns void language sql security invoker set search_path='' as $$
  select campus_private.report_decision(operation,report_id,reason)
$$;
revoke execute on function public.report_decision(text,uuid,text),campus_private.report_decision(text,uuid,text) from public,anon;
grant execute on function public.report_decision(text,uuid,text),campus_private.report_decision(text,uuid,text) to authenticated;
