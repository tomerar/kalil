# CLAUDE.md — Agent Instructions & Project Memory

## Project
Kalil: a local-first Android weight-loss app, built first for its owner. English by
default, full Hebrew (RTL) i18n.
Read `.specify/memory/constitution.md` before any change — it overrides everything else.

## Required reading for any code change
- `docs/product-brief.md` — who the owner is and what Kalil must solve
- `docs/decisions.md` — settled decisions D-01…D-110 (don't re-litigate)
- `docs/roadmap.md` — stages and gates (001 → QA stable → 002 immediately → 1.0)
- `docs/qa-strategy.md` + `specs/001-mvp-core/qa-flows.md` — QA method and flow cases
- `docs/risks.md` — risk register; prevention before detection
- `docs/stack.md` — stack, architecture, conventions, budgets
- `docs/design-system.md` (v2: Part A overrides Part B) + `specs/001-mvp-core/ux-flows.md` +
  `specs/002-design-refresh/spec.md` — all UI/UX
- `specs/001-mvp-core/` — spec, plan, data model, contracts, tasks, tasks-qa, qa-flows
- `specs/002-design-refresh/` — design refresh (done in 1.0): spec, design-system-v2, plan,
  qa-flows F14–F19, tasks T201–T242
- `specs/003-easy-mode/` — **Easy Mode principles P1–P7 bind all UI work**: spec, audit, copy-fixes, tasks T301–T357
- `specs/004-logging-power/` — **P8–P10 (two ways to everything, undo don't ask, tap budgets)**: research, gaps, spec, tasks T450–T455 (1.3 leftovers, EGM), T430–T449 (stability), T401–T420
- `specs/006-food-bank/` — food bank + smart reuse (1.5.0, D-66/D-67): research, gaps, spec, tasks T500–T511 (Amendments A-1…A-28 bind), qa-flows F34–F36; data in `data/food-bank/`
- `specs/007-one-add/` — **P11 one job, one tool** (1.6.0, D-68/D-69): gaps O-1…O-12, research, spec FR-M01…M28, tasks T520–T532 (Amendments bind), qa-flows F37–F40
- `specs/008-no-empty-day/` — **P12 approximate beats empty** (1.7.0, D-70…D-77): research, gaps N-1…N-15, spec FR-E01…E80, plan (schema 4, backup format 3), tasks T540–T555, qa-flows F41–F45
- `specs/009-medication-support/` — **P13 optional by default** (1.8.0, D-78…D-85; Draft until the owner answers NC-1…NC-8): research, gaps G-1…G-15, spec FR-RX01…RX73, plan (schema 5, backup format 4, repo scope), tasks T560–T575, qa-flows F46–F52
- `specs/010-launch-readiness/` — **public launch fixes (1.8.1)** from `docs/reviews/2026-12-03_pre-launch-review.md` (K-1…K-42): spec FR-L01…L56, tasks T580–T596, qa-flows F53–F57; owner answers NC-1…NC-6 first
- `specs/011-calm-home/` — **P14 home summarizes, areas edit, every change can be reversed** (1.9.0, D-86…D-90): research + design-research + handoff, spec FR-H01…H73, plan (schema 6 `change_journal`), data-model, ux-flows, copy, gaps, mockups.html (approve first), tasks T600–T614, qa-flows F60–F65; design-system §P
- `specs/012-watch-and-finish/` — **P15 the watch fills in, never decides** (1.9.2, D-95…D-98): spec FR-W01…W73 (watch workouts, sleep line, Food item rows D11-06, add-flow D11-10, corrupt-DB A-25), plan (no schema change), tasks T620–T635 (Amendments A-1…A-34 bind), qa-flows F66–F70, copy, mockups
- `specs/013-bubble-brand/` — **P16 calm brand, colourful data** (1.9.3, D-99…D-102): the Kalil bubble (ChatGPT art in `docs/brand/bubble/chatgpt/`), „על קליל“ + `docs/nutrition-method.md`, safer calculations (early weeks, sedentary default, safety check with nothing stored); spec FR-B/I/C, plan, placement-map, tasks T640–T652 (Amendments A-1…A-36 bind), qa-flows F71–F76, copy
- `specs/014-pro-redesign/` — **P17 one colour per area, data you can read** (1.9.4, D-103…D-110): spec FR-V01…V51 + FR-G01…G08 (KalilChart), plan (area colour roles, ChartSeries in `:core`, Vico mapping; no schema change), ux-flows (screen by screen, with pictures in `screens/`), copy, screen-map.md (SC-V1/SC-V8: every 1.9.3 item keeps its place and tap count), tasks T660–T692 (Amendments A-1…A-37 bind), qa-flows F77–F84, mockups.html (approved v4; spec §E wins where they differ), architect review `docs/reviews/2026-12-06_014-architect-review.md`, pre-build check against the 1.9.3 code `docs/reviews/2026-12-07_014-pre-build-check.md`, Goldfish review `docs/reviews/2026-12-07_014-goldfish-review.md`
- `specs/015-data-charts/` — **P18 every number shows how it was made** (1.9.6, D-111…D-118): research, gaps (before/after pictures), spec FR-D01…D43, plan (Vico 3.4.0, `WeightPace`/`GoalDate` in `:core`; no schema change), ux-flows, copy, mockups.html, tasks T700–T716, qa-flows F85–F90
- `specs/016-medication-area/` — **P19 one weekly job on top; Kalil counts and reminds, the leaflet decides** (1.9.7, D-119…D-127): the medication area from zero — research report, owner-answers (rounds 1–6), spec FR-MA01…MA123, plan (schema 7, backup format 5), gaps, screen-map (nothing lost), ux-flows, copy, tasks T720–T736, qa-flows F91–F97, screens/ + prototype.html (approved), `docs/medication-method.md` (D-120 estimated level)
- `specs/005-polish-flow/` — polish + shorter Claude loop (1.4.2): research, gaps (with evidence), spec, tasks T470–T482, qa-flows F30–F33

## Skills & plugins (mandatory)
- Project skills in `.claude/skills/`: **kalil-task** (every task), **kalil-screen**
  (any UI), **kalil-migration** (any schema/backup change), **kalil-checkpoint**
  (every ✅ checkpoint), **kalil-release** (release checkpoints), **kalil-qa** (flow QA in
  seven shapes: good, bad, mixed, edge, interruption, recovery, first-time — every checkpoint).
- **ponytail** plugin (YAGNI, "reuse before writing"). Install once per machine:
  `/plugin marketplace add DietrichGebert/ponytail` then `/plugin install ponytail@ponytail`.
  Use `/ponytail-review` at checkpoints. Ponytail never overrides the constitution:
  tests, migrations, backups, validation, accessibility and i18n are always required.
- **EGM** plugin (google/elephant-goldfish-model): `/plugin marketplace add google/elephant-goldfish-model` then
  `/plugin install egm@egm`. Use `/egm:egm-review` (Goldfish = fresh-context reviewers) on every new spec/tasks
  before building, and `/egm:egm-drift-report` (docs vs code) before every release. EGM never overrides the
  constitution or decisions.
- EGM artifact directory: docs/reviews
- **Design** plugin (Anthropic, `anthropics/knowledge-work-plugins`) and **android-skills** plugin (Google,
  `android/skills`) are declared in `.claude/settings.json` (owner 2026-12-06). Use Design's critique and
  accessibility review on screenshots at UI checkpoints. Neither overrides the constitution, P1–P16 or
  design-system.md.

## Workflow (Spec-Driven Development, Spec Kit layout)
1. Feature work starts in `specs/###-feature-name/` (spec.md → plan.md → tasks.md).
2. Never write feature code that is not traced to a task in an approved `tasks.md`.
3. Unresolved questions are marked `[NEEDS CLARIFICATION: ...]` in specs — ask the owner,
   don't guess. Record answers in the spec under a `## Clarifications` section with date.
4. One branch per feature; PRs into `main`; `main` must always build an installable APK.

## Hard rules
- No data loss: never use destructive migrations; every schema change = Migration + test;
  backup format changes follow `specs/001-mvp-core/contracts/backup-format.md`.
- All calculations (targets, TDEE, trend, streaks, reminder rules) live in the pure-Kotlin
  `:core` module, written test-first. AI never produces numbers that are saved without
  owner confirmation.
- Never commit secrets (API keys, GitHub tokens, release keystore). Release signing material
  lives only in GitHub Actions secrets. Exception: the non-secret alpha debug key (D-43) —
  never change or delete it (a new key = the owner must uninstall = data loss).
- No paid services as requirements.
- Supportive, non-judgmental copy (Constitution IV).

## Tech
Kotlin, Jetpack Compose, Material 3, Hilt, Room, WorkManager, DataStore+Tink,
kotlinx.serialization, OkHttp, ML Kit barcode, Health Connect, Vico.
Android project lives in `android/`.

## Current state (update this section as work progresses)
- 2026-11-07: Constitution v1.0.0, spec/plan/research/data-model/contracts for
  `001-mvp-core` drafted.
- 2026-11-07: Clarifications answered (see spec.md › Clarifications): workouts and
  micro-workouts during the day; the reference device; Gemini free tier.
- 2026-11-07: Constitution 1.1.0. Added US8 Claude companion (hourly review 07–23 via
  scheduled task on the owner's Claude plan, messages via `kalil-data` outbox, delivered only in
  Kalil) → moved to v0.2.0. Added fasting (cut-off + intermittent). Review instructions:
  `ops/claude-review-prompt.md`.
- 2026-11-07: Notifications = core motivation tool: up to 6 Claude msgs/hour, habit
  reminders uncapped, intensity setting. `tasks.md` (T001–T094) written. Builder
  instructions: `ops/builder-prompt.md`.
- 2026-11-07: Constitution 1.2.0 — English default + Hebrew i18n, Principle VII (senior
  workflow, skills, ponytail). Added `docs/design-system.md`, `docs/stack.md`,
  `ux-flows.md`, project skills, tasks T095–T101 (i18n, theme, lint, screenshots,
  components, widgets).
- 2026-11-07: Mockup canvas approved as a starting point. Added `docs/decisions.md`,
  `docs/product-brief.md`, ops stubs, kickoff prompt `ops/kickoff-prompt.md`. Next:
  builder session — Phase 0 analysis, then Phases 1–4 (v0.1.0), progress in
  `ops/build-log.md`.
- 2026-11-08: Builder session 1 finished v0.1.0 (51/101 tasks) and merged to main.
  Architect approved all builder assumptions (spec › Clarifications › 2026-11-08). Owner
  actions pending: back up keystore, add 4 signing secrets, run dev-build, Gemini key,
  manual test, tag v0.1.0. Next builder session: `ops/session-2-prompt.md` (Phase 5,
  v0.2.0 Claude companion).
- 2026-11-08: Builder reached v0.3.0 (73/101). Architect drafted
  `specs/002-design-refresh/` (research + spec, Status: Draft) — owner answered
  the questions (wait for material3 1.5 stable, no companion, Kalil + 4 curated themes,
  priorities: bento Today, motion/haptics/transitions, fasting Live Update, Weekly Story +
  Life modes). **Do not implement until 001 is complete**; next: design-system v2 +
  mockups → plan/tasks for 002.
- 2026-11-08: Added QA system (qa-strategy, qa-flows F01–F13, tasks-qa Phase 12 T102–T115,
  skill kalil-qa), risk register R01–R19, roadmap, decisions D-24…D-29. 001 = done only
  when Phase 12 stable gate is green.
- 2026-11-08: Builder merged v0.2.0 (Claude companion, 64da584) and v0.3.0 (water & reminders,
  daf1d1f) to main — not tagged; v0.4.0 (weight trend & adaptive target) checkpoint passed.
  Progress and owner actions: `ops/build-log.md`.

- 2026-11-08: 002 approved after independent review (D-30…D-37). Builder plan: 001 → Phase 12
  stable → 002 Phases 13–16 → v1.0.0 via `ops/finish-all-prompt.md`.
- 2026-11-08: Builder finished Phase 12 → v0.7.1 (120/120 QA cases, 10 bugs fixed, PR #6).
  Architect answers in `ops/architect-answers-2026-11-08.md` (D-38…D-42): weekly summary
  Sun 21:00, daily 22:00, `basedOn` staleness, tombstones kept. Next: 002 Phase 12.5
  (T250–T259 → v0.7.2), then T201. Monthly upkeep: `ops/monthly-maintenance-prompt.md`.
- 2026-11-08: Alpha channel (D-43): every merge to main publishes an `alpha-N` pre-release
  (debug APK, fixed key) — the owner installs over it and keeps data. Release key later.
- 2026-11-08: Beta channel (D-44): each version bump on main → `beta-<version>.<n>` Latest
  release (`app.kalil.beta`, R8, fixed key) for daily use. Owner guide: `ops/install-guide.md`.
- 2026-11-08: Kalil 1.0 merged (PR #10). Owner hit an onboarding crash → hotfix 1.0.1 (PR #11):
  weight per-keystroke crash, shareable crash reports (D-46: `Download/Kalil`, `<backup>/logs`),
  audit hardening. Lesson: UI tests must type input one character at a time.
- 2026-11-08: 1.0.2 keyboard fix. Owner's first-run feedback → usability audit (63 findings) →
  `specs/003-easy-mode/` approved (D-47); seventh QA shape "first-time" (D-48). Next: builder runs
  `ops/easy-mode-prompt.md` (Phase 17 → v1.1.0, Phase 18 → v1.2.0).

- 2026-11-08: 003 Phase 17 → v1.1.0 (PR #13, beta-1.1.0.8). Phase 18 T313–T323 → v1.2.0: five independent
  first-time re-audits until 0 S1/S2; kept S3s in `ops/questions.md`. D-49: photo AI stays Gemini-only.

- 2026-11-09: Actions minutes exhausted → local releases (D-50). Gemini troubles (D-51) → decision D-52:
  recognition moves to the owner's Claude app via skill `skills/kalil-meal/` (repo is the source of truth);
  Kalil imports the `kalil` block. Builder: `ops/claude-meal-prompt.md` (Phase 20 → v1.3.0).

- 2026-11-09: 004 Logging like the best apps approved (D-53): one release v1.4.0 after v1.3.0.
  Research, gaps, spec (P8–P10, tap budgets), tasks T401–T419. Builder: `ops/logging-power-prompt.md`.

- 2026-11-09: 1.2.1–1.2.3 Gemini hotfixes (local builds, Actions out of minutes), then D-52: 003 Phase 20 → v1.3.0 (PR #18) —
  recognition in the Claude app (skill `kalil-meal`), Kalil imports via Share/clipboard; Gemini removed. Local release
  per `ops/local-release.md`, next run number 104.
- 2026-11-09: State-machine review of v1.3.0 (`docs/reviews/state-machines-2026-11-09.md`): 55 findings, 4 S1
  (backup). Owner: fix all in v1.4.0 → 004 Phase 20.5 T430–T449 first (D-54 pattern, F28 suite); D-55 fasting.
- 2026-11-09: v1.3.0 merged (PR #18, beta-1.3.0.103 as chat file). Owner: v1.4.0 = all 1.3 leftovers (Phase 20.4,
  EGM drift + Goldfish, T450–T455) + stability + 004, one run without questions → `ops/logging-power-prompt.md`.
- 2026-11-12: v1.4.1 merged (PR #21, beta 1.4.1.105 on the `downloads` branch): Snap copies the bundled instructions (D-60).
  Architect audit of code + screenshots → `specs/005-polish-flow/` (D-61…D-64), self-reviewed
  (`docs/reviews/2026-11-12_005-architect-review.md`): v1.4.2 = photo handoff to Claude as an OFF-by-default experiment,
  local loop measurement, setup-screen copy, Today header words, Progress "עוד", empty favorites. No new bidi rule (P7 stands). The craving flow ("בא לי לנשנש") already exists — measured, not rebuilt. Builder: `ops/polish-flow-prompt.md`.
- 2026-11-12: 005 polish + shorter Claude loop → v1.4.2 (Phase 24 T470–T482; STEP 0 Goldfish A-1…A-24; photo handoff
  OFF by default D-64, loop stats in DeviceLocalStore D-63; T474 skipped). Next run number 107.
- 2026-11-12: Brand mark D-65 (aperture; owner's choice): `docs/brand/`, design-system §N, 005 Phase 25 T490–T493 →
  v1.4.3. Prepared by the architect on branch `brand-mark-aperture` (not compiled there: no Android SDK); the builder gates,
  merges and releases. Prompt: `ops/brand-mark-prompt.md`.
- 2026-11-30: Hotfix v1.4.4 (005 Phase 26, T495–T497): Settings › Reminders cards no longer drawn over the controls
  (one root; Settings anchors are Columns); the weigh-in follows the wake-up time — the untouched 07:30 default inside
  quiet hours rings at quiet end + 15 min (owner decision 2026-11-30, `ReminderRules.effectiveWeighIn`). Beta
  1.4.4-beta.108; next run number 109.
- 2026-11-30: 006 food bank + smart reuse → v1.5.0 (Phase 27 T500–T511, D-66/D-67, Amendments A-1…A-28): 246-food bundled
  bank (MoH national DB + USDA; `data/food-bank/`, owner-approved), `:core` FoodSearch/UsualNow, promotion on first log,
  usual-now in Add food and Today chips, repeat yesterday, „אל תציע“. No schema/backup change. Fresh review (13 findings)
  + EGM drift (D6-01…D6-20) fixed. Beta 1.5.0-beta.109; next run number 110.
- 2026-11-30: 007 one job, one tool → v1.6.0 (Phase 28 T520–T532, D-68/D-69, P11, Amendments A-1…A-34): manual entry
  autocomplete, quick calories from the search, Claude split row, one MealPicker, two lists, one save writer with a name
  clash dialog (O-3 fix), barcode three ways, shared ItemEditor. No schema/backup change. Fresh review (R1–R13) + EGM
  drift (D7-01…D7-37) fixed; QA 508/508. Beta 1.6.0-beta.110; next run number 111.
- 2026-12-02: 008 no day stays empty → v1.7.0 (Phase 29 T540–T555, D-70…D-77, P12, Amendments A-1…A-14, owner answers
  NC-1…NC-4): close the day (21:00, one tap per meal, rough sizes from his own 28 days), „צלם לאחר כך“ + launcher shortcut,
  Claude round for waiting photos, yesterday card, „השבוע: X מתוך Y“ replaces the streak. Schema 4 (`MIGRATION_3_4`,
  additive; `FROZEN_V4_SHA256` set) + backup format 3. Fresh review (R1–R10) + EGM drift (D8-01…D8-12) fixed; QA 609/609;
  screenshot matrix removes leftover windows (full-run-only failures). Beta 1.7.0-beta.111; next run number 112.
- 2026-12-03: 009 optional medication support specced (Draft) → v1.8.0: P13 optional by default, D-78…D-85, R49–R59,
  research + gaps G-1…G-15, spec FR-RX01…RX73, plan (schema 5 CREATE-only, backup format 4, `BackupScope.REPO` keeps module
  data out of the data repo), tasks T560–T575, qa-flows F46–F52 (planned in `qa_coverage.py`). Next: owner answers NC-1…NC-8
  (multiple choice), then STEP 0 Goldfish, then the build.
- 2026-12-03: 009 optional medication support → v1.8.0 (Phase 30 T560–T575, P13, D-78…D-85, Amendments A-1…A-15, owner
  answers NC-1…NC-8 all (a)): „ליווי טיפול תרופתי“ off by default (Settings › מתקדם), dose log + reminder, protein first and
  low intake, side effects, medical tasks, visit summary (text/PDF), walking minutes for everyone. Medication data stays on
  the phone and in Kalil's own backups — never in the data repo or Claude (`BackupScope.REPO`, crash masking). Schema 5 (`MIGRATION_4_5`, CREATE only; `FROZEN_V5_SHA256` set) +
  backup format 4 (`carriesModule` Replace rule). Fresh review (R1–R7) + EGM drift (D9-01…D9-23) fixed; full-run screenshot
  failures fixed (stuck Compose main dispatcher reset before capture); QA 703/703. Beta 1.8.0-beta.112; next run number 113.
- 2026-12-03: Pre-launch review of 1.8.0 (`docs/reviews/2026-12-03_pre-launch-review.md`): verdict "ready after
  blockers"; 2 Critical (public beta signed with the committed debug key; medication dose times 00:00–03:59), 10 High;
  build/tests/lint green except one flaky test. Fixes planned as 010 → v1.8.1 (owner answers NC-1…NC-6 first).
  The owner then reported deletes while scrolling and an undo that vanishes → 011 calm home → v1.9.0 (D-86…D-90, P14,
  change journal, schema 6), mockups to approve first. Builder brief: `ops/launch-and-calm-home-prompt.md`.
- 2026-12-03: 011 paperwork done: fresh flow review (`docs/reviews/2026-12-03_011-flow-review.md`), round-4 owner answers
  (Food „+ הוסף“ → Add food directly, change bar stays across tabs), ux-flows §13 food entry, 15 mockups **approved (T600)**.
  Builder: after 1.8.1, paste `ops/calm-home-prompt.md` (STEP 0 Goldfish, then T600a…T614).
- 2026-12-04: 010 launch readiness → v1.8.1 (T580–T596, Amendments A-1…A-30, owner answers NC-1…NC-6 all (a)):
  Constitution 1.3.1 (D-91: a weight-loss target is never above maintenance; `SafeTarget.of`), D-92 public app `app.kalil`
  signed only by Actions › release (owner presses Run workflow; refuses the debug cert; `kalil.apk` + SHA-256 as Latest;
  beta/alpha are internal artifacts only), D-93 private crash reports. Fresh review (H1, M1–M3, L1–L4) + drift
  (D10-01…D10-14) fixed; old GitHub releases kept (owner). No schema/backup change. The `downloads` branch is retired.
- 2026-12-05: 011 calm home → v1.9.0 (T600–T614, P14, D-86…D-90, D-94 a closed day locks food, Amendments; owner
  rulings C1/C2, D11-03/05/08, R4/R10/R18): home of area cards, tabs Today · Food · Progress · More, the meal tray, the
  change bar + „שינויים“ (30-day journal, every change revertible, no swipe delete), Food's 📅 opens the 1.8 day list.
  Schema 6 (`MIGRATION_5_6`, CREATE only; `FROZEN_V6_SHA256` set), backup format 4. Fresh review (R1–R19) + EGM drift
  (D11-01…D11-25) fixed; QA 820/820 incl. F60–F65, SC-H3/SC-H4 tap tests. Local beta 1.9.0-beta.114 as a chat file;
  next run number 115. 1.9.1: item rows (D11-06), add-flow details (D11-10).
- 2026-12-05: 012 specced (1.9.2, after the 1.9.1 finish): workouts + sleep from the watch via Health Connect (P15,
  D-95…D-98; calories burned never), Food item rows (D11-06), add-flow details (D11-10), corrupt-DB protection (A-25).
  No schema/backup change. R10/R18 stay as built (owner (a)); the day list already exists. Builder: `ops/watch-prompt.md`.
- 2026-12-05: 013 specced (1.9.3, after 1.9.2): the Kalil bubble replaces the aperture mark (D-99, P16 D-100; tagline „קליל. ושבע.“; all art from ChatGPT,
  approved preview), „על קליל“ with „איך קליל מחשבת“ (built as „איך קליל מחשב“, A-30) + `docs/nutrition-method.md` (D-101; no dietitian claim until reviewed), safer calculations
  never enforced (D-102). No schema/backup change. Owner answers Q1–Q4 (calm places, brand theme, tagline, everything in 1.9.3). Builder: `ops/brand-prompt.md`.
- 2026-12-06: 1.9.1 finish pass (fixes only, no features; `ops/qa/finish-1.9.1.json`): 69 bugs fixed with regression
  tests (BUG-035…BUG-105; BUG-089 → 1.9.2, BUG-086 not reproduced), journeys J1–J20, flow × shape pass, four fresh
  reviews + EGM drift + ponytail, dead 1.8 code removed; flaky tests root-caused (T473, T610 deadlock, F07, F01, T608),
  test task timeout 30 min. Schema 6 / backup format 4 unchanged. Deferred to 1.9.2: D11-06, D11-10, the day list under
  the calendar, journaling the fast, „אל תציע“ in the bar (`ops/questions.md`). Local beta 1.9.1-beta.115; next run 116.
- 2026-12-06: 012 the watch fills in → v1.9.2 (T620–T635, P15, D-95…D-98, Amendments A-1…A-34): workouts from the
  watch via Health Connect („מהשעון“, off by default, counted once, typed wins; calories burned never), short-night home
  line (sleep in memory only), Food item rows (D11-06), add-flow details (D11-10: barcode in the search field, „סרוק עוד“,
  tray edit, 2 s tint), damaged-database protection (moved aside, never deleted, restore). No schema/backup change
  (schema 6, backup format 4). Goldfish (A-1…A-32) + fresh/ponytail/drift reviews fixed; BUG-106…109; QA 903/903,
  :core 981, :app 2270. Local beta 1.9.2-beta.116; next run number 117.
- 2026-12-06: 014 specced (1.9.4, after 1.9.3): the owner found the look generic → a design grill (four rounds,
  `docs/reviews/2026-12-06_194-design-grill.md`) → mockups v1–v4 → v4 approved („ואו מצויין“), including professional charts.
  P17 one colour per area, data you can read (D-103); the bubble in every header, reacting to actions and time, never values
  (D-104 amends D-100); floating nav + „+“, rounded 28/32, expressive motion, the save moment (D-105); one `KalilChart` with
  axis, goal line, ranges, scrub, full view and table (D-106); Progress topics Calories · Weight · Steps · Protein (D-107, to
  confirm); area colours = data, same in every theme, never the only channel (D-108). No schema/backup change. Builder:
  `ops/redesign-prompt.md` (STEP 0 Goldfish, then T661…T691).
- 2026-12-06: 014 fresh architect review (25 findings, all fixed in the docs): D-109 the „+“ FAB on all four tabs (tap =
  the 1.9.3 „+“ sheet), D-110 nothing is lost (Progress card places, new `FastingDest`), charts keep R-02 (today on the
  right), Add saves per item („סיום“), food accent `#B5631C`, data never bounces, nav never hides; T690 `:core` rules,
  T691 Fasting area. Owner answered 2026-12-06: today on the right (R-02), the „+“ tap = the full sheet.
- 2026-12-07: 013 the Kalil bubble → v1.9.3 (T640–T652, P16, D-99…D-102, Amendments A-1…A-36): the bubble brand (icon,
  themed icon, ink splash + one blink on API 31+, `ic_stat_kalil` / `ic_stat_plain` on medication, `KalilBubble` on calm
  places per `placement-map.md`), brand theme ink/cream/mint/night, More › „על קליל“ with „איך קליל מחשב“ (constants =
  `docs/nutrition-method.md`, `MethodConstantsTest`; no dietitian claim), early weeks for plans from 2026-12-07
  (`EARLY_WEEKS_FROM`; first learned update day 28; existing targets byte-identical, SC-C1), sedentary default, the
  safety check (answers in ViewModel memory only, `FLAG_SECURE`), edge-to-edge fixes. No schema/backup change (schema 6,
  backup format 4, `ALGORITHM_VERSION` 1). Goldfish + fresh (R-1…R-14), ponytail (PT-1…PT-11), design (DS-1…DS-27) and
  EGM drift (D13-01…D13-11) fixed; BUG-110…132 (111, 132 test harness); QA 964/964, :core 1020, :app 2523. Local beta 1.9.3-beta.117; next run
  number 118.
- 2026-12-07: 014 pre-build check against the 1.9.3 code (`docs/reviews/2026-12-07_014-pre-build-check.md`): 1.9.3 closed
  cleanly (questions #1–#21 answered (a)); 014 docs fixed to the real code — the FAB moves from Food with its day context
  and hide rules, the real Today order and three hero variants, darker area text tones + button roles (measured
  contrast) and `colors.xml` for notifications, reuse `BackupAge`/`WalkMinutes`/`DayStateKind`/`DayTarget`/`Greeting`,
  `ChartDayKind`, Vico `rememberShowOnPress`, water = his own cups, Fasting settings → MY_DAY, copy keys that already
  exist, qa-flows in the `qa_coverage.py` format. New FR-V51 / T692 („הראה לי“ walk, writes nothing; D12-01). Owner
  confirmed #6 header bubble on Food/Weight/Progress, #7 Today header controls, #8 the walk offered from What's new.
  Ready to build: `ops/redesign-prompt.md`.
- 2026-12-08: Owner: 1.9.4 gets an acceptance gate before the public release (`ops/acceptance-1.9.4.md`): the architect's
  independent check (tests real, data safety, SC → tests, `:core` run, risk spots, look), the owner's 15-minute phone
  check, then 2–3 days on the beta; only then Actions › release.
- 2026-12-08: 014 pro redesign → v1.9.4 (T660–T692, P17, D-103…D-110, Amendments A-1…A-37; owner answers R-02 today on
  the right, „+“ tap = the full sheet, a bubble on every header, the walk from What's new): one colour per area (data
  colours the same in every theme, never the only cue; darker text tones, `colors.xml`), floating nav + the „+“ FAB on
  all four tabs, `RingCluster` (calorie + protein ring only with a protein target, no carbs/fat, A-3), `AreaTile`/
  `AreaHero`, `:core` `ChartSeries` (`ChartDayKind`, 008 A-4 FASTED rules) + one `KalilChart` on Vico (axis right, goal
  line, scrub, a missing day = a dot) + `ChartFullDest` (tiles, macro split, table = plot), Progress topics Calories ·
  Weight · Steps · Protein (opens on Weight), Food `MealTimeline`, Add as a sheet, the save moment (`SaveMoments`, writes
  nothing, one CONFIRM haptic), Fasting area `FastingDest` (fast edits unjournaled, A-5), More tiles, `KalilSheet`,
  empty states, Claude chips, tile → area shared elements, „הראה לי“ walk (memory only, writes nothing, SC-V9). Every
  1.9.3 item keeps its place and tap count (`screen-map.md`, SC-V8). Goldfish (A-1…A-37) + fresh (11/11) + EGM drift
  (D14-01…D14-11) + ponytail + design/a11y review (S2 7/7) fixed; BUG-133…174 (143, 145, 154–160, 172 test harness;
  173/174 = the owner's acceptance O-1 words beside a long button, O-2 weight chart readability);
  QA 1077/1077 incl. F77–F84, :core 1124, :app 2922. No schema/backup change (schema 6, `FROZEN_V6_SHA256` unchanged,
  backup format 4, goldens byte-identical). Local beta 1.9.4-beta.118 as a chat file; next run number 119.
- 2026-12-08: 1.9.5 fix pass (T693, fixes only): all 1.9.4 acceptance findings #1–#28 + question #66 as BUG-175…203,
  each with a regression test (`ops/qa/fix-1.9.5-plan.md`): the frame „+“ always uses today (BUG-175), `ChartSeries.firstWeek`
  from the first stored day with data (BUG-176), start over unadopts the data repo (177), recovery preselects this app's own
  regular backup (178), tray undo, Claude twin, CLOSE_DAY `day=x`, reminder day, day start, HC zone, readouts, „ימים עם
  רישום“ today-on-the-right, the walk (anchor, insets, rotation), Windows test portability (201), "on purpose" lines (202).
  BUG-199 (hero 244 dp) kept as built, to confirm; BUG-204 test race fixed; BUG-205 Windows DataStore rename flake (host,
  1 of 2974 per full run, passes on re-run). No schema/backup change (schema 6, backup format 4). Fresh review R1–R4 fixed;
  QA 1077/1077, :core 1130, :app 2974. Local beta 1.9.5-beta.119 as a chat file; next run number 120.

- 2026-12-08: 015 specced (1.9.6, after 1.9.5 and the public release): charts you can read and analysis you can trust — P18, D-111…D-118. Owner answers: projected goal date always, as a date (D-112, amends FR-V23); calories + weight stacked with one crosshair (D-114); energy balance in the Calories full view, learned weeks only, never watch calories (D-113); full view zoom/pan + landscape (D-115); comparison = a tile (D-116); no insight sentence (D-117); every chart (D-118). No schema/backup change. Next: STEP 0 Goldfish (T700), then T701…T716.
- 2026-12-09: 015 charts you can read → v1.9.6 (BUG-205, T700–T716, P18, D-111…D-118, Amendments A-1…A-67): pace and
  the projected date with „איך חישבתי“ (`:core` WeightPace/GoalDate, Sunday snap, 1 % cap), compare with the period
  before, the estimated balance (learned weeks only), calories + weight stacked (`KalilChartPair`), full-view zoom/pan +
  landscape, `KalilChart(MICRO)`, sparklines today-on-the-right, TalkBack summary + „פתח את הטבלה“; Vico 3.4.0.
  BUG-205/206; reviews fresh R-1…R-5, design DS-1…DS-14, drift D15-01…D15-15 (Mediums fixed; DS-6/7/9 → questions
  #12–#14). No schema/backup change (schema 6, backup format 4). QA 1146/1147 (F90 E1 Macrobenchmark = the phone,
  #9), :core 1180, :app 3101. Local beta 1.9.6-beta.120 as a chat file; next run number 121. Open: owner answers
  v1.9.6 #1–#14, the phone check, then Actions › release.

## Working with the owner
- The owner reinstalls often during development → data safety is critical.
- Communication: the owner speaks Hebrew; **always ask the owner questions as multiple-choice**
  (AskUserQuestion), never as open text lists.
- **Builders never wait for an answer (owner 2026-12-05).** A question never blocks the work: take the recommended
  option, log it in `ops/questions.md` ("assumed, to confirm"), and keep going to the end. Ask all such questions in
  ONE AskUserQuestion round at the end, with the beta already built; a different answer becomes a small follow-up.
  Only exception: data loss, security or medication safety → take the safer option, then continue.
- Claude messages in the app must be accurate, timely, well-structured and concise.
- Product goals and the problems Kalil solves: `docs/product-brief.md`. Personal context stays out of the repo.
- 2026-12-10: 016 the medication area, from zero → v1.9.7 specced (P19, D-119…D-127): deep research (GLP-1 trackers, lived experience, labels), six owner rounds, an interactive prototype + 24 approved screens. Home shows no medication; More tile with live state; the hero answers "this week" (LATE/DUE/EVE/TAKEN/EARLY/SKIPPED/BETWEEN) with one action; a mark answers the nearest open dose; reminders = quiet evening-before + dose with „נלקח · אחר כך · לא לקחתי“ + one follow-up (+2 h, not after 22:00); berry area colour; estimated mg level with guardrails (D-120 amends D-80) + weight by dose; hunger 0–10; hard-day help on request; Tools holds the rest; supply count. Schema 7 (`MIGRATION_6_7`, additive) + backup format 5. Next: the builder runs STEP 0 Goldfish (T720), then T721…T736.
- 2026-12-11: 016 the medication area → v1.9.7 (T720–T736, P19, D-119…D-127, Amendments A-1…A-37): the area from
  zero — More tile with live state, the week hero (LATE/DUE/EVE/TAKEN/EARLY/SKIPPED/BETWEEN) with one action, the mark
  sheet (nearest open dose, sites, other time), evening-before + dose reminders with „נלקח · אחר כך · לא לקחתי“ and one
  follow-up, estimated mg level + weight by dose (D-120), hunger 0–10, the feel sheet and hard-day help, Tools (History,
  Sites, Symptoms, Hunger, Tasks, Summary, My medications, Reminders), the form, supply count; nothing on home (SC-MA1).
  Schema 7 (`MIGRATION_6_7`, additive; `FROZEN_V7_SHA256` set) + backup format 5. Goldfish + fresh (R-1…R-7, R-1 an
  API 34 call in `:core` → `AndroidApiGuardTest`), EGM drift (D16-01…08), ponytail, design/a11y (DS-1…16) fixed or
  asked (#38–#43); QA 1227/1228 (F90 E1 = the phone), :core 1261, :app 3320. Local beta 1.9.7-beta.121 as a chat file;
  next run number 122. Owner confirmed #1–#43 (a). Next: the one-week phone check (SC-MA9), then Actions › release.
- 2026-12-11: 1.9.8 fix pass from the owner's first phone check of 1.9.7 (016 T737, A-38, BUG-207…210): the injection
  site is always his — a History correction keeps its own time and site („שנה שעה או מקום“), an injection's „סימנתי
  שלקחתי“ opens the mark sheet with the suggested site (pills one tap), the notification's „נלקח · <site>“, the hero's
  site chip opens History, „הסימון בוטל“. No schema/backup change. :core 1261, :app 3326. Local beta 1.9.8-beta.122;
  next run number 123. Owner confirmed #44–#45 (a). Next: the SC-MA9 week on 1.9.8, then Actions › release.
- 2026-12-11: 1.9.8 T738 (A-39, BUG-211/212) from the owner's History (two Thursday entries „נלקח“ + „נוספת“): History
  deletes an extra entry („מחק את הרישום“, journaled, „הרישום נמחק“ / Undo „הרישום הוחזר“; a scheduled dose never), the
  extra-dose sheet says „המנה של השבוע כבר נרשמה: …“ (the fact only, D-80). No schema/backup change. Local beta
  1.9.8-beta.123; next run number 124.
- 2026-12-11: 1.9.8 T739 (A-40, amends 014 FR-V10, owner): the main bar shows an icon above every tab's name again;
  Progress = bars. Local beta 1.9.8-beta.124; next run number 125.
