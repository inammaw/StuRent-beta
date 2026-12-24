create extension if not exists pg_cron;

-- The baseline is inclusive. A student registering on a rollover date
-- enters the new term, so that date must not be applied again.
alter table public.profiles add column term_as_of date not null
  default ((now() at time zone 'Asia/Kolkata')::date);

create function campus_private.advance_term(info jsonb, baseline date, through_day date)
returns jsonb language plpgsql immutable strict set search_path='' as $$
declare
  decembers int;
  mays int;
begin
  if through_day <= baseline or not coalesce(
    info->>'semester' ~ '^[1-8]$' and info->>'year' ~ '^[1-4]$', false)
    then return info; end if;
  -- Count dates in (baseline, through_day], including missed runs.
  decembers := extract(year from through_day)::int - extract(year from baseline)::int
    + (extract(month from through_day)=12)::int - (extract(month from baseline)=12)::int;
  mays := extract(year from through_day)::int - extract(year from baseline)::int
    + (through_day >= make_date(extract(year from through_day)::int,5,31))::int
    - (baseline >= make_date(extract(year from baseline)::int,5,31))::int;
  return info || jsonb_build_object(
    'year',least(4,(info->>'year')::int + decembers)::text,
    'semester',least(8,(info->>'semester')::int + mays + decembers)::text);
end $$;

-- Students can edit their current term, but cannot change the rollover clock.
create function campus_private.note_term_edit() returns trigger
language plpgsql security invoker set search_path='' as $$
begin
  if new.term_as_of=old.term_as_of and
    (new.details->>'year',new.details->>'semester') is distinct from
    (old.details->>'year',old.details->>'semester') then
      new.term_as_of := (now() at time zone 'Asia/Kolkata')::date;
  end if;
  return new;
end $$;
create trigger note_term_edit before update of details on public.profiles
for each row execute function campus_private.note_term_edit();

create or replace function campus_private.populate_student_profile() returns trigger
language plpgsql security invoker set search_path='' as $$
declare today date := (now() at time zone 'Asia/Kolkata')::date;
begin
  update public.profiles set term_as_of=today,
    details=campus_private.advance_term(details || jsonb_build_object(
    'department',old.department,'year',old.study_year::text,'semester',old.semester::text),
    (old.submitted at time zone 'Asia/Kolkata')::date,today)
    where id=old.student and college_id=old.campus;
  insert into public.private_details(profile_id,fields)
    values(old.student,jsonb_build_object('roll',old.roll))
    on conflict(profile_id) do update set fields=private_details.fields || excluded.fields;
  return new;
end $$;

create function campus_private.roll_terms(through_day date default (now() at time zone 'Asia/Kolkata')::date, student uuid default null)
returns integer language plpgsql security invoker set search_path='' as $$
declare
  y int:=extract(year from through_day)::int;
  boundary date;
  changed integer;
begin
  boundary:=case when through_day>=make_date(y,12,1) then make_date(y,12,1)
                 when through_day>=make_date(y,5,31) then make_date(y,5,31)
                 else make_date(y-1,12,1) end;
  update public.profiles set
    details=campus_private.advance_term(details,term_as_of,through_day),
    term_as_of=through_day
    where term_as_of<boundary and (student is null or id=student)
      and details->>'year' ~ '^[1-4]$' and details->>'semester' ~ '^[1-8]$'
      and (details->>'year',details->>'semester') <> ('4','8');
  get diagnostics changed=row_count;
  return changed;
end $$;
revoke execute on function campus_private.advance_term(jsonb,date,date),
  campus_private.note_term_edit(), campus_private.roll_terms(date,uuid)
  from public,anon,authenticated;
-- Supabase Cron runs in UTC. 18:30 UTC is 00:00 IST the following day.
select cron.schedule('cambuzz-academic-calendar','30 18 * * *',
  'select campus_private.roll_terms()');
