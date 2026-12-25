-- Isolated test database only. Stub Supabase authentication, load actual migration.
begin;
create role anon;
create role authenticated;
create schema auth;
create table auth.users(id uuid primary key);
create function auth.uid() returns uuid language sql stable as
$$ select nullif(current_setting('request.jwt.claim.sub',true),'')::uuid $$;
grant usage on schema auth to authenticated;
\ir ../migrations/202612220001_households.sql
\ir ../migrations/20261225044418_account_deletion_requests.sql
insert into auth.users(id) values
('11111111-1111-1111-1111-111111111111'),
('22222222-2222-2222-2222-222222222222');

set local role authenticated;
do $$
declare first_receipt text; second_receipt text; other_receipt text;
begin
  perform set_config('request.jwt.claim.sub','',true);
  begin
    perform public.request_account_deletion();
    raise exception 'anonymous request succeeded';
  exception when insufficient_privilege then null; end;
  perform set_config('request.jwt.claim.sub','11111111-1111-1111-1111-111111111111',true);
  first_receipt := public.request_account_deletion()->>'request_id';
  second_receipt := public.request_account_deletion()->>'request_id';
  if first_receipt is null or first_receipt is distinct from second_receipt then
    raise exception 'idempotent request failed'; end if;
  perform set_config('request.jwt.claim.sub','22222222-2222-2222-2222-222222222222',true);
  other_receipt := public.request_account_deletion()->>'request_id';
  if other_receipt is null or other_receipt=first_receipt then
    raise exception 'cross-account receipt leak'; end if;
  begin
    perform * from ml_private.account_deletion_requests;
    raise exception 'private queue exposed';
  exception when insufficient_privilege then null; end;
end $$;
reset role;
do $$
begin
  if (select count(*) from ml_private.account_deletion_requests) <> 2 then
    raise exception 'wrong account count'; end if;
  if has_function_privilege('anon','public.request_account_deletion()','EXECUTE') then
    raise exception 'anon may execute RPC'; end if;
  if has_table_privilege('authenticated','ml_private.account_deletion_requests','SELECT') then
    raise exception 'queue exposed'; end if;
  if (select count(*) from auth.users) <> 2 then raise exception 'request deleted user'; end if;
end $$;
select 'ACCOUNT_DELETION_REQUEST_TESTS_OK';
rollback;
