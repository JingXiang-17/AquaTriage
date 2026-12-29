# AquaTriage

Native Android app for campus infrastructure reporting, water conservation, and
flash-flood awareness at the University of Malaya. The product and UI
specifications are in [`essential_documents/PRD.md`](essential_documents/PRD.md),
[`essential_documents/NAVIGATION.md`](essential_documents/NAVIGATION.md), and
[`essential_documents/DESIGN.md`](essential_documents/DESIGN.md).

## Current progress

| Area | Status | Notes |
|---|---|---|
| Base app (General Module) | Working | SQLite auth, login/signup/reset with inline validation + shake, **Google Sign-In (one-tap)**, avatar upload, role-based shell with bottom nav, admin user management, custom droplet launcher icon. | (start your xml files naming convension with gm_)
| Module 1 — Smart Reporting | Working (AI backend live) | Camera capture, AI triage via Render proxy, duplicate check before submission, verification form, Firestore submission, offline fallback, queue bridge. | (start your xml files naming convension with m1_)
| Module 2 — Duplicate Detection & Priority | Working (in-memory queue) | Duplicate check wired into the reporting flow, me-too flow, admin queue tab with detail taps, tickets linked to Firestore reports. | (start your xml files naming convension with m2_)
| Module 3 — Tracking, Resolution & Offline | Working (Firestore) | Report detail, My Reports tab, community verification, admin resolve flow (after-repair photo), offline Room queue, background sync. | (start your xml files naming convension with m3_)
| Module 4 — Gamification & Impact Dashboard | Working (live Firestore data) | Rewards, Dashboard (osmdroid map), Admin Stats screens — all live tabs in the shell. | (start your xml files naming convension with m4_)
| Module 5 — Flood Prediction & Early Warning | Working (live server) | Hybrid forecast+report risk engine, student flood map with location dot + recenter, real FCM alerts via deployed Firebase Cloud Functions, 15-min background poll. | (start your xml files naming convension with m5_)
| Session persistence & loading polish | Working | Login button with spinner + fade, session restore on cold start (role + department remembered), shimmer skeletons on Queue / My Reports / Home recent reports, login self-heals missing user profiles. |

### Shared infrastructure — set up once, reused by every module

These are already done and **must not be set up again per module**:

| What | Status | Reused by |
|---|---|---|
| Firebase project `aquatriage` (Blaze, budget alert set) | Live | All modules |
| Firebase Auth providers (Email/Password, Google, Anonymous) | Enabled | Google Sign-In is tied to the registered debug SHA-1/SHA-256 fingerprints; add release-keystore fingerprints before publishing |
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
- Admin Manage Users reads and updates shared Firestore `users/{uid}` profiles,
  rather than the phone-local SQLite directory. Legacy local-only accounts are
  added to the shared directory when they next complete Firebase-backed sign-in.
- For the demo, the seeded `admin@example.com` Firebase Auth identity is the
  global bootstrap admin in Firestore rules even if its profile role is
  `student`; it can manage reports across departments as well as users. This
  fixed seed identity is demo-only; replace it with trusted role provisioning
  before production.
- **Google Sign-In (one-tap, done):** "Continue with Google" buttons on the
  login and signup screens (`GoogleSignInHelper` + `play-services-auth`).
  Firebase handles the account picker, token exchange and account creation;
  `AuthService.loginWithGoogle()` mirrors the Google account into the local
  user store so roles/reports/rewards keep working — first-time Google users
  become Students with a username generated from their email, existing users
  match by email. Debug SHA-1/SHA-256 are registered in the Firebase project;
  `google-services.json` was re-downloaded after registration.
- **Login/signup/reset UX rework (done):** every field validates inline as
  focus leaves it (`FieldValidator`) — red box via Material `errorEnabled` +
  a specific message under the field, never a lone toast. Invalid submits
  **shake** the offending fields (`Shake`, honours system disabled-animations).
  AuthService errors route to the specific offending field where mappable
  (e.g. "username taken" → the username field).
- **Auth screens redesigned to DESIGN.md §7** (`example_login.png`): gradient
  wash + corner waves, the real droplet logo (`essential_documents/logo.png`)
  with wordmark + UM subtitle, white login card (radius 24, soft shadow), icon
  fields, navy pill buttons, pinned JPPHB footer. Signup and Reset share the
  same shell.
- **Custom launcher icon (done):** all `ic_launcher` / `ic_launcher_round`
  densities plus the adaptive-icon foreground are generated from
  `essential_documents/logo.png` (droplet logo on transparent background);
  the old vector foreground and `.webp` placeholders were removed.
- **Profile tab redesigned** (approved mockup): avatar with camera-upload
  badge (system Photo Picker → private storage per user, letter fallback),
  name + `@username • role` header, Full name / Username (read-only) / Email
  fields with Save Changes, Change password as a collapsed text-tap revealing
  the three password fields (same inline validation + shake contract), and a
  red-outlined Log Out as the final destructive action.
- Invisible **anonymous Firebase session** (`FirebaseSession`): signed in on
  login/signup and every app start so modules 1/3 can tag and query "my
  reports" — never blocks or fails the local login.
- Role model: `Student` / `Admin`; the current user is available app-wide via
  `CoreApp.auth().getCurrentUser()`.
- **All five modules are wired into the shell.** `CoreApp.onCreate()` registers
  the registry; role-based tabs per NAVIGATION.md — Student: Home / Dashboard /
  My Reports / Rewards / Profile; Admin: Queue / Map (flood zone overview) /
  Stats / Profile / Admin. The temporary standalone launcher icons and preview
  activities (`PriorityDemoActivity`, `M4PreviewActivity`) are removed — one
  app icon.
- **Home is the hero page** (approved mockup): greeting chip ("Hello, X •
  Student"), two-tone display headline ("Spot a Leak. Report It. Save the
  Campus."), explainer, the hero illustration (`essential_documents/hero.png`),
  amber REPORT A WATER LEAK CTA launching Module 1, a Flood Watch status card
  (live risk badge + zone count from Module 5), and an expandable
  Recent-reports section (3 latest, taps open Report Detail).
- Admin tab includes user management (role toggles per user).
- Unit tests: `app/src/test/java/com/aquatriage/general_module/`.

**pending:**

- Migrate the Profile avatar to Firebase Storage when accounts go multi-device
  (currently local per device).
- Dark theme and a bundled display font (DESIGN.md §16 open questions).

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
- A success screen (`SubmissionSuccessFragment`) displays the report reference and `Pending` status; "View My Report" opens Module 3's Report Detail, and a Me Too upvote lands on an "Upvote recorded" variant.
- Offline reports are saved locally with Room. The analysis screen exposes fallback actions when offline.
- **Duplicate check wired in (NAVIGATION.md §4):** after AI triage returns a location, Module 2's `DuplicateCheckBottomSheet` offers Me Too / different issue before the verification form; Me Too deletes temp media and skips ticket creation.
- **Queue bridge:** a successful submission also creates a Module 2 ticket carrying the Firestore `reportId`, so new reports appear in the admin Queue tab.


**pending:**
- Replace the Module 1 local pending-report storage with Module 3’s shared Room queue, Local Report Dashboard, and background sync.
- Location-relevance ranking for the Home "Recent reports" list (currently recency only).
- Confirm the backend proxy endpoint and response format work with the live service. The Android client calls the proxy (`https://aquatriage-m1-backend-1.onrender.com/v1/report/triage`); Hugging Face Qwen2.5-VL and Google Gemini (`gemini-3.5-flash-lite`) processing are available on the backend.
- Add and verify the University of Malaya location registry used for OCR matching.
- Connect report data to Module 4’s AquaPoints and impact dashboard.
- Runtime-test final `SUBMIT REPORT` persistence in Firestore and Storage on a connected emulator or device.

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
  verification form. **Wired into the real reporting flow** (AI triage →
  duplicate gate → form), not just demo screens.
- Priority queue (`TicketPriorityQueue`, `PriorityCalculator`): tickets ranked
  by estimated water loss, department load, and me-too confirmations
  (`PriorityLevel` LOW/MEDIUM/HIGH/CRITICAL).
- Admin queue screen (`AdminQueueFragment`): filterable, sorted ticket list
  (`QueueFilter`, `QueueTicketAdapter`) with status chips — **live as the
  admin Queue tab**. Row taps open Module 3's Report Detail for tickets with a
  real report; sample tickets show a read-only summary dialog.
- **Reports → queue bridge:** Module 1 submissions create tickets via
  `InMemoryTicketRepository.save()` carrying the Firestore `reportId`; a
  successful admin resolve flips the linked ticket to Resolved.
- All data lives in `InMemoryTicketRepository` with sample tickets
  (`SampleTickets`) — resets when the app closes (prototype scope).
- Unit tests: `DuplicateCheckerTest`, `MeTooTest`, `PriorityCalculatorTest`,
  `QueueFilterTest`, `TicketPriorityQueueTest`.


**pending:**
- Route me-too confirmations to Module 4's AquaPoints.
- Back the repository with Firestore.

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
  offline (pending-sync) reports in one list — **live as the My Reports tab**,
  reachable from Home's Recent-reports section too.
- **Admin resolve wired in:** `AdminResolveBottomSheet` opens from an admin-only
  "Mark Resolved" button on Report Detail (after-repair photo required); the
  linked Module 2 queue ticket is flipped to Resolved on success.
- Offline queue: reports created without a connection are stored in a local
  Room database (`AquaTriageDatabase`, `OfflineReportDao`) and uploaded later
  by a background `WorkManager` job (`ReportSyncWorker`,
  `OfflineSyncScheduler`) — no manual refresh needed.
- Unit tests: model tests under `app/src/test/java/com/aquatriage/module3_tracking/`.


**pending:**
- Share the Room queue with Module 1's offline fallback (currently separate).

### Module 4

**implemented:**

- **Rewards** (`RewardsFragment`): AquaPoints balance and pending total
  calculated from the points log. Points come from the user's real reports in
  Firestore (+20 each: Pending until an admin verifies, then Credited), the
  user's own Module 5 flood tags (+15 each, through `FloodWatch`), and a +100
  welcome bonus, so there is one AquaPoints balance. A Me Too does not earn
  points (no new report). Unlockable titles (Water Watcher, Leak Hunter,
  Campus Guardian) are saved per user (`TitleStore`, on the device) and shown
  on the balance card and leaderboard, with a "more rewards coming soon" note.
- **Leaderboard**: the user's row shows their real name, @username, current
  title and earned points (spending on titles does not lower the rank).
- **Dashboard** (`CampusDashboardFragment`): KPI cards, faculty/college
  breakdown (grouped regardless of letter case) and map pins calculated from
  all Firestore reports; flood zones and risk come from Module 5
  (`FloodWatch`). Shows sample data, labelled "Sample data", until reports
  load, then "Live · N reports". The map is centred on the UM main campus,
  and the trend chart shows the team's goal of 3,000 L/day total water loss.
- **Admin Stats** (`AdminStatsFragment`): same report data as the Dashboard;
  resolved tickets and average repair days per receiving department. Repair
  time uses `resolvedAt` (falls back to `updatedAt` for older reports).
- Report times are read whether they are saved as a Firestore Timestamp
  (Module 1) or as millis (Module 3 offline sync).
- **Unit tests** (JUnit, 18): points totals, earned points, report points,
  weighted repair time, campus totals, report/department stats and current
  title, in `app/src/test/java/com/aquatriage/module4_gamification/`.
- All three screens are **live shell tabs** (Dashboard / Rewards for students,
  Stats for admins). The Dashboard also has a Flood Watch button into Module 5.
- **Tested with live data (29 Dec):** per-user Pending points for submitted
  reports, flood-tag points per account, and the live Dashboard count.
- Shared files (additions only): M4 strings, `aqua_success_tint` colour,
  the app colour theme in `themes.xml`, and the MPAndroidChart (JitPack) and
  osmdroid Gradle dependencies.

**pending:**
- Credited points and Admin Stats still to be tested with an admin account
  (the demo seed is recognized by email; department-scoped actions still need
  the matching `department` value in its Firestore profile).
- Flood tags are stored on each phone (Module 5), so flood-tag points do not
  follow the user to another phone.
- Other students on the leaderboard and the 8-week trend history are still
  sample data (no shared user list or saved history yet).
- Titles are saved on the device only; move to Firestore to sync across phones.

### Module 5

**implemented:**

**Screens** (all under `app/src/main/java/com/aquatriage/module5_flood/`, layouts prefixed `m5_`):

- **`FloodDashboardActivity`** - one screen, two role variants driven by the
  logged-in user (`CoreApp.auth()`), never both. Reached from Home's Flood
  Watch card, the Dashboard tab's Flood Watch button, and the admin Map tab:
  - *Student*: "You are here" hero card (live GPS, nearest zone, 3-hour
    forecast, risk badge), two 1-tap report buttons (Water Pooling / Drain
    Overflow), **campus flood map visible for students too** with a
    Google-Maps-style blue location dot, accuracy circle and a recenter
    button (zoom resets to street level), critical alert banner, recent
    observations, and a link to My Tags. Map taps never navigate — only the
    cards do.
  - *Admin*: weather/zone stat cards, the same osmdroid campus map with
    section 15 risk-coloured 300 m zone circles, zone list with risk badges,
    add-zone dialog (zone placed at the campus map centre - no typed
    coordinates), and terrain-suggested zones.
- **`FloodZonesOverviewFragment`** - the admin shell "Map" tab: zone list with
  live risk badges plus an Open Flood Map button into the dashboard.
- **`FloodZoneDetailActivity`** - toolbar with working up navigation, safety
  advice card, zone map with a **fixed centre pin**: drag the map to choose the
  report point (or "Use My GPS"), tag selector (Water Pooling / Drain
  Overflow), and an admin-only Validate/Clear zone control. Subscribes to the
  zone's FCM topic while open.
- **`FloodMyTagsActivity`** (student) - AquaPoints rewards card (credited +
  pending per FR-8; pending chip uses the §15 amber fill, distinct from the
  periwinkle risk badge), All/Pending/Credited filter chips, my-tags list, and
  the Recent FCM Push Alerts log with dispatch latency.
- **`FloodWatch`** - public read-only façade so the shell (Home Flood Watch
  card) can read zone risk without touching Module 5 internals.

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
refreshes weather, evaluates risk, and syncs to the server — scheduled
idempotently in `CoreApp.onCreate()` since the shell integration, so the Home
Flood Watch card stays fresh without opening the dashboard.

- 27 unit tests across risk maths, forecast handling, low-lying selection,
  FR-8 auto-confirmation, and terrain extraction
  (`app/src/test/java/com/aquatriage/module5_flood/`).


**pending:**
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

The real launcher is the General Module's `LoginActivity` — the app installs
with a single icon and every module is reachable from the shell. Report a
fault (Module 1) opens from Home's CTA; the flood dashboard (Module 5) opens
from Home's Flood Watch card, the Dashboard tab, and the admin Map tab.

## Recent session changes (Dec 2026)

- **Withdraw / unsubmit**: students can withdraw pending reports (Module 1) and pending flood tags (Module 5); hard delete including Storage media and queue ticket. Withdraw is restricted to the reporter's own still-pending submissions.
- **Admin queue**: Firestore-backed live queue (all reports, cross-device), approve (→ VERIFIED), reject (→ REJECTED with a mandatory reason shown to the student), status transitions, Rejected filter, per-side clear of rejected tickets (student clear and admin clear are independent flags).
- **Flood tags**: admin verify tick per pending tag, admin-only note field surfaced as the 4th advice bullet, reporting card hidden for admins.
- **Shimmer loading**: `ShimmerRowView` skeleton with left-to-right sweep on Queue, My Reports and Home recent reports while Firestore listeners load.
- **Login polish**: spinner + fade on LOG IN during authentication; reporter login self-heals a missing `users/{uid}` profile while the built-in demo admin is not created as a student; logout also signs out Firebase.
- **Session persistence**: role and department stored on successful login; cold starts restore straight into the correct shell (Firebase session persists for real accounts).
- **Fires tore rules** (`server/firestore.rules`): `users/{uid}` profiles, report status transitions, withdraw deletes — deploy with `firebase deploy --only firestore:rules`.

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
