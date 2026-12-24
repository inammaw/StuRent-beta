-- A semester belongs to exactly one of the four years.
alter table campus_private.applications add constraint valid_campus_term check (
  status <> 'pending' or (study_year between 1 and 4 and semester between 1 and 8
    and study_year = (semester + 1) / 2)
);

-- Copy only the academic fields when review clears the sensitive application.
-- The roll number stays in the existing owner-only table.
create function campus_private.populate_student_profile() returns trigger
language plpgsql security invoker set search_path='' as $$
begin
  update public.profiles set details = details || jsonb_build_object(
    'department',old.department,'year',old.study_year::text,'semester',old.semester::text)
    where id=old.student and college_id=old.campus;
  insert into public.private_details(profile_id,fields)
    values(old.student,jsonb_build_object('roll',old.roll))
    on conflict(profile_id) do update set fields=private_details.fields || excluded.fields;
  return new;
end $$;
revoke all on function campus_private.populate_student_profile() from public,anon,authenticated;
create trigger populate_student_profile after update of status on campus_private.applications
for each row when (old.status='pending' and new.status='approved')
execute function campus_private.populate_student_profile();
