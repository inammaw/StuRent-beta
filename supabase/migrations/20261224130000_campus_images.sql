-- Private fallback for profile pictures and post covers. Never store DMs here.
insert into storage.buckets (id,name,public,file_size_limit,allowed_mime_types)
values ('campus-images','campus-images',false,4194304,array['image/webp']);

create policy campus_images_insert on storage.objects for insert to authenticated
with check (
  bucket_id = 'campus-images'
  and split_part(name,'/',1) = (select public.my_college_id())::text
  and split_part(name,'/',2) = (select auth.uid())::text
  and name ~ '^[a-f0-9-]{36}/[a-f0-9-]{36}/(avatars/)?sb-[a-f0-9-]{36}[.]webp$'
);

-- The referenced record must itself be visible under the campus RLS policies.
create policy campus_images_read on storage.objects for select to authenticated
using (
  bucket_id = 'campus-images'
  and split_part(name,'/',1) = (select public.my_college_id())::text
  and (
    owner_id = (select auth.uid())::text
    or exists (select 1 from public.profiles p where p.avatar_path = objects.name and p.id::text = objects.owner_id)
    or exists (select 1 from public.posts p where p.image_path = objects.name and p.author_id::text = objects.owner_id)
  )
);

create policy campus_images_delete on storage.objects for delete to authenticated
using (bucket_id = 'campus-images' and owner_id = (select auth.uid())::text);
