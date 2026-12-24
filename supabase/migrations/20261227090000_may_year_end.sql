create or replace function campus_private.advance_term(info jsonb, baseline date, through_day date)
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
    'year',least(4,(info->>'year')::int + mays)::text,
    'semester',least(8,(info->>'semester')::int + mays + decembers)::text);
end $$;
