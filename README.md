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
| Module 4 — Gamification & Impact Dashboard | In progress | Rewards, Dashboard (KPIs, trend chart, campus map, faculty breakdown), and Admin Stats prototyped on fake data; see below. | (start your xml files naming convension with m4_)
| Module 5 — Flood Prediction & Early Warning | Partial prototype | Client-side weather, zone, observation, and score features are implemented; see below. | (start your xml files naming convension with m5_)

### Module 4: implemented

- Rewards screen (`RewardsFragment`) with XML layouts for the screen, reward
  row, points-log row, leaderboard row, and voucher dialog.
- AquaPoints balance card showing the credited balance and the pending total.
  Both totals are calculated from the points log, not stored separately.
- Rewards catalog (RecyclerView) with the three NAVIGATION.md §3.1 rewards.
  Rewards the user cannot afford are disabled and greyed out.
- Redeem flow: confirmation dialog, a negative credited transaction added to
  the points log, and a voucher dialog with a single-use style code
  (`AQUA-XXXX`) and issue timestamp.
- Points log, newest first, with Pending / Credited chips using the
  DESIGN.md §14.10 colours.
- Leaderboards with a Students | Faculty / College toggle, sorted by points.
  The top three are badged and the current user's row is highlighted.
- Campus Water Dashboard screen (`CampusDashboardFragment`) with three KPI
  cards (estimated water lost in L/day, water saved in L, active defects) and
  a faculty/college breakdown list sorted by water lost, with progress bars.
  Water lost and active defects are calculated from the breakdown rows.
- Water lost trend chart on the Dashboard (MPAndroidChart line chart, last 8
  weeks) with direct data labels, a dashed target line, and a screen-reader
  description. The latest point always matches the water-lost KPI. The 3,000
  L/day target is a prototype value.
- Campus map on the Dashboard (OpenStreetMap via osmdroid, no API key) with
  active defect pins (tap for estimated L/day) and 300 m flood risk circles
  coloured and labelled Low / Elevated / Critical (DESIGN.md §15). Includes the
  required OpenStreetMap attribution and map lifecycle handling. All map
  coordinates are rough placeholders near UM, not verified locations.
- Admin Stats screen (`AdminStatsFragment`) with water lost, water saved, and
  a weighted average repair time, plus a department leaderboard ranked by tickets 
  resolved (the same three departments as Module 2: JPPHB, Faculty Facilities, Kolej 
  Kediaman). Fake data for all Module 4 screens is kept in one class,
  `M4FakeData`, to be replaced when Firestore is connected.
- Temporary `M4PreviewActivity` with a Dashboard | Rewards | Admin switcher for
  testing Module 4 screens until the main shells exist. Run it with an Android
  Studio run configuration that launches this activity; the app launcher is
  unchanged.
- Shared-file additions only: `rewards_`, `dashboard_`, `admin_stats_`, and
  `m4_preview_` strings in `strings.xml`, `aqua_success_tint` (`#E1F2EA`,
  DESIGN.md §14.10) in `colors.xml`, and the preview activity entry in
  `AndroidManifest.xml`.   Gradle: JitPack repository (limited to `com.github.PhilJay`) in
  `settings.gradle.kts`, and MPAndroidChart and osmdroid in
  `libs.versions.toml` and `app/build.gradle.kts`.

### Module 4: pending

- All data is fake and resets when the app restarts or the preview switches
  screens. Connect Firestore for transactions, rewards, leaderboards, and
  dashboard totals once Firebase is set up (depends on the base module).
- Voucher codes are not checked for uniqueness and redemptions are not saved;
  this needs the backend/Firestore.
- Automatic crediting of AquaPoints when an admin validates a report or flood
  tag, and point values for Me Too and repair confirmations (PRD lists these
  but does not define them; DESIGN.md §16 open question). Depends on Modules
  2, 3, and 5.
- Replace placeholder map coordinates with the verified location registry and
  flood zones (DESIGN.md §17). Tapping a flood zone should open Module 5's
  `FloodAlertDetailActivity` once it exists.
- Agree the real water-loss target with the group (the chart uses 3,000 L/day
  as a placeholder).
- Shared Admin Map (with Module 5).
- Plug `RewardsFragment` and `CampusDashboardFragment` into the student/staff
  shell, and `AdminStatsFragment` into the admin shell; then remove
  `M4PreviewActivity`.
- Dialog buttons show Material purple because `themes.xml` has no
  `colorPrimary` yet (shared theme, not Module 4).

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
