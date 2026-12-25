-- Run on a migrated disposable database or in a rollback transaction.
begin;
do $$
declare
 a uuid:=gen_random_uuid(); b uuid:=gen_random_uuid(); c uuid:=gen_random_uuid();
 stranger uuid:=gen_random_uuid(); pending uuid:=gen_random_uuid(); g uuid; t uuid; code uuid; r jsonb;
 h text:='u'||substr(md5(a::text),1,12);
 h2 text:='u'||substr(md5(b::text),1,12);
 h3 text:='u'||substr(md5(c::text),1,12);
 h4 text:='u'||substr(md5(pending::text),1,12);
 image text:='YWJjZA==';
begin
 insert into auth.users(id) values (a),(b),(c),(stranger),(pending);
 -- Exercise the exposed wrapper as an ordinary authenticated app user.
 perform set_config('role','authenticated',true);
 perform set_config('request.jwt.claim.sub',a::text,true);
 perform public.family(jsonb_build_object('op','register','handle',h));
 perform public.shopping(jsonb_build_object('action','profile','photo',image));
 if public.moms_chat_info('{"op":"photo_settings"}') <> '{"share":false}'::jsonb then raise exception 'Legacy photo must remain private'; end if;
 g:=(public.shopping('{"action":"create","title":"Household"}')->>'room')::uuid;
 code:=(public.shopping(jsonb_build_object('action','invite','room',g))->>'code')::uuid;
 perform set_config('request.jwt.claim.sub',b::text,true);
 perform public.family(jsonb_build_object('op','register','handle',h2));
 perform public.family(jsonb_build_object('op','request','handle',h));
 t:=(public.family('{"op":"home"}')#>>'{links,0,id}')::uuid;
 perform set_config('request.jwt.claim.sub',pending::text,true);
 perform public.family(jsonb_build_object('op','register','handle',h4));
 perform public.family(jsonb_build_object('op','request','handle',h));
 perform set_config('request.jwt.claim.sub',a::text,true);
 perform public.family(jsonb_build_object('op','accept','thread',t));
 perform public.moms_chat_info('{"op":"photo_settings","share":true}');
 perform public.shopping(jsonb_build_object('action','profile','photo',image));
 if public.moms_chat_info('{"op":"photo_settings"}')<>'{"share":true}'::jsonb then raise exception 'Legacy profile update changed visibility';end if;
 perform set_config('request.jwt.claim.sub',b::text,true);
 r:=public.moms_chat_info(jsonb_build_object('op','avatars','users',jsonb_build_array(a)));
 if r->'avatars'->>(a::text) is distinct from image then raise exception 'Accepted contact cannot see shared photo'; end if;
 perform set_config('request.jwt.claim.sub',pending::text,true);
 if public.moms_chat_info(jsonb_build_object('op','avatars','users',jsonb_build_array(a)))<>'{"avatars":{}}'::jsonb then raise exception 'Pending contact leaked photo';end if;
 perform set_config('request.jwt.claim.sub',stranger::text,true);
 if public.moms_chat_info(jsonb_build_object('op','avatars','users',jsonb_build_array(a)))<>'{"avatars":{}}'::jsonb then raise exception 'Stranger leaked photo';end if;
 begin
  perform public.moms_chat_info(jsonb_build_object('op','group_info','room',g));
  raise exception 'Nonmember saw roster';
 exception when others then if sqlerrm<>'Members only' then raise;end if;end;
 perform set_config('request.jwt.claim.sub',c::text,true);
 perform public.family(jsonb_build_object('op','register','handle',h3));
 perform public.shopping(jsonb_build_object('action','redeem','code',code));
 r:=public.moms_chat_info(jsonb_build_object('op','group_info','room',g));
 if jsonb_array_length(r->'members')<>2 or (r->>'admin')::boolean then raise exception 'Wrong member roster/permissions';end if;
 if public.moms_chat_info(jsonb_build_object('op','avatars','users',jsonb_build_array(a)))->'avatars'->>(a::text) is distinct from image then raise exception 'Shared group avatar unavailable';end if;
 begin
  perform public.moms_chat_info(jsonb_build_object('op','remove_member','room',g,'user',a));
  raise exception 'Member allowed remove';
 exception when others then if sqlerrm<>'Only the group owner can manage members' then raise;end if;end;
 begin
  perform public.moms_chat_info(jsonb_build_object('op','add_member','room',g,'user',b));
  raise exception 'Member allowed add';
 exception when others then if sqlerrm<>'Only the group owner can manage members' then raise;end if;end;
 perform set_config('request.jwt.claim.sub',a::text,true);
 begin
  perform public.moms_chat_info(jsonb_build_object('op','add_member','room',g,'user',pending));
  raise exception 'Owner added unaccepted contact';
 exception when others then if sqlerrm<>'Accepted contacts only' then raise;end if;end;
 r:=public.moms_chat_info(jsonb_build_object('op','add_member','room',g,'user',b));
 if jsonb_array_length(r->'members')<>3 or not(r->>'admin')::boolean then raise exception 'Owner add failed';end if;
 begin
  perform public.moms_chat_info(jsonb_build_object('op','remove_member','room',g,'user',a));
  raise exception 'Owner removed themselves';
 exception when others then if sqlerrm<>'The owner cannot be removed' then raise;end if;end;
 perform public.family(jsonb_build_object('op','block','user',b));
 perform set_config('request.jwt.claim.sub',b::text,true);
 if public.moms_chat_info(jsonb_build_object('op','avatars','users',jsonb_build_array(a)))<>'{"avatars":{}}'::jsonb then raise exception 'Blocked group member leaked photo';end if;
 perform set_config('request.jwt.claim.sub',a::text,true);
 r:=public.moms_chat_info(jsonb_build_object('op','remove_member','room',g,'user',c));
 if jsonb_array_length(r->'members')<>2 then raise exception 'Remove failed';end if;
 perform set_config('request.jwt.claim.sub',c::text,true);
 if public.moms_chat_info(jsonb_build_object('op','avatars','users',jsonb_build_array(a)))<>'{"avatars":{}}'::jsonb then raise exception 'Removed member leaked photo';end if;
 begin
  perform public.shopping(jsonb_build_object('action','read','room',g,'rev',-1));
  raise exception 'Removed member retained access';
 exception when others then if sqlerrm<>'Members only' then raise;end if;end;
 perform set_config('request.jwt.claim.sub',a::text,true);
 perform public.moms_chat_info('{"op":"photo_settings","share":false}');
 if public.shopping('{"action":"profile"}')->>'photo' is distinct from image then raise exception 'Changing privacy damaged account photo';end if;
 perform set_config('request.jwt.claim.sub','',true);
 begin
  perform public.moms_chat_info('{"op":"photo_settings"}');
  raise exception 'Unauthenticated request allowed';
 exception when others then if sqlerrm<>'Sign in again' then raise;end if;end;
 perform set_config('role','none',true);
 if has_function_privilege('anon','public.moms_chat_info(jsonb)','execute')
  or has_table_privilege('authenticated','ml_private.profiles','select') then raise exception 'Direct grants leak profile';end if;
end $$;
select 'passed' as chat_info_checks;
rollback;
