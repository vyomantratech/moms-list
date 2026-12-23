begin;
do $$
declare a uuid:=gen_random_uuid(); b uuid:=gen_random_uuid(); g uuid; c uuid; v jsonb;
begin
insert into auth.users(id) values(a),(b);
perform set_config('request.jwt.claim.sub',a::text,true);
g:=(public.shopping('{"action":"create","title":"QA"}')->>'room')::uuid;
c:=(public.shopping(jsonb_build_object('action','invite','room',g))->>'code')::uuid;
perform set_config('request.jwt.claim.sub',b::text,true);
begin
 perform public.shopping(jsonb_build_object('action','read','room',g)); raise exception 'unauthorized';
exception when others then if sqlerrm<>'Members only' then raise;end if;end;
perform public.shopping(jsonb_build_object('action','redeem','code',c));
begin
 perform public.shopping(jsonb_build_object('action','redeem','code',c));raise exception 'reused';
exception when others then if sqlerrm<>'Link expired or used' then raise;end if;end;
perform public.shopping(jsonb_build_object('action','save','room',g,'rev',0,'items','[["அரிசி","2","kg",false]]'::jsonb));
perform set_config('request.jwt.claim.sub',a::text,true);
perform public.shopping(jsonb_build_object('action','policy','room',g,'allow',false));
v:=public.shopping(jsonb_build_object('action','save','room',g,'rev',0,'items','[]'::jsonb));
if v->>'conflict' is distinct from 'true' then raise exception 'missing conflict';end if;
perform set_config('request.jwt.claim.sub',b::text,true);
begin
 perform public.shopping(jsonb_build_object('action','invite','room',g));raise exception 'policy bypass';
exception when others then if sqlerrm<>'Only an admin may invite' then raise;end if;end;
end $$;
select has_function_privilege('anon','public.shopping(jsonb)','execute') as anon,has_function_privilege('authenticated','public.shopping(jsonb)','execute') as signed_in;
rollback;