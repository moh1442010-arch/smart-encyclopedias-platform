-- RAQMOON CORE v1
-- Independent control-plane schema. Does not alter legacy bakery license tables.
PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS core_apps (
  app_id TEXT PRIMARY KEY,
  display_name TEXT NOT NULL,
  platform TEXT NOT NULL CHECK(platform IN ('android','windows','web','multi')),
  package_id TEXT,
  status TEXT NOT NULL DEFAULT 'active' CHECK(status IN ('active','suspended','archived')),
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS core_releases (
  release_id TEXT PRIMARY KEY,
  app_id TEXT NOT NULL REFERENCES core_apps(app_id),
  version TEXT NOT NULL,
  version_code INTEGER,
  channel TEXT NOT NULL DEFAULT 'stable' CHECK(channel IN ('stable','beta','internal')),
  min_supported_version TEXT,
  download_url TEXT NOT NULL,
  sha256 TEXT NOT NULL,
  signature TEXT NOT NULL,
  notes_ar TEXT NOT NULL DEFAULT '',
  notes_en TEXT NOT NULL DEFAULT '',
  mandatory INTEGER NOT NULL DEFAULT 0 CHECK(mandatory IN (0,1)),
  status TEXT NOT NULL DEFAULT 'draft' CHECK(status IN ('draft','published','withdrawn')),
  created_at TEXT NOT NULL,
  published_at TEXT,
  UNIQUE(app_id, version, channel)
);

CREATE INDEX IF NOT EXISTS idx_core_releases_app_status
ON core_releases(app_id, status, channel, published_at DESC);

CREATE TABLE IF NOT EXISTS core_customers (
  customer_id TEXT PRIMARY KEY,
  display_name TEXT NOT NULL,
  contact TEXT NOT NULL DEFAULT '',
  status TEXT NOT NULL DEFAULT 'active' CHECK(status IN ('active','suspended')),
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS core_licenses (
  license_id TEXT PRIMARY KEY,
  app_id TEXT NOT NULL REFERENCES core_apps(app_id),
  customer_id TEXT NOT NULL REFERENCES core_customers(customer_id),
  plan_code TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'pending' CHECK(status IN ('pending','active','expired','suspended','revoked')),
  starts_at TEXT,
  expires_at TEXT,
  max_devices INTEGER NOT NULL DEFAULT 1 CHECK(max_devices > 0),
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_core_licenses_app_customer
ON core_licenses(app_id, customer_id, status);

CREATE TABLE IF NOT EXISTS core_devices (
  device_id TEXT PRIMARY KEY,
  license_id TEXT NOT NULL REFERENCES core_licenses(license_id),
  device_fingerprint_hash TEXT NOT NULL,
  app_version TEXT NOT NULL DEFAULT '',
  last_seen_at TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'active' CHECK(status IN ('active','blocked','released')),
  UNIQUE(license_id, device_fingerprint_hash)
);

CREATE TABLE IF NOT EXISTS core_audit (
  audit_id TEXT PRIMARY KEY,
  actor TEXT NOT NULL,
  action TEXT NOT NULL,
  target_type TEXT NOT NULL,
  target_id TEXT NOT NULL,
  detail_json TEXT NOT NULL DEFAULT '{}',
  created_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_core_audit_created ON core_audit(created_at DESC);
