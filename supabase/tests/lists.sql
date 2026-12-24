-- Use a disposable database or run as a single rollback transaction.
begin;
do $$
declare
 a uuid:=gen_random_uuid(); b uuid:=gen_random_uuid(); stranger uuid:=gen_random_uuid(); g uuid; t uuid; c uuid; v jsonb; mid bigint;
 new_id uuid; name_a text:='user'||substr(md5(a::text),1,12); name_b text:='user'||substr(md5(b::text),1,12);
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
 begin
  perform public.family(jsonb_build_object('op','new_list','thread',t,'title','Forbidden'));
  raise exception 'Unaccepted contact';
 exception when others then if sqlerrm<>'Accepted contacts only' then raise;end if;end;
 if t is null then raise exception 'Missing request'; end if;
 begin
  perform public.family(jsonb_build_object('op','accept','thread',t));
  raise exception 'Self acceptance';
 exception when others then if sqlerrm<>'Awaiting approval' then raise;end if;end;
 perform set_config('request.jwt.claim.sub',a::text,true);
 perform public.family(jsonb_build_object('op','accept','thread',t));
 new_id:=(public.family(jsonb_build_object('op','new_list','thread',t,'title','Dinner'))->>'room')::uuid;
 if new_id is null or new_id=g then raise exception 'New membership required'; end if;
 perform public.shopping(jsonb_build_object('action','save','room',new_id,'rev',0,
  'items','[["Rice","2","kg",true],["Tomato","1","kg",false],["secret","","note",false,"private image"]]'::jsonb));
 v:=public.family('{"op":"lists"}');
 if not (v->'lists' @> '[{"title":"Dinner","sent":true,"done":1,"total":2,"icons":["Rice","Tomato"]}]') then raise exception 'Bad counts'; end if;
 perform set_config('request.jwt.claim.sub',b::text,true);
 v:=public.family('{"op":"lists"}');
 if jsonb_array_length(v->'lists')<>1 or v::text like '%secret%' or (v#>>'{lists,0,received}')<>'true' then raise exception 'Wrong scope'; end if;
 v:=public.family('{"op":"home"}');
 if (v->'latest'->(new_id::text)->>'time') is null then raise exception 'No time'; end if;
 perform set_config('request.jwt.claim.sub',stranger::text,true);
 if public.family('{"op":"lists"}')<>'{"lists":[]}'::jsonb then raise exception 'Access leak'; end if;
 begin
  perform public.family(jsonb_build_object('op','new_list','thread',t,'title','Forbidden'));
  raise exception 'Stranger';
 exception when others then if sqlerrm<>'Accepted contacts only' then raise;end if;end;
end $$;
select 'passed' as list_checks;
rollback;
