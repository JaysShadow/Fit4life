-- Fit & Focus: 4-digit code lock. Run after schema.sql.
-- Replace 0000 with your code before running. The code is stored only as a hash
-- inside your database; it never goes in this repo or the app.

create extension if not exists pgcrypto;
create schema if not exists private;
revoke all on schema private from public, anon, authenticated;

create table if not exists private.ff_lock (id int primary key default 1 check (id = 1), salt text not null, hash text not null);
insert into private.ff_lock (id, salt, hash)
select 1, s, encode(digest(s || '0000', 'sha256'), 'hex') from (select gen_random_uuid()::text s) x
on conflict (id) do update set salt = excluded.salt, hash = excluded.hash;

create or replace function private.ff_ok() returns boolean
language sql stable security definer set search_path = private, public, extensions as $$
  select exists (
    select 1 from private.ff_lock
    where hash = encode(digest(salt || coalesce(current_setting('request.headers', true)::json->>'x-ff-code', ''), 'sha256'), 'hex')
  );
$$;
grant usage on schema private to anon;
grant execute on function private.ff_ok() to anon;

create or replace function public.ff_check() returns boolean
language sql stable security definer set search_path = private, public as $$ select private.ff_ok(); $$;
grant execute on function public.ff_check() to anon;

drop policy if exists "app read"   on public.kv;
drop policy if exists "app insert" on public.kv;
drop policy if exists "app update" on public.kv;
drop policy if exists "app delete" on public.kv;
create policy "app read"   on public.kv for select to anon using (private.ff_ok());
create policy "app insert" on public.kv for insert to anon with check (private.ff_ok() and pg_column_size(data) < 4000);
create policy "app update" on public.kv for update to anon using (private.ff_ok()) with check (private.ff_ok() and pg_column_size(data) < 4000);
create policy "app delete" on public.kv for delete to anon using (private.ff_ok());

notify pgrst, 'reload schema';
