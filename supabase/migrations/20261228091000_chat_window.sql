-- The caller's existing messages policies apply before the window is ranked.
-- Keep one extra row for the Earlier messages control and preserve unread counts.
create function public.chat_window(active_thread uuid default null, depth integer default 60)
returns setof public.messages
language sql stable security invoker set search_path='' as $$
  with ranked as (
    select m as entry, thread, row_number() over
      (partition by thread order by m.created_at desc, m.id) as position
    from public.messages m
    cross join lateral (select coalesce(m.club_id,case when m.sender_id=auth.uid() then m.recipient_id else m.sender_id end) as thread) t
  )
  select (entry).* from ranked
  where position<=case when thread=active_thread then greatest(60,depth)+1 else 61 end
     or (entry).announcement is not null
     or ((entry).recipient_id=auth.uid() and (entry).seen_at is null)
$$;
revoke execute on function public.chat_window(uuid,integer) from public,anon;
grant execute on function public.chat_window(uuid,integer) to authenticated;
