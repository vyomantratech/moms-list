-- Disposable PostgreSQL cluster only. Stub Supabase's auth.uid(), then load the actual shopping RPC.
begin;
create role anon;
create role authenticated;
create schema auth;
create table auth.users(id uuid primary key);
create function auth.uid() returns uuid language sql stable as
$$ select nullif(current_setting('request.jwt.claim.sub',true),'')::uuid $$;
\ir ../migrations/202612220001_households.sql
create function pg_temp.basket_exchange() returns jsonb language plpgsql as $$
declare
  reader uuid:=gen_random_uuid(); shopper uuid:=gen_random_uuid(); room_id uuid; code uuid;
  before_edit jsonb; added jsonb; mine jsonb; unchanged jsonb; later jsonb; joined jsonb;
  milk jsonb:='[["Milk","1","L",false,"","Shopper","","0"]]'::jsonb;
begin
  insert into auth.users(id) values(reader),(shopper);
  perform set_config('request.jwt.claim.sub',reader::text,true);
  room_id:=(public.shopping('{"action":"create","title":"Test household"}')->>'room')::uuid;
  code:=(public.shopping(jsonb_build_object('action','invite','room',room_id))->>'code')::uuid;
  before_edit:=public.shopping(jsonb_build_object('action','read','room',room_id,'rev',-1));
  perform set_config('request.jwt.claim.sub',shopper::text,true);
  joined:=public.shopping(jsonb_build_object('action','redeem','code',code));
  if joined->>'room' is distinct from room_id::text then raise exception 'Wrong invitation target'; end if;
  if exists(select 1 from ml_private.tickets t where t.room=room_id) then raise exception 'Ticket was not consumed'; end if;
  joined:=joined||public.shopping('{"action":"groups"}');
  mine:=public.shopping(jsonb_build_object('action','save','room',room_id,'rev',0,'items',milk));
  perform set_config('request.jwt.claim.sub',reader::text,true);
  added:=public.shopping(jsonb_build_object('action','read','room',room_id,'rev',0));
  unchanged:=public.shopping(jsonb_build_object('action','read','room',room_id,'rev',1));
  perform set_config('request.jwt.claim.sub',shopper::text,true);
  perform public.shopping(jsonb_build_object('action','save','room',room_id,'rev',1,
      'items',milk||'[["Rice","2","kg",false,"","Shopper","",0]]'::jsonb));
  perform set_config('request.jwt.claim.sub',reader::text,true);
  later:=public.shopping('{"action":"groups"}');
  if (added->>'mine')::boolean is distinct from false or (mine->>'mine')::boolean is distinct from true
      or added->'items' is distinct from milk or unchanged ? 'items' or later#>>'{groups,0,rev}' is distinct from '2'
      then raise exception 'Missing cross-account update';end if;
  return jsonb_build_object('room',room_id,'joined',joined,'initial',before_edit,'milk',added,'own',mine,'unchanged',unchanged,'later',later);
end $$;
select pg_temp.basket_exchange();
rollback;
