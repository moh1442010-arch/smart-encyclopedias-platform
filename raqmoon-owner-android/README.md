# RAQMOON Owner Android App

Standalone private Android application for the product owner. It is not part of the customer bakery APK.

## Current first slice
- Connects to the RAQMOON CORE owner API over HTTPS.
- Stores the owner bearer token encrypted with Android Keystore AES-GCM.
- Lists registered products and registers a new product.
- The owner token is entered by the owner at setup and is never compiled into the APK.

## Build
From this directory, use Gradle 8.11+ with JDK 17:
`gradle assembleDebug`

The GitHub Actions workflow builds the APK for verification. Debug builds are for owner-side review only, not customer distribution.

## Current limitations
- No customer license issuance/renewal/revocation UI yet.
- No release upload wizard or APK signature generation UI yet.
- The default Worker URL is a placeholder until the separate CORE service is provisioned.
- Do not configure or deploy production secrets until the owner has created the new D1 database and reviewed the service configuration.
