-- Private, idempotent account deletion request queue. This creates no deletion jobs
-- or auth changes. Requests are processed by the authorized privacy operator.
create table ml_private.account_deletion_requests (
  user_id uuid primary key references auth.users(id) on delete cascade,
  request_id uuid not null unique default gen_random_uuid(),
  requested_at timestamptz not null default now()
);
alter table ml_private.account_deletion_requests enable row level security;
revoke all on ml_private.account_deletion_requests from public, anon, authenticated;

create function ml_private.request_account_deletion() returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
  requester uuid := auth.uid();
  receipt uuid;
begin
  if requester is null or not exists(select 1 from auth.users where id=requester) then
    raise exception 'Sign in to request deletion' using errcode='42501';
  end if;
  -- No client-supplied user ID, email or status. Retry returns the same receipt.
  insert into ml_private.account_deletion_requests(user_id)
    values (requester)
    on conflict(user_id) do update set user_id=excluded.user_id
    returning request_id into receipt;
  return jsonb_build_object('requested',true,'request_id',receipt);
end $$;
revoke all on function ml_private.request_account_deletion() from public, anon, authenticated;
grant execute on function ml_private.request_account_deletion() to authenticated;
create function public.request_account_deletion() returns jsonb
language sql security invoker set search_path = '' as $$
  select ml_private.request_account_deletion()
$$;
revoke all on function public.request_account_deletion() from public, anon, authenticated;
grant execute on function public.request_account_deletion() to authenticated;
