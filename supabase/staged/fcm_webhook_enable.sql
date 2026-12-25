-- STAGED OPTIONAL ACTIVATION ONLY; never run before approval and test project verification.
-- Requires Vault secrets 'moms_fcm_webhook_url' and 'moms_fcm_webhook_secret'.
-- The shared secret authorizes only the FCM worker, not the Supabase database.
begin;
create extension if not exists pg_net;
revoke all on net.http_request_queue,net._http_response from public,anon,authenticated;
create function ml_private.fcm_webhook() returns trigger language plpgsql security definer set search_path='' as $$
declare endpoint text; secret text;
begin
 select decrypted_secret into endpoint from vault.decrypted_secrets where name='moms_fcm_webhook_url';
 select decrypted_secret into secret from vault.decrypted_secrets where name='moms_fcm_webhook_secret';
 if endpoint is null or endpoint !~ '^https://[a-z0-9]+\.supabase\.co/functions/v1/fcm-dispatch$'
    or secret is null or length(secret)<32 then return new;end if;
 perform net.http_post(url:=endpoint,headers:=jsonb_build_object('content-type','application/json','x-moms-push-secret',secret),
   body:=jsonb_build_object('event_id',new.id),timeout_milliseconds:=10000);
 return new;
exception when others then raise warning 'Push webhook unavailable: %',sqlstate;return new;
end $$;
revoke all on function ml_private.fcm_webhook() from public,anon,authenticated;
create trigger fcm_notify_job after insert on ml_private.fcm_events for each row execute function ml_private.fcm_webhook();
commit;
