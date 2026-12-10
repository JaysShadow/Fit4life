-- Fit & Focus: push alerts. Run after schema.sql and lock.sql.
-- Replace HOOK_SECRET_HERE with the same value as the notify function's HOOK_SECRET secret.
create extension if not exists pg_net;

create table if not exists public.push_subs (
  endpoint text primary key check (char_length(endpoint) < 1000),
  who  text not null check (who in ('Sushy','Jay')),
  sub  jsonb not null check (pg_column_size(sub) < 2000),
  at   bigint not null default (extract(epoch from now()) * 1000)::bigint
);
alter table public.push_subs enable row level security;
drop policy if exists "subs read"   on public.push_subs;
drop policy if exists "subs insert" on public.push_subs;
drop policy if exists "subs update" on public.push_subs;
drop policy if exists "subs delete" on public.push_subs;
create policy "subs read"   on public.push_subs for select to anon using (private.ff_ok());
create policy "subs insert" on public.push_subs for insert to anon with check (private.ff_ok());
create policy "subs update" on public.push_subs for update to anon using (private.ff_ok()) with check (private.ff_ok());
create policy "subs delete" on public.push_subs for delete to anon using (private.ff_ok());
grant select, insert, update, delete on public.push_subs to anon;

create table if not exists private.ff_hook (id int primary key default 1 check (id = 1), url text not null, secret text not null);
insert into private.ff_hook values (1, 'https://wuipaovmhkajwgvzahsc.supabase.co/functions/v1/notify', 'HOOK_SECRET_HERE')
on conflict (id) do update set url = excluded.url, secret = excluded.secret;

create or replace function private.ff_alert() returns trigger
language plpgsql security definer set search_path = private, public as $$
declare h private.ff_hook; target text; subs jsonb;
begin
  if new.coll not in ('feed','reacts') then return new; end if;
  target := case when new.data->>'by' = 'Jay' then 'Sushy' else 'Jay' end;
  if new.coll = 'reacts' and coalesce((select f.data->>'by' from public.kv f where f.coll = 'feed' and f.id = new.data->>'item'), 'Sushy') <> target then return new; end if;
  select coalesce(jsonb_agg(s.sub), '[]') into subs from (select sub from public.push_subs where who = target order by at desc limit 10) s;
  if jsonb_array_length(subs) = 0 then return new; end if;
  select * into h from private.ff_hook where id = 1;
  perform net.http_post(url := h.url, body := jsonb_build_object('coll', new.coll, 'data', new.data, 'subs', subs),
    headers := jsonb_build_object('Content-Type', 'application/json', 'x-hook-secret', h.secret));
  return new;
end $$;

drop trigger if exists ff_alert on public.kv;
create trigger ff_alert after insert on public.kv for each row execute function private.ff_alert();

notify pgrst, 'reload schema';
