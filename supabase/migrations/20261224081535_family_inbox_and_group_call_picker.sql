-- Extend the existing RPC. Direct calls from a basket still require two accepted contacts.
create index if not exists posts_user_time on ml_private.posts(author,created);
create index if not exists reactions_user on ml_private.emoji(who);
create index if not exists readers_user on ml_private.readers(who);
create index if not exists reports_target on ml_private.reports(target);
create index if not exists blocked_user on ml_private.blocks(target);
create function ml_private.inbox(p jsonb) returns jsonb language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid(); t uuid; res jsonb; latest jsonb;
begin
 if u is null then raise exception 'Sign in again'; end if;
 if p->>'op'='members' then
  t:=(p->>'thread')::uuid;
  if not exists(select from ml_private.people where room=t and person=u) then raise exception 'Members only'; end if;
  select jsonb_agg(jsonb_build_object('title',d.handle,'id',l.id,'user',d.uid,'accepted',true) order by d.handle)
   into res from ml_private.links l
   join ml_private.directory d on d.uid=case when l.sender=u then l.recipient else l.sender end
   join ml_private.people m on m.person=d.uid and m.room=t
   where l.accepted and u in (l.sender,l.recipient);
  return jsonb_build_object('members',coalesce(res,'[]'::jsonb));
 end if;
 res:=ml_private.family(p);
 if p->>'op' in ('home','register','discover') and res ? 'handle' then
  with allowed as (
   select room as id from ml_private.people where person=u
   union all select id from ml_private.links where u in (sender,recipient) and accepted
  )
  select jsonb_object_agg(a.id::text,jsonb_build_object('body',left(m.body,96),
    'unread',m.author<>u and m.id>coalesce(rr.last_read,0))) into latest from allowed a
    cross join lateral (select body,author,id from ml_private.posts z where z.thread=a.id
     and not exists(select from ml_private.blocks where owner=u and target=z.author)
     order by z.id desc limit 1) m
    left join ml_private.readers rr on rr.thread=a.id and rr.who=u;
  res:=res||jsonb_build_object('latest',coalesce(latest,'{}'::jsonb));
 end if;
 return res;
end $$;
revoke all on function ml_private.inbox(jsonb) from public,anon,authenticated;
grant execute on function ml_private.inbox(jsonb) to authenticated;
create or replace function public.family(p jsonb) returns jsonb language sql security invoker set search_path='' as $$ select ml_private.inbox(p) $$;
revoke all on function public.family(jsonb) from public,anon;
grant execute on function public.family(jsonb) to authenticated;
