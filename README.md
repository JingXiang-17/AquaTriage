# AquaTriage

Native Android app for campus infrastructure reporting, water conservation, and
flash-flood awareness at the University of Malaya. The product and UI
specifications are in [`essential_documents/PRD.md`](essential_documents/PRD.md),
[`essential_documents/NAVIGATION.md`](essential_documents/NAVIGATION.md), and
[`essential_documents/DESIGN.md`](essential_documents/DESIGN.md).

## Current progress

| Area | Status | Notes |
|---|---|---|
| Base app (General Module) | Working | SQLite auth, login/signup/reset, role-based shell with bottom nav, admin user management. | (start your xml files naming convension with gm_)
| Module 1 — Smart Reporting | Working (AI backend live) | Camera capture, AI triage via Render proxy, verification form, Firestore submission, offline fallback. | (start your xml files naming convension with m1_)
| Module 2 — Duplicate Detection & Priority | Prototype (in-memory) | Duplicate check bottom sheet, priority queue, me-too flow, admin queue. | (start your xml files naming convension with m2_)
| Module 3 — Tracking, Resolution & Offline | Working (local data) | Report detail, My Reports, offline Room queue, background sync, admin resolve flow. | (start your xml files naming convension with m3_)
| Module 4 — Gamification & Impact Dashboard | Prototype (fake data) | Rewards, Dashboard (osmdroid map), Admin Stats screens. | (start your xml files naming convension with m4_)
| Module 5 — Flood Prediction & Early Warning | Feature-complete prototype (live server) | Hybrid forecast+report risk engine, low-lying terrain detection, real FCM alerts via deployed Firebase Cloud Functions. | (start your xml files naming convension with m5_)

### Shared infrastructure — set up once, reused by every module

These are already done and **must not be set up again per module**:

| What | Status | Reused by |
|---|---|---|
| Firebase project `aquatriage` (Blaze, budget alert set) | Live | All modules |
| `app/google-services.json` + google-services Gradle plugin | Wired | Whole app — any module can use FirebaseAuth / Firestore / Storage / FirebaseMessaging directly |
| Firestore database + `server/firestore.rules` | Live | All modules (new collections = edit the shared rules file, re-deploy once) |
| Cloud Functions (`server/functions`): `floodRiskSync`, `dispatchFloodAlert` | Deployed | Currently Module 5; other modules add functions to the same file and re-deploy once |
| **Module 1 AI backend proxy** (`https://aquatriage-m1-backend-1.onrender.com/v1/report/triage`) | Live | **Any module** needing image/video understanding — see the model note under Module 1 |
| Render-hosted backend (Module 1) | Live | Can host more endpoints for other modules |

The AI model note: the backend uses **general-purpose multimodal models**
(Hugging Face Qwen2.5-VL and Google Gemini `gemini-3.5-flash-lite`). They are
**not water-leak-specific** — the water/fault specialisation lives only in the
triage endpoint's prompt. Any module can reuse the same proxy and models with
its own prompt (e.g. "classify this drain-overflow photo"), or add a new
endpoint to the same Render service.

### Base app (General Module)

**implemented:**

- SQLite-backed authentication (`AuthService` + `SqliteUserRepository`):
  login, signup (always Student role), password reset, stay-logged-in sessions
  (`PrefsSessionStore`). A default admin is seeded (username `admin`).
- Role model: `Student` / `Admin` with `Role.atLeast()` checks; the current
  user is available app-wide via `CoreApp.auth().getCurrentUser()`.
- App shell: `LoginActivity` (launcher) routes to `MainActivity` — a
  bottom-navigation shell with Home, Profile, and an admin-only Admin tab
  (`ModuleRegistry.visibleFor(role)` filters by module `minRole`).
- Admin tab includes user management (role toggles per user).
- Module registration point for future shell wiring lives in
  `CoreApp.onCreate()`; modules 1–5 each still have temporary standalone
  launcher entries until they are wired into the shell.
- Unit tests: `app/src/test/java/com/aquatriage/general_module/`.

**pending:**

- Wire the other modules into the shell and remove their temporary launcher
  icons.
- Login/signup UX rework (see next step).

**next step (General Module team — login and signup UX):**

- Research login/signup UX properly: study how real apps that require
  signup/login handle their forms.
- **Validate inline as the user moves between fields, not only on submit.**
  Example: typing just "c" in the email field and moving to the next field must
  be flagged immediately — currently it is only blocked at submission.
- **Do not block submission silently.** When a field is invalid:
  - mark that field with a **red box** (Material `errorEnabled` +
    `boxStrokeErrorColor` on its `TextInputLayout`),
  - show the specific **error message underneath the field** (e.g. "Enter a
    valid email address"),
  - a toast or generic text prompt alone is not enough.
- Apply this to every field on the Login, Signup, and Reset Password screens.

### Module 1

**implemented:**

- Java reporting flow is under `app/src/main/java/com/aquatriage/module1_reporting/`.
- CameraX captures a door-sign photo (`DoorSignCameraFragment`) and a fault video (`FaultVideoCameraFragment`) in the app, with preview and retake steps (`MediaPreviewFragment`).
- GPS coordinates are collected through the location helper (`FusedLocationProviderClient`).
- Retrofit and OkHttp (`AiApiService`, configured with 30-second timeouts) send the multipart photo, video, latitude, and longitude to the configured AI backend proxy on Render (`https://aquatriage-m1-backend-1.onrender.com/v1/report/triage`).
- The AI processing screen (`AIProcessingFragment`) displays staged progress and an 8-second timeout prompt.
- The verification form (`VerificationFormFragment`) presents editable report details, including location (faculty, building, room), fault category, flow class, receiving department, and description; estimated water loss is displayed as read-only.
- If AI analysis returns data, the form is pre-filled. If analysis fails, the user can continue to the form with AI details unavailable.
- Firebase Auth, Storage, and Firestore code handles the reporter identity, media uploads, and report document submission.
- A success screen (`SubmissionSuccessFragment`) displays the report reference and `Pending` status.
- Offline reports are saved locally with Room. The analysis screen exposes fallback actions when offline.
- The app build completed successfully with `app:assembleDebug`.


**pending:**
- Connect duplicate detection and the “Me Too / This is a different issue” flow to Module 2.
- Replace the Module 1 local pending-report storage with Module 3’s shared Room queue, Local Report Dashboard, and background sync.
- Connect the report reference to Module 3’s case-tracking screens.
- Confirm the backend proxy endpoint and response format work with the live service. The Android client calls the proxy (`https://aquatriage-m1-backend-1.onrender.com/v1/report/triage`); Hugging Face Qwen2.5-VL and Google Gemini (`gemini-3.5-flash-lite`) processing are available on the backend.
- Add and verify the University of Malaya location registry used for OCR matching.
- Connect report data to Module 4’s AquaPoints and impact dashboard.
- Runtime-test final `SUBMIT REPORT` persistence in Firestore and Storage on a connected emulator or device.

**next step: connect the reporting flow to the General Module's shell.**
  Register the module in `CoreApp.onCreate()` and launch `ReportingActivity`
  from the shell instead of its temporary launcher icon.

### APIs and libraries used by Module 1

- **CameraX:** in-app photo and video capture.
- **Google Play Services Location:** `FusedLocationProviderClient` for coordinates.
- **Retrofit and OkHttp:** multipart request to the AI backend proxy.
- **Hugging Face Qwen2.5-VL and Google Gemini (`gemini-3.5-flash-lite`):** called by the Render FastAPI backend proxy for fault analysis and door-sign OCR; the Android client does not call these APIs directly.

> **Model note (reusable):** Qwen2.5-VL and Gemini are **general-purpose
> vision-language models, not water-leak-specific models.** The water/fault
> behaviour comes entirely from the `/v1/report/triage` prompt. Any module can
> reuse the same Render proxy and models with a different prompt — e.g. Module 5
> could classify flood-tag photos, or Module 3 could verify after-repair photos.
> Add a new endpoint to the same Render service rather than standing up a new
> backend.
- **Firebase Auth, Storage, and Firestore:** reporter identity, media storage, and report persistence.
- **Room:** local storage for pending reports.

### Module 2

**implemented:**

- Duplicate check (`DuplicateChecker` + `DuplicateCheckBottomSheet`): when a
  student reports, the app compares against open tickets and offers the
  "Me Too / This is a different issue" flow before opening Module 1's
  verification form.
- Priority queue (`TicketPriorityQueue`, `PriorityCalculator`): tickets ranked
  by estimated water loss, department load, and me-too confirmations
  (`PriorityLevel` LOW/MEDIUM/HIGH/CRITICAL).
- Admin queue screen (`AdminQueueFragment`): filterable, sorted ticket list
  (`QueueFilter`, `QueueTicketAdapter`) with status chips.
- All data lives in `InMemoryTicketRepository` with sample tickets
  (`SampleTickets`) — resets when the app closes (prototype scope).
- Temporary standalone entry: `PriorityDemoActivity` (second launcher icon).
- Unit tests: `DuplicateCheckerTest`, `MeTooTest`, `PriorityCalculatorTest`,
  `QueueFilterTest`, `TicketPriorityQueueTest`.


**pending:**
- Wire the duplicate check into Module 1's real submission flow (currently the
  demo screens only).
- Route me-too confirmations to Module 4's AquaPoints.
- Plug into the shells and remove `PriorityDemoActivity`.

**next step: back the repository with Firestore.**
  Reuse the existing `aquatriage` Firebase project — no new setup (see the
  shared-infrastructure table). Swap `InMemoryTicketRepository` for a
  Firestore-backed implementation behind the existing `TicketRepository`
  interface.

### Module 3

**implemented:**

- Report tracking (`ReportDetailActivity`, `CaseTrackingRepository`): a
  submitted report's timeline and status (Open / In Progress / Resolved /
  Reopened) with status chips and media.
- My Reports (`MyReportsFragment` + adapters): the reporter's submitted and
  offline (pending-sync) reports in one list.
- Offline queue: reports created without a connection are stored in a local
  Room database (`AquaTriageDatabase`, `OfflineReportDao`) and uploaded later
  by a background `WorkManager` job (`ReportSyncWorker`,
  `OfflineSyncScheduler`) — no manual refresh needed.
- Admin resolve flow (`AdminResolveBottomSheet`): admins mark tickets
  Resolved and must attach an after-repair photo first.
- Unit tests: model tests under `app/src/test/java/com/aquatriage/module3_tracking/`.


**pending:**
- Share the Room queue with Module 1's offline fallback (currently separate).
- Plug into the shells.

**next step: wire report detail deep-links from Module 1's submission screen.**
  `SubmissionSuccessFragment` already shows the reference; tapping it should
  open `ReportDetailActivity`.

### Module 4

**implemented:**

- **Rewards** (`RewardsFragment`): AquaPoints balance and pending total
  (calculated from the points log), unlockable titles (Water Watcher, Leak
  Hunter, Campus Guardian) shown on the balance card and leaderboard, a
  "more rewards coming soon" note, points log with Pending / Credited chips,
  and Students / Faculty leaderboards.
- **Dashboard** (`CampusDashboardFragment`): KPI cards, 8-week water-loss trend
  chart (MPAndroidChart), campus map with defect pins and flood risk zones
  (OpenStreetMap via osmdroid), and faculty/college breakdown.
- **Admin Stats** (`AdminStatsFragment`): water lost, water saved, average
  repair time, and department leaderboard (same departments as Module 2).
- **Unit tests** (JUnit): points totals, weighted repair time, campus totals,
  and current title, in `app/src/test/java/com/aquatriage/module4_gamification/`.
- All fake data is in `M4FakeData`. `M4PreviewActivity` is a temporary screen
  for testing until the shells exist.
- Shared files (additions only): M4 strings, `aqua_success_tint` colour,
  preview activity in the manifest, and the MPAndroidChart (JitPack) and
  osmdroid Gradle dependencies.
- How to open the M4 screens: `Run → Edit Configurations → + → Android App`,
  set Launch to `Specified Activity` → `M4PreviewActivity`, then run.


**pending:**
- Save unlocked titles per user (needs backend).
- Show the current title on the General module's Profile page.
- Auto-credit points when reports or flood tags are validated; agree point
  values with Modules 2, 3, and 5.
- Replace placeholder map coordinates and the 3,000 L/day chart target with
  real values.
- Admin Map (shared with Module 5).
- Plug the three screens into the shells and remove `M4PreviewActivity`. The
  shell should keep tab state when switching tabs.
- Dialogs show purple until `themes.xml` sets `colorPrimary` (shared theme).

**next step: replace `M4FakeData` with Firestore queries.**
  The Firebase project is already live — no new setup. Points can then be
  shared with Module 5's pending/credited flood-tag points.

### Module 5

**implemented:**

**Screens** (all under `app/src/main/java/com/aquatriage/module5_flood/`, layouts prefixed `m5_`):

- **`FloodDashboardActivity`** (temporary launcher entry) - one screen, two
  role variants driven by the logged-in user (`CoreApp.auth()`), never both:
  - *Student*: gradient-background "You are here" card (live GPS, nearest zone,
    3-hour forecast, risk badge), two 1-tap report buttons (Water Pooling /
    Drain Overflow), critical alert banner, recent observations, and a link to
    My Tags.
  - *Admin*: weather/zone stat cards, osmdroid campus map with section 15
    risk-coloured 300 m zone circles, zone list with risk badges, add-zone
    dialog (zone placed at the campus map centre - no typed coordinates), and
    terrain-suggested zones.
- **`FloodZoneDetailActivity`** - toolbar with working up navigation, safety
  advice card, zone map with a **fixed centre pin**: drag the map to choose the
  report point (or "Use My GPS"), tag selector (Water Pooling / Drain
  Overflow), and an admin-only Validate/Clear zone control. Subscribes to the
  zone's FCM topic while open.
- **`FloodMyTagsActivity`** (student) - AquaPoints rewards card (credited +
  pending per FR-8), All/Pending/Credited filter chips, my-tags list, and the
  Recent FCM Push Alerts log with dispatch latency.

**Hybrid warning engine (FR-7):**

- `OpenMeteoClient` fetches current precipitation **and the next 3 hours of
  forecast** (mm/hr + probability) per zone; no API key needed.
- Risk score = rainfall forecast term (x 1.5 for low-lying zones - terrain
  data shows rain accumulates there) + crowd report density; probability
  contributes when forecast rain is light. Thresholds: < 15 Low, 15-29
  Elevated, >= 30 Critical (section 15 tokens, icon + text + colour, never
  colour alone).
- Evaluated on every weather refresh **and** every report submission, so a
  report surge can itself trigger an alert.

**Low-lying detection (no campus surveying needed):**

- `FloodTerrainExplorer` scans a 9x9 SRTM elevation grid over campus via the
  free OpenTopodata API, finds local minima / points >= 4 m below the campus
  median, and offers them in the admin "Suggest low-lying zones" dialog -
  suggested zones carry `lowLying = true` with their measured terrain depth.
- Two seeded zones are flagged low-lying (Jalan Lingkungan Budi, Pusat Sukan
  Field).
- When a student reports near (within 250 m) a low-lying zone other than the
  nearest, a "did you mean this place?" dialog routes the report to the
  higher-risk zone.

**Rewards (FR-8):** +15 AquaPoints per tag, credited when an admin validates
it or 2+ reports land within 100 m of each other, whichever first; unawarded
points show as Pending.

**Server + FCM (deployed, live):**

- `server/functions/index.js` (Firebase Cloud Functions, Blaze plan):
  `floodRiskSync` (HTTP, 10 req/min per client rate limit) computes zone risk
  and writes `floodZones` docs; a Firestore trigger dispatches **real
  high-priority FCM messages** to `zone-<id>` topic subscribers on a critical
  breach and logs dispatch latency to `floodAlertLog` (NFR-3 evidence).
  A scheduled `pollZoneWeather` function (every 15 min) fetches Open-Meteo
  forecasts server-side so alerts fire even when nobody has the app open -
  deploy it with `firebase deploy --only functions`.
- Setup guide: `server/README_SERVER.md`. The app's `FloodServerSync` uploads
  zone risk on every weather refresh (endpoint in
  `FloodServerSync.SERVER_URL`); `FloodFcmService` receives pushes, posts the
  heads-up notification, and records end-to-end latency.
- Verified in the field: the deployed function logs `FCM alert dispatched
  ... latencyMillis: 289-323`, well inside the 30 s NFR-3 budget.
- App-side Firebase is wired (google-services plugin + firebase-messaging).
  FCM delivery works on Play-Services devices; the stock emulator's topic
  delivery can be unreliable - test pushes on a real phone.

**Data and storage:** local SharedPreferences store (v3 schema) with 6 seeded
UM zones (with safety advice) and sample observations; zones/observations/
forecasts/alerts persist across restarts. The reporting geofence is
intentionally unrestricted in the demo (100 m validation removed).

**Background weather:** `FloodWeatherJobService` (15-minute JobScheduler)
refreshes weather, evaluates risk, and syncs to the server.

- 27 unit tests across risk maths, forecast handling, low-lying selection,
  FR-8 auto-confirmation, and terrain extraction
  (`app/src/test/java/com/aquatriage/module5_flood/`).


**pending:**
- Wire Module 5 into the General module's shell (`CoreApp.modules()`) and
  remove the temporary launcher entry - a shell-integration decision for the
  team.
- Calibrate the risk weights, forecast window, and Low/Elevated/Critical
  thresholds against real rainfall events (current values are illustrative).
- Replace the SRTM-90 m terrain shortlist with surveyed low-lying spots when
  available; the 90 m grid misses small drain-level depressions.
- Optional photos on flood tags (FR-8 media path).
- Share the AquaPoints store with Module 4's gamification (currently each
  module tracks points separately; agree point values and a shared ledger).
- Cross-user observation sharing in Firestore (reports currently stay
  on-device; only zone risk syncs to the server).
- Emulator FCM topic delivery is unreliable - verify push alerts on a real
  Play-Services device.

**Next step (owner: whoever holds the Firebase login): run**
  `firebase deploy --only functions` once** so the scheduled `pollZoneWeather`
  poller goes live — alerts then fire every 15 minutes with no app open. This
  reuses the already-deployed project; it is a deployment, not a setup.

## Shared files and contribution notes

Each feature should keep its screens and logic in its own package under
`app/src/main/java/com/aquatriage/` (for example, `module5_flood`). Keep
feature-specific layouts in `app/src/main/res/layout/` and name them with a
feature prefix, such as `m5_activity_flood_module.xml` or
`m5_item_flood_zone.xml`.

These resources/configuration are shared by the whole app:

| Shared file/location | How to use it |
|---|---|
| `app/src/main/res/values/strings.xml` | **Add user-facing text for every module here**, not as hard-coded text in Java or layouts. Use unique feature prefixes (`flood_`, `report_`, `tracking_`, etc.); use `<plurals>` for count-dependent text. |
| `app/src/main/res/values/colors.xml` | Shared design tokens from `DESIGN.md`. Reference tokens; do not introduce module-specific raw hex colours. |
| `app/src/main/res/values/themes.xml` | App-wide Material theme and shared styles. Coordinate changes that affect all screens. |
| `app/src/main/AndroidManifest.xml` | Shared app entry point, activities, services, and permissions. Add only what your feature needs and request runtime permissions in context. |
| `app/build.gradle.kts` and `gradle/libs.versions.toml` | Shared dependencies and versions. Coordinate additions; avoid duplicate dependency declarations. |
| `app/src/main/java/com/aquatriage/core/` | Place code here only when it is genuinely shared by multiple features. Avoid depending on another module's internal implementation. |

The real launcher is the General Module's `LoginActivity` (the shell exists).
Modules 1, 2, 4, and 5 still carry temporary standalone launcher icons for
module-by-module testing; wire each into `CoreApp.modules()` and remove its
launcher entry when its shell integration is finalized.

## Build and tests

Run the app from Android Studio, or build and run the unit tests on Windows:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```


Unit tests live under `app/src/test/java/com/aquatriage/` per module:
`general_module/`, `module1_reporting/`, `module2_priority/`,
`module3_tracking/`, `module4_gamification/`, and `module5_flood/`.

## Module 5 server

The Firebase Cloud Functions backend (zone risk sync + FCM alert dispatch) is
documented in [`server/README_SERVER.md`](server/README_SERVER.md), including
the one-time setup and deploy steps.
