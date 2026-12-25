// Offline worker integration check: the real handler talks only to mocked endpoints.
// Run with Node 24+; no service account, database or Firebase project is required.
import assert from "node:assert/strict";
import {generateKeyPairSync} from "node:crypto";
const {privateKey}=generateKeyPairSync("rsa",{modulusLength:2048});
const cfg={
  MOMS_FCM_WEBHOOK_SECRET:"this-is-a-local-test-secret-at-least-32",
  FCM_SERVICE_ACCOUNT_JSON:JSON.stringify({project_id:"local-test",client_email:"local@example.invalid",private_key:privateKey.export({type:"pkcs8",format:"pem"})}),
  SUPABASE_URL:"https://local.invalid",SUPABASE_SERVICE_ROLE_KEY:"local-test",
};
let handler;
globalThis.Deno={env:{get:k=>cfg[k]},serve:fn=>handler=fn};
const id="00000000-0000-4000-8000-000000000001";
let status=200, unregistered=false, claim=true, finish, sent, kind="message";
globalThis.fetch=async(url,init)=>{
  if(url==="https://oauth2.googleapis.com/token")return Response.json({access_token:"local",expires_in:3600});
  if(url.endsWith("/rpc/claim_fcm_event"))return Response.json(claim?{id,owner:id,kind,target:id,revision:0,expires:Date.now()+28000,devices:["local-test-fid"]}:null);
  if(url.endsWith("/rpc/finish_fcm_event")){finish=JSON.parse(init.body);return Response.json({done:true});}
  if(url==="https://fcm.googleapis.com/v1/projects/local-test/messages:send"){
    sent=JSON.parse(init.body).message;
    return Response.json(status===200?{name:"local"}:{error:{details:unregistered?[{errorCode:"UNREGISTERED"}]:[]}},{status});
  }
  throw new Error("Unexpected fetch");
};
await import("../functions/fcm-dispatch/index.ts");
const request=secret=>new Request("https://local.invalid",{method:"POST",headers:{"x-moms-push-secret":secret},body:JSON.stringify({event_id:id})});
assert.equal((await handler(request("bad"))).status,401);
for(const [http,invalid,result] of [[200,false,"accepted"],[404,true,"invalid"],[403,false,"permission"],[400,false,"payload"],[429,false,"retry"],[404,false,"dropped"]]){
  status=http;unregistered=invalid;
  const response=await handler(request(cfg.MOMS_FCM_WEBHOOK_SECRET));assert.equal(response.status,200);
  const body=await response.json();assert.equal(body.claimed,1);assert.equal(body[result],1);
  assert(!JSON.stringify(body).includes("local-test-fid")&&!JSON.stringify(body).includes(id));
  assert.equal(finish.p_retry,result==="retry");
  assert.deepEqual(finish.p_invalid,invalid?["local-test-fid"]:[]);
  assert.equal(sent.android.priority,"HIGH");assert.equal(sent.data.kind,"message");
}
status=200;kind="call";
assert.equal((await (await handler(request(cfg.MOMS_FCM_WEBHOOK_SECRET))).json()).accepted,1);
assert.equal(sent.android.priority,"HIGH");assert(Number(sent.android.ttl.replace("s",""))<=30);
claim=false;
assert.equal((await (await handler(request(cfg.MOMS_FCM_WEBHOOK_SECRET))).json()).no_claim,1);
console.log("FCM dispatch offline integration: passed");
