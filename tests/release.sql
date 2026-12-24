begin;
insert into public.colleges(name,domain) values('QA','qa.example.invalid');
insert into campus_private.admin_invites select 'owner@qa.example.invalid',id from public.colleges where domain='qa.example.invalid';
insert into auth.users(id,email,email_confirmed_at) values
 ('10000000-0000-4000-8888-000000000001','owner@qa.example.invalid',now()),
 ('10000000-0000-4000-8888-000000000002','member@qa.example.invalid',now()),
 ('10000000-0000-4000-8888-000000000003','other@qa.example.invalid',now());
insert into public.profiles(id,display_name,college_id)
select u.id,split_part(u.email,'@',1),c.id from auth.users u join public.colleges c on c.domain=split_part(u.email,'@',2)
where u.id in ('10000000-0000-4000-8888-000000000002','10000000-0000-4000-8888-000000000003');
set local role authenticated;
set local request.jwt.claim.sub='10000000-0000-4000-8888-000000000001';
select public.claim_admin();
do $$begin
 if length(public.admin_op('Invite')->>'code')<>32 then raise exception 'No invite'; end if;
 if (public.admin_op('overview')->>'invites')::integer<>1 then raise exception 'No active invite'; end if;
end$$;
select public.room_op('Create',title=>'QA room');
insert into public.posts(college_id,author_id,kind,title,body,category) values(public.my_college_id(),auth.uid(),'market','QA book','book','Books');
set local request.jwt.claim.sub='10000000-0000-4000-8888-000000000002';
select public.trade(id,'pending') from public.posts where title='QA book';
do $$begin
 if exists(select from public.posts where private_group) then raise exception 'Private group visible'; end if;
 begin perform public.admin_op('Invite');raise exception 'Admin boundary failed';
 exception when others then if sqlerrm<>'Administrator required' then raise;end if; end;
end$$;
set local request.jwt.claim.sub='10000000-0000-4000-8888-000000000003';
select public.trade(id,'pending') from public.posts where title='QA book';
set local request.jwt.claim.sub='10000000-0000-4000-8888-000000000001';
select public.admin_op('Verify','10000000-0000-4000-8888-000000000002');
select public.admin_op('Hide',id) from public.posts where kind='market';
select public.admin_op('Restore',(public.admin_op('overview')->'hidden'->0->>'id')::uuid);
select public.trade(post_id,'accepted',id) from public.market_requests limit 1;
do $$begin
 if (select count(*) from public.market_requests where status='accepted')<>1 or (select count(*) from public.market_requests where status='declined')<>1 or not exists(select from public.posts where info->>'status'='Reserved') then raise exception 'Reservation failed';end if;
end$$;
select public.room_op('Add',id,'10000000-0000-4000-8888-000000000002') from public.posts where private_group;
select public.room_op('Lock',id) from public.posts where private_group;
set local request.jwt.claim.sub='10000000-0000-4000-8888-000000000002';
do $$begin
 if not exists(select from public.posts where private_group) then raise exception 'Room missing';end if;
 begin insert into public.messages(college_id,sender_id,club_id,body) select public.my_college_id(),auth.uid(),id,'test' from public.posts where private_group;
 raise exception 'Locked group accepted message'; exception when insufficient_privilege then null;end;
end$$;
set local request.jwt.claim.sub='10000000-0000-4000-8888-000000000001';
update public.club_members set role='leader';
set local request.jwt.claim.sub='10000000-0000-4000-8888-000000000002';
insert into public.messages(college_id,sender_id,club_id,body) select public.my_college_id(),auth.uid(),id,'admin update' from public.posts where private_group;
rollback;
