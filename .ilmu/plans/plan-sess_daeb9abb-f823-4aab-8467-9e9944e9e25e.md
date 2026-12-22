# Post-Deploy Plan — Activate Real FCM in Module 5

## Prerequisite check (done)
- `app/google-services.json` present, package `com.aquatriage`, project `aquatriage` ✓
- Server functions deployed (user confirms) ✓
- Needed: google-services plugin, firebase-messaging dep, FCM service, server URL

## Step 1 — Gradle wiring (needs your approval per AGENTS.md, granted in this flow)
- `gradle/libs.versions.toml`: add `googleServices = "4.4.2"` version + plugin entry `google-services = { id = "com.google.gms.google-services", version.ref = "googleServices" }`
- Root `build.gradle.kts`: register the plugin `alias(libs.plugins.google.services) apply false`
- `app/build.gradle.kts`: apply the plugin + add `implementation("com.google.firebase:firebase-messaging")` (uses the existing 35.3.0 BOM, no new version pin)
- This makes `google-services.json` actually load. Note: the file is already gitignored? — check and add to `.gitignore` if not (it contains project IDs, safe to commit for class projects but I'll follow repo convention).

## Step 2 — App-side FCM client (all in `module5_flood/`)
- New `FloodFcmService.java` extends `FirebaseMessagingService`: `onMessageReceived` posts the same high-priority local notification the local dispatcher uses (reusing `FloodAlertDispatcher`'s channel + style), records the alert + **end-to-end latency** (breachAt in message data vs. receive time) into the store's alert log — that's the real NFR-3 measurement.
- `onNewToken`: logs the token (future per-user targeting; topic delivery needs no token).
- Manifest: register the service with the `com.google.firebase.MESSAGING_EVENT` intent filter (Module 5-scoped addition).
- `FloodZoneDetailActivity.onCreate`: `FirebaseMessaging.getInstance().subscribeToTopic("zone-" + zoneId)`; unsubscribe in `onDestroy`. Users viewing a zone get that zone's alerts.
- Dashboard also subscribes to the **critical-zone topic** of the current most-critical zone so background alerts arrive without opening detail (subscribes on risk render when banner is visible).

## Step 3 — Turn on the server sync
- Set `FloodServerSync.SERVER_URL` to the deployed URL (user pastes it after deploy; format `https://asia-southeast1-aquatriage.cloudfunctions.net/floodRiskSync`).
- Optionally I test it first with one `curl` POST from the plan-approved shell to verify the function responds and a zone doc lands in Firestore (I can't see Firestore, but the HTTP response `{"ok":true,...}` proves the pipeline).

## Step 4 — Optional: scheduled server weather polling
Current design: the app pushes weather to the server (works, but only while the app runs). Better for "warn users even when the app is closed": add a **scheduled function** (every 15 min) on the server that fetches Open-Meteo for the 6 seeded zones itself and writes risk docs — then critical alerts reach subscribed devices with nobody opening the app. This is a `functions.pubSub.schedule` addition to `server/functions/index.js` with the zone list stored in a Firestore `floodZoneCatalog` collection. I'll build it as part of this step since the zones are static seeds (reads them from a one-time seed write; `firebase deploy` again needed).

## Step 5 — Verify end-to-end
1. `./gradlew :app:assembleDebug` + unit tests (should stay green — FCM additions are additive)
2. Emulator: install, open dashboard → forecast loads → check `adb logcat` for `FirebaseMessaging` token + topic subscribe success
3. `curl` the sync endpoint with a synthetic CRITICAL zone payload (high rainfall numbers)
4. Watch the emulator screen for the actual FCM push notification to render within seconds — the true NFR-3 test
5. Screenshot as evidence

## Files touched
- `gradle/libs.versions.toml`, root + app `build.gradle.kts` (gradle — user approved this work in the current flow)
- `module5_flood/FloodFcmService.java` (new), `FloodZoneDetailActivity`, `FloodDashboardActivity`, `FloodServerSync` (URL)
- `AndroidManifest.xml` (service entry)
- `server/functions/index.js` (scheduled weather poller, step 4)
- Re-deploy server needed after step 4 (`firebase deploy --only functions`)

No commits unless asked.