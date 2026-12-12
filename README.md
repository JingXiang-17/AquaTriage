# AquaTriage

Native Android app for campus infrastructure reporting, water conservation, and
flash-flood awareness at the University of Malaya. The product and UI
specifications are in [`essential_documents/PRD.md`](essential_documents/PRD.md),
[`essential_documents/NAVIGATION.md`](essential_documents/NAVIGATION.md), and
[`essential_documents/DESIGN.md`](essential_documents/DESIGN.md).

## Current progress

| Area | Status | Notes |
|---|---|---|
| Base app | Placeholder | Authentication, profiles, and student/staff/admin shells are not implemented. | (start your xml files naming convension with mg_)
| Module 1 — Smart Reporting | Not started | Package placeholder only. | (start your xml files naming convension with m1_)
| Module 2 — Duplicate Detection & Priority | Not started | Package placeholder only. | (start your xml files naming convension with m2_)
| Module 3 — Tracking, Resolution & Offline | Not started | Package placeholder only. | (start your xml files naming convension with m3_)
| Module 4 — Gamification & Impact Dashboard | Prototype (fake data) | Rewards, Dashboard, and Admin Stats screens; see below. | (start your xml files naming convension with m4_)
| Module 5 — Flood Prediction & Early Warning | Partial prototype | Client-side weather, zone, observation, and score features are implemented; see below. | (start your xml files naming convension with m5_)

### Module 4: implemented

- **Rewards** (`RewardsFragment`): AquaPoints balance and pending total
  (calculated from the points log), rewards catalog, redeem flow with voucher
  code, points log with Pending / Credited chips, and Students / Faculty
  leaderboards.
- **Dashboard** (`CampusDashboardFragment`): KPI cards, 8-week water-loss trend
  chart (MPAndroidChart), campus map with defect pins and flood risk zones
  (OpenStreetMap via osmdroid), and faculty/college breakdown.
- **Admin Stats** (`AdminStatsFragment`): water lost, water saved, average
  repair time, and department leaderboard (same departments as Module 2).
- **Unit tests** (JUnit): points totals, weighted repair time, campus totals,
  and voucher codes, in `app/src/test/java/com/aquatriage/module4_gamification/`.
- All fake data is in `M4FakeData`. `M4PreviewActivity` is a temporary screen
  for testing until the shells exist.
- Shared files (additions only): M4 strings, `aqua_success_tint` colour,
  preview activity in the manifest, and the MPAndroidChart (JitPack) and
  osmdroid Gradle dependencies.
- How to open the M4 screens: `Run → Edit Configurations → + → Android App`,
  set Launch to `Specified Activity` → `M4PreviewActivity`, then run.

### Module 4: pending

- Replace fake data with Firestore (needs Firebase from the General module).
- Save redemptions and check voucher codes are unique (needs backend).
- Auto-credit points when reports or flood tags are validated; agree point
  values with Modules 2, 3, and 5.
- Replace placeholder map coordinates and the 3,000 L/day chart target with
  real values.
- Admin Map (shared with Module 5).
- Plug the three screens into the shells and remove `M4PreviewActivity`. The
  shell should keep tab state when switching tabs.
- Dialogs show purple until `themes.xml` sets `colorPrimary` (shared theme).

### Module 5: implemented

- XML screen, zone-card, and add-zone dialog layouts.
- User-configurable flood zones, stored locally on the device.
- Current precipitation from Open-Meteo, which does not require an API key.
- Foreground refresh plus an Android scheduled background refresh (15-minute
  interval; actual execution is subject to Android scheduling and network
  availability).
- Water Pooling and Drain Overflow tags. The app requests location in context,
  checks the 100 m reporting geofence, and saves accepted observations locally.
- Prototype score combining rainfall and observations inside each zone radius.
  The current weights are both `1`; they are illustrative, not calibrated.

### Module 5: pending

- **First: collect and add verified UM flood-zone names and coordinates.** No
  campus zones are bundled; add-zone is provided for setup.
- Decide and validate the risk weights, time window for counting observations,
  and thresholds for Low / Elevated / Critical risk.
- Connect a shared backend and Firebase/FCM for cross-device observations and
  targeted alerts. These are currently not connected; reports stay on the
  device.
- Add the flood alert detail/map experience and alert dispatch.
- Add optional photos and FR-8 AquaPoints validation/crediting. This depends on
  the relevant media and rewards/backend work.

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

The manifest currently launches the Module 5 screen because the app shells and
authentication are still placeholders. When the base navigation is implemented,
route users through the appropriate shell instead.

## Build and tests

Run the app from Android Studio, or build and run the unit tests on Windows:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

Module 5 unit tests are under `app/src/test/java/com/aquatriage/module5_flood/`.
