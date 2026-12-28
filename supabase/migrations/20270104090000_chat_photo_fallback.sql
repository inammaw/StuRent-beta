-- Chat photos: allow the private image bucket as a fallback when object storage is not set.
-- Files stay private. A signed link is made only for a message the student can see.
create policy campus_chat_images_insert on storage.objects for insert to authenticated
with check (
  bucket_id = 'campus-images'
  and split_part(name,'/',1) = (select public.my_college_id())::text
  and split_part(name,'/',2) = (select auth.uid())::text
  and name ~ '^[a-f0-9-]{36}/[a-f0-9-]{36}/chat/sb-[a-f0-9-]{36}[.]webp$'
);

create policy campus_chat_images_read on storage.objects for select to authenticated
using (
  bucket_id = 'campus-images'
  and name ~ '^[a-f0-9-]{36}/[a-f0-9-]{36}/chat/sb-[a-f0-9-]{36}[.]webp$'
  and exists (select 1 from public.messages m where m.attachment = storage.objects.name)
);
