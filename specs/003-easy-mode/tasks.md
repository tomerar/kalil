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

> **Removed by D-52 (1.3.0):** shipped in 1.2.2, then the code was removed in T354 (no Gemini, no AI
> key, no `AiDiagnostics` in the app). The ticks record what shipped then, not what exists now.

Source: [gemini-review.md](./gemini-review.md) (owner report 2026-11-09: valid key, test ends in
"no internet or quota" on every model). Test-first; MockWebServer for every HTTP shape; contract
fixtures for 2.5 and 3.x response shapes (thought parts). Local release per `ops/local-release.md`
while Actions is unavailable.

- [x] T330 🧪 `AiFailure` classification in `call()` (G1) + `AiDiagnostics` ring file and "פרטים" line (G9); redaction tests
- [x] T331 🧪 Per-model-family `thinkingConfig` for food and coach, one retry without it on a thinking 400 (G2, G3)
- [x] T332 🧪 `parse()` joins all non-thought text parts; `maxOutputTokens`; finish/block reasons mapped (G4, G5)
- [x] T333 🧪 Settings test: 25 s timeout, single run, elapsed seconds, specific Hebrew copy per kind (G6, copy in gemini-review.md)
- [x] T334 🧪 Stable default model + tested fallback list remembered on NOT_FOUND / NOT_IN_FREE_TIER; Advanced model picker from `GET /v1beta/models` (G7)
- [x] T335 🧪 `AnalysisService`: fatal vs retryable per kind; Today banner with a fix button for fatal kinds (G8)
- [x] T336 OkHttp: connect 15 s; Gemini photo call 45 s (G10)
- [x] T337 QA F05 (photo AI) and F20 (photo key) in seven shapes with every failure kind; independent review of the AI diff
- [x] T338 ✅ Checkpoint + local release v1.2.2 (APK to the owner as a chat file if publishing is blocked); ask the owner to run the test once and send the "פרטים" line if it still fails

## Phase 19b — model list from real diagnostics → v1.2.3

> **Removed by D-52 (1.3.0):** shipped in 1.2.3; the model list and fallback code were removed in T354.

- [x] T339 🧪 Fallback list = explicit 3.x models measured on the owner's key: `gemini-3.5-flash-lite`, `gemini-flash-lite-latest`, `gemini-3.8-flash`; no 2.5 models. On a 404 whose message says "use models/X", try X next and remember it
- [x] T340 🧪 Default model: the fastest one that passes the test (Flash-Lite 3.x with `thinkingLevel: "low"`); verify the thinking setting is actually sent for `*-latest` and 3.x names (request-body test per model name)
- [x] T341 🧪 Settings test on TIMEOUT: try the next faster model once before showing the error; photo analysis keeps a 45 s budget; log every attempt in AiDiagnostics
- [x] T342 ✅ Local release v1.2.3 → APK to the owner; owner runs "בדוק" + one photo and sends the diagnostics lines

## Phase 19c — photo recognition quality → v1.2.4

> **Superseded by D-52 (2026-11-09):** photo recognition moved to the Claude app (Phase 20, v1.3.0); T343–T347 were never
> built and are closed without implementation. — **SUPERSEDED by D-52 (Phase 20); not built**

Owner 2026-11-09 09:15: photo of 4 packaged Pink Lady apples on `gemini-3.5-flash-lite` → review screen
with **no items, "אשר · 0 קק״ל" disabled, and no explanation** (P3 violation; cause unknown to him).

- [~] T343 (superseded, D-52) 🧪 Review screen when the answer has 0 items / notFood / invalid / blocked: say what happened in one plain line ("לא זיהינו אוכל בתמונה" / "התשובה של גוגל לא הייתה ברורה") + actions: [נתח שוב במודל המדויק] [הוסף פריט] [סרוק ברקוד] [הזנה ידנית]; the diagnostics line under "פרטים"
- [~] T344 (superseded, D-52) 🧪 Two model roles: **photos** use the accurate model (`gemini-3.8-flash`, thinkingLevel low, 45 s) and fall back to the fast one on timeout; the **settings test, text entries and coach** use the fast model (`gemini-3.5-flash-lite`). Settings shows both in plain words ("מדויק לתמונות" / "מהיר לטקסט")
- [~] T345 (superseded, D-52) 🧪 Prompt v2 (contracts/ai-food-analysis.md): count units ("4 apples" → 4 items or quantity), packaged whole foods are food, read visible labels/brands, estimate per piece; when the photo is a packaged product with a barcode, add a note suggesting a barcode scan. Contract fixtures for: packaged fruit, plated meal, drink, non-food
- [~] T346 (superseded, D-52) "נתח שוב" on any review (re-runs with the accurate model); keeps the owner's edits if he made any
- [~] T347 (superseded, D-52) ✅ Local release v1.2.4 → APK; owner re-tests the apples photo and one plated meal

## Phase 20 — Claude does the recognition, Kalil logs (D-52) → v1.3.0

Owner 2026-11-09: no Gemini and no in-app photo analysis. He photographs in the Claude app with the
skill `skills/kalil-meal/SKILL.md`; Kalil imports the `kalil` block. Contract:
`specs/001-mvp-core/contracts/claude-meal-share.md`. Supersedes Phase 19b/19c and D-49.
Easy Mode P1–P7 apply to every screen below.

- [x] T350 🧪 `:core` `ClaudeMealParser`: fenced ```kalil block or raw JSON with `"kalil":"meal"`; tolerate smart quotes, trailing commas, text around it; last block wins; `v` > 1 → "update Kalil"; validation via `NutritionValidator`. Fixtures = the examples in `skills/kalil-meal/SKILL.md` + malformed cases
- [x] T351 Share target: Kalil appears in the Android share sheet for text (`ACTION_SEND` text/plain) → **"ארוחה מ-Claude"** review screen: items (name, amount, kcal, macros) editable, slot and time prefilled (null → by time/now), totals computed by the app, low-confidence items highlighted, Confirm with the existing CONFIRM haptic; parse failure → plain Hebrew + [הזנה ידנית] [פתח את Claude]
- [x] T352 Clipboard fallback: on resume, a not-yet-imported `kalil` block on the clipboard → banner "יש ארוחה מ-Claude בלוח — לייבא?" [ייבא] [לא]; never auto-saves; imported blocks remembered by hash (no duplicates); also a "הדבק מ-Claude" item in the logging sheet
- [x] T353 Logging sheet: first item **"צלם ב-Claude"** opens the Claude app (package launch; Play Store page if missing). One-time guide card (3 steps with pictures-in-words: open the Kalil chat/skill → photo → Share → קליל), reachable again from Settings › "זיהוי אוכל"
- [x] T354 Remove in-app recognition: camera/text analysis paths, `GeminiProvider`, AI key storage and settings, the photo-key onboarding step (replace with an optional "Claude מזהה בשבילך" step that explains the flow and links to the skill install guide), AI diagnostics UI. Existing PENDING photo entries become "הזן ידנית" with their photo kept. Backups stay compatible (old AI fields ignored; nothing deleted from history)
- [x] T355 Coach chat: moves to the Claude tab (Claude companion) or is hidden until Claude is connected; no Gemini anywhere; copy lint forbids "Gemini" in Hebrew UI
- [x] T356 QA F05 rewritten for the share/clipboard flow in seven shapes (good, malformed block, two shares, copy instead of share, Claude app missing, Hebrew, first-time with no instructions); independent first-time re-audit of the logging flows → 0 S1/S2
- [x] T357 ✅ Checkpoint + local release v1.3.0 (APK to the owner); owner logs 3 real meals via the skill; README › "How to log food" updated
  — released (beta-1.3.0.103, PR #18). The owner's 3-real-meals check moved to **T455** (004 tasks.md).
