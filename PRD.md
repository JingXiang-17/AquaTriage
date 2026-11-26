# Product Requirement Document (PRD): AquaTriage

**AI-Driven Infrastructure Maintenance & Water Conservation Platform for University of Malaya**

## 1. Executive Summary

AquaTriage is a native Android mobile application built using Java and Android XML Layouts designed to streamline facility repair reporting, mitigate non-revenue water loss, and provide hyperlocal flash flood warnings across the University of Malaya (UM) campus. Powered by Google Gemini multimodal AI via a cloud backend, the platform eliminates the friction of traditional facility reporting by replacing manual data entry with automated computer vision, spatial intelligence, and predictive environmental monitoring.

Users snap a photo of a nearby door sign (e.g., "Bilik Kuliah 2") and record a 5–10 second video of an infrastructure fault. The AI extracts location context via Optical Character Recognition (OCR) against a pre-loaded UM campus registry, classifies the defect type (e.g., pipe burst, running toilet, broken water dispenser), and calculates an estimated water loss figure in litres per day. For non-leaking operational faults (e.g., a water dispenser failing to dispense water when activated), the estimated water loss defaults to 0 L/day. The app automatically populates a native, editable in-app verification form containing the location, defect category, calculated severity, and predicted receiver department. Once confirmed by the user, the report submits directly to an internal server and Firebase database—bypassing external web portal friction entirely.

Additionally, AquaTriage features a Hybrid Flash Flood Early Warning Engine that fuses real-time weather API precipitation forecasts with crowdsourced student observation tags (e.g., "Water Pooling", "Drain Overflow") to dispatch hyper-local push notifications for low-lying campus zones. The platform incorporates a gamified reward system (AquaPoints) to motivate student reporting and a closed-loop resolution process with community verification.

## 2. Problem Statement

Campus infrastructure defects across UM frequently remain unaddressed for extended periods. The primary root cause is substantial reporting friction within traditional reporting workflows, which obligates reporters to navigate complex multi-tiered cascading dropdown menus, manually articulate technical defect descriptions, and determine the exact administrative department responsible for remediation (e.g., JPPHB vs. Faculty Management vs. Kolej Kediaman Management). Furthermore, students lack immediate incentives to report issues, leading to widespread bystander apathy while thousands of litres of water are wasted daily.

Additionally, sudden heavy rainfall frequently leads to unannounced flash floods in low-lying campus areas, disrupting student mobility and creating safety hazards. Because meteorological weather APIs alone lack hyper-local ground truth (e.g., localized drain blockages causing sudden flooding despite moderate forecasts), fusing API forecasts with real-time student observations bridges a vital safety data gap.

### Key Metrics & Survey Data (19 responses)

- **Metric Target:** 89.5% of surveyed UM students report ignoring active campus infrastructure failures rather than filing a formal ticket due to reporting friction and zero incentives.
- **Flash Flood Impact:** 63.2% of surveyed students report having been delayed or stranded by unannounced flash floods on campus during heavy rain.
- **Primary Friction Factors:**
  - **Unclear Department Assignment:** Inability to identify which specific administration or operational unit manages the broken asset.
  - **Complex Form Overhead:** Time-consuming manual navigation of cascading location trees and category drop-downs on mobile viewports.
  - **Lack of Immediate Visual Context & Incentive:** Native web forms rely heavily on plain text, fail to capture exact room codes rapidly, and offer no recognition for student reporting efforts.

## 3. Target Users & Roles

- **UM Students:** Primary campus reporters and Environmental Spotters requiring an ultra-low-friction, camera-first mobile experience to file defect tickets or 5-second flood observation tags in under 60 seconds while earning redeemable AquaPoints.
- **UM Academic & Support Staff:** Secondary reporters operating in specific faculty buildings requiring rapid incident logging without disrupting ongoing work operations.
- **Facilities Management / Admin (JPPHB / College Mgmt / Faculty Facilities):** Action-taking department receivers (simulated by the project team during execution) requiring pre-classified categories, precise spatial context, video proof, and estimated litres/day loss figures to prioritize and dispatch repair personnel efficiently.

## 4. Main Application Flow & System Behaviors

### Workflow Overview

1. **Capture & Context Acquisition:** The user snaps a photo of a nearby door sign utilizing an in-app custom camera powered by CameraX for location OCR, and records a 5–10 second video of the defect. Android's FusedLocationProviderClient simultaneously obtains device background GPS coordinates when location permissions are granted.
2. **AI Multi-Field Extraction:** The raw image/video payload and location metadata are transmitted to the backend. Google Gemini executes multimodal OCR, visual fault classification, and flow rate estimation to determine:
   - **Location Match:** Matches door sign text against the pre-loaded UM location registry (Faculty -> Building -> Room).
   - **Fault Identification & Flow Estimate:** Classifies fault type and flow class (slow drip, fast drip, steady stream, running toilet) to calculate estimated litres/day wasted. For non-leaking operational faults (e.g., a water dispenser failing to dispense water when activated), the estimated water loss defaults to 0 L/day.
   - **Target Receiver Routing:** Evaluates whether the issue falls under central infrastructure (JPPHB), faculty facilities (e.g., FSKTM Facilities Management), or a specific residential college office (Kolej Kediaman).
3. **Native Verification Screen:** The backend dispatches a structured JSON payload back to the Android client. A native XML interface (incorporating MaterialCardView, EditText, and Spinner controls) presents the predicted fields. The user can review, edit, or append details to the pre-filled fields before confirming submission.
4. **Geo-Proximity Duplicate Check & "Me Too":** Before creating a new case, the system checks open reports at the same room/location. If a matching active report exists, the app prompts the user to tap "Me Too", which increments the report's priority score instead of filing a duplicate ticket.
5. **Direct Internal Submission & AquaPoints Reward:** Upon user confirmation, the report is submitted directly to the internal database. The user's account is instantly credited with AquaPoints (redeemable for library printing credits, food vouchers, or college merit points).
6. **Closed-Loop Resolution & Reopen Mechanism:** When an administrator resolves a ticket and uploads an "after" photo, the reporter and all "Me Too" subscribers receive a prompt asking "Is it fixed?". If two users respond "No", the ticket is automatically reopened in the active queue.
7. **Outage & Fallback Handling (Local Report Dashboard):** If the system identifies network unreachable states or server errors, the report is saved locally to the SQLite database via Room Persistence Library. The user is transitioned to the Local Report Dashboard marked Pending Sync, with automatic background upload via Android WorkManager once connectivity restores.
8. **Crowdsourced Flood Spotting & Hybrid Early Warning System:** Users can submit 1-tap "Report Water Pooling" alerts with auto-GPS tags and optional photos. The backend calculates a weighted spatial risk score:
   - Risk Score = w1 * (Rainfall Rate in mm/hr) + w2 * (Report Density within 300m)
9. When the score breaches the critical threshold for low-lying campus zones, high-priority push notifications (FCM) are automatically dispatched to nearby users.

## 5. Data Flow Architecture

| Phase | Origin | Destination | Payload / Protocol | Description |
|---|---|---|---|---|
| Phase 1: Capture | CameraX Engine | Memory Cache | Raw JPEG + 5-10s Video / Flood Tag + GPS | In-app door sign photo, fault video, flood observation tag, and GPS capture |
| Phase 2: Triage Call | Android App | Backend / Firebase | multipart/form-data | Secure transfer of media binary, flood tags, and GPS coordinates |
| Phase 3: AI & Weather Inference | Backend / Client | Gemini 1.5 Flash API + Weather REST API | Multimodal Prompt & Weather Forecast Payload | OCR room matching, fault classification, flow estimation, weather data ingestion |
| Phase 4: Spatial Risk Scoring | Backend Engine | Android Client | JSON Payload / Spatial Risk Polygons | Pre-fills native XML UI & calculates weighted flood risk score |
| Phase 5: Direct Submission & Reward | Android Client State | Backend / Firebase DB | REST / Firestore Write | Submits ticket/flood tag, increments user AquaPoints balance |
| Phase 6: Persistence & Alerting | Android Client State | Room SQLite DB / FCM | Local Encrypted Entity / FCM Push Alert | Offline queue storage & hybrid flash flood early warning dispatch |

## 6. Functional Requirements (FR)

| Identifier | Requirement Title | Requirement Specification | Verification Method |
|---|---|---|---|
| FR-1 | Image, Video & Spatial Capture | The app must capture door sign photos via CameraX, record a 5-10s video of the defect, and read device latitude/longitude coordinates. | Tap capture button; verify photo and video preview display and GPS lat/long string renders in debug logs. |
| FR-2 | AI Damage Parsing & Flow Estimation | The Gemini engine must parse door sign OCR and fault video to return a JSON payload with room location, fault category, estimated litres/day wasted, and target department within 8 seconds. For non-leaking operational faults, estimated water loss must default to 0 L/day. | Trigger media upload; observe backend logs returning structured JSON matching room location, fault category, and flow class. |
| FR-3 | Verification UI & Pre-Filled Form | The app must display AI-extracted fields in editable native XML inputs allowing user manual overrides before direct submission. | Verify that editing text in the description EditText updates the final submission payload. |
| FR-4 | Geo-Proximity Duplicate Check & "Me Too" | The system must check open reports at the same location and allow users to tap "Me Too" to boost ticket priority score instead of filing duplicates. | Submit report at a location with an active issue; verify "Me Too" prompt appears and increases priority score upon tap. |
| FR-5 | Direct Internal Submission & Gamification | The app must submit confirmed tickets directly to the internal database and credit AquaPoints to the user's profile once the ticket is validated. | Confirm report; verify ticket appears in database and user AquaPoints balance increments. |
| FR-6 | Closed-Loop Resolution & Reopen Mechanism | When an admin marks a ticket resolved with an "after" photo, the app must prompt reporters to confirm the fix, reopening the ticket after 2 "Not Fixed" responses. | Submit two "Not Fixed" responses on a resolved ticket; verify ticket status reverts to Active in admin queue. |
| FR-7 | Hybrid Flash Flood Warning Engine | The system shall merge weather API precipitation rates and crowdsourced report density within 300m to calculate spatial risk and dispatch targeted FCM push alerts within 30 seconds of a score surge. | Simulate API rain surge + flood spotter report; observe targeted FCM push alert receiving on client device within 30 seconds. |
| FR-8 | 1-Tap Crowdsourced Flood Spotting | The app shall allow users to submit rapid flash flood and water-pooling observation tags with GPS spatial coordinates and optional photos to earn AquaPoints. | Tap "Report Water Pooling"; verify GPS location is tagged, report is recorded, and AquaPoints balance increments. |
| FR-9 | Offline Queueing & Local Sync | The app must queue reports locally in Room SQLite DB when offline and automatically sync via WorkManager when network connectivity restores. | Enable Airplane Mode and submit; verify report appears in Local Dashboard marked Pending Sync, and syncs upon reconnecting. |

## 7. Non-Functional Requirements (NFR)

| Identifier | Requirement Metric | Performance Standard | Verification Method |
|---|---|---|---|
| NFR-1 | Usability (Report Speed) | A first-time user shall complete a full defect report or flood observation tag in under 60 seconds. | Time 10 first-time student users; at least 8 of 10 must succeed within 60 seconds. |
| NFR-2 | AI Inference Latency | The AI shall return location OCR, fault classification, and flow estimates within <= 8 seconds for >= 90% of reports over Wi-Fi/4G. | Log the response time of 30 test reports and chart latency results. |
| NFR-3 | Flood Alert Promptness | High-priority push notifications must dispatch to affected users within <= 30 seconds of a spatial flood risk threshold breach. | Trigger test threshold breach in backend; measure time until FCM notification renders on mobile client. |
| NFR-4 | Local Storage Resilience | Local database must retain 100% of unsent reports across unexpected app crashes or OS force-closes. | Create offline report, force-kill app from Android Task Manager, relaunch; verify report remains in Local Dashboard. |
| NFR-5 | Backward Compatibility | Native Android client must support Android 8.0 (API Level 26) through the latest production release. | Run app binary on an Android 8.0 emulator and a physical Android 14 device; verify layout parity. |

## 8. Safety, Cybersecurity & Infrastructure Checks

- **Credential Isolation & Direct Database Auth:** User authentication is handled securely via internal token authentication / Firebase Auth. The application strictly avoids capturing or storing third-party portal passwords or Maya ID credentials.
- **Input & Prompt Sanitization:** All user-modified strings and OCR outputs are sanitized prior to database storage or API prompts to prevent injection attacks and data corruption.
- **API Rate Limiting & Anti-Farming:** The backend enforces IP-based and Device-ID rate limiting capped at 10 requests per minute per client, alongside GPS proximity validation to prevent spamming and fake AquaPoint farming.
- **Flood Report Geofence Validation:** The backend validates device GPS coordinates to confirm the reporter is physically located within 100 meters of the reported flood observation point before ingesting the data into the risk scoring engine.
- **Media Privacy:** CameraX workflows instruct users to photograph door signs and water fixtures exclusively. Temporary media buffers are deleted from local cache immediately following successful upload or local database encoding.

## 9. Project Boundaries & Limitations

- **Simulated External IT Integration:** Submissions route directly into an internal database and custom team admin dashboard, operating as a standalone prototype without requiring direct live integrations with UM IT or JPPHB systems.
- **Location Registry Scope:** Door sign OCR location mapping is scoped to a predefined campus registry covering 1–2 primary faculties (e.g., FSKTM) and 1–2 residential colleges (e.g., KK10, KK12).
- **Approximated Water Loss Values:** Litres/day water loss figures are heuristic estimates derived from published flow benchmark tables and video flow classification rather than physical inline hardware flow meters.
- **Hybrid Flash Flood Model Scope:** Flash flood warnings rely on open weather API precipitation intensity forecasts (mm/hr) combined with crowdsourced student observation tags rather than physical IoT water depth sensors or river gauges.

## 10. System Modules & Architecture Allocation

### General Base Module: Authentication & User Profile

- Student/Staff/Admin account registration and authentication via Firebase Auth.
- Role-based UI navigation switching between Student Reporter and Admin interfaces.
- Personal account profile screen displaying user activity history, submitted reports, and AquaPoints balance logs.

### Module 1: AI Smart Reporting Engine

- CameraX photo capture of nearby door signs for OCR location extraction matched against the UM campus registry (Faculty -> Building -> Room).
- 5–10 second video capture for visual fault classification and flow rate estimation (Litres/day wasted), defaulting to 0 L/day for non-leaking operational faults.
- Native XML verification form pre-filling with manual user override capabilities.

### Module 2: Duplicate Detection & Priority Queueing

- Geo-spatial check for existing active reports at the same room/location prior to ticket creation.
- 1-tap 'Me Too' upvoting mechanism allowing users to boost an existing ticket's priority score instead of filing duplicate tickets.
- Dynamic Priority Score calculation (Priority Score = Estimated Litres/Day + Me-Too Count) to rank pending issues in the admin queue.
- Implement priority queue data structure.

### Module 3: Case Tracking, Resolution & Offline Fallback

- Full ticket lifecycle status management (Pending -> Verified -> In Progress -> Resolved).
- Admin repair workflow requiring an 'after' photo upload to mark a case resolved.
- Closed-loop community verification prompting reporters 'Is it fixed?', reopening tickets automatically after 2 'Not Fixed' responses.
- Room SQLite DB offline report queueing and background synchronization via Android WorkManager when connectivity restores.

### Module 4: Gamified System & Community Impact Dashboard

- **AquaPoints Economy:** Automated point crediting for validated reports, 'Me Too' upvotes, and repair confirmations.
- **Campus Water Dashboard:** Real-time visualization of estimated litres lost vs. cumulative litres saved, active defect pins, and faculty/college breakdown statistics.
- **Leaderboards:** Individual student contributor rankings and faculty/college participation standings.

### Module 5: Flash Flood Prediction & Early Warning Engine

- Automated background weather API ingestion for real-time precipitation rates (mm/hr).
- 1-tap crowdsourced student flood/water-pooling observation tagging with GPS geofence validation (<= 100m).
- Hybrid spatial risk score calculation combining rainfall intensity and crowd report density.
- Automated Firebase Cloud Messaging (FCM) high-priority push alerts to users near affected low-lying campus zones.
