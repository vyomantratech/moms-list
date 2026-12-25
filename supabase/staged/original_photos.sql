-- STAGED ONLY: apply to an isolated Supabase test project first; do not enable production billing.
-- Original bytes live in Storage, never in shopping JSON. Reference format is base64("MLPHOTO1:<owner UUID>/<object UUID>").
-- Existing clients and existing inline photo/voice data are unchanged. Older app versions cannot open new reference photos.
begin;
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values('moms-original-photos','moms-original-photos',false,10485760,array['image/jpeg','image/png','image/webp','image/heic','image/heif','image/avif'])
on conflict(id) do nothing;
do $$ begin
 if not exists(select 1 from storage.buckets where id='moms-original-photos' and not public
   and file_size_limit=10485760 and allowed_mime_types @> array['image/jpeg','image/png','image/webp','image/heic','image/heif','image/avif']
   and allowed_mime_types <@ array['image/jpeg','image/png','image/webp','image/heic','image/heif','image/avif']) then
   raise exception 'Original photo bucket settings differ from the staged definition';
 end if;
end $$;
create table ml_private.photo_copy_access(
 person uuid not null references auth.users on delete cascade,
 path text not null,
 primary key(person,path)
);
alter table ml_private.photo_copy_access enable row level security;
revoke all on ml_private.photo_copy_access from public,anon,authenticated;

-- Valid marker must be canonical and length-limited; never interpret a caller-provided URL as a file.
create function ml_private.photo_path(reference text) returns text language plpgsql immutable strict set search_path='' as $$
declare raw text; p text;
begin
 if length(reference)>140 or reference not like 'TUxQSE9UTzE6%' then return null; end if;
 begin raw:=convert_from(decode(reference,'base64'),'UTF8'); exception when others then return null; end;
 if raw not like 'MLPHOTO1:%' then return null;end if;
 p:=substring(raw from 10);
 if p !~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' then return null;end if;
 if replace(encode(convert_to(raw,'UTF8'),'base64'),chr(10),'')<>reference then return null;end if;
 return p;
end $$;
revoke all on function ml_private.photo_path(text) from public,anon,authenticated;
create function ml_private.photo_refs(items jsonb) returns setof text language sql immutable set search_path='' as $$
 select distinct ml_private.photo_path(item->>4)
 from jsonb_array_elements(case when jsonb_typeof(items)='array' then items else '[]'::jsonb end) item
 where ml_private.photo_path(item->>4) is not null
$$;
revoke all on function ml_private.photo_refs(jsonb) from public,anon,authenticated;
create index original_photo_posts on ml_private.posts((ml_private.photo_path(media))) where kind='photo';

-- The actor is always derived from the JWT. No user-selectable identity parameter.
-- Owner, redeemed one-use copy, current basket member, or current conversation participant.
create function ml_private.photo_can_read(path text) returns boolean language sql stable security definer set search_path='' as $$
 select coalesce(
   auth.uid() is not null and
   exists(select 1 from auth.users where id=auth.uid()) and (
     split_part($1,'/',1)=auth.uid()::text
     or exists(select 1 from ml_private.photo_copy_access c where c.path=$1 and c.person=auth.uid())
     or exists(
       select 1 from ml_private.people member join ml_private.rooms room on room.id=member.room
       where member.person=auth.uid() and exists(select 1 from ml_private.photo_refs(room.doc) p where p=$1)
     )
     or exists(
       select 1 from ml_private.posts post where post.kind='photo' and ml_private.photo_path(post.media)=$1
       and not exists(select 1 from ml_private.blocks b where b.owner=auth.uid() and b.target=post.author)
       and (
         exists(select 1 from ml_private.people m where m.room=post.thread and m.person=auth.uid())
         or exists(select 1 from ml_private.links l where l.id=post.thread and l.accepted and auth.uid() in (l.sender,l.recipient)
          and not exists(select 1 from ml_private.blocks b where (b.owner,b.target) in ((l.sender,l.recipient),(l.recipient,l.sender))))
       )
     )
   ),false)
$$;
revoke all on function ml_private.photo_can_read(text) from public,anon,authenticated;
grant execute on function ml_private.photo_can_read(text) to authenticated;
-- SELECT permits JWT-authenticated download only of objects authorized above.
-- No public URLs, no UPDATE/upsert or DELETE policy, no service role key in clients.
create policy moms_original_photo_insert on storage.objects for insert to authenticated
 with check(bucket_id='moms-original-photos' and (select auth.uid()) is not null
  and split_part(name,'/',1)=(select auth.uid())::text
  and name ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$');
create policy moms_original_photo_select on storage.objects for select to authenticated
 using(bucket_id='moms-original-photos' and ml_private.photo_can_read(name));

-- Verify references at write time, before they acquire new visibility. Otherwise a guessed path
-- could be written into a room/post/ticket controlled by an attacker and then read via its policy.
create function ml_private.photo_assert_allowed(p text) returns void language plpgsql security definer set search_path='' as $$
begin
 if not ml_private.photo_can_read(p) or not exists(select 1 from storage.objects where bucket_id='moms-original-photos' and name=p) then
  raise exception 'Original photo unavailable or inaccessible';
 end if;
end $$;
revoke all on function ml_private.photo_assert_allowed(text) from public,anon,authenticated;
create function ml_private.photo_guard_room() returns trigger language plpgsql security definer set search_path='' as $$
declare path text;
begin
 for path in select * from ml_private.photo_refs(new.doc) loop
  if tg_op='UPDATE' and exists(select 1 from ml_private.photo_refs(old.doc) p where p=path) then continue;end if;
  perform ml_private.photo_assert_allowed(path);
 end loop;
 return new;
end $$;
revoke all on function ml_private.photo_guard_room() from public,anon,authenticated;
create trigger original_photo_room before insert or update of doc on ml_private.rooms for each row execute function ml_private.photo_guard_room();
create function ml_private.photo_guard_post() returns trigger language plpgsql security definer set search_path='' as $$
declare path text;
begin
 if new.kind='photo' then
  path:=ml_private.photo_path(new.media);
  if path is not null then perform ml_private.photo_assert_allowed(path);end if;
 end if;
 return new;
end $$;
revoke all on function ml_private.photo_guard_post() from public,anon,authenticated;
create trigger original_photo_post before insert or update of media on ml_private.posts for each row execute function ml_private.photo_guard_post();
create function ml_private.photo_guard_ticket() returns trigger language plpgsql security definer set search_path='' as $$
declare path text;
begin
 for path in select * from ml_private.photo_refs(new.snapshot) loop
  perform ml_private.photo_assert_allowed(path);
 end loop;
 return new;
end $$;
revoke all on function ml_private.photo_guard_ticket() from public,anon,authenticated;
create trigger original_photo_ticket before insert or update of snapshot on ml_private.tickets for each row execute function ml_private.photo_guard_ticket();

-- A one-use snapshot is an intentional copy. Grant the recipient only the specific referenced
-- objects in that successfully redeemed snapshot, just as the old inline snapshot gave them bytes.
create function ml_private.photo_dispatch(p jsonb) returns jsonb language plpgsql security definer set search_path='' as $$
declare outcome jsonb;
begin
 if auth.uid() is null then raise exception 'Login required';end if;
 outcome:=ml_private.dispatch(p);
 if p->>'action'='redeem' and outcome ? 'items' then
  insert into ml_private.photo_copy_access(person,path)
   select auth.uid(),path from ml_private.photo_refs(outcome->'items') path on conflict do nothing;
 end if;
 return outcome;
end $$;
revoke all on function ml_private.photo_dispatch(jsonb) from public,anon,authenticated;
grant execute on function ml_private.photo_dispatch(jsonb) to authenticated;
create or replace function public.shopping(p jsonb) returns jsonb language sql security invoker set search_path='' as $$ select ml_private.photo_dispatch(p) $$;
revoke all on function public.shopping(jsonb) from public,anon;
grant execute on function public.shopping(jsonb) to authenticated;
commit;
