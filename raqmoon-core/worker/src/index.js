const JSON_HEADERS = { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" };
const APP_ID_RE = /^[a-z][a-z0-9-]{2,63}$/;
const VERSION_RE = /^\d+\.\d+\.\d+(?:[-+][0-9A-Za-z.-]+)?$/;
const SHA256_RE = /^[a-f0-9]{64}$/i;
const encoder = new TextEncoder();
function json(data, status = 200) { return new Response(JSON.stringify(data), { status, headers: JSON_HEADERS }); }
function clean(value, max = 240) { return typeof value === "string" ? value.trim().slice(0, max) : ""; }
function constantTimeEqual(a, b) {
  const x = encoder.encode(String(a)), y = encoder.encode(String(b)); let diff = x.length ^ y.length;
  for (let i = 0; i < Math.max(x.length, y.length); i++) diff |= (x[i] || 0) ^ (y[i] || 0);
  return diff === 0;
}
function authorized(request, env) {
  const expected = typeof env.CORE_OWNER_TOKEN === "string" ? env.CORE_OWNER_TOKEN : "";
  const supplied = request.headers.get("authorization") || "";
  return expected.length >= 40 && supplied.startsWith("Bearer ") && constantTimeEqual(supplied.slice(7), expected);
}
function parseVersion(value) { const m = String(value).match(/^(\d+)\.(\d+)\.(\d+)(?:[-+].*)?$/); return m ? m.slice(1, 4).map(Number) : null; }
function compareVersions(a, b) {
  const x = parseVersion(a), y = parseVersion(b); if (!x || !y) return 0;
  for (let i = 0; i < 3; i++) if (x[i] !== y[i]) return x[i] > y[i] ? 1 : -1;
  return 0;
}
function decodeBase64Url(value) {
  const normalized = String(value || "").replace(/-/g, "+").replace(/_/g, "/");
  const padded = normalized + "=".repeat((4 - normalized.length % 4) % 4);
  const raw = atob(padded), out = new Uint8Array(raw.length);
  for (let i = 0; i < raw.length; i++) out[i] = raw.charCodeAt(i);
  return out;
}
async function verifyReleaseSignature(env, release) {
  const keyValue = clean(env.CORE_RELEASE_PUBLIC_KEY_SPKI_B64, 4096);
  if (!keyValue) throw new Error("RELEASE_VERIFICATION_KEY_NOT_CONFIGURED");
  let key;
  try {
    const raw = Uint8Array.from(atob(keyValue), c => c.charCodeAt(0));
    key = await crypto.subtle.importKey("spki", raw, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]);
  } catch { throw new Error("RELEASE_VERIFICATION_KEY_INVALID"); }
  const canonical = "raqmoon-release-v1\n" + release.app_id + "\n" + release.version + "\n" + release.sha256 + "\n" + release.download_url;
  const valid = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, decodeBase64Url(release.signature), encoder.encode(canonical));
  if (!valid) throw new Error("RELEASE_SIGNATURE_INVALID");
}
async function audit(db, action, targetType, targetId, detail = {}) {
  await db.prepare("INSERT INTO core_audit(audit_id,actor,action,target_type,target_id,detail_json,created_at) VALUES(?,?,?,?,?,?,?)")
    .bind(crypto.randomUUID(), "owner", action, targetType, targetId, JSON.stringify(detail), new Date().toISOString()).run();
}
async function handle(request, env) {
  if (!env.CORE_DB) return json({ error: "CORE_DATABASE_NOT_CONFIGURED" }, 503);
  const url = new URL(request.url);
  if (request.method === "GET" && url.pathname === "/health") return json({ ok: true, service: "raqmoon-core", apiVersion: "1.0.0" });

  const updateMatch = url.pathname.match(/^\/v1\/apps\/([a-z][a-z0-9-]{2,63})\/updates$/);
  if (request.method === "GET" && updateMatch) {
    const appId = updateMatch[1], current = clean(url.searchParams.get("current"), 40);
    const channel = clean(url.searchParams.get("channel") || "stable", 12);
    if (!VERSION_RE.test(current) || !["stable", "beta"].includes(channel)) return json({ error: "INVALID_UPDATE_QUERY" }, 400);
    const app = await env.CORE_DB.prepare("SELECT app_id,status FROM core_apps WHERE app_id=?").bind(appId).first();
    if (!app || app.status !== "active") return json({ error: "APP_NOT_AVAILABLE" }, 404);
    const release = await env.CORE_DB.prepare("SELECT version,version_code,min_supported_version,download_url,sha256,signature,notes_ar,notes_en,mandatory,published_at FROM core_releases WHERE app_id=? AND status='published' AND channel=? ORDER BY published_at DESC LIMIT 1").bind(appId, channel).first();
    if (!release || compareVersions(release.version, current) <= 0) return json({ updateAvailable: false, currentVersion: current });
    return json({ updateAvailable: true, release });
  }

  if (url.pathname.startsWith("/v1/owner/")) {
    if (!authorized(request, env)) return json({ error: "UNAUTHORIZED" }, 401);
    if (request.method === "GET" && url.pathname === "/v1/owner/apps") {
      const rows = await env.CORE_DB.prepare("SELECT app_id,display_name,platform,package_id,status,created_at,updated_at FROM core_apps ORDER BY created_at DESC").all();
      return json({ apps: rows.results || [] });
    }
    if (request.method === "POST" && url.pathname === "/v1/owner/apps") {
      let body; try { body = await request.json(); } catch { return json({ error: "INVALID_JSON" }, 400); }
      const appId = clean(body.appId, 64), name = clean(body.displayName, 120), platform = clean(body.platform, 20), packageId = clean(body.packageId, 180);
      if (!APP_ID_RE.test(appId) || name.length < 2 || !["android", "windows", "web", "multi"].includes(platform)) return json({ error: "INVALID_APP_FIELDS" }, 400);
      if (platform === "android" && !/^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+$/.test(packageId)) return json({ error: "INVALID_PACKAGE_ID" }, 400);
      const now = new Date().toISOString();
      try {
        await env.CORE_DB.prepare("INSERT INTO core_apps(app_id,display_name,platform,package_id,status,created_at,updated_at) VALUES(?,?,?,?,?,?,?)").bind(appId, name, platform, packageId || null, "active", now, now).run();
      } catch { return json({ error: "APP_ID_ALREADY_EXISTS" }, 409); }
      await audit(env.CORE_DB, "app.created", "app", appId, { platform });
      return json({ ok: true, appId }, 201);
    }
    if (request.method === "POST" && url.pathname === "/v1/owner/releases") {
      let body; try { body = await request.json(); } catch { return json({ error: "INVALID_JSON" }, 400); }
      const appId = clean(body.appId, 64), version = clean(body.version, 40), channel = clean(body.channel || "stable", 12);
      const urlValue = clean(body.downloadUrl, 1000), sha256 = clean(body.sha256, 64), signature = clean(body.signature, 2048);
      const notesAr = clean(body.notesAr, 4000), notesEn = clean(body.notesEn, 4000), minVersion = clean(body.minSupportedVersion || "", 40);
      if (!APP_ID_RE.test(appId) || !VERSION_RE.test(version) || (minVersion && !VERSION_RE.test(minVersion)) ||
          !["stable", "beta", "internal"].includes(channel) || !/^https:\/\//i.test(urlValue) || !SHA256_RE.test(sha256) || signature.length < 32)
        return json({ error: "INVALID_RELEASE_FIELDS" }, 400);
      const app = await env.CORE_DB.prepare("SELECT app_id FROM core_apps WHERE app_id=? AND status='active'").bind(appId).first();
      if (!app) return json({ error: "APP_NOT_AVAILABLE" }, 404);
      const id = crypto.randomUUID(), now = new Date().toISOString();
      try {
        await env.CORE_DB.prepare("INSERT INTO core_releases(release_id,app_id,version,channel,min_supported_version,download_url,sha256,signature,notes_ar,notes_en,mandatory,status,created_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)")
          .bind(id, appId, version, channel, minVersion || null, urlValue, sha256.toLowerCase(), signature, notesAr, notesEn, body.mandatory === true ? 1 : 0, "draft", now).run();
      } catch { return json({ error: "RELEASE_ALREADY_EXISTS" }, 409); }
      await audit(env.CORE_DB, "release.created", "release", id, { appId, version, channel });
      return json({ ok: true, releaseId: id, status: "draft" }, 201);
    }
    const publishMatch = url.pathname.match(/^\/v1\/owner\/releases\/([0-9a-f-]{36})\/publish$/i);
    if (request.method === "POST" && publishMatch) {
      const id = publishMatch[1], release = await env.CORE_DB.prepare("SELECT * FROM core_releases WHERE release_id=? AND status='draft'").bind(id).first();
      if (!release) return json({ error: "RELEASE_NOT_DRAFT" }, 409);
      try { await verifyReleaseSignature(env, release); }
      catch (error) {
        const code = String(error && error.message || "");
        return json({ error: ["RELEASE_VERIFICATION_KEY_NOT_CONFIGURED", "RELEASE_VERIFICATION_KEY_INVALID", "RELEASE_SIGNATURE_INVALID"].includes(code) ? code : "RELEASE_SIGNATURE_CHECK_FAILED" }, 422);
      }
      const now = new Date().toISOString();
      const result = await env.CORE_DB.prepare("UPDATE core_releases SET status='published',published_at=? WHERE release_id=? AND status='draft'").bind(now, id).run();
      if (!result.meta || result.meta.changes !== 1) return json({ error: "RELEASE_STATE_CONFLICT" }, 409);
      await audit(env.CORE_DB, "release.published", "release", id);
      return json({ ok: true, releaseId: id, status: "published" });
    }
    if (request.method === "GET" && url.pathname === "/v1/owner/audit") {
      const rows = await env.CORE_DB.prepare("SELECT audit_id,action,target_type,target_id,detail_json,created_at FROM core_audit ORDER BY created_at DESC LIMIT 100").all();
      return json({ events: rows.results || [] });
    }
    return json({ error: "OWNER_ROUTE_NOT_FOUND" }, 404);
  }
  return json({ error: "NOT_FOUND" }, 404);
}
export default { fetch: handle };
