# RAQMOON CORE — Owner Platform

Status: Phase 1 implementation scaffold. Not deployed. Not production-ready.

## Ownership model
- The owner console is a private first-party application. Customers never receive its credentials or UI.
- RAQMOON CORE is a separate control plane for product registry, releases, customer identities, licenses, device seats, and audit events.
- Each customer application embeds a small client cell. The cell contains public verification material and a product-specific app ID only. It never contains the owner's API token or any private signing key.
- Customer operational databases remain isolated per product/tenant. The control plane stores entitlements and device registrations, not bakery/factory accounting ledgers.

## Current implementation slice
- Added an independent Cloudflare Worker API under `raqmoon-core/worker`.
- Added a new D1 schema under `raqmoon-core/migrations`; it does not mutate the legacy bakery licensing D1 database.
- Owner endpoints use a dedicated `CORE_OWNER_TOKEN` secret (minimum 40 characters).
- Public update metadata is read-only. Releases enter as drafts and require an authenticated publish action.
- Release metadata records SHA-256 and detached signature. Clients must verify both before installing; the API does not install APKs.
- No live resources have been created, no secrets have been configured, and no deployment has occurred.

## First application migration
The bakery license service remains authoritative for existing bakery licenses during the compatibility period. Do not move or invalidate existing tokens. The next migration step must add a product-specific adapter and verify the current bakery public key and all previously issued tokens before any cutover.

## Required deployment configuration
Create a new D1 database and apply migrations. Configure `CORE_OWNER_TOKEN` as a Cloudflare Worker secret. Configure release-signing verification keys separately from app-license signing keys. Do not reuse or upload private keys into Git.

## Planned vertical slices
1. Owner authentication and product registry.
2. Release upload/metadata, detached signature verification, staged publication and rollback.
3. License issuance, renewal, revocation and device seats with idempotency.
4. Bakery cell adapter preserving legacy license validation.
5. Private Android owner app consuming owner-only API.
6. Client SDK/cell for Android and Windows, offline grace policy and update verification.
7. Migration rehearsal, integration tests, security review and controlled deployment.
