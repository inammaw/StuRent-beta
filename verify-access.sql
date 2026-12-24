begin;
insert into public.colleges(name,domain) values('Fixture A','a.example.invalid'),('Fixture B','b.example.invalid');
insert into auth.users(id,email,email_confirmed_at) values ('00000000-0000-4000-8888-000000000001','one@a.example.invalid',now()),('00000000-0000-4000-8888-000000000002','two@a.example.invalid',now()),('00000000-0000-4000-8888-000000000003','three@b.example.invalid',now());
insert into public.profiles(id,display_name,college_id)
select u.id,split_part(u.email,'@',1),c.id from auth.users u join public.colleges c on c.domain=split_part(u.email,'@',2)
where u.id in ('00000000-0000-4000-8888-000000000001','00000000-0000-4000-8888-000000000002','00000000-0000-4000-8888-000000000003');
set local role authenticated;
set local request.jwt.claim.sub='00000000-0000-4000-8888-000000000001';
insert into public.posts(college_id,author_id,kind,title,body,category) values(public.my_college_id(),auth.uid(),'club','Photography','Photo walk','Art');
insert into public.private_details values(auth.uid(),'{"bio":"hidden"}');
insert into public.activity(kind,post,body) select 'comment',id,'first' from public.posts;
insert into public.messages(college_id,sender_id,club_id,body,announcement) select public.my_college_id(),auth.uid(),id,'hello','Welcome' from public.posts;
set local request.jwt.claim.sub='00000000-0000-4000-8888-000000000002';
do $$begin if exists(select from public.private_details) then raise exception 'private fields exposed';end if; end$$;
insert into public.activity(kind,post,parent,body) select 'comment',post,id,'reply' from public.activity;
insert into public.activity(kind,target) values('block','00000000-0000-4000-8888-000000000001');
do $$ begin
begin
insert into public.messages(college_id,sender_id,recipient_id,body) values(public.my_college_id(),auth.uid(),'00000000-0000-4000-8888-000000000001','blocked');
raise exception 'unblocked';
exception when insufficient_privilege then null;end;
end $$;
delete from public.activity;
set local request.jwt.claim.sub='00000000-0000-4000-8888-000000000001';
update public.posts set info='{"access":"Approval"}';
set local request.jwt.claim.sub='00000000-0000-4000-8888-000000000002';
insert into public.club_members(profile_id,club_id,role) select auth.uid(),id,'pending' from public.posts;
do $$begin if exists(select from public.messages) then raise exception 'pending';end if;end$$;
set local request.jwt.claim.sub='00000000-0000-4000-8888-000000000001';
update public.club_members set role='member';
set local request.jwt.claim.sub='00000000-0000-4000-8888-000000000002';
insert into public.messages(college_id,sender_id,recipient_id,body) values(public.my_college_id(),auth.uid(),'00000000-0000-4000-8888-000000000001','hi');
do $$begin if (select count(*) from public.messages)<>2 then raise exception 'membership';end if; end$$;
do $$begin
  begin
    insert into public.messages(college_id,sender_id,club_id,body,announcement)
    select public.my_college_id(),auth.uid(),id,'test','Member' from public.posts;
    raise exception 'ordinary member published';
  exception when insufficient_privilege then null; end;
end$$;
set local request.jwt.claim.sub='00000000-0000-4000-8888-000000000001';
update public.club_members set role='leader';
set local request.jwt.claim.sub='00000000-0000-4000-8888-000000000002';
insert into public.messages(college_id,sender_id,club_id,body,announcement)
select public.my_college_id(),auth.uid(),id,'test','Leader' from public.posts;
delete from public.club_members where profile_id=auth.uid();
do $$begin if (select count(*) from public.messages)<>1 then raise exception 'leave';end if; end$$;
set local request.jwt.claim.sub='00000000-0000-4000-8888-000000000003';
select (select count(*) from public.messages) messages,(select count(*) from public.posts) posts,(select count(*) from public.profiles) people;
rollback;
