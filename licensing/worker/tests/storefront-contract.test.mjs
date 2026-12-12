import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";

const portal = readFileSync(new URL("../../../store/license.html", import.meta.url), "utf8");
const worker = readFileSync(new URL("../src/index.js", import.meta.url), "utf8");
const config = readFileSync(new URL("../wrangler.toml", import.meta.url), "utf8");

test("license portal targets the deployed bakery licensing Worker hostname", () => {
  assert.match(portal, /https:\/\/al-mizan-bakery-licensing\\.moh1442010\\.workers\\.dev\/api\/orders/);
  assert.doesNotMatch(portal, /mohammedmustafa\\.workers\\.dev/);
});

test("license portal default release version matches the Worker release version", () => {
  const portalVersion = portal.match(/const RELEASE_APP_VERSION="(\d+\.\d+\.\d+)"/)?.[1];
  const workerVersion = config.match(/^APP_VERSION\s*=\s*"(\d+\.\d+\.\d+)"/m)?.[1];
  assert.ok(portalVersion, "portal release version is declared");
  assert.equal(portalVersion, workerVersion);
  assert.match(portal, /id="releaseVersion"/);
  assert.match(portal, /document\.getElementById\("releaseVersion"\)\.textContent=version/);
  assert.match(worker, /requestedVersion !== appVersion/);
});
