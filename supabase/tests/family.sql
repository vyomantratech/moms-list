-- Use a disposable database or run as a single rollback transaction.
begin;
do $$
declare
 a uuid:=gen_random_uuid(); b uuid:=gen_random_uuid(); stranger uuid:=gen_random_uuid(); g uuid; t uuid; c uuid; v jsonb; mid bigint;
 name_a text:='user'||substr(md5(a::text),1,12); name_b text:='user'||substr(md5(b::text),1,12);
begin
 insert into auth.users(id) values (a),(b),(stranger);
 perform set_config('request.jwt.claim.sub',a::text,true);
 perform public.family(jsonb_build_object('op','register','handle',name_a));
 g:=(public.shopping('{"action":"create","title":"Test basket"}')->>'room')::uuid;
 perform set_config('request.jwt.claim.sub',b::text,true);
 perform public.family(jsonb_build_object('op','register','handle',name_b));
 perform public.family(jsonb_build_object('op','request','handle',name_a));
 v:=public.family('{"op":"home"}');
 t:=(v#>>'{links,0,id}')::uuid;
 if t is null then raise exception 'Missing request'; end if;
 begin
  perform public.family(jsonb_build_object('op','accept','thread',t));
  raise exception 'Self acceptance';
 exception when others then if sqlerrm<>'Awaiting approval' then raise;end if;end;
 perform set_config('request.jwt.claim.sub',a::text,true);
 perform public.family(jsonb_build_object('op','accept','thread',t));
 perform public.family(jsonb_build_object('op','send','thread',t,'body','பால்'));
 perform public.family(jsonb_build_object('op','send','thread',g,'body','Basket','kind','basket'));
 perform set_config('request.jwt.claim.sub',b::text,true);
 v:=public.family('{"op":"home"}');
 if (v->'latest'->(t::text)->>'unread') is distinct from 'true' or (v->'latest') ? (g::text) then raise exception 'Incorrect inbox';end if;
 begin
  perform public.family(jsonb_build_object('op','members','thread',g));raise exception 'Leaked members';
 exception when others then if sqlerrm<>'Members only' then raise;end if;end;
 v:=public.family(jsonb_build_object('op','feed','thread',t));
 if v#>>'{posts,0,body}' is distinct from 'பால்' then raise exception 'Missing message'; end if;
 mid:=(v#>>'{posts,0,id}')::bigint;
 perform public.family(jsonb_build_object('op','react','post',mid,'thread',t,'body','👍'));
 perform public.family(jsonb_build_object('op','typing','thread',t));
 perform public.family(jsonb_build_object('op','send','thread',t,'body','OK','reply',mid));
 v:=public.family(jsonb_build_object('op','feed','thread',t));
 if v#>>'{posts,0,reactions}' is distinct from '👍' or v#>>'{posts,1,reply}' is distinct from 'பால்' then raise exception 'Reply/react missing'; end if;
 perform public.family(jsonb_build_object('op','send','thread',t,'kind','voice','media',repeat('Y',100),'body','Voice note'));
 v:=public.family(jsonb_build_object('op','feed','thread',t));
 if v#>>'{posts,2,hasMedia}' is distinct from 'true' or v#>'{posts,2}' ? 'media' then raise exception 'Media should load on demand';end if;
 mid:=(v#>>'{posts,2,id}')::bigint;
 v:=public.family(jsonb_build_object('op','dial','thread',t,'sdp',repeat('x',32),'basket',g));
 if v->>'basket' is distinct from '' then raise exception 'Leaked basket'; end if;
 c:=(v->>'id')::uuid;
 perform set_config('request.jwt.claim.sub',stranger::text,true);
 perform public.family(jsonb_build_object('op','register','handle','x'||name_b));
 begin
  perform public.family(jsonb_build_object('op','feed','thread',t)); raise exception 'Leaked thread';
 exception when others then if sqlerrm<>'Members only' then raise; end if; end;
 begin
  perform public.family(jsonb_build_object('op','media','thread',t,'post',mid)); raise exception 'Leaked voice note';
 exception when others then if sqlerrm<>'Members only' then raise;end if;end;
 if public.family('{"op":"ring"}') ? 'id' then raise exception 'Leaked call'; end if;
 perform set_config('request.jwt.claim.sub',a::text,true);
 if public.family(jsonb_build_object('op','media','thread',t,'post',mid))->>'media' is distinct from repeat('Y',100) then raise exception 'Attachment missing';end if;
 v:=public.family(jsonb_build_object('op','answer','call',c,'sdp',repeat('y',32)));
 if v->>'active' is distinct from 'true' then raise exception 'Answer failed'; end if;
 perform public.family(jsonb_build_object('op','hangup','call',c));
 if exists(select from ml_private.rings where id=c and offer is not null) then raise exception 'Stale offer'; end if;
 insert into ml_private.people values(g,b);
 if jsonb_array_length(public.family(jsonb_build_object('op','members','thread',g))->'members')<>1 then raise exception 'Missing shared member'; end if;
 insert into ml_private.rings(thread,src,dst,answered,until_at,ended) values(t,a,b,now(),now()+interval '1 day',now()+interval '1 day');
 begin
  perform public.family(jsonb_build_object('op','dial','thread',t,'sdp',repeat('x',32)));raise exception 'Quota bypass';
 exception when others then if sqlerrm<>'Daily calling allowance reached' then raise;end if;end;
 if has_function_privilege('anon','public.family(jsonb)','execute') or has_table_privilege('authenticated','ml_private.posts','select') then raise exception 'Access too broad';end if;
 perform public.family(jsonb_build_object('op','block','user',b));
 perform set_config('request.jwt.claim.sub',b::text,true);
 begin
  perform public.family(jsonb_build_object('op','send','thread',t,'body','Blocked')); raise exception 'Bypassed block';
 exception when others then if sqlerrm<>'Members only' then raise; end if; end;
end $$;
select 'family checks passed' as result;
rollback;
