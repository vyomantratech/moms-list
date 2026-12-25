/** Staged only: server-held Cloudflare key, signed-in eligible peer, short-lived ICE credentials. */
const uuid=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
const iceUrl=/^(?:stun:stun\.cloudflare\.com:(?:3478|443)|turn:turn\.cloudflare\.com:(?:3478|443|80)\?transport=(?:udp|tcp)|turns:turn\.cloudflare\.com:(?:5349|443)\?transport=tcp)$/;
type SafeIce={urls:string[];username?:string;credential?:string};
function json(body:unknown,status=200):Response{
  return new Response(JSON.stringify(body),{status,headers:{"content-type":"application/json","cache-control":"no-store"}});
}
function sanitizeIce(value:unknown):SafeIce[]{
  if(!Array.isArray(value)||value.length>8)return [];
  const result:SafeIce[]=[];
  for(const item of value){
    if(!item||!Array.isArray(item.urls)||item.urls.length>16)continue;
    const urls=item.urls.filter((url:unknown):url is string=>typeof url==="string"&&iceUrl.test(url));
    const stun=urls.filter((u:string)=>u.startsWith("stun:"));
    if(stun.length)result.push({urls:stun});
    const turn=urls.filter((u:string)=>u.startsWith("turn:")||u.startsWith("turns:"));
    if(turn.length&&typeof item.username==="string"&&item.username.length>0&&item.username.length<=256
      &&typeof item.credential==="string"&&item.credential.length>0&&item.credential.length<=512)
      result.push({urls:turn,username:item.username,credential:item.credential});
  }
  return result.some(x=>x.username)?result:[];
}
function publicKey():string{
  const named=Deno.env.get("SUPABASE_PUBLISHABLE_KEYS");
  if(named){
    try{const value=JSON.parse(named).default;if(typeof value==="string"&&value.startsWith("sb_publishable_"))return value;}catch(_){}
  }
  return Deno.env.get("SUPABASE_ANON_KEY")||"";
}
Deno.serve(async request=>{
  if(request.method!=="POST")return json({error:"Method not allowed"},405);
  const authorization=request.headers.get("authorization")||"";
  if(!/^Bearer [A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/.test(authorization)||authorization.length>8192)
    return json({error:"Sign in again"},401);
  const keyId=Deno.env.get("MOMS_TURN_KEY_ID")||"",secret=Deno.env.get("MOMS_TURN_KEY_SECRET")||"";
  if(Deno.env.get("MOMS_TURN_ENABLED")!=="true"||! /^[A-Za-z0-9_-]{8,128}$/.test(keyId)||secret.length<16)
    return json({error:"Relay unavailable"},503);
  try{
    if(Number(request.headers.get("content-length")||0)>512)return json({error:"Invalid request"},400);
    const raw=await request.text();
    if(raw.length>512)return json({error:"Invalid request"},400);
    let body;try{body=JSON.parse(raw);}catch(_){return json({error:"Invalid request"},400);}
    const thread=body?.thread,call=body?.call??null;
    if(typeof thread!=="string"||!uuid.test(thread)||call!==null&&(typeof call!=="string"||!uuid.test(call)))
      return json({error:"Invalid call"},400);
    const base=Deno.env.get("SUPABASE_URL")||"",apikey=publicKey();
    if(!base||!apikey)return json({error:"Relay unavailable"},503);
    const headers={authorization,apikey,"content-type":"application/json"};
    // Explicit verification works even when a legacy signing key/gateway cannot
    // check the JWT. Never use client-supplied user identifiers or service role.
    const auth=await fetch(base+"/auth/v1/user",{headers,redirect:"error",signal:AbortSignal.timeout(2500)});
    if(!auth.ok)return json({error:"Sign in again"},401);
    const user=await auth.json();
    if(typeof user?.id!=="string"||!uuid.test(user.id)||user.is_anonymous===true)return json({error:"Sign in again"},401);
    const grant=await fetch(base+"/rest/v1/rpc/ml_turn_grant",{
      method:"POST",headers,redirect:"error",signal:AbortSignal.timeout(2500),
      body:JSON.stringify({p_thread:thread,p_call:call}),
    });
    if(!grant.ok)return json({error:"Relay unavailable"},503);
    const eligibility=await grant.json();
    if(eligibility?.allowed!==true)return json({error:"Relay not available for this call"},eligibility?.limited?429:403);
    const ttl=Number(eligibility.ttl);
    if(!Number.isInteger(ttl)||ttl<60||ttl>1800)return json({error:"Relay unavailable"},503);
    const bytes=new TextEncoder();
    const tagKey=await crypto.subtle.importKey("raw",bytes.encode(secret),{name:"HMAC",hash:"SHA-256"},false,["sign"]);
    const tagBytes=new Uint8Array(await crypto.subtle.sign("HMAC",tagKey,bytes.encode(user.id)));
    const customIdentifier=Array.from(tagBytes,b=>b.toString(16).padStart(2,"0")).join("");
    const cf=await fetch("https://rtc.live.cloudflare.com/v1/turn/keys/"+encodeURIComponent(keyId)+"/credentials/generate-ice-servers",{
      method:"POST",headers:{authorization:"Bearer "+secret,"content-type":"application/json"},
      body:JSON.stringify({ttl,customIdentifier}),redirect:"error",signal:AbortSignal.timeout(3500),
    });
    if(!cf.ok)return json({error:"Relay unavailable"},503);
    const iceServers=sanitizeIce((await cf.json())?.iceServers);
    return iceServers.length?json({iceServers,ttl}):json({error:"Relay unavailable"},503);
  }catch(_){return json({error:"Relay unavailable"},503);}
});
