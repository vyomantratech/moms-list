/**
 * Staged server worker. Deploy only after the team supplies server credentials,
 * tests the private SQL, and expressly enables the optional webhook.
 *
 * No client is allowed to supply a FID, user, title, body or message contents.
 * The request authenticates with a dedicated webhook secret; only the claimed
 * database event determines eligible recipients and the data-only payload.
 */
type ServiceAccount = {
  project_id: string;
  client_email: string;
  private_key: string;
};
type PushEvent = {
  id: string;
  owner: string;
  kind: "basket" | "message" | "call" | "call_end";
  target: string;
  revision: number | null;
  expires: number;
  devices: string[];
};
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
const encode = new TextEncoder();
let cached: { token: string; until: number } | undefined;

function secretEqual(a: string, b: string): boolean {
  const left=encode.encode(a), right=encode.encode(b);
  if(left.length>512||right.length>512)return false;
  let different=left.length^right.length;
  for(let i=0;i<Math.max(left.length,right.length);i++)different|=(left[i]||0)^(right[i]||0);
  return different===0;
}
function b64url(bytes: Uint8Array): string {
  return btoa(String.fromCharCode(...bytes)).replaceAll("+","-").replaceAll("/","_").replace(/=+$/,"");
}
function serviceAccount(): ServiceAccount {
  const data=JSON.parse(Deno.env.get("FCM_SERVICE_ACCOUNT_JSON")||"null");
  if(!data||typeof data.project_id!=="string"||! /^[a-z][a-z0-9-]{4,62}$/.test(data.project_id)
     ||typeof data.client_email!=="string"||typeof data.private_key!=="string")throw new Error("FCM not configured");
  return data;
}
async function accessToken(account: ServiceAccount): Promise<string> {
  if(cached&&cached.until>Date.now())return cached.token;
  const now=Math.floor(Date.now()/1000);
  const payload=b64url(encode.encode(JSON.stringify({
    iss:account.client_email,scope:"https://www.googleapis.com/auth/firebase.messaging",
    aud:"https://oauth2.googleapis.com/token",iat:now,exp:now+3600,
  })));
  const unsigned=b64url(encode.encode(JSON.stringify({alg:"RS256",typ:"JWT"})))+"."+payload;
  const pem=account.private_key.replace(/-----BEGIN PRIVATE KEY-----|-----END PRIVATE KEY-----|\s/g,"");
  const key=await crypto.subtle.importKey("pkcs8",Uint8Array.from(atob(pem),c=>c.charCodeAt(0)),
    {name:"RSASSA-PKCS1-v1_5",hash:"SHA-256"},false,["sign"]);
  const signature=b64url(new Uint8Array(await crypto.subtle.sign("RSASSA-PKCS1-v1_5",key,encode.encode(unsigned))));
  const response=await fetch("https://oauth2.googleapis.com/token",{
    method:"POST",headers:{"content-type":"application/x-www-form-urlencoded"},
    body:new URLSearchParams({grant_type:"urn:ietf:params:oauth:grant-type:jwt-bearer",assertion:unsigned+"."+signature}),
    signal:AbortSignal.timeout(12000),
  });
  if(!response.ok)throw new Error("FCM authorization failed");
  const result=await response.json();
  if(typeof result.access_token!=="string")throw new Error("FCM authorization unavailable");
  cached={token:result.access_token,until:Date.now()+Math.max(0,(Number(result.expires_in)||3600)-60)*1000};
  return cached.token;
}
async function rpc<T>(name: string,params: Record<string,unknown>): Promise<T> {
  const url=Deno.env.get("SUPABASE_URL");
  const legacy=Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const modern=(JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS")||"{}")?.default) as string|undefined;
  if(!url||(!modern&&!legacy))throw new Error("Database worker not configured");
  const headers: Record<string,string>={"content-type":"application/json","apikey":modern||legacy!};
  if(!modern&&legacy)headers.authorization="Bearer "+legacy;
  const response=await fetch(url+"/rest/v1/rpc/"+name,{
    method:"POST",headers,body:JSON.stringify(params),signal:AbortSignal.timeout(10000),
  });
  if(!response.ok)throw new Error("Queue operation failed");
  return await response.json();
}
async function send(account: ServiceAccount,access: string,event: PushEvent,fid: string): Promise<"ok"|"invalid"|"retry"|"drop"> {
  const seconds=Math.floor((event.expires-Date.now())/1000);
  if(seconds<1)return "drop";
  const data: Record<string,string>={v:"1",id:event.id,owner:event.owner,kind:event.kind,target:event.target,expires:String(event.expires)};
  if(event.kind==="basket")data.revision=String(event.revision);
  try{
    const response=await fetch("https://fcm.googleapis.com/v1/projects/"+encodeURIComponent(account.project_id)+"/messages:send",{
      method:"POST",headers:{authorization:"Bearer "+access,"content-type":"application/json"},
      body:JSON.stringify({message:{fid,data,android:{
        priority:event.kind==="call"||event.kind==="call_end"?"HIGH":"NORMAL",
        ttl:Math.min(seconds,event.kind.startsWith("call")?30:600)+"s",
      }}}),signal:AbortSignal.timeout(10000),
    });
    if(response.ok)return "ok";
    const error=await response.json().catch(()=>null);
    if(response.status===404&&error?.error?.details?.some((v: {errorCode?:string})=>v.errorCode==="UNREGISTERED"))return "invalid";
    // Never delete registrations because of unrelated payload/project errors.
    return response.status===429||response.status===401||response.status>=500?"retry":"drop";
  }catch(_){return "retry";}
}
async function dispatch(requested: string|null, account: ServiceAccount,access: string): Promise<boolean> {
  const e=await rpc<PushEvent|null>("claim_fcm_event",{p_event:requested});
  if(!e)return false;
  const targets=e.devices.slice(0,8);
  const outcomes=await Promise.all(targets.map(fid=>send(account,access,e,fid)));
  await rpc("finish_fcm_event",{p_event:e.id,p_invalid:targets.filter((_,i)=>outcomes[i]==="invalid"),p_retry:outcomes.includes("retry")});
  return true;
}
Deno.serve(async request=>{
  if(request.method!=="POST")return new Response("Method not allowed",{status:405});
  const expected=Deno.env.get("MOMS_FCM_WEBHOOK_SECRET")||"";
  const received=request.headers.get("x-moms-push-secret")||"";
  if(expected.length<32||!secretEqual(expected,received))return new Response("Unauthorized",{status:401});
  try{
    const raw=await request.text();
    if(raw.length>4096)return new Response("Invalid request",{status:400});
    const body=JSON.parse(raw);
    const event=typeof body?.event_id==="string"&&uuid.test(body.event_id)?body.event_id:null;
    if(!event&&body?.sweep!==true)return new Response("Invalid request",{status:400});
    const account=serviceAccount(),access=await accessToken(account);
    if(event)await dispatch(event,account,access);
    else for(let i=0;i<8;i++)if(!await dispatch(null,account,access))break;
    return Response.json({ok:true});
  }catch(_){
    // Never log FIDs, request headers, account identifiers or service credentials.
    return new Response("Push unavailable; ordinary sync remains available",{status:503});
  }
});
