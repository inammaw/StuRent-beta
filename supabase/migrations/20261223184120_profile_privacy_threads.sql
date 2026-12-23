alter table public.activity add column parent uuid references public.activity(id) on delete cascade;
create index activity_parent on public.activity(parent);
grant insert(parent) on public.activity to authenticated;
create function campus_private.check_thread() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 if new.parent is not null and (new.kind<>'comment' or not exists(select from public.activity where id=new.parent and kind='comment' and parent is null and post=new.post)) then raise exception 'Invalid thread'; end if;
 return new;
end $$;
create trigger valid_thread before insert on public.activity for each row execute function campus_private.check_thread();
create table public.private_details(profile_id uuid primary key references public.profiles on delete cascade, fields jsonb not null check(length(fields::text)<3000));
alter table public.private_details enable row level security;
revoke all on public.private_details from public,anon,authenticated;
grant select,insert,update on public.private_details to authenticated;
create policy owner_only on public.private_details for all to authenticated using(profile_id=(select auth.uid())) with check(profile_id=(select auth.uid()));
