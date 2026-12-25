import assert from "node:assert/strict";
const env=new Map(Object.entries({MOMS_TURN_KEY_ID:"test-key-1234",MOMS_TURN_KEY_SECRET:"server-fixture-only-secret",
  MOMS_TURN_ENABLED:"true",SUPABASE_URL:"https://project.invalid",SUPABASE_PUBLISHABLE_KEYS:JSON.stringify({default:"sb_publishable_fixture"})}));
let handler,requests=[],mode="allowed";
globalThis.Deno={env:{get:name=>env.get(name)},serve:fn=>handler=fn};
const uid="11111111-1111-4111-8111-111111111111",thread="22222222-2222-4222-8222-222222222222";
globalThis.fetch=async (url,options)=>{
  requests.push({url,options});
  if(url.endsWith("/auth/v1/user"))return Response.json({id:uid},{status:mode==="invalid"?401:200});
  if(url.endsWith("/rest/v1/rpc/ml_turn_grant"))return Response.json(mode==="denied"?{allowed:false,limited:true}:{allowed:true,ttl:1020});
  assert.match(url,/^https:\/\/rtc\.live\.cloudflare\.com\/v1\/turn\/keys\/test-key-1234\/credentials\/generate-ice-servers$/);
  assert.equal(options.headers.authorization,"Bearer server-fixture-only-secret");
  const body=JSON.parse(options.body);
  assert.equal(body.ttl,1020);
  assert.match(body.customIdentifier,/^[0-9a-f]{64}$/);
  assert.notEqual(body.customIdentifier,uid);
  return Response.json({iceServers:[
    {urls:["stun:stun.cloudflare.com:3478","stun:attacker.invalid:3478"]},
    {urls:["turn:turn.cloudflare.com:3478?transport=udp","turn:attacker.invalid:3478?transport=udp"],username:"fixture-user",credential:"fixture-temp"},
  ]},{status:201});
};
await import("../functions/turn-credentials/index.ts");
const req=(auth="Bearer a.b.c",body={thread,call:null,ttl:99999,user:"untrusted"})=>new Request("https://test.invalid",{method:"POST",headers:{authorization:auth},body:JSON.stringify(body)});
assert.equal((await handler(req(""))).status,401);assert.equal(requests.length,0);
env.set("MOMS_TURN_ENABLED","false");assert.equal((await handler(req())).status,503);assert.equal(requests.length,0);
env.set("MOMS_TURN_ENABLED","true");mode="invalid";assert.equal((await handler(req())).status,401);assert.equal(requests.length,1);
mode="denied";requests=[];assert.equal((await handler(req())).status,429);assert.equal(requests.length,2);
mode="allowed";requests=[];
const result=await handler(req());assert.equal(result.status,200);assert.equal(result.headers.get("cache-control"),"no-store");assert.equal(requests.length,3);
const data=await result.json();assert.equal(data.ttl,1020);assert.equal(data.iceServers.length,2);
assert.equal(data.iceServers[1].credential,"fixture-temp");assert.equal(data.iceServers[1].urls.length,1);
assert.equal(JSON.stringify(data).includes("server-fixture-only-secret"),false);
assert.deepEqual(JSON.parse(requests[1].options.body),{p_thread:thread,p_call:null});
console.log("TURN Worker offline mock checks passed: authentication, kill switch, rate denial, TTL, URL sanitization and secrets.");
