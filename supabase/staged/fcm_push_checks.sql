-- Run only on disposable DB after base migrations and fcm_push.sql.
begin;
do $$
declare
 a uuid:=gen_random_uuid(); b uuid:=gen_random_uuid(); c uuid:=gen_random_uuid();
 ia uuid:=gen_random_uuid(); ib uuid:=gen_random_uuid(); ic uuid:=gen_random_uuid();
 room_id uuid; invite_id uuid; thread_id uuid; ring_id uuid; msg_id uuid; basket_id uuid; event_id uuid;
 reply jsonb; fa text:='test_AAAAAAAA'; fb text:='test_BBBBBBBB';
begin
 insert into auth.users(id) values(a),(b),(c);
 perform set_config('request.jwt.claim.sub',a::text,true);
 perform public.family(jsonb_build_object('op','register','handle','alpha_sender'));
 perform public.register_fcm_device(ia,fa,true,false);
 room_id:=(public.shopping('{"action":"create","title":"Fixture household"}')->>'room')::uuid;
 invite_id:=(public.shopping(jsonb_build_object('action','invite','room',room_id))->>'code')::uuid;
 perform set_config('request.jwt.claim.sub',b::text,true);
 perform public.family(jsonb_build_object('op','register','handle','alpha_recipient'));
 perform public.register_fcm_device(ib,fb,true,true);
 perform public.family(jsonb_build_object('op','request','handle','alpha_sender'));
 thread_id:=(public.family('{"op":"home"}')#>>'{links,0,id}')::uuid;
 perform public.shopping(jsonb_build_object('action','redeem','code',invite_id));
 perform set_config('request.jwt.claim.sub',c::text,true);
 begin
  perform public.register_fcm_device(ic,fb,true,true);
  raise exception 'Cross-install FID theft succeeded';
 exception when others then if sqlerrm<>'Device registration conflict' then raise;end if;end;
 perform public.unregister_fcm_device(ib);
 if not exists(select from ml_private.fcm_devices where installation=ib and owner=b)
   then raise exception 'Cross-account device removal';end if;
 if has_function_privilege('authenticated','public.claim_fcm_event(uuid)','execute')
   or has_function_privilege('anon','public.register_fcm_device(uuid,text,boolean,boolean)','execute')
   or has_function_privilege('authenticated','public.finish_fcm_event(uuid,text[],boolean)','execute')
   or has_table_privilege('authenticated','ml_private.fcm_devices','select')
   or has_table_privilege('authenticated','ml_private.fcm_events','insert')
   then raise exception 'Push storage/worker access too broad';end if;
 perform set_config('request.jwt.claim.sub',a::text,true);
 perform public.family(jsonb_build_object('op','accept','thread',thread_id));
 perform public.shopping(jsonb_build_object('action','save','room',room_id,'rev',0,'items','[["Milk","1","L",false]]'::jsonb));
 select id into basket_id from ml_private.fcm_events where owner=b and kind='basket' and target=room_id;
 if basket_id is null or exists(select from ml_private.fcm_events where owner<>b)
   then raise exception 'Incorrect group recipients';end if;
 perform public.family(jsonb_build_object('op','send','thread',thread_id,'body','PRIVATE TEST CONTENT'));
 select id into msg_id from ml_private.fcm_events where owner=b and kind='message' and target=thread_id;
 reply:=public.claim_fcm_event(msg_id);
 if reply->>'owner' is distinct from b::text or reply->'devices' is distinct from jsonb_build_array(fb)
  or reply::text like '%PRIVATE TEST CONTENT%' or reply ? 'body' then raise exception 'Incorrect message payload';end if;
 if public.claim_fcm_event(msg_id) is not null then raise exception 'Concurrent duplicate claim';end if;
 perform public.finish_fcm_event(msg_id,array[]::text[],false);
 -- Preferences are checked again at dispatch, not only when queued.
 perform set_config('request.jwt.claim.sub',b::text,true);
 perform public.register_fcm_device(ib,fb,false,true);
 if public.claim_fcm_event(basket_id) is not null then raise exception 'Disabled group push leaked';end if;
 perform set_config('request.jwt.claim.sub',a::text,true);
 ring_id:=(public.family(jsonb_build_object('op','dial','thread',thread_id,'sdp',repeat('secret SDP ',4)))->>'id')::uuid;
 select id into event_id from ml_private.fcm_events where owner=b and kind='call' and target=ring_id;
 reply:=public.claim_fcm_event(event_id);
 if reply->>'target' is distinct from ring_id::text or reply->'devices' is distinct from jsonb_build_array(fb)
  or reply::text like '%secret SDP%' or reply ? 'sdp' then raise exception 'Incorrect call recipients/payload';end if;
 perform public.finish_fcm_event(event_id,array[]::text[],false);
 perform public.family(jsonb_build_object('op','hangup','call',ring_id));
 select id into event_id from ml_private.fcm_events where owner=b and kind='call_end' and target=ring_id;
 if event_id is null or public.claim_fcm_event(event_id)->>'kind' is distinct from 'call_end' then raise exception 'Call cancellation absent';end if;
 perform public.finish_fcm_event(event_id,array[]::text[],false);
 ring_id:=(public.family(jsonb_build_object('op','dial','thread',thread_id,'sdp',repeat('another private SDP ',3)))->>'id')::uuid;
 select id into event_id from ml_private.fcm_events where kind='call' and target=ring_id;
 perform public.family(jsonb_build_object('op','hangup','call',ring_id));
 if event_id is null or public.claim_fcm_event(event_id) is not null then raise exception 'Cancelled ring may be sent';end if;
 -- Registration owner can opt out and suppress queued alerts.
 perform set_config('request.jwt.claim.sub',b::text,true);
 perform public.unregister_fcm_device(ib);
 if exists(select from ml_private.fcm_devices where owner=b) then raise exception 'Unregister failed';end if;
 if not exists(select from ml_private.fcm_devices where owner=a and fid=fa) then raise exception 'Unrelated registration affected';end if;
end $$;
select 'FCM private queue/authorization checks passed';
rollback;
