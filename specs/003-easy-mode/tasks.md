# Tasks: Kalil Easy Mode (003) → v1.1.0 … v1.2.0

**Input**: [spec.md](./spec.md), [audit.md](./audit.md), [copy-fixes.md](./copy-fixes.md).
**Precondition**: 1.0.2 merged. Spec approved 2026-11-08 (photo-key onboarding step; Claude tab hidden until set up).
**Method**: same skills (`kalil-task`, `kalil-screen`, `kalil-qa`, `kalil-checkpoint`, `kalil-release`).
🧪 = test first. Every UI task: real-touch UI test + per-keystroke typing for numeric fields + the new
"first-time" QA shape. IDs in brackets = audit findings closed.

## Phase 17 — Unblock day 1 (S1) → v1.1.0

- [x] T301 🧪 `:core` `MealPlanSuggester` (FR-E01) [U-O-03]
- [x] T302 🧪 `DaySetup.check` v2: per-meal problems with suggested fixes; correct wrap-around (FR-E02) [U-O-01, U-O-05, U-O-07]
- [x] T303 Day setup UI v2: wake/sleep first, meals summary, inline per-meal errors, "תקן לי", live validation, auto-follow for untouched meals, Continue never blocks, Skip keeps answers (FR-E02/E03) [U-O-02, U-O-04, U-O-06]
- [x] T304 `SystemHandoff` component + guarded launcher + intent table; unit tests for fallback chain (FR-E05)
- [x] T305 Reminders onboarding step on `SystemHandoff`: notifications (incl. permanent denial), battery dialog, OnePlus steps + "הצלחת?", primary = fix (FR-E05/E07) [U-O-08, U-O-10, U-O-11, U-O-12]
- [x] T306 Ask notification permission only on the Reminders step / after finish (FR-E07) [U-O-09]
- [x] T307 `SettingsRoute(section)` + deep links from every banner, notification and CTA (FR-E06) [U-S-01, U-S-12]
- [x] T308 Photo key wizard (Settings) + optional onboarding step "זיהוי אוכל מתמונה — 2 דקות" + camera entry points check the key first (FR-E08) [U-D-01, U-S-04, U-O-20]
- [x] T309 Main button one-tap sheet with labelled options; long-press = camera; fix coach-mark 3 (FR-E09) [U-D-02, U-D-03]
- [x] T310 Remove developer paths/jargon from notifications and Claude tab; hide Claude tab until set up; coach setup card; map sync errors (FR-E10) [U-S-02, U-S-03, U-S-05, U-S-07, U-S-08, U-D-04]
- [x] T311 Brand + quotes: "קליל" everywhere, Hebrew/escaped quotes; copy lint rule (FR-E12 part) [U-O-16, U-S-14]
- [x] T312 QA F20, F21, F22 in seven shapes (incl. first-time); fix found issues; ✅ checkpoint + release v1.1.0

## Phase 18 — Plain & simple → v1.2.0

- [x] T313 Copy pass: every entry in `copy-fixes.md`, en + he; error strings all have a next step (FR-E12) [U-D-05, U-D-10, U-O-13, U-D-15]
- [x] T314 Settings IA: six sections + Advanced, current value subtitles (FR-E11) [U-S-09, U-S-20]
- [x] T315 Backup status card; 2 visible actions; folder picker at Documents with steps + confirmed folder name; safety copies also in folder (FR-E11/E13) [U-S-15, U-S-16, U-S-17, U-O-14]
- [x] T316 Single Reminders screen with times; Settings › "היום שלי" reuses Day setup (FR-E04/E11) [U-S-11, U-O-18]
- [x] T317 Guided "העבר נתונים" (beta ↔ alpha, other phone): show source app + record counts on "נמצא גיבוי" [U-S-18]
- [x] T318 Swipe-to-delete + undo on Today; ‹ day › switcher; hide "יומן" tab (FR-E13) [U-D-06, U-D-07]
- [x] T319 Craving chip + timer notification; fasting start/end buttons on the card (FR-E13) [U-D-09, U-D-18]
- [x] T320 Notification actions confirm/explain (weigh-in); Health Connect denial feedback (FR-E13) [U-D-08, U-O-19]
- [x] T321 Onboarding progress "שלב X מתוך Y"; GitHub restore under "דרכים נוספות"; coach-marks after restore [U-O-15, U-O-17, U-O-21, U-S-19]
- [x] T322 S3 polish: rings legend or removal, steps tile copy, meal chips FlowRow in time order, RTL number+unit isolation, photo-save failure snackbar, live barcode scanner [U-D-11, U-D-13, U-D-14, U-D-16, U-D-17, U-D-19]
- [x] T323 Independent re-audit (first-time shape, all flows) → 0 S1/S2; owner fresh-install acceptance; ✅ checkpoint + release v1.2.0

## Phase 19 — Gemini reliability (hotfix) → v1.2.2

Source: [gemini-review.md](./gemini-review.md) (owner report 2026-11-09: valid key, test ends in
"no internet or quota" on every model). Test-first; MockWebServer for every HTTP shape; contract
fixtures for 2.5 and 3.x response shapes (thought parts). Local release per `ops/local-release.md`
while Actions is unavailable.

- [ ] T330 🧪 `AiFailure` classification in `call()` (G1) + `AiDiagnostics` ring file and "פרטים" line (G9); redaction tests
- [ ] T331 🧪 Per-model-family `thinkingConfig` for food and coach, one retry without it on a thinking 400 (G2, G3)
- [ ] T332 🧪 `parse()` joins all non-thought text parts; `maxOutputTokens`; finish/block reasons mapped (G4, G5)
- [ ] T333 🧪 Settings test: 25 s timeout, single run, elapsed seconds, specific Hebrew copy per kind (G6, copy in gemini-review.md)
- [ ] T334 🧪 Stable default model + tested fallback list remembered on NOT_FOUND / NOT_IN_FREE_TIER; Advanced model picker from `GET /v1beta/models` (G7)
- [ ] T335 🧪 `AnalysisService`: fatal vs retryable per kind; Today banner with a fix button for fatal kinds (G8)
- [ ] T336 OkHttp: connect 15 s; Gemini photo call 45 s (G10)
- [ ] T337 QA F05 (photo AI) and F20 (photo key) in seven shapes with every failure kind; independent review of the AI diff
- [ ] T338 ✅ Checkpoint + local release v1.2.2 (APK to the owner as a chat file if publishing is blocked); ask the owner to run the test once and send the "פרטים" line if it still fails
