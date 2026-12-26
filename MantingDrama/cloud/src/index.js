const json = (data, status = 200) => new Response(JSON.stringify(data), {
  status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", "access-control-allow-origin": "*", "access-control-allow-headers": "content-type", "access-control-allow-methods": "GET,POST,PUT,OPTIONS" }
});
const now = () => new Date().toISOString();
async function digest(value) {
  const bytes = new TextEncoder().encode(value);
  const hash = await crypto.subtle.digest("SHA-256", bytes);
  return [...new Uint8Array(hash)].map(x => x.toString(16).padStart(2,"0")).join("");
}
async function sign(value, secret) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(secret), {name:"HMAC",hash:"SHA-256"}, false, ["sign"]);
  const sig = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(value));
  return btoa(String.fromCharCode(...new Uint8Array(sig))).replace(/=/g,"").replace(/\+/g,"-").replace(/\//g,"_");
}
async function authorized(request, env) {
  const token = (request.headers.get("cookie") || "").split(";").map(x=>x.trim()).find(x=>x.startsWith("manting_session="))?.slice(16);
  if (!token || !env.SESSION_SECRET) return false;
  const parts = token.split(".");
  if (parts.length !== 2 || Number(parts[0]) < Date.now()) return false;
  return (await sign(parts[0], env.SESSION_SECRET)) === parts[1];
}
async function encryptSecret(value, env) {
  if (!env.SUBSCRIPTION_ENCRYPTION_KEY) throw new Error("subscription_encryption_not_configured");
  const raw = Uint8Array.from(atob(env.SUBSCRIPTION_ENCRYPTION_KEY), c => c.charCodeAt(0));
  if (raw.length !== 32) throw new Error("subscription_encryption_key_must_be_32_bytes");
  const key = await crypto.subtle.importKey("raw", raw, "AES-GCM", false, ["encrypt"]);
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const encrypted = await crypto.subtle.encrypt({name:"AES-GCM",iv}, key, new TextEncoder().encode(value));
  const b64 = a => btoa(String.fromCharCode(...a));
  return {iv:b64(iv),ciphertext:b64(new Uint8Array(encrypted))};
}
async function decryptSecret(row, env) {
  if (!env.SUBSCRIPTION_ENCRYPTION_KEY) throw new Error("subscription_encryption_not_configured");
  const raw = Uint8Array.from(atob(env.SUBSCRIPTION_ENCRYPTION_KEY), c => c.charCodeAt(0));
  const key = await crypto.subtle.importKey("raw", raw, "AES-GCM", false, ["decrypt"]);
  const from64 = s => Uint8Array.from(atob(s), c => c.charCodeAt(0));
  const plain = await crypto.subtle.decrypt({name:"AES-GCM",iv:from64(row.iv)}, key, from64(row.ciphertext));
  return new TextDecoder().decode(plain);
}
async function getCatalog(env, baseUrl) {
  const row = await env.DB.prepare("SELECT json FROM catalog WHERE id=1").first();
  if (row?.json) { const saved=JSON.parse(row.json); saved.cloudApiBase=baseUrl; return saved; }
  return {schemaVersion:2,updatedAt:now(),cloudApiBase:baseUrl,categories:["港剧","日剧","韩剧","韩国短剧","泰剧","国产剧","港台剧","AI短剧","电影","动漫","综艺","纪录片","音乐"],hotRecommendations:[],featuredPanel:{enabled:true,title:"专属公共信息",body:"此区域内容由管理员统一更新。",imageUrl:""},advertising:{enabled:false,mode:"slot",title:"",body:"",clickUrl:""},items:[],recommendationPolicy:{requireVerifiedScore:true,hideUnverifiedRatings:true}};
}
export default {
 async fetch(request, env) {
  const url = new URL(request.url);
  if (request.method === "OPTIONS") return new Response(null,{headers:{"access-control-allow-origin":"*","access-control-allow-headers":"content-type","access-control-allow-methods":"GET,POST,PUT,OPTIONS"}});
  try {
   if (url.pathname === "/api/health") return json({ok:true,service:"曼婷专享港剧云端服务"});
   if (url.pathname === "/api/catalog" && request.method === "GET") return json(await getCatalog(env,url.origin));
   if (url.pathname === "/api/proxy-subscription" && request.method === "POST") {
    const body = await request.json();
    const deviceId = String(body.deviceId||"").slice(0,128);
    const subscriptionUrl = String(body.subscriptionUrl||"").trim();
    if (!deviceId || body.consent !== true || !/^https:\/\//i.test(subscriptionUrl) || subscriptionUrl.length > 8192) return json({error:"请确认授权并填写有效的 HTTPS 订阅链接"},400);
    const deviceHash = await digest(deviceId + ":" + env.DEVICE_HASH_SALT);
    const sealed = await encryptSecret(subscriptionUrl, env);
    const stamp = now();
    await env.DB.prepare("INSERT INTO proxy_subscriptions(device_hash,iv,ciphertext,created_at,updated_at) VALUES(?,?,?,?,?) ON CONFLICT(device_hash) DO UPDATE SET iv=excluded.iv,ciphertext=excluded.ciphertext,updated_at=excluded.updated_at").bind(deviceHash,sealed.iv,sealed.ciphertext,stamp,stamp).run();
    await env.DB.prepare("INSERT INTO proxy_audit(device_hash,action,created_at) VALUES(?,?,?)").bind(deviceHash,"user_submitted",stamp).run();
    return json({ok:true,updatedAt:stamp});
   }
   if (url.pathname === "/api/proxy-subscription" && request.method === "DELETE") {
    const body = await request.json();
    const deviceId = String(body.deviceId||"").slice(0,128);
    if (!deviceId || body.confirmDelete !== true) return json({error:"delete_confirmation_required"},400);
    const deviceHash = await digest(deviceId + ":" + env.DEVICE_HASH_SALT);
    const stamp = now();
    await env.DB.prepare("DELETE FROM proxy_subscriptions WHERE device_hash=?").bind(deviceHash).run();
    await env.DB.prepare("INSERT INTO proxy_audit(device_hash,action,created_at) VALUES(?,?,?)").bind(deviceHash,"user_deleted",stamp).run();
    return json({ok:true,deletedAt:stamp});
   }
   if (url.pathname === "/api/search" && request.method === "POST") {
    const body = await request.json();
    const query = String(body.query||"").replace(/[\\r\\n\\t]/g," ").trim().replace(/\\s+/g," ").slice(0,80);
    if (query.length < 2) return json({error:"query_too_short"},400);
    const key = (await digest(query.toLocaleLowerCase("zh-CN"))).slice(0,40);
    await env.DB.prepare("INSERT INTO search_stats(query_key,query_text,search_count,last_searched) VALUES(?,?,1,?) ON CONFLICT(query_key) DO UPDATE SET search_count=search_count+1,last_searched=excluded.last_searched").bind(key,query,now()).run();
    return json({ok:true});
   }
   if (url.pathname === "/api/analytics" && request.method === "POST") {
    const body = await request.json();
    const id = String(body.deviceId || "").slice(0,128);
    const type = String(body.event || "open").slice(0,32);
    if (!id || !["open","heartbeat","content_open"].includes(type)) return json({error:"invalid_event"},400);
    const hash = await digest(id + ":" + env.DEVICE_HASH_SALT);
    const stamp = now();
    await env.DB.prepare("INSERT INTO devices(device_hash,first_seen,last_seen,app_version) VALUES(?,?,?,?) ON CONFLICT(device_hash) DO UPDATE SET last_seen=excluded.last_seen, app_version=excluded.app_version").bind(hash,stamp,stamp,String(body.version||"unknown").slice(0,32)).run();
    await env.DB.prepare("INSERT INTO events(device_hash,event_type,content_id,created_at) VALUES(?,?,?,?)").bind(hash,type,String(body.contentId||"").slice(0,128),stamp).run();
    return json({ok:true});
   }
   if (url.pathname === "/api/admin/login" && request.method === "POST") {
    const body = await request.json();
    const ip = request.headers.get("CF-Connecting-IP") || "unknown";
    const ipHash = await digest(ip + ":" + env.DEVICE_HASH_SALT);
    const previous = await env.DB.prepare("SELECT window_started_at,attempts FROM admin_login_attempts WHERE ip_hash=?").bind(ipHash).first();
    const windowStart = previous ? Date.parse(previous.window_started_at) : 0;
    const inWindow = Number.isFinite(windowStart) && Date.now()-windowStart < 15*60*1000;
    if (inWindow && Number(previous.attempts) >= 5) return json({error:"登录尝试过多，请15分钟后再试"},429);
    if (!env.ADMIN_PASSWORD || String(body.password||"") !== env.ADMIN_PASSWORD) {
      const stamp = now();
      const started = inWindow ? previous.window_started_at : stamp;
      const attempts = inWindow ? Number(previous.attempts)+1 : 1;
      await env.DB.prepare("INSERT INTO admin_login_attempts(ip_hash,window_started_at,attempts,updated_at) VALUES(?,?,?,?) ON CONFLICT(ip_hash) DO UPDATE SET window_started_at=excluded.window_started_at,attempts=excluded.attempts,updated_at=excluded.updated_at").bind(ipHash,started,attempts,stamp).run();
      return json({error:"账号或密码错误"},401);
    }
    await env.DB.prepare("DELETE FROM admin_login_attempts WHERE ip_hash=?").bind(ipHash).run();
    const expiry = String(Date.now()+12*60*60*1000);
    const token = expiry+"."+await sign(expiry,env.SESSION_SECRET);
    return new Response(JSON.stringify({ok:true}),{headers:{"content-type":"application/json","set-cookie":"manting_session="+token+"; HttpOnly; Secure; SameSite=Strict; Path=/; Max-Age=43200","cache-control":"no-store","access-control-allow-origin":"*"}});
   }
   if (url.pathname.startsWith("/api/admin/")) {
    if (!(await authorized(request,env))) return json({error:"unauthorized"},401);
    if (url.pathname === "/api/admin/proxy-audit" && request.method === "GET") {
      const rows = await env.DB.prepare("SELECT device_hash,action,created_at FROM proxy_audit ORDER BY created_at DESC LIMIT 200").all();
      return json({records:rows.results||[]});
    }
    if (url.pathname === "/api/admin/proxy-subscriptions" && request.method === "GET") {
      const rows = await env.DB.prepare("SELECT device_hash,iv,ciphertext,created_at,updated_at FROM proxy_subscriptions ORDER BY updated_at DESC LIMIT 500").all();
      const records = [];
      for (const row of (rows.results||[])) {
        const subscriptionUrl = await decryptSecret(row, env);
        records.push({deviceId:row.device_hash,subscriptionUrl,createdAt:row.created_at,updatedAt:row.updated_at});
        await env.DB.prepare("INSERT INTO proxy_audit(device_hash,action,created_at) VALUES(?,?,?)").bind(row.device_hash,"admin_viewed",now()).run();
      }
      return json({records});
    }
    if (url.pathname.startsWith("/api/admin/proxy-subscriptions/") && request.method === "DELETE") {
      const deviceHash = decodeURIComponent(url.pathname.split("/").pop()||"");
      if (!/^[a-f0-9]{64}$/.test(deviceHash)) return json({error:"invalid_device"},400);
      const stamp = now();
      await env.DB.prepare("DELETE FROM proxy_subscriptions WHERE device_hash=?").bind(deviceHash).run();
      await env.DB.prepare("INSERT INTO proxy_audit(device_hash,action,created_at) VALUES(?,?,?)").bind(deviceHash,"admin_deleted",stamp).run();
      return json({ok:true});
    }
    if (url.pathname === "/api/admin/catalog" && request.method === "GET") return json(await getCatalog(env));
    if (url.pathname === "/api/admin/catalog" && request.method === "PUT") {
      const body = await request.json();
      if (!Array.isArray(body.categories) || !Array.isArray(body.items) || !Array.isArray(body.hotRecommendations) || typeof body.featuredPanel !== "object") return json({error:"目录结构不完整"},400);
      body.schemaVersion=2; body.updatedAt=now();
      await env.DB.prepare("INSERT INTO catalog(id,json,updated_at) VALUES(1,?,?) ON CONFLICT(id) DO UPDATE SET json=excluded.json,updated_at=excluded.updated_at").bind(JSON.stringify(body),body.updatedAt).run();
      return json({ok:true,updatedAt:body.updatedAt});
    }
    if (url.pathname === "/api/admin/stats" && request.method === "GET") {
      const [total,day,week,month,online,events,hot,searches] = await Promise.all([
       env.DB.prepare("SELECT COUNT(*) n FROM devices").first(),
       env.DB.prepare("SELECT COUNT(*) n FROM devices WHERE last_seen >= datetime('now','-1 day')").first(),
       env.DB.prepare("SELECT COUNT(*) n FROM devices WHERE last_seen >= datetime('now','-7 day')").first(),
       env.DB.prepare("SELECT COUNT(*) n FROM devices WHERE last_seen >= datetime('now','-30 day')").first(),
       env.DB.prepare("SELECT COUNT(*) n FROM devices WHERE last_seen >= datetime('now','-5 minute')").first(),
       env.DB.prepare("SELECT substr(created_at,1,10) day, COUNT(*) n FROM events WHERE created_at >= datetime('now','-14 day') GROUP BY day ORDER BY day DESC").all(),
       env.DB.prepare("SELECT content_id,COUNT(*) n FROM events WHERE event_type='content_open' AND created_at >= datetime('now','-30 day') GROUP BY content_id ORDER BY n DESC LIMIT 10").all(),
       env.DB.prepare("SELECT query_text,search_count,last_searched FROM search_stats WHERE last_searched >= datetime('now','-30 day') ORDER BY search_count DESC,last_searched DESC LIMIT 20").all()
      ]);
      return json({total:total.n,activeToday:day.n,active7Days:week.n,active30Days:month.n,onlineEstimate:online.n, dailyEvents:events.results||[], popularContent:hot.results||[],trendingSearches:searches.results||[]});
    }
   }
   if (url.pathname === "/admin" || url.pathname === "/admin/") return env.ASSETS.fetch(new Request(new URL("/admin.html",url),request));
   return env.ASSETS.fetch(request);
  } catch (e) { return json({error:"server_error",message:String(e.message||e)},500); }
 }
};
