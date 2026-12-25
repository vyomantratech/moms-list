-- STAGED ONLY. No provider credentials, HTTP triggers, jobs or service activation.
begin;
create table ml_private.turn_limits(
 uid uuid primary key references auth.users(id) on delete cascade,
 hour_start timestamptz not null,
 hour_count integer not null check(hour_count between 0 and 12),
 day_start timestamptz not null,
 day_count integer not null check(day_count between 0 and 50)
);
alter table ml_private.turn_limits enable row level security;
revoke all on ml_private.turn_limits from public,anon,authenticated;

-- Caller requests before dialing; recipient requests only against the still-pending
-- server offer. This is admission for a relay credential, not a call reservation.
create function ml_private.turn_grant(p_thread uuid,p_call uuid default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare
 u uuid:=auth.uid(); other uuid; remaining integer; cap integer;
 h timestamptz:=date_trunc('hour',now(),'UTC');
 d timestamptz:=date_trunc('day',now(),'UTC');
 limits ml_private.turn_limits;
begin
 if u is null or not exists(select from auth.users where id=u) then
   raise exception 'Sign in again' using errcode='42501';
 end if;
 if p_thread is null then return jsonb_build_object('allowed',false); end if;
 -- Match the same accepted-contact and block restrictions as calling.
 select case when sender=u then recipient else sender end into other
 from ml_private.links where id=p_thread and accepted and u in (sender,recipient);
 if other is null or exists(select from ml_private.blocks where (owner,target) in ((u,other),(other,u))) then
   return jsonb_build_object('allowed',false);
 end if;
 if p_call is null then
   if exists(select from ml_private.rings where ended is null and until_at>now()
       and (src in (u,other) or dst in (u,other))) then return jsonb_build_object('allowed',false); end if;
 else
   if not exists(select from ml_private.rings where id=p_call and thread=p_thread
       and src=other and dst=u and answered is null and ended is null and until_at>now()) then
     return jsonb_build_object('allowed',false);
   end if;
 end if;
 select seconds_per_day into cap from ml_private.call_settings;
 select cap-coalesce(max(used),0) into remaining from (
   select participant,sum(greatest(0,ceil(extract(epoch from (coalesce(r.ended,least(now(),r.until_at))-r.answered)))))::integer used
     from ml_private.rings r, lateral (values(r.src),(r.dst)) as v(participant)
     where participant in (u,other) and r.answered>=d group by participant
 ) used_today;
 if coalesce(remaining,0)<=0 then return jsonb_build_object('allowed',false); end if;
 -- Serialize each user's issuance. No secrets or SDP are stored here.
 insert into ml_private.turn_limits(uid,hour_start,hour_count,day_start,day_count)
 values(u,h,0,d,0) on conflict(uid) do nothing;
 select * into limits from ml_private.turn_limits where uid=u for update;
 if limits.hour_start<h then limits.hour_start:=h;limits.hour_count:=0;end if;
 if limits.day_start<d then limits.day_start:=d;limits.day_count:=0;end if;
 if limits.hour_count>=12 or limits.day_count>=50 then
   return jsonb_build_object('allowed',false,'limited',true);
 end if;
 update ml_private.turn_limits set hour_start=limits.hour_start,hour_count=limits.hour_count+1,
   day_start=limits.day_start,day_count=limits.day_count+1 where uid=u;
 -- Default call allowance is 900s. Expire within 30 minutes even if a future
 -- administrator raises the cap. Longer calls need explicit credential refresh.
 return jsonb_build_object('allowed',true,'ttl',greatest(120,least(1800,remaining+120)));
end $$;
revoke all on function ml_private.turn_grant(uuid,uuid) from public,anon,authenticated;
grant execute on function ml_private.turn_grant(uuid,uuid) to authenticated;
create function public.ml_turn_grant(p_thread uuid,p_call uuid default null) returns jsonb
language sql security invoker set search_path='' as $$select ml_private.turn_grant(p_thread,p_call)$$;
revoke all on function public.ml_turn_grant(uuid,uuid) from public,anon,authenticated;
grant execute on function public.ml_turn_grant(uuid,uuid) to authenticated;
commit;
