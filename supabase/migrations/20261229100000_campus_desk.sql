create table public.study_entries (
 id uuid primary key default gen_random_uuid(),
 student uuid not null default auth.uid() references public.profiles on delete cascade,
 section text not null check(section in ('Timetable','Tasks','Attendance','Grades','Searches','Stars')),
 label text not null check(length(label) between 1 and 120),
 data jsonb not null check(jsonb_typeof(data)='object' and length(data::text)<1500)
);
create index study_entries_owner on public.study_entries(student);
alter table public.study_entries enable row level security;
create policy own_entries on public.study_entries for all to authenticated
using(student=(select auth.uid())) with check(student=(select auth.uid()));

create table public.poll_choices (
 post uuid references public.posts on delete cascade,
 student uuid default auth.uid() references public.profiles on delete cascade,
 choice text not null check(length(choice) between 1 and 64),
 primary key(post,student)
);
alter table public.poll_choices enable row level security;
create policy visible_poll on public.poll_choices for select to authenticated using
(exists(select 1 from public.posts p where p.id=post and p.info->>'board'='Polls'));
create policy cast_vote on public.poll_choices for insert to authenticated with check
(student=(select auth.uid()) and exists(select 1 from public.posts p where p.id=post and p.info->>'board'='Polls'
 and choice=any(string_to_array(p.info->>'options',E'\n')) and coalesce(p.info->>'closed','')=''));
create policy retract_vote on public.poll_choices for delete to authenticated using(student=(select auth.uid()));

create table public.chat_reactions (
 message uuid references public.messages on delete cascade,
 student uuid default auth.uid() references public.profiles on delete cascade,
 emoji text not null check(emoji in ('👍','❤️','😂','🎉','😮','🙏')),
 primary key(message,student)
);
alter table public.chat_reactions enable row level security;
create policy see_reactions on public.chat_reactions for select to authenticated using
(exists(select 1 from public.messages m where m.id=message));
create policy react on public.chat_reactions for insert to authenticated with check
(student=(select auth.uid()) and exists(select 1 from public.messages m where m.id=message));
create policy change_reaction on public.chat_reactions for update to authenticated using(student=(select auth.uid()))
with check(student=(select auth.uid()) and exists(select 1 from public.messages m where m.id=message));
create policy remove_reaction on public.chat_reactions for delete to authenticated using(student=(select auth.uid()));

create table public.event_passes (
 post_id uuid, profile_id uuid default auth.uid(),
 code uuid unique not null default gen_random_uuid(),
 checked_in boolean not null default false,
 primary key(post_id,profile_id),
 foreign key(post_id,profile_id) references public.event_rsvps on delete cascade
);
alter table public.event_passes enable row level security;
create policy issue_pass on public.event_passes for insert to authenticated with check
(profile_id=(select auth.uid()) and exists(select 1 from public.posts p where p.id=post_id and p.kind='event' and p.info->>'status' is distinct from 'Cancelled'));
create policy see_pass on public.event_passes for select to authenticated using
(profile_id=(select auth.uid()) or exists(select 1 from public.posts p where p.id=post_id and p.author_id=(select auth.uid())));
create policy check_pass on public.event_passes for update to authenticated using
(not checked_in and exists(select 1 from public.posts p where p.id=post_id and p.author_id=(select auth.uid()) and p.info->>'status' is distinct from 'Cancelled'))
with check(checked_in and exists(select 1 from public.posts p where p.id=post_id and p.author_id=(select auth.uid())));

revoke all on public.study_entries, public.poll_choices, public.chat_reactions, public.event_passes from public,anon,authenticated;
grant select,insert,update,delete on public.study_entries to authenticated;
grant select,insert,delete on public.poll_choices to authenticated;
grant select,insert,delete,update(emoji) on public.chat_reactions to authenticated;
grant select,insert(post_id),update(checked_in) on public.event_passes to authenticated;

insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
 values ('campus-documents','campus-documents',false,3145728,array['application/pdf']);
create policy document_upload on storage.objects for insert to authenticated with check(
 bucket_id='campus-documents' and (select public.my_college_id()) is not null
 and name ~ ('^'||(select auth.uid())::text||'/[0-9a-f-]{36}[.]pdf$'));
create policy document_read on storage.objects for select to authenticated using(
 bucket_id='campus-documents' and (split_part(name,'/',1)=(select auth.uid())::text or
 exists(select 1 from public.messages m where m.attachment=storage.objects.name and m.sender_id::text=split_part(storage.objects.name,'/',1))));
create policy document_remove on storage.objects for delete to authenticated using(
 bucket_id='campus-documents' and split_part(name,'/',1)=(select auth.uid())::text);
create index messages_documents on public.messages(attachment) where attachment is not null;

-- The Edge Function is the only reader of subscription endpoints and VAPID material.
create table public.buzz_signing_keys (
 id boolean primary key default true check(id),
 credentials jsonb not null
);
create table public.buzz_devices (
 endpoint text primary key check(length(endpoint)<1800),
 student uuid not null references public.profiles on delete cascade,
 quiet boolean not null default false,
 updated_at timestamptz not null default now()
);
create index buzz_device_owner on public.buzz_devices(student);
create table public.buzz_deliveries (
 message uuid primary key references public.messages on delete cascade
);
alter table public.buzz_signing_keys enable row level security;
alter table public.buzz_devices enable row level security;
alter table public.buzz_deliveries enable row level security;
revoke all on public.buzz_signing_keys,public.buzz_devices,public.buzz_deliveries from public,anon,authenticated;
grant select,insert on public.buzz_signing_keys, public.buzz_deliveries to service_role;
grant select,insert,update,delete on public.buzz_devices to service_role;
