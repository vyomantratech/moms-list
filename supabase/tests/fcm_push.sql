-- Disposable PostgreSQL only; this uses no network or live Firebase credentials.
create role anon;
create role authenticated;
create role service_role;
create schema auth;
create table auth.users(id uuid primary key,email text,phone text,phone_confirmed_at timestamptz,email_confirmed_at timestamptz);
create function auth.uid() returns uuid language sql stable as
$$ select nullif(current_setting('request.jwt.claim.sub',true),'')::uuid $$;
create schema realtime;
create table realtime.messages(extension text);
create function realtime.topic() returns text language sql as $$select ''::text$$;
create function realtime.send(jsonb,text,text,boolean) returns void language sql as $$select$$;
\ir ../migrations/202612220001_households.sql
\ir ../migrations/20261224080658_moms_list_family.sql
\ir ../migrations/20261224081535_family_inbox_and_group_call_picker.sql
\ir ../migrations/20261224110657_momlist_list_dashboard.sql
\ir ../migrations/20261225044027_chat_info_privacy.sql
\ir ../migrations/20261225044418_account_deletion_requests.sql
\ir ../staged/fcm_push.sql
\ir ../staged/fcm_push_checks.sql
