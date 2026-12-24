create or replace function ml_private.inbox(p jsonb) returns jsonb language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid(); t uuid; res jsonb; latest jsonb; peer uuid; list_name text; created_id uuid;
begin
 if u is null then raise exception 'Sign in again'; end if;
 if p->>'op'='new_list' then
  t:=(p->>'thread')::uuid;
  list_name:=trim(p->>'title');
  if coalesce(length(list_name),0) not between 1 and 60 then raise exception 'Choose a list name'; end if;
  select case when sender=u then recipient else sender end into peer from ml_private.links
    where id=t and accepted and u in (sender,recipient) for update;
  if peer is null or exists(select 1 from ml_private.blocks where
    (owner=u and target=peer) or (owner=peer and target=u)) then raise exception 'Accepted contacts only'; end if;
  if (select count(*) from ml_private.posts where author=u and created>now()-interval '1 minute')>=45
   then raise exception 'Try again shortly'; end if;
  -- Each new list has its own membership. Never add anyone to the caller's current room.
  insert into ml_private.rooms(title,owner_id,unlocked,actor) values(list_name,u,false,u) returning id into created_id;
  insert into ml_private.people(room,person) values(created_id,u),(created_id,peer);
  insert into ml_private.posts(thread,author,kind,body,nonce)
   values(created_id,u,'basket','Shared list · '||list_name,gen_random_uuid());
  perform ml_private.wake(peer,'people',created_id);
  return jsonb_build_object('room',created_id,'title',list_name);
 end if;
 if p->>'op'='lists' then
  -- Return only small summaries. No photos, recordings, notes or full documents.
  select jsonb_agg(jsonb_build_object('id',q.id,'title',q.title,'group',true,
    'time',floor(extract(epoch from q.updated)*1000),'rev',q.rev,
    'sent',q.owner_id=u and exists(select from ml_private.people s where s.room=q.id and s.person<>u),
    'received',q.owner_id<>u,'done',n.done,'total',n.total,'icons',coalesce(n.icons,'[]'::jsonb),
    'by',coalesce(d.handle,'')) order by q.updated desc)
    into res from ml_private.people m join ml_private.rooms q on q.id=m.room
    left join ml_private.directory d on d.uid=q.owner_id
    cross join lateral (
     select count(*) filter(where product->>3='true') as done,count(*) as total,
      jsonb_agg(left(product->>0,60) order by pos) filter(where pos<=6) as icons
     from (select product,row_number() over(order by ord) pos
       from jsonb_array_elements(case when jsonb_typeof(q.doc)='array' then q.doc else '[]'::jsonb end)
        with ordinality e(product,ord) where product->>2 <> 'note') products
    ) n where m.person=u;
  return jsonb_build_object('lists',coalesce(res,'[]'::jsonb));
 end if;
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
  select jsonb_object_agg(a.id::text,jsonb_build_object('body',left(m.body,96),'time',floor(extract(epoch from m.created)*1000),
    'unread',m.author<>u and m.id>coalesce(rr.last_read,0))) into latest from allowed a
    cross join lateral (select body,author,id,created from ml_private.posts z where z.thread=a.id
     and not exists(select from ml_private.blocks where owner=u and target=z.author)
     order by z.id desc limit 1) m
    left join ml_private.readers rr on rr.thread=a.id and rr.who=u;
  res:=res||jsonb_build_object('latest',coalesce(latest,'{}'::jsonb));
 end if;
 return res;
end $$;
revoke all on function ml_private.inbox(jsonb) from public,anon;
grant execute on function ml_private.inbox(jsonb) to authenticated;
