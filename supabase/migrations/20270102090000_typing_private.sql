-- chat_typing is application state, not data a peer's device should be broadcast
-- to. While it is in the publication, any authenticated user can poll
-- public.signal_typing(peer) and watch Realtime delivery to infer whether a
-- peer's keyboard is live (presence oracle). Remove it from the publication;
-- the table, signal_typing, its RLS policy and the purge cron stay as-is and
-- tests/community.sql (which asserts on the table) is unaffected.
alter publication supabase_realtime drop table public.chat_typing;
