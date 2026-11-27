# AquaTriage — NAVIGATION.md

> Navigation and user-flow source of truth for AquaTriage (Android Java + XML).
> Aligned with `PRD.md` and `DESIGN.md` (§13–§16). This file is the source of truth for screen transitions, role guards, bottom navigation destinations, and back-stack rules; visual specs belong in `DESIGN.md`, and product behavior and thresholds belong in `PRD.md`.

---

## 1. Global Routing & Entry Architecture

### 1.1 Launch & Session Routing (`SplashActivity`)
On app launch, `SplashActivity` displays the AquaTriage stacked logo lockup (`@drawable/logo_lockup` on `#F9FBFD`), initializes Room SQLite (`AquaTriageDatabase`), and checks Firebase Auth (`FirebaseAuth.getInstance().getCurrentUser()`):

1. **No Active Session (First-Time or Signed-Out User):** Navigate to **`LoginActivity`**.
2. **Active Session + Unverified Email (`!user.isEmailVerified()`):**
   * Route to **`LoginActivity`** with an inline verification banner and a **Resend Verification Email** action.
3. **Active Session + Verified Email:**
   * Fetch the user profile and `admin_allowlist` entry from Firestore (or use the cached role and Admin access grant if offline):
     * `STUDENT` → clear back stack and launch **`MainActivity`** (**Student / Staff Shell**).
     * `STAFF` whose `@um.edu.my` email exists in Firestore `admin_allowlist` → clear back stack and launch **`AdminMainActivity`** (**Admin Shell**).
     * Other `STAFF` accounts → clear back stack and launch **`MainActivity`** (**Student / Staff Shell**).

Request runtime permissions only when the user first uses the feature that needs them, after a brief in-context rationale (`DESIGN.md` §13). Do not block sign-in or app launch on camera, location, or notification permissions.

### 1.2 Role Assignment Rules (Registration & Login)
* **Login Screen (`LoginActivity`) — Prototype Role Toggle:**
  * Features a **Student | Staff** segmented toggle at the top of the card (`DESIGN.md` §6) so evaluators can switch between Student and Staff/Admin test modes during prototype demos while updating email domain hints (`@siswa.um.edu.my` vs. `@um.edu.my`).
  * There is no separate "Admin" tab on the login screen; logging in with an `@um.edu.my` Staff account listed in Firestore `admin_allowlist` routes automatically to `AdminMainActivity`.
* **Sign-Up Screen (`RegisterActivity`) — Domain & Allowlist Validation:**
  * `@siswa.um.edu.my` → automatically assigned `role = STUDENT`.
  * `@um.edu.my` → assigned `role = STAFF`; if the email matches Firestore `admin_allowlist/{email}`, also store its `assignedDepartment` (`JPPHB`, `FACULTY_FSKTM`, or `KOLEJ_KK10`) and grant access to the Admin Shell.
  * Any other email domain → rejected inline with `"Use a valid UM email (@siswa.um.edu.my or @um.edu.my)"`.
* **Sign-Up Requirements:**
  * UM Email, Password (with visibility toggle), Confirm Password (must match), and mandatory Firebase email verification link sent on submit.

---

## 2. Authentication & Onboarding Flow

**Path:** `SplashActivity` → `LoginActivity` / `RegisterActivity` → `MainActivity` (Student/Staff) OR `AdminMainActivity` (allowlisted Staff)

| Screen | Package | Purpose & Key Actions | Back-Stack Behavior |
| :--- | :--- | :--- | :--- |
| **Splash Screen** | `base.auth` | Brand logo, active Firebase Auth check, local Room DB offline queue check. | `finish()` immediately upon routing. |
| **Login Screen** | `base.auth` | Student \| Staff segmented domain helper toggle, Email field, Password field (with eye toggle), `[Forgot Password?]`, `[LOG IN]`, `[Sign Up]` link. | Successful auth clears task (`FLAG_ACTIVITY_NEW_TASK \| FLAG_ACTIVITY_CLEAR_TASK`). |
| **Registration Screen** | `base.auth` | UM Email, Password, Confirm Password, `[CREATE ACCOUNT]`. Sends Firebase verification email and shows check-inbox state. | Back button returns to `LoginActivity`. |

---

## 3. Student / Staff Shell (`MainActivity`)

**Layout:** `base_activity_main_student.xml` hosting a `FragmentContainerView` and a 5-item `BottomNavigationView`.

### 3.1 Bottom Navigation Destinations
1. **Home** (`HomeFragment` — `base` / `module1` / `module5` widgets)
   * **Header:** User greeting + clickable **AquaPoints chip** → switches tab to **Rewards**.
   * **Stacked Alert Banners (conditional):**
     * *Active Flood Alert Banner* → taps through to **`FloodAlertDetailActivity`**.
     * *Offline / Pending Sync Banner* → taps through to **My Reports** tab (Local Queue section).
   * **Primary CTA:** Full-width `#0E2340` pill button **`[REPORT A FAULT]`** → launches **`CameraCaptureActivity`**.
   * **1-Tap Flood Spotting Row:** Two side-by-side buttons:
     * **`[Water Pooling]`**
     * **`[Drain Overflow]`**
     * *Behavior:* Captures live GPS (`FusedLocationProviderClient`), validates the 100 m geofence, and offers a `Snackbar` with **`[UNDO]`** (5-second cancellation window) and **`[ADD PHOTO]`** (optional quick camera snap). Submit after the undo window expires. Reward timing is defined in `PRD.md` FR-8.
   * **Recent Reports:** Up to 3 latest user report cards → tapping any card opens **`ReportDetailActivity`**.

2. **Dashboard** (`CampusDashboardFragment` — `module4_gamification`)
   * **KPI Cards:** Total Litres Lost, Cumulative Litres Saved, Active Campus Defects.
   * **Water Trend Chart:** Line/bar chart.
   * **Interactive Campus Map:** Displays active defect pins and flood risk circles (`CampusMapWrapper`). Tapping a defect pin opens a summary bottom sheet (`View Details` → `ReportDetailActivity`); tapping a flood zone circle opens **`FloodAlertDetailActivity`**.
   * **Faculty / College Breakdown:** Comparative list/chart of water loss and resolved defects across FSKTM, KK10, KK12, etc.

3. **My Reports** (`MyReportsFragment` — `module3_tracking`)
   * **Top Section — Local Report Dashboard (Offline Queue):**
     * Shown whenever Room SQLite contains `PENDING_SYNC` items or device is offline.
     * Displays offline banner (*"You're offline. Reports upload automatically when you're back online."*), list of queued local reports with `Pending Sync` chip, and a **`[Retry now]`** button (in addition to automatic `WorkManager` sync).
   * **Bottom Section — Submitted Reports List:**
     * Cloud-synced tickets showing media thumbnail, room location, fault category, and status chip.
     * Tapping any card opens **`ReportDetailActivity`**.

4. **Rewards** (`RewardsFragment` — `module4_gamification`)
   * **AquaPoints Balance Card:** Displays **Credited** balance in large bold navy, with *"N pending validation"* subtitle underneath.
   * **Rewards Redemption Catalog:** Static redeemable campus rewards (e.g., *20-Page Library Printing Credit — 100 pts*, *RM2 Campus Cafe Voucher — 200 pts*, *Residential College Merit Claim — 300 pts*).
     * Tapping **`[Redeem]`** confirms deduction, creates a negative `AquaPointsTransaction` in Firestore, and opens a **Voucher Code Dialog** displaying a unique single-use code (e.g., `AQUA-7K9P`) + timestamp for counter verification.
   * **Points Log:** Chronological transaction history with **`Pending`** or **`Credited`** status chips.
   * **Leaderboards:** Toggle between **Individual Students** and **Faculty / Residential College** standings.

5. **Profile** (`ProfileFragment` — `base.profile`)
   * Displays Username, UM Email, Role badge (`Student` or `Staff`), Faculty/College affiliation.
   * Quick summary counters (Activity History, Submitted Reports).
   * **Settings** (notification preferences, offline cache management) and **`[Sign Out]`** (signs out of Firebase Auth, clears cached role, and navigates to `LoginActivity` with cleared back stack).

---

## 4. Defect Reporting Flow (`module1_reporting` & `module2_priority`)

**Path:** `Home [REPORT A FAULT]` → `CameraCaptureActivity` (Step 1: Door Sign → Preview → Step 2: Fault Video → Preview) → `AiProcessingDialog` → (`BottomSheetDuplicateCheck` OR `VerificationFormActivity`) → `SubmissionSuccessActivity` → `MainActivity`

1. **Step 1 — Door Sign Photo (`CameraCaptureActivity`):**
   * Full-screen CameraX preview with framing guide (*"Point at the door sign"*).
   * Silently acquires device GPS coordinates in the background.
   * Captures JPEG → inline **Photo Preview** with **`[Retake]`** or **`[Use This]`**.
2. **Step 2 — Fault Video (`CameraCaptureActivity`):**
   * Records **5–10 second** defect video (stop button disabled until 5.0 s; auto-stops at 10.0 s).
   * Inline **Video Preview** with playback loop and **`[Retake]`** or **`[Use This]`**.
3. **Step 3 — AI Processing (`AiProcessingDialog`):**
   * Uploads door-sign JPEG + defect video + GPS to backend `/api/ai/triage` (target ≤ 8 s).
   * Displays staged progress labels: *"Reading door sign…"* → *"Checking the fault…"* → *"Estimating water loss…"*.
   * **Fallback & Timeout Branches:**
     * *Offline / Network Error:* Saves media + GPS directly to Room SQLite (`LocalReportEntity` with `PENDING_SYNC`), deletes temporary cache files, and routes directly to **My Reports (Local Queue)**.
     * *Latency > 8 s:* Shows **"Taking longer than usual"** with three actions: **`[Keep Waiting]`**, **`[Fill in Manually]`** (opens blank `VerificationFormActivity`), or **`[Save for Later]`** (queues in Room SQLite).
4. **Step 4 — Same-Location Duplicate Check (`BottomSheetDuplicateCheck`):**
   * Runs immediately after AI extracts the `locationId` (Faculty → Building → Room) by querying open tickets (`Pending`, `Verified`, `In Progress`, `Reopened`) at that room. No separate distance radius is used.
   * **If NO open ticket exists:** Skip bottom sheet and proceed straight to **`VerificationFormActivity`**.
   * **If an open ticket EXISTS:** Display `BottomSheetDuplicateCheck` showing the existing ticket's photo, category, and status chip:
     * **`[ME TOO]`** (Primary): Increments `meTooCount` and `priorityScore` on the existing ticket, subscribes the user to resolution notifications, deletes temp media, and routes to **`SubmissionSuccessActivity`** (in "Upvote Recorded" mode).
     * **`[THIS IS A DIFFERENT ISSUE]`** (Secondary): Dismisses bottom sheet and opens **`VerificationFormActivity`** to create a separate ticket.
5. **Step 5 — Native Verification Form (`VerificationFormActivity`):**
   * Displays 6 `MaterialCardView` sections pre-filled by AI (with removable `"AI detected"` chips):
     1. **Location** (Editable Faculty → Building → Room dropdowns)
     2. **Fault** (Editable Defect Category & Flow Class)
     3. **Estimated Water Loss** (Read-only display, e.g., `≈ 1,200 L/day`, or `0 L/day — Operational fault, no water loss`)
     4. **Receiving Department** (Editable: `JPPHB`, `Faculty Facilities`, or `Kolej Kediaman`)
     5. **Description** (Editable multi-line `EditText`)
     6. **Media** (Door sign photo & fault video thumbnails + `[Retake]` link)
   * Tapping sticky bottom **`[SUBMIT REPORT]`** writes ticket to Firestore (status = `PENDING`), logs pending AquaPoints, deletes temp media cache, and navigates to **`SubmissionSuccessActivity`**.
6. **Step 6 — Submission Success (`SubmissionSuccessActivity`):**
   * Displays green check icon, Ticket ID, status chip **`Pending`**, and notice: *"AquaPoints pending: you'll earn them once an admin validates your report."*
   * **`[View My Report]`** → opens `ReportDetailActivity` (clearing reporting activities from back stack).
   * **`[Done]`** → returns to `MainActivity` (Home tab).

---

## 5. Case Tracking & Flood Alert Detail Flows (`module3_tracking` & `module5_flood`)

### 5.1 Report Detail & Case Tracking (`ReportDetailActivity`)
* **Entry Points:** Tapping a recent report on `Home`, a card in `My Reports`, a map pin summary, or `[View My Report]` on `SubmissionSuccessActivity`.
* **Content:**
  * Door sign photo + playable 5–10 s fault video.
  * Location, category, receiving department, estimated water loss (`L/day`), and `Me Too` count.
  * **Visual Status Timeline:** `Pending` → `Verified` → `In Progress` → `Resolved` (plus `Reopened` branch if community verification fails).
  * **Admin Resolution Proof (visible when `Resolved`):** Displays the administrator's mandatory **"After" repair photo** and resolution timestamp.
  * **Closed-Loop Community Verification (`"Is it fixed?"`):**
    * Shown to the original reporter and all `"Me Too"` subscribers once status is `Resolved`.
    * Two equal-weight buttons: **`[Yes, fixed]`** and **`[Not fixed]`** (`DESIGN.md` §14.7).
    * When **2 unique users** tap **`[Not fixed]`**, Firestore automatically transitions status to **`Reopened`** and pushes the ticket back to the top of the Admin Queue.

### 5.2 Flood Alert Detail (`FloodAlertDetailActivity`)
* **Entry Points:** Tapping the active flood banner on `Home`, tapping a flood zone on `CampusDashboardFragment`, or tapping an incoming FCM high-priority push notification.
* **Content:**
  * Risk level badge combining **icon + text + colour** (`Low`, `Elevated`, or `Critical` per `DESIGN.md` §15).
  * Affected low-lying campus zone name (e.g., *Jalan Lingkungan Budi Low-Lying Stretch*) and actionable safety advice.
  * Interactive zone map showing zone radius (`300 m`) and nearby crowdsourced student tags (`Water Pooling` / `Drain Overflow`).
  * **In-Map Rapid Reporting:**
    * Live distance check against the user's current GPS:
    * If **≤ 100 m** from the zone/pin → enables **`[Confirm / Report Here]`** button.
    * If **> 100 m** away → disables button and displays `"Move closer to the spot to report it (within 100 m)"`.

---

## 6. Admin Shell (`AdminMainActivity`)

**Layout:** `base_activity_main_admin.xml` hosting a 4-item `BottomNavigationView` (`DESIGN.md` §14.1, §14.11). Accessible **only** to `@um.edu.my` Staff accounts listed in Firestore `admin_allowlist`.

### 6.1 Bottom Navigation Destinations
1. **Queue** (`AdminQueueFragment` — `module2_priority`)
   * Displays active tickets (`Pending`, `Verified`, `In Progress`, `Reopened`) ordered by a **Priority Queue** (`PriorityScore = Estimated Litres/Day + Me-Too Count`).
   * Each row displays: Room location, Fault category, Estimated `L/day`, `Me-Too` count badge, Status chip (`Reopened` highlighted in `#FBE6E4`), and Receiving Department.
   * Top filter chips: Filter by **Department** (`All`, `JPPHB`, `Faculty Facilities`, `Kolej Kediaman`) and **Status** (`All Active`, `Pending`, `Reopened`, `In Progress`).
   * Tapping any row opens **`AdminTicketDetailActivity`**.

2. **Map** (`AdminMapFragment` — `module4_gamification` & `module5_flood`)
   * Unified campus operational map displaying **both** active water defect pins and real-time flash flood risk zones (Weather API mm/hr + student flood tags).
   * Tapping a defect pin opens **`AdminTicketDetailActivity`**; tapping a flood zone opens **`FloodAlertDetailActivity`** (with admin option to verify/clear flood alerts).

3. **Stats** (`AdminStatsFragment` — `module4_gamification`)
   * Campus-wide KPIs: Total Water Loss (`L/day`), Cumulative Water Saved (`L`), Average Repair Turnaround Time, and Department/Faculty resolution leaderboard.

4. **Profile** (`AdminProfileFragment` — `base.profile`)
   * Displays Admin Name, Email, Role (`Admin`), and Assigned Department (e.g., `JPPHB`, `FSKTM Facilities`, `KK10 Management`).
   * Notification toggles (Critical Flood Alerts, High-Priority Tickets) and **`[Sign Out]`**.

### 6.2 Admin Ticket Detail & Resolution (`AdminTicketDetailActivity`)
* **Entry Points:** Tapping a row in `AdminQueueFragment` or a defect pin on `AdminMapFragment`.
* **Capabilities:**
  * Inspect door sign photo, play 5–10 s fault video, view GPS coordinates, and review AI water loss estimate.
  * Reassign **Receiving Department** (`JPPHB`, `Faculty Facilities`, `Kolej Kediaman`).
  * Update **Ticket Status** (`Pending` → `Verified` → `In Progress` → `Resolved`):
    * Moving status from `Pending` → **`Verified`** triggers backend/Firestore logic that **credits the reporter's pending AquaPoints** and sends an in-app/push notification.
    * Moving status → **`Resolved`** enforces a **mandatory "After" repair photo upload** (CameraX or gallery). Submitting the "after" photo updates the ticket to `Resolved` and triggers the `"Is it fixed?"` verification prompt for the reporter and `"Me Too"` subscribers.

---

## 7. Visual Navigation Flow Map

```text
[SplashActivity]
   ├── No session ──► [LoginActivity] ◄──► [RegisterActivity]
   ├── Verified student or non-admin staff ──► [MainActivity: 5-tab shell]
   └── Verified allowlisted staff ──► [AdminMainActivity: 4-tab shell]

[MainActivity]
   ├── Home ──► Defect reporting / flood spotting / report details
   ├── Dashboard ──► Campus metrics and map details
   ├── My Reports ──► Queued and submitted reports
   ├── Rewards ──► Points, catalog, and leaderboards
   └── Profile ──► Account settings and sign out

[AdminMainActivity]
   ├── Queue ──► Ticket review and resolution
   ├── Map ──► Defect and flood details
   ├── Stats ──► Campus metrics
   └── Profile ──► Admin settings and sign out
```