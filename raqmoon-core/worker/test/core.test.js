import test from "node:test";
import assert from "node:assert/strict";
import worker from "../src/index.js";

function fakeDb() {
  const calls = [];
  return {
    calls,
    prepare(sql) {
      return {
        values: [],
        bind(...values) { this.values = values; return this; },
        async first() {
          calls.push({ type: "first", sql, values: this.values });
          if (sql.includes("FROM core_apps")) return { app_id: this.values[0], status: "active" };
          return null;
        },
        async all() { calls.push({ type: "all", sql }); return { results: [] }; },
        async run() { calls.push({ type: "run", sql, values: this.values }); return { meta: { changes: 1 } }; }
      };
    }
  };
}
const token = "owner-test-token-".padEnd(48, "x");
const env = () => ({ CORE_DB: fakeDb(), CORE_OWNER_TOKEN: token });

test("health endpoint is public and identifies core service", async () => {
  const response = await worker.fetch(new Request("https://core.test/health"), env());
  assert.equal(response.status, 200);
  assert.equal((await response.json()).service, "raqmoon-core");
});
test("owner routes reject requests without the owner bearer token", async () => {
  const response = await worker.fetch(new Request("https://core.test/v1/owner/apps"), env());
  assert.equal(response.status, 401);
});
test("owner can list the product registry", async () => {
  const e = env();
  const response = await worker.fetch(new Request("https://core.test/v1/owner/apps", {
    headers: { authorization: "Bearer " + token }
  }), e);
  assert.equal(response.status, 200);
  assert.deepEqual((await response.json()).apps, []);
});
test("invalid Android package identifiers are rejected", async () => {
  const response = await worker.fetch(new Request("https://core.test/v1/owner/apps", {
    method: "POST",
    headers: { authorization: "Bearer " + token, "content-type": "application/json" },
    body: JSON.stringify({ appId: "sample-app", displayName: "Sample", platform: "android", packageId: "not valid" })
  }), env());
  assert.equal(response.status, 400);
  assert.equal((await response.json()).error, "INVALID_PACKAGE_ID");
});
test("valid app registration writes registry and audit rows", async () => {
  const e = env();
  const response = await worker.fetch(new Request("https://core.test/v1/owner/apps", {
    method: "POST",
    headers: { authorization: "Bearer " + token, "content-type": "application/json" },
    body: JSON.stringify({ appId: "bakery-android", displayName: "Al-Mizan Bakery", platform: "android", packageId: "com.example.bakery" })
  }), e);
  assert.equal(response.status, 201);
  assert.equal((await response.json()).appId, "bakery-android");
  assert.equal(e.CORE_DB.calls.filter(x => x.type === "run").length, 2);
});
