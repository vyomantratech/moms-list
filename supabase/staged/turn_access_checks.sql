-- Disposable isolated DB only; no network or provider calls.
begin;
do $$
declare
 a uuid:=gen_random_uuid(); b uuid:=gen_random_uuid(); stranger uuid:=gen_random_uuid();
 t uuid; c uuid; v jsonb; i int;
 ha text:='turn'||substr(md5(a::text),1,12);
 hb text:='turn'||substr(md5(b::text),1,12);
begin
 insert into auth.users(id) values(a),(b),(stranger);
 perform set_config('request.jwt.claim.sub',a::text,true);
 perform public.family(jsonb_build_object('op','register','handle',ha));
 perform set_config('request.jwt.claim.sub',b::text,true);
 perform public.family(jsonb_build_object('op','register','handle',hb));
 perform public.family(jsonb_build_object('op','request','handle',ha));
 t:=(public.family('{"op":"home"}')#>>'{links,0,id}')::uuid;
 if (public.ml_turn_grant(t,null)->>'allowed')::boolean then raise exception 'Unaccepted contact could issue relay';end if;
 perform set_config('request.jwt.claim.sub',a::text,true);
 perform public.family(jsonb_build_object('op','accept','thread',t));
 v:=public.ml_turn_grant(t,null);
 if v->>'allowed'<>'true' or (v->>'ttl')::int not between 120 and 1800 then raise exception 'Eligible caller denied';end if;
 v:=public.family(jsonb_build_object('op','dial','thread',t,'sdp',repeat('x',32)));c:=(v->>'id')::uuid;
 if (public.ml_turn_grant(t,null)->>'allowed')::boolean then raise exception 'Concurrent call could issue relay';end if;
 perform set_config('request.jwt.claim.sub',stranger::text,true);
 if (public.ml_turn_grant(t,c)->>'allowed')::boolean then raise exception 'Leaked relay to stranger';end if;
 perform set_config('request.jwt.claim.sub',b::text,true);
 if (public.ml_turn_grant(t,gen_random_uuid())->>'allowed')::boolean then raise exception 'Unknown offer allowed';end if;
 if public.ml_turn_grant(t,c)->>'allowed'<>'true' then raise exception 'Eligible recipient denied';end if;
 perform public.family(jsonb_build_object('op','answer','call',c,'sdp',repeat('y',32)));
 if (public.ml_turn_grant(t,c)->>'allowed')::boolean then raise exception 'Answered offer allowed';end if;
 perform public.family(jsonb_build_object('op','hangup','call',c));
 for i in 1..11 loop
   if public.ml_turn_grant(t,null)->>'allowed'<>'true' then raise exception 'Hourly allowance prematurely denied';end if;
 end loop;
 v:=public.ml_turn_grant(t,null);
 if v->>'limited'<>'true' then raise exception 'Hourly issuance not limited';end if;
 update ml_private.turn_limits set hour_start=now()-interval '2 hours',hour_count=0,day_count=50 where uid=b;
 v:=public.ml_turn_grant(t,null);
 if v->>'limited'<>'true' then raise exception 'Daily issuance not limited';end if;
 update ml_private.turn_limits set hour_start=now()-interval '2 hours',day_start=now()-interval '2 days' where uid=b;
 if public.ml_turn_grant(t,null)->>'allowed'<>'true' then raise exception 'Rate window not reset';end if;
 insert into ml_private.rings(thread,src,dst,answered,until_at,ended)
 values(t,a,b,now(),now()+interval '1 day',now()+interval '1 day');
 if (public.ml_turn_grant(t,null)->>'allowed')::boolean then raise exception 'Call quota bypassed';end if;
 perform set_config('request.jwt.claim.sub',a::text,true);
 perform public.family(jsonb_build_object('op','block','user',b));
 if (public.ml_turn_grant(t,null)->>'allowed')::boolean then raise exception 'Blocked contact allowed';end if;
 if has_function_privilege('anon','public.ml_turn_grant(uuid,uuid)','execute')
   or has_table_privilege('authenticated','ml_private.turn_limits','select') then raise exception 'Relay privilege too broad';end if;
end $$;
select 'TURN eligibility, participants, quota and issuance limits passed' as result;
rollback;
