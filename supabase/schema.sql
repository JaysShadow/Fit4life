-- Fit & Focus: one small table holds days, cheer-wall posts and reactions.
-- Run this once in your Supabase project's SQL editor.

create table if not exists public.kv (
  coll text not null check (coll in ('days','feed','reacts')),
  id   text not null check (char_length(id) <= 120),
  data jsonb not null,
  at   bigint not null default (extract(epoch from now()) * 1000)::bigint,
  primary key (coll, id)
);

alter table public.kv enable row level security;

-- The app uses the public anon key, so anyone holding the APK can read and write
-- these three collections, and nothing else in your project.
drop policy if exists "app read"   on public.kv;
drop policy if exists "app insert" on public.kv;
drop policy if exists "app update" on public.kv;
drop policy if exists "app delete" on public.kv;
create policy "app read"   on public.kv for select to anon using (true);
create policy "app insert" on public.kv for insert to anon with check (pg_column_size(data) < 4000);
create policy "app update" on public.kv for update to anon using (true) with check (pg_column_size(data) < 4000);
create policy "app delete" on public.kv for delete to anon using (true);

grant select, insert, update, delete on public.kv to anon;
