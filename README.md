# AquaTriage

## Executive Summary

AquaTriage is a native Android application for reporting campus infrastructure
problems, coordinating repairs, rewarding community participation, and sharing
flash-flood risk information at the University of Malaya. The app is built in
Java with XML layouts and Material Components. Its five feature modules are
integrated into role-based student and admin experiences, with Firebase-backed
reporting, tracking, points, and flood-observation services.

**Current status (29 December 2026):** the debug build and all 118 unit tests
pass. The main reporting, repair, rewards, campus-dashboard, and flood flows
are implemented. Live-service readiness still depends on verifying the target
Firebase configuration, deployed rules/functions, and connected-device
behavior.

## Current Progress

| Area | Implemented |
|---|---|
| Core app and accounts | Student/admin shell, Firebase-backed account roles, profile editing, session handling, and admin user management. |
| Module 1 - Smart Reporting | In-app photo/video capture, location capture, AI-assisted triage, editable verification, duplicate-check handoff, report submission, and an offline path. |
| Module 2 - Priority Queue | Duplicate and "Me Too" flows, report prioritization, and a Firestore-backed admin queue that reflects report status. |
| Module 3 - Tracking and Resolution | Report details and status history, community verification, admin resolution, and a Room/WorkManager offline sync path. |
| Module 4 - AquaPoints and Impact | Shared Firestore points/transaction data, student and admin leaderboards, campus dashboard, and admin statistics. Students see the top five plus their own rank when outside that group; admins can expand the profile previews with See all. |
| Module 5 - Flood Warning | Flood observations with local caching and Firestore synchronization, weather-based zone risk, map and zone management, and Firebase Cloud Functions/FCM integration source. |

### Recent progress

- Added a five-entry preview and **See all / Show less** control to both admin
  user management and the admin AquaPoints leaderboard.
- Limited the student leaderboard to the top five plus the student's own
  correctly numbered rank, without duplicating the row when already in the top
  five.
- Polished native navigation and loading motion, made shimmer respect hidden
  views and disabled system animations, and improved map/photo accessibility.
- Moved report-photo compression off the UI thread and tightened flood
  notification permission handling.
- Implemented global real-time flood observation synchronization (`reporterName`), application-wide nearby toasts (`FloodGlobalMonitor` & `FloodNearbyToast`) with a 10s countdown bar and confirm action across any screen, sorted "All Flood Reports" view (distance then time), and global admin zone safety notes sync (`floodZoneNotes`).

## Verification Snapshot

| Check | Result |
|---|---|
| `:app:assembleDebug` | Passed |
| `:app:testDebugUnitTest` | 118 tests passed, 0 failures |
| `:app:lintDebug` | Passed with 0 errors; 215 warnings remain |
| Admin profile preview | Emulator confirmed both See all controls expand and change to Show less. |

The emulator was offline during the latest UI check, so live Firestore
leaderboard seeding and cross-device synchronization were not verified in that
run. A successful local build or unit-test run does not by itself verify
Firebase rules, credentials, external services, or Cloud Functions deployment.

## Technology

- Android: Java, XML layouts, Material Components; minimum API 26.
- Firebase: Authentication, Cloud Firestore, Cloud Storage, and Cloud
  Messaging.
- Offline and background work: Room and WorkManager.
- Reporting: CameraX, location services, Retrofit, and OkHttp.
- Maps and visualization: osmdroid and MPAndroidChart.
- Flood services: Open-Meteo forecasts and Firebase Cloud Functions.

## Build and Run

Open the repository in Android Studio, allow Gradle sync to finish, and run the
`app` configuration on an Android 8.0+ emulator or device.

On Windows, build and verify from the repository root:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
```

Firebase-backed features require valid project configuration, Authentication
providers, Firestore rules, and (for server flood alerts) deployed Cloud
Functions. Keep project credentials and private keys out of source control and
documentation. The AI triage service is configured through the app's
`ai_proxy_base_url` resource.

## Repository Layout

```text
app/src/main/java/com/aquatriage/
  General_Module/       Authentication, shared shell, profile, and utilities
  module1_reporting/    AI-assisted report capture and submission
  module2_priority/     Duplicate handling and priority queue
  module3_tracking/     Report lifecycle, offline storage, and sync
  module4_gamification/ AquaPoints, leaderboards, dashboard, and admin stats
  module5_flood/        Flood observations, risk, maps, and alerts
app/src/main/res/       XML layouts, drawables, strings, and design tokens
app/src/test/           JVM unit tests organized by feature
server/functions/       Flood risk and notification Cloud Functions
server/firestore.rules  Shared Firestore security rules
essential_documents/    Product, navigation, and visual specifications
```

## Outstanding Validation

- Verify authentication, report submission, role permissions, and points
  synchronization against the intended connected Firebase project.
- Confirm Firestore rules and Cloud Functions are deployed to that project;
  validate real FCM delivery and the alert-latency target on a Play Services
  device.
- Calibrate flood risk weights and thresholds against real rainfall and
  campus observations.
- Validate offline-to-online report and flood-tag synchronization across
  multiple devices.

See [`essential_documents/PRD.md`](essential_documents/PRD.md),
[`essential_documents/NAVIGATION.md`](essential_documents/NAVIGATION.md), and
[`essential_documents/DESIGN.md`](essential_documents/DESIGN.md) for product
requirements, user flows, and visual guidance. Cloud Function source is under
[`server/functions/`](server/functions/).
