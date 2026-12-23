create schema if not exists ml_private;
revoke all on schema ml_private from public,anon;
grant usage on schema ml_private to authenticated;
create table ml_private.rooms(
 id uuid primary key default gen_random_uuid(), title text not null, owner_id uuid not null references auth.users on delete cascade,
 unlocked boolean not null default true, rev bigint not null default 0, doc jsonb not null default '[]', actor uuid, updated timestamptz default now());
create table ml_private.people(room uuid references ml_private.rooms on delete cascade, person uuid references auth.users on delete cascade, primary key(room,person));
create index by_person on ml_private.people(person);
create table ml_private.tickets(code uuid primary key default gen_random_uuid(), room uuid references ml_private.rooms on delete cascade, issuer uuid not null references auth.users on delete cascade, snapshot jsonb, expires timestamptz not null default now()+interval '2 days');
create index on ml_private.tickets(issuer);
create index on ml_private.tickets(room);
create table ml_private.profiles(person uuid primary key references auth.users on delete cascade, photo text);
alter table ml_private.rooms enable row level security;
alter table ml_private.people enable row level security;
alter table ml_private.tickets enable row level security;
alter table ml_private.profiles enable row level security;
revoke all on all tables in schema ml_private from anon,authenticated,public;
create function ml_private.dispatch(p jsonb) returns jsonb language plpgsql security definer set search_path='' as $$
declare u uuid:=auth.uid(); a text:=p->>'action'; g uuid:=(p->>'room')::uuid; r ml_private.rooms; ticket ml_private.tickets; result jsonb; token uuid;
begin
 if u is null then raise exception 'Login required'; end if;
 if octet_length(p::text)>2500000 then raise exception 'List too large'; end if;
 if a='profile' then
  if p ? 'photo' then
   if length(p->>'photo')>150000 then raise exception 'Image too large'; end if;
   insert into ml_private.profiles values(u,p->>'photo') on conflict(person) do update set photo=excluded.photo;
  end if;
  return jsonb_build_object('photo',coalesce((select photo from ml_private.profiles where person=u),''));
 end if;
 if a='groups' then
  select jsonb_agg(jsonb_build_object('room',x.id,'title',x.title,'admin',x.owner_id=u,'invite',x.unlocked,'rev',x.rev,'mine',x.actor=u) order by x.title) into result from ml_private.rooms x join ml_private.people m on x.id=m.room where m.person=u;
  return jsonb_build_object('groups',coalesce(result,'[]'::jsonb));
 end if;
 if a='create' then
  if coalesce(length(trim(p->>'title')),0) not between 1 and 60 then raise exception 'Choose a shorter name'; end if;
  insert into ml_private.rooms(title,owner_id) values(trim(p->>'title'),u) returning id into g;
  insert into ml_private.people values(g,u);
  return jsonb_build_object('room',g);
 end if;
 if a in ('save','share') and (jsonb_typeof(p->'items') is distinct from 'array' or jsonb_array_length(p->'items')>600) then raise exception 'Invalid list'; end if;
 if a in ('share','invite') then
  delete from ml_private.tickets where expires<now();
  if (select count(*) from ml_private.tickets where issuer=u)>=40 then raise exception 'Too many links'; end if;
  if a='share' then
   insert into ml_private.tickets(issuer,snapshot) values(u,p->'items') returning code into token;
  else
   if not exists(select 1 from ml_private.rooms x join ml_private.people m on x.id=m.room where x.id=g and m.person=u and (x.unlocked or x.owner_id=u)) then raise exception 'Only an admin may invite';end if;
   insert into ml_private.tickets(issuer,room) values(u,g) returning code into token;
  end if;
  return jsonb_build_object('code',token);
 end if;
 if a='redeem' then
  select * into ticket from ml_private.tickets where code=(p->>'code')::uuid and expires>now() for update;
  if not found then raise exception 'Link expired or used'; end if;
  if ticket.room is null then
   result:=jsonb_build_object('items',ticket.snapshot);
  else
   if not exists(select 1 from ml_private.rooms x join ml_private.people m on x.id=m.room where x.id=ticket.room and m.person=ticket.issuer and (x.unlocked or x.owner_id=ticket.issuer)) then raise exception 'Invite disabled'; end if;
   insert into ml_private.people values(ticket.room,u) on conflict do nothing;
   result:=jsonb_build_object('room',ticket.room);
  end if;
  delete from ml_private.tickets where code=ticket.code;
  return result;
 end if;
 if not exists(select 1 from ml_private.people where room=g and person=u) then raise exception 'Members only';end if;
 select * into r from ml_private.rooms where id=g for update;
 if a='policy' and r.owner_id=u then
  update ml_private.rooms set unlocked=(p->>'allow')::boolean where id=g;
  return '{}'::jsonb;
 elsif a='read' then
  if r.rev=(p->>'rev')::bigint then return jsonb_build_object('rev',r.rev); end if;
 elsif a='save' then
  if r.rev is distinct from (p->>'rev')::bigint then return jsonb_build_object('conflict',true,'items',r.doc,'rev',r.rev);end if;
  update ml_private.rooms set doc=p->'items',rev=rev+1,updated=now(),actor=u where id=g returning * into r;
 else raise exception 'Action denied';end if;
 return jsonb_build_object('items',r.doc,'rev',r.rev,'mine',r.actor=u);
end $$;
revoke all on function ml_private.dispatch(jsonb) from public,anon;
grant execute on function ml_private.dispatch(jsonb) to authenticated;
create function public.shopping(p jsonb) returns jsonb language sql security invoker set search_path='' as $$ select ml_private.dispatch(p) $$;
revoke all on function public.shopping(jsonb) from public,anon;
grant execute on function public.shopping(jsonb) to authenticated;