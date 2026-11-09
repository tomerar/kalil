# Feature Spec: Kalil Easy Mode (003)

**Status**: Approved 2026-11-08 · **Created**: 2026-11-08 · **Input**: owner's first real install of
1.0.1 and `audit.md` (63 findings: 13 S1, 33 S2, 17 S3).

## Why

Kalil 1.0 is correct but not *obvious*. The owner — non-technical, Hebrew, on a OnePlus 10T — hit
dead ends in his first ten minutes: an error that named the wrong problem, a Settings page with no
directions, and a camera that silently does nothing without a key he was never asked for. His standard:
**"easy and simple; I shouldn't have to guess anything."** Because consistency of tracking is his main
struggle (product brief), every moment of confusion is a reason to stop logging.

## Principles (binding for all UI from now on; added to `docs/design-system.md` Part A)

- **P1 No guessing.** Every screen answers *what is this, what do I do now, what happens next*.
- **P2 The app fixes what it can compute.** Never block the owner on something derivable (meal times
  from wake/sleep, folder location, quiet hours from sleep). Offer the fix as one tap.
- **P3 Errors are help.** Each message says what happened, *where* (the field is marked), and the next
  step as a button. No jargon, no file paths, no "API/token/sync/model". Numbers carry units and ranges.
- **P4 Never strand him in Settings.** Every hand-off follows `SystemHandoff` (explain → most specific
  deep link → detect on return → confirm), and every in-app "go to Settings" lands on the exact section.
- **P5 Visible, not hidden.** No primary function behind long-press or swipe only; gestures are extras.
- **P6 Nothing half-set-up is shown as working.** Features needing setup (photo AI, Claude, steps) show
  a setup card with the time it takes, not a spinner or an empty tab.
- **P7 One name, one language.** "קליל" everywhere; no English leftovers in Hebrew UI.

## User stories

- **US-E1 Unblocked first run (P1).** I finish onboarding in under 5 minutes without help, and at the
  end photo logging, reminders and backup all *work*. *Test*: fresh install, no instructions,
  Hebrew, OnePlus → all three verified working; zero dead ends.
  *D-52 (1.3.0): "photo logging works" = the optional "Claude מזהה בשבילך" step explained the Claude
  flow; there is no photo key to verify.*
- **US-E2 My day, set for me (P1).** I enter wake and sleep; meals, quiet hours and reminders arrive
  pre-set around them; I can adjust any meal; problems appear on the exact meal with a "תקן לי" button.
  *Test*: the 08:30 case → breakfast auto-moves to 09:00–10:30 with an undo note; no error shown.
- **US-E3 Settings that take me there (P1).** Every banner, notification and "fix" button opens the exact
  place; system hand-offs explain the steps first and confirm success after.
- **US-E4 Log any way in one tap (P1).** One tap on the main button shows all ways to log, labelled;
  without a photo key I am offered setup (2 min) or logging without a photo — never a stuck spinner.
  *D-52 (1.3.0): no photo key; the first item is "צלם ב-Claude" (opens the Claude app, or its Play Store
  page), with "הדבק מ-Claude" next to it.*
- **US-E5 Words I understand (P2).** All copy follows `copy-fixes.md`; no jargon or developer text.
- **US-E6 Simple Settings (P2).** Six clear sections + Advanced; each shows its current state.
- **US-E7 Small daily comforts (P2).** Swipe-to-delete with undo, go back a day, visible craving button,
  fasting start/end on its card, notification actions confirm what they saved.

## Functional requirements

- **FR-E01** `:core` `MealPlanSuggester`: meals from wake/sleep (breakfast wake+30m…+2h; lunch ~12:30–14:00,
  ≥3h after breakfast; snack midway; dinner ends ≥30 min before quiet start). Test-first.
- **FR-E02** `DaySetup.check` returns per-meal problems `{meal, kind, suggestedFix}` with kinds
  MEAL_BEFORE_WAKE, MEAL_AFTER_QUIET, WINDOW_ORDER (true inversions only), SHORT_DAY (with AM/PM guess).
  Live validation; inline messages under the meal; red outline + icon on the time button.
- **FR-E03** Untouched meals follow wake/sleep changes; touched meals get a suggestion instead. Continue
  never blocks: it applies remaining fixes and confirms ("סידרנו ארוחה אחת לפי היום שלך"). Skip keeps
  entered wake/sleep.
- **FR-E04** Day setup component reused in Settings › "היום שלי" (wake, sleep, meals, quiet hours shown
  as "מחושב מהשינה").
- **FR-E05** `SystemHandoff` component + intent table (`audit.md` §4) for notifications, battery, OnePlus
  extras, exact alarms, Health Connect, backup folder, photo key. Every `startActivity` guarded.
- **FR-E06** `SettingsRoute(section)`; every banner/notification/CTA deep-links to its section.
- **FR-E07** Notification permission asked only on the Reminders step (or after onboarding finishes);
  permanent denial → app notification settings via `SystemHandoff`.
- **FR-E08** Photo key wizard (Settings and an optional onboarding step "זיהוי אוכל מתמונה — 2 דקות"):
  open aistudio.google.com/apikey → paste (validates `AIza…`) → automatic test → plain result. Camera
  entry points check for a key first (US-E4). **Removed by D-52 (T354):** no key; the onboarding step is
  now the optional "Claude מזהה בשבילך" explainer with a link to the skill install guide, and Settings ›
  "זיהוי אוכל" shows the Claude guide and paste.
- **FR-E09** Main button: one tap opens a labelled sheet (צלם · מהאחרונים · ברקוד · כתוב מה אכלת ·
  ידני · בא לי לנשנש); long-press opens the camera directly. Coach-mark text matches.
  *D-52 (T353): the sheet is צלם ב-Claude · הדבק מ-Claude · מהאחרונים / חיפוש · ברקוד · הזנה ידנית · בא לי
  לנשנש, then water, weight, workout; long-press goes straight to "צלם ב-Claude" (the Claude app).*
- **FR-E10** Claude tab hidden until sync is configured (owner); coach shows a setup card when no key; no "next review" when
  not set up; every sync error mapped to a specific message; no developer paths anywhere.
  *D-52: there is no in-app coach (or key) any more. The tab shows only when repo and token are saved, at
  least one review has synced, and the token isn't refused (`claudeTabVisible`, DR-25).*
- **FR-E11** Settings IA per `audit.md` §5; backup status card; single Reminders screen with times.
- **FR-E12** Copy: all entries in `copy-fixes.md`, both languages; lint check that fails the build on
  "כליל", "ops/", ".md", "API", "token" in user-facing Hebrew strings (allow-list for brand names).
- **FR-E13** Daily comforts: swipe-to-delete + undo on Today; ‹ day › switcher (hide "יומן" tab until
  then); craving chip in afternoon/evening + 10-min timer as notification; fasting start/end buttons;
  weigh-in notification confirms or explains; validation messages name field and range; onboarding
  progress "שלב X מתוך Y"; folder picker opens at Documents and confirms the chosen folder by name.

## QA (process change)

- **Seventh QA shape: "first-time"** — for every flow, a zero-knowledge pass: no prior context, Hebrew,
  touch input, typing one character at a time, permissions denied twice, OEM battery settings. Checklist:
  P1–P7 above + "can he tell what to do next on every screen?" Recorded as `F##_U#` cases.
- UI tests use real touch input (`performTouchInput`) and per-keystroke typing for every numeric field.
- New flows: **F20 First run end-to-end** (fresh install → working photo, reminders, backup),
  **F21 Settings hand-offs** (each `SystemHandoff` in success, denial, unsupported-device shapes),
  **F22 Day setup** (08:30 case, AM/PM slip, touched vs untouched meals).
- Owner acceptance: the owner completes a fresh install with no help; any moment of guessing = S2 bug.

## Success criteria

- SC-E1 Fresh install → onboarding complete in ≤ 5 min, 0 dead ends, photo/reminders/backup verified.
  *D-52: "photo" = the Claude flow explained (no key to verify).*
- SC-E2 0 S1 and 0 S2 findings from `audit.md` open; re-audit finds no new S1.
- SC-E3 Common logging (photo, recents, water, weight) ≤ 3 taps from Today, all discoverable without
  gestures.
- SC-E4 Copy lint clean; every error string has a next step.

## Out of scope

New features beyond those listed; Play Store release; redesigning visuals (002 stays).

## Clarifications

### Session 2026-11-08 (owner)
- Q: Where does Kalil ask for the photo key? → A: **Optional guided onboarding step** (2 min); camera
  entry points still offer setup if it was skipped.
- Q: Claude tab before setup? → A: **Hidden until set up**; it appears once the hourly review works.
- Q: Who builds 003? → A: **Builder session**, Phase 17 → v1.1.0, then Phase 18 → v1.2.0.
- Status: **Approved** for build.
