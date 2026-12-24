begin;
do $$
declare k uuid:=gen_random_uuid(); l uuid:=gen_random_uuid(); m text:=substr(md5(l::text),1,15)||'@example.invalid'; h text:='q'||substr(md5(k::text),1,12); v jsonb;
begin
insert into auth.users(id,email,email_confirmed_at) values(k,m,now()),(l,null,null);
perform set_config('request.jwt.claim.sub',k::text,true);
set local role authenticated;
perform public.family(jsonb_build_object('op','register','handle',h));
perform set_config('request.jwt.claim.sub',l::text,true);
perform public.family(jsonb_build_object('op','register','handle','friend'||h));
v:=public.family(jsonb_build_object('op','lookup','hash',encode(extensions.digest('mail:'||m,'sha256'),'hex')));
if v->>'match' is distinct from '' then raise exception 'Did not opt in';end if;
perform set_config('request.jwt.claim.sub',k::text,true);
perform public.family('{"op":"discover","enabled":true}');
perform set_config('request.jwt.claim.sub',l::text,true);
v:=public.family(jsonb_build_object('op','lookup','hash',encode(extensions.digest('mail:'||m,'sha256'),'hex')));
if v->>'match' is distinct from h then raise exception 'No verified email match';end if;
reset role;
end $$;
select 'opt-in verified email match passed' as result;
rollback;
