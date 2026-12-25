-- Run only after staged/original_photos.sql on a disposable Supabase test database.
-- The test inserts storage catalog fixtures only, not actual media (rolls back all rows).
begin;
do $$
declare
 owner uuid:=gen_random_uuid(); member uuid:=gen_random_uuid(); stranger uuid:=gen_random_uuid();
 copied uuid:=gen_random_uuid(); g uuid; g2 uuid; thread uuid; invite uuid;
 path text:=owner::text||'/'||gen_random_uuid()::text;
 ref text:=replace(encode(convert_to('MLPHOTO1:'||path,'UTF8'),'base64'),chr(10),'');
 note jsonb; share_code uuid; postid bigint;
begin
 insert into auth.users(id) values(owner),(member),(stranger),(copied);
 insert into ml_private.directory(uid,handle) values(owner,'owner_'||substr(md5(owner::text),1,12)),
  (member,'member_'||substr(md5(member::text),1,12)), (stranger,'foreign_'||substr(md5(stranger::text),1,12));
 insert into storage.objects(bucket_id,name) values('moms-original-photos',path);
 note:=jsonb_build_array(jsonb_build_array('Label','','note',false,ref));
 perform set_config('request.jwt.claim.sub',owner::text,true);
 if ml_private.photo_path(ref)<>path or not ml_private.photo_can_read(path) then raise exception 'Owner denied';end if;
 if ml_private.photo_path('legacy-image') is not null or ml_private.photo_path('TUxQSE9UTzE6zz') is not null then raise exception 'Malformed marker';end if;
 g:=(public.shopping('{"action":"create","title":"Photo test"}')->>'room')::uuid;
 perform public.shopping(jsonb_build_object('action','save','room',g,'rev',0,'items',note));
 invite:=(public.shopping(jsonb_build_object('action','invite','room',g))->>'code')::uuid;
 perform set_config('request.jwt.claim.sub',member::text,true);
 if ml_private.photo_can_read(path) then raise exception 'Unjoined member leak';end if;
 perform public.shopping(jsonb_build_object('action','redeem','code',invite));
 if not ml_private.photo_can_read(path) then raise exception 'Group member denied';end if;
 -- Existing note references remain accepted when a different member edits the basket.
 perform public.shopping(jsonb_build_object('action','save','room',g,'rev',1,'items',note||'[["Rice","1","kg",false]]'::jsonb));
 share_code:=(public.shopping(jsonb_build_object('action','share','items',note))->>'code')::uuid;
 perform set_config('request.jwt.claim.sub',stranger::text,true);
 if ml_private.photo_can_read(path) then raise exception 'Stranger leak';end if;
 g2:=(public.shopping('{"action":"create","title":"Malicious injection"}')->>'room')::uuid;
 begin
  perform public.shopping(jsonb_build_object('action','save','room',g2,'rev',0,'items',note));
  raise exception 'Unauthorized basket injection succeeded';
 exception when others then if sqlerrm<>'Original photo unavailable or inaccessible' then raise;end if;end;
 begin
  perform public.shopping(jsonb_build_object('action','share','items',note));
  raise exception 'Unauthorized snapshot injection succeeded';
 exception when others then if sqlerrm<>'Original photo unavailable or inaccessible' then raise;end if;end;
 begin
  perform public.family(jsonb_build_object('op','send','thread',g2,'kind','photo','body','Photo','media',ref));
  raise exception 'Unauthorized chat injection succeeded';
 exception when others then if sqlerrm<>'Original photo unavailable or inaccessible' then raise;end if;end;
 perform set_config('request.jwt.claim.sub',copied::text,true);
 if ml_private.photo_can_read(path) then raise exception 'Unredeemed snapshot leak';end if;
 perform public.shopping(jsonb_build_object('action','redeem','code',share_code));
 if not ml_private.photo_can_read(path) then raise exception 'Redeemed copy denied';end if;
 perform set_config('request.jwt.claim.sub',owner::text,true);
 perform public.shopping(jsonb_build_object('action','save','room',g,'rev',2,'items','[]'::jsonb));
 perform set_config('request.jwt.claim.sub',member::text,true);
 if ml_private.photo_can_read(path) then raise exception 'Removed basket attachment remains visible remotely';end if;
 perform set_config('request.jwt.claim.sub',owner::text,true);
 perform public.family(jsonb_build_object('op','send','thread',g,'kind','photo','body','Photo','media',ref));
 perform set_config('request.jwt.claim.sub',member::text,true);
 if not ml_private.photo_can_read(path) then raise exception 'Authorized group chat denied';end if;
 perform set_config('request.jwt.claim.sub',stranger::text,true);
 if ml_private.photo_can_read(path) then raise exception 'Unauthorized chat photo leak';end if;
 perform set_config('request.jwt.claim.sub',copied::text,true);
 if not ml_private.photo_can_read(path) then raise exception 'Intentional snapshot copy lost';end if;
end $$;
select 'original photo permission checks passed' as result;
rollback;
