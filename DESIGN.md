# AquaTriage — DESIGN.md

> Design source of truth for AI models and developers building AquaTriage screens.
> Values marked **(inferred)** were read off the login mockup, not specified by the brand PDF. Confirm or override them. Do not invent colours, fonts or styles outside this file.

## 1. Product

- **Name:** AquaTriage
- **Tagline / subtitle:** University of Malaya • Campus Infrastructure (logo lockup variant: "UM INFRASTRUCTURE & CONSERVATION")
- **Purpose:** AI-driven campus infrastructure maintenance and water conservation app for University of Malaya. The user snaps a door sign and records a 5–10 s video of a fault, the AI fills in location, defect type, estimated litres/day lost and receiving department, and the user confirms. It also offers 1-tap flood spotting with early-warning alerts and an AquaPoints reward system.
- **Users:** Three roles: **Student** (main reporter and flood spotter), **Staff** (academic/support, secondary reporter) and **Admin** (JPPHB, faculty facilities or college management who triage and resolve tickets). **Decided:** Admin is a role on a Staff account. The login keeps the Student | Staff toggle, and a Staff account with the admin role opens the Admin shell after sign-in.
- **Footer credit:** "Powered by UM JPPHB • Water Conservation Platform". The PRD says the app is a standalone prototype with no live JPPHB integration, so confirm this wording is approved before release (§16).
- **Platform:** Native Android (Java, XML layouts, Material Components), minimum Android 8.0 (API 26), portrait-first. See §13. Because of this, every "px" in this file means **dp** for layout and **sp** for text.
- **Feel:** Clean, calm, trustworthy, institutional. Water and technology. Soft gradients, generous whitespace, rounded shapes.

## 2. Logo

- **Mark:** A water droplet (blue-to-teal gradient) containing the monogram **A** over **T**, with faint circuit or network nodes on the lower half, suggesting data and smart monitoring. The A sits in the upper (pointed) part of the drop, the T in the rounded base.
- **Wordmark:** "AquaTriage" in a geometric sans. In the logo lockup, "Aqua" is bold navy (#0E2340) and "Triage" is regular weight in a muted teal-blue **(inferred ≈ #3F6F86)**. On the login screen the whole wordmark is bold navy.
- **Lockups:**
  - Icon only (droplet).
  - Stacked: droplet, then wordmark, then small uppercase tagline "UM INFRASTRUCTURE & CONSERVATION" (letter-spaced).
- **Rules:**
  - Place on #F5F9FC or white only.
  - Keep clear space of at least the height of the "T" around the mark.
  - Never recolour, stretch, rotate or add effects.
  - Use the supplied image files. Do not redraw the logo. (Files: `assets/logo-icon.png`, `assets/logo-lockup.png` — export from the brand PDF.)

## 3. Colour tokens

| Token | Name | Hex | Use |
|---|---|---|---|
| `color.primary` | Navy Blue | `#0E2340` | Main titles, primary buttons (LOG IN), body text, wordmark |
| `color.secondary` | Electric Blue | `#1E88E5` | Highlights, selected "Student"/"Staff" tab, links, focused input outline and floating label |
| `color.accent` | Bright Teal | `#31B2D9` | Active toggles/switches, warning tags, progress bars, high-visibility status tags |
| `color.background` | Light Icy Blue | `#F5F9FC` | App background (soft gradient base) |
| `color.surface` | White | `#FFFFFF` | Cards, form containers, inputs |
| `color.muted` | Slate Gray | `#7A8B99` | Placeholders, captions, borders, passive text, footer text |

**Inferred supporting tokens (not in the brand PDF):**

| Token | Hex | Use |
|---|---|---|
| `color.toggleTrack` | `#C9CED6` | Unselected segment of the Student/Staff toggle |
| `color.onPrimary` | `#FFFFFF` | Text/icons on navy (see §12.5 for other fills) |
| `color.secondaryStrong` | `#1976D2` | Optional darker blue when text or a link must sit on/against blue and pass AA (4.6:1 with white) |
| `color.error` | `#D93025` | Validation errors, critical issues |
| `color.success` | `#1F7A4D` | Resolved/success states (white text on it passes AA) |
| `color.warning` | `#31B2D9` | Brand rule: soft warnings and informational tags use teal (navy text on it) |
| `color.alert` | `#F5A623` | Safety-relevant warnings such as an elevated flood risk. Navy text on it is 7.8:1 |

**Background:** vertical or diagonal gradient from `#F5F9FC` to a slightly deeper icy blue (**inferred** ≈ `#DCEBF7`), with soft translucent wave or ripple shapes in the corners. Subtle only.

**Contrast:** measured ratios and rules are in §12.5. Short version: navy is safe everywhere; slate gray, electric blue and teal are **not** safe for small text on white. Use navy for any essential text.

**Colour proportion:** follow the 60-30-10 rule (§12.1).

## 4. Typography **(inferred)**

- **Family:** Roboto (UI text, matches the Material look in the mockup). Fallback: system sans-serif. The logo uses a separate geometric sans (Montserrat-like). Do not use it for UI text.

Text sizes and line heights are multiples of 8 (see §12.2). The type scale is **16 / 24 / 32 (/ 40)**, with one exception for small captions.

| Role | Size / line height / weight | Colour |
|---|---|---|
| Screen title / app name | 32 / 40 / Bold | `#0E2340` |
| Section heading | 24 / 32 / Medium | `#0E2340` |
| Subtitle | 16 / 24 / Regular | `#0E2340` |
| Body | 16 / 24 / Regular | `#0E2340` |
| Input text and placeholder | 16 / 24 / Regular | `#0E2340` (placeholder `#7A8B99`) |
| Button label | 16 / 24 / Bold, uppercase | `#FFFFFF` |
| Inline link (e.g. "Sign Up") | 16 / 24 / Bold | `#0E2340` |
| Caption, footer, status chip, logo tagline | 12 / 16 / Regular or Medium | `#7A8B99` (non-essential) or `#0E2340` (essential) |

**Exception:** 8px text is unreadable, so captions use 12px (a multiple of 4). It is the only non-multiple-of-8 text size. Do not add others.

## 5. Shape, spacing, elevation **(inferred)**

- **Spacing scale (8-point grid):** 8, 16, 24, 32, 40, 48, 56, 64 px. 4px is allowed only for tight icon-to-label gaps. Screen horizontal padding: 24px.
- **Radii:** card 24px; input 16px; toggle and button fully pill-shaped (radius = height / 2).
- **Elevation:**
  - Cards: soft diffuse shadow, e.g. `0 8px 24px rgba(14,35,64,0.08)`.
  - Primary button: small shadow, e.g. `0 4px 12px rgba(14,35,64,0.25)`.
- **Card:** white (can be ~90% opaque over the gradient), 1px very light border optional.

## 6. Components

### Segmented toggle (role selector: Student | Staff)
- Full width of card, height 48px, pill-shaped track in `color.toggleTrack`. Each segment is a full-height tap target.
- Selected segment: pill filled `#1E88E5`, white bold label. Contrast is about 3.7:1, so keep the label bold. If strict AA is required, fill with `color.secondaryStrong` (§12.5).
- Unselected segment: transparent, slate or dark-gray label, regular weight.
- Selected role changes the email placeholder (Student: `e.g., student@siswa.um.edu.my`; Staff: use a staff UM domain placeholder).

### Text field (outlined, floating label)
- Height 56px, radius 16px, white fill. The whole field is the tap target.
- **Default:** 1px border `#7A8B99`; label "Email Address" / "Password" sits on the border line in slate.
- **Focused:** 2px border `#1E88E5`; label and leading icon turn `#1E88E5`.
- **Leading icon:** filled glyph (person-with-mail for email, padlock for password), 24px; blue when focused, slate otherwise.
- **Password:** masked dots; trailing eye / eye-slash icon to toggle visibility.
- **Error:** border and helper text `color.error`.

### Primary button (LOG IN)
- Full width, height 56px, pill shape, fill `#0E2340`, white bold uppercase label, soft shadow. The entire pill is tappable.
- **Pressed:** darken ~10% or add ripple.
- **Disabled:** 40% opacity.
- **Loading:** replace label with white circular spinner.

### Text links
- "Forgot Password?": right-aligned under the password field, 16px, navy. The visible text is small, but the tap area is at least 48px tall (§12.3).
- "Don't have an account? **Sign Up**": centred under the button; normal text plus bold navy link.

### Status tags / progress (for later screens)
- Pill chips, 12px bold text.
- Warning/active: `#31B2D9` fill with **navy** text (6.4:1). Never white text on teal (2.5:1).
- Progress bars: track `#E3EDF5`, fill `#31B2D9`.

## 7. Screen spec: Login (reference screen)

Vertical layout, centred, on gradient background:

1. **Logo icon** (droplet), 104px tall, centred, 64px below the top safe area.
2. **Wordmark** "AquaTriage", bold navy, 32px.
3. **Subtitle** "University of Malaya • Campus Infrastructure", 16px, navy.
4. **Login card** (white, radius 24, shadow, padding 24px) containing, in order, with 16px gaps:
   - Student | Staff segmented toggle
   - Email Address field (focused style in mockup)
   - Password field with visibility toggle
   - "Forgot Password?" link, right-aligned
   - **LOG IN** button
   - "Don't have an account? Sign Up"
5. **Footer** pinned to bottom: "Powered by UM JPPHB • Water Conservation Platform", 12px, `#7A8B99`, centred.

## 8. Iconography and imagery

- Material-style rounded, filled icons, 24px, single colour (navy, electric blue or slate).
- Water, droplet and network motifs are allowed as subtle decoration. No stock photos on auth screens.

## 9. Motion **(inferred)**

- 150–250ms ease-in-out for focus, toggle and press transitions.
- Toggle thumb slides between segments. No bouncy or flashy animation.

## 10. Content and tone

- Plain, helpful, institutional English. Short labels. Sentence case for body text, UPPERCASE only for primary button labels and the logo tagline.
- Use "Water", "Infrastructure" and "Conservation" vocabulary consistently.

## 11. Rules for AI code generation

1. Use only the tokens above. Never introduce new hex values without flagging them.
2. Navy is the primary action colour. Electric Blue is for selection, focus and links. Teal is for status and active toggle indicators.
3. Keep every screen on `#F5F9FC` (or the gradient) with white cards.
4. Maintain pill buttons and rounded cards.
5. Reuse the login screen's component styles for all forms.
6. Support both Student and Staff roles wherever the UI differs by role.
7. Ensure touch targets are at least 48×48px and text contrast meets WCAG AA (§12.3, §12.5).
8. Follow the 60-30-10 colour split (§12.1) and the 8-point grid (§12.2). Sizes, spacing and radii must come from the scales.
9. Make the hit area of every small control larger than its visible shape (§12.3).
10. Every interactive component needs all states: default, focus, pressed, disabled, loading, error (§12.6).
11. Build with native Material Components and the tokens in `colors.xml` / `themes.xml` (§13). Never hard-code hex values in layouts.
12. Use the screen specs in §14 and the status and risk colours in §15 for every PRD feature. Status is always shown as colour + icon + text.

## 12. UI/UX rules

### 12.1 The 60-30-10 colour rule
Split visual weight on any screen roughly:

| Share | Role | Colours | Where |
|---|---|---|---|
| **60%** | Dominant / neutral | `#F5F9FC` background, `#FFFFFF` cards | Backgrounds, cards, inputs |
| **30%** | Secondary | `#0E2340` navy (plus `#7A8B99` slate for passive items) | Text, headings, primary buttons, icons |
| **10%** | Accent | `#1E88E5` electric blue and `#31B2D9` teal | Selected tab, focus ring, links, progress bars, status tags, active toggles |

- Measure by visual weight, not exact pixels. The login screen is the benchmark.
- The accent is a signal: "look here" or "this is active". If many things are accent-coloured, nothing stands out.
- Use one accent per component. Do not put teal and electric blue side by side on the same element.
- Error and success colours are semantic exceptions. Use them sparingly and do not count them in the ratio.
- Do not tint large areas (headers, full-screen backgrounds) with an accent colour.

### 12.2 8-point grid and type scale
- Spacing, component heights/widths, icon boxes, radii and line heights are multiples of 8: 8, 16, 24, 32, 40, 48, 56, 64.
- **Text sizes are multiples of 8:** 16, 24, 32, 40. The only exception is 12px for captions, footers, chips and taglines (§4).
- Use at most 3 text sizes on a screen (for example 32 title, 16 body, 12 caption).
- Inside a group, use 8 or 16 between items. Between groups, use 24 or 32.
- Align elements to the same left edge. Keep the 24px screen margin on every screen.

### 12.3 Touch targets: hit area bigger than the visual
- Every tappable element has a hit area of **at least 48×48px**, even when what you see is smaller (a 24px icon, 16px link text, a 32px chip, a small checkbox).
- Extend the hit area with padding or an invisible region. Do not enlarge the visual just to enlarge the hit area.
- Buttons: the whole surface, including padding, is tappable. Full-width 56px buttons are ideal.
- Keep at least 8px between adjacent hit areas. They must not overlap.
- The pressed ripple or highlight fills the whole hit area.
- Put primary actions in the lower, thumb-reachable part of the screen when the layout allows it.

```css
/* 24px icon with a 48px hit area */
.tap { position: relative; }
.tap::after { content: ""; position: absolute; inset: -12px; }
```
Material equivalents: `IconButton` (48dp by default), or wrap a control in a box with `minWidth: 48, minHeight: 48`.

### 12.4 Hierarchy and layout
- **One primary action per screen.** It is the filled navy pill. Secondary actions are outlined or text-only.
- Show hierarchy with size, weight, colour and space, in that order. Do not rely on colour alone.
- **Proximity:** related items sit close together (8–16px). Separate groups with 24–32px.
- Left-align text and forms. Centre only logos and short titles on auth screens.
- Use generous whitespace. Do not fill empty space just because it exists.
- Be consistent: the same action always looks and behaves the same everywhere.
- Follow familiar platform patterns (Jakob's law): back arrow top-left, bottom navigation with at most 5 items, standard icons.
- Limit choices per screen (Hick's law). Use progressive disclosure for advanced options.
- Make important targets big and close to where the thumb is (Fitts's law).

### 12.5 Accessibility and contrast
Ratios below are WCAG contrast ratios computed from the exact hex values. AA needs 4.5:1 for normal text, 3:1 for large text (24px regular or 18.66px bold) and for UI components and borders.

| Combination | Ratio | Verdict |
|---|---|---|
| Navy `#0E2340` on white | 15.8:1 | Safe everywhere |
| Navy on `#F5F9FC` | 14.9:1 | Safe everywhere |
| White on navy (button) | 15.8:1 | Safe |
| Navy on teal `#31B2D9` | 6.4:1 | Safe. Use this for tags on teal. |
| Navy on electric blue `#1E88E5` | 4.3:1 | Large or bold text only |
| White on electric blue `#1E88E5` | 3.7:1 | Large or bold text and UI only. Use `#1976D2` (4.6:1) for small text. |
| Electric blue on white (link text) | 3.7:1 | Not for small body text. Use bold navy, or `#1976D2`. |
| White on teal `#31B2D9` | 2.5:1 | **Fails.** Never use. |
| Slate `#7A8B99` on white | 3.5:1 | Borders and icons OK. **Fails** for small text. Use only for non-essential captions and placeholders. |
| Slate on `#F5F9FC` | 3.3:1 | Same as above |
| Error `#D93025` on white | 4.8:1 | Safe |
| Success `#1F7A4D` on white | passes AA | Safe |

Other rules:
- Never use colour as the only signal. Pair status colours with an icon or text.
- Always show a visible label. Placeholders are hints, not labels.
- Show a visible focus indicator (2px `#1E88E5`).
- Give icon-only buttons an accessible label (for example "Show password").
- Support OS text scaling up to 200% without clipping. Let containers grow.
- Respect "reduce motion": drop animations to simple fades.

### 12.6 Forms, states and feedback
- **States:** every interactive component defines default, focus, pressed, disabled, loading and error.
- **Validation:** validate on blur or submit, not on every keystroke. Put the message right under the field, say what is wrong and how to fix it (for example "Use your siswa email, e.g. name@siswa.um.edu.my"). Keep what the user typed.
- Use the right keyboard type and autofill hints for email and password, and support password managers. Offer show/hide password.
- Do not disable the submit button without explaining why. Prefer enabling it and showing the error.
- **Loading:** give feedback within 100ms of a tap. Use skeletons for lists and spinners for short actions.
- **Empty states:** explain what belongs here and offer the next action.
- **Error states:** plain language and a retry button. Never show raw error codes.
- Confirm destructive actions, or offer undo.
- Do not use dark patterns: no hidden costs, no guilt wording, no confusing opt-outs.

### 12.7 Mobile specifics
- Design portrait first. Respect safe areas (notch, home indicator).
- Keep the primary button visible above the keyboard when a form is open.
- No hover-only interactions. Everything must work by tap.
- Avoid text below 12px. Keep line length to about 40–60 characters.
- Avoid gestures as the only way to do something. Offer a visible control as well.
- Keep animations at 150–250ms and meaningful. They should explain a change, not decorate.

## 13. Android implementation notes

- **Stack:** Native Android, Java, XML layouts, Material Components, minSdk 26 (Android 8.0) up to the latest release. Layouts must look the same across versions.
- **Units:** dp for layout and spacing, sp for text. The 8-point grid and the 16/24/32/40 type scale apply to dp and sp.
- **Tokens:** define colours in `res/values/colors.xml` and styles in `themes.xml`. Suggested names: `aqua_navy`, `aqua_blue`, `aqua_teal`, `aqua_bg`, `aqua_surface`, `aqua_slate`, `aqua_alert`, `aqua_error`, `aqua_success`.
- **Components:**
  - Primary button: `MaterialButton`, 56dp high, `cornerRadius` 28dp.
  - Fields: `TextInputLayout` with the outlined box style, `boxCornerRadius` 16dp, 1dp slate stroke, 2dp electric blue when focused.
  - Student | Staff toggle: `MaterialButtonToggleGroup`.
  - Cards: `MaterialCardView`, corner radius 24dp, low elevation.
  - Status: `Chip` (non-clickable). Tabs: `BottomNavigationView`. Short feedback: `Snackbar`.
- **Dropdowns:** the PRD names `Spinner`. Prefer the exposed dropdown menu (`TextInputLayout` + `MaterialAutoCompleteTextView`) so dropdowns match the outlined fields. Use `Spinner` only as a fallback.
- **Hit areas:** set `minWidth` / `minHeight` 48dp, or use padding or `TouchDelegate` for small icons (§12.3).
- **Permissions:** ask in context, after a one-line reason: camera (capture), location (reports and flood tags), notifications (Android 13+, flood alerts). Capture location at the moment of reporting. Request background location only if a feature truly needs it.
- **System:** support edge-to-edge and safe areas, system font scaling, and TalkBack labels.
- **Language:** English only.
- **Backend (no card, free tier only):** Firebase Spark plan for Auth, Firestore and FCM. Spark has no Cloud Functions, so a small server on a free host does the Gemini call (key kept server-side, never in the APK), flood risk scoring, weather ingestion, FCM sending, rate limiting and geofence checks. Free hosts may sleep when idle, so the first request can be slow against the 8 s target. Confirm that Cloud Storage is usable on Spark before relying on it for media.
- **Gemini model:** use a current Flash or Flash-Lite model ID from Google AI Studio, stored as a config value. The PRD's "Gemini 1.5 Flash" is outdated. Free-tier prompts may be used to improve Google's products, so send only the door-sign photo and fault video.
- **Map:** **Decided:** Google Maps SDK for Android. Its API key needs a Google Cloud billing account (payment method), which the owner will check. If billing cannot be enabled, fall back to an OpenStreetMap-based library (osmdroid or MapLibre) with the same pin and colour rules (§14.11). Keep the map behind a small wrapper class so the provider can be swapped.

## 14. Screens and flows (from the PRD)

All screens use the tokens, components and rules above. Layouts here are proposed; confirm them in §16.

### 14.1 Navigation
- **Student / Staff:** bottom navigation with 5 tabs: **Home**, **Dashboard** (campus water stats and map), **My Reports** (including Local Dashboard), **Rewards** (AquaPoints and leaderboards), **Profile**.
- **Admin:** separate shell with **Queue**, **Map**, **Stats**, **Profile**.
- Role decides which shell opens after login. There is no third login toggle: a Staff account with the admin role opens the Admin shell.

### 14.2 Home (Student / Staff)
- Top: greeting, AquaPoints chip.
- Banners when relevant, stacked: active flood alert, offline / Pending Sync notice.
- **Report a Fault:** the one primary action. Large navy pill, camera icon, full width.
- **Report flooding:** two side-by-side outlined navy buttons, each a 1-tap action: **Water Pooling** and **Drain Overflow** (each with its own icon, at least 56dp high). Each tap submits at once with auto-GPS and shows a Snackbar with Undo, to catch accidental taps.
- Recent reports: up to 3 cards with status chips.
- Goal (NFR-1): first-time users finish a report in under 60 seconds. Keep the flow to capture, review, submit.

### 14.3 Capture (CameraX)
- Full-screen camera. This is the only screen that may use a dark scrim, with white controls.
- Step 1 of 2, **door sign**: framing guide and the text "Point at the door sign". Large shutter button (72dp).
- Step 2 of 2, **fault video**: record button 72dp with a circular progress ring and a timer. Minimum 5 s (stop is disabled before that), auto-stop at 10 s.
- Privacy reminder: "Photograph door signs and water fixtures only."
- Preview after each step with **Retake** and **Use this** buttons.
- Permission rationale screens for camera and location before the system dialogs.

### 14.4 AI processing (target 8 s)
- Centred progress with staged text: "Reading door sign…", "Checking the fault…", "Estimating water loss…". Teal progress bar, a Cancel text button.
- After 8 s: "Taking longer than usual" with **Keep waiting**, **Fill in manually**, **Save for later**.
- No network or server error: save to the local queue and go to the Local Report Dashboard (§14.9).

### 14.5 Verification form
- Cards (`MaterialCardView`), each with pre-filled, editable fields:
  1. **Location:** Faculty → Building → Room, with an "AI detected" badge.
  2. **Fault:** category and flow class.
  3. **Estimated water loss:** large read-only figure, for example "≈ 1,200 L/day". Non-leaking faults show "0 L/day" with the note "Operational fault, no water loss".
  4. **Receiving department:** JPPHB, Faculty Facilities or Kolej Kediaman.
  5. **Description:** multi-line, optional extra details.
  6. **Media:** photo and video thumbnails.
- "AI suggested" badges disappear once the user edits a field.
- Sticky bottom **SUBMIT REPORT** button (primary). **Retake** is a text link.

### 14.6 Duplicate check and "Me Too"
- Bottom sheet: "A report already exists for this location". Shows the existing report's photo, summary and status chip.
- Primary **ME TOO** (adds priority instead of a new ticket). Secondary outlined **THIS IS A DIFFERENT ISSUE**.

### 14.7 Submission success
- Check icon, report reference, "Report submitted".
- **Decided:** AquaPoints are credited only after an admin validates the ticket. So show "AquaPoints pending: you'll earn them once an admin validates your report" (no points total yet).
- When the report is validated, send an in-app (and push) notification, then show the credited points with a count-up animation that respects reduced motion.
- Buttons: **View my report** (primary), **Done**.

### 14.8 My Reports and case tracking
- List of report cards: thumbnail, location, category, status chip.
- Detail: timeline **Pending → Verified → In Progress → Resolved**, plus Reopened when it applies. Shows the admin's "after" photo when resolved.
- "Is it fixed?" prompt: **Yes, fixed** and **Not fixed** with equal visual weight, so neither is hidden. A "Not fixed" answer shows a short thank-you and what happens next.

### 14.9 Local Report Dashboard (offline)
- Banner: "You're offline. Reports upload automatically when you're back online."
- Each queued report has a **Pending Sync** chip and a **Retry now** text button. Synced items change to their normal status.
- Never lose data: an unsent report stays listed until it uploads (NFR-4).

### 14.10 Flood spotting and alerts
- **1-tap flood tags:** **Water Pooling** and **Drain Overflow**. Each tap tags GPS and shows a Snackbar with Undo and an optional **Add photo** action.
- If the user is more than 100 m from the spot: "Move closer to the spot to report it" (geofence rule).
- **Alert card / push notification:** icon + risk level text + zone name + one line of advice ("Avoid Jalan … low area"). Never colour alone.
- Alerts are high-priority notifications with a clear title. Tapping one opens the flood detail with a map and nearby reports.

### 14.11 Dashboard, rewards and profile
- **Campus Water Dashboard:** KPI cards (litres lost, litres saved, active defects), one line or bar chart, a map with defect pins, and a faculty/college breakdown.
- **Chart colours:** navy, electric blue, teal and slate, plus direct labels or patterns so charts work without colour. Map pins differ by shape or icon as well as colour.
- **Rewards:** AquaPoints balance (credited points only, with "N pending" shown beneath), points log, redeem options (library printing credits, food vouchers, college merit points), leaderboards (individuals; faculty/college).
- Points log entries have two states, shown as chips with an icon and text: **Pending** (report not validated yet) and **Credited**.
- **Profile:** name, role, activity history, submitted reports, sign out.

### 14.12 Admin
- **Queue:** list ranked by priority score (litres/day + Me-Too count). Each row: location, category, litres/day, Me-Too count, status chip, receiving department.
- **Detail:** video and photos, AI estimate, status controls, department. Marking a ticket **Resolved** requires an "after" photo.
- Denser rows are allowed. Tap targets, type scale and colours stay the same.

## 15. Status, risk and priority colours

Status chips use a tinted fill, a small icon and a **navy 12sp label**. The label and icon carry the meaning, colour only reinforces it. Navy on every tint below is at least 7:1.

| State | Chip fill | Icon colour | Icon (suggested) |
|---|---|---|---|
| Pending | `#ECEFF2` | `#7A8B99` | clock |
| Verified | `#E3F0FC` | `#1E88E5` | check |
| In Progress | `#DDF3FA` | `#31B2D9` | wrench |
| Resolved | `#E1F2EA` | `#1F7A4D` | double check |
| Reopened / Not fixed | `#FBE6E4` | `#D93025` | refresh |
| Pending Sync (offline) | `#ECEFF2` with 1dp `#7A8B99` outline | `#7A8B99` | cloud with arrow |

**Flood risk levels** (the brand uses teal for warnings, but teal is too weak for safety alerts, so risk uses amber and red):

| Level | Style |
|---|---|
| Low | Teal tint `#DDF3FA`, navy text, water-drop icon |
| Elevated | Amber tint `#FEF1D9` with `#F5A623` icon or border, navy text, warning icon |
| Critical | Solid `#D93025` fill, white text (4.8:1), warning icon, bold label |

**Priority:** show as text (High / Medium / Low) with an icon. The score thresholds are not defined in the PRD (§16).

## 16. Decisions and open questions

**Decided:** Flood zones are circles now, polygons later. There are two flood tags: Water Pooling and Drain Overflow. A flood tag earns AquaPoints once, when an admin validates it or 2+ nearby reports confirm it (whichever comes first), for both tag types; until then the points log shows it as Pending. Admin is a role on a Staff account (no third login toggle). AquaPoints are credited after an admin validates the ticket. No payment card, so free tiers only (no Firebase Blaze, no Cloud Functions). English only.

**Still open:**

- **Footer wording:** "Powered by UM JPPHB" implies an official partnership, but the PRD says the app is a standalone prototype. Keep it, or use "Prototype for UM water conservation"?
- **Flood colours:** confirm amber and red for safety alerts instead of the brand teal.
- **Priority thresholds:** the PRD formula (litres/day + Me-Too count) has no High / Medium / Low cut-offs. The sum also adds two different units.
- **Other point sources:** do Me-Too votes and repair confirmations credit instantly or after validation?
- **Navigation:** confirm the proposed bottom tabs (§14.1).
- **Fonts and assets:** UI font (Android default Roboto vs a brand font), exported logo files.
- **Map billing:** the owner will check whether a Google Maps API key can be created without a card. If not, use the OpenStreetMap fallback (§13).
- **Campus data:** the room registry and flood zones still have to be collected (§17).
- **Dark mode:** none specified. Assume light only.
- **Staff login:** placeholder email domain.

## 17. Campus data to prepare

Two small datasets drive the AI and the flood engine. Neither is needed to start the app skeleton. They are needed before the AI reporting and flood features can be tested. The values below are placeholders, not real UM data.

### 17.1 Location registry (for door-sign OCR)
The AI reads the door sign and matches the text to this list (Faculty → Building → Room). Scope: 1–2 faculties and 1–2 residential colleges (PRD §9). Start with about 20–50 rooms.

```json
{
  "id": "SITE-BLDG-ROOM",
  "siteType": "faculty | college",
  "site": "<faculty or college name>",
  "building": "<building name>",
  "room": "<text exactly as on the door sign>",
  "aliases": ["<short forms, English/Malay variants>"],
  "lat": 0.0,
  "lng": 0.0,
  "receiver": "JPPHB | <faculty facilities> | <college office>"
}
```
- Collect it by walking the areas, photographing each door sign, and typing the data into a spreadsheet. Export it to JSON or a Firestore collection.
- The same photos become test images for the OCR step.
- Keep the text exactly as printed, then add aliases for common variants.

### 17.2 Flood zones
Low-lying spots where water pools. Used to scope alerts and to check the 100 m reporter geofence.

```json
{
  "id": "zone-01",
  "name": "<place name>",
  "lat": 0.0,
  "lng": 0.0,
  "radiusM": 300,
  "notes": "<for example, drain blocks easily>"
}
```
- 5–10 zones are enough for the prototype. Find them by asking students and staff, and by checking past photos. Get the coordinates by long-pressing the spot in Google Maps.
- The risk weights (w1, w2) and the critical threshold are tuned later with simulated rain, as in the PRD tests.
- **Decided:** zones are circles (center + radius) for now. Polygons may come later, so keep the zone check behind one method (for example `contains(lat, lng)`) so the shape can change without touching the rest of the code. The PRD's "Spatial Risk Polygons" payload is a list of circles for now.
