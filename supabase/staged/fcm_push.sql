-- STAGED ONLY. Apply on an isolated Supabase test project first. This file
-- creates no HTTP trigger, cron job, Firebase project, or external credential.
begin;
create table ml_private.fcm_devices(
 installation uuid primary key,
 owner uuid not null references auth.users(id) on delete cascade,
 fid text not null unique check(length(fid) between 8 and 256 and fid ~ '^[A-Za-z0-9_-]+$'),
 groups_enabled boolean not null default false,
 comms_enabled boolean not null default false,
 seen_at timestamptz not null default now(),
 check(groups_enabled or comms_enabled)
);
create index fcm_devices_owner on ml_private.fcm_devices(owner,seen_at);
create table ml_private.fcm_events(
 id uuid primary key default gen_random_uuid(),
 owner uuid not null references auth.users(id) on delete cascade,
 actor uuid not null references auth.users(id) on delete cascade,
 kind text not null check(kind in ('basket','message','call','call_end')),
 target uuid not null,
 revision bigint,
 created_at timestamptz not null default now(),
 expires_at timestamptz not null,
 attempts int not null default 0,
 lease_until timestamptz,
 check((kind='basket' and revision is not null and revision>=0) or (kind<>'basket' and revision is null))
);
create index fcm_events_expiry on ml_private.fcm_events(expires_at);
create index fcm_events_pending on ml_private.fcm_events(created_at);
alter table ml_private.fcm_devices enable row level security;
alter table ml_private.fcm_events enable row level security;
revoke all on ml_private.fcm_devices,ml_private.fcm_events from public,anon,authenticated;
grant usage on schema ml_private to service_role;

-- Only the authenticated account can register. A random installation UUID
-- stays private in application storage and allows one installation to switch
-- accounts. No client can read or directly enumerate other FIDs.
create function ml_private.register_fcm_device(p_installation uuid,p_fid text,p_groups boolean,p_comms boolean)
returns jsonb language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid();
begin
 if u is null or not exists(select from auth.users where id=u) then raise exception 'Sign in first' using errcode='42501';end if;
 if p_installation is null or p_fid is null or length(p_fid) not between 8 and 256 or p_fid !~ '^[A-Za-z0-9_-]+$'
   or p_groups is null or p_comms is null or not (p_groups or p_comms) then raise exception 'Invalid push device';end if;
 perform pg_advisory_xact_lock(hashtext(u::text));
 delete from ml_private.fcm_devices where owner=u and seen_at<now()-interval '30 days';
 if (select count(*) from ml_private.fcm_devices where owner=u and installation<>p_installation)>=8 then
    raise exception 'Too many alert devices';end if;
 insert into ml_private.fcm_devices(installation,owner,fid,groups_enabled,comms_enabled)
 values(p_installation,u,p_fid,p_groups,p_comms)
 on conflict(installation) do update set owner=excluded.owner,fid=excluded.fid,groups_enabled=excluded.groups_enabled,
   comms_enabled=excluded.comms_enabled,seen_at=now();
 return jsonb_build_object('registered',true);
exception when unique_violation then raise exception 'Device registration conflict';
end $$;
revoke all on function ml_private.register_fcm_device(uuid,text,boolean,boolean) from public,anon,authenticated;
grant execute on function ml_private.register_fcm_device(uuid,text,boolean,boolean) to authenticated;
create function public.register_fcm_device(p_installation uuid,p_fid text,p_groups boolean,p_comms boolean)
returns jsonb language sql security invoker set search_path='' as
$$ select ml_private.register_fcm_device(p_installation,p_fid,p_groups,p_comms) $$;
revoke all on function public.register_fcm_device(uuid,text,boolean,boolean) from public,anon,authenticated;
grant execute on function public.register_fcm_device(uuid,text,boolean,boolean) to authenticated;
create function ml_private.unregister_fcm_device(p_installation uuid)
returns jsonb language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid();
begin
 if u is null then raise exception 'Sign in first' using errcode='42501';end if;
 delete from ml_private.fcm_devices where owner=u and installation=p_installation;
 return jsonb_build_object('removed',true);
end $$;
revoke all on function ml_private.unregister_fcm_device(uuid) from public,anon,authenticated;
grant execute on function ml_private.unregister_fcm_device(uuid) to authenticated;
create function public.unregister_fcm_device(p_installation uuid) returns jsonb language sql security invoker
set search_path='' as $$select ml_private.unregister_fcm_device(p_installation)$$;
revoke all on function public.unregister_fcm_device(uuid) from public,anon,authenticated;
grant execute on function public.unregister_fcm_device(uuid) to authenticated;

-- Queue only real, committed user-visible activity. Device opt-ins avoid
-- unnecessary worker invocations. No message body, name, photo or SDP enters this queue.
create function ml_private.enqueue_fcm(dest uuid,source uuid,event text,object_id uuid,rev bigint,expiry timestamptz)
returns void language plpgsql set search_path='' as $$
begin
 if dest is null or source is null or source=dest or expiry<=now() then return;end if;
 if not exists(select from ml_private.fcm_devices d where d.owner=dest and d.seen_at>now()-interval '30 days'
    and case when event='basket' then d.groups_enabled else d.comms_enabled end) then return;end if;
 delete from ml_private.fcm_events where expires_at<=now();
 insert into ml_private.fcm_events(owner,actor,kind,target,revision,expires_at) values(dest,source,event,object_id,rev,expiry);
end $$;
revoke all on function ml_private.enqueue_fcm(uuid,uuid,text,uuid,bigint,timestamptz) from public,anon,authenticated;
create function ml_private.fcm_basket_event() returns trigger language plpgsql security definer set search_path='' as $$
begin
 if new.rev is distinct from old.rev and new.actor is not null then
   perform ml_private.enqueue_fcm(person,new.actor,'basket',new.id,new.rev,now()+interval '10 minutes')
   from ml_private.people where room=new.id and person<>new.actor
     and not exists(select from ml_private.blocks b where (b.owner,b.target) in ((person,new.actor),(new.actor,person)));
 end if;
 return new;
exception when others then raise warning 'Push basket wake unavailable: %',sqlstate;return new;
end $$;
revoke all on function ml_private.fcm_basket_event() from public,anon,authenticated;
create trigger fcm_basket after update of rev on ml_private.rooms for each row execute function ml_private.fcm_basket_event();
create function ml_private.fcm_post_event() returns trigger language plpgsql security definer set search_path='' as $$
begin
 if new.kind in ('text','photo','voice','basket') then
  perform ml_private.enqueue_fcm(person,new.author,'message',new.thread,null,now()+interval '10 minutes')
  from (
    select case when l.sender=new.author then l.recipient else l.sender end as person from ml_private.links l
     where l.id=new.thread and l.accepted and new.author in (l.sender,l.recipient)
    union
    select p.person from ml_private.people p where p.room=new.thread
     and exists(select from ml_private.people q where q.room=new.thread and q.person=new.author)
  ) members where person<>new.author
   and not exists(select from ml_private.blocks b where (b.owner,b.target) in ((person,new.author),(new.author,person)));
 end if;
 return new;
exception when others then raise warning 'Push message wake unavailable: %',sqlstate;return new;
end $$;
revoke all on function ml_private.fcm_post_event() from public,anon,authenticated;
create trigger fcm_post after insert on ml_private.posts for each row execute function ml_private.fcm_post_event();
create function ml_private.fcm_ring_event() returns trigger language plpgsql security definer set search_path='' as $$
begin
 if tg_op='INSERT' then
  if new.ended is null and new.answered is null then
   perform ml_private.enqueue_fcm(new.dst,new.src,'call',new.id,null,least(new.until_at,now()+interval '30 seconds'));
  end if;
 else
  if (old.answered is null and new.answered is not null) or (old.ended is null and new.ended is not null) then
   perform ml_private.enqueue_fcm(new.dst,new.src,'call_end',new.id,null,now()+interval '30 seconds');
  end if;
 end if;
 return new;
exception when others then raise warning 'Push call wake unavailable: %',sqlstate;return new;
end $$;
revoke all on function ml_private.fcm_ring_event() from public,anon,authenticated;
create trigger fcm_ring_start after insert on ml_private.rings for each row execute function ml_private.fcm_ring_event();
create trigger fcm_ring_end after update of answered,ended on ml_private.rings for each row execute function ml_private.fcm_ring_event();

-- Delivery claims are service-role only and revalidate the relationship,
-- blocks, account opt-in and live call expiry at the actual send time.
create function ml_private.claim_fcm_event(p_event uuid)
returns jsonb language plpgsql security definer set search_path='' as $$
declare e ml_private.fcm_events; devices jsonb; permitted boolean:=false;
begin
 delete from ml_private.fcm_events where expires_at<=now();
 select * into e from ml_private.fcm_events
 where (p_event is null or id=p_event) and expires_at>now() and attempts<3
   and (lease_until is null or lease_until<=now())
 order by created_at limit 1 for update skip locked;
 if not found then return null;end if;
 if e.kind='basket' then
  permitted:=exists(select from ml_private.people where room=e.target and person=e.owner);
 elsif e.kind='message' then
  permitted:=exists(select from ml_private.people where room=e.target and person=e.owner)
    or exists(select from ml_private.links where id=e.target and accepted and e.owner in (sender,recipient) and e.actor in (sender,recipient));
 elsif e.kind='call' then
  permitted:=exists(select from ml_private.rings where id=e.target and dst=e.owner and src=e.actor
     and ended is null and answered is null and until_at>now());
 else
  permitted:=exists(select from ml_private.rings where id=e.target and dst=e.owner and src=e.actor
     and (ended is not null or answered is not null));
 end if;
 if e.kind<>'call_end' and exists(select from ml_private.blocks where (owner,target) in ((e.owner,e.actor),(e.actor,e.owner))) then permitted:=false;end if;
 if not permitted then delete from ml_private.fcm_events where id=e.id;return null;end if;
 select jsonb_agg(fid order by seen_at desc) into devices from ml_private.fcm_devices where owner=e.owner
  and seen_at>now()-interval '30 days' and case when e.kind='basket' then groups_enabled else comms_enabled end;
 if devices is null then delete from ml_private.fcm_events where id=e.id;return null;end if;
 update ml_private.fcm_events set attempts=attempts+1,lease_until=now()+interval '20 seconds' where id=e.id;
 return jsonb_build_object('id',e.id,'owner',e.owner,'kind',e.kind,'target',e.target,'revision',e.revision,
   'expires',floor(extract(epoch from e.expires_at)*1000)::bigint,'devices',devices);
end $$;
revoke all on function ml_private.claim_fcm_event(uuid) from public,anon,authenticated,service_role;
grant execute on function ml_private.claim_fcm_event(uuid) to service_role;
create function public.claim_fcm_event(p_event uuid) returns jsonb language sql security invoker set search_path=''
as $$select ml_private.claim_fcm_event(p_event)$$;
revoke all on function public.claim_fcm_event(uuid) from public,anon,authenticated,service_role;
grant execute on function public.claim_fcm_event(uuid) to service_role;
create function ml_private.finish_fcm_event(p_event uuid,p_invalid text[],p_retry boolean)
returns jsonb language plpgsql security definer set search_path='' as $$
declare e ml_private.fcm_events;
begin
 select * into e from ml_private.fcm_events where id=p_event for update;
 if not found then return jsonb_build_object('done',true);end if;
 delete from ml_private.fcm_devices where owner=e.owner and fid=any(coalesce(p_invalid,array[]::text[]));
 if not coalesce(p_retry,false) or e.attempts>=3 or e.expires_at<=now() then
   delete from ml_private.fcm_events where id=e.id;
 else
   update ml_private.fcm_events set lease_until=now()+interval '5 seconds' where id=e.id;
 end if;
 return jsonb_build_object('done',true);
end $$;
revoke all on function ml_private.finish_fcm_event(uuid,text[],boolean) from public,anon,authenticated,service_role;
grant execute on function ml_private.finish_fcm_event(uuid,text[],boolean) to service_role;
create function public.finish_fcm_event(p_event uuid,p_invalid text[],p_retry boolean)
returns jsonb language sql security invoker set search_path='' as
$$select ml_private.finish_fcm_event(p_event,p_invalid,p_retry)$$;
revoke all on function public.finish_fcm_event(uuid,text[],boolean) from public,anon,authenticated,service_role;
grant execute on function public.finish_fcm_event(uuid,text[],boolean) to service_role;
commit;
