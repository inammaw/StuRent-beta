-- Faster single-conversation reads used by GET /api/thread.
-- Backward compatible: adds indexes only. No table, column, policy or grant changes.
create index if not exists messages_pair_out on public.messages (sender_id, recipient_id, created_at desc, id) where club_id is null;
create index if not exists messages_pair_in on public.messages (recipient_id, sender_id, created_at desc, id) where club_id is null;
create index if not exists messages_club_thread on public.messages (club_id, created_at desc, id) where club_id is not null;
