-- Voice notes: allow short AAC recordings in the private chat documents bucket.
update storage.buckets
 set allowed_mime_types = array['application/pdf','audio/mp4']
 where id = 'campus-documents';

create policy document_upload_voice on storage.objects for insert to authenticated with check(
 bucket_id='campus-documents' and (select public.my_college_id()) is not null
 and name ~ ('^'||(select auth.uid())::text||'/[0-9a-f-]{36}[.]m4a$'));
