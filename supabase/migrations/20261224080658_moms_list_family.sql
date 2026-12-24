-- Additive. Keep public.shopping and the v0.4.3 data format usable by existing clients.
create table ml_private.directory (
 uid uuid primary key references auth.users on delete cascade,
 handle text not null unique check (handle ~ '^[a-z][a-z0-9_]{2,23}$'),
 discover boolean not null default false,
 lookups int default 0, window_start timestamptz default now()
);
create table ml_private.links (
 id uuid primary key default gen_random_uuid(),
 sender uuid not null references ml_private.directory on delete cascade,
 recipient uuid not null references ml_private.directory on delete cascade,
 accepted boolean not null default false, check(sender<>recipient)
);
create unique index link_pair on ml_private.links(least(sender,recipient),greatest(sender,recipient));
create index link_to on ml_private.links(recipient);
create index link_from on ml_private.links(sender);
create table ml_private.blocks (
 owner uuid references auth.users on delete cascade, target uuid references auth.users on delete cascade,
 primary key(owner,target), check(owner<>target)
);
create table ml_private.reports (
 reporter uuid references auth.users on delete cascade, target uuid references auth.users on delete cascade,
 reason text not null, created timestamptz default now(), primary key(reporter,target)
);
create table ml_private.posts (
 id bigint generated always as identity primary key, thread uuid not null,
 author uuid not null references auth.users on delete cascade, body text not null,
 kind text not null, media text, reply bigint, created timestamptz default now(),
 nonce uuid not null default gen_random_uuid(), unique(author,nonce)
);
create index thread_feed on ml_private.posts(thread,id desc);
create table ml_private.emoji (
 post bigint references ml_private.posts on delete cascade, who uuid references auth.users on delete cascade,
 value text not null, primary key(post,who)
);
create table ml_private.readers (
 thread uuid, who uuid references auth.users on delete cascade, last_read bigint default 0,
 typing_until timestamptz, primary key(thread,who)
);
-- No persistent audio or ICE data in the call history.
create table ml_private.rings (
 id uuid primary key default gen_random_uuid(), thread uuid not null,
 src uuid not null references auth.users on delete cascade, dst uuid not null references auth.users on delete cascade,
 started timestamptz not null default now(), answered timestamptz, until_at timestamptz not null,
 offer text, answer text, ended timestamptz, basket uuid
);
create index rings_from on ml_private.rings(src,started);
create index rings_to on ml_private.rings(dst,started);
create index rings_live on ml_private.rings(until_at) where ended is null;
create table ml_private.call_settings (singleton boolean primary key check(singleton), seconds_per_day integer not null check(seconds_per_day between 0 and 86400));
insert into ml_private.call_settings values(true,900);
do $$
declare n text;
begin
 foreach n in array array['directory','links','blocks','reports','posts','emoji','readers','rings','call_settings'] loop
  execute format('alter table ml_private.%I enable row level security',n);
  execute format('revoke all on ml_private.%I from public,anon,authenticated',n);
 end loop;
end $$;
create policy moms_list_own_events on realtime.messages for select to authenticated
 using (extension='broadcast' and (select realtime.topic())='ml:'||(select auth.uid())::text);

-- Send invalidations only. Fetch all content through the authenticated RPC.
create function ml_private.wake(dest uuid,kind text,channel_id uuid) returns void
 language plpgsql set search_path='' as $$
begin
 perform realtime.send(jsonb_build_object('kind',kind,'thread',channel_id),'refresh','ml:'||dest::text,true);
exception when others then
 -- Realtime downtime must never roll back a shopping transaction.
 raise warning 'List wakeup unavailable: %',sqlstate;
end $$;
revoke all on function ml_private.wake(uuid,text,uuid) from public,anon,authenticated;
create function ml_private.basket_event() returns trigger language plpgsql set search_path='' as $$
begin
 perform ml_private.wake(person,'basket',new.id) from ml_private.people where room=new.id and person<>new.actor;
 return new;
end $$;
revoke all on function ml_private.basket_event() from public,anon,authenticated;
create trigger basket_event after update of rev on ml_private.rooms for each row execute function ml_private.basket_event();

create function ml_private.finish_ring(call_id uuid, label text) returns void language plpgsql set search_path='' as $$
declare x ml_private.rings;
begin
 update ml_private.rings set ended=least(now(),until_at),offer=null,answer=null where id=call_id and ended is null returning * into x;
 if not found then return; end if;
 insert into ml_private.posts(thread,author,kind,body) values(x.thread,x.src,'call',
  case when x.answered is null then label else 'Voice call · '||greatest(0,floor(extract(epoch from (x.ended-x.answered))))::text||'s' end);
 perform ml_private.wake(x.src,'call',x.thread);
 perform ml_private.wake(x.dst,'call',x.thread);
end $$;
revoke all on function ml_private.finish_ring(uuid,text) from public,anon,authenticated;

create function ml_private.family(p jsonb) returns jsonb language plpgsql security definer set search_path='' as $$
declare
 u uuid:=auth.uid(); a text:=p->>'op'; t uuid:=(p->>'thread')::uuid; target_id uuid:=(p->>'user')::uuid;
 h text:=lower(trim(p->>'handle')); me ml_private.directory; l ml_private.links; other uuid;
 res jsonb; x ml_private.rings; idx bigint; last_id bigint; dest uuid;
 kind text:=coalesce(p->>'kind','text'); body text:=coalesce(trim(p->>'body'),''); media text:=p->>'media';
 quota int; basket_id uuid; b uuid; r ml_private.posts;
begin
 if u is null or not exists(select from auth.users where id=u) then raise exception 'Sign in again'; end if;
 if octet_length(p::text)>220000 then raise exception 'Attachment too large'; end if;
 if a='register' then
  if h is null or h !~ '^[a-z][a-z0-9_]{2,23}$' then raise exception 'Use 3–24 letters, digits or _, starting with a letter'; end if;
  begin
   insert into ml_private.directory(uid,handle) values(u,h) on conflict(uid) do nothing;
  exception when unique_violation then raise exception 'Username already in use'; end;
 end if;
 select * into me from ml_private.directory where uid=u;
 if not found then
  if a in ('home','ring') then return '{}'::jsonb; end if;
  raise exception 'Choose a username in Chats first';
 end if;
 if a in ('home','register','discover') then
  if a='discover' then update ml_private.directory set discover=(p->>'enabled')::boolean where uid=u returning * into me; end if;
  return jsonb_build_object('handle',me.handle,'discover',me.discover,
   'links',coalesce((select jsonb_agg(jsonb_build_object('id',f.id,'user',d.uid,'title',d.handle,'accepted',f.accepted,'incoming',u=f.recipient)
    order by d.handle) from ml_private.links f join ml_private.directory d on d.uid=case when u=f.sender then f.recipient else f.sender end where u in (f.sender,f.recipient)),'[]'::jsonb),
   'groups',coalesce((select jsonb_agg(jsonb_build_object('id',q.id,'title',q.title,'group',true) order by q.title) from ml_private.rooms q join ml_private.people m on q.id=m.room where m.person=u),'[]'::jsonb),
   'blocked',coalesce((select jsonb_agg(jsonb_build_object('user',d.uid,'title',d.handle)) from ml_private.blocks y join ml_private.directory d on d.uid=y.target where y.owner=u),'[]'::jsonb));
 end if;
 if a in ('request','lookup') then
  update ml_private.directory set lookups=case when window_start<now()-interval '1 hour' then 1 else lookups+1 end,
   window_start=case when window_start<now()-interval '1 hour' then now() else window_start end where uid=u returning * into me;
  if me.lookups>40 then return jsonb_build_object('notice','Try again in an hour'); end if;
  if a='lookup' then
   -- Only match an expressly selected, confirmed phone number or email and a discoverable account.
   select d.handle into h from ml_private.directory d join auth.users w on d.uid=w.id
    where d.discover and d.uid<>u and not exists(select from ml_private.blocks k where (k.owner,k.target) in ((u,d.uid),(d.uid,u)))
    and ((w.phone_confirmed_at is not null and w.phone is not null and
      encode(extensions.digest('tel:'||regexp_replace(w.phone,'[^0-9]','','g'),'sha256'),'hex')=p->>'hash')
      or (w.email_confirmed_at is not null and w.email is not null and
      encode(extensions.digest('mail:'||lower(w.email),'sha256'),'hex')=p->>'hash')) limit 1;
   return jsonb_build_object('match',coalesce(h,''));
  end if;
  select uid into target_id from ml_private.directory where handle=h and uid<>u;
  if target_id is null then return jsonb_build_object('notice','No matching contact'); end if;
  perform pg_advisory_xact_lock(hashtext(least(u,target_id)::text||greatest(u,target_id)::text));
  if exists(select from ml_private.blocks k where (k.owner,k.target) in ((u,target_id),(target_id,u))) then return jsonb_build_object('notice','No matching contact'); end if;
  insert into ml_private.links(sender,recipient) values(u,target_id) on conflict do nothing;
  if found then perform ml_private.wake(target_id,'people',null); end if;
  return jsonb_build_object('notice','Check your contact requests');
 end if;
 if a in ('block','unblock','report') and u<>target_id and exists(select from ml_private.directory where uid=target_id) then
  perform pg_advisory_xact_lock(hashtext(least(u,target_id)::text||greatest(u,target_id)::text));
  if a='report' then
   if length(body) not between 1 and 500 then raise exception 'Please describe the problem'; end if;
   insert into ml_private.reports values(u,target_id,body,now()) on conflict(reporter,target) do update set reason=excluded.reason,created=now();
  elsif a='block' then
   insert into ml_private.blocks values(u,target_id) on conflict do nothing;
   perform ml_private.finish_ring(id,'Call ended') from ml_private.rings where ended is null and (src,dst) in ((u,target_id),(target_id,u));
   delete from ml_private.links where (sender,recipient) in ((u,target_id),(target_id,u));
   perform ml_private.wake(target_id,'people',null);
  else delete from ml_private.blocks where owner=u and target=target_id;
  end if;
  return '{}'::jsonb;
 end if;
 if a in ('dial','ring','answer','hangup') then
  -- Serialize call admission and reserve time for both parties, including across devices.
  perform pg_advisory_xact_lock(74180020);
  perform ml_private.finish_ring(id,'Missed call') from ml_private.rings where ended is null and until_at<=now();
  if a='dial' then
   select case when sender=u then recipient else sender end into other from ml_private.links where id=t and accepted and u in (sender,recipient) for update;
   if other is null then raise exception 'Calls require an accepted contact'; end if;
   if exists(select from ml_private.rings where ended is null and (src in (u,other) or dst in (u,other))) then raise exception 'Already in another call'; end if;
   if length(coalesce(p->>'sdp','')) not between 20 and 60000 then raise exception 'Cannot set up audio'; end if;
   basket_id:=(p->>'basket')::uuid;
   if basket_id is null or (select count(*) from ml_private.people where room=basket_id and person in (u,other))<>2 then basket_id:=null; end if;
   insert into ml_private.rings(thread,src,dst,until_at,offer,basket) values(t,u,other,now()+interval '30 seconds',p->>'sdp',basket_id) returning * into x;
   perform ml_private.wake(other,'call',t);
  else
   select * into x from ml_private.rings where ended is null and u in (src,dst) for update;
   if not found then return '{}'::jsonb; end if;
   if a<>'ring' and x.id is distinct from (p->>'call')::uuid then raise exception 'This call ended'; end if;
   if a='answer' then
    if u<>x.dst or x.answered is not null or length(coalesce(p->>'sdp','')) not between 20 and 60000 then raise exception 'Cannot answer'; end if;
   elsif a='hangup' then
    perform ml_private.finish_ring(x.id,case when x.dst=u then 'Declined call' else 'Cancelled call' end);
    return '{}'::jsonb;
   end if;
  end if;
  if a in ('dial','answer') then
   select seconds_per_day-coalesce(max(used),0) into quota from ml_private.call_settings
   left join lateral (select participant, sum(ceil(extract(epoch from (ended-answered))))::int as used from ml_private.rings,
    lateral (values(src),(dst)) as v(participant) where participant in (x.src,x.dst) and answered>=date_trunc('day',now(),'UTC') and ended is not null group by participant) z on true group by seconds_per_day;
   if coalesce(quota,0)<=0 then raise exception 'Daily calling allowance reached'; end if;
   if a='answer' then
    update ml_private.rings set answer=p->>'sdp',answered=now(),until_at=now()+quota*interval '1 second' where id=x.id returning * into x;
    perform ml_private.wake(x.src,'call',x.thread);
   end if;
  end if;
  return jsonb_build_object('id',x.id,'thread',x.thread,'incoming',x.dst=u,'name',(select handle from ml_private.directory where uid=case when x.src=u then x.dst else x.src end),
   'sdp',case when x.dst=u then x.offer else coalesce(x.answer,'') end,'active',x.answered is not null,
   'seconds',greatest(0,floor(extract(epoch from (x.until_at-now())))),'basket',coalesce(x.basket::text,''));
 end if;
 select * into l from ml_private.links where id=t and u in (sender,recipient);
 if found then
  other:=case when l.sender=u then l.recipient else l.sender end;
  if a='accept' and u=l.recipient then
   update ml_private.links set accepted=true where id=t;
   perform ml_private.wake(other,'people',t); return '{}'::jsonb;
  elsif a='decline' and not l.accepted then
   delete from ml_private.links where id=t and not accepted;
   perform ml_private.wake(other,'people',t); return '{}'::jsonb;
  end if;
  if not l.accepted then raise exception 'Awaiting approval'; end if;
 elsif not exists(select from ml_private.people where person=u and room=t) then raise exception 'Members only';
 end if;
 if a='feed' then
  select max(id) into last_id from ml_private.posts where thread=t;
  if last_id is not null and not exists(select from ml_private.readers where who=u and thread=t and last_read>=last_id) then
   insert into ml_private.readers(thread,who,last_read) values(t,u,last_id)
    on conflict(thread,who) do update set last_read=greatest(ml_private.readers.last_read,excluded.last_read);
   if other is not null then perform ml_private.wake(other,'receipt',t); end if;
  end if;
  select jsonb_agg(jsonb_build_object('id',z.id,'name',d.handle,'user',z.author,'mine',z.author=u,'body',z.body,'kind',z.kind,
   'hasMedia',z.media is not null,'time',floor(extract(epoch from z.created)*1000),
   'reply',coalesce((select left(q.body,90) from ml_private.posts q where q.id=z.reply and q.thread=t and not exists(select from ml_private.blocks where owner=u and target=q.author)),''),
   'seen',(select count(*) from ml_private.readers where thread=t and who<>u and last_read>=z.id),
   'reactions',coalesce((select string_agg(value,' ') from ml_private.emoji where post=z.id),'')
  ) order by z.id) into res from
   (select m.* from ml_private.posts m where m.thread=t and m.id<coalesce((p->>'before')::bigint,9223372036854775807)
    and not exists(select from ml_private.blocks k where k.owner=u and k.target=m.author) order by m.id desc limit 40) z
   join ml_private.directory d on d.uid=z.author;
  return jsonb_build_object('posts',coalesce(res,'[]'::jsonb),'typing',coalesce((select string_agg(d.handle,', ') from ml_private.readers rr
    join ml_private.directory d on d.uid=rr.who where thread=t and who<>u and typing_until>now() and not exists(select from ml_private.blocks where owner=u and target=rr.who)),''));
 elsif a in ('media','react') then
  idx:=(p->>'post')::bigint;
  select m.* into r from ml_private.posts m where m.id=idx and m.thread=t and not exists(select from ml_private.blocks where owner=u and target=m.author);
  if not found then raise exception 'Message unavailable'; end if;
  if a='media' then return jsonb_build_object('media',r.media); end if;
  if body='' then delete from ml_private.emoji where post=idx and who=u;
  elsif body in ('👍','❤️','😂','🙏','✅') then
   insert into ml_private.emoji values(idx,u,body) on conflict(post,who) do update set value=excluded.value;
  else raise exception 'Unknown reaction'; end if;
 elsif a='typing' then
  insert into ml_private.readers(thread,who,typing_until) values(t,u,now()+interval '4 seconds')
   on conflict(thread,who) do update set typing_until=excluded.typing_until;
 elsif a='send' then
  if kind not in ('text','photo','voice','basket') or length(body) not between 1 and 2000 then raise exception 'Check your message'; end if;
  if kind='basket' and other is not null then raise exception 'Use the group conversation for a shared basket'; end if;
  if kind in ('photo','voice') then
   if coalesce(length(media),0) not between 20 and 180000 or media !~ '^[a-zA-Z0-9+/=]+$' then raise exception 'Check attachment size'; end if;
  else media:=null; end if;
  idx:=(p->>'reply')::bigint;
  if idx is not null and not exists(select from ml_private.posts where id=idx and thread=t) then raise exception 'Reply unavailable'; end if;
  if (select count(*) from ml_private.posts where author=u and created>now()-interval '1 minute')>=45 then raise exception 'Try again shortly'; end if;
  insert into ml_private.posts(thread,author,body,kind,media,reply,nonce)
   values(t,u,body,kind,media,idx,coalesce((p->>'nonce')::uuid,gen_random_uuid())) on conflict(author,nonce) do nothing;
  update ml_private.readers set typing_until=null where thread=t and who=u;
 else raise exception 'Action denied'; end if;
 if other is not null then perform ml_private.wake(other,a,t);
 else
  perform ml_private.wake(person,a,t) from ml_private.people where room=t and person<>u and not exists(select from ml_private.blocks where owner=person and target=u);
 end if;
 return '{}'::jsonb;
end $$;
revoke all on function ml_private.family(jsonb) from public,anon,authenticated;
grant execute on function ml_private.family(jsonb) to authenticated;
create function public.family(p jsonb) returns jsonb language sql security invoker set search_path='' as $$ select ml_private.family(p) $$;
revoke all on function public.family(jsonb) from public,anon,authenticated;
grant execute on function public.family(jsonb) to authenticated;
