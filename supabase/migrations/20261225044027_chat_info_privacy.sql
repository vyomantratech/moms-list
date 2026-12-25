-- Private chat profile cards and group membership management.
-- Existing account photos remain private unless the owner explicitly opts in.
alter table ml_private.profiles add column share_chat_photo boolean not null default false;

create function ml_private.chat_info(p jsonb) returns jsonb
language plpgsql security definer set search_path='' as $$
declare
 u uuid:=auth.uid(); op text:=p->>'op'; r uuid; v uuid; members jsonb;
 owner uuid; room_title text; allow_invites boolean; avatars jsonb;
begin
 if u is null or not exists(select from auth.users where id=u) then raise exception 'Sign in again'; end if;
 if octet_length(p::text)>16000 then raise exception 'Request too large'; end if;
 if op='photo_settings' then
  if p ? 'share' then
   if jsonb_typeof(p->'share') is distinct from 'boolean' then raise exception 'Choose a sharing setting'; end if;
   insert into ml_private.profiles(person,share_chat_photo) values(u,(p->>'share')::boolean)
    on conflict(person) do update set share_chat_photo=excluded.share_chat_photo;
  end if;
  return jsonb_build_object('share',coalesce((select share_chat_photo from ml_private.profiles where person=u),false));
 elsif op='avatars' then
  if jsonb_typeof(p->'users') is distinct from 'array' then raise exception 'Choose users'; end if;
  if jsonb_array_length(p->'users')>12 then raise exception 'Too many users'; end if;
  select jsonb_object_agg(f.person::text,f.photo) into avatars
   from ml_private.profiles f
   where f.person in (select value::uuid from jsonb_array_elements_text(p->'users'))
     and f.share_chat_photo and length(f.photo) between 1 and 150000
     and not exists(select from ml_private.blocks b where (b.owner,b.target) in ((u,f.person),(f.person,u)))
     and (f.person=u
       or exists(select from ml_private.links l where l.accepted and (l.sender,l.recipient) in ((u,f.person),(f.person,u)))
       or exists(select from ml_private.people m join ml_private.people n on n.room=m.room
                 where m.person=u and n.person=f.person));
  return jsonb_build_object('avatars',coalesce(avatars,'{}'::jsonb));
 elsif coalesce(op,'') not in ('group_info','add_member','remove_member') then raise exception 'Action denied';
 end if;
 r:=(p->>'room')::uuid;
 -- Lock the room before mutating, and check fresh server membership. No UI flag grants privileges.
 select q.owner_id,q.title,q.unlocked into owner,room_title,allow_invites from ml_private.rooms q
 where q.id=r and exists(select from ml_private.people m where m.room=r and m.person=u) for update;
 if not found then raise exception 'Members only'; end if;
 if op in ('add_member','remove_member') then
  if owner<>u then raise exception 'Only the group owner can manage members'; end if;
  v:=(p->>'user')::uuid;
  if v is null or v=owner then raise exception 'The owner cannot be removed'; end if;
  if op='add_member' then
   -- Established accepted contacts only; blocks are always respected. Other users can use existing invite links.
   if not exists(select from ml_private.links l where l.accepted and (l.sender,l.recipient) in ((u,v),(v,u)))
       or exists(select from ml_private.blocks b where (b.owner,b.target) in ((u,v),(v,u))) then
    raise exception 'Accepted contacts only';
   end if;
   insert into ml_private.people(room,person) values(r,v) on conflict do nothing;
   if found then
    perform ml_private.wake(v,'people',r);
    perform ml_private.wake(person,'people',r) from ml_private.people where room=r and person not in (u,v);
   end if;
  else
   delete from ml_private.people where room=r and person=v;
   if found then
    delete from ml_private.tickets where room=r and issuer=v;
    delete from ml_private.readers where thread=r and who=v;
    perform ml_private.wake(v,'people',r);
    perform ml_private.wake(person,'people',r) from ml_private.people where room=r and person<>u;
   end if;
  end if;
 end if;
 select jsonb_agg(jsonb_build_object('user',m.person,'title',coalesce(d.handle,''),
    'owner',m.person=owner,'self',m.person=u) order by (m.person=owner) desc,coalesce(d.handle,''),m.person)
   into members from ml_private.people m left join ml_private.directory d on d.uid=m.person
   where m.room=r;
 return jsonb_build_object('title',room_title,'admin',owner=u,'invite',allow_invites or owner=u,
   'members',coalesce(members,'[]'::jsonb));
end $$;
revoke all on function ml_private.chat_info(jsonb) from public,anon,authenticated;
grant execute on function ml_private.chat_info(jsonb) to authenticated;
create function public.moms_chat_info(p jsonb) returns jsonb
language sql security invoker set search_path='' as $$ select ml_private.chat_info(p) $$;
revoke all on function public.moms_chat_info(jsonb) from public,anon,authenticated;
grant execute on function public.moms_chat_info(jsonb) to authenticated;
