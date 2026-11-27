# AquaTriage — DESIGN.md

> Design source of truth for AI models and developers building AquaTriage screens.
> Values marked **(inferred)** were read off the login mockup or derived from the 135° split-complementary palette. Confirm or override them. Do not invent colours, fonts or styles outside this file.

## 1. Product

- **Name:** AquaTriage
- **Tagline / subtitle:** University of Malaya • Campus Infrastructure (logo lockup variant: "UM INFRASTRUCTURE & CONSERVATION")
- **Purpose:** AI-driven campus infrastructure maintenance and water conservation app for University of Malaya. The user snaps a door sign and records a 5–10 s video of a fault, the AI fills in location, defect type, estimated litres/day lost and receiving department, and the user confirms. It also offers 1-tap flood spotting with early-warning alerts and an AquaPoints reward system.
- **Users:** Three roles: **Student** (main reporter and flood spotter), **Staff** (academic/support, secondary reporter) and **Admin** (JPPHB, faculty facilities or college management who triage and resolve tickets). **Decided:** Admin is a role on a Staff account. The login keeps the Student | Staff toggle, and a Staff account with the admin role opens the Admin shell after sign-in.
- **Footer credit:** "Powered by UM JPPHB • Water Conservation Platform". The PRD says the app is a standalone prototype with no live JPPHB integration, so confirm this wording is approved before release (§16).
- **Platform:** Native Android (Java, XML layouts, Material Components), minimum Android 8.0 (API 26), portrait-first. See §13. Because of this, every "px" in this file means **dp** for layout and **sp** for text.
- **Feel:** Clean, calm, trustworthy, institutional. Water and technology balanced with warm amber callouts. Soft gradients, generous whitespace, rounded shapes.
- **Example login screen:**    
![Login screen](./example_login.png)

## 2. Logo

- **Mark:** A water droplet (blue gradient `#3568AD` to `#548CDA`) containing the monogram **A** over **T**, with faint circuit or network nodes on the lower half, suggesting data and smart monitoring. The A sits in the upper (pointed) part of the drop, the T in the rounded base.
- **Wordmark:** "AquaTriage" in a geometric sans. In the logo lockup, "Aqua" is bold navy (`#0E2340`) and "Triage" is regular weight in mid-blue (`#3568AD`). On the login screen the whole wordmark is bold navy.
- **Lockups:**
  - Icon only (droplet).
  - Stacked: droplet, then wordmark, then small uppercase tagline "UM INFRASTRUCTURE & CONSERVATION" (letter-spaced).
- **Rules:**
  - Place on `#F9FBFD` or `#FFFFFF` only.
  - Keep clear space of at least the height of the "T" around the mark.
  - Never recolour, stretch, rotate or add effects.
  - Use the supplied image files. Do not redraw the logo. (Files: `assets/logo-icon.png`, `assets/logo-lockup.png` — export from the brand PDF.)
- **Logo image:**    
![AquaTriage logo](./logo.png)

## 3. Colour tokens (135° Split-Complementary System)

Built around a primary deep-blue ramp (`215°` hue), a cool neutral ramp (`200°–210°`), and a split-complementary warm amber accent (`35°–36°`).
**Color palette:**    
![Color palette](./color_palette.png)

### Primary Blue Ramp (Brand & Interactive)
| Token | Name | Hex | Use |
|---|---|---|---|
| `color.primary` | Deep Navy | `#0E2340` | Main titles, primary buttons (`LOG IN`), body text, wordmark |
| `color.primaryDark` | Royal Navy | `#214474` | Pressed state on primary buttons, secondary headers, dark badges |
| `color.primaryMid` | Steel Blue | `#3568AD` | High-contrast links, active icons, "Triage" wordmark, chart bars |
| `color.secondary` | Cornflower Blue | `#548CDA` | Selected "Student"/"Staff" tab, focused input outline and floating label |
| `color.blueSoft` | Sky Blue | `#89AFE5` | Secondary chart series, decorative water accents, subtle highlights |
| `color.blueTint` | Periwinkle Tint | `#C1D5F1` | Gradient end stop, verified chip fill, selected row highlight |
| `color.background` | Ice White | `#F9FBFD` | App background (soft gradient base) |

### Warm Amber Ramp (135° Accent & Safety)
| Token | Name | Hex | Use |
|---|---|---|---|
| `color.accent` | Warm Amber | `#EFAB4D` | Active switches/toggles, progress bars, AquaPoints highlights, elevated flood alerts |
| `color.accentTint` | Soft Apricot | `#F9DBB7` | Elevated alert chip background, pending points badge tint |
| `color.accentMid` | Ochre Gold | `#BF883C` | Amber badge borders, active warning icons (use dark text/icons) |
| `color.accentDark` | Bronze Umber | `#402B0E` | High-contrast dark ink on `#EFAB4D` or `#F9DBB7` surfaces (never use as a general UI surface) |

*(Note: Mid-dark browns `#966A2D`, `#6B4B1E`, and `#190F03` from the generated amber scale are excluded from general UI components to keep the interface clean and institutional.)*

### Neutral & Surface Ramp
| Token | Name | Hex | Use |
|---|---|---|---|
| `color.surface` | Pure White | `#FFFFFF` | Cards, form containers, inputs, text/icons on `#0E2340` |
| `color.neutralTint` | Cloud Gray | `#EDEFF0` | Progress bar tracks, pending status chips, subtle dividers |
| `color.toggleTrack` | Silver Gray | `#C2C9CC` | Unselected segment of the Student/Staff toggle, disabled outlines |
| `color.border` | Cool Gray | `#9BA3A8` | Input default borders, inactive icons |
| `color.muted` | Slate Gray | `#7B8285` | Placeholders, captions, passive text, footer text |
| `color.textSecondary` | Charcoal Slate | `#595F61` | Secondary body copy, unselected tab labels (passes AA on white) |
| `color.inkDark` | Obsidian Gray | `#191B1C` | High-emphasis neutral ink when pure neutral black is needed |

### Semantic Exceptions (Kept for WCAG Safety)
| Token | Name | Hex | Use |
|---|---|---|---|
| `color.error` | Error Red | `#D93025` | Validation errors, critical flood risk fill (`#FBE6E4` for soft tint) |
| `color.success` | Success Green | `#1F7A4D` | Resolved/verified completion states (`#E1F2EA` for soft tint) |

**Background:** Vertical or diagonal gradient from `#F9FBFD` to `#C1D5F1` (at 20–30% opacity so it reads as a soft icy wash), with subtle translucent wave shapes in the corners.

**Contrast:** Measured ratios and rules are in §12.5. Deep navy (`#0E2340`) and charcoal (`#595F61`) are safe on white; cornflower blue (`#548CDA`) and slate gray (`#7B8285`) are **not** safe for small body text on white. Always use `#0E2340` or `#402B0E` text on top of `#EFAB4D`.

**Colour proportion:** Follow the 60-30-10 rule (§12.1).

## 4. Typography **(inferred)**

- **Family:** Roboto (UI text, matches the Material look in the mockup). Fallback: system sans-serif. The logo uses a separate geometric sans (Montserrat-like). Do not use it for UI text.

Text sizes and line heights are multiples of 8 (see §12.2). The type scale is **16 / 24 / 32 (/ 40)**, with one exception for small captions.

| Role | Size / line height / weight | Colour |
|---|---|---|
| Screen title / app name | 32 / 40 / Bold | `#0E2340` |
| Section heading | 24 / 32 / Medium | `#0E2340` |
| Subtitle | 16 / 24 / Regular | `#0E2340` |
| Body | 16 / 24 / Regular | `#0E2340` (secondary `#595F61`) |
| Input text and placeholder | 16 / 24 / Regular | `#0E2340` (placeholder `#7B8285`) |
| Button label | 16 / 24 / Bold, uppercase | `#FFFFFF` (on `#0E2340`) or `#0E2340` (on `#EFAB4D`) |
| Inline link (e.g. "Sign Up") | 16 / 24 / Bold | `#0E2340` or `#3568AD` |
| Caption, footer, status chip, logo tagline | 12 / 16 / Regular or Medium | `#7B8285` (non-essential) or `#0E2340` (essential) |

**Exception:** 8px text is unreadable, so captions use 12px (a multiple of 4). It is the only non-multiple-of-8 text size. Do not add others.

## 5. Shape, spacing, elevation **(inferred)**

- **Spacing scale (8-point grid):** 8, 16, 24, 32, 40, 48, 56, 64 px. 4px is allowed only for tight icon-to-label gaps. Screen horizontal padding: 24px.
- **Radii:** card 24px; input 16px; toggle and button fully pill-shaped (radius = height / 2).
- **Elevation:**
  - Cards: soft diffuse shadow, e.g. `0 8px 24px rgba(14,35,64,0.08)`.
  - Primary button: small shadow, e.g. `0 4px 12px rgba(14,35,64,0.25)`.
- **Card:** white (`#FFFFFF`, can be ~90% opaque over the gradient), 1px `#EDEFF0` border optional.

## 6. Components

### Segmented toggle (role selector: Student | Staff)
- Full width of card, height 48px, pill-shaped track in `color.toggleTrack` (`#C2C9CC`). Each segment is a full-height tap target.
- Selected segment: pill filled `#548CDA` (or `#3568AD` when strict 4.5:1 AA contrast is required for small labels), white bold label.
- Unselected segment: transparent, `#595F61` charcoal slate label, regular weight.
- Selected role changes the email placeholder (Student: `e.g., student@siswa.um.edu.my`; Staff: use a staff UM domain placeholder).

### Text field (outlined, floating label)
- Height 56px, radius 16px, white fill. The whole field is the tap target.
- **Default:** 1px border `#9BA3A8`; label "Email Address" / "Password" sits on the border line in `#7B8285`.
- **Focused:** 2px border `#548CDA`; label and leading icon turn `#3568AD` (for crisp legibility) with `#548CDA` stroke.
- **Leading icon:** filled glyph (person-with-mail for email, padlock for password), 24px; `#3568AD` when focused, `#7B8285` otherwise.
- **Password:** masked dots; trailing eye / eye-slash icon to toggle visibility.
- **Error:** border and helper text `color.error` (`#D93025`).

### Primary button (LOG IN)
- Full width, height 56px, pill shape, fill `#0E2340`, white bold uppercase label, soft shadow. The entire pill is tappable.
- **Pressed:** shift fill to `#214474` or add ripple.
- **Disabled:** 40% opacity.
- **Loading:** replace label with white circular spinner.

### Text links
- "Forgot Password?": right-aligned under the password field, 16px, `#0E2340` or `#3568AD`. The visible text is small, but the tap area is at least 48px tall (§12.3).
- "Don't have an account? **Sign Up**": centred under the button; normal text (`#595F61`) plus bold `#0E2340` link.

### Status tags / progress (for later screens)
- Pill chips, 12px bold text.
- Highlight / Warning / Points: `#EFAB4D` fill with **deep navy (`#0E2340`)** or **bronze (`#402B0E`)** text. Never white text on `#EFAB4D`.
- Progress bars: track `#EDEFF0`, fill `#EFAB4D` (for AquaPoints/rewards) or `#548CDA` (for standard loading/steps).

## 7. Screen spec: Login (reference screen)

Vertical layout, centred, on gradient background (`#F9FBFD` with subtle `#C1D5F1` wash):

1. **Logo icon** (droplet), 104px tall, centred, 64px below the top safe area.
2. **Wordmark** "AquaTriage", bold `#0E2340`, 32px.
3. **Subtitle** "University of Malaya • Campus Infrastructure", 16px, `#0E2340`.
4. **Login card** (white, radius 24, shadow, padding 24px) containing, in order, with 16px gaps:
   - Student | Staff segmented toggle
   - Email Address field (focused style in mockup)
   - Password field with visibility toggle
   - "Forgot Password?" link, right-aligned
   - **LOG IN** button (`#0E2340`)
   - "Don't have an account? Sign Up"
5. **Footer** pinned to bottom: "Powered by UM JPPHB • Water Conservation Platform", 12px, `#7B8285`, centred.

## 8. Iconography and imagery

- Material-style rounded, filled icons, 24px, single colour (`#0E2340`, `#3568AD`, `#548CDA`, or `#7B8285`).
- Water, droplet and network motifs are allowed as subtle decoration. No stock photos on auth screens.

## 9. Motion **(inferred)**

- 150–250ms ease-in-out for focus, toggle and press transitions.
- Toggle thumb slides between segments. No bouncy or flashy animation.

## 10. Content and tone

- Plain, helpful, institutional English. Short labels. Sentence case for body text, UPPERCASE only for primary button labels and the logo tagline.
- Use "Water", "Infrastructure" and "Conservation" vocabulary consistently.

## 11. Rules for AI code generation

1. Use only the tokens in §3. Never introduce new hex values without flagging them.
2. Deep Navy (`#0E2340`) is the primary action colour. Cornflower/Steel Blue (`#548CDA` / `#3568AD`) is for selection, focus and links. Warm Amber (`#EFAB4D`) is the 135° accent for active indicators, rewards, and elevated alerts.
3. Keep every screen on `#F9FBFD` (or the soft `#F9FBFD` → `#C1D5F1` wash) with `#FFFFFF` cards.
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
| **60%** | Dominant / neutral | `#F9FBFD` background, `#FFFFFF` cards, `#EDEFF0` / `#C2C9CC` dividers & tracks | Backgrounds, cards, inputs, subtle borders |
| **30%** | Secondary | `#0E2340` / `#214474` navy, plus `#595F61` / `#7B8285` grays | Text, headings, primary buttons, icons, passive labels |
| **10%** | Accent | `#EFAB4D` warm amber (135° accent) & `#548CDA` / `#3568AD` mid-blues | Selected tab, focus ring, links, progress bars, AquaPoints, alert chips |

- Measure by visual weight, not exact pixels. The login screen is the benchmark.
- Warm amber (`#EFAB4D`) is a high-visibility signal: "look here", "points/reward", or "caution". Keep it strictly within the 10% budget so the calm water aesthetic remains dominant.
- Use one accent per component. Do not put `#EFAB4D` and `#548CDA` side by side on the same small control.
- Error (`#D93025`) and success (`#1F7A4D`) colours are semantic exceptions. Use them sparingly and do not count them in the ratio.
- Do not tint large areas (headers, full-screen backgrounds) with `#EFAB4D` or `#548CDA`.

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
- **One primary action per screen.** It is the filled `#0E2340` navy pill. Secondary actions are outlined or text-only.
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
| Deep Navy `#0E2340` on white | 15.8:1 | Safe everywhere |
| Deep Navy `#0E2340` on `#F9FBFD` | 15.3:1 | Safe everywhere |
| White on Deep Navy `#0E2340` (button) | 15.8:1 | Safe |
| Charcoal `#595F61` on white | 6.4:1 | Safe for secondary body text and unselected tabs |
| Steel Blue `#3568AD` on white | 5.6:1 | Safe for links, small text, and icons |
| Deep Navy `#0E2340` on Warm Amber `#EFAB4D` | 7.9:1 | Safe. Use for badges, alerts, and amber chips |
| Bronze `#402B0E` on Soft Apricot `#F9DBB7` | 10.2:1 | Safe. Use for elevated alert chips |
| White on Cornflower Blue `#548CDA` | 3.4:1 | Large/bold text and UI fills only. Use `#3568AD` for small text |
| Cornflower Blue `#548CDA` on white | 3.4:1 | Borders and icons OK. Not for small body text |
| White on Warm Amber `#EFAB4D` | 2.0:1 | **Fails.** Never put white text on amber |
| Slate Gray `#7B8285` on white | 3.9:1 | Borders and icons OK. Use only for non-essential captions/placeholders |
| Error `#D93025` on white | 4.8:1 | Safe |
| Success `#1F7A4D` on white | 5.1:1 | Safe |

Other rules:
- Never use colour as the only signal. Pair status colours with an icon or text.
- Always show a visible label. Placeholders are hints, not labels.
- Show a visible focus indicator (2px `#548CDA`).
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
- **Tokens:** define colours in `res/values/colors.xml` and styles in `themes.xml`. Suggested names:
  - Blue ramp: `aqua_navy` (`#0E2340`), `aqua_navy_dark` (`#214474`), `aqua_blue_strong` (`#3568AD`), `aqua_blue` (`#548CDA`), `aqua_blue_soft` (`#89AFE5`), `aqua_blue_tint` (`#C1D5F1`), `aqua_bg` (`#F9FBFD`).
  - Amber ramp: `aqua_amber` (`#EFAB4D`), `aqua_amber_tint` (`#F9DBB7`), `aqua_amber_mid` (`#BF883C`), `aqua_amber_ink` (`#402B0E`).
  - Neutrals & Semantic: `aqua_surface` (`#FFFFFF`), `aqua_neutral_tint` (`#EDEFF0`), `aqua_track` (`#C2C9CC`), `aqua_border` (`#9BA3A8`), `aqua_slate` (`#7B8285`), `aqua_charcoal` (`#595F61`), `aqua_ink` (`#191B1C`), `aqua_error` (`#D93025`), `aqua_success` (`#1F7A4D`).
- **Components:**
  - Primary button: `MaterialButton`, 56dp high, `cornerRadius` 28dp, `backgroundTint` `@color/aqua_navy`.
  - Fields: `TextInputLayout` with the outlined box style, `boxCornerRadius` 16dp, 1dp `@color/aqua_border` stroke, 2dp `@color/aqua_blue` when focused.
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
- Top: greeting, AquaPoints chip (`#F9DBB7` fill, `#402B0E` text, `#EFAB4D` icon).
- Banners when relevant, stacked: active flood alert, offline / Pending Sync notice.
- **Report a Fault:** the one primary action. Large `#0E2340` navy pill, camera icon, full width.
- **Report flooding:** two side-by-side outlined navy buttons, each a 1-tap action: **Water Pooling** and **Drain Overflow** (each with its own icon, at least 56dp high). Each tap submits at once with auto-GPS and shows a Snackbar with Undo, to catch accidental taps.
- Recent reports: up to 3 cards with status chips.
- Goal (NFR-1): first-time users finish a report in under 60 seconds. Keep the flow to capture, review, submit.

### 14.3 Capture (CameraX)
- Full-screen camera. This is the only screen that may use a dark scrim (`#191B1C`), with white controls.
- Step 1 of 2, **door sign**: framing guide and the text "Point at the door sign". Large shutter button (72dp).
- Step 2 of 2, **fault video**: record button 72dp with a circular progress ring (`#EFAB4D`) and a timer. Minimum 5 s (stop is disabled before that), auto-stop at 10 s.
- Privacy reminder: "Photograph door signs and water fixtures only."
- Preview after each step with **Retake** and **Use this** buttons.
- Permission rationale screens for camera and location before the system dialogs.

### 14.4 AI processing (target 8 s)
- Centred progress with staged text: "Reading door sign…", "Checking the fault…", "Estimating water loss…". `#548CDA` progress bar on `#EDEFF0` track, a Cancel text button.
- After 8 s: "Taking longer than usual" with **Keep waiting**, **Fill in manually**, **Save for later**.
- No network or server error: save to the local queue and go to the Local Report Dashboard (§14.9).

### 14.5 Verification form
- Cards (`MaterialCardView`), each with pre-filled, editable fields:
  1. **Location:** Faculty → Building → Room, with an "AI detected" badge (`#C1D5F1` tint, `#0E2340` text).
  2. **Fault:** category and flow class.
  3. **Estimated water loss:** large read-only figure, for example "≈ 1,200 L/day". Non-leaking faults show "0 L/day" with the note "Operational fault, no water loss".
  4. **Receiving department:** JPPHB, Faculty Facilities or Kolej Kediaman.
  5. **Description:** multi-line, optional extra details.
  6. **Media:** photo and video thumbnails.
- "AI suggested" badges disappear once the user edits a field.
- Sticky bottom **SUBMIT REPORT** button (primary `#0E2340`). **Retake** is a text link.

### 14.6 Duplicate check and "Me Too"
- Bottom sheet: "A report already exists for this location". Shows the existing report's photo, summary and status chip.
- Primary **ME TOO** (adds priority instead of a new ticket). Secondary outlined **THIS IS A DIFFERENT ISSUE**.

### 14.7 Submission success
- Check icon (`#1F7A4D`), report reference, "Report submitted".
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
- **Chart colours:** `#0E2340` navy, `#3568AD` steel blue, `#89AFE5` sky blue, and `#EFAB4D` warm amber (for key targets/thresholds), plus direct labels or patterns so charts work without colour. Map pins differ by shape or icon as well as colour.
- **Rewards:** AquaPoints balance (credited points only, with "N pending" shown beneath), points log, redeem options (library printing credits, food vouchers, college merit points), leaderboards (individuals; faculty/college).
- Points log entries have two states, shown as chips with an icon and text: **Pending** (`#F9DBB7` tint, `#402B0E` text) and **Credited** (`#E1F2EA` tint, `#0E2340` text).
- **Profile:** name, role, activity history, submitted reports, sign out.

### 14.12 Admin
- **Queue:** list ranked by priority score (litres/day + Me-Too count). Each row: location, category, litres/day, Me-Too count, status chip, receiving department.
- **Detail:** video and photos, AI estimate, status controls, department. Marking a ticket **Resolved** requires an "after" photo.
- Denser rows are allowed. Tap targets, type scale and colours stay the same.

## 15. Status, risk and priority colours

Status chips use a tinted fill, a small icon and a **deep navy (`#0E2340`) 12sp label**. The label and icon carry the meaning, colour only reinforces it. Navy on every tint below is at least 9:1.

| State | Chip fill | Icon colour | Icon (suggested) |
|---|---|---|---|
| Pending | `#EDEFF0` | `#595F61` | clock |
| Verified | `#C1D5F1` | `#3568AD` | check |
| In Progress | `#F9DBB7` | `#BF883C` | wrench |
| Resolved | `#E1F2EA` | `#1F7A4D` | double check |
| Reopened / Not fixed | `#FBE6E4` | `#D93025` | refresh |
| Pending Sync (offline) | `#EDEFF0` with 1dp `#9BA3A8` outline | `#595F61` | cloud with arrow |

**Flood risk levels** (using the 135° split-complementary amber ramp for Low/Elevated and Error Red for Critical):

| Level | Style |
|---|---|
| Low | Periwinkle tint `#C1D5F1` with `#3568AD` icon, `#0E2340` navy text, water-drop icon |
| Elevated | Soft Apricot tint `#F9DBB7` with `#EFAB4D` / `#BF883C` icon and border, `#402B0E` or `#0E2340` text, warning icon |
| Critical | Solid `#D93025` fill, `#FFFFFF` white text (4.8:1), warning icon, bold label |

**Priority:** show as text (High / Medium / Low) with an icon. The score thresholds are not defined in the PRD (§16).

## 16. Decisions and open questions

**Decided:** Flood zones are circles now, polygons later. There are two flood tags: Water Pooling and Drain Overflow. A flood tag earns AquaPoints once, when an admin validates it or 2+ nearby reports confirm it (whichever comes first), for both tag types; until then the points log shows it as Pending. Admin is a role on a Staff account (no third login toggle). AquaPoints are credited after an admin validates the ticket. No payment card, so free tiers only (no Firebase Blaze, no Cloud Functions). English only. Colour system updated to the 135° split-complementary palette (`#0E2340` blue ramp + `#EFAB4D` warm amber accent + `#EDEFF0`–`#191B1C` cool neutrals).

**Still open:**

- **Footer wording:** "Powered by UM JPPHB" implies an official partnership, but the PRD says the app is a standalone prototype. Keep it, or use "Prototype for UM water conservation"?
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