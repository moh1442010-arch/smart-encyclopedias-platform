const APP_ID = "com.mohammedmustafa.almizan.bakery";
const EXPECTED_APP_PUBLIC_KEY_DER_B64 = "MIIBojANBgkqhkiG9w0BAQEFAAOCAY8AMIIBigKCAYEAnWLF2Y4nmN7MWU1q9tzTVJCCacOf7iaGiRYrA21Ej7Xp7vV2/BgMu7N3OmcB0UJyIn1A22z34fKf3YEEDTjBz4pHHEtXeB+bjH+jn7VOcwQS9mZhTUR1+/2gYJxIKUEz9233Ab1eupGcCzuziQck362qiRBdjlHEViW0koE87TmPKRkkqzKtkOm0MzIfYr7tM/DmqncZ9RKUnctvoJd05kDxg0PXdNZ539Ip7tT6y11nmakYg5lJv9XOqNWnQbPRUDjOO9jWIPFnUvaPVofYrBOENPTu8S7414Twb7/0zmhFgNuizHbZQEOYD3ZNK0GfNDYH8Tk1ZEe9H7WHE3+B0UYkCBEfJCdXkHxRIJLb1KSyxpLw7iiGxAJdCQ95SNkcYfl6KTsZFPtt4pssXRH9XvJsvQEmP7OmqtPSJy0ZFSL/KgS5T3EIeuG2DyJom5WJ8lya4zy3noU9hL8gSjpzOdzR87KqiOYSy890nwtvHIi73qxvNpPGxPghG3JIEEBFAgMBAAE=";
const PLANS = {
  monthly: { amount: 55000, seconds: 30 * 86400 },
  annual: { amount: 550000, seconds: 365 * 86400 },
  lifetime: { amount: 1050000, seconds: 0 }
};
const encoder = new TextEncoder();
const ADMIN_PRODUCT_REGISTRY = [
  { id: "accounting-android", name: "المحاسب الميزان", platform: "Android", category: "محاسبة", scope: "التطبيق المحاسبي العام" },
  { id: "accounting-windows", name: "المحاسب الميزان", platform: "Windows", category: "محاسبة", scope: "نسخة سطح المكتب" },
  { id: "bakery-android", name: "رقمون حسابات المخابز", platform: "Android", category: "المخابز", scope: "تراخيص المخابز والإصدار 2.8.3" },
  { id: "store-website", name: "المتجر والموقع", platform: "Web", category: "منصة", scope: "صفحات المنتجات والتنزيلات والمراجعات" },
  { id: "future-products", name: "منتجات مستقبلية", platform: "Modular", category: "قابل للتوسع", scope: "سجل مفتوح لإضافة منتجات ووحدات جديدة" }
];


function json(data, status = 200, headers = {}) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", ...headers }
  });
}
function corsHeaders(request, env) {
  const origin = request.headers.get("Origin") || "";
  const allowed = env.STORE_ORIGIN || "";
  if (origin && allowed && origin === allowed) {
    return {
      "access-control-allow-origin": origin,
      "access-control-allow-methods": "GET,POST,OPTIONS",
      "access-control-allow-headers": "content-type",
      "vary": "Origin"
    };
  }
  return {};
}
function withCors(response, request, env) {
  const h = new Headers(response.headers);
  for (const [k, v] of Object.entries(corsHeaders(request, env))) h.set(k, v);
  return new Response(response.body, { status: response.status, headers: h });
}
function cleanText(v, max = 160) {
  return typeof v === "string" ? v.trim().slice(0, max) : "";
}
function cookieValue(request,name){const raw=request.headers.get("Cookie")||"";const part=raw.split(";").map(v=>v.trim()).find(v=>v.startsWith(name+"="));return part?part.slice(name.length+1):"";}
function sameOriginPost(request,url){return request.method==="POST"&&request.headers.get("Origin")===url.origin;}
function constantTimeEqual(a,b){const x=encoder.encode(String(a)),y=encoder.encode(String(b));let d=x.length^y.length;for(let i=0;i<Math.max(x.length,y.length);i++)d|=(x[i]||0)^(y[i]||0);return d===0;}
function adminPassword(env){
  // Backward compatibility for the previously configured Cloudflare secret name.
  // Prefer the canonical uppercase binding whenever it is present.
  return typeof env.ADMIN_PASSWORD === "string" && env.ADMIN_PASSWORD.length
    ? env.ADMIN_PASSWORD
    : (typeof env.Admin_BassworD === "string" ? env.Admin_BassworD : "");
}
async function sessionKey(secret){const material=await crypto.subtle.digest("SHA-256",encoder.encode("Al-Mizan-Admin-Session-v1:"+secret));return crypto.subtle.importKey("raw",material,{name:"HMAC",hash:"SHA-256"},false,["sign","verify"]);}
async function createAdminSession(env){const payload=base64url(encoder.encode(JSON.stringify({exp:Math.floor(Date.now()/1000)+28800,nonce:base64url(crypto.getRandomValues(new Uint8Array(24)))})));const key=await sessionKey(adminPassword(env));const sig=base64url(await crypto.subtle.sign("HMAC",key,encoder.encode(payload)));return payload+"."+sig;}
async function verifyAdminSession(request,env){if(adminPassword(env).length<32)return false;const p=cookieValue(request,"mizan_admin_session").split(".");if(p.length!==2)return false;try{const key=await sessionKey(adminPassword(env));const sig=p[1].replace(/-/g,"+").replace(/_/g,"/")+"=".repeat((4-p[1].length%4)%4);if(!await crypto.subtle.verify("HMAC",key,fromBase64(sig),encoder.encode(p[0])))return false;const raw=p[0].replace(/-/g,"+").replace(/_/g,"/")+"=".repeat((4-p[0].length%4)%4);const data=JSON.parse(new TextDecoder().decode(fromBase64(raw)));return Number.isInteger(data.exp)&&data.exp>Math.floor(Date.now()/1000)&&typeof data.nonce==="string";}catch{return false;}}
async function loginRateState(request,env){await env.DB.prepare("CREATE TABLE IF NOT EXISTS admin_login_attempts (ip_hash TEXT PRIMARY KEY, window_start INTEGER NOT NULL, attempts INTEGER NOT NULL)").run();const ip=request.headers.get("CF-Connecting-IP")||"unknown";const digest=await crypto.subtle.digest("SHA-256",encoder.encode(ip+"|"+adminPassword(env)));const ipHash=base64url(digest),now=Math.floor(Date.now()/1000);const row=await env.DB.prepare("SELECT window_start,attempts FROM admin_login_attempts WHERE ip_hash=?").bind(ipHash).first();return{ipHash,now,blocked:Boolean(row&&row.window_start>now-900&&row.attempts>=8)};}
async function recordLoginFailure(env,s){await env.DB.prepare("INSERT INTO admin_login_attempts(ip_hash,window_start,attempts) VALUES(?,?,1) ON CONFLICT(ip_hash) DO UPDATE SET attempts=CASE WHEN admin_login_attempts.window_start<=? THEN 1 ELSE admin_login_attempts.attempts+1 END,window_start=CASE WHEN admin_login_attempts.window_start<=? THEN ? ELSE admin_login_attempts.window_start END").bind(s.ipHash,s.now,s.now-900,s.now-900,s.now).run();}
async function clearLoginFailures(env,s){await env.DB.prepare("DELETE FROM admin_login_attempts WHERE ip_hash=?").bind(s.ipHash).run();}
async function allowOrderSubmission(request,env){
  const ip=request.headers.get("CF-Connecting-IP")||"unknown";
  const digest=await crypto.subtle.digest("SHA-256",encoder.encode(ip+"|Al-Mizan-Order-Rate-v1"));
  const ipHash=base64url(digest),now=Math.floor(Date.now()/1000);
  const row=await env.DB.prepare(
    "INSERT INTO license_order_rate_limits(ip_hash,window_start,attempts) VALUES(?,?,1) ON CONFLICT(ip_hash) DO UPDATE SET attempts=CASE WHEN license_order_rate_limits.window_start<=? THEN 1 ELSE license_order_rate_limits.attempts+1 END,window_start=CASE WHEN license_order_rate_limits.window_start<=? THEN ? ELSE license_order_rate_limits.window_start END RETURNING attempts"
  ).bind(ipHash,now,now-900,now-900,now).first();
  return Boolean(row&&row.attempts<=8);
}
const ADMIN_LOGIN_HTML=`<!doctype html><html lang="ar" dir="rtl"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="robots" content="noindex,nofollow"><title>دخول مركز القيادة</title><style>body{margin:0;background:#f2f5fa;color:#14243a;font-family:system-ui,Tahoma,Arial;display:grid;min-height:100vh;place-items:center}.box{background:white;width:min(420px,calc(100% - 36px));padding:25px;border-radius:16px;box-shadow:0 8px 32px #10243a18}h2{margin-top:0}label{display:block;margin:12px 0 5px}input,button{font:inherit;width:100%;padding:12px;border-radius:9px;box-sizing:border-box}input{border:1px solid #bbc7d5}button{margin-top:16px;border:0;background:#d4af37;color:#0b1f3a;font-weight:800}p{color:#66758a;font-size:14px}#msg{color:#a32121;min-height:24px}</style><main class="box"><h2>مركز قيادة المحاسب الميزان</h2><p>سجّل الدخول للوصول إلى طلبات العملاء وإصدار التراخيص.</p><form id="f"><label for="pw">كلمة مرور الإدارة</label><input id="pw" type="password" minlength="32" maxlength="256" autocomplete="current-password" required><button id="go">تسجيل الدخول</button></form><p id="msg" role="status"></p></main><script>const f=document.getElementById('f'),pw=document.getElementById('pw'),msg=document.getElementById('msg'),go=document.getElementById('go');f.addEventListener('submit',async e=>{e.preventDefault();go.disabled=true;msg.textContent='جارٍ التحقق…';try{const r=await fetch('/admin/login',{method:'POST',credentials:'same-origin',headers:{'content-type':'application/json'},body:JSON.stringify({password:pw.value})});const d=await r.json().catch(()=>({}));if(!r.ok)throw new Error(d.error==='TOO_MANY_ATTEMPTS'?'محاولات كثيرة. انتظر 15 دقيقة ثم حاول مجدداً.':'تعذر تسجيل الدخول. تحقق من كلمة المرور أو إعداد الخدمة.');location.replace('/admin/panel')}catch(err){msg.textContent=err.message;pw.value='';pw.focus();go.disabled=false}});</script></html>`;
function validDevice(v) {
  return /^[A-Za-z0-9-]{8,100}$/.test(v) && !v.includes(";") && !v.includes("=");
}
function base64url(bytes) {
  let s = "";
  for (const b of new Uint8Array(bytes)) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}
function fromBase64(s) {
  const raw = atob(s);
  const out = new Uint8Array(raw.length);
  for (let i = 0; i < raw.length; i++) out[i] = raw.charCodeAt(i);
  return out;
}
function signingDiagnostics(env) {
  const privateValue = typeof env.LICENSE_PRIVATE_KEY_PKCS8_B64 === "string" ? env.LICENSE_PRIVATE_KEY_PKCS8_B64.trim() : "";
  const publicValue = typeof env.LICENSE_PUBLIC_KEY_DER_B64 === "string" ? env.LICENSE_PUBLIC_KEY_DER_B64.trim() : "";
  return {
    privateKeyConfigured: privateValue.length > 0,
    publicKeyConfigured: publicValue.length > 0,
    publicKeyMatchesApp: publicValue.replace(/\s+/g, "") === EXPECTED_APP_PUBLIC_KEY_DER_B64
  };
}
function decodeBase64Value(value) {
  let normalized = String(value || "").trim();
  // Accept surrounding quotes, whitespace, and base64url values pasted into Worker secrets.
  if ((normalized.startsWith('"') && normalized.endsWith('"')) ||
      (normalized.startsWith("'") && normalized.endsWith("'"))) {
    normalized = normalized.slice(1, -1).trim();
  }
  normalized = normalized.replace(/\r/g, "").replace(/\n/g, "").replace(/\s+/g, "");
  normalized = normalized.replace(/-/g, "+").replace(/_/g, "/");
  if (!normalized || !/^[A-Za-z0-9+/]*={0,2}$/.test(normalized)) {
    throw new Error("LICENSE_BASE64_INVALID_CHARACTERS");
  }
  const unpadded = normalized.replace(/=+$/g, "");
  if (unpadded.length % 4 === 1) throw new Error("LICENSE_BASE64_INVALID_LENGTH");
  normalized = unpadded + "=".repeat((4 - (unpadded.length % 4)) % 4);
  return fromBase64(normalized);
}
function derLength(length) {
  if (length < 128) return new Uint8Array([length]);
  const bytes = [];
  for (let n = length; n > 0; n = Math.floor(n / 256)) bytes.unshift(n & 255);
  return new Uint8Array([0x80 | bytes.length, ...bytes]);
}
function derElement(tag, content) {
  const length = derLength(content.length);
  const out = new Uint8Array(1 + length.length + content.length);
  out[0] = tag;
  out.set(length, 1);
  out.set(content, 1 + length.length);
  return out;
}
function joinBytes(...parts) {
  const out = new Uint8Array(parts.reduce((n, p) => n + p.length, 0));
  let offset = 0;
  for (const part of parts) { out.set(part, offset); offset += part.length; }
  return out;
}
function derVersionEnd(der) {
  if (!der || der[0] !== 0x30 || der.length < 8) return -1;
  const firstLength = der[1];
  const headerLength = firstLength < 0x80 ? 2 : 2 + (firstLength & 0x7f);
  if (headerLength + 3 >= der.length) return -1;
  if (der[headerLength] !== 0x02 || der[headerLength + 1] !== 0x01 || der[headerLength + 2] !== 0x00) return -1;
  return headerLength + 3;
}
function privateKeyDer(value) {
  let text = String(value || "").trim();
  let der;
  if (/-----BEGIN (?:RSA )?PRIVATE KEY-----/.test(text)) {
    const match = text.match(/-----BEGIN (?:RSA )?PRIVATE KEY-----([\s\S]*?)-----END (?:RSA )?PRIVATE KEY-----/);
    if (!match) throw new Error("LICENSE_PRIVATE_KEY_INVALID");
    der = decodeBase64Value(match[1]);
  } else {
    der = decodeBase64Value(text);
    // Accept a base64-encoded PEM file as well as raw DER base64.
    if (der.length > 20 && der[0] === 0x2d && der[1] === 0x2d) {
      const pem = new TextDecoder().decode(der);
      const match = pem.match(/-----BEGIN (?:RSA )?PRIVATE KEY-----([\s\S]*?)-----END (?:RSA )?PRIVATE KEY-----/);
      if (!match) throw new Error("LICENSE_PRIVATE_KEY_INVALID");
      der = decodeBase64Value(match[1]);
    }
  }
  // WebCrypto requires PKCS#8. Convert a valid PKCS#1 RSA private key to PKCS#8.
  // PKCS#1 starts SEQUENCE, INTEGER version, INTEGER modulus.
  const versionEnd = derVersionEnd(der);
  if (versionEnd >= 0 && der[versionEnd] === 0x02) {
    const algorithm = new Uint8Array([0x30,0x0d,0x06,0x09,0x2a,0x86,0x48,0x86,0xf7,0x0d,0x01,0x01,0x01,0x05,0x00]);
    const version = new Uint8Array([0x02,0x01,0x00]);
    return derElement(0x30, joinBytes(version, algorithm, derElement(0x04, der)));
  }
  return der;
}
function privateKeyFormat(value) {
  try {
    const der = privateKeyDer(value);
    const versionEnd = derVersionEnd(der);
    if (versionEnd < 0) return "der-unrecognized";
    if (der[versionEnd] === 0x30) return "pkcs8";
    if (der[versionEnd] === 0x02) return "pkcs1-convertible";
    return "der-unrecognized";
  } catch (error) {
    const code = String(error && error.message || "");
    if (code.startsWith("LICENSE_BASE64_")) return "invalid-base64";
    return "invalid-encoding";
  }
}
async function importPrivateKey(env) {
  const diagnostics = signingDiagnostics(env);
  if (!diagnostics.privateKeyConfigured || !diagnostics.publicKeyConfigured) {
    throw new Error("LICENSE_SIGNING_NOT_CONFIGURED");
  }
  const privateValue = env.LICENSE_PRIVATE_KEY_PKCS8_B64.trim();
  const publicValue = env.LICENSE_PUBLIC_KEY_DER_B64.trim().replace(/\s+/g, "");
  if (publicValue !== EXPECTED_APP_PUBLIC_KEY_DER_B64) {
    throw new Error("LICENSE_PUBLIC_KEY_MISMATCH");
  }
  let privateKey;
  try {
    privateKey = await crypto.subtle.importKey(
      "pkcs8",
      privateKeyDer(privateValue),
      { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
      false,
      ["sign"]
    );
  } catch {
    throw new Error("LICENSE_PRIVATE_KEY_INVALID");
  }
  let publicKey;
  try {
    publicKey = await crypto.subtle.importKey(
      "spki",
      decodeBase64Value(publicValue),
      { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
      true,
      ["verify"]
    );
  } catch {
    throw new Error("LICENSE_PUBLIC_KEY_INVALID");
  }
  // Refuse to issue unless the configured private key actually matches the app's embedded public key.
  const probe = encoder.encode("Al-Mizan Bakery key-pair check");
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", privateKey, probe);
  const matches = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", publicKey, sig, probe);
  if (!matches) throw new Error("LICENSE_KEY_PAIR_MISMATCH");
  return privateKey;
}
async function issueToken(env, deviceId, plan, purchasedAppVersion) {
  const key = await importPrivateKey(env);
  const now = Math.floor(Date.now() / 1000);
  const expires = plan === "lifetime" ? 0 : now + PLANS[plan].seconds;
  const appVersion = cleanText(purchasedAppVersion || env.APP_VERSION || "2.8.3", 32);
  // This exact payload format is consumed by MainActivity.verifyLicenseToken().
  const maxVersion = plan === "lifetime" ? appVersion : "any";
  const payload = `app=${APP_ID};device=${deviceId};plan=${plan};max_version=${maxVersion};expires=${expires}`;
  const bytes = encoder.encode(payload);
  const signature = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, bytes);
  return { token: base64url(bytes) + "." + base64url(signature), expires, appVersion };
}
async function activationCodeHash(code) {
  const digest = await crypto.subtle.digest("SHA-256", encoder.encode("RAQMOON-BAKERY-ACTIVATION-v1:" + code));
  return base64url(digest);
}
function generateActivationCode() {
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  const bytes = crypto.getRandomValues(new Uint8Array(12));
  let raw = "";
  for (const byte of bytes) raw += alphabet[byte % alphabet.length];
  return raw.slice(0,4) + "-" + raw.slice(4,8) + "-" + raw.slice(8,12);
}
async function ensureActivationCodeSchema(env) {
  await env.DB.prepare("CREATE TABLE IF NOT EXISTS license_activation_codes (code_hash TEXT PRIMARY KEY, order_id TEXT NOT NULL, device_id TEXT NOT NULL, plan TEXT NOT NULL, activation_token TEXT NOT NULL, expires_at INTEGER NOT NULL, created_at TEXT NOT NULL, redeemed_at TEXT)").run();
  await env.DB.prepare("CREATE INDEX IF NOT EXISTS idx_license_activation_codes_order ON license_activation_codes(order_id, created_at)").run();
}
async function issueShortActivationCode(env, order, token, expiresAt) {
  await ensureActivationCodeSchema(env);
  await env.DB.prepare("UPDATE license_activation_codes SET redeemed_at=? WHERE order_id=? AND redeemed_at IS NULL").bind(new Date().toISOString(), order.id).run();
  const code = generateActivationCode();
  const codeHash = await activationCodeHash(code);
  await env.DB.prepare("INSERT INTO license_activation_codes(code_hash,order_id,device_id,plan,activation_token,expires_at,created_at,redeemed_at) VALUES(?,?,?,?,?,?,?,NULL)").bind(codeHash, order.id, order.device_id, order.plan, token, expiresAt, new Date().toISOString()).run();
  return code;
}
async function allowActivationAttempt(request, env) {
  await env.DB.prepare("CREATE TABLE IF NOT EXISTS license_activation_rate_limits (ip_hash TEXT PRIMARY KEY, window_start INTEGER NOT NULL, attempts INTEGER NOT NULL)").run();
  const ip = request.headers.get("CF-Connecting-IP") || "unknown";
  const digest = await crypto.subtle.digest("SHA-256", encoder.encode(ip + "|RAQMOON-Activation-Rate-v1"));
  const ipHash = base64url(digest), now = Math.floor(Date.now() / 1000);
  const row = await env.DB.prepare("INSERT INTO license_activation_rate_limits(ip_hash,window_start,attempts) VALUES(?,?,1) ON CONFLICT(ip_hash) DO UPDATE SET attempts=CASE WHEN license_activation_rate_limits.window_start<=? THEN 1 ELSE license_activation_rate_limits.attempts+1 END,window_start=CASE WHEN license_activation_rate_limits.window_start<=? THEN ? ELSE license_activation_rate_limits.window_start END RETURNING attempts").bind(ipHash, now, now - 900, now - 900, now).first();
  return Boolean(row && row.attempts <= 8);
}
async function audit(env, orderId, event, actor, detail = "") {
  await env.DB.prepare(
    "INSERT INTO license_audit(order_id,event,actor,created_at,detail) VALUES(?,?,?,?,?)"
  ).bind(orderId, event, actor, new Date().toISOString(), detail.slice(0, 500)).run();
}
async function handle(request, env) {
  const url = new URL(request.url);
  if (request.method === "OPTIONS") return new Response(null, { status: 204 });
  if (!env.DB) return json({ error: "SERVICE_NOT_CONFIGURED" }, 503);

  if (url.pathname === "/admin/login" && request.method === "GET") return new Response(ADMIN_LOGIN_HTML,{headers:{"content-type":"text/html; charset=utf-8","cache-control":"no-store, private","x-content-type-options":"nosniff","referrer-policy":"no-referrer"}});
  if (url.pathname === "/admin/login" && request.method === "POST") {
    if (!sameOriginPost(request,url)) return json({error:"INVALID_ORIGIN"},403);
    if (adminPassword(env).length<32) return json({error:"ADMIN_LOGIN_NOT_CONFIGURED"},503);
    let body;try{body=await request.json();}catch{return json({error:"INVALID_JSON"},400);}
    const password=typeof body.password==="string"?body.password:"";if(password.length>256)return json({error:"INVALID_CREDENTIALS"},401);
    const state=await loginRateState(request,env);if(state.blocked)return json({error:"TOO_MANY_ATTEMPTS"},429);
    if(!constantTimeEqual(password,adminPassword(env))){await recordLoginFailure(env,state);return json({error:"INVALID_CREDENTIALS"},401);}
    await clearLoginFailures(env,state);const token=await createAdminSession(env);
    return json({ok:true},200,{"set-cookie":"mizan_admin_session="+token+"; Path=/admin; HttpOnly; Secure; SameSite=Strict; Max-Age=28800"});
  }
  if (url.pathname === "/admin/logout" && request.method === "POST") {
    if(!sameOriginPost(request,url))return json({error:"INVALID_ORIGIN"},403);
    return json({ok:true},200,{"set-cookie":"mizan_admin_session=; Path=/admin; HttpOnly; Secure; SameSite=Strict; Max-Age=0"});
  }
  if (url.pathname === "/admin/panel" && request.method === "GET") {
    if(!await verifyAdminSession(request,env))return Response.redirect(new URL("/admin/login",url).toString(),302);
    try{
      const panel=await fetch("https://moh1442010-arch.github.io/smart-encyclopedias-platform/store/license-admin.html",{headers:{"accept":"text/html","user-agent":"Al-Mizan-Admin-Panel"}});
      if(!panel.ok)return json({error:"ADMIN_PANEL_UNAVAILABLE"},502);
      return new Response(await panel.text(),{headers:{"content-type":"text/html; charset=utf-8","cache-control":"no-store, private","x-content-type-options":"nosniff","x-frame-options":"DENY","referrer-policy":"no-referrer","permissions-policy":"camera=(), microphone=(), geolocation=()","content-security-policy":"default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; base-uri 'none'; form-action 'self'; frame-ancestors 'none'"}});
    }catch{return json({error:"ADMIN_PANEL_UNAVAILABLE"},502);}
  }


  if (url.pathname === "/admin/overview" && request.method === "GET") {
    if (!await verifyAdminSession(request, env)) return json({ error: "UNAUTHORIZED" }, 401);
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS admin_activity (id TEXT PRIMARY KEY, event TEXT NOT NULL, actor TEXT NOT NULL, created_at TEXT NOT NULL, detail TEXT)").run();
    const [statusRows, auditRows, activityRows] = await Promise.all([
      env.DB.prepare("SELECT status, COUNT(*) AS total FROM license_orders GROUP BY status").all(),
      env.DB.prepare("SELECT event, actor, created_at, detail FROM license_audit ORDER BY id DESC LIMIT 8").all(),
      env.DB.prepare("SELECT event, actor, created_at, detail FROM admin_activity ORDER BY created_at DESC LIMIT 8").all()
    ]);
    const licenseCounts = { pending: 0, approved: 0, rejected: 0 };
    for (const row of (statusRows.results || [])) {
      if (Object.prototype.hasOwnProperty.call(licenseCounts, row.status)) licenseCounts[row.status] = Number(row.total) || 0;
    }
    return json({
      generatedAt: new Date().toISOString(),
      products: ADMIN_PRODUCT_REGISTRY,
      licensing: licenseCounts,
      recentLicenseAudit: [...(auditRows.results || []), ...(activityRows.results || [])].sort((a,b) => String(b.created_at).localeCompare(String(a.created_at))).slice(0,8),
      coverage: {
        licensing: "live",
        products: "catalog",
        githubWorkflows: "live",
        customerReviews: "live",
        visitorAnalytics: "live",
        serviceHealth: "live"
      }
    });
  }

  if (url.pathname === "/api/reviews" && request.method === "POST") {
    let body;
    try { body = await request.json(); } catch { return json({ error: "INVALID_JSON" }, 400); }
    const product = cleanText(body.product, 120), name = cleanText(body.name, 60), role = cleanText(body.role, 80);
    const platform = cleanText(body.platform, 40), version = cleanText(body.version, 60), device = cleanText(body.device, 100);
    const os = cleanText(body.os, 80), testArea = cleanText(body.testArea, 120), result = cleanText(body.result, 80);
    const severity = cleanText(body.severity, 100), steps = cleanText(body.steps, 1200), rating = cleanText(body.rating, 30);
    const reviewText = cleanText(body.reviewText, 1000);
    const allowedRatings = ["5 نجوم", "4 نجوم", "3 نجوم", "نجمتين", "نجمة واحدة"];
    const allowedResults = ["عمل كما توقعت", "عمل جزئياً", "تعطّل أو أغلق", "لم أتمكن من الاختبار"];
    if (name.length < 2 || !product || !platform || !testArea || !allowedResults.includes(result) || !allowedRatings.includes(rating) || reviewText.length < 8)
      return json({ error: "INVALID_REVIEW_FIELDS" }, 400);
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS review_submissions (id TEXT PRIMARY KEY, created_at TEXT NOT NULL, reviewed_at TEXT, product TEXT NOT NULL, name TEXT NOT NULL, role TEXT, platform TEXT NOT NULL, version TEXT, device TEXT, os TEXT, test_area TEXT NOT NULL, result TEXT NOT NULL, severity TEXT, steps TEXT, rating TEXT NOT NULL, review_text TEXT NOT NULL, public_consent INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL DEFAULT 'pending')").run();
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS review_rate_limits (ip_hash TEXT PRIMARY KEY, window_start INTEGER NOT NULL, attempts INTEGER NOT NULL)").run();
    const ip = request.headers.get("CF-Connecting-IP") || "unknown";
    const digest = await crypto.subtle.digest("SHA-256", encoder.encode(ip + "|Al-Mizan-Review-Rate-v1"));
    const ipHash = base64url(digest), now = Math.floor(Date.now() / 1000);
    const rate = await env.DB.prepare("INSERT INTO review_rate_limits(ip_hash,window_start,attempts) VALUES(?,?,1) ON CONFLICT(ip_hash) DO UPDATE SET attempts=CASE WHEN review_rate_limits.window_start<=? THEN 1 ELSE review_rate_limits.attempts+1 END,window_start=CASE WHEN review_rate_limits.window_start<=? THEN ? ELSE review_rate_limits.window_start END RETURNING attempts")
      .bind(ipHash, now, now - 3600, now - 3600, now).first();
    await env.DB.prepare("DELETE FROM review_rate_limits WHERE window_start < ?").bind(now - 86400).run();
    if (rate && rate.attempts > 5) return json({ error: "REVIEW_RATE_LIMITED" }, 429);
    const id = crypto.randomUUID(), createdAt = new Date().toISOString();
    await env.DB.prepare("INSERT INTO review_submissions(id,created_at,product,name,role,platform,version,device,os,test_area,result,severity,steps,rating,review_text,public_consent,status) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)")
      .bind(id, createdAt, product, name, role, platform, version, device, os, testArea, result, severity, steps, rating, reviewText, body.publicConsent === true ? 1 : 0, "pending").run();
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS admin_activity (id TEXT PRIMARY KEY, event TEXT NOT NULL, actor TEXT NOT NULL, created_at TEXT NOT NULL, detail TEXT)").run();
    await env.DB.prepare("INSERT INTO admin_activity(id,event,actor,created_at,detail) VALUES(?,?,?,?,?)").bind(crypto.randomUUID(), "review_submitted", "customer", createdAt, "product=" + product + ";public_consent=" + (body.publicConsent === true ? "yes" : "no")).run();
    return json({ ok: true, reviewId: id, status: "pending", message: "تم استلام رأيك للمراجعة البشرية. لن يظهر للعامة قبل الموافقة." }, 201);
  }

  if (url.pathname === "/api/reviews" && request.method === "GET") {
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS review_submissions (id TEXT PRIMARY KEY, created_at TEXT NOT NULL, reviewed_at TEXT, product TEXT NOT NULL, name TEXT NOT NULL, role TEXT, platform TEXT NOT NULL, version TEXT, device TEXT, os TEXT, test_area TEXT NOT NULL, result TEXT NOT NULL, severity TEXT, steps TEXT, rating TEXT NOT NULL, review_text TEXT NOT NULL, public_consent INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL DEFAULT 'pending')").run();
    const rows = await env.DB.prepare("SELECT id,created_at,product,name,role,platform,rating,review_text FROM review_submissions WHERE status='approved' AND public_consent=1 ORDER BY reviewed_at DESC LIMIT 100").all();
    return json({ reviews: rows.results || [] });
  }

  if (url.pathname === "/admin/reviews" && request.method === "GET") {
    if (!await verifyAdminSession(request, env)) return json({ error: "UNAUTHORIZED" }, 401);
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS review_submissions (id TEXT PRIMARY KEY, created_at TEXT NOT NULL, reviewed_at TEXT, product TEXT NOT NULL, name TEXT NOT NULL, role TEXT, platform TEXT NOT NULL, version TEXT, device TEXT, os TEXT, test_area TEXT NOT NULL, result TEXT NOT NULL, severity TEXT, steps TEXT, rating TEXT NOT NULL, review_text TEXT NOT NULL, public_consent INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL DEFAULT 'pending')").run();
    const status = url.searchParams.get("status") || "pending";
    if (!["pending", "approved", "rejected"].includes(status)) return json({ error: "INVALID_STATUS" }, 400);
    const rows = await env.DB.prepare("SELECT id,created_at,product,name,role,platform,version,device,os,test_area,result,severity,steps,rating,review_text,public_consent,status FROM review_submissions WHERE status=? ORDER BY created_at DESC LIMIT 100").bind(status).all();
    return json({ reviews: rows.results || [] });
  }

  const reviewDecision = url.pathname.match(/^\/admin\/reviews\/([0-9a-f-]{36})\/(approve|reject)$/i);
  if (reviewDecision && request.method === "POST") {
    if (!sameOriginPost(request, url)) return json({ error: "INVALID_ORIGIN" }, 403);
    if (!await verifyAdminSession(request, env)) return json({ error: "UNAUTHORIZED" }, 401);
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS review_submissions (id TEXT PRIMARY KEY, created_at TEXT NOT NULL, reviewed_at TEXT, product TEXT NOT NULL, name TEXT NOT NULL, role TEXT, platform TEXT NOT NULL, version TEXT, device TEXT, os TEXT, test_area TEXT NOT NULL, result TEXT NOT NULL, severity TEXT, steps TEXT, rating TEXT NOT NULL, review_text TEXT NOT NULL, public_consent INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL DEFAULT 'pending')").run();
    const nextStatus = reviewDecision[2] === "approve" ? "approved" : "rejected";
    const result = await env.DB.prepare("UPDATE review_submissions SET status=?,reviewed_at=? WHERE id=? AND status='pending'").bind(nextStatus, new Date().toISOString(), reviewDecision[1]).run();
    if (!result.meta || result.meta.changes !== 1) return json({ error: "REVIEW_NOT_PENDING" }, 409);
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS admin_activity (id TEXT PRIMARY KEY, event TEXT NOT NULL, actor TEXT NOT NULL, created_at TEXT NOT NULL, detail TEXT)").run();
    await env.DB.prepare("INSERT INTO admin_activity(id,event,actor,created_at,detail) VALUES(?,?,?,?,?)").bind(crypto.randomUUID(), "review_" + nextStatus, "admin", new Date().toISOString(), "review_id=" + reviewDecision[1]).run();
    return json({ ok: true, status: nextStatus, public: nextStatus === "approved" });
  }

  if (url.pathname === "/api/analytics/pageview" && request.method === "POST") {
    let body;
    try { body = await request.json(); } catch { return json({ error: "INVALID_JSON" }, 400); }
    const rawPath = cleanText(body.path, 160).split("?")[0];
    const pagePath = rawPath.replace(/^\/smart-encyclopedias-platform(?=\/|$)/, "") || "/";
    const allowedPaths = ["/store/", "/store/bakery.html", "/downloads/", "/reviews.html"];
    if (!allowedPaths.includes(pagePath)) return json({ error: "INVALID_PAGE_PATH" }, 400);
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS analytics_daily (visit_date TEXT NOT NULL, page_path TEXT NOT NULL, views INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(visit_date,page_path))").run();
    const day = new Date().toISOString().slice(0, 10);
    await env.DB.prepare("INSERT INTO analytics_daily(visit_date,page_path,views) VALUES(?,?,1) ON CONFLICT(visit_date,page_path) DO UPDATE SET views=analytics_daily.views+1").bind(day, pagePath).run();
    return json({ ok: true });
  }

  if (url.pathname === "/admin/analytics" && request.method === "GET") {
    if (!await verifyAdminSession(request, env)) return json({ error: "UNAUTHORIZED" }, 401);
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS analytics_daily (visit_date TEXT NOT NULL, page_path TEXT NOT NULL, views INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(visit_date,page_path))").run();
    const rows = await env.DB.prepare("SELECT page_path, SUM(views) AS views, MAX(visit_date) AS last_seen FROM analytics_daily WHERE visit_date >= date('now','-29 days') GROUP BY page_path ORDER BY views DESC").all();
    const total = await env.DB.prepare("SELECT COALESCE(SUM(views),0) AS views FROM analytics_daily WHERE visit_date >= date('now','-29 days')").first();
    return json({ days: 30, totalViews: Number(total && total.views) || 0, pages: rows.results || [], privacy: "aggregate-only-no-cookie-no-ip-storage" });
  }

  if (url.pathname === "/admin/integrations" && request.method === "GET") {
    if (!await verifyAdminSession(request, env)) return json({ error: "UNAUTHORIZED" }, 401);
    const githubJson = async (path) => {
      const response = await fetch("https://api.github.com/repos/moh1442010-arch/smart-encyclopedias-platform" + path, {
        headers: { "accept": "application/vnd.github+json", "user-agent": "Al-Mizan-Admin-Command-Center", "x-github-api-version": "2022-11-28" }
      });
      if (!response.ok) throw new Error("GITHUB_API_" + response.status);
      return response.json();
    };
    const releaseTag = `al-mizan-bakery-${cleanText(env.APP_VERSION || "2.8.3", 32)}-review`;
    const [runsResult, expertResult, releaseResult] = await Promise.allSettled([
      githubJson("/actions/runs?per_page=12"),
      githubJson("/issues/27"),
      githubJson(`/releases/tags/${encodeURIComponent(releaseTag)}`)
    ]);
    let signingReady = false;
    try { await importPrivateKey(env); signingReady = true; } catch {}
    const runs = runsResult.status === "fulfilled" ? (runsResult.value.workflow_runs || []).slice(0, 12).map(run => ({
      name: cleanText(run.name || run.display_title, 140),
      status: cleanText(run.status, 24),
      conclusion: cleanText(run.conclusion, 24),
      createdAt: cleanText(run.created_at, 40),
      url: typeof run.html_url === "string" && run.html_url.startsWith("https://github.com/") ? run.html_url : ""
    })) : [];
    const expert = expertResult.status === "fulfilled" ? {
      title: cleanText(expertResult.value.title, 180),
      state: cleanText(expertResult.value.state, 20),
      comments: Number(expertResult.value.comments) || 0,
      updatedAt: cleanText(expertResult.value.updated_at, 40),
      url: "https://github.com/moh1442010-arch/smart-encyclopedias-platform/issues/27"
    } : null;
    const release = releaseResult.status === "fulfilled" ? {
      tag: cleanText(releaseResult.value.tag_name, 100),
      name: cleanText(releaseResult.value.name, 180),
      url: `https://github.com/moh1442010-arch/smart-encyclopedias-platform/releases/tag/${releaseTag}`,
      apk: (releaseResult.value.assets || []).filter(asset => asset.name === `AlMizan-Bakery-${cleanText(env.APP_VERSION || "2.8.3", 32)}-review.apk`).map(asset => ({
        name: asset.name, size: Number(asset.size) || 0,
        sha256: cleanText(asset.digest, 100),
        downloadUrl: typeof asset.browser_download_url === "string" && asset.browser_download_url.startsWith("https://github.com/") ? asset.browser_download_url : ""
      }))[0] || null
    } : null;
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS review_submissions (id TEXT PRIMARY KEY, created_at TEXT NOT NULL, reviewed_at TEXT, product TEXT NOT NULL, name TEXT NOT NULL, role TEXT, platform TEXT NOT NULL, version TEXT, device TEXT, os TEXT, test_area TEXT NOT NULL, result TEXT NOT NULL, severity TEXT, steps TEXT, rating TEXT NOT NULL, review_text TEXT NOT NULL, public_consent INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL DEFAULT 'pending')").run();
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS analytics_daily (visit_date TEXT NOT NULL, page_path TEXT NOT NULL, views INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(visit_date,page_path))").run();
    const reviewCounts = await env.DB.prepare("SELECT status,COUNT(*) AS total FROM review_submissions GROUP BY status").all();
    const analyticsRows = await env.DB.prepare("SELECT page_path,SUM(views) AS views,MAX(visit_date) AS last_seen FROM analytics_daily WHERE visit_date >= date('now','-29 days') GROUP BY page_path ORDER BY views DESC").all();
    const analyticsTotal = await env.DB.prepare("SELECT COALESCE(SUM(views),0) AS views FROM analytics_daily WHERE visit_date >= date('now','-29 days')").first();
    const reviewSummary = { pending: 0, approved: 0, rejected: 0 };
    for (const row of (reviewCounts.results || [])) if (Object.prototype.hasOwnProperty.call(reviewSummary, row.status)) reviewSummary[row.status] = Number(row.total) || 0;
    return json({
      generatedAt: new Date().toISOString(),
      githubAvailable: runsResult.status === "fulfilled",
      workflows: runs,
      expertFeedback: expert,
      release,
      customerReviews: { channel: "first_party_moderated_form", counts: reviewSummary, url: "https://moh1442010-arch.github.io/smart-encyclopedias-platform/reviews.html" },
      visitorAnalytics: { provider: "first_party_aggregate", integrated: true, totalViews30Days: Number(analyticsTotal && analyticsTotal.views) || 0, pages: analyticsRows.results || [], privacy: "aggregate-only-no-cookie-no-ip-storage" },
      serviceHealth: { healthEndpoint: "ok", signingReady, appVersion: cleanText(env.APP_VERSION || "2.8.3", 32) }
    });
  }

  if (url.pathname === "/diagnostics/admin-config" && request.method === "GET") {
    return json({
      adminPasswordConfigured: adminPassword(env).length >= 32,
      appVersion: cleanText(env.APP_VERSION || "2.8.3", 32)
    });
  }

  if (url.pathname === "/diagnostics/signing-config" && request.method === "GET") {
    return json({
      ...signingDiagnostics(env),
      privateKeyFormat: privateKeyFormat(env.LICENSE_PRIVATE_KEY_PKCS8_B64),
      appVersion: cleanText(env.APP_VERSION || "2.8.3", 32)
    });
  }

  if (url.pathname === "/diagnostics/signing-pair" && request.method === "GET") {
    try {
      await importPrivateKey(env);
      return json({ signingPairMatches: true, signingReady: true, appVersion: cleanText(env.APP_VERSION || "2.8.3", 32) });
    } catch (e) {
      const code = String(e && e.message || e);
      const allowedCodes = ["LICENSE_SIGNING_NOT_CONFIGURED", "LICENSE_PUBLIC_KEY_MISMATCH", "LICENSE_KEY_PAIR_MISMATCH", "LICENSE_PRIVATE_KEY_INVALID", "LICENSE_PUBLIC_KEY_INVALID"];
      return json({
        signingPairMatches: false,
        signingReady: false,
        error: allowedCodes.includes(code) ? code : "LICENSE_SIGNING_INTERNAL_ERROR",
        ...signingDiagnostics(env),
        privateKeyFormat: privateKeyFormat(env.LICENSE_PRIVATE_KEY_PKCS8_B64),
        appVersion: cleanText(env.APP_VERSION || "2.8.3", 32)
      }, 503);
    }
  }

  if (url.pathname === "/health" && request.method === "GET") {
    return json({ ok: true, service: "al-mizan-bakery-licensing", mode: "manual-payment-review" });
  }

  if (url.pathname === "/api/activate" && request.method === "POST") {
    let body;
    try { body = await request.json(); } catch { return json({ error: "INVALID_JSON" }, 400); }
    const code = cleanText(body.code, 32).toUpperCase().replace(/[^A-Z0-9]/g, "");
    const deviceId = cleanText(body.deviceId, 100);
    if (!/^[A-HJ-NP-Z2-9]{12}$/.test(code) || !validDevice(deviceId)) return json({ error: "INVALID_ACTIVATION_CODE" }, 400);
    if (!await allowActivationAttempt(request, env)) return json({ error: "ACTIVATION_RATE_LIMITED" }, 429);
    await ensureActivationCodeSchema(env);
    const codeHash = await activationCodeHash(code);
    const row = await env.DB.prepare("SELECT code_hash,device_id,activation_token,expires_at,redeemed_at FROM license_activation_codes WHERE code_hash=?").bind(codeHash).first();
    if (!row || row.redeemed_at) return json({ error: "ACTIVATION_CODE_INVALID_OR_USED" }, 404);
    if (Number(row.expires_at) > 0 && Math.floor(Date.now() / 1000) > Number(row.expires_at)) return json({ error: "ACTIVATION_CODE_EXPIRED" }, 410);
    if (!constantTimeEqual(row.device_id, deviceId)) return json({ error: "ACTIVATION_DEVICE_MISMATCH" }, 403);
    const redeemedAt = new Date().toISOString();
    const result = await env.DB.prepare("UPDATE license_activation_codes SET redeemed_at=? WHERE code_hash=? AND redeemed_at IS NULL AND device_id=?").bind(redeemedAt, codeHash, deviceId).run();
    if (!result.meta || result.meta.changes !== 1) return json({ error: "ACTIVATION_CODE_ALREADY_USED" }, 409);
    return json({ activationToken: row.activation_token, expiresAt: row.expires_at, message: "تم التحقق من الرمز." });
  }


  if (url.pathname === "/api/orders" && request.method === "POST") {
    let body;
    try { body = await request.json(); } catch { return json({ error: "INVALID_JSON" }, 400); }
    const customer = cleanText(body.customerName, 100);
    const contact = cleanText(body.contact, 80);
    const deviceId = cleanText(body.deviceId, 100);
    const plan = cleanText(body.plan, 20);
    const receiptRef = cleanText(body.receiptReference, 100);
    const requestedVersion = cleanText(body.appVersion, 32);
    const appVersion = cleanText(env.APP_VERSION || "2.8.3", 32);
    const previousAppVersion = cleanText(env.PREVIOUS_APP_VERSION || "2.8.1", 32);
    const orderAppVersion = requestedVersion || appVersion;
    if (customer.length < 2 || customer.length > 100 ||
        !/^[+0-9()\s-]{8,25}$/.test(contact) ||
        !/^[A-Za-z0-9\-_/]{4,100}$/.test(receiptRef) ||
        !validDevice(deviceId) || !PLANS[plan] ||
        (requestedVersion && requestedVersion !== appVersion && requestedVersion !== previousAppVersion)) {
      return json({ error: requestedVersion && requestedVersion !== appVersion && requestedVersion !== previousAppVersion ? "APP_VERSION_UNSUPPORTED" : "INVALID_FIELDS" }, 400);
    }
    if (!await allowOrderSubmission(request, env)) return json({ error: "ORDER_RATE_LIMITED" }, 429);
    const duplicate = await env.DB.prepare(
      "SELECT id FROM license_orders WHERE receipt_reference=? AND status IN ('pending','approved') LIMIT 1"
    ).bind(receiptRef).first();
    if (duplicate) return json({ error: "RECEIPT_REFERENCE_ALREADY_USED" }, 409);
    const id = crypto.randomUUID();
    const now = new Date().toISOString();
    await env.DB.prepare(
      "INSERT INTO license_orders(id,created_at,updated_at,customer_name,contact,device_id,plan,amount_sdg,receipt_reference,status,app_version) VALUES(?,?,?,?,?,?,?,?,?,?,?)"
    ).bind(id, now, now, customer, contact, deviceId, plan, PLANS[plan].amount, receiptRef, "pending", orderAppVersion).run();
    await audit(env, id, "order_created", "customer", "Payment requires manual verification; receipt reference recorded.");
    return json({ orderId: id, status: "pending", amountSdg: PLANS[plan].amount, message: "تم تسجيل الطلب. لن يصدر الترخيص قبل مراجعة الدفع." }, 201);
  }

  const statusMatch = url.pathname.match(/^\/api\/orders\/([0-9a-f-]{36})$/i);
  if (statusMatch && request.method === "GET") {
    const row = await env.DB.prepare(
      "SELECT id,created_at,plan,amount_sdg,status,app_version FROM license_orders WHERE id=?"
    ).bind(statusMatch[1]).first();
    if (!row) return json({ error: "ORDER_NOT_FOUND" }, 404);
    // Public status lookup never exposes customer details, reviewer notes, or activation tokens.
    return json({
      orderId: row.id, createdAt: row.created_at, plan: row.plan,
      amountSdg: row.amount_sdg, status: row.status, appVersion: row.app_version
    });
  }

  if (url.pathname === "/admin/signing-check" && request.method === "GET") {
    if (!await verifyAdminSession(request,env)) return json({error:"UNAUTHORIZED"},401);
    try {
      await importPrivateKey(env);
      return json({ ok: true, publicKeyMatchesApp: true, appVersion: cleanText(env.APP_VERSION || "2.8.3", 32) });
    } catch (e) {
      const code = String(e && e.message || e);
      const allowedCodes = ["LICENSE_SIGNING_NOT_CONFIGURED", "LICENSE_PUBLIC_KEY_MISMATCH", "LICENSE_KEY_PAIR_MISMATCH", "LICENSE_PRIVATE_KEY_INVALID", "LICENSE_PUBLIC_KEY_INVALID"];
      const safeCode = allowedCodes.includes(code) ? code : "LICENSE_SIGNING_INTERNAL_ERROR";
      return json({ ok: false, error: safeCode, diagnostic: { ...signingDiagnostics(env), privateKeyFormat: privateKeyFormat(env.LICENSE_PRIVATE_KEY_PKCS8_B64) } }, 503);
    }
  }

  if (url.pathname === "/admin/orders" && request.method === "GET") {
    if (!await verifyAdminSession(request,env)) {
      return json({ error: "UNAUTHORIZED" }, 401);
    }
    const status = url.searchParams.get("status") || "pending";
    if (!["pending", "approved", "rejected"].includes(status)) return json({ error: "INVALID_STATUS" }, 400);
    const rows = await env.DB.prepare(
      "SELECT id,created_at,customer_name,contact,device_id,plan,amount_sdg,receipt_reference,status,reviewer_note,app_version FROM license_orders WHERE status=? ORDER BY created_at DESC LIMIT 100"
    ).bind(status).all();
    return json({ orders: rows.results || [] });
  }

  const reviewMatch = url.pathname.match(/^\/admin\/orders\/([0-9a-f-]{36})\/(approve|reject)$/i);
  if (reviewMatch && request.method === "POST") {
    if(!sameOriginPost(request,url))return json({error:"INVALID_ORIGIN"},403);
    if (!await verifyAdminSession(request,env)) {
      return json({ error: "UNAUTHORIZED" }, 401);
    }
    const orderId = reviewMatch[1], action = reviewMatch[2];
    const order = await env.DB.prepare("SELECT * FROM license_orders WHERE id=?").bind(orderId).first();
    if (!order) return json({ error: "ORDER_NOT_FOUND" }, 404);
    if (order.status !== "pending") return json({ error: "ORDER_ALREADY_REVIEWED" }, 409);
    let body = {};
    try { body = await request.json(); } catch {}
    const note = cleanText(body.note, 500);
    if (action === "reject" && !note) return json({ error: "REJECTION_REASON_REQUIRED" }, 400);
    const now = new Date().toISOString();
    if (action === "reject") {
      const result = await env.DB.prepare("UPDATE license_orders SET status='rejected',updated_at=?,reviewed_at=?,reviewer_note=? WHERE id=? AND status='pending'")
        .bind(now, now, note || "لم يتم تأكيد الدفع.", orderId).run();
      if (!result.meta || result.meta.changes !== 1) return json({ error: "ORDER_ALREADY_REVIEWED" }, 409);
      await audit(env, orderId, "order_rejected", "admin", note);
      return json({ orderId, status: "rejected" });
    }
    let issued;
    try {
      issued = await issueToken(env, order.device_id, order.plan, order.app_version);
    } catch (e) {
      const code = String(e && e.message || e);
      const allowedCodes = ["LICENSE_SIGNING_NOT_CONFIGURED", "LICENSE_PUBLIC_KEY_MISMATCH", "LICENSE_KEY_PAIR_MISMATCH", "LICENSE_PRIVATE_KEY_INVALID", "LICENSE_PUBLIC_KEY_INVALID"];
      const safeCode = allowedCodes.includes(code) ? code : "LICENSE_SIGNING_INTERNAL_ERROR";
      return json({ error: safeCode, diagnostic: signingDiagnostics(env) }, 503);
    }
    const result = await env.DB.prepare("UPDATE license_orders SET status='approved',updated_at=?,reviewed_at=?,reviewer_note=?,activation_token=?,token_expires=? WHERE id=? AND status='pending'")
      .bind(now, now, note || "تمت مراجعة الدفع وإصدار الترخيص.", issued.token, issued.expires, orderId).run();
    // Concurrent admin requests must not issue multiple successful approvals for one order.
    if (!result.meta || result.meta.changes !== 1) return json({ error: "ORDER_ALREADY_REVIEWED" }, 409);
    let activationCode;
    try { activationCode = await issueShortActivationCode(env, order, issued.token, issued.expires); }
    catch (e) {
      await env.DB.prepare("UPDATE license_orders SET status='pending',activation_token=NULL,token_expires=NULL,updated_at=?,reviewed_at=NULL WHERE id=? AND status='approved'")
        .bind(new Date().toISOString(), orderId).run();
      await audit(env, orderId, "short_code_issue_failed", "admin", String(e && e.message || e));
      return json({ error: "SHORT_ACTIVATION_CODE_ISSUE_FAILED" }, 503);
    }
    await audit(env, orderId, "license_issued", "admin", "plan=" + order.plan + ";version=" + issued.appVersion + ";short_code=true");
    return json({ orderId, status: "approved", activationCode, expiresAt: issued.expires, appVersion: issued.appVersion });
  }

  const tokenMatch = url.pathname.match(/^\/admin\/orders\/([0-9a-f-]{36})\/token$/i);
  if (tokenMatch && request.method === "POST") {
    if (!sameOriginPost(request, url)) return json({ error: "INVALID_ORIGIN" }, 403);
    if (!await verifyAdminSession(request, env)) return json({ error: "UNAUTHORIZED" }, 401);
    let body = {};
    try { body = await request.json(); } catch { return json({ error: "INVALID_JSON" }, 400); }
    const note = cleanText(body.note, 500);
    if (note.length < 4) return json({ error: "RETRIEVAL_REASON_REQUIRED" }, 400);
    const order = await env.DB.prepare("SELECT id,status,device_id,plan,activation_token,token_expires,app_version FROM license_orders WHERE id=?").bind(tokenMatch[1]).first();
    if (!order) return json({ error: "ORDER_NOT_FOUND" }, 404);
    if (order.status !== "approved" || !order.activation_token) return json({ error: "LICENSE_NOT_ISSUED" }, 409);
    let refreshed;
    try { refreshed = await issueToken(env, order.device_id, order.plan, order.app_version); }
    catch (e) {
      const code = String(e && e.message || e);
      const allowedCodes = ["LICENSE_SIGNING_NOT_CONFIGURED", "LICENSE_PUBLIC_KEY_MISMATCH", "LICENSE_KEY_PAIR_MISMATCH", "LICENSE_PRIVATE_KEY_INVALID", "LICENSE_PUBLIC_KEY_INVALID"];
      return json({ error: allowedCodes.includes(code) ? code : "LICENSE_SIGNING_INTERNAL_ERROR" }, 503);
    }
    const saved = await env.DB.prepare("UPDATE license_orders SET activation_token=?,token_expires=?,updated_at=? WHERE id=? AND status='approved'")
      .bind(refreshed.token, refreshed.expires, new Date().toISOString(), order.id).run();
    if (!saved.meta || saved.meta.changes !== 1) return json({ error: "ORDER_STATE_CHANGED" }, 409);
    const activationCode = await issueShortActivationCode(env, order, refreshed.token, refreshed.expires);
    await audit(env, order.id, "short_activation_code_reissued", "admin", note + ";signed_token_refreshed=true");
    return json({ orderId: order.id, activationCode, expiresAt: refreshed.expires, appVersion: refreshed.appVersion });
  }

  return json({ error: "NOT_FOUND" }, 404);
}
export default {
  async fetch(request, env) {
    try {
      const response = await handle(request, env);
      return withCors(response, request, env);
    } catch (e) {
      // Never log or return secrets, tokens, or private key material.
      return json({ error: "INTERNAL_ERROR" }, 500);
    }
  }
};
