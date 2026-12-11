# Build Log

## Status: v1.3.0 merged (PR #18, 2507843), beta-1.3.0.103 built locally and sent as a file (D-52: recognition in Claude) — previously: v1.2.3 merged (PR #17, 3299cb1), beta-1.2.3.102; v1.2.2 merged (PR #16, 3495752), beta-1.2.2.101 built locally and sent to the owner as a file (D-50/D-51) — previously: v1.2.1 merged (PR #15, e1d3a75), beta-1.2.1.100 sent as a file; v1.2.0 merged (PR #14, e37ab4e); Kalil 1.1.0 released as beta-1.1.0.8 (PR #13, bd16078); Kalil 1.0 released as beta-1.0.0.5 (PR #10, 6a66c65); session 2 — v0.10.0 merged (PR #9, d2c4a4d); 002 Phase 16 in progress (life modes, DB v2, Weekly Story done; celebrations, delights, full QA → v1.0.0 next) — updated 2026-11-08

## Morning report
- **v1.3.0 — food recognition in Claude (D-52, 003 Phase 20, T350–T357).** PR #18 merged (`2507843`) after the fresh
  local gate at ca132a7 (83/83 + Roborazzi + assembleDebug, coverage 243/243); CI unavailable. Independent
  first-time re-audit: 0 S1, S2 C-01–C-03 fixed; code review: 6 MEDIUM fixed. Beta from main: `app.kalil.beta`
  1.3.0-beta.103, versionCode 10300103, 18.2 MB, fixed key (3f247ba3…3d11684), smoke OK, share filter + singleTask
  in the manifest, APK SHA-256 2b0898a002ed4c3da49deb0b7d92537e2126e47214b6def12363276e33f5f6f9 — sent as a chat file.
  **Owner:** install over the beta; log 3 real meals via the skill (Snap in Claude → Share → קליל → אשר). Next local
  run number: 104.
- **v1.2.3 — Gemini 3 models (003 Phase 19b, T339–T342)**, from the owner's 1.2.2 diagnostics (2.5 → 404 for new
  keys; `gemini-flash-latest` 24 s timeout). PR #17 merged (`3299cb1`) after the fresh local gate at cf50799 (83/83,
  + Roborazzi + assembleDebug, coverage 268/268); CI unavailable. Beta from main: `app.kalil.beta` 1.2.3-beta.102,
  versionCode 10203102, 17.5 MB, fixed key (3f247ba3…3d11684), smoke OK, APK SHA-256
  15e57caf7e5a4ff6c4866e1a957f7d0a17ac71ca02a64e0c5738ec45070c2d2f — sent to the owner as a chat file.
  **Owner:** install over the beta, tap "בדוק" + log one photo, send the "פרטים" lines. Next local run number: 103.
- **v1.2.2 — Gemini reliability (003 Phase 19, T330–T338).** PR #16 merged (`3495752`) after the full fresh local
  gate at f500e23 (83/83 tasks, + Roborazzi + assembleDebug); CI unavailable. Beta from main: `app.kalil.beta`
  1.2.2-beta.101, versionCode 10202101, 17.5 MB, fixed key (3f247ba3…3d11684), smoke OK, APK SHA-256
  040b751ab5a5fd28592d3c7b74c83050597cf9723fb9437c13e804cb6f2c6931 — sent to the owner as a chat file.
  **Owner:** install over the beta, run Settings › Photo recognition › "Check it works" once; if it fails, send the
  "פרטים" line (or "העתק פרטים"). Next local beta run number: 102.
- **v1.2.1 (= 1.2.0 + Google "AQ." photo-key fix) — built locally, delivered as a chat file.** PR #15 merged
  (`e1d3a75`) after the full local gate (`clean … --rerun-tasks`, 83/83 tasks, + Roborazzi + assembleDebug) at d0b6018;
  CI unavailable (Actions quota). Beta from main: `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=100` → `app.kalil.beta`
  1.2.1-beta.100, versionCode 10201100, 17.4 MB, signed with the fixed alpha key (SHA-256 3f247ba3…3d11684),
  `release_smoke.py` OK. APK SHA-256 c1544da7711ea40512095342a5f4581e0355404de4d1f96520e13645408c7ddc.
  **Not published:** this session can't create GitHub releases or upload assets, so per local-release.md step 5
  the APK went to the owner as a file; README link still serves beta-1.1.0.8. Alpha skipped (Actions down).
- **v1.2.0 merged, not yet downloadable.** PR #14 merged after green CI (merge `e37ab4e`, 21:07 UTC). beta-build #9 and
  dev-build #32 failed in 3 s with no runner and no logs — Actions refused the jobs (monthly minutes / spending
  limit). Latest is still `beta-1.1.0.8`. **Owner:** Actions › beta-build › Run workflow (main), and dev-build for alpha.
- **003 Easy Mode, part 2 (v1.2.0) — checkpoint passed.** Settings as a short list of places (incl. My goal), one-card
  backup, swipe-delete + earlier days on Today, craving timer that keeps going, fasting buttons, notifications that
  answer, live barcode. T323: five independent first-time re-audits until **0 S1/S2** (18 S2 found and fixed on the
  way). QA `ops/qa/report-v1.2.0.md` (252/252). **Owner:** `ops/morning-report.md` (Hebrew, 10 minutes).
- **Kalil 1.1.0 is out (beta).** PR #13 merged after green CI (merge `bd16078`); `beta-1.1.0.8` is the Latest release
  with kalil-beta.apk → **[Download kalil-beta.apk](https://github.com/tomerar/kalil/releases/latest/download/kalil-beta.apk)**
  (install over the current beta, never uninstall). Alpha published by dev-build #31 (green).
- **003 Easy Mode, part 1 (v1.1.0) — checkpoint passed.** Your day sets itself (wake-up moves the meals, each problem
  sits on its meal with a one-tap fix), every "fix" opens the exact Settings place with steps and a confirmation,
  photo recognition is a 2-minute guided step (or log without a photo), one tap on the main button shows every way
  to log, no jargon or file paths, the Claude tab appears once Claude is connected. QA `ops/qa/report-v1.1.0.md`
  (207/207, seven shapes). **Owner:** `ops/manual-tests.md` › v1.1.0 (step 5 checks the OnePlus labels).
- **Kalil 1.0 is out (beta).** PR #10 merged after green CI (merge `6a66c65`); beta `beta-1.0.0.5` is the Latest
  release → **[Download kalil-beta.apk](https://github.com/tomerar/kalil/releases/latest/download/kalil-beta.apk)**
  (install over the current beta, never uninstall). Alpha published by dev-build #25.
- **Now (latest first) — Kalil 1.0 is ready for you.** 002 is complete (Phases 12.5–16, T201–T259):
  - **New in 1.0:** life modes (Sick · Travel · Break from the avatar menu — Kalil eases off and your target
    isn't affected), a **Weekly Story** every Monday from 06:00, small **earned celebrations**, and
    long-press the kcal ring for your day's timeline.
  - **Before that (v0.8–v0.10):** 5 themes + haptics, the bento Today, connected screens, your fast on the
    lock screen, new widgets and an explorable weight chart.
  - **Quality:** 176/176 QA cases in six shapes (`ops/qa/coverage.md`), report `ops/qa/report-v1.0.0.md`,
    0 open S1/S2, risks R01–R25 reviewed. Every phase had an independent review; all HIGH/MEDIUM fixed.
  - **Your data:** 1.0 is the first database upgrade (1 → 2). It only adds two tables — tested with real-shaped
    rows. Install the 1.0 beta (README › Download) **over** the current one, never uninstall.
  - **Owner actions:** (1) the 1.0 device script `ops/manual-tests.md` › v1.0.0 (~25 min);
    (2) the v0.9.0 performance script once (phone over USB); (3) when happy, tag v1.0.0 (I never tag);
    (4) the Claude review task picks up the new prompt (life-mode tone, Monday story note) automatically.
  - **Deferred:** T249 (swap to material3 1.5 when stable, separate PR).
- **Now (latest first)**: **v0.8.0 merged** (PR #7, merge `9919abf`). **v0.9.0 checkpoint passed** (002 Phase 14):
  Today in a fixed bento layout (ring/fast on top, next step, water + weight/steps anchors, one spotlight),
  camera button with "More ways to log", Review with status, confidence badges and a toolbar above the
  keyboard, screens that flow into each other (ring/weight → Progress, camera → Review), predictive back.
  QA `ops/qa/report-v0.9.0.md` (156/156). **Owner action:** run the performance script once on the phone
  (`ops/manual-tests.md` › v0.9.0 performance) — the benchmark app installs separately (`app.kalil.benchmark`).
- **Now (latest first)**: **v0.7.2 merged to main** (PR #6, merge `3f036c6`). **v0.8.0 checkpoint passed**
  (002 Phase 13): Settings › Appearance with 5 themes, light/dark, contrast, reduce motion, true black
  (all in backups); saving a meal morphs the button into a check with a confirm vibration; invalid
  numbers shake with a "no" vibration. 30 generated color schemes pass AA contrast and data-color
  distinctness tests; QA `ops/qa/report-v0.8.0.md` (141/141 built cases). PR for v0.8.0 opened, merged
  after green CI. **New owner check (optional):** Settings › Appearance — try each theme, the haptics on
  save. **Architect question:** a few v2 data-color pairs are closer than ΔE 12 (ops/questions.md).
- **Now (latest first)**: **v0.7.2 — Phase 12.5 carry-over done** (architect answers A1–A11): onboarding
  "Your day" (wake-up/sleep → quiet hours, meal times) + 3 tips on the first Today; weekly review Sunday
  21:00 and Claude's daily summary at 22:00 (or 30 min before your quiet hours); an edit that collides with
  a newer change keeps your draft ("Keep mine / Use latest"); Claude corrections carry the exact meal version
  (`basedOn`); restore safety copies listed in Settings › Backups. QA `ops/qa/report-v0.7.2.md`: 132/132
  cases, 0 open S1/S2. Everything is in PR #6 (merged after green CI, not tagged). Next: 002 Phase 13
  (T201 design system v2 → v0.8.0).
- **For the Claude review task**: the review prompt now writes the daily summary at 22:00 and adds
  `basedOn` to meal corrections (architect updated `ops/claude-review-prompt.md`; nothing to do in the app).
- **Now (latest first)**: **001 is complete.** Phase 11 (polish) and Phase 12 (full QA) are done:
  120 flow cases in six shapes, **100 % covered** (`ops/qa/coverage.md`), 0 open S1/S2, every risk
  R01–R19 has prevention + detection (R01 needs your key-backup confirmation; R17 monthly check
  proposed for the architect). QA report: `ops/qa/report-v0.7.1.md` → **ship v0.7.1 as the stable
  candidate**. Everything (v0.6.0, v0.7.0, v0.7.1) is in PR #6 (https://github.com/tomerar/kalil/pull/6);
  merged after green CI. **Not tagged** — tag `v0.7.1` yourself after your QA pass.
- **Your QA pass (≈ 60 min)**: `ops/manual-tests.md` › "QA pass" — every device-only case by ID.
- **Fixed by QA tonight** (all with regression tests, `ops/qa/bugs.md` BUG-002…BUG-019): onboarding
  keeps its values; restore applies language, asks for keys and arms alarms at once; a meal edit never
  drops or double-counts a Claude correction; language switch saved to the profile; Today banner when
  GitHub rejects the token; quiet hours respected by self-checks and "Later"; 200 % font layouts.
- **Architect questions** (`ops/questions.md`): weekly summary at Sunday 23:00 vs quiet hours; outbox
  field for exact Claude-correction staleness; R17 monthly platform check.
- 002 design refresh is **not started** (waits for your QA pass + live use, per the roadmap).
- **Earlier — before Phase 11**: v0.6.0 (workouts, micro-workouts, steps) and v0.7.0 (coach chat, Sunday
  weekly review) are both in PR #6 (https://github.com/tomerar/kalil/pull/6) — each checkpoint passed
  with an independent review (v0.6.0: 2 HIGH + 6 MEDIUM fixed; v0.7.0: 0 HIGH + 5 MEDIUM fixed) and a
  QA report (`ops/qa/report-v0.6.0.md`, `ops/qa/report-v0.7.0.md`, 0 open S1/S2). Merge after green CI.
  CI hardened: Robolectric's Android jar now comes through Gradle (the earlier red runs were download
  flakes, not code). Next: Phase 11 polish (T091–T093; T094 = owner action) → Phase 12 QA (T102–T115)
  until the stable gate. 002 is not started (begins after the stable gate + architect's plan).
- **New owner checks** (optional): Settings › Workouts › Steps from Health Connect; Claude tab ›
  Ask the coach (needs the Gemini key); Sunday 20:00 weekly review (`ops/manual-tests.md` › v0.6.0, v0.7.0).
- **Done tonight**: Phase 0 analysis; Phases 1–4 complete (T001–T047, T095–T099) = v0.1.0
  "log food fast & never lose data". 3 independent checkpoint reviews; every HIGH finding
  fixed with tests (see Timeline).
- **v0.4.0 Weight trend & adaptive target merged to main** — PR #4 (https://github.com/tomerar/kalil/pull/4),
  merge commit `c1505cf`. QA report `ops/qa/report-v0.4.0.md` (0 open S1/S2). Not tagged.
- **v0.6.0 Workouts, micro-workouts & steps** — checkpoint review 2 HIGH + 6 MEDIUM fixed with
  tests; QA report `ops/qa/report-v0.6.0.md` (0 open S1/S2). New owner check: Settings › Steps from
  Health Connect (optional).
- **v0.5.0 Organized eating, snacking & fasting merged to main** — PR #5 (https://github.com/tomerar/kalil/pull/5),
  merge commit `bb38649`; checkpoint review 4 HIGH + 5 MEDIUM fixed with tests; QA report
  `ops/qa/report-v0.5.0.md` (0 open S1/S2). Not tagged.
- **v0.3.0 Water & reminders merged to main** — PR #3 (https://github.com/tomerar/kalil/pull/3),
  merge commit `daf1d1f`; dev-build run #5 (green): https://github.com/tomerar/kalil/actions/runs/42442724603
  (it contains v0.2.0 too — run #4 for v0.2.0 failed only because the runner couldn't download
  Robolectric's jar; no code failure). Not tagged.
- **v0.2.0 Claude companion merged to main** — PR #2 (https://github.com/tomerar/kalil/pull/2),
  merge commit `64da584`; dev-build run #4: https://github.com/tomerar/kalil/actions/runs/42439056873
  (debug APK artifact until the signing secrets exist). Not tagged. Independent review: 3 HIGH +
  8 MEDIUM fixed with tests (most important: a phone that never restored can't overwrite your
  GitHub data; a Claude proposal applies at most once).
- **Releases merged to main**: v0.1.0 — PR #1 merged with a merge commit `3cd1585`
  (https://github.com/tomerar/kalil/pull/1). dev-build run #1:
  https://github.com/tomerar/kalil/actions/runs/42409061009 — until the signing secrets exist it
  uploads a **debug** APK artifact (`kalil-debug-apk-1`, app id `app.kalil.dev`, installs next to
  the real app); after you add the secrets, re-run dev-build on main → signed `dev-<n>`
  pre-release on the Releases page. **Not tagged** — tag `v0.1.0` yourself after testing.
- **Blocked**: none. Notes: no signed dev pre-release can be published until you add the 4
  signing secrets (owner action 1) — until then CI uploads a debug APK artifact (app id `app.kalil.dev`).
- **Owner actions needed (in order)**:
  1. **SAVE THE SIGNING KEY NOW, then add the GitHub secrets.** The builder created the one
     permanent key (RSA 4096, 30 years, SHA-256 `49:72:32:EE:…:D4:32`) and sent it in the chat
     as 3 files: `kalil-release.jks`, `kalil-signing-secrets.txt` (alias + passwords + the 4
     secret names) and `KALIL_KEYSTORE_B64.txt`. **Store all three in your password manager
     before the cloud session ends — they exist nowhere else.** Then GitHub › tomerar/kalil ›
     Settings › Secrets and variables › Actions: add `KALIL_KEYSTORE_B64`,
     `KALIL_KEYSTORE_PASSWORD`, `KALIL_KEY_ALIAS`, `KALIL_KEY_PASSWORD` (the builder could not:
     the session's proxy blocks the secrets API). Then Actions › dev-build › Run workflow (main)
     → signed `dev-<n>` pre-release. Losing the key = updates can't install over the app.
  2. Get a free Gemini API key (Google AI Studio) → Kalil › Settings › AI → paste → Test.
  3. Install the dev APK on the OnePlus 10T and run `ops/manual-tests.md` › v0.1.0 +
     "Always — data safety". Tag `v0.1.0` yourself only when happy (CI builds the release).
  4. Optional: install the ponytail plugin for `/ponytail-review` (not available in this
     cloud session; YAGNI applied manually).
  5. For v0.2.0 (Claude companion, ~10 min): `ops/kalil-data-README.md` (private repo +
     fine-grained token → Settings › Claude sync) and `ops/claude-scheduled-task.md` (hourly
     Claude scheduled task, prompt to paste). Then `ops/manual-tests.md` › v0.2.0.
- **Questions/assumptions**: `ops/questions.md` — 13 Phase 0 items (P0-01…P0-13) + 4 later
  (T010 key, JDK 21 CI, review deferrals). Highest impact: P0-02 (versionCode scheme so
  updates always install) and P0-03 (key created by you, not by a cloud container).

## Phase 0 analysis (2026-11-07)
- Read all docs, contracts, skills. Traceability FR → tasks: every FR group has tasks
  (table at the end of tasks.md is complete; FR-084/085 covered by T056/T058).
- Findings + assumed resolutions: `ops/questions.md` P0-01…P0-13. The two with real
  data-safety impact: **P0-02** (versionCode downgrade between dev and tagged builds) and
  **P0-03** (signing key cannot be created/backed up from an ephemeral cloud container).
- Fixed typo: tasks.md cited constitution v1.1.0 → v1.2.0.
- Toolchain: JDK 21 (targets JVM 17), Android SDK installed by the builder at
  `/opt/android-sdk` (platforms 36/37, build-tools 37). `gh` CLI not authenticated →
  GitHub via MCP (PRs, Actions logs). Versions verified from Google Maven / Maven
  Central / Gradle on 2026-11-07: AGP 9.5.1, Gradle 9.9.0, Kotlin 2.4.21, KSP 2.3.13,
  Hilt 2.60.1, Compose BOM 2026.09.00, Room 2.8.5, WorkManager 2.12.0.

## Session plan
1. Phase 1 (T001–T012, T095–T099) → Checkpoint P1.
2. Phase 2 (T013–T024) → Checkpoint P2.
3. Phase 3 US2 (T025–T034) → Checkpoint US2.
4. Phase 4 US1 (T035–T047) → Checkpoint v0.1.0 → merge to main.
5. Phase 5 US8 if time allows.

## Timeline
- 2026-11-07 Architecture & specs complete (architect session).
- 2026-11-07 Builder: Phase 0 analysis done.
- 2026-11-07 Phase 1 done (T001–T012, T095–T099). CI green on GitHub incl. screenshot
  verification (goldens rendered here match CI). Screenshot review caught and fixed: Hebrew
  time ranges reversed (bidi), ring hero number clipped at 200% font, bottom-nav labels
  wrapping. CI moved to JDK 21 (Robolectric SDK 35+ requirement).
- ✅ Checkpoint P1: gate green (ktlint, detekt, Android Lint, :core:test, unit + Robolectric
  + screenshot tests, assembleDebug). Ponytail plugin not available (P0-11) — YAGNI applied
  manually: no new deps beyond stack.md; Tink/DataStore/Room from the stack.
- 2026-11-07 Phase 2 done (T013–T024): LogicalDay, TargetCalculator, NutritionValidator
  test-first in :core (29 tests); Room schema v1 (21 tables) exported; repositories with
  soft delete/undo; migration harness under Robolectric; SecretStore (Tink AEAD);
  SettingsStore.
- ✅ Checkpoint P2: gate green; independent reviewer run on P1+P2 diff. Findings fixed:
  (HIGH) dev builds after a tag would be a downgrade → dev builds count as next patch;
  versionCode wrap; debug-signed release builds now refused; dev-build only from main and
  secrets scoped to build steps; Auto Backup rules missing → T031 done early + keyset
  recovery; double soft-delete lost items on undo; zone captured once; NaN AI values kept;
  deficit reported wrongly under floor; i18n plurals/a11y duplicates. Deferred: language
  in profile (with T035).
- 2026-11-07 Phase 3 (US2) done: T025–T034 — backup format v1 with canonical checksum,
  RecordMerger, SAF folder writer (atomic, 14 dailies, photos), debounced+daily BackupWorker,
  Auto Backup rules, restore-first onboarding, Settings › Backups (export/import/folder),
  frozen fixture backup-v1.json, manual test plan (ops/manual-tests.md › US2).
- ✅ Checkpoint US2: gate green. Independent review found 6 HIGH data-safety issues (newer
  format overwritten, Start fresh could overwrite a folder backup, inconsistent snapshot,
  restore crashes, banner "Fix" dead end, Auto-Backup restore skipping the newer folder
  backup) — all fixed with tests in b21ddbd. Two LOW items deferred (questions.md).
- T035 done: onboarding profile + goal with live :core target preview.
- 2026-11-07 T010 redone at the owner's request: keystore generated in the session scratchpad
  (never in git), delivered to the owner as chat files; GitHub secrets API blocked by the
  session proxy (HTTP 403) → owner adds the 4 secrets in the GitHub UI.
- 2026-11-07 Phase 4 checkpoint review: 3 HIGH (AI result overwriting/reviving owner-edited
  entries, photo learning corrupting barcode products, review screen not editable) + mediums
  fixed with regression tests (02ea7e9); remaining deferrals in questions.md.
- ✅ Checkpoint v0.1.0: gate green locally and in CI (a41237a); release key test-signed the APK.
  Merged to main (3cd1585). No tag created.
- 2026-11-08 Phase 5 (US8) T048–T059: GitHub client, exporters, sync worker/schedule, restore
  from GitHub, delivery policy (core, test-first), outbox importer, notifier, Claude feed, docs.
- 2026-11-08 v0.2.0 checkpoint review: H1 overwrite-GitHub-data guard, H2 single-apply proposals,
  H3 stale messages closed, M1–M8 + most LOW fixed with tests; CI flake (virtual-time wait) fixed.
- ✅ Checkpoint v0.2.0: gate green locally and in CI (7d0ac19). Merged to main (64da584). No tag.
- 2026-11-08 Phase 6 (US3): T060–T064 done (reminder rules, water sheet, reminder alarms with
  direct actions, reminder settings).
- 2026-11-08 v0.3.0 checkpoint review: no HIGH; 6 MEDIUM + most LOW fixed with tests (snooze
  survives re-arms, DST-safe alarms, missed-reminder check, live widgets, labels, midnight window).
- ✅ Checkpoint v0.3.0: gate green locally and in CI (49d9511). Merged to main (daf1d1f). No tag.
- 2026-11-08 Architect pushed `specs/002-design-refresh/` draft to main (not to implement before
  001 is complete + owner approval); merged into the builder branch (2fb07bf).
- 2026-11-08 Phase 7 (US5) T067–T074 done: weight trend + adaptive weekly target in :core
  (test-first), Progress screen (Vico), weekly target worker, Health Connect import, day complete.

- 2026-11-08 Phase 12: exploratory charters (T112) found 10 bugs (BUG-010…BUG-019, 4 × S2) — all
  fixed with regression tests; 7 new catalog cases. Coverage 120/120. A restore test deadlocked on
  `Dispatchers.Main` under Robolectric (CI timeout) → `Main.immediate`. QA report v0.7.1: ship.
- ✅ Checkpoint Phase 12 (stable gate): 100 % coverage, 0 open S1/S2, risks covered (R01 owner
  action, R17 architect). v0.7.1 stable candidate via kalil-release; not tagged.
- 2026-11-08 CI green on the stable candidate (run 42460293647: build + release smoke). T113–T115
  ticked; PR #6 merged to main after green CI (merge commit in the PR). Not tagged.
- 2026-11-08 Main merged (architect answers D-38…D-42, 002 approved). Phase 12.5: T250–T258 with tests
  (core: DailySummaryTime, DaySetup, CorrectionStaleness — test-first). Independent review: 0 HIGH,
  1 MEDIUM + 8 LOW — 6 fixed with tests, 3 LOW logged. Ponytail plugin not installed in this
  environment — simplicity pass done by hand (no new abstractions beyond the three :core rules).
- ✅ Checkpoint Phase 12.5 / v0.7.2: gate green (ktlint, detekt, lint, :core:test, all unit/flow tests,
  screenshots, assembleDebug); coverage 132/132.
- 2026-11-08 **PR #6 merged** (v0.6.0 → v0.7.2) after green CI: merge commit `3f036c6`. CI hardened
  again: ktlint/detekt tool jars pre-fetched with retries (GitHub 504 broke three runs). Not tagged.
- 2026-11-08 002 Phase 13 (T201–T211): design system v2 merged, 30 schemes + quality tests, motion/haptic
  tokens, appearance settings + backup, Appearance screen, confirm morph, theme screenshots, occlusion
  test, F14 six shapes. Independent review: 1 HIGH + 2 MEDIUM + 5 LOW — HIGH/MEDIUM and 4 LOW fixed,
  2 LOW logged. Two test hangs/flakes (paused compose clock; sleep loops blocking the main looper) fixed.
- ✅ Checkpoint Phase 13 / v0.8.0: gate green; coverage 141/141 (F15–F19 planned).
- 2026-11-08 **PR #7 merged** (v0.8.0): merge `9919abf`. CI downloads now go through Google's Maven Central
  mirror (Central redirected Kotlin compiler jars to GitHub, which kept timing out).
- 2026-11-08 002 Phase 14 (T212–T221): TodayLayoutPolicy (core, test-first), bento components, layout frozen
  on resume (held in the ViewModel), KalilFabMenu, Review v2, shared elements + fade-through + predictive
  back, :benchmark module, F15/F16 six shapes. Independent review: 2 HIGH + 2 MEDIUM + 6 LOW — all HIGH/MEDIUM
  and 4 LOW fixed, rest logged. Two more full-suite flakes/hangs fixed (DataStore real-IO waits).
- ✅ Checkpoint Phase 14 / v0.9.0: gate green; coverage 156/156 (F17–F19 planned).
- 2026-11-08 PR #8 (v0.9.0) merged after green CI (push + pull_request) → 4344fd3.
- 2026-11-08 002 Phase 15 (T222–T227): FastingNotificationModel (core, test-first), P1 ongoing notification +
  API 36 promoted Live Update, canonical widgets (toolbar, checklist), notification accents + meal photo,
  charts v2 (range chips, scrub, goal line). Independent review: 2 HIGH + 4 MEDIUM + 5 LOW — all HIGH/MEDIUM
  and 4 LOW fixed (incl. a stale "active" fast never closing), rest logged in questions.md.
- ✅ Checkpoint Phase 15 / v0.10.0: gate green (344 app tests, :core, lint, detekt, screenshots, assembleDebug);
  coverage 164/164 (F17–F18 planned). Ponytail plugin not installed — manual YAGNI pass (no new abstractions;
  the fast-log observer reuses the Room flow; widget refresh reuses `Widgets.updateAll`).
- 2026-11-08 PR #9 (v0.10.0) merged after green CI (push + pull_request) → d2c4a4d. Phase 16 started: T229–T235 (life modes, DB v2 migration, Weekly Story).
- 2026-11-08 002 Phase 16 (T229–T241): life modes (LifeModeRules test-first; reminders, fasting, workouts, streak,
  adaptive target, Today, widgets, story, profile.json), DB v2 (MIGRATION_1_2, CREATE only), Weekly Story
  (WeeklyStoryBuilder test-first, Monday 06:00, rest/rough variants), earned celebrations (Milestones), ring
  timeline, review prompt v1.1, risks R23–R25, 1.0 manual script. Independent review: 1 HIGH + 6 MEDIUM + 7 LOW —
  all HIGH/MEDIUM and 6 LOW fixed with tests, 1 LOW accepted.
- ✅ Final checkpoint Phase 16 / v1.0.0 (kalil-checkpoint + kalil-qa across the whole app): gate green (362 app
  tests, :core, lint, detekt, screenshot matrix incl. 5 themes, assembleDebug); coverage 176/176 (F01–F19, six
  shapes); QA report ops/qa/report-v1.0.0.md. Ponytail plugin not installed — manual YAGNI pass (one hidden
  delight instead of five; celebration keys in DataStore, no new table; story reuses weekly-summary stats).
- 2026-11-08 PR #10 (v1.0.0) merged after green CI (build + release-smoke; one release-smoke fix: Weekly Story
  weekStart as text, StoryCard kept under R8) → 6a66c65. Distribution check (kalil-release): beta-build →
  `beta-1.0.0.5` Latest with kalil-beta.apk, dev-build #25 green (alpha), README links point to latest. T242 ✅.
- 2026-11-08 003 Phase 17 (T301–T312): MealPlanSuggester + DaySetup v2 (:core, test-first), Day setup v2,
  SystemHandoff + Reminders step, SettingsRoute(section), photo key wizard + camera gate, main-button sheet,
  jargon out + Claude tab hidden, brand/quotes + CopyLintTest, F20–F22 in seven shapes. Independent review:
  2 HIGH + 8 MEDIUM + 8 LOW — all fixed with tests.
- 2026-11-08 17:09 v1.1.0 distribution check: beta-build #8 green → `beta-1.1.0.8` Latest on bd16078 with
  kalil-beta.apk (+ versioned APK, mapping); dev-build #31 green (alpha). Phase 18: T313–T318 done (copy, Settings
  hub, backup card, My day/Reminders, appId in backups, Today swipe-delete + ‹ day ›).
- 2026-11-08 night: Phase 18 T319–T323 done. T323 re-audits by fresh agents: rounds 1–4 found 6/6/4/2 S2 (all fixed
  with tests), round 5: 0 S1/S2. Phase review 2 HIGH / 3 MEDIUM fixed. Local gate green; v1.2.0 release prep done.
- 2026-11-08 21:21 v1.2.0 distribution check: PR #14 merged (e37ab4e) after CI green on e0d6048 (one CI red before:
  F20_M1 time-of-day test flake, fixed). beta-build #9 / dev-build #32: failed to start (no runner, no logs —
  Actions quota). Not re-run (would hit the same limit). Morning report updated.

- 2026-11-08 22:25 Local release (D-50): PR #15 gate green at d0b6018 → merged e1d3a75 (comment on PR: CI unavailable,
  local gate green). beta 1.2.1.100 built from main + smoke OK; delivered as a chat file (release publishing not
  available from this session). Next local beta build: run number 101.
- 2026-11-09 Phase 19 (T330–T338): Gemini failures classified, thinking per family, stable default + fallback,
  25 s test with details, diagnostics, fatal vs retry. Independent review 1 HIGH + 6 MEDIUM fixed. PR #16 merged,
  beta 1.2.2.101 built locally and delivered as a file.
- 2026-11-09 Phase 19b (T339–T342): 3.x default + fallbacks, Google's "use models/X" followed, thinking level
  verified per name, one faster model on a test timeout. Review 2 MEDIUM + 1 LOW fixed. PR #17 merged, beta
  1.2.3.102 built locally and delivered as a file.
- 2026-11-09 Phase 20 (T350–T357, D-52): Claude meal import (Share, clipboard, paste), Gemini and in-app analysis
  removed, coach → Claude. Re-audit 0 S1/S2 after fixes; review 6 MEDIUM fixed. PR #18 merged, beta 1.3.0.103 sent.
- 2026-11-09 T417 ✅ internal checkpoint (Phase 22 QA): F25/F26/F27 + F05 (correction re-share, duplicate, drink block)
  in seven shapes — 53 cases, 11 new F05 IDs; coverage 337/337 (F25–F27 out of PLANNED, F28 stays until T419).
  BUG-028..031 fixed with regression tests (3 × S3, 1 × S4). Old-backup round trip: the 1.3.0 persona backups
  (format v1, schema 2, frozen in fixtures/v1.3) restore into schema 3, take a drink, an edited + moved 1.3 meal and
  drink, and a Claude re-share, then back up as v2 and restore with every table identical; a 1.3-shaped DB file
  migrates 2 → 3 the same way. Gate green: ktlint, detekt, lint, :core:test (516), :app:testDebugUnitTest (917),
  verifyRoborazziDebug (+8 goldens claude_meal_update), assembleDebug. Ponytail not installable; step 5b's subagent
  not available here → builder review, notes in ops/questions.md. Owner: device steps in ops/manual-tests.md ›
  "QA pass 1.4 (F25–F27, F05)" at T419.


## 2026-11-09 — v1.4.0 (T419)
- Phase 20.4 (EGM, drift, Goldfish), T410 migration 2→3, T453–T455, Phase 20.5 (55 SM findings; 3 fresh re-reviews →
  PASS), Phases 21–22, T417, T419 (004 drift PASS; first-time re-audit rounds 1–3 → PASS; code review rounds 1–3 →
  all S2 fixed). Schema 3 frozen (FROZEN_V3_SHA256). QA 337/337. Beta 1.4.0 run 104, local build, APK as chat file
  (release uploads blocked by the session proxy, T454).

## v1.4.1 regression-first
- T461 / T463 (run on the unmodified 1.4.0 code at c24e7a4, all failed as expected; then pass with the fix):
  `./gradlew :app:testDebugUnitTest --tests '*T461DetailSheetsTest*' --tests '*T463PastFastsTest*'`
  - `T461 weight tile body opens its 7-day sheet, its action still opens Progress` — FAILED (tile went to Progress)
  - `T461 workouts tile body opens its 7-day sheet, its action still logs a workout` — FAILED (tile opened capture)
  - `T461 micro tile body opens its 7-day sheet, its action still adds one` — FAILED (no sheet)
  - `T461 steps tile body opens its 7-day sheet when steps are on` — FAILED (no sheet)
  - `T463 Progress has a Past fasts row that opens the fast history` — FAILED (no row)
Run on the 1.4.0 app code (ba75663 + only the T460a build infrastructure: buildSrc generator, SKILL.md compact
markers, generated asset wiring), before any behaviour change. Each failed for the bug it guards:
- `./gradlew :core:test --tests '*ClaudeMealParserTest*'` → FAILED `T460a the bundled instructions are never a meal -
  marker means NoBlock` (parse returned the example Meal).
- `./gradlew :app:testDebugUnitTest --tests '*T460*'` →
  - FAILED `T460RegressionTest.T460a F29_B1 the bundled text parses as NoBlock although it holds the example block`
  - FAILED `T460RegressionTest.T460a F29_B1 banner check with the bundled text on the clipboard offers nothing`
    (the banner offered the example apples)
  - FAILED `T460SnapAppTest.T460b Snap copies the instructions even after the guide was seen` (Claude opened, clipboard
    unchanged)
  - FAILED `T460SnapAppTest.T460b F29_G1 tap budget - long-press Log something copies and opens Claude in one gesture`
  - FAILED `T460SnapAppTest.T460b F29_G2 the meal reminder action and the widget (snap request) copy, then open Claude`
  - FAILED `T460NoBlockTest.T460d the NoBlock screen keeps the question line and shows the copy button` (no button)
  - FAILED `T460NoBlockTest.T460d Hebrew at 200 percent - the copy line and button read in Hebrew`
  - passed (infrastructure, not a regression test): `T460a the generated asset is the reviewed golden file …`
- T462 (run on the unmodified 1.4.0 code at 0a2ca9d, failed as expected; passes with the fix):
  `./gradlew :app:testDebugUnitTest --tests '*T462RestoreListTest*'`
  - `T462 Restore from folder lists every backup, newest first, the newest restorable one pre-selected` — FAILED
    (no "Choose a backup" list: 1.4.0 went straight to "Import this backup?" for the newest latest file)
- T464 (run on the unmodified 1.4.0 code at 0a2ca9d, failed as expected; pass with the fix):
  `./gradlew :app:testDebugUnitTest --tests '*T464MyFoodPortionRoundTripTest*'`
  - `T464 round trip - 2 thin slices keep qty, unit and grams from save to edit, backup, restore and re-log` — FAILED
    (after the portion was renamed, the edit sheet still showed the old name instead of "serving")
  - `T464 renamed portion - the old name shows as serving, grams kept, re-log by weight` — FAILED (same)
  - `T464 no linked food - a portion name shows as serving, a unit code stays` — FAILED (showed the name)
  - qty + unit + grams themselves already survived save → edit → backup JSON → restore → copy/re-log on 1.4.0.
- v1.4.1 fix round, T407 gate failure (`T407RelogTest` quick calories "expected: 250.0 but was: 502.0" in the fresh
  full gate at c2a84f9; passed alone). Root cause, app bug latent since T407: the quick-calories (and search) field took
  its value from the view model's combined `stateIn` flow; a keystroke's recomposition that ran before the flow caught
  up showed the stale text and reset the caret to the start, so 2-5-0 became 502 under load. Run on c2a84f9 + only
  the new test:
  `./gradlew :app:testDebugUnitTest --tests '*T407QuickKcalLagTest*'` → FAILED
  `T407 quick calories typed fast keep their order when the view model lags a frame behind` (expected 250, was 502 —
  the gate's exact value); passes with the fix (the field shows its own state, 6066b7f).
- Review 2026-11-11_1.4.1-review-1 S3 items, run on 6066b7f + only the new tests and the `LocalCopyInstructions` test
  seam (the copy's result still ignored), all failed for the bug they guard; all pass with the fixes:
  `./gradlew --continue :core:test --tests '*ClaudeMealParserTest*' :app:testDebugUnitTest --tests '*T460SnapAppTest*V1*'
  --tests '*T464MyFoodPortionRoundTripTest*V1*' --tests '*T462RestoreListTest*V1*'`
  - V1-01 `T460SnapAppTest.V1-01 a cold-start Snap waits for window focus before reading the clipboard` — FAILED (the
    question came before focus: the clipboard was read unfocused)
  - V1-02 `ClaudeMealParserTest.V1-02 an answer that mentions the marker in prose still parses` — FAILED (NoBlock)
  - V1-03 `T460SnapAppTest.V1-03 a copy that fails says so - no paste hint, Claude still opens` — FAILED (no failure
    message; the paste hint showed)
  - V1-04 `T464MyFoodPortionRoundTripTest.V1-04 saving the edit sheet without touching the amount keeps the stored
    unit, not the shown serving` — FAILED (saved "serving" over "פרוסה דקה")
  - V1-05 `T462RestoreListTest.V1-05 one unreadable file is skipped - every other backup is still listed` — FAILED (one
    IOException emptied the whole list: "no backup")
  - V1-06 `T462RestoreListTest.V1-06 a newer safety copy is listed with its kind but the newest regular backup is
    pre-selected` — FAILED (the safety copy was pre-selected); plus `:core` `RestoreListTest.V1-06 the newest regular
    backup is pre-selected, not a newer safety or earlier copy` (written with the fix: needs `Kind`)
  - S4 V1-12 (also failed first): `T460SnapAppTest.V1-12 a second Snap while the first is on its way opens Claude once`
    (opened twice), `…V1-12 with the Project set up Snap never asks about a meal on the clipboard - it only opens
    Claude` (asked). S4 V1-11 `T461DetailSheetsTest.V1-11 on an earlier day the weight week still ends today, like
    the movement weeks` was written with the fix. V1-01 also has a device step: `ops/manual-tests.md` › F29 step 7.
- v1.4.1 fix-round gate at 8dcea0f, fresh, split (the first combined run lost its Gradle daemon to memory after
  ktlint/detekt/lint/:core:test had passed): `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest
  --rerun-tasks` → ktlint, detekt, lint (0 errors), `:core:test` 541/541; `:app:testDebugUnitTest --rerun-tasks` 1131,
  0 failed (1 skipped: the `write current fixture` generator); `-p buildSrc test --rerun-tasks` 5/5;
  `:app:verifyRoborazziDebug :app:assembleDebug` green (a first run hit two untouched tests timing out under load —
  `T420bClaudeImportUiTest F05_G5`, `T414DrinksTodayTest F26_U1`; both pass alone and in the full rerun);
  `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=105 :app:assembleRelease` + `scripts/release_smoke.py` OK; the release APK holds
  `assets/kalil-instructions.txt` (5,864 bytes).
- Review 2026-11-11_1.4.1-review-2 (V2-01…V2-06), run on 1cbe3c1 + only the new tests (no main-code change), each
  S3 test failed for the bug it guards; all pass with the fixes:
  `./gradlew --continue :core:test --tests '*ClaudeMealParserTest*' :app:testDebugUnitTest --tests '*T407RelogTest*'
  --tests '*T460SnapAppTest*' --tests '*T464MyFoodPortionRoundTripTest*' --tests '*T462RestoreListTest*'`
  - V2-01 `T407RelogTest.V2-01 after process death the typed quick calories and search come back - Add logs the 250
    he sees` — FAILED (the restored field was empty; Add did nothing)
  - V2-02 `T460SnapAppTest.V2-02 a Snap that never gets focus stops waiting after 3 s and asks - nothing is copied
    later` — FAILED (no question: the Snap waited for focus with no bound); `…V2-02 leaving Kalil while a Snap waits
    for focus cancels it - back later, nothing fires` — FAILED (the old Snap fired on the later focus)
  - V2-03 `ClaudeMealParserTest.V2-03 the share contract states the header-line rule the parser uses, not any text
    with the marker` — FAILED on the unamended contract (`:core:test --rerun`, contract at 1cbe3c1); passes with the
    amended contract. Docs amended: claude-meal-share.md, tasks T460a/T462, ops/questions.md, Goldfish #1 note.
  - V2-04 `T464MyFoodPortionRoundTripTest.V2-04 changing only the amount keeps the stored unit - 40 g to 60 g is 3
    thin slices, never servings` — FAILED (saved [3.0, serving, 60.0]: "serving" over the stored "פרוסה דקה")
  - S4 V2-05 `T460SnapAppTest.V2-05 Settings - a failed copy is said once, and before Claude opens over it` — FAILED
    first (Claude opened at once). S4 V2-06 `T462RestoreListTest.V2-06 an unreadable safety copy on the phone is
    skipped - the readable one and the folder still listed` covers the V1-05 phone path (already fixed: passes).
  - `V1-01` adjusted for V2-02: "nothing before focus" is now checked inside the 3 s wait (virtual clock).
  - F29 coverage: E1 = buildSrc `ClaudeInstructionsTest` (tagged `F29_E1`, scanned by `qa_coverage.py`'s
    `android/*/src/test` glob); E2 `ClaudeMealParserTest.F29_E2 …`, B2/E2 `ClaudeMealViewModelTest.F29_B2 F29_E2 …`
    and the NoBlock screen test; I1 `T460SnapAppTest.F29_I1 …`; R1 `T460NoBlockTest.F29_R1 …` →
    `qa_coverage.py`: 358/358, 0 missing.
- v1.4.1 final gate at 3425d6c, fresh, one pass (daemons stopped first): `clean ktlintCheck detekt lint :core:test
  :app:testDebugUnitTest --rerun-tasks` → ktlint, detekt clean, lint 0 errors, `:core:test` 543/543,
  `:app:testDebugUnitTest` 1140, 0 failed (1 skipped: the `write current fixture` generator); `-p buildSrc test
  --rerun-tasks` 5/5; `:app:verifyRoborazziDebug :app:assembleDebug` green (no timeouts this time);
  `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=105 :app:assembleRelease` → `app-release.apk` 1.4.1-beta.105 / 10401105,
  `scripts/release_smoke.py` OK (18.5 MB); `unzip -l` shows `assets/kalil-instructions.txt` (5,864 bytes).
  `qa_coverage.py` 358/358, 0 missing. T466, T467 ticked.
- Review 2026-11-11_1.4.1-review-3 (R3-01…R3-09, P-01, P-02; P-03 declined), regression-first.
  Run 1, on f54fb58 + only the new tests (no main-code change):
  `./gradlew :app:testDebugUnitTest --tests 'app.kalil.qa.T460SnapAppTest' --tests
  'app.kalil.data.T464MyFoodPortionRoundTripTest' --tests 'app.kalil.backup.T462RestoreListTest'` → 42 run, 4 failed,
  each for the bug it guards:
  - R3-05 `T460SnapAppTest.R3-05 a second Snap while a Snap question is up is ignored - never two dialogs` — FAILED
    (the "add it?" dialog stacked over the unsure question)
  - R3-06 `T460SnapAppTest.R3-06 leaving Kalil while the paste hint shows - Claude never opens from the background` —
    FAILED (opened = [claude] after ON_STOP)
  - R3-07 `T464MyFoodPortionRoundTripTest.R3-07 switching the unit away and back keeps the stored unit - never
    serving` — FAILED (saved [2.0, serving, 40.0] over "פרוסה דקה")
  - R3-08 `T460SnapAppTest.R3-08 Add in the unsure question never reads a clip marked sensitive` — FAILED (the
    sensitive clip was read and shown as a meal; no "Nothing to import")
  - R3-01 and R3-02 pass on the current code (the behaviour was already right; the old tests couldn't prove it).
  Run 2, R3-01/R3-02 against the pre-fix code (temporary reverts, restored after):
  - R3-02 `T462RestoreListTest.V2-06 R3-02 an unreadable safety copy on the phone is skipped - the readable one and
    the folder listed` — new portable seam `RestoreService.readSafetyCopy` (throws IOException for one file; replaces
    `/proc/self/mem` + `assumeTrue`, so it never passes vacuously). With the V1-05 catch removed from the phone path
    (pre-V1-05) → FAILED (the listing threw; no restore list).
  - R3-01 `T460SnapAppTest.R3-01 a Snap that timed out never fires later - a non-meal clip stays, Claude is not
    opened` — pre-V2-02 (focus wait unbounded) → FAILED (no question after 3.5 s). A "late fire" mutant (asks, then
    still Snaps on a later focus) → FAILED (clipboard = the instructions), while the old meal-clip V2-02 test PASSED
    on that mutant — the vacuity R3-01 named.
  - S4 test-only: R3-03 `V1-01 …` and `V2-02 R3-04 …` wait on / count the question texts (the "Not now" label is shared
    by both dialogs); R3-04 waits for Today, checks nothing is decided at 1 s, and counts 0 dialogs at idle (no
    real-time negative wait).
  - Fixes: R3-05 Snap ignored while askUnsure / importFirst / the guide is up; R3-06 ON_STOP cancels `opening` too;
    R3-07 `EditItem.loadUnit` — the stored unit is kept whenever the unit equals the load-time one; R3-08 "Add" uses
    `ClaudeClipboardViewModel.paste()` with the banner's M5 mime/sensitive check; P-01 one `copyAndOpen` branch (hint or
    copy-failed message); P-02 `LocalCopyAndOpenClaude` is `(Context) -> Unit`; R3-09 T466/T467 notes. P-03 declined
    (the 3 s focus timeout stays: review-2 asked for it). All pass with the fixes (targeted run: 96 tests, 0 failed;
    ktlint + detekt clean). No new strings, no Room/backup change.
- Review-3 final gate at 8a2beae, fresh (daemons stopped first), all four steps, no timeouts:
  `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks` → ktlint, detekt clean, lint 0
  errors, `:core:test` 543/543, `:app:testDebugUnitTest` 1145, 0 failed (1 skipped: the `write current fixture`
  generator); `-p buildSrc test --rerun-tasks` 5/5; `:app:verifyRoborazziDebug :app:assembleDebug` green (1145, 0
  failed); `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=105 :app:assembleRelease` → `app-release.apk` 1.4.1-beta.105 /
  10401105, `scripts/release_smoke.py` OK (18.5 MB); `unzip -l` shows `assets/kalil-instructions.txt` (5,864 bytes).
  `qa_coverage.py` 358/358, 0 missing.

## v1.4.2 (005)
Part A (T470–T473), builder on a worktree branch off `ccr-a6cc6426-ttqle1` @ 6fd7f98. Regression-first: every behaviour
test was run red on the pre-task code (or on a stub with the pre-task behaviour) before the fix.
- **T470** (commit "T470: …") — `ClaudeHandoff` (pure `build`/`direct`/`chooser` + `send` with A-9 fallbacks through a
  `Launcher`), `ClaudeApp.sharePhoto` (C-10) now uses it (A-8), `DeviceLocalStore.handoffEnabled` (default false, A-2),
  M-HANDOFF in `ops/manual-tests.md`, six open `[T470]` questions. Tests: `ClaudeHandoffTest` (10), `HandoffFlagTest` (2).
  Red (stub with no intent fields / NONE, no flag): `ClaudeHandoffTest > T470 F30_G1 … FAILED — getType() expected
  image/jpeg but was null`; `F30_B2 … chooser … expected CHOOSER but was NONE`; `F30_B1 … expected STORE but was NONE`;
  `HandoffFlagTest > T470 handoffEnabled is off by default, survives a restart … FAILED — expected to be true`
  (9 of 12 red). Not red on the old code, by design: `A-8 sharePhoto … ClipData` (Android's
  `migrateExtraStreamToClipData` already added ClipData at `startActivity`; the test guards the refactor), `neither
  Claude nor the chooser - NONE`, `A-2 never in PortableSettings`. Green: 12/12, plus `ClaudeAppTest`,
  `DeviceLocalStoreTest` unchanged (19 tests, 0 failed); ktlint + detekt clean.
- **T471** (commit "T471: …") — `food/HandoffPhotos` (camera raw → `PhotoStore.compress` → `cache/capture/handoff-<uuid>.jpg`
  via a `.part` file; gallery read once and copied; `discard` for "לא עכשיו"; `sweep` > 24 h incl. `share-*`, run at
  start on `Dispatchers.IO` in `KalilApplication`), `ui/claudemeal/HandoffPhotoSource` (`TakePicture` + `PickVisualMedia`,
  no CAMERA, seam `LocalHandoffPhotoSource`). Tests: `HandoffPhotosTest` (9). Red (stub = the pre-task behaviour: raw
  file kept, nothing re-encoded or deleted; CAMERA temporarily added to the manifest): `F30_E4 sweep - 23 h stays, 25 h
  goes … expected: 3 but was: 0`; `F30_B3 a cancelled camera leaves no file … expected: Cancelled but was: Ready(…)`;
  `F30_E6 … expected to start with: handoff- but was: afa4f3f1-….jpg`; `F30_E3 a sent file survives … exists()
  expected to be false`; `F30_E7 A-21 … expected not to contain: android.permission.CAMERA` (8 of 9 red; the
  food_entry/backup guard passes on both, by design). Green: 9/9 + `PhotoStoreTest`, `ClaudeHandoffTest`,
  `BackupFixtureTest` (goldens byte-identical, 1 skipped = the fixture generator), `AutoBackupRulesTest` — 28, 0 failed.
  Note: the disk filled up once (stale `/tmp/robolectric-nativeruntime*` from 11-07/11-09, mapped by no process,
  removed; 1.9 GB free after).
- **T472** (commit "T472: …") — Snap with the handoff ON (A-4/A-11): `SnapSourceSheet` (צלם / מהגלריה / "לא עבד? העתק
  הוראות", copy first after "No"), `HandoffPreviewDialog` ("שלח ל-Claude" primary, "לא עכשיו", the 1.4.1 route), the hint
  "שלח ב-Claude, ואז שתף את התשובה לקליל" (same 1.5 s pause as 1.4.1 before Claude covers Kalil), A-9 outcomes (STORE →
  the preview stays with "Claude לא מותקן…", NONE → the 1.4.1 route), "זה עבד?" (`SnapLoop` + `DeviceLocalStore`, A-15),
  Settings › זיהוי אוכל switch (A-17). OFF: the old `openClaude` body moved verbatim into `classicSnap`. 17 strings he/en.
  Tests: `T472SnapHandoffAppTest` (15). Red (the same code with the handoff branch and the Settings switch disabled =
  the 1.4.1 behaviour): 12 of 15 FAILED, e.g. `T472 F30_G1 ON - Snap, Take a photo, Send to Claude … ComposeTimeoutException
  (no node 'Take a photo' after 10000 ms)`, `F30_U2 Settings - the experiment is off … ComposeTimeoutException`; the three
  OFF guards (`F30_E5 F30_G3`, `F30_R2`, `F30_U1`) pass on both, as A-12 requires. Green: 15/15; `T460SnapAppTest`,
  `F20FirstRunAppTest` unchanged and green; `ui.claudemeal.*`, F07, F20ClaudeSetup, F21 — 108, 0 failed; `CopyLintTest` +
  i18n parity green. A-16: Kalil-side taps measured by the UI test **ON = 4** (Snap, צלם, שלח ל-Claude, אשר) vs **OFF = 2**
  (Snap, אשר) — ON moves "open the chat, attach, paste" out of Claude into Kalil; Claude's side is counted in M-LOOP.
  Screenshots (`HandoffScreenshotTest`, recorded alone with `recordRoborazziDebug --tests`): `handoff_source` ×8,
  `handoff_source_copy_first` ×4, `handoff_preview` ×8, `handoff_preview_no_claude` ×2, `handoff_settings` ×8. Hebrew read
  (Read tool, shown at 923×2000 of 1233×2673): RTL rows with the icon at the start, „…“ quotes render, "ל-Claude" /
  "ב-Claude" in the right order, nothing clipped or overlapping at 200 % (title wraps to 2 lines, switch stays at the end),
  the "not installed" line in error colour above the buttons.
- **T473** (commit "T473: …") — `:core` `claude/SnapLoopStats` (A-10 rules 1–8: one open loop, a repeat Snap counts in
  it, `saved` closes only an open loop, 3 h window, negative/over-long dropped, route = the last of handoff/copy, median and
  last 7 per route, craving never in a loop, last 200 events, encode/decode, the plain-text report); app `claude/SnapLoop`
  stores events in `DeviceLocalStore` (`snapLoopEvents`, read-modify-write under its lock); hooks: Snap (an accepted
  `openClaude`), source pick, handoff sent, Copy instructions (sheet, preview, failed-photo action), answer imported
  (`ClaudeMealViewModel`, a fresh take that parses as a meal), saved (`logNew` success only), craving (Today's chip and
  `+` › בא לי לנשנש callbacks via `LoopEventsViewModel`, never the check-in reopen). Diagnostics ("אבחון") in Settings ›
  Advanced › About (A-1, "בדרך כלל", A-18), "שתף דוח" = `text/plain` chooser on tap. M-LOOP written. F30/F33 case IDs in
  qa-flows (lists replace the two tables, same content); `qa_coverage.py` reads 005 → **392/392**.
  Tests: `SnapLoopStatsTest` (core, 16), `T473LoopStatsAppTest` (8, incl. `T472 F30_I1` restore). Red: core on a stub
  (no loops / no encoding) — 15 of 16 FAILED, e.g. `F33_G1 one loop … NoSuchElement`, `F33_E3 … the 201st pushes out
  the oldest FAILED`; app with `SnapLoop.record` a no-op and Diagnostics hidden (the T472 state) — 6 of 6 FAILED, e.g.
  `F33_G1 F30_G1 F30_G4 the loop is recorded … FAILED`, `F33_E4 … FileNotFoundException (no device-local file)`,
  `F33_G2 Share report … ComposeTimeoutException`. Added after that red run: `F33_M1 Diagnostics per route` (red by the
  same hidden Diagnostics) and `T472 F30_I1` (first run failed on a test bug: the fake camera rewrote the photo on every
  recomposition). Green: core 16/16, app 8/8. Loops recorded by the UI test: **ON = 5 Kalil events (handoff)**, **OFF = 3
  (clipboard)** — Snap, צלם, שלח, import, אשר vs Snap, import, אשר. Screenshots `diagnostics` ×8 + `diagnostics_empty` ×2;
  Hebrew checked: "בדרך כלל: 1:32 דק׳", rows "1:35 דק׳ • 5 פעולות בקליל", „בא לי לנשנש“ plural "פעמיים", the 200 % lines
  wrap without clipping; the empty state had "נפתח 0 פעמים" — fixed (the line hides at 0) and re-recorded.
- **Part A gate** (after T473): `ktlintCheck detekt lint :core:test :app:testDebugUnitTest` → ktlint + detekt clean,
  lint 0 errors (62 warnings, 1 hint), `:core:test` 559/559, `:app:testDebugUnitTest` 1196, 0 failed (1 skipped: the
  fixture generator); `:app:verifyRoborazziDebug` green (40 new images recorded alone first). `FROZEN_V3_SHA256` and
  the backup goldens untouched (no entity, Migration or backup change). `qa_coverage.py --check` 392/392.
- **T474** (42b7e2b) — skipped (A-22): a new dependency that changes the share sheet even when OFF; "קליל first" is
  ranked by the launcher on the OnePlus 10T, which no test can show. `ops/questions.md`, F30 note, M-HANDOFF Q4 "skipped".
- **T480** (0a64a6a) — README "How to log food" (D-60 route, skill optional, the OFF experiment), install guide step 5,
  manual-tests "QA pass 1.4.2" links M-HANDOFF/M-LOOP (A-20), roadmap 005 row. `skills/kalil-meal/README.md` already
  matched D-60 (unchanged).
- **T481** (QA, not ticked — review first):
  - F31/F32 turned from tables into ID lists (same cases) → `qa_coverage.py --check` **408/408**, 0 missing (F30–F33 =
    59 cases).
  - New tests: `T478StreakRingsWordsTest.F31_M1 no chip at streak 0, in Sick or Break, or on a day ahead`, `F31_R1
    process death with the freeze explanation open and the hint seen` (A-16), `T479ProgressMoreTest.F32_I1 back from
    Past fasts - Progress keeps its scroll position` and `F32_I1 recreated while Past fasts is open` ("צומות קודמים" is
    a sheet, so Back = the sheet's dismiss; a short h480dp screen so the list really scrolled). F32 R1 was already there.
  - **BUG-032** (S4, 59bd588, tagged T478): the streak explanation closed after a process death (its `rememberSaveable`
    sat inside the chip's condition, and Today reloads with no streak first). Red: `F31_R1 … FAILED — could not find any
    node … 'One day a week without logging'`; green after moving the state above the condition.
  - **Flake `T414DrinksTodayTest.F26_E1`** — cause: "−" removes the newest drink of the view model's state (what the screen
    shows), but the test waited on the database before each tap; under load a tap landed while the screen was still
    loading (first tap, line 303) or still showed the drink just removed (second tap, line 306) → a no-op, then a 10 s
    timeout. Before: 2 of 3 class runs failed (both lines seen). Fix: `shown(...)` waits until the screen's state lists the
    expected drinks before each tap; no assertion changed. After: 5 of 5 class runs green, and green in both full runs.
  - **Flake `F24MoveCopyFlowTest.F24_U1`** (seen once, in the Roborazzi run of the merged gate): the same pattern —
    waited for the stored `gestureHint` then asserted "הבנתי" gone while the screen still showed it. Now it also waits for
    the screen; the assertion stays. 3 of 3 class runs green, then green in the full verify run.
- **Merged gate (Parts A + B together, first full run)**:
  - Run 1 `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks`: ktlint/detekt failed on my
    new test lines (fixed), and **`T460SetupScreenTest` 2 failed** — a merge-level miss of T475: T460c still selected
    the 1.4.1 `claude_setup_skills` text (he + en); part B ran only the T460 *Snap* tests. Fixed in 74744bc (tagged T475,
    selectors = the approved text).
  - Run 2 (from clean, same command): ktlint + detekt clean, lint **0 errors, 62 warnings, 1 hint**, `:core:test`
    **559/559**, `:app:testDebugUnitTest` **1221, 0 failed, 1 skipped** (the fixture generator).
  - `./gradlew -p buildSrc test --rerun-tasks`: **5/5**.
  - `:app:verifyRoborazziDebug :app:assembleDebug`: first try 1 failure (F24_U1 flake above); after the fix
    `ktlintCheck detekt :app:verifyRoborazziDebug :app:assembleDebug` green — 1221 tests, 0 failed, 1 skipped, **no
    screenshot differs** (parts A and B touched different composables, so nothing was re-recorded); APK built.
  - `FROZEN_V3_SHA256` and the backup goldens untouched (green in the suite).
- **Review-1 fix round** (2026-11-12; `docs/reviews/2026-11-12_1.4.2-review-1.md` R1-01…R1-12, P-01…P-07, and
  `docs/reviews/2026-11-12_005_DRIFT_REPORT.md` D5-01…D5-14). Regression-first: each S3 test was run red on the
  pre-fix tree (248b313), then green. Commits bf20814 (T473), be9e41f (T472), d6bef25 (T479), 8865d49 (T471),
  012d724 (T473), cb24479 (T472), 5324599 (T482).
  - **R1-01** `T472SnapHandoffAppTest > R1-01 F30_I2 Send, then leave within 1_5 s - nothing is sent and the photo is
    back on return`. Red: `ComposeTimeoutException: … contains 'Only this photo' … still not satisfied after 10000 ms`
    (the preview had been cleared at the tap). Green: passes; T472 class 17/17 (after P-07).
  - **R1-02** `SnapLoopStatsTest > R1-02 A-10 rule 1 amended - a Snap after an import, a send or a copy starts a new
    loop`. Red: `expected: LoopRecord(start=1800000600000, durationMs=60000, route=CLIPBOARD, kalilEvents=3) | but was:
    LoopRecord(start=1800000000000, durationMs=660000, route=CLIPBOARD, kalilEvents=5)`. Green: 17/17. A-10 rule 1
    amendment dated in tasks.md › Amendments.
  - **R1-03** `SnapLoopTest > R1-03 Did it work - later asks at most once more, at the next Snap, never at each import`
    and `R1-03 switching the experiment off clears the pending question`. Red: both `expected to be false` (asked again at
    the second import; `handoffAskPending` still true after OFF). Green: 3/3 class.
  - **R1-04** `SnapLoopTest > R1-04 a stats write runs off the caller's thread and a failing store never throws into the
    Snap`. Red: `expected not to contain: snap-main | but was: snap-main @coroutine#3` (first run, before the thread
    check allowed the debug thread suffix: `FileNotFoundException: …/not-a-folder/device-local.properties.tmp (Not a
    directory)`). Green: passes.
  - S4 without a dedicated red: R1-05 (dialog cleared before the write), R1-06 = D5-01 (null flag = busy), R1-08 (the
    self-counting T472 F30_G4 removed; T473 F33_G1 F30_G4 asserts ON 5 / OFF 3 recorded Kalil events), R1-09 (the
    check that could not fail dropped), R1-10 (F33_E4 reads the real `datastore/settings.preferences_pb` and a crash
    report written by CrashLog.report/save; no source grep), R1-11 (key `progress_needs_month`, freeze line without
    "this week", English “…” around button names). Tests added with a red anyway: `R1-07 every Snap also sweeps photos
    older than 24 h` (red: `condition still false after 10000 ms`), `R1-12 Back on the preview closes it and keeps the
    photo until the sweep (P9)` (red: `expected to be true` — the file was deleted). Both green.
  - Drift: D5-01 (= R1-06), D5-02 (`hub_advanced_sub` he/en name אבחון / Diagnostics), D5-03 (`HINT_MS` =
    `SnapLoopStats.WINDOW_MS`), D5-04…D5-14 docs (5324599). D5-15 is the release step.
  - Ponytail: P-01 `PhotoStore.captureDir/captureUri`; P-02 `SnapHandoffHost` + `SnapHandoffState` in `SnapHandoff.kt`
    (KalilApp −149 lines; no test touched); P-03 `LoopEventsViewModel` → `TodayRoute(onCravingOpen)`; P-04 non-null
    `SnapLoop` in `ClaudeMealViewModel` (6 hand-built test VMs pass `testSnapLoop()`, no assertion changed); P-05 the
    report is built on the "Share report" tap; P-07 removed T472 `F30_G4` and T479 `F32_E1 short card labels`
    (`qa_coverage.py --check` 408/408). P-06 skipped (optional): `installed()` and `resolves()` answer different A-9
    questions (Play Store vs chooser) and `ClaudeHandoffTest` pins both orders.
  - Screenshots re-recorded (copy only, English): `handoff_preview` ×4 + `_no_claude`, `handoff_settings` ×4,
    `diagnostics` ×4 + `_empty`. No Hebrew image changed (the Hebrew edits — the freeze line and the Advanced subtitle —
    are on no recorded screen); checked `handoff_preview_no_claude_light_en_100pct`: “Send to Claude” quoted, two lines,
    nothing clipped.
  - **Gate (fresh, stale daemons killed first):** (1) `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest
    --rerun-tasks` → ktlint + detekt clean, lint 0 errors / 62 warnings / 1 hint, `:core:test` 560/560,
    `:app:testDebugUnitTest` 1225, 0 failed, 1 skipped (the fixture generator). (2) `./gradlew -p buildSrc test
    --rerun-tasks` → 5/5. (3) `:app:verifyRoborazziDebug :app:assembleDebug` — run 1: 1225 tests, 1 failed =
    `T462RestoreListTest > T462 choosing another backup … restores exactly that one` (`expected: [Import complete] but was:
    [Import complete, Import complete]`; the 1.4.1 restore list, untouched by 005; it passed in step 1 and 3/3 runs of the
    class alone) → run 2 of the same step: 1225 tests, 0 failed, 1 skipped, verify green (no screenshot differs), APK
    built. `qa_coverage.py --check` 408/408. `FROZEN_V3_SHA256` and the backup goldens untouched (green in the suite).
- **Review-2 fix round** (2026-11-12; `docs/reviews/2026-11-12_1.4.2-review-2.md` R2-01…R2-10). Each test was run red
  on the code before its fix, then green.
  - R2-01 (T482, S3) — `T462RestoreListTest` `R2-01 a slow safety-copy list never writes back a stale state - one Import
    complete and busy ends` (latch-delayed `safetyCopies` via the test seam `RestoreService.beforeSafetyList`). Red:
    `unexpected (1): Import complete — expected: [Import complete] but was: [Import complete, Import complete]`. Green:
    T462RestoreListTest 12/12, F03BackupFlowTest 7/7. Fix: every `transient` write is `MutableStateFlow.update {}`; the
    safety-copy list is read first, then merged.
  - R2-02 (T473, S3) — `R2LoopFileTest` `R2-02 a stats write leaves device-local properties untouched - same bytes and
    mtime` and `R2-02 existing loop and handoff keys move once from device-local properties`. Red: `expected: …696E737461…
    but was: …68616E646F6666576F726B65643D31…` (handoffWorked=1 written into device-local.properties) and `unexpected (4):
    handoffWorked, handoffEnabled, snapLoopEvents, handoffAskPending — expected: [installId, deviceId, restoreEpoch]`.
    Green: 2/2; DeviceLocalStoreTest 6/6, HandoffFlagTest 2/2, SnapLoopTest 3/3, T473LoopStatsAppTest 8/8 (F33_E4 A-2 now
    reads `snap-loop.properties` and checks the identity file holds no loop/handoff key). Fix: `snap-loop.properties`
    (noBackupFilesDir, own lock), a one-time move, `fd.sync()` before the rename for both files.
  - R2-03 (T473) — `SnapLoopStatsTest` `R2-03 an event stamped earlier but written later goes in time order - the loop
    still counts`. Red: `contents match, but order was wrong`. Green: 18/18. Fix: stamped at the call; time-ordered
    insert.
  - R2-04 (T472) — the answer goes straight to the sheet (`SnapHandoffState.answered`). No new test.
  - R2-05 (T472) — `SnapLoopTest` `R2-05 SnapLoop setEnabled - OFF drops a pending question but keeps the done marker,
    OFF then ON never asks`. Red: `expected to be false` (SnapLoopTest.kt:79, asked again after OFF→ON). Green: 4/4.
  - R2-06 (T472) — `T472SnapHandoffAppTest` `R2-06 Back on the preview offers Photo closed - Undo for 6 s, Undo brings
    the preview back (P9)`. Red: `ComposeTimeoutException: … contains 'Photo closed' … still not satisfied after 10000
    ms`. Green: T472SnapHandoffAppTest 18/18. New string `handoff_photo_closed` (en "Photo closed", he "התמונה נסגרה"),
    action `action_undo`.
  - R2-07 (T472) — `T472SnapHandoffAppTest` `R2-07 D5-01 a Snap before the slow first flag read is ignored - never the
    1_4_1 route, then it works` (latch seam `DeviceLocalStore.beforeLoopRead`). Red with the `handoffOn == null` guard
    removed: `expected to be empty but was: [claude]`. Green: 19/19.
  - R2-08 (T472) — `flowOn(IO)` + `catch { emit(false) }` (handoffWorked → null, Diagnostics → empty state). No new test.
  - R2-09 (T473) — `T479ProgressMoreTest` `R2-09 English - the trend tile and the 30-day tile say their short labels`: a
    guard (green before and after; no red). Green: 10/10. "Snap in Claude" quoted in en `claude_setup_body`,
    `claude_setup_on`, `coach_capture` (+ he `coach_capture`). Re-recorded `claude_project_setup_{light,dark}_en_{100,200}pct`
    (4); checked `_light_en_200pct`: “Snap in Claude” quoted, nothing clipped. No Hebrew screenshot changed.
  - R2-10 (T473) — `testTempDir()` (one root per JVM, shutdown-hook delete) for `testSnapLoop()`, `testLocal()`, F33_I1.
    After a run, no `kalil-test*` folder is left in /tmp. No new test.
  - **Gate (fresh, daemons killed first):** (1) `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest
    --rerun-tasks` → BUILD SUCCESSFUL; ktlint + detekt clean, lint 0 errors / 62 warnings / 1 hint, `:core:test`
    561/561, `:app:testDebugUnitTest` 1232, 0 failed, 1 skipped. (2) `-p buildSrc test --rerun-tasks` → 5/5. (3)
    `:app:verifyRoborazziDebug :app:assembleDebug` → 1232, 0 failed, 1 skipped, no screenshot differs, APK built.
    `qa_coverage.py --check` 408/408. Room schema 3, migrations and backup goldens untouched.
- **Review-3 fix round** (2026-11-12; `docs/reviews/2026-11-12_1.4.2-review-3.md` R3-01…R3-08). New tests were run
  on the code before the fix; the ones marked "guard" pin behaviour that already held (no red).
  - R3-01 (T472, S3) — `T472SnapHandoffAppTest` `R3-01 a held Photo closed Undo never delays the next Snap's hint - the
    hint shows before Claude opens` (Back → "Photo closed · Undo", a meal-reminder Snap, Take a photo, Send). Red:
    `value of: gone(...) expected to be true` at T472SnapHandoffAppTest.kt:368 (the old Undo still holds the queue, the
    hint waits). Green: T472SnapHandoffAppTest 23/23. Fix: `SnapHandoffState.offerUndo/dropUndo` — `openClaude` (every
    Snap) and Send cancel the pending Undo job, which also takes its snackbar off the shared queue.
  - R3-02 (T472) — `R3-02 Undo while Did it work is showing keeps the preview closed`. Red: `value of: gone(...) expected
    to be true` at :430 (the preview reopened over the question). Green. Fix: the Undo guard also checks
    `askWorked` and `sheetAfterAsk`.
  - R3-03 (T472) — `R3-03 TalkBack - a held Undo is cancelled by a new Snap and never reopens an old photo` (Robolectric
    touch exploration on, 60 s later the Undo is still offered). Red: `expected to be true` at :392. Green. Same fix as R3-01.
  - R3-04 (T472) — `R3-04 Undo after the photo was swept keeps the preview closed`: guard (green before and after).
  - R3-05 (T472) — `R3FlagFlowTest` `R3-05 a failed read falls back once - the next write still reaches the switch`
    (new `readOnEach` helper for `handoffEnabled` / `handoffWorked`). Red: `missing (1): true — expected: [false, true]
    but was: [false]`. Green: 1/1. Fix: the read is caught per emission (CancellationException rethrown).
  - R3-06 (T482) — `T462RestoreListTest` `R3-06 a newer safety-copy refresh cancels the older one - never an out-of-order
    list` — red: `expected to be true` at :401 (the older refresh kept running); and `R3-06 busy lasts until the last of
    two overlapping jobs ends` — red: `value of: getBusy() expected to be true` at :420. Green: T462RestoreListTest 15/15.
    Fix: `refreshSafetyCopies` cancels the previous refresh Job; `launchBusy` counts running jobs (Main only).
  - R3-07 (T473) — `R2LoopFileTest` `R3-07 a crash between the move steps - the loop file wins, the leftover keys are
    only removed` and `R3-07 a crash while the loop file was written - a leftover tmp file, the move runs again`: guards
    (green before and after). Fix: best-effort directory fsync after every rename (`syncDir`, FileChannel.force).
  - R3-08 (T475) — `CopyLintTest` `R3-08 P7 Hebrew quote marks are „…“ - never gershayim ״…״ around a word` (rule: a ״
    not after a Hebrew letter; the suggested ״[^״]+״ would also flag "קק״ל … קק״ל"). Red: 12 strings (`coach_capture`,
    `claude_setup_body`, `claude_setup_on`, `my_foods_empty_mine`, `ahead_day_text`, whats-new item "כמו אתמול",
    `claude_problem_nothing_body`, `claude_problem_cut_off_body`, `claude_guide_step2`, `claude_guide_step3`,
    `claude_food_no_github`, `backup_check_failed`). Green: CopyLintTest 5/5. `TodayRound3FixesTest` follows the new
    `ahead_day_text`. Re-recorded he only: `claude_project_setup_{light,dark}_he_{100,200}pct`,
    `claude_steps_light_he_{100,200}pct`, `today_ahead_light_he_{100,200}pct` (8); read `claude_project_setup_light_he_100pct`,
    `claude_steps_light_he_100pct`, `today_ahead_light_he_200pct`: „…“ in place, RTL reads correctly, nothing clipped.
  - **Gate (fresh, daemons killed first):** (1) `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest
    --rerun-tasks` → BUILD SUCCESSFUL; ktlint + detekt clean, lint 0 errors / 62 warnings / 1 hint, `:core:test`
    561/561, `:app:testDebugUnitTest` 1242, 0 failed, 1 skipped. (2) `-p buildSrc test --rerun-tasks` → 5/5. (3)
    `:app:verifyRoborazziDebug :app:assembleDebug` → 1242, 0 failed, 1 skipped, no screenshot differs, APK built.
    `qa_coverage.py --check` 408/408. Room schema 3, migrations and backup goldens untouched.
## v1.4.2 (005) part B

Regression-first: each task's new test was run red on the pre-task code, then green.
- T475 — SHA in the summary line at the end of this section — `CopyLintTest.F31_G1 F31_B1 Hebrew - one brand name, no developer paths, no jargon`
  (`kalil-meal` added to `forbidden`, A-5). Red: `but was: [( name="claude_setup_skills", כבר משתמש ב-skills של Claude
  במחשב? ה-skill kalil-meal עושה את אותו הדבר.)]`. Green: CopyLintTest 3/3, StringParityTest 4/4, T460SnapAppTest 24/24.
  Re-recorded `claude_project_setup_*` (8). Checked he 100 % light and 200 % dark: "ה-Skill של קליל" reads right, nothing
  clipped, no developer id. F31/F32 rows in qa-flows.md got case ids (G1, B1, …) in the Case cell; no renumbering.
- T478 — `T478StreakRingsWordsTest` (7): `F31_G2 F31_E1 the chip shows its unit`, `F31_E1 Hebrew plurals`, `F31_U1 tapping
  the Today chip explains the freeze rule - a button for TalkBack`, `F31_I1 … stays open across recreation`, `F31_M1 the
  fasting chip keeps a fasts unit and is not a button`, `F31_U1 F31_R1 fresh install - the tour first, then the rings
  hint once, never again after a restart`, `F31_R1 existing install - …`. Red (pre-task code, test compiled against the
  1.4.1 API): 7/7 failed — "could not find any node … '12 days'" / "'יום אחד'" / "'3 fasts'", "Failed to assert (OnClick
  is defined) … ContentDescription = '[12-day streak. Streak freeze available]'", "'One day a week without logging'",
  and the hint `eventually` timed out after the tour (line 125: the tour itself did show first). Green: 7/7; plus
  `ui.today.*`, F01/F02/F15/F17/F19/F20/F24, A11ySweep, Occlusion, i18n — 213 tests, 1 failure =
  `T414DrinksTodayTest.F26_E1`, a pre-existing flake (fails 1 of 2 runs on the clean 5890ca0 tree too, and with the hint
  forced off; both drinks are gone after one tap). ktlint + detekt clean.
  Screenshots: new `today_rings_hint_*` (8: he/en × light/dark × 100/200 %); re-recorded `today_lunch_*` (+ themes),
  `today_over_*`, `today_claude_note_*`, `today_selection_*`, `components_rings_*` (the chip now says "12 ימים").
  Checked `today_rings_hint_light_he_100pct` and `_dark_he_200pct` at native size: chip reads "12 ימים" with flame and
  snowflake, unit fully visible; at 100 % the wider chip already sits under the date (FlowRow), at 200 % under the
  calendar icon; "הקש על הטבעות להסבר" on the end side under the rings, one line, nothing clipped.
- T479 — `T479ProgressMoreTest` (8): `F32_G1 F32_U1 a More section - two labelled rows that are buttons, at least 48 dp`,
  `F32_E1 short card labels - the 30-day tile says after a month`, `F32_U1 Hebrew - the More section and the short
  labels`, `F32_E1 at 200 percent the cards stack…`, `F32_E1 at 100 percent the three cards sit side by side`, `F32_E1 A-3
  14 days … 31 days`, `F32_E1 no weigh-ins - the weigh-ins row is hidden, Past fasts stays`, `F32_R1 back from weigh-ins
  after an edit…`. Red on pre-task code: 3 failed — "could not find … 'More' and isHeading", "… 'עוד' …", "… 'Average,
  no daily swings'" (the A-3 core rule, hidden row, role Button on the old TextButtons and the recovery case already held:
  guards). The stacking test was added after the first green screenshot showed 4–5 line wraps at 200 % (F32 E1); red with
  stacking off: "expected to be in strict order but contained: 515.3 followed by 515.3". (A `GetTextLayoutResult`
  line count was tried first and dropped: Robolectric returns a 17 px-wide layout.) Green: progress.* 21/21, i18n 9/9,
  F08 7/7. **T463 selector change (logged):** `T463 at 200 percent text the row is still reachable` now scrolls the list
  with `performScrollToNode(hasText("Past fasts"))` before the click — the stacked cards put the row below the lazily
  composed part, so `performScrollTo` on an uncomposed node failed; the other three T463 tests are unchanged. ktlint +
  detekt clean.
  Screenshots: `progress_*` (8) re-recorded. Checked `progress_light_he_100pct`: cards "ממוצע ללא תנודות" / "91.4 ק״ג",
  "7 ימים", "30 ימים" / "אחרי חודש של שקילות" — each label and value ≤ 2 lines; "עוד" heading, then a card with two rows
  "כל השקילות — לתקן או להסיר" and "צומות קודמים", each with a chevron pointing left (mirrored in RTL) and a divider — they
  read as list buttons. `progress_light_he_200pct` / `_dark_he_200pct`: the three cards stacked full width, every label
  and value on one line, nothing clipped (the "עוד" rows are below the captured viewport at 200 %).
- T477 — `T477EmptyFavoritesTest` (5): `F32_B1 no favorites - one short line, no heading`, `F32_B1 Hebrew - one line, no
  heading`, `F32_M1 favorites present - the heading and the list as before`, `F32_G2 every capture action is still there
  (C-08)`, `F32_B1 no search results keep their heading (A-19)`. Red on pre-task code: 2 failed — "could not find any node
  … 'A meal you mark as a favorite shows up here'" and "… 'ארוחה שתסמן כמועדפת תופיע כאן'" (the other three are guards
  and passed). Green: 5/5; `ui.add.*` 22/22, i18n 9/9. ktlint + detekt clean.
  Screenshots: `add_food_*` re-recorded and the test now runs the full matrix (200 % added: 4 new files). Checked
  `add_food_light_he_100pct`: under the search field one body-small line "ארוחה שתסמן כמועדפת תופיע כאן" with an outline
  star at the start, no "מועדפים" heading; all five capture buttons unchanged. `add_food_dark_he_200pct`: the line wraps to
  two lines, nothing clipped, buttons wrap in the FlowRow as before.
- Part B summary: T475 5890ca0, T478 bf955c6, T479 5096812, T477 (this commit, after 5096812). Final
  `:app:verifyRoborazziDebug` on ShellScreenshotTest (30), ComponentsScreenshotTest (4), ClaudeScreenshotTest (7): green.
  Not run here (by brief): the full suite. Known flake, not from part B: `T414DrinksTodayTest.F26_E1` (fails about 1 in 2
  on the clean tree).
- T482 release 1.4.2: reviews #1–#3 PASS (all fixed), drift PASS, gate fresh core 561 / app 1242 / buildSrc 5 / lint 0 err,
  QA 408/408; beta 1.4.2-beta.106 (10402106), sha256 76e3a164…affe617, smoke OK, `assets/kalil-instructions.txt` present;
  published via `downloads` after the PR merge.

## v1.4.3 (005 Phase 25, brand mark D-65)
- T490/T491 (architect commit f1d2abd): `docs/brand/build_mark.py` re-run here → `ic_launcher_foreground.xml`,
  `ic_launcher_monochrome.xml`, `ic_stat_kalil.xml` byte-identical to the branch (no hand edits). Visual check (rendered from
  the generator at 4×): the 72 dp visible area under circle, squircle and rounded-square masks, mark radius 31.5 inside the
  33 safe circle with ≥ 4.5 dp to the circle mask edge; themed 96/48 px reads as an aperture; status bar 22/24 px on dark
  reads as a six-blade ring with a hole (no fine detail lost); the alpha on slate #3E4C47 is clearly different from green.
- T492: `T492AppLabelTest` (3) — red on main's manifest/gradle/icon (3/3 failed: labelRes app_name ≠ app_name_alpha,
  colour #2F8F6B ≠ #3E4C47, no `appLabel` placeholder / monochrome layer) → green on the branch.
  `scripts/release_smoke.py` now fails unless the merged release manifest's label is `@string/app_name`.

## v1.4.4 hotfix (005 Phase 26, owner 2026-11-30)
- T495 — `T495ReminderSettingsLayoutTest` (2, Hilt, the real `SettingsScreen(section = REMINDERS)`): `T495 Settings
  Reminders - the Notifications card sits below the intensity row and the toggles` and `T495 Hebrew - the התראות card
  sits below the כמה תזכורות row and the toggles`. Red on main 605d667: 2/2 failed — "the „Notifications“ card title sits
  below the intensity row … expected to be at least: 178.0.dp but was: 88.0.dp" (he: same, „התראות“). Green: 2/2.
  Other `Anchor { … }` contents (Backup, Movement, Health, Photo AI, Language, Appearance, Claude) checked: single Column
  roots, dialogs only after them (windows) — no other multi-root. Defence: `SettingsAnchor` is now a Column.
  Screenshot `settings_reminders_place_dark_{en,he}_100pct` (h1400dp so the cards are in frame). Checked the Hebrew PNG
  at native size (1233×4200, two halves): RTL; „תזכורות“, „כמה תזכורות“, the segmented row רגוע / רגיל / הרבה ✓, its
  note, then the switches (שתייה, לפי הקצב שלי, ארוחות, שקילת בוקר with „ב-07:30“), „שעות שקט: 22:30–07:00“, „שנה שעות
  קימה ושינה“, the quiet note — and only then „שהתזכורות יגיעו“ with the „התראות“ and „סוללה“ cards, each with its
  steps and a full-width button; nothing overlaps, nothing clipped. No other golden changed.
- T496 — core `T496WeighInWakeTest` (6): red with the rule stubbed to return the stored time: 3 failed —
  `F31_G3 quiet ends 08-00 …` "expected: Daily(atMin=495) but was: Daily(atMin=450)", `F31_G3 boundary - quiet ends
  exactly 07-30 …` "expected Daily(466) but was Daily(450)", `F31_G3 a late riser …` "expected Daily(675) but was
  Daily(450)" (the three F31_E2 cases are guards and passed). Green 6/6.
  App `T496WeighInWakeAppTest` (4), red on main: `F31_G3 quiet ends 08-00 - the untouched weigh-in alarm is armed for
  08-15 tomorrow` "expected: 1794100500000 but was: null"; `F31_G3 Settings shows the effective 08-15 and no red quiet
  warning …` "ComposeTimeoutException: Condition still not satisfied after 5000 ms"; the two F31_E2 guards passed. Green
  4/4. `F22DaySetupTest.F22_U3` updated (logged): the stored weigh-in stays 07:30 and its effective time is 08:45 (wake
  08:30 + 15) instead of being pinned to 09:00; the moved count and message stay. Untouched-default choice: stored ==
  07:30 (ops/questions.md). `qa_coverage.py --check`: 410/410.
- Gate (fresh, after the gate-fix commit 5f4fb82): step 1 `clean ktlintCheck detekt lint :core:test
  :app:testDebugUnitTest --rerun-tasks` green — core 567/567, app 1252 (1 skipped, 0 failed), lint 0 errors / 64
  warnings, ktlint + detekt clean (the first run caught line length + import order in the new tests; fixed). Step 2
  `-p buildSrc test --rerun-tasks` 5/5. Step 3 `:app:verifyRoborazziDebug :app:assembleDebug`: first run 1 failure under
  load — `F23EditDeleteFlowTest.F23_U1 Hebrew at 200 percent …` ("performScrollTo … could not find any node … the
  unmerged tree contains '1' node"; not in the files this hotfix touches, and green in step 1's full run); alone 5/5
  green; step 3 re-run with `--rerun-tasks` green (1252, 0 failed, every golden matches). `qa_coverage.py --check`
  410/410.
- Review: the Agent tool was not available in this builder session, so no fresh-context reviewer ran; a self-review
  of the diff found no S1–S3 (KDoc `[chose]` → `[chosen]` fixed).
- Release: `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=108 :app:assembleRelease` → `app.kalil.beta` 1.4.4-beta.108 (code
  10404108), label 'Kalil', cert SHA-256 3f247ba3…d11684 (D-43/D-44 key), `assets/kalil-instructions.txt` present,
  `release_smoke.py` OK (18.6 MB). APK sha256 8869065e229527d8654f8b5d1b63c7a9379f7124d524898197ec8665b4363bfe.
  Not published on `downloads` (by brief).

## v1.5.0 (006)
Builder session 2026-11-30, branch `ccr-a6cc6426-ttqle1`, T500 → T510 (T511 release is not this session's). Schema 3
stays frozen (no Migration, no column/table/index; `FROZEN_V3_SHA256` green), backup goldens byte-identical, new keys
device-only. Red = the test run before the code (or against a stub that returns the 1.4.4 behaviour); green = after.

- T500 — bank data + generator. `scripts/food_bank/build_bank.py` now writes English portion names (`UNIT_EN`, a
  he→en unit map: יחידה בינונית → "medium", כוס → "cup", כף → "tbsp", פרוסה → "slice" …), `fiber`, `cold_rank` per
  meal (from the new `picks.csv` column; 12 per meal) and keeps `source_updated` (the app's `sourceDate`, A-18); the
  A-18 tolerance (max(15 %, 20 kcal), 4P+4C+9F+2·fibre, carbs without fibre) is now an error, not a flag; deny-list in
  `data/food-bank/deny.txt`; `data/food-bank/ids.txt` (append-only, `-id` retires) is written by the script. Run
  `--offline` from the cache: 246 foods, 1 note (dates-medjool carbs 75 read as by difference → 68.3; lentils and black
  beans, flagged before, fit once fibre counts 2 kcal/g). Deterministic (a second run changes nothing).
  buildSrc `generateFoodBank` (FoodBank.kt, RFC 4180 parser, JSON asset 82 KB, wired per variant like the Claude
  instructions). `FoodBankTest` (12): red against a stub that returns `[]` and validates nothing — 10 failed, e.g.
  `F34_R1 … macro tolerance` "accepted a bad row: A-18 tolerance", `… a reused or unknown id (A-5)` "accepted a bad row:
  retired", `T500 the real bank is valid …` "expected:<246> but was:<0>", golden "ComparisonFailure"; green 12/12 (the
  first green run caught chocolate-spread at 103.5 g/100 g: density now allows ≤ 105 g for the sources' rounding).
  `:core` `BankCsvTest` (5, BankFood / BankCsv / FoodBankAsset, the real CSV via `kalil.bankCsv`): red = did not compile
  (no `app.kalil.core.food.bank`), green 5/5.
- T501 — `:core` `FoodSearch` / `FoodSearchText` (test-first). `FoodSearchTest` (12): red against the stub (no
  results, identity normalise) — 8 failed, e.g. `F34_G1 …` "top3(...) expected to contain: apple but was: []",
  `F34_G4 … 40 queries …` "expected to be empty but was: [תפ → apple got [], …]", `F34_E1 …` "expected: מלפפונ but
  was: מלפפון"; the 4 guards (`F34_B2`, `F34_E3`, blank query, `F34_E2` timing) passed on the stub. Green 12/12 —
  SC-B1's 40 queries (each names its variant) all in the top 3 on the bank alone. Timing `F34_E2` (A-25: warm-up, median
  of 20 runs, each = build the index of 1,000 library rows + 246 bank foods, then one query): **4.59 ms** (limit 100,
  ×3 with `CI`).
- T502 — `:core` `UsualNow` (test-first). `UsualNowTest` (7): red against the stub (no scores, no picks) — 7/7 failed,
  e.g. `F35_G1 …` "missing (2): oats, coffee … but was: []", `T502 closeness …` "expected: 1.0 but was: 0.0",
  `F35_U1 …` "expected: 6 but was: 0", `F35_E2 …` "NoSuchElementException: Key meal is missing in the map". Green 7/7.
- T503 — promotion + learning. **Regression first:** `T503LearnRegressionTest` (4, only 1.4.4's API), red on 1.4.4
  (27610d2's app code): 3 failed — `F36_B1 promoted apple then a Claude import of 150 g - the per-100 g row is unchanged
  (A-1)` "expected: 52.0 but was: 90.0"; `F36_B1 a learned per-100 g row without a link is not rewritten either (A-1
  basis)` "expected: 52.0 but was: 90.0"; `T503 a plain learned row still learns … and is linked (A-3)` "expected not
  to be: null" (the item's `libraryFoodId`); the OWNER guard passed. Green 4/4: `learn()` only `markUsed`s a row with a
  `basis`, a `bank:` link or OWNER (grams remembered when the row has a weight), keeps `NewItem.nameEn` as an alias,
  and writes the row id back onto its item (log, Review Confirm, Claude Replace). `T503PromotionTest` (9: F36 G1, G2,
  R1, R2, E1, E2, U1, the asset = bank.csv check, the `usualSince`/`lastUnits` queries): red = did not compile (no
  `logBank` / `promote` / `FoodBank`), green 9/9. New: `LibraryWrites.promote` (id `nameUUIDFromBytes("bank:<id>")`,
  revives / unarchives), `LogRequest.promote`, `FoodBank` (lazy, `Dispatchers.IO`), `BankFoods.transient`, DAO
  `@Query`s `usualSince` (items ⋈ entries ⋈ copy source) and `lastUnits` (batch). Wider check: data, backup, claude,
  claudemeal, add and qa.F2* — 461 tests, 0 failed (MigrationTest's `FROZEN_V3_SHA256` included).
- T504 — Add food. `FoodPick { Library | Bank }` (a bank food's amount step runs on its transient definition,
  `BankFoods.transient`; only Log promotes), A-12 order (meal chips → search → usual now → favorites → recents minus
  usual → quick kcal → methods), groups „שלך“ / „בסיסי“ (8 + „עוד בסיסיים (N)“), rows show the usual amount + kcal from
  one batch `lastUnits` query (A-27), ⋮ „אל תציע“ + TalkBack action, snackbar Undo (A-10, `DeviceLocalStore`
  `suggestions.properties`), `UsualNowSource` (items ⋈ entries → `UsualNow`), search through `FoodSearch` with the index
  built on `Dispatchers.Default`, recompute on resume only. Search placeholder „חפש מזון“ / "Search foods".
  `T504AddFoodBankTest` (14): red = did not compile (no `FoodPick`, `testAddFood`, bank rows). First green runs caught
  (1) the test's field matcher (the placeholder goes once he types — found by index now), (2) „פירה“ above „תפוח“ for
  „תפ“: a name now beats an alias at the same level (`FoodSearchTest` `T501 at the same level a name beats an alias`,
  red "expected … less than" → green), (3) the index flow collected the DAO on `Default` and outlived the test's
  database — only the CPU work moves to `Default` now; green 14/14. Tap counts (from the meal header "+", typing not
  counted): **bank food never logged = 3** at 100 % and 200 %; **usual now from Add food = 2** at 100 % and 200 %
  (usual now on screen without scrolling at 200 %). Wider check: qa.*, ui.*, i18n.* — 756 tests, 0 failed.
  Screenshots: `add_food` (8, the new order) re-recorded; new `add_food_usual` and `add_food_search` (8 each). Read at
  native size: `add_food_usual_light_he_100pct` — RTL, chips wrap, „חפש מזון“, „עכשיו בדרך כלל“ with אורז לבן מבושל
  „180 ג׳ · 234 קק״ל“, תפוח „1 יחידה בינונית · 76 קק״ל“, ⋮ and + at the start edge, „מועדפים“ / „אחרונים“, „2 פרוסות ·
  150 קק״ל“, then קלוריות מהירות and the methods; `add_food_search_light_he_200pct` — „שלך“ / „בסיסי“ headings, „עוד
  בסיסיים (3)“, nothing clipped, the long „תפוח אדמה אפוי“ on one line.
- T505 — repeat yesterday. `UsualNowSource.repeatYesterday` (yesterday only, the target slot's counted entries not
  copied today yet) is row 1 of usual now and counts toward the 6; one tap = `FoodRepository.copyOnce` with action
  `usual-repeat:<showingId>:<slot>` (showingId = the sheet's entry id), one Undo. `T505RepeatYesterdayTest` (2): red =
  did not compile (no `repeatYesterday` / `repeat`), green 2/2 — `F35_G4` (both items copied into today's lunch, a
  second tap and a redelivered call add nothing, Undo removes them). Tap count: **repeat yesterday = 2** from the meal
  header. `add_food_usual` re-recorded with the row; read `add_food_usual_dark_he_200pct` at native size: „כמו אתמול“ /
  „3 פריטים · 482 קק״ל“ with ↻ at the start and + at the end, rows below unclipped.
- T506 — usual now on Today. `:core` `TodayRules.usualChips` (test-first): `UsualChipsRuleTest` (3) red against a stub
  returning true — 2 failed (`F35_B1 …` "expected to be false", `F35_B2 SNACK while the craving chip shows …` "expected
  to be false"), green 3/3. Up to 3 chips in the meal footer FlowRow after „כמו אתמול“, only the meal in state NOW,
  today only; the rule is applied as Today draws, the list is computed on resume only (`LifecycleResumeEffect` →
  `refreshUsualChips`). A tap = `quickLog` / `quickLogBank` into that meal with Undo; ⋮ or the TalkBack action
  „אל תציע“ dismisses with a snackbar Undo (`TodayNotice.USUAL_DISMISSED`). `T506UsualChipsTodayTest` (6, TodayRig with
  the real source): red = did not compile (no `usualChips` / `UsualChipsActions`), green 6/6 — **Today chip = 1 tap**
  at 100 % and 200 %, Undo, Sick day and selection mode hide them, no recompute while visible (`F35_I1`), the TalkBack
  action + Undo. Screenshot `today_usual_chips` (8, h1600dp so lunch is in frame); read `…_light_he_100pct` at native
  size: lunch (12:30–14:00) shows „כמו אתמול“ first (RTL start), then „+ אורז לבן מבושל · 234 קק״ל ⋮“, „+ חזה עוף צלוי ·
  248 קק״ל ⋮“, „+ תפוח · 76 קק״ל ⋮“ wrapping onto their own lines; the + header button untouched.
- T507 — My foods + ingredient picker use `FoodSearch`. My foods searches its filtered rows with the same index (a
  defective „קטג“ finds „קוטג׳ 5%“); the ingredient picker lists his non-recipe foods + bank foods and adds a bank food
  by value (its transient definition — nothing promoted); editing a promoted food saves in place through `ownerFood`
  (OWNER, link kept) and its form shows the source (`FoodValuesSource` MOH / USDA / YOURS = „הערכים שלך“); ⋮ / TalkBack
  „הצע שוב“ in My foods for a dismissed food; Settings › מתקדם lists the dismissed foods („לא מוצעים“, shown only when
  not empty). DAO `search` and `LibraryRepository.search` retired (`LibraryRepositoryTest` and `MyFoodsLibraryTest`
  now check the same rules through `FoodSearch` — logged). `T507MyFoodsBankTest` (5: `F36_E3`, `F35_R1`, picker by
  value, My foods search, the Settings list): red = did not compile (no `FoodValuesSource`, `suggestAgain`,
  `DismissedFoodsList`, the `bank` parameter), green 5/5; with ui.library.*, F25, LibraryRepository, MyFoodsLibrary all
  green. Screenshots: `my_foods_form_bank` and `settings_dismissed_foods` (8 each). Read `my_foods_form_bank_light_he_100pct`
  (source line „מקור: מאגר התזונה הלאומי, משרד הבריאות (data.gov.il)“ under the name, RTL, nothing clipped) and
  `settings_dismissed_foods_dark_he_200pct` (first take: the name touched the ↻ icon → 12 dp gap, re-recorded).
- T508 — manual entry learns. **Regression first:** `T508ManualLearnsTest` (3) red on 1.4.4's `ManualEntryViewModel`:
  1 failed — `T508 a manual entry is remembered …` "missing (1): Mom's soup … but was: []"; the guards `F36_M1 manual
  entry with save as favorite - one row, counted once` and `F36_B2 quick calories never create a library food` passed.
  Green 3/3: `learn = !saveAsFavorite` (the item points at its row; Undo tombstones it); quick calories unchanged. Also
  green: ManualEntry*, F04*, F23*, F28*. Edit-sheet corrections stay out of scope (ops/questions.md).
- T509 — source and credit. A bank food's amount step shows „מקור: …“ (USDA or the National Nutrition Database; the
  line shipped with T504's sheet, asserted now in `F34_G1 SC-B3 …`); a promoted food's form shows it too (T507); Settings
  › מתקדם › About gets „נתוני מזון“ with „מאגר התזונה הלאומי, משרד הבריאות (data.gov.il)“ and „USDA FoodData Central“
  (`DataCredits`). `T509CreditsTest` (2, en/he): red = did not compile (no `DataCredits`), green 2/2. Screenshot
  `about_food_data` (8). Reading `about_food_data_dark_he_100pct` at native size caught the closing parenthesis jumping
  to the wrong end („(data.gov.il (“ after an LTR run at the end of an RTL line) → an RLM after it in both Hebrew
  strings; re-recorded and read again: „מאגר התזונה הלאומי, משרד הבריאות (data.gov.il)“ reads right.
- T510 — QA. F35 U2 added to `ops/manual-tests.md` (QA pass 1.5.0); `ops/qa/coverage.md` regenerated: **449/449**,
  `--check` 0 missing. Gate fresh (daemons stopped): step 1 green (core 595/595, app 1303 / 1 skipped / 0 failed, lint 0
  errors / 65 warnings, ktlint + detekt clean) — earlier attempts stopped on ktlint/detekt line lengths and
  suppressions (fixed), on `FoodWriteArchitectureTest` B4 (UsualNowSource and DismissedFoodsViewModel referenced
  `LibraryFoodDao` → now through `LibraryRepository`), and once on `T404DeleteAnyWayTest.F23_U1 F24_U1 …` under load
  (alone 10/10, step re-run green). Step 2 buildSrc 17/17. Step 3 `verifyRoborazziDebug assembleDebug` green (1303,
  every golden matches) — its first run caught `my_foods_list` changed: the new "Search foods" placeholder had leaked
  into My foods through the shared string (a separate `add_food_search_all` now; My foods keeps „חפש במאכלים שלך“) and
  had 2 load failures (`F23_U1 Hebrew at 200 percent`, `T414 F26_U1 Hebrew`: alone green, the re-run green). Also fixed
  before the gate: a mechanical edit in T506 had replaced Today's water `roundToIntSafe()` (NaN guard) — restored.
  Report: `ops/qa/report-v1.5.0.md`.
- T511 review fixes (independent review + drift report D6-02/D6-03, 2026-11-30). Each fix test-first (red on the code
  before it, then green):
  - S2-1 name-dedupe: `FoodSearch.owned` — a `bank:<id>` row hides only that id; an unlinked row hides a bank food only
    by its own exact name (`FoodSearchText.exact`, no ו/י drop); UsualNowSource uses the same rule. `FoodSearchTest`
    `T511 a promoted row hides only its own bank food …` (halva/challah, dill/fennel, bulgarian-24/feta,
    almonds-roasted/almonds, popcorn-oil/popcorn) and `T511 an unlinked row hides … only by its own exact name …`: red →
    green; app side `T511ReviewFixesTest` finding 1 (×2).
  - S2-2 dismissal: UsualNowSource treats the bank id and `BankFoods.promotedId` as one food, both ways; My foods'
    „הצע שוב“ shows for and clears both keys (`MyFoods.dismissKeys`, D6-03). `T511ReviewFixesTest` finding 2 (×2) and
    `T511 D6-03 …`: red → green.
  - S3-3 Add food's dismiss Undo uses `showUndo` (6 s). `T504 … T511 finding 3 …`: red (gone after 4 s) → green.
  - S3-4 the usual chip: assist-chip look with `combinedClickable` (long-press + labelled TalkBack action) and a
    labelled ⋮ IconButton (48 dp touch target) beside it, nothing clickable inside the chip. `T506 … T511 finding 4 …`:
    red → green; golden `today_usual_chips` re-recorded (see the gate below).
  - S3-5 My foods builds its index once per library emission, searches on Default (refactor; T507/My foods tests green).
  - S3-6 ingredient picker: one index per library change, the screen's language via `setHebrew`. `T511AddFoodFixesTest`
    finding 6: red (English name under a Hebrew screen) → green.
  - S3-7 one usual-now Job, cancelled before a relaunch; a cancelled run writes nothing. finding 7: red → green.
  - S3-8 `promote` rebuilds a tombstone from `BankFoods.transient` keeping its id. finding 8: red (90 kcal, OWNER) → green.
  - S3-9 `learn`/`forget` also match a row's non-`bank:` aliases. finding 9: red (second row) → green.
  - S3-10 not padded (architect): A-28 in tasks.md, a note under FR-B01, buildSrc enforces 1–5 portions.
    `FoodBankTest` `T511 … more than five portions (A-28)`: red → green.
  - S3-11 Add food's amount step shows the source of an already-promoted food („הערכים שלך“ once edited; shared
    `valuesSource`). finding 11: red → green.
  - S3-12 `BankCsv` strips U+FEFF. `BankCsvTest` `T511 a byte-order mark …`: red → green.
  - S3-13 `repeatYesterday` reuses `yesterdayMealIds` (via `FoodRepository.yesterdayMeal`); T505 tests green (no
    behaviour change, so no new red test).
  - D6-02 `ReviewItem`/`SavedItem` carry `nameEn` (default null; saved form backwards compatible) into `NewItem.nameEn`.
    `T511ClaudeNameEnTest` (2): red → green. S4: `hub_advanced_sub` (en + he) lists Not suggested / Food data.
  - Gate (daemons stopped, `--max-workers=2`, Xmx4g): step 1 green — core 598/598, app 1317 / 1 skipped / 0 failed,
    lint 0 errors / 66 warnings (none in changed files), ktlint + detekt clean; earlier attempts stopped on ktlint/detekt
    line lengths and `picks` LongMethod (fixed), then on load flakes `T473 F33_G1 …` and `F23_U1 F24_U1 T404 …` (each alone
    green, the step re-run green). Step 2 buildSrc 18/18. Step 3: the first verify failed only on `todayUsualChips`
    (intended, finding 4) → recorded that test only; Hebrew PNG read at native size: RTL, ⋮ at each chip's end, nothing
    clipped → verify + assembleDebug green (1317). `qa_coverage.py --check`: 449/449, 0 missing.

### T511 release (2026-11-30)
- Owner approved the bank (Q-3). EGM drift report `docs/reviews/2026-11-30_006_DRIFT_REPORT.md`: D6-01 closed by the
  approval, D6-02…D6-05 fixed in code (with the review fixes), doc S4s fixed (README, design-system §M, stack, CHANGELOG,
  CLAUDE.md).
- Release: `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=109 :app:assembleRelease` → `app.kalil.beta` 1.5.0-beta.109
  (code 10500109), cert SHA-256 3f247ba3…, release smoke OK (18.7 MB, 95/95 serializers, 11 components, 5 workers,
  label @string/app_name), `assets/food-bank.json` 82,055 B, sha256 814a3afe89e6705a1db8464efdf7119ff3410d83154d2b8f65d7f59fc370f962.
  Installs over 1.4.4 (higher code, same key, no schema change). Next run number 110.

## v1.6.0 (007)

Builder run 2026-11-30, branch `ccr-a6cc6426-ttqle1`, tasks T520 → T531 in A-21 order (T532 is the architect's).
Regression-first: each behaviour fix below names its test, the red line on the 1.5.0 code and the green run.

### T520 one save writer; O-3 fix
- `:core` `NameKey` (A-10 compare, A-32 " (n)"): `NameKeyTest` written first (red = no such class), then green (5).
- `LibraryWrites.saveOwner` + `clash` + `updatable` (A-1, A-9) replace `favorite()`; `LibraryRepository.saveAsFavorite`
  and `mealNamed` are gone. Manual entry saves through `LogRequest.save` inside the log's transaction (A-8: the delta
  joins the Undo; a retry of the same entry id is `AlreadySaved` and never saves twice; the BUG-022 favorites guard is
  removed). Selection asks before a taken name (A-9). Shared `SaveClashDialog` (P9 exception, A-29).
- **O-3 regression** `F38SaveToMyFoodsTest` › `F38_B1 O-3 regression - a manual save named like a promoted bank food
  never rewrites that row`
  - red (527c3b9, 1.5.0 code): `expected: …kcalPerServing=52.0 … basis=per100g … origin=LEARNED … but was:
    …kcalPerServing=300.0 … favorite=true, basis=perServing … origin=OWNER`
  - green after T520 (the dialog offers only „שמור כחדש“; the bank row is byte-equal; the new row is „תפוח (2)“).
- New tests (all green): F38_B2 ×2 (LEARNED, product; A-1 per-100 g with portions, recipe, barcode), F38_G1, F38_G2,
  F38_M1 ×2, F38_E1, F38_E2, F38_I1, F38_R1 ×2, `T520 … saves nothing`. Updated on purpose (A-9 / FR-M13): the
  same-name meal is no longer updated silently (`MyFoodsLibraryTest`), a save no longer stars (`T508`, F28_I1,
  `ManualEntryViewModelTest`); tests that only needed "a favorite" use the `starredFrom` fixture.

### T521 MealPicker
- `:core` `MealPreselect` (A-11, A-26) test-first: `MealPreselectTest` red (no such object) → green (5).
- `ui/components/MealPicker` (4 chips in the 1.5.0 time order, „אחר“ only when it is the meal) + `MealPickerCompact`
  („לארוחת X ▾“ → the picker in a small sheet). `SlotChips` and `slot_auto` („לפי השעה“) are gone; Add food, manual
  entry, barcode, the amount step (compact), MyFoodEdit, the edit sheet (keeps „אחר“, L14) and the review use it.
  `FoodRepository.preselect` resolves the "+" meal, else the clock's window, else „אחר“ (off-schedule or an earlier day).
- Tests: `F39MealPickerTest` (5): E1 13:00 → lunch, the dinner "+" → dinner, 15:30 → „אחר“, a back-filled FAB day →
  „אחר“, the compact form changes the meal; E2 Hebrew 200 % at 320 dp → ≤ 2 rows, nothing clipped. F15 U2 now runs on
  `MealPicker`. Behaviour change (no red test, it is new): F39 E1's 16:30 is inside the default snack window, so the test
  uses 15:30 (logged in questions).

### T522 ItemEditor + name autocomplete
- `:core` `FoodSearch.suggest` (≤ 5, his first, from 2 letters) test-first: `FoodSuggestTest` red (no `suggest`) →
  green (3). App `FoodSuggest` (one index per library emission, built and queried off the main thread, last units per
  006 A-27), `ItemPick` (fill / rescale, A-7), `ui/components/ItemEditor` (name + suggestions + source line + amount slot
  + kcal/grams/P/C/F). Manual entry items and recipe parts use it; MyFoodEdit's separate ingredient search is gone — the
  part's name field is the picker (A-17).
- `NewItem.picked` / `NewItem.learn`, `LogRequest.promote` is a list of `Promotion(bank, hebrew, qty, grams)` (A-6):
  picked items are never learned and count one `markUsed` with their amount; picked bank foods are promoted.
- Tests (green): `F37ManualSearchTest` G1 (typed one letter at a time; ת → nothing, תפ → his apple first; pick → 1
  medium · 76 kcal, MOH source; Log links the row, use count 2), M1 (kcal 90 on the entry, the LEARNED row keeps its
  values), M2, A-6 rename/niqqud, E2 (two bank foods → two promoted rows, use 1 each; again → use 2, no duplicate), A-7
  (portion ×2 = 152.9 kcal / 294 g; 100 g = 52; typed 60 then 200 g = 120), I1 (process death keeps name + link);
  `F40RecipePartEditorTest` E1. Full app suite green except the known load flake `T404 F23_U1 F24_U1` (alone: green).
- T521 and T522 are one commit: they rewrite the same files (manual entry, MyFoodEdit, FoodRepository) and could not
  be split without interactive staging.

### T526 Claude split row
- `:core` `PasteHint` (FR-M17, A-22) test-first: `PasteHintTest` red (no such object) → green (6): 10 min + text clip
  copied after the open → on; 40 min → off; clip before the open, no clip, not text, sensitive → off; Snap, handoff and
  "copy instructions" open Claude, an import doesn't; the newest open counts.
- App: `ClipSource` seam (`primaryClipDescription` only — no way to read the clip), `PasteHighlight` (Snap-loop events,
  no new key), `ClaudeFoodViewModel.pasteHighlighted/refreshPasteHint`, `LocalPasteHint`; `ClaudeSplitRow` /
  `PasteTrailing`; `CaptureAction.trailing/accent` (A-27). The "+" sheet has 8 rows (Snap | Paste on one), Add food's
  two pills are one split row; both recompute the highlight when shown with the window focused.
- Tests (green): `F39ClaudeSplitRowTest` G2 (fake clock + clip description: on / off / copied-before; description
  reads 3, clip reads 0), I1 (a new process on the same store still highlights), G1 (8 rows, no second Paste row, Paste
  routes to PASTE), accent tag, U1 (he RTL: Snap at start, two labelled buttons, ≥ 48 dp). Updated for the split row
  (text „הדבק“, TalkBack „הדבק מ-Claude“): F20 F05_G1 (same row, Snap first), F20 U8, T460b, F16_G1, T477 F32_G2.

### T523 Manual entry
- kcal alone is valid (FR-M09, A-5): an unnamed kcal-only item is logged as the localized „קלוריות מהירות“ with Add
  food's quick shape (MANUAL, no grams, macros 0) and `learn = false`; a name with no kcal is refused with the kcal field
  marked (A-25); saving to My foods needs a name. „גם לשמור לאוכל שלי“ is a checkbox row, off by default (FR-M14).
  `ManualEntryDest` carries `name` / `kcal` / `barcode` (FR-M05, A-14, A-2); the Claude problem screen's „הזנה ידנית“
  passes the meal (the review's, else the hint he chose — peeked, not taken) and the day (FR-M06, A-23).
- Tests (green): `F37ManualSearchTest` B2 (name only → kcal marked, nothing written; kcal only → „קלוריות מהירות“, 350,
  no grams, macros 0), A-5 (no library row after an unnamed kcal-only log; a named one is learned), A-5 save needs a
  name, FR-M05/A-14 prefill; `F37ClaudeManualRouteTest` (problem screen → DINNER + 2026-11-05, nothing written; a
  review on screen → its meal). Clash both ways: F38 (T520). Updated for FR-M09 on purpose: `ReauditFixesTest` F04_B5
  and `F04LoggingFlowTest` F04_B3 (an unnamed item with grams still needs a name).
- Fixed on the way: the clash answer could be dropped while the first save was still marked "saving" (F38_R1 flaked
  once, 10 s timeout) — the clash branch now clears `saving` before asking. F23_U1 (Hebrew 200 %) failed once under
  load, green alone.

### T524 Add food
- `:core` `QuickQuery` (FR-M07, A-4, A-14) test-first: `QuickQueryTest` red (no such object) → green (4): 1–2500 ASCII
  digits with an optional calories unit; 0 / 2501 / 99999 / -5 / 3.5.1 / 3.5 / "350g" / "350 גרם" / Arabic-Indic → none.
- Add food: the quick-calories field and its Add are gone (FR-M08); a number query shows „רשום N קק״ל“ · „קלוריות
  מהירות“ first; every non-empty query ends with „לא מצאת? הוסף „q“ ידנית“ (a number: „לא מצאת? הזנה ידנית“ with the
  kcal, A-14) → manual entry with the meal; placeholder „חפש מזון או הקלד קלוריות“ + a one-time hint (A-31,
  `DeviceLocalStore.takeAddFoodHint`, device-only); before typing: „עכשיו בדרך כלל“ then „שלך“ (★ first by use, then
  recents, ≤ 10, none from usual now; FR-M20); while typing: „הכל · שלך · ארוחות ומתכונים · בסיסי“ (A-13, saved with
  the query); methods: Claude split row, barcode, „הזנה ידנית“, „האוכל שלי“.
- Tap budgets (`F37AddFoodBudgetTest`, counted like T407RelogTest, typing not counted) — all met at en/he × 100/200 %:
  quick calories **2**; not found → manual form open with the name **2**; recipe from Add food **2** (with the filter
  **3**); manual item from a known food **4**, values filled (Bread, his usual 60 g = 150 kcal).
- Other tests (green): `F39AddFoodListsTest` G3 (★ first, nothing twice), G4 (meals+recipes only; basics bank-only,
  uncapped; Yours his only), A-13 filter survives process death, F37 U1 (hint once per install), F37 B1/E1 in the view
  model. Migrated on purpose (the field is gone, SC-M1: its job is the number query): `T407RelogTest` F24_U1 (now
  F24_U1 F37_G2, 2 taps) and V2-01 (the search survives), `T407QuickKcalLagTest` (the search field keeps fast typing),
  `T508` F36_B2, `T477` (one „שלך“ list), T504/T477/F16 "Manual entry" label.
- `FoodSuggest`'s index is lazy (built on the first suggestion) and ends quietly if the database closes — a later test
  saw an uncaught "connection pool has been closed" from a view model that outlived its test. Known flake `T404 F23_U1`
  once more (green alone).

### T525 Save a quick entry
- `UndoEvent.Logged.quickKcal` (A-16, in memory) marks Add food's quick row; Today shows `QuickSnackbar` — „בטל“ and
  „שמור לאוכל שלי“ (TextButtons ≥ 48 dp, `showQuickUndo` = `showUndo`'s 6 s / TalkBack-indefinite rules); every other
  Undo keeps the one-action bar. Save asks a name (`QuickSaveDialog`, one field) → `TodaySaves.quick` → the one writer
  (a taken name asks first) → „נשמר לאוכל שלי · בטל“ with its own Undo (`revertSave`). The entry is not changed (A-34).
  `TodaySaves` holds the selection save too (TodayViewModel hit detekt's LargeClass).
- Tests (green): `F37QuickSaveTest` R1 (marker 350; OWNER kcal-only „עוגה בעבודה“, not starred; the entry stays an
  unlinked „Quick calories“; Undo of the log keeps the food; its own Undo tombstones it), the two-action snackbar
  (Save = its own choice), every other Undo one action. `ClaudeMealViewModelTest` F05_G2 failed once in the full run
  ("UnconfinedTestCoroutineDispatcher.dispatch") and is green alone.

### T527 One suggestion source
- `:core` `SuggestRules` (craving: usual-now snacks that fit by their usual-amount kcal, else ★ that fit smallest
  first, ≤ 3; notification: usual top, else the favorite) — `SuggestRulesTest` red (no such object) → green (4).
- App: `UsualNowSource.mine(slot)` (his rows only, not archived, not dismissed); `TodayViewModel.plannedSnacks` and
  `ReminderScheduler.meal` use it; the snack sheet shows each one's usual-amount kcal (`plannedKcal`).
- **Regression** `F39CravingUsualTest` › `F39_M1 the usual snack (a 2000 kcal pot, 300 kcal share) is offered, not the
  starred bar` — red (1.5.0 code): `expected: Lentil soup but was : Chocolate bar` → green. (Its fallback twin `F39_M1 no
  usual snack - the starred foods that fit` is green before and after.)
- **Regression** `F39NotificationUsualTest` › `F39_M2 his usual lunch food is the one-tap log, not his starred favorite`
  — red (1.5.0 code): `expected to contain: Log ⁨Toast⁩ but was : [Log same as yesterday, Log ⁨Greek salad⁩, Later]` →
  green; `F39_M2 … cold start offers no bank food` green (no "Log X" on a fresh install; the favorite once starred).
- Full app suite green (1382, 1 skipped); ktlint + detekt clean.

### T528 Barcode
- FOUND (FR-M24, A-19): a source line „מקור: ברקוד“ (his product) / „מקור: Open Food Facts“; his product opens at its
  last grams and logs as that row (`logAmount(row.id)`, never saved again); the label values stay read-only. NOT_FOUND
  (FR-M25, A-2): „צור מהתווית“, „הזנה ידנית“ (carries the barcode: manual entry starts with „גם לשמור לאוכל שלי“ on,
  grams required, saved per 100 g from the item through the one writer; a clash never offers update), „צלם את התווית
  ב-Claude“ (meal + day only, subtitle „הברקוד לא יישמר — לשמירה עם ברקוד: צור מהתווית“), and „סרוק שוב“. OFFLINE (A-3):
  the message (reworded to name the form below), „נסה שוב“, the three ways, then the 1.5.0 form.
- Tests (green): `F40BarcodeTest` G1 (OFF fixture via an OkHttp interceptor — MockWebServer hung in this sandbox; source
  line; 50 g serving = 47.5 kcal), G2 (his row, 120 g remembered, values untouched, use + 1, no second row), B1 (three
  ways; Claude carries nothing; manual: save on, no grams → GRAMS marked and nothing written; 30 g → per-100 g row 400
  kcal with the barcode; a rescan finds it, 45 g = 180 kcal), B2 (offline: message, Retry, three ways, the form; the form
  still saves with the barcode). `BarcodeMissTest` unchanged and green.
- The shared amount-step composable was not swapped in: the barcode's amount block (serving chip, 100 g, grams, meal,
  Log) already is that step for a per-100 g food, and A-19 keeps `BarcodeViewModel.log` — logged in questions.

### T529 Review and edit sheet use ItemEditor
- Claude review: `ItemEditDialog` is now the shared `ItemEditor` (name suggestions via `FoodSuggest`); a pick swaps the
  item with his food's (or a bank food's) values for Claude's grams (`ItemPick.swapItem`), „החזר את הערכים של Claude“
  undoes it in the editor (before or after saving the dialog). `ReviewItem.bankId/orig`, `SavedItem` bank id + Claude's
  values (old saved forms decode with defaults) → the swap and its Undo survive process death. Confirm: a swapped item
  links his row (or the promoted bank id, `Promotion` on the log), is `picked` → one use, never learned (A-6, A-18);
  the legacy `confirmProposal` applies the same filter. Nothing is written before Confirm.
- Edit sheet: the values fields are the shared `ItemEditor`; a pick swaps the item for the current amount — his food sets
  `libraryFoodId`, a bank food is copied by value (no link, no library write); „בטל את ההחלפה“ (`EditSwap`, saved state).
- Tests (green): `F40ReviewSwapTest` M1 (swap → 247.5 kcal for 150 g, link; Undo → Claude's 300; nothing before
  Confirm; Confirm saves the swap; his row unchanged with use 1; the unswapped rice is learned as before), R1 (process
  death keeps the swap and Claude's values; Undo still works), A-18 bank swap (promoted, use 1, 78 kcal for 150 g);
  `F40EditSwapTest` M2 (link, 247.5, Undo, swap survives process death, the row byte-equal after save), A-18 bank swap
  by value (no library row). Full app suite green; ktlint + detekt clean (unused `ValuesFields`/`Number` removed).

### T530 Names
- FR-M28 applied (he + en): „הוספת מזון“ / "Add food" (the "+" row, was „מהאחרונים / חיפוש“), „הזנה ידנית“ / "Manual
  entry" (title and pill; „ידני“ and „הוספה ידנית“ gone), „מזון/מזונות“ for „מאכל/מאכלים“, „בא לי לנשנש“ / "I want a
  snack" (chip, sheet, "+" row), „כמו אתמול“ read as „רשום כמו אתמול“ by TalkBack (Today chip, Add food row), manual
  entry's button „רשום“ / "Log", selection „שמור לאוכל שלי“. What's new → 1.6.0 with 4 items (one manual entry that
  searches, quick calories in the search, one way to save, one Claude row / one meal picker).
- **Rule test** `CopyLintTest` › `F40_U1 FR-M28 Hebrew - none of the banned name variants` — red against the 1.5.0
  strings (adf7608/fdbbbf1 tree: 5 hits — capture_favorite „מהאחרונים / חיפוש“, method_manual „ידני“, manual_title „הוספה
  ידנית“, snack_title „בא לך לנשנש?“, craving_chip „מתחשק לך לנשנש?“) → green; `F40_U1 … the one names are there in both
  languages` green. `TodayRound2FixesTest` FT2-07 now asserts the four 1.6.0 items ("Manual entry searches" first).
  Tests that looked for the old labels were moved to the new ones (LoggingFlow, T405, F09, F16, F23, F25, F39, T473).
- design-system §M: P11 (D-68), the save-clash confirm under P9 (A-29), the 007 tap budgets and names; gaps.md G → FR
  map (A-30).

### T531 QA F37–F40 and the gate
- Added the last cases: `F38_U1` (★ = pin, notification fallback), `F39_B1` (non-Kalil paste), `F39_R1` (meal changed,
  Undo leaves nothing), `F40_I1` (the review editor's fields survive a rotation — `ItemEditFields` split from the
  dialog: an AlertDialog with a text field never idles in Robolectric); F40 U2 [D] in `ops/manual-tests.md`.
  `qa_coverage.py --check` 494/494, 0 missing. `## Function table` in spec.md (A-20, 39 rows). Report:
  `ops/qa/report-v1.6.0.md`.
- Gate: step 1 green on the re-run (core 625, app 1397/1 skipped/0 failed, lint 0 errors/72 warnings, ktlint + detekt
  clean; first run one `T414 F26_U1` load flake); step 2 buildSrc 18/18; step 3 verify + assembleDebug green after
  re-recording 88 goldens of intentionally changed screens (Hebrew PNGs read: RTL, nothing clipped) and fixing the
  `F39MealPickerTest` teardown race (load flakes `T473 F33_G1`, `T404` green alone, then the whole step green).

### Review round (2026-11-30, after T532's drift report)
A fresh code review (R1–R13) and the EGM drift report's code items (D7-01…D7-13), fixed test-first: every regression
test was red first (a behaviour failure, or a compile failure where the API had to change, e.g. R4 / R5), then green.
- R1 a picked item saved again doesn't ask and doesn't write; a scaled pick never gets „עדכן אותו“ (F38_B3).
  R7 `LogOutcome.SaveRefused`: a save that can't happen rolls back the log, with a kind line, the form kept (F38_B4).
  R13 a bank food is read from the bank, not by waiting for the suggestion index; any failure ends the log (F37_R2).
- R2 an archived product he scans and logs is restored in the log's transaction (F40_B3).
- R3 a review swap's Undo restores the whole item, saved state too (F40_R2). R4 the pick survives rotation, with the
  bank's own source line from `FoodSuggest.sourceOf` (F40_I2).
- R5 / D7-01 / D7-02: restore with a taken name asks „שחזר בכל זאת“ (comes back as " (n)") and My foods „חדש“ asks
  „שמור כחדש / ביטול“ (F38_E3, F38_M2).
- R6 / D7-08: displayed names are `isolate()`d (F38_U2); goldens `add_food_search_*_en` re-recorded (a subpixel
  shift of the not-found row only).
- R8 an edit-sheet swap takes the new food's grams (F40_M3); R11 stale suggestions are dropped (F40_M4).
- R9 „אחר“ stays once shown (F39_E3). R10 real `AndroidClipSource` test with a counting ClipboardManager shadow
  (F39_G2) and the selection save through `TodayViewModel` and its dialog (F38_G2). R12 the quick-save Undo offer is
  view-model state and survives a rotation (F37_I2); process death is logged in `ops/questions.md`.
- D7-03 architecture test for the one library writer; D7-04 `QuickQuery.isNumber` (F37_B3); D7-06 the notification
  calls `SuggestRules.notification`; D7-07 KDoc; D7-13 barcode budget ×4. Rulings D7-05, D7-08…D7-12 are in spec.md ›
  Clarifications › 2026-11-30 (post-build review). D7-05: the review's „הזנה ידנית“ is reachable, so
  `manualTarget`'s review branch stays.
- Gate: step 1 green on the 3rd run (core 626, app 1424/1 skipped/0 failed, lint 0 errors/72 warnings, ktlint +
  detekt clean; the earlier runs failed on ktlint/detekt/KLog and on an F37_R2 state race, both fixed). Step 2 buildSrc
  18/18. Step 3 verify + assembleDebug green after re-recording `add_food_search` (en ×4); one load flake on the first
  run, `EditRound3FixesTest FT3-01`, was green alone. `qa_coverage.py --check` 508/508.

### T532 Release (2026-11-30)
- Version 1.6.0; CHANGELOG [1.6.0], README download row and status, `ops/local-release.md`, CLAUDE.md state.
- Local release build `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=110`: `app.kalil.beta` 1.6.0-beta.110, versionCode 10600110,
  cert SHA-256 3f247ba3…11684 (fixed key), `release_smoke.py` OK (18.8 MB), `assets/food-bank.json` present,
  sha256 45d020b23b94129472cc8c71ac1bd432a8da5ad1ba09fbf571201aa67430630e. Published on `downloads`; no Actions run
  (`[skip ci]`, D-50). Owner: F40 U2 (a real day on the phone).

## v1.7.0 (008)
Builder run 2026-12-02 on `ccr-a6cc6426-ttqle1` (STEP 0 Goldfish done: `docs/reviews/2026-12-02_008-goldfish.md`;
Amendments A-1…A-14 bind). Red = the test written first failing (a compile failure where the API is new, else the
assertion named); green = the same test passing after the change.

### T540 `:core` day model
- New `core/day/DayState.kt`: `DayStateKind`, `DayKind`, `SkippedSlots` codec, `DayState.of(row, entries, windows,
  nowMin, snackDays)` (A-4 effective skips, FASTED-with-food → no state, PENDING/FAILED/PROPOSED-with-photo pending,
  A-14 `photoMissing`, NC-3 snack rule), `LoggedDay.isLogged` (FR-E60).
- Red: `DayStateTest` did not compile (no `app.kalil.core.day`). Green: `DayStateTest` 10/10 (`F45_G2` v3 row,
  `F41_E3` NC-3, `F41_E4` window not started, `F44_M1` logged rule, A-4, A-14, codec).

### T541a Schema 4 (skill kalil-migration)
- `DayStatusEntity` + `state: DayStateKind?`, `@ColumnInfo(defaultValue = "") skippedSlots`; `VERSION = 4`;
  `MIGRATION_3_4` over `V4_COLUMNS` (ADD COLUMN only, no index, no rewrite); `ALL_MIGRATIONS`; exported `4.json`
  (G8-26 checked: `skippedSlots` `defaultValue` reads `''`; `3.json` untouched). `FoodSource.ESTIMATE`,
  `ReminderType.CLOSE_DAY` appended last; the exhaustive `when`s got explicit CLOSE_DAY branches (`decode` like
  WEIGH_IN with default `Daily(21:00)`, `channelIdOf` → meals, A-9; `TYPES` unchanged until T549).
- Red: `MigrationTest › F45_E1 v3 to v4 …` did not compile (no `MIGRATION_3_4`). Green: `MigrationTest` 7/7
  (`F45_E1`: v3 food entries PENDING/FAILED-with-photo/tombstone/Claude ref, items, day_status true/false/deleted,
  reminder rows → every value equal, `state = null`, `skippedSlots = ''`, Room opens = identity hash validated;
  `v3_schemaIsFrozen` = `FROZEN_V3_SHA256` green; chain test sees 1..4). `OldBackupRoundTripTest` now expects
  `schemaVersion = KalilDatabase.VERSION` (was the literal 3). data + backup suites 294 green.

### T541b Backup format 3
- `FormatConverters.CURRENT = 3`, `v2ToV3` fills `dayStatuses[].state: null`, `skippedSlots: ""` (record values win;
  `v1ToV2` and `v2ToV3` share one `fill`). `EnumTolerance`: an unknown `DayStateKind` → JSON `null` (A-10, a new
  nullable-enum rule), a row with an unknown `ReminderType` is dropped (FR-E44). Fixture `backup-v3.json` generated by
  `BackupFixtureTest › write current fixture` from `BackupSeed.seed` + new `seedV3` (ESTIMATE entry, PENDING photo
  with a `photo-` ref, PARTIAL day with skips, FASTED day, CLOSE_DAY row); v1/v2 fixtures untouched.
  `contracts/backup-format.md` → v3 (format row, field docs, the two enum exceptions, tests).
- Red (EnumTolerance change stashed): `F45BackupFormat3Test › F45_B3 … unknown reminder type row is dropped` (was
  `[WATER, CLOSE_DAY, WATER]`) and `F45_B3 A-10 …` (state was COMPLETE). Green: `F45BackupFormat3Test` 6/6 (`F45_G3`
  ×2 v1/v2/v3 restore + v2→v3 defaults, `F45_B3` ×2 newer format 4 / schema 5 refused, `F45_M1` merge on
  `logicalDay` both ways, `F45_R1` Replace + Merge round trips and a byte-identical re-export). `BackupRoundTripTest`
  expects format "3". data + backup suites green.

### T541c Writers and readers
- `DayStatusWrites` (in `BodyRepositories.kt`): the one `day_status` writer shared by `DayStatusRepository`
  (`setState/skip/unskip/reopen/restore`, 1.6's `setComplete` mapped to COMPLETE / no state) and `FoodRepository`.
  `markedComplete` ⇔ COMPLETE/FASTED on every write; a v3 row (`markedComplete`, no state) is COMPLETE before a change;
  Undo of a day's first write resets the row (G8-29), never a tombstone. `FoodRepository.insert` calls
  `clearFor(day, slot)` in the log transaction (skip + FASTED, A-4) and the Undo (`SideEffects.dayBefore`) restores it.
- `observeDayTotals` unions every live `day_status` row with a state, a skip or the 1.6 mark, and returns `state`,
  `skippedSlots` and the pending-photo count (`DayTotals.state/skipped/pendingPhotos`). `DataRepoExporter` day file:
  `state`, `skippedMeals`, `photosAwaitingDetails` via `DayState.of`; `contracts/data-repo-layout.md` documents them
  and `source = ESTIMATE` (A-12).
- Red: `F45DayStatusDataTest` did not compile (no `setState/skip/unskip/reopen/restore`, no `DayTotals.state`).
  Green: 7/7 — `F45_G1` ×2 (sync, stamps, reset-not-tombstone, a 1.6 row), `F41_E5` (skip cleared, Undo brings it
  back), A-4 FASTED cleared + restored, `F45_I1` (a rolled-back log leaves the row byte-equal), `F45_M2` (the query),
  `F45_E3` (export). day + data + backup + sync suites green.

### T542 Target maths
- `DayIntake(state, pendingPhotos)`; `AdaptiveTdee.isComplete` in the FR-E42 order (pending → no; PARTIAL → no;
  FASTED → yes at its kcal; COMPLETE or a ≤ 1.6 mark → yes; else the 1.6 heuristic); `DayTarget.isComplete` takes the
  state and pending count; `DayHistory.mark` → `DayMark.FASTED` (hollow dot, TalkBack „צום — לא אכלת“), PARTIAL and
  skip-only days LOGGED (FR-E60), a FASTED row with food reads as no state (A-4). `WeeklyTarget.intake` reads each day
  through `DayState` (`app/day/DayReadings.kt` maps rows and entries) and keeps FASTED/COMPLETE days with no entries at
  0 kcal; the day file's `complete` uses the same rule.
- Red: `AdaptiveTdeeTest › F45_B1 regression - a PARTIAL day …`, `F45_B2`, `F45_G2`, `SC-E4 …` and
  `DayHistoryTest › F45_M2` did not compile (no `state`/`pendingPhotos`/`DayMark.FASTED`); `F45_B1`'s first assert
  shows the 1.6 reading (complete). Green: core 100 %; `WeeklyTargetTest › F45_G2 SC-E4 …` (completeDays 10,
  observed 1882 = FASTED 0 + 16 × 2000 over 17) green with target/day/sync/diary suites.

### T543 Pending photos survive
- Retired the PENDING sweep: `RecognitionRetired.run` only cancels ≤ 1.2 work and removes the Google key (the
  unused `FoodRepository` param dropped); `RestoreService.sweepAiStatus` removed; `AiStatusTransitions.sweep` removed
  with its doc rewritten (D-75, G8-15 snapshot Undo). `BackupService.removeOldPhotos` skips photos of live
  PENDING/FAILED/PROPOSED entries (`FoodEntryDao.waitingPhotos`, FR-E23).
- Review: `ReviewPhase.NEEDS_DETAILS` for PENDING and FAILED (photo, „שלח ל-Claude“, a `sizes` slot filled in T548,
  „הזנה ידנית“, delete with Undo) — the WAITING spinner and its strings are gone; A-14 placeholder
  (`ui/closeday/PhotoMissing`, „התמונה לא נמצאה“) when the file is missing. One badge `EntryBadge.PENDING` =
  „ממתין לפרטים“ / "Needs details" for PENDING and FAILED (`MANUAL` and `badge_manual` removed).
- Red (regressions, run before the change): `RecognitionRetiredTest › F42_R1 …` (was FAILED), `RestoreServiceTest ›
  F42_R2 …` (was FAILED), `BackupServiceTest › F42_E2 …` (the pending photo was deleted). Green: those three,
  `F42PendingReviewTest` (`F42_G3`, A-14, `F42_U1` en/he), `ReviewProposalViewModelTest › F42_U1 008 …`, updated
  `F16_B1`, `LoggingFlowTest F05_R1` (badge text), core 100 % — 704 tests in the run, 0 failed.
- Note: the T542 app run had hidden a resource-compile failure (an unescaped apostrophe in the new FASTED TalkBack
  string); fixed here and the T542 tests re-run green (`WeeklyTargetTest › F45_G2` needed the seed's Sick period
  cleared). The runner now fails loudly.

### T544 — `RoughSize` (FR-E30, FR-E34)
- `core/day/RoughSize.kt`: `RoughSize.sizes(slot, day, history: List<SizeSample>, targetKcal, paused)` → `SizeChip`s;
  p25/p50/p75 (linear between closest ranks) over the 28 days before, n ≥ 5, else the target split (B .25 L .35 D .30
  S/O .10; light .7, big 1.4). Rounded to 10, ≥ 10 % steps from regular outward (floor/ceil to 10), clamp 50…2500
  (`NutritionValidator.MAX_KCAL_PER_ITEM`); the clamp wins and an equal chip is dropped (G8-17). ESTIMATE, uncounted
  (pending) entries, paused (Sick/Break) days and the day itself are left out.
- Red: `RoughSizeTest` did not compile (`SizeSample`, `RoughSize` unresolved). Green: `F43_G1`, `F43_G2`, n = 4 vs 5,
  `F43_B1`, `F43_E1` (outlier + G8-17 both ends), `F43_E2 E3`, per-day sum, each slot's share + OTHER — 8/8.

### T545 — `CloseDay` + gate (FR-E01, FR-E07, FR-E10, FR-E11, A-2, A-6)
- `core/day/CloseDay.kt`: `fireMinute` (own rule, G8-18: inside quiet hours → 30 min before they start),
  `absorbs(mealFire, windowStart, closeDayMinute)` (A-6: ≥ ring − 60 and the window started by the ring; off → never),
  `knownMeal` (yesterday's counted non-estimate first, else his own `UsualPick.Food`, never a bank basic),
  `notification` (one open + no photos → [known] · about-regular · didn't-eat; else sheet · didn't-eat-more · later;
  nothing → null; a state → null), `eatenAtMinute` (A-2 window middle, ≤ now). Open meals stay `DayState.of`.
- `NotificationKind.CLOSE_DAY` (Sick/Break drop it, Travel posts, quiet drops), `AlarmChannel.CLOSE_DAY` (TTL 120),
  `GateState.closeDay = CloseDayMark(minute, postedAt)`: WEEKLY_SUMMARY held two-way (A-6). `kindOf(CLOSE_DAY)` now
  maps to its own kind (T541a's temporary MEAL mapping gone). The app passes the mark in T549.
- Red: `CloseDayTest` did not compile (`CloseDay`, `CloseDayMark`, `NotificationKind.CLOSE_DAY` unresolved); then
  `NotificationGateTest › G16 matrix …` and `F27_M1 …` failed on the new kind (expected: the matrix row added, Sick
  drops it). Green: `F41_M1` (defaults: 21:00, dinner absorbed only), `F41_M2`, A-6 ×2 (18:00, 21:30 window; the
  20:55/21:00 Sunday spacing), `F41_E1` (quiet 20:30 → 20:00), `F41_E2`, `F41_G1`, `F41_G2`, `F41_B1`, A-2 — core 659/659;
  app notify/alarm/reminder tests 107/107.

### T546 — `Consistency`, `NextAction.Yesterday`, `LapseLine` (FR-E50, FR-E52, FR-E60…E62, FR-E70)
- `core/day/Consistency.kt`: `week(logged, paused, today, firstDataDay)` → `WeekCount(logged, of, lastWeek)` (Sunday
  weeks; days before today + today once logged; paused and pre-data days out, G8-20; nothing to count → last week's
  figure, G8-21; no data → null), `bars(…, 8)` → `WeekBar`s (this week in progress, paused counted apart).
- `core/day/LapseLine.kt`: `LapseLine.of(LapseDay, missedDays, todayLogged, lastCalm, today)` → `Lapse.MISSED / BACK /
  CALM` (C: ≥ 125 %, not PARTIAL, no pending, Normal days only, at most once per 7 days — A-13).
- `TodayRules.yesterdayCard(reading, nowMin, dismissed)` (day start → 12:00, no state, open or photos) and
  `nextAction(…, yesterday)`: after a fast event, before meal actions; `SuggestLifeMode` wins (FR-E52). The widget
  never shows it.
- `CoachDay.counted` (default = `logged`); `WeeklySummaryStats` counts `daysLogged` by `logged` and averages over
  `counted` (G8-19); `CoachContextLoader.day` uses `LoggedDay.isLogged` with the day's row. The coach context prints
  "logged, no counted food yet" for such a day.
- Red: `ConsistencyTest`, `LapseLineTest`, `YesterdayCardTest` did not compile (types unresolved); `WeeklySummaryStatsTest
  › F44_M1` (`counted` param unresolved). Green: `F44_G1`, `F44_E1`, G8-20, `F44_M2`, `F44_E2` (DST week), `F44_G2`
  bars, line A/B/`F44_E3`/A-13, `F44_G3`, fast/SuggestLifeMode order, `F44_B1 F44_B2`, `F44_M1` (core) — core 673/673;
  app `WeeklySummaryTest › F44_M1` (a skip-only Thursday → `daysLogged` 2, `avgKcal` unchanged), coach/today/widget
  149/149.

### T547 — Snap now (FR-E20, FR-E21, FR-E24, A-1, A-7, A-8)
- `FoodRepository.snap(SnapRequest(entryId, photoPath, slot, day))` → one `PHOTO` / `PENDING` entry, no items, idempotent
  by id (it goes through `log`), Undo = soft delete (the file stays, D-40).
- A-1: `FastFood.unknownKcal` + `FastLog.breaks(food, threshold)` (one rule); `FoodEntryDao.waitingPhotoTimesSince`
  feeds `FoodFastStep` — a live PENDING/FAILED photo breaks a fast at its time; finishing or deleting it recomputes.
- `ui/closeday/SnapNow.kt`: `rememberSnapNow` (`TakePicture` into `cache/capture/`, entry id + meal + raw path as saved
  state, cancel = nothing, `LocalSnapNow` for tests); `TodayViewModel.snapNow` keeps the photo (`PhotoStore.keep`) then
  snaps; an unreadable file → the raw file removed, `TodayNotice.SNAP_FAILED` („לא הצלחנו לשמור את התמונה…“).
- Today: the leading chip „צלם לאחר כך“ / "Snap for later" (AddAPhoto, A-8; TalkBack „צלם את ארוחת צהריים עכשיו, פרטים
  אחר כך“) on today's NOW/MISSED meals; the snackbar „נשמרה תמונה ל<meal> · בטל“ (`UndoEvent.Logged.snapSlot`); a
  pending row reads „תמונה · 13:10“ with „—“ and no macros; „+ תמונה אחת ממתינה“ under the ring
  (`TodayUiState.pendingPhotos`).
- A-7: `SnapShortcut` publishes the dynamic shortcut „צלם ארוחה“ at app start (`ShortcutManagerCompat.pushDynamicShortcut`,
  intent to the running package's `MainActivity`, action `app.kalil.SNAP_NOW`; no `shortcuts.xml`, no permission);
  MainActivity → KalilApp → Today opens the camera with the meal of the clock (`FoodRepository.preselect`: between
  windows → OTHER).
- Handoff preview (experiment on): „שמור לאחר כך“ → `ClaudeFoodViewModel.saveForLater` (the same writer).
- Red: `F42SnapNowDataTest` did not compile (`SnapRequest`, `snap`); then `F42_E4 A-1 …` failed (expected BROKEN_EARLY —
  the 1.6 fast ignored a pending photo); core `FastLogTest › F42_E4 …` did not compile (`unknownKcal`). Green:
  `F42SnapNowDataTest` (`F42_G1`, `F42_I1`, `F42_R3`, `F42_E4`), `FastLogTest › F42_E4`, `F42SnapNowTest` (`F42_G1` 1 tap,
  `F42_U1` he at 200 % 1 tap, `F42_B1` cancel/unreadable, `F42_I1` process death logs once, `F42_G2` shortcut + clock
  meal 13:00 lunch / 15:30 OTHER / 19:30 dinner, no chip on an earlier day, `F42_M2` save for later).
- Tap budget measured: snap now = 1 tap (en 100 %, he 200 %).

### T548 — The close-day sheet (FR-E03…E09, FR-E12, FR-E26, FR-E33, FR-E35, FR-E36, A-2, A-4, A-5, A-12)
- `day/CloseDaySource` reads a logical day for the sheet (and T549's notification): `DayState.of` + NC-3 snack days,
  the open meals with `RoughSize` sizes (Sick/Break days paused, the day's target) and the known meal (`CloseDay.knownMeal`:
  yesterday's live counted non-estimate entries not yet copied, else his own top usual pick at the window's middle),
  the pending photos (A-14: a missing file is flagged), `eatenAt(day, slot)` (A-2: today → the window's middle, ≤ now).
- Writers: `FoodRepository.logEstimate` / `estimatePending` (ESTIMATE, one item, P/C/F 0, never learned;
  `SideEffects.sourceBefore` so Undo restores PHOTO/PENDING), `DayStatusWrites.fasted` (A-5); `UndoEvent.DayChanged`
  (+ `DayChange`) for close / partial / fasted / reopen / skip / unskip — Undo restores the row before, through
  `FoodRepository.undo`.
- `ui/closeday/CloseDayViewModel` (day + fasted confirm in `SavedStateHandle`, one write at a time) and
  `CloseDaySheet` / `CloseDayRoute`: title today / yesterday / date, the missing line or „הכל רשום“, a FlowRow per open
  meal (known · קלה/רגילה/כבדה with kcal · „לא אכלתי“ · „+“ → Add food for that meal and day), „תמונות ממתינות“ with
  thumbnail / „התמונה לא נמצאה“, sizes and ⋮ (open, move, delete), the T550 slot, the footer (close / partial + note /
  „לא אכלתי היום בכלל“ → inline confirm / reopen). Row actions: the sheet's own Undo snackbar; closing dismisses the
  sheet and Today shows „היום סגור ✓ · בטל“.
- Today: the `DayFooter` switch became the door „לסגור את היום“ (closed → state text + „פתח מחדש“, Undo); „+ N תמונות
  ממתינות“ opens the sheet; the skipped meal shows „לא אכלת · בטל“. A-4: `slotState`, `nextAction`'s answered slots,
  the log ring, `ReminderScheduler.facts().loggedSlots` and the widget's checklist read logged-or-skipped
  (`skippedWithout`); the widget also listens to `day_status`.
- A-12: `usualSince`, `MealQuickLog.yesterdayMealIds` and Today's „כמו אתמול“ skip ESTIMATE; FR-E35: an edit that keeps
  the item ids keeps ESTIMATE, a replaced/added item makes it MANUAL; `EntryBadge.ESTIMATE` „בערך“. The review screen's
  needs-details phase shows the sizes (`ReviewProposalViewModel.size` → `estimatePending`).
- Red: `F43EstimateWritesTest` did not compile (`EstimateRequest`, `logEstimate`, `estimatePending`, `fasted`), then
  `F43_M1` failed (Undo left source ESTIMATE); `F41CloseDaySheetTest` did not compile (`CloseDayViewModel`,
  `TodayWithCloseDay`). `TodayViewModelTest` / `TodayRound2FixesTest` moved from the switch to the door first (SC-E8 #1).
  Green: `F43EstimateWritesTest` (6 incl. `F43_B2`), `F41CloseDaySheetTest` (`F41_G1` 2 taps per row + close +
  Undo, `F41_B4` A-5 two taps, `F41_R1` ×2 reopen and Undo, FR-E08/A-4 skip with Undo + Today/reminder/widget,
  `F43_M1` pending size + Undo, FR-E12 earlier day, `F41_I1 F43_I1` rotation/process death, `F43_M2` FR-E35, `F43_B3`,
  `F41_U1 F43_U1` he 200 %).
- Tap budgets measured: a row from Today = 2 taps (footer + size), each further row 1; FASTED = 3 (footer + A-5's two).
- Full `:core:test :app:testDebugUnitTest`: 2147 run, 1 failed — `PersonaFixturesTest` (the persona fixtures were still
  format 2 / schema 3 since T541); regenerated with `-Pkalil.writeFixtures=true` (as T433b did), then green. The format
  goldens (`backup-v1/v2/v3.json`) are untouched.

### T549 — The close-day notification and settings (FR-E10, FR-E11, A-6, A-9)
- `notify/CloseDayPlanner` — the one planner of `AlarmChannel.CLOSE_DAY` (bound `@IntoSet`, attached to the
  coordinator): `Daily(CloseDay.fireMinute(setting, quiet))` through `AlarmPlan.nextFire`; re-checked when it fires
  (`CloseDay.notification` over `CloseDaySource.read(today)`), posted through the gate (`NotificationKind.CLOSE_DAY`:
  Sick/Break rest, Travel posts), the post recorded as a ledger nudge. Any day write (the coordinator now also listens
  to `day_status`) re-checks it: a closed or answered day cancels the question.
- Actions (`ReminderActionReceiver`): one open meal → [known] · „בערך: רגילה“ · „לא אכלתי“; else „לסגור את היום“ (opens
  Today's sheet for that day: `MainActivity` → `KalilApp` → `TodayRoute.closeDayRequest`) · „לא אכלתי יותר“ · „אחר כך“
  (the gate's snooze, 30 min, same logical day). Writes once per firing (ids from the firing), the answer „נרשם · בטל“ /
  „סומן · בטל“ on its own id for 10 min; Undo by ids or day + slots in the intent.
- A-6: `ReminderRepository.closeDayMinute()`; `ReminderScheduler` arms MEAL only for windows `CloseDay.absorbs` keeps;
  `AlarmCoordinator.decide(WEEKLY_SUMMARY)` passes the `CloseDayMark` (today's minute, today's post).
- A-9: `ReminderRepository.TYPES` appends CLOSE_DAY last; Settings › Reminders shows „סגירת היום“ with its own label, what
  it does, its time, and — set inside quiet hours — the time it really comes (no red warning, G8-18).
- `AlarmCoordinatorTest › F28_E4` turns close-day off: with it on, that 23:30-window dinner is listed by close-day (A-6),
  which is the new rule, not a regression.
- Red: `F41CloseDayNotificationTest` / `F41CloseDaySettingsTest` did not compile (`CloseDayPlanner`, the strings).
  Green: `F41_G1` (question, three actions, the tap → the sheet's day, a close takes it away), `F41_G2` ×2 (known ·
  „בערך: רגילה“ · „לא אכלתי“; skip + Undo answer 10 min; once per firing + Undo by ids), `F41_B1`, `F41_B2`, `F41_B3`,
  `F41_M1` (SC-E5: dinner reminder not armed while close-day is on, armed again when off), `F41_M2` (19:00 → quiet
  hours: exactly one food notification), `F41_M3`, `F41_E1` (23:00 → 22:00), `F41_E2` (weekly summary 21:05 → 21:30;
  20:45 → 21:01), `F41_I2` (reboot re-arms 21:00), `F41_R2` (Later → 21:30); settings `F41_G1`, `F41_E1`.
- Tap budgets measured: a single open meal answered from the notification = 1 tap; the sheet from the notification =
  1 tap.

### T550 — The Claude round (FR-E27, FR-E28, A-3, A-12, A-14, D-77)
- `:core` (test-first): `ClaudeRound.ref/isRound/line/text`; `ClaudeMealParser.parseAll(text, isPhoto)` →
  `ClaudeRoundImport(photos, rest)` (photo blocks grouped by ref, last wins, in first-seen order; the rest = the 1.6
  rule, equal to `parse` when nothing is a photo); `LoopEventType.ROUND_SENT` with a count (`R@t#n`).
- Writers: `FoodRepository.roundRefs` (one write; a photo keeps its round ref), `pendingByRef` (live PENDING/FAILED
  with a photo, no window), `completePending` (CONFIRMED, CLAUDE, photo kept, `importedAt` = the write, fingerprint;
  Undo → pending again without import marks); `claudeMatch` ignores PENDING/FAILED (A-3).
- Sheet: `ClaudeRoundRow` + `ClaudeRoundViewModel` (plan in the saved state): „שלח הכל ל-Claude (N)“ (photos with a
  file only; „תמונות שהקובץ שלהן חסר לא נשלחות“), the text on the clipboard (instructions first when the Project isn't
  set up), then one photo at a time „שלח תמונה 2 מתוך 3“ or, with „שליחה מרובה“ (Settings › מתקדם, OFF),
  `ClaudeHandoff.buildMultiple`.
- Import: `ClaudeMealViewModel` runs the queue „תמונה 1 מתוך N“ (the photo on top), Confirm → `completePending` → the
  next; the rest's meal last; the one-pending checkbox „זו התמונה מ-13:10 — השלם אותה“ for a non-ref import.
- `skills/kalil-meal/SKILL.md` rule 8 (refs → one block per photo); the instructions golden re-reviewed (header
  `v1bec6279`, the rule is the only change); `contracts/claude-meal-share.md` › 008 amendment; `ops/manual-tests.md` ›
  M-ROUND.
- Red: `ClaudeRoundTest` and the new `SnapLoopStatsTest` case did not compile (`ClaudeRound`, `parseAll`,
  `ROUND_SENT`, `count`); `F42ClaudeRoundTest` did not compile; then `F42_G4` failed (photo 2 showed photo 1's items: the
  saved form was written after it was cleared) and `F42_I2` (resumed at the wrong block). Green: core `ClaudeRoundTest`
  ×7, `SnapLoopStatsTest › T550`; app `F42ClaudeRoundTest` ×11 — `F42_G4` ×2 (queue; row: clipboard, one at a time,
  A-14, round_sent 2), `F42_M1`, `F42_B2` ×2, `F42_B3`, `F42_B4` (A-3), `F42_M3`, `F42_E1` (multi-share), `F42_I2`,
  `F42_R4`. Full `:core:test :app:testDebugUnitTest`: 2179 run, 0 failed.
- Tap budgets measured: the round = 1 tap per photo (one tap with „שליחה מרובה“); each photo's import = 1 tap (Confirm).

### T551 — Yesterday card and lapse line on Today (FR-E50…E52, FR-E70, FR-E71, A-12, A-13)
- `:core`: `LapseLine` line A once (A-12) — `MISSED` only on the first missed morning (`missedDays ≤ 1`); from the
  second the life-mode card speaks (FR-E52).
- `day/MorningSource`: the yesterday card (`TodayRules.yesterdayCard` over `CloseDaySource.read(yesterday)`) and the
  lapse line (`LapseLine.of`) — logged days through `LoggedDay.isLogged` (FR-E60; 30-day look-back), the missed run
  skips Sick/Break days, yesterday's counted kcal and target, its state, pending photos and mode. Nothing before today
  logged (a fresh install) → no card, no line (F44 U1). Re-read when the morning starts / ends (12:00) and on every
  food / day / mode / mark change.
- `DeviceLocalStore` (suggestions file, device-only): `morningMarks()`, `hideMorning(day, card)`, `calmShown(day)`.
- Today: `TodayUiState.lapse`; `NextAction.Yesterday` → `YesterdayCard` „אתמול חסרים: ערב · 2 תמונות“, „להשלים“ → the
  close-day sheet for yesterday, ⋮ „לא עכשיו“; the line inside it, else a one-line card with ✕ above the hero; never
  over `SuggestLifeMode`, which now says line B with the life-mode question under it. `NextActionCard` gained an
  optional `line` and `trailing`.
- Red: `LapseLineTest › F44_G5 A-12 line A shows once` and the changed line-B case failed (`MISSED` on the 2nd
  morning); `F44MorningTest` did not compile (`withMorning`, `MorningActions`, `lapse`), then `F44_G3` failed at the
  Undo step (the sheet's Undo is its snackbar, not Today's events — test fixed). Green: core `LapseLineTest` ×5; app
  `F44MorningTest` ×10 — `F44_G3 F44_R1`, `F44_B1`, `F44_B2`, `F44_B3`, `F44_G4`, `F44_G5`, `F44_E3` ×2, `F44_I1`,
  `F44_U1`.
- Tap budget measured: a meal of yesterday from the card = 2 taps („להשלים“ + the size), F44 G3.

### T552 — Consistency replaces the logging streak (FR-E60…E63)
- `:core`: `LoggingStreak`/`Streak` and their tests removed (FR-E63); `DayHistory.mark/rows` take `now` and read
  LOGGED through `LoggedDay.isLogged` (a planned entry ahead is not logged until its time; `DayTotals.firstAt`).
- Data: `observeLoggedDays` (counted-only) retired → `FoodEntryDao.observeEntryTimes(since)` (any aiStatus); the
  History totals query carries `MIN(loggedAt) AS firstAt` (a query change only — no schema or backup change).
- `day/ConsistencySource`: logged days through `LoggedDay` (entries eaten by now, states, skips; water never),
  Sick/Break days paused, first data day = the profile's creation or the first logged day (G8-20) →
  `Consistency.week` + `Consistency.bars(…, 8)`. One reading for Today and Progress.
- Today header: `ConsistencyChip` „השבוע: 3 מתוך 3“ / „שבוע שעבר: 6/7“ (same place and conditions as the streak chip:
  today only, none in Sick/Break, none with nothing to count); tap → `ConsistencySheet` (what counts, „גם „לא אכלתי“
  ו„בערך“ נחשבים“, the 8 bars). `StreakChip` is now the fasting chip only (no freeze, no tap).
- Progress › Insights first card „ימים עם רישום“: `ConsistencyBars` — one neutral colour (primary), the number on
  each bar, no thresholds, no red, this week lighter with an outline, paused days under the date; TalkBack reads the 8
  weeks as one list (dataviz skill read).
- Strings: `streak_days*`, `streak_freeze_cd`, `streak_info_*` removed (en/he); consistency strings added.
- Red: `DayHistoryTest › F44_M1` did not compile (`firstAt`, `now`); `F44ConsistencyTest`, the rewritten
  `T478StreakRingsWordsTest` cases and `ComponentsScreenshotTest › F44_G2` did not compile (`ConsistencySource`,
  `ConsistencyChip`, `consistency`). Green: core `DayHistoryTest` (+1), `TodayPolishTest` (streak cases removed);
  app `F44ConsistencyTest` ×5 (`F44_M1`, `F44_M2`, `F44_E1`, `F44_U1`, `F44_G1`), `T478StreakRingsWordsTest`
  (`F31_G2 F31_E1 F44_G1`, Hebrew, `F31_U1 F44_U1`, `F31_I1`, `F31_M1` fasting chip, `F31_M1 F44_E1`, `F31_R1 F44_M1`
  process death), `TodayPolishUiTest › DR32_headerShowsGreetingAndConsistency`.
- Full `:core:test :app:testDebugUnitTest`: 2196 run, 2 failed — `T416HistoryTest` (its expected `DayTotals` had no
  `firstAt`; fixed to read it) and the known load-flaky `T414 F26_U1` (green alone, 21/21 with T416).
- Tap budget: the chip's sheet = 1 tap.

### T553 — Copy, names and docs (FR-E71, FR-E72, FR-E80, P12)
- Strings: every 008 string in en and he (a parity check: no name missing either way); en names aligned with FR-E80
  („Days logged“, „Waiting photos“). What's new 1.7.0 — four items (close the day, snap for later, mornings, days
  logged), en + he; `whats_new_version` 1.7.0 (the app version stays 1.6.0 until T555).
- `CopyLintTest`: `F44_U1` (FR-E72, A-13: no loss words „נשבר / איבדת / מתחיל מחדש“, no compensation advice, no
  „יום גדול“ / "big day", he + en) and `F45_U1` (FR-E80: the retired badges „ממתין לניתוח“ / „להזנה ידנית“ and the
  streak copy are gone; the 008 names are there in both languages).
- `docs/design-system.md` §M: P12, the 008 P10 rows (8), the 008 components and names paragraphs; §10 `meals` row: the
  close-day actions. `ops/claude-review-prompt.md` v1.3: day states (`state`, `skippedMeals`,
  `photosAwaitingDetails`), `source = ESTIMATE`, and the FR-E72 tone after a missed or big day.
- Red: `CopyLintTest › F45_U1` on the T552 strings (`en: Waiting photos` missing); `TodayRound2FixesTest › FT2-07`
  (first item "Manual entry searches"). Green: `CopyLintTest` ×8, `TodayRound2FixesTest` (FT2-07 ×2 with the 1.7.0
  items).


### T554 — QA F41–F45 and the gate (SC-E2, SC-E3, SC-E7, SC-E8)
- Coverage: `qa_coverage.py --check` 596/596, 0 missing (F41–F45, seven shapes each; the [D] cases F41 U2, F42 U2,
  F44 U2, F45 U2 are in `ops/manual-tests.md` › QA pass 1.7.0 / M-ROUND). Added: `F44MorningTest › F42_E3` (a photo
  snapped yesterday → the yesterday card, not today's count), `DatabaseVersionGuardTest › F45_E2` (database version 4 =
  the newest exported schema), `CloseDayScreenshotTest` (`close_day_sheet`, `morning_cards`, full matrix).
- SC-E8: the spec's function table named nine tests by planned class names; each was mapped to the class that holds
  the case id and the table was corrected (rows unchanged): `F45DayStatusDataTest`, `F41CloseDayNotificationTest`,
  `RecognitionRetiredTest`, `RestoreServiceTest`, `ClaudeRoundTest`, `YesterdayCardTest`, `F43EstimateWritesTest`,
  `F41CloseDaySheetTest`, `F45BackupFormat3Test`. Every class in the table exists (24).
- First-time audit (D-48, SC-E7) of the sheet, the notification, the meal chip and the consistency chip (he/en,
  100/200 %, the Hebrew PNGs read): one S2 found and fixed — a photo of **yesterday** in the close-day sheet did
  nothing when tapped (Today's route dropped `onOpenPhoto`); now `TodayRoute(onOpenReview)` → `ReviewDest(id)` from
  `KalilApp`, the sheet closes first. 0 S1/S2 open; three S3 kept in `ops/questions.md`.
- Lint found two errors the earlier task runs had not run: `NonObservableLocale` in `ConsistencyBars` (now
  `LocalConfiguration.current.locales[0]`) and `BidiSpoofing` in `CloseDayPlanner` (literal isolates → `isolate()`).
- Tap budgets (SC-E2): snap now 1; a meal from the notification 1; „לא אכלתי יותר“ 1; a sheet row 2 (each further
  row 1); a pending photo „בערך“ 2; the round 1 per photo (1 with multi-share); close 1 more (FASTED 3); yesterday's
  dinner 2; the consistency sheet 1.
- Data safety: schema 4 by `MIGRATION_3_4` (additive), `3.json` and `FROZEN_V3_SHA256` untouched and green;
  `backup-v1.json` / `backup-v2.json` byte-identical since 1.6.0, `backup-v3.json` new; persona fixtures (generated
  QA seeds, T103) moved to format 3 / schema 4 at T548 (header only). `FROZEN_V4_SHA256` is T555's.
- Gate (daemons stopped, `--max-workers=2`, Xmx4g):
  1. `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks`: core 681/681, app 1519 (1
     skipped, 0 failed); lint 0 errors / 75 warnings after the two fixes; ktlint + detekt clean (re-run after the
     wrap of the `isolate()` line; the three affected test classes re-run green, 27/27).
  2. `-p buildSrc test`: 18/18.
  3. `:app:verifyRoborazziDebug :app:assembleDebug`: goldens re-recorded only for screens changed on purpose
     (components_cards / rings / consistency, today_lunch ×themes, today_over, today_claude_note, today_rings_hint,
     today_selection, today_usual_chips, settings_reminders ×2; new close_day_sheet, morning_cards). The screenshot
     suite verifies 72/72 green on its own (twice) and `assembleDebug` is green. Inside the whole unit-test run 6–7
     screenshots fail by timing (`captureFabExpanded`, `amountStep`, `editEntry`, `feed`, `claudeMealUpdate`,
     `reviewProposal`, `F24_U1` — sheet not yet open, focus not yet set, scroll offset); the set varies between runs
     and each is green alone → recorded as load flakes (open item for the architect).

### T555 review fixes — R1–R10 (code review) and D8-01…D8-12 (EGM drift), with the architect's rulings
Test-first, one focused commit per finding (`[skip ci]`); no schema, backup-format, app-id or signing change
(`4.json`, `3.json`, `FROZEN_V3_SHA256` and the v1/v2/v3 goldens untouched). Release work stays with the architect.
- **R1 / D8-01** (`fa0c5ce`): every reminder setting carries the shared quiet hours (also CLOSE_DAY with no row after a
  1.6 upgrade). `F41_E6`.
- **D8-02** (`5ee0429`): „כמו אתמול“ from the sheet and the notification lands at the A-2 window middle
  (`CopyPlan.Target.at`). `CopyPlanTest › T555 D8-02`, `F41_G3`, `F41_G4`.
- **D8-03** (`a8e89fd`): ruling — PROPOSED is not waiting; one predicate `DayState.waitingPhoto` / `PHOTO_WAITING_SQL`.
  FR-E02, D-75, data-repo-layout reworded. `DayStateTest`, `F45_M3`.
- **D8-04 / D8-05** (`34c1bd2`): FR-E45 rule in the review prompt; `profile.json` `closeDayAt` (additive); photo
  wording follows don't-nag. `DataRepoExporterTest`.
- **R2** (`3aaaa30`): a snapped photo makes its meal logged on Today's hero and the widget. `F42_G5`.
- **R3** (`4d5ccd9`): closing a day with no entries asks the A-5 question; never COMPLETE. `F41_B5`.
- **R4** (`a76886e`): G9/G10 windows from `COALESCE(importedAt, createdAt)`. `F42_B5`; the G9 boundary test steps 1 s
  past 24 h (import stamps sit a few ms after the clock).
- **R5** (`77003d8`): no „לא אכלתי יותר“ when only photos wait. `CloseDayTest › F41_B6`.
- **R6** (`c33a328`): the round plan is per day and passes over finished photos. `F42_I3`.
- **R7** (`77c63a9`): `parseAll` reads unfenced blocks. `ClaudeRoundTest › F42_M4`.
- **R8** (`af289f4`): fixed 96 dp bar area; golden `components_consistency_*` re-recorded, checked by eye.
- **R9 / R10 / D8-10** (`2d78739`): line B after a lapse > 30 days (`F44_G6`); one 04:00 constant
  `DayState.DAY_START_MIN`, after-midnight windows not open in the morning (`DayStateTest › F41_E7`).
- **D8-07 / D8-08** (`ddd29d7`): the partial answer ends with the FR-E71 reason; en "I didn't eat", "Close the day";
  close_day_sheet en goldens re-recorded (labels only). `CopyLintTest › F45_U3`.
- **D8-06 / D8-09 / D8-11 / D8-12** (`6b94269`): docs follow the code; questions.md rulings recorded, report entry
  closed; report-v1.7.0 cites `F45_B1` and `skippedSlots` NOT NULL.
- QA ids (`ba8eacd`): F41 G3 G4 B5 B6 E6 E7, F42 G5 B5 M4 I3, F44 G6, F45 M3 U3.
- Gate (daemons stopped, `--max-workers=2`, Xmx4g, `LC_ALL=C.UTF-8`):
  1. `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks`: green — core 685/685, app 1531
     (1 skipped, 0 failed); lint 0 errors / 74 warnings; ktlint + detekt clean.
  2. `-p buildSrc test`: 18/18.
  3. `qa_coverage.py --check`: 609/609, 0 missing.
  The full `:app:verifyRoborazziDebug` was not run (architect's open screenshot-timing item); verified alone:
  `ComponentsScreenshotTest`, `ShellScreenshotTest`, `CloseDayScreenshotTest`.

### T555 Release — v1.7.0 (2026-12-02)
- Screenshot gate: 7 images (`captureFabExpanded`, `amountStep`, `editEntry`, `feed`, `claudeMealUpdate`,
  `reviewProposal`, `F24_U1`) failed only inside the full run and only on 008 (the 1.6.0 base was green in the same
  run). Narrowed to close-day UI tests ending with a sheet window open (first: `F41CloseDaySheetTest › F41_U1`). Fix:
  `dismissOpenSheet()` teardown in the close-day UI tests, and `captureMatrix` removes windows left by earlier tests
  before each capture (`removeLeftoverWindows`). No golden changed.
- `FROZEN_V4_SHA256` d234f33d…91ea4e set (`MigrationTest › v4_schemaIsFrozen…`); `3.json` and FROZEN_V3 untouched.
- Gate (daemons stopped, `--max-workers=2`, Xmx4g): (1) `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest
  --rerun-tasks` green — core 685, app 1532 (1 skipped, 0 failed), lint 0 errors; (2) buildSrc 18/18; (3)
  `ktlintCheck detekt :app:verifyRoborazziDebug :app:assembleDebug` green after the window fix (1532, 0 failed); one
  intermediate run hit `T420bClaudeImportTest › F05_I2` ("Dispatchers.Main is used concurrently with setting it") and the
  known `T414 F26_U1` load flake — both green in the final run; (4) `qa_coverage --check` 609/609.
- Release (D-50, local): `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=111` → `app.kalil.beta` 1.7.0-beta.111, versionCode
  10700111, cert SHA-256 3f247ba3…11684 (fixed key), smoke OK (19.0 MB), `assets/food-bank.json` present, sha256
  3dd8d1f475ea8609eaff8fc50d70c66ac3f560f53875a539ad82106c319eb37a. Next run number 112.
- Owner on the phone: F41 U2, F42 U2, F44 U2, F45 U2, M-ROUND (`ops/manual-tests.md` › QA pass 1.7.0). Install over
  1.6.0 — schema 3 → 4 and backups move to format 3 by themselves.

## v1.8.0 (009)
Builder run 2026-12-03 on `ccr-a6cc6426-ttqle1` (STEP 0 Goldfish done: `docs/reviews/2026-12-03_009-goldfish.md`;
Amendments A-1…A-15 bind; owner answered NC-1…NC-8 with (a)). Red = the test written first failing (a compile
failure where the API is new, else the assertion named); green = the same test passing after the change. Fixtures use
invented names only („תרופה לדוגמה“, „כדור לדוגמה“, dose „כפי שנרשם“).

### T560 `:core` module model
- New `core/med/`: `MedEnums.kt` (the seven enums, `SitesOff` with `DEFAULT_OFF` = arms (A-12), `DoseChanges` codec,
  `DoseIds` — `dose-<medicationId>-<dueLocalDate>`, A-2), `DoseSchedule.kt` (`MedPlan`, `DueDose`, `DoseMark`,
  `OffRange`, `DoseState` Due/Answered/Unmarked/None; `dues/next/previous/dueOn/state/unmarkedUntil`), `SiteRotation.kt`
  (`SiteRotation.next`, `ModuleEntry`, `ModuleGate`).
- Rules chosen inside the spec: a due's wall time before the day start is the next calendar morning (like
  `LogicalDay.restamp`); today's due wins over last week's unmarked window (one card); a due on or before the latest
  answered due date is never asked about (an answer under an earlier schedule closes it — a weekday change mid-week).
- Red: `MedModelTest` did not compile (no `app.kalil.core.med`). Green: `MedModelTest` 21/21 (codecs, A-2 ids, F47_E1
  DST weeks in three zones, daily/night dues, start/end/NONE, next, F47_G1 due/answered, F47_B3 weekly unmarked
  window, F47_G2 daily window, F47_E2 next-day answer, A-2 null status / zone change / time edit, weekday change,
  ended, A-10 off ranges, before start, F47_G3 rotation, A-12 arms, F46_B1 gate list).

### T561a Schema 5 (skill kalil-migration)
- `MedEntities.kt` (`MedSettingsEntity` singleton `med` with A-10 `offRangesJson`, `MedicationEntity`, `MedDoseEntity`,
  `MedSideEffectEntity`, `MedTaskEntity`, `MedTables.ALL`), `MedDaos.kt` (five DAOs, `all()` with tombstones for the
  backup), `StepDayEntity.walkMinutes: Int?` (NC-2 (a)); `VERSION = 5`; `MIGRATION_4_5` = `V5_TABLES` (the CREATE
  TABLE/INDEX SQL copied from the exported `5.json`) + `V5_COLUMNS` (`step_day.walkMinutes` INTEGER); `ALL_MIGRATIONS`.
  `5.json` exported and committed; `1–4.json` untouched. `data-model.md` › Schema v5 + the 4 → 5 migration line.
- Red: `MigrationTest › F46_R2 v4 to v5 …` did not compile (no `MIGRATION_4_5`). Green: `MigrationTest` 9/9 (`F46_R2`:
  v4 food entries ESTIMATE/PENDING photo/Claude tombstone, day_status COMPLETE/PARTIAL with skips/FASTED/tombstone,
  CLOSE_DAY reminder, step_day live + tombstone → every value equal, `walkMinutes` null, the five module tables
  empty, `med_settings` absent = off, Room opens = identity hash validated; `v4_schemaIsFrozen` = `FROZEN_V4_SHA256`
  green; chain test 1..5). `DatabaseVersionGuardTest › F46_R2` (a schema-5 file is newer than 1.7's schema 4) and
  F45_E2 kept (VERSION ≥ 4). `F45BackupFormat3Test › F45_B3` now refuses CURRENT + 1 / VERSION + 1 (was the literal
  format 4 / schema 5, which 1.8 now writes). data suite 200/200 green.

### T561b Backup format 4 + scope
- `BackupData` + `medSettings`, `medications`, `medDoses`, `medSideEffects`, `medTasks` (defaults null/empty),
  `forScope(REPO)`, `liveModuleRows`, `MODULE_KEYS`; `BackupScope { FULL, REPO }`. `BackupSerializer.export(data,
  scope)`: REPO removes the five keys from `data` before the checksum, adds `"scope":"repo"` and takes `writeSeq` from
  the REPO data (A-6). `BackupMeta.carriesModule` (A-1: format ≥ 4, scope ≠ repo, raw `data.medSettings` is an object,
  read before conversion; also in `peek` for A-13) + `scope`. `restore`: the module tables (`Table.module`) are cleared
  and written in a Replace only when the file carries the module. `RestoreService.hasAnyData` counts live module rows.
  `FormatConverters.CURRENT = 4`, `v3ToV4` (module keys empty, `stepDays[].walkMinutes: null`; file values win).
  `EnumTolerance`: `Symptom` → OTHER with the original name kept in `note`; `MedForm` → OTHER, `MedSchedule` → NONE,
  `MedTaskKind` → OTHER, `Severity` → MODERATE; `InjectionSite`/`DoseStatus` → null. `BackupSeed.seedV4` (invented
  names) → fixture `backup-v4.json` (`KALIL_WRITE_FIXTURE=1`; v1–v3 untouched). `contracts/backup-format.md` → v4
  (format row, envelope, scope, the A-1 Replace rule, module enums, tests).
- Red (the three backup sources stashed): `F46BackupFormat4Test` did not compile (no `carriesModule`, no
  `BackupData.medications`, no `BackupScope`). Green: `F46BackupFormat4Test` 10/10 (`F46_R1` ×3 — v1–v3 Replace keeps
  the phone's module rows, v4 fixture restores every module row + walkMinutes, Replace/Merge round trip and a
  byte-identical v4 re-export; `F46_B3` A-1 (b)(c); `F46_E1` A-1 (d) the file's `med_settings` turns it on; `F46_M2`
  Merge keeps the phone's newer off, rows arrive hidden; `F46_G2` REPO file: no module key, no fixture name, scope
  repo, checksum valid, writeSeq = newest non-module stamp; `F48_E2` unknown enums; `F46_R2` CURRENT = 4 refused by
  1.7; v3 → v4 defaults) + `RestoreServiceTest › F46_B3` (a phone with only module rows keeps a safety copy).
  `BackupRoundTripTest` expects format "4"; `F45BackupFormat3Test › F45_R1` expects CURRENT. backup + data suites green.

### T561c Writers and exclusion
- `app/med/MedicationRepository` — the one writer of the five tables: one Room transaction per write, `WriteClock`
  stamps, Undo tokens (`MedUndo.Rows`: the rows as they were, null → tombstone), idempotent by id (`answer` with the
  A-2 id refuses a second live row with `DoseWrite.AlreadyMarked`; `logExtra` takes a retry id), `logSymptom`
  (`se-<day>-<SYMPTOM>`, higher severity wins unless `exact`), ≤ 5 live not-ended medications (`MedSave.TooMany`),
  lowest free `notifSlot`, the dose-change timeline (a second change the same day replaces it), `setEnabled` with A-10
  off ranges, task done with the next repeat. `MedNames` (in memory) is refreshed on every medication write.
- `DataRepoExporter`: the snapshot is built from REPO data (`forScope(REPO)`, `export(data, REPO)`), so a module-only
  write never makes it due. `Redaction.redact(text, secrets, names)` (whole word, case-insensitive, ≥ 2 chars);
  `CrashLog.report` runs the trace and log through it with `MedNames.current` (A-7; no Room read while dying).
  `contracts/data-repo-layout.md`: the module never reaches the repo.
- Red: `RedactionTest › F46_E3` did not compile ("No parameter with name 'names' found"); `F46PrivacyTest › F46_E3 crash
  report` failed ("Quandatix … expected to be false") before `CrashLog` used the names. Green: `F46PrivacyTest` 7/7
  (`F46_G2` 5 meds/50 doses/30 side effects/10 tasks → no module key or fixture word in profile, state, days, summaries,
  snapshot; `F46_G2` a dose after the push cursor → no snapshot, a water entry → snapshot; `F46_E3` crash report and
  diagnostics report; the writer: 5-limit + slot reuse, one answer per due + undo, severity, timeline; A-10 off/on),
  `RedactionTest` 4/4; med, diagnostics, sync, backup, data suites 355/355.

### T562 The switch and P13
- `med/ModuleState` (`med_settings`, absent = off; `enabled` Flow, `setEnabled`/`undo`/`deleteAll`, then the A-5
  channel `medication` „תזכורות אישיות“ created/deleted, `cache/summary/` cleared when off, one
  `AlarmCoordinator.recompute()`; `start()` keeps the channel and `MedNames` following the stored state).
  `MedicationRepository.deleteAll` (A-8: tombstones with blanked text, module off). `SummaryFiles` (sweep at start).
- Settings: `SettingsPlace.MEDICATION` (hub row after „יעד“ only while on, „תרופה אחת“ / „עוד אין תרופה“),
  `SettingsSection.MEDICATION` (off → Advanced, the section highlighted), Advanced › `ModulesSection` (switch, the
  off/on line); on → the place with the intro once (`MedIntro`, „הבנתי“) → `MedEmptyState` („הוסף תרופה“ / „דלג
  בינתיים“, footer FR-RX70); the place's ⋮: „על הליווי“, „כבה“ (Advanced + snackbar with Undo), „מחק את נתוני
  הליווי“ (two steps, A-8 text). Restore: `restoredMessage` → „נמצאו נתוני ליווי תרופתי — … מוסתרים“; the GitHub
  restore line in Claude sync only while on; A-13: `GitHubRestore` marks the install, the next folder connect checks
  the folder's newest file once (`carriesModule`, phone has no `med_settings` row at all) and offers
  `RestoreService.restoreModuleOnly` (Merge, module tables only — `BackupSerializer.restore(onlyModule)`).
- Red: the UI/data tests were written against the T561c API before the screens; first run failed to compile
  (`BackupSettingsViewModel` call sites) and `F46_G1` failed (skip expected to leave Settings; it returns to the hub —
  the test was right about the hub, the expectation was fixed). Green: `F46ModuleStateTest` 8/8 (fresh install and a
  1.7 upgrade off, every `ModuleEntry` hidden; on → channel (private lock screen), off keeps every row and deletes the
  channel, Undo; delete scrubs (no fixture word in a FULL export), intro again after; Merge into an off phone keeps rows
  hidden + the line; reinstall + folder Replace → on; A-13 module-only merge leaves food untouched; names),
  `F46ModuleSwitchTest` 5/5 (hub of a 1.7 user unchanged; deep link while off; turn on in 3 taps + intro + skip;
  ⋮ off + Undo; two-step delete). Screenshots `med_modules_*`, `med_intro_*` (8 each; Hebrew read). settings,
  backup, sync, F03 suites green.

### T563 Dose and task reminders
- `:core`: `NotificationKind.MEDICATION`, `MED_TASK` (appended last); `AlarmChannel.MED_DOSE` (180), `MED_FOLLOW_UP`
  (120), `MED_TASK` (240) appended last (request codes of older channels unchanged); `NotificationGate.decide(…,
  ringsInQuiet)` — MEDICATION posts in quiet hours only for the dose and a requested Later, otherwise dropped; never
  in a life-mode drop list; `snooze(…, moveOutOfQuiet)`; `MedTasks.reminderAt` (quiet → quiet end) and `.repeat`.
- App: `MedAlarmPlanner` (one alarm per channel, the earliest unanswered due; fire re-checks and posts one per
  medication due at that minute under 8100 + slot; follow-up at due + 2 h with „נלקח“ · „לא עכשיו“; tasks at
  8150 + hash; private + public version „תזכורת מקליל“; nothing armed and every module notification cancelled while
  off), `MedActionReceiver`/`MedActions` (taken → `answer` with the suggested site, „נרשם · 18:00 · בטן ימין · בטל“
  10 min under 8110 + slot; a second taken → „כבר סומן ב-18:00“; Later 30 min ×3 via the ledger per medication
  (`MED_DOSE#<id>`); task done (+ the repeat) with Undo removing both, „מחר“ device-local); `AlarmCoordinator` watches
  the module tables, `post(…, ringsInQuiet)`; manifest receiver; Hilt binding.
- Red: `MedReminderRulesTest` did not compile (no `ringsInQuiet`, `MEDICATION`, `MED_TASK`, `MedTasks`); then
  `NotificationGateTest › G16 matrix covers every kind` failed until the two kinds got their rows. Green: core 713/713.
  `F47DoseReminderTest` 9/9 (weekly armed on its weekday, private post, taken from the notification with the site,
  a second taken refused, Undo; Sick/Travel/Break ring; 23:00 rings, 01:00 follow-up dropped; one follow-up then next
  week's; two medications at one minute → two posts; Later ×3 then none; module off → nothing armed or posted; an early
  answer skips the due; a 06:00 task planned 07:00, done + repeat, Undo removes both). The first `A-2` run failed — the
  planner armed an already answered due; fixed by skipping answered dues. `NotificationIdsTest` 2/2. Reboot/update
  re-arm = the coordinator's recompute from saved state (the planner keeps no state).


### T564 Walking minutes and the gradual goal
- `:core` `habits/Walking.kt`: `WalkMinutes.cadence/ofDay/dayRange/week` (≥ 100 steps a minute; max with logged WALK +
  RUN; the logical day 04:00–04:00, 23/25 h on DST days; Sunday–Saturday) and `WalkGoal.next/clampTarget` (first goal
  = two-week average rounded to 10, 60…target; +15 after a met week; never lowered by Kalil; a clock set back moves
  nothing).
- App: `HealthConnectSteps.refresh` adds `aggregateGroupByDuration(COUNT_TOTAL, 1 min)` per day (a failure keeps the
  cached minutes); `MovementRepository.saveSteps(day, steps, buckets)` writes `step_day.walkMinutes` (NC-2 (a));
  `walkMinutes(from)`, `walkWeek(keep)` (goal stored in the WALK row only while steps are on), `saveWalkTarget`.
  `WalkingBar` („הליכה השבוע: 70 / 90 דק׳“, LTR run, TalkBack „70 מתוך 90 דקות“; steps off → how to turn them on)
  in Progress › Workouts and the steps detail; Settings › Movement „יעד הליכה שבועי“ ±10 with „יעד כללי לבריאות (ארגון
  הבריאות העולמי). מה מתאים לך — בדוק עם הרופא.“
- Red: `WalkingTest` did not compile (no `WalkMinutes`, `WalkGoal`). Green: `WalkingTest` 8/8; `F50WalkingTest` 9/9
  (G1, G2, B1, B2, M1, E1 Jerusalem fall-back week, E2, I1, R1), `F50WalkingBarTest` 3/3 + Hebrew 1/1 (B1, M2, U1).
  A-15 (c): images re-recorded `progress_workouts_*` (4) and `tile_sheet_steps_*` (6); Hebrew read (the run reads
  „70 / 90“, the bar fills from the right). M-WALK stays for the owner (T573 adds it to manual tests).

### T565 Protein gap, low intake, side-effect rules
- `:core` `med/MedCare.kt`: `ProteinGap.suggest` (from 15:00 or the second window's end; under target × share of
  windows ended; his foods used ≥ 2×, not dismissed, never ESTIMATE, by protein then protein/kcal; bank basics fill
  up to 3; never above the kcal target or with targets hidden), `LowIntake.threshold/lowDay/of/repeated` (NC-5 60 % of
  the floor; A-9 finished day only; no pending photo; PARTIAL never; FASTED no line but counted; 3 in 7, once per 7
  days), `SideEffects.careCardDue` (severe stomach pain/vomiting; vomiting/diarrhea two days running; once per
  trigger key) and `.fluidsLine`.
- Red: `MedCareRulesTest` did not compile (no `ProteinFood`, `ProteinDay`, `LowIntake`, `SideEffects`). Green:
  `MedCareRulesTest` 14/14; core 735/735.

### T566 The visit summary builder
- `:core` `med/VisitSummary.kt`: `VisitSummary.build(SummaryInput) → SummaryReport` — medications with the dose-text
  timeline in effect (`timeline`), taken X of Y per medication with off ranges excluded (A-10, the range listed), dues
  still open not counted, unmarked listed neutrally, extras; weight from the trend (kg, %, weekly, the > 1 %/week line
  for ≥ 3 weeks); eating on complete days only (protein days, low days, logged days a week); water, walking, workouts
  (strength = GYM/HOME), steps; symptoms × days × strongest; tasks done/open; questions. Unknown = null, never 0.
  `med/VisitSummaryText.kt`: `SummaryStrings` (one function per line) and `VisitSummaryText.render`.
- Red: `VisitSummaryTest` did not compile (no `SummaryReport`, `VisitSummaryText`, `SummaryStrings`); then one case
  failed on a wrong count in the test itself (29.10–1.11 is 4 dues, fixed). Green: `VisitSummaryTest` 9/9 (empty range,
  no weights, a dose change mid-range, several medications + off week, fast-loss line, a range across Israel's DST
  fall-back, an open due, he + en goldens in `core/src/test/resources/visit-summary/`, invented data, reviewed);
  core 744/744.

### T567 Medication form and the medication screen
- `:core` `MedNameSuggestions` (NC-4: names only, prefix in any case, ≤ 4). Red: `MedNameSuggestionsTest` did not
  compile; green 3/3.
- App: `MedicationForm` (name + short list, form, schedule with weekday Sunday-first and time, the quiet-hours line,
  dose „כפי שהרופא רשם“ with „קליל שומר את המילים שלך כמו שהן“, instructions, leaflet link, start day, sites with
  arms off and the leaflet line; only name and dose required, nothing about the dose checked; free text fields follow
  their content's direction), `MedicationScreen` (medications with form · schedule, „<dose> · כפי שנרשם“, the
  timeline „מ-<day>: <text>“, „ערוך“ / „הסתיים“; ≤ 5 then the limit line; the last 12 doses with time, status and site
  in words; the last 8 sites; the walking bar; ended medications kept; the footer), `MedicationPlace` routes intro →
  empty state → form / screen, writes report through the Settings snackbar with Undo (`MedEvent`).
- Tests: `F47MedicationScreenTest` 4/4 (Hilt, through Settings: first medication in 3 taps + typing with the NC-4 pick;
  save refused without name/dose; a dose edit → timeline entry, Undo, the old dose row keeps its text; 5 → no sixth,
  „הסתיים“ keeps the medication and its dose), `F47MedicationFormTest` 2/2 (quiet-hours line; TalkBack names „ערוך
  Example injection“, the footer). F46 suites still green. Screenshots `med_form_*`, `med_screen_*` (8 each); Hebrew
  read at 100 and 200 % — first pass showed the history lines in LTR order and the dose field reversed; fixed (UI
  direction for composed lines, `byContent()` for typed fields) and re-read.

### T568 The Today card and dose answers
- `:core` `MedCard.of` (the card's lines: unmarked → due → answered today; the collapsed A-11 door with the next
  open dose; „הוסף תרופה“ when no live medication; off ranges never asked about), `MedCard.takenChoices` (the due time
  first, then yesterday / today at its clock time, never after now), `MedCard.otherTime`; `DoseSchedule.atClock`
  factored out of `dueOn`; `DoseMark.answeredOn`. Red: `MedCardTest` 8/8 failed on `TODO()` stubs; then 2 failed on
  the test's own 00:30 (that is the previous logical day — moved to after the 04:00 day start). Green 8/8; med 61/61.
- App: `MedCardViewModel` (Room + clock, refreshed on resume; answers through `MedicationRepository.answer`, one row
  per due, clears the medication's posted dose notification), `MedicationCard` + `medicationCardSlot` on Today (a
  slot right under the next step, only on today's page; null while the module is off, so Today is 1.7.0's), site
  chips (enabled sites, the suggestion chosen, a check on the chosen one), „לקחתי“ → „מתי לקחת?“ choices + „שעה
  אחרת“, „לא לקחתי“, the leaflet line and „פתח את העלון“; snackbar „נרשם · 13:00 · בטן ימין · בטל“ and „כבר סומן
  ב-…“. Medication screen: ⋮ › „רשום מנה נוספת“ dialog with „רק אם הרופא הורה כך“. `ModuleState` re-plans the dose
  alarms on every medication / dose row change.
- Tests: `F47DoseCardTest` 9/9 on the real Today (TodayRig): budget 1 (Taken, suggested site) and the answered line
  „Taken 13:00 · Next: Saturday“ + its Undo; budget 1+1 (another site), arms never offered; a second Taken refused
  („Already marked at 13:00“, one row); budget 2 for the unmarked dose (takenAt = the due time) with the leaflet line;
  „לא לקחתי“ 1 tap, no "missed"; next day the collapsed door; rotation keeps the open question and process death
  never doubles an answer; NextAction unchanged and the widget code never reads the module; module off → no card.
  Screenshots `med_card_*` (8, new); `med_screen_*` re-recorded (the row's ⋮). Hebrew read at 100 and 200 %.
  Module-off regression: the existing Today / Shell goldens verify unchanged.

### T569 Side effects and the care card
- `:core` `SideEffects.recent` (FR-RX32: the last 28 days, one row per symptom in enum order, each day's strongest).
  Red: `SymptomDotsTest` did not compile (no `recent`). Green 2/2. (`careCardDue` and `fluidsLine` came with T565.)
- App: `SideEffectWrites` (one chip write for both places; the care card's self-opening keys kept device-local in
  `DeviceLocalStore.careCardShown`, cleared by „מחק את נתוני הליווי“), `SideEffectChips` (chip → „קל · בינוני · חזק“,
  today's severity on the chip, „אחר“ needs a few words), `SymptomDots` (28 dots, size = severity, neutral colours,
  TalkBack text per row), `CareCardContent` / `CareCardSheet` (emergency block first, "soon — your doctor", surgery
  line, footer, sources, the leaflet link), `SideEffectSheet` for Today. Medication screen: „איך אתה מרגיש?“ with
  „מתי לפנות לעזרה“, chips and dots. The module's ⋮ gains „מתי לפנות לעזרה“. Today's card: ⋮ (care card, the module's
  place) and „איך אתה מרגיש?“ on every form including the collapsed door (A-11); the fluids line on the card and in
  the drinks sheet (`LocalFluidsLine`, false while off) after vomiting or diarrhea today.
- Tests: `F48SideEffectTest` 6/6 on the real Today (3 taps from Today; severe stomach pain opens the card once,
  emergency block above the doctor block, not again that day; diarrhea two days running; care card 2 taps from
  Today; fluids line that day only, the goal unchanged; Undo), `F48SideEffectChipsTest` 4/4 (Other needs words;
  2 taps and rotation keeps the open row; TalkBack dot text; the care card's words in he + en contain no diagnosis,
  "stop" or "skip" and carry the sources line), `F47MedicationScreenTest` +2 (2 taps on the screen, a stronger chip
  keeps one SEVERE row, dots shown; the care card from the module's ⋮ and the screen). Screenshots: `med_care_*`
  (8, new), `med_card_*` and `med_screen_*` re-recorded; Hebrew read.
- [D] F48 U2 (the architect reads the care card next to the leaflet sections it cites) stays for the architect.

### T570 Protein first and low-intake lines
- `:core` `ProteinGap` and `LowIntake` came with T565 (red/green there). T570 is the app side. Module off: the hero,
  the protein row and the close-day header stay 1.7.0's (`LocalMedHero` null, the sheet's `header` slot empty);
  checked by `F49_M1 module off` and by the Today/close-day goldens verifying unchanged.
- App: `MedCareSource` (his foods used ≥ 2 times in 28 days, not „אל תציע“, never ESTIMATE rows; the bank's
  protein-rich basics — at least a third of the portion's kcal from protein — marked „מהמאגר“; a chip logs the usual
  amount to the meal of now through `LibraryRepository.quickLog/quickLogBank` and Today's Undo bus; the day line
  today from the close-day time or yesterday the next morning; the repeated line once per 7 days, its day kept
  device-local). `MedCardViewModel.care` / `updateCare` / `logProtein` / `lowIntakeOn`. UI: `MedProtein.kt`
  (`MedHero`, `ProteinGapChips` under the ring outside its click, `LowIntakeText`, `LowIntakeHeader`); the hero's
  protein line reads „… — כדאי להתחיל בחלבון“ while nothing is logged today; the line sits at the card's foot and
  under the close-day sheet's summary.
- Red: `F49ProteinLowIntakeTest` first run 4/12 failed — the chips sat inside the ring's clickable box (merged into
  its TalkBack node; moved under the ring as their own item part), and the header check counted the card's line
  scrolled away. Green 12/12: G1 (15:30, 110 g missing, three own foods by protein, 1 tap → the meal of now at its
  usual amount, Undo offered), R1 (Undo → no entry, the chip back), B1 (kcal above target → none), M1 (one own +
  two bank chips „מהמאגר“, a dismissed food never), E2 (the hint before the first log, gone after it; targets
  unchanged), M1 module off, G2 (21:00, 700 kcal, every meal answered → the line on the card and in the sheet's
  header, no numbers, no praise), A-9 (dinner open → none), B2 (a pending photo → none), yesterday's line the next
  morning, M2 (3 of 7 → the repeated line once, not again within 7 days), E1 (FASTED: no day line, counts for 3 of 7).
- Screenshots: `med_protein_*` (8, new); Hebrew read (chips wrap at 200 %, names isolated).

### T571 Medical tasks
- `:core` `MedTasks.order` (FR-RX60: dated by date, then undated newest first, done at the bottom newest first, the
  last 10), `DEFAULT_REMIND_MIN` 09:00, `REPEAT_MONTHS` 1 · 3 · 6 · 12. Red: `MedTaskOrderTest` did not compile (no
  `TaskRow`, no `order`). Green 3/3 (order; the last 10 done; a monthly repeat from the 31st lands on the 28th).
- App: `MedTasksSection` on the medication screen (kind chips → the new task: optional title, date, reminder „ביום
  עצמו · יום לפני · 3 ימים לפני“ at 09:00 or another time, repeat; „הוסף“), rows with „בוצע“ (1 tap) and „פתח שוב“,
  TalkBack's line per row. `MedicationViewModel.saveTask / setTaskDone` (the snackbar line and Undo; a repeating
  task's next one comes from `MedicationRepository.nextRepeat`, shared with the notification's „בוצע“). Reminders
  are T563's; `ModuleState` now also re-plans on every task change.
- Tests: `F51MedTasksTest` 4/4 through Settings (G1 2 taps, the new undated task above the older one; G2 a dated
  follow-up with title, a day before at 09:00, every 3 months; M1 a repeating renewal done in 1 tap → the next 3 months
  on, Undo removes both; R1 a done task opens again). B1/B2/R1 of the notification stay in `F47DoseReminderTest ›
  FR-RX61`. Screenshots: `med_tasks_*` (8, new); Hebrew read.

### T572 The visit summary screen and sharing
- App only (the builder and renderer are T566's pure `:core`). `SummarySource` reads the range from Room on the phone
  (doses, timelines, off ranges, the trend, counted kcal/protein per day, complete and low days, water, walking weeks,
  workouts, steps, symptoms, tasks). `ResSummaryStrings` gives `:core` its words from he/en resources in the chosen
  language. `SummaryPdf`: A4, Rubik, `StaticLayout` per line (RTL for Hebrew), whole lines per page, the footer and
  „עמוד X מתוך Y“ on every page; `SummaryShare` shares text or the PDF through the FileProvider from `cache/summary/`
  (already swept after 24 h and on module off, T562/T566).
- `VisitSummaryScreen` on the medication screen („סיכום לביקור“): range chips 4 / 8 / 12 weeks / since the start,
  the language (the app's by default), optional name and questions (kept in `SavedStateHandle`), the page, „שתף
  כ-PDF“ / „שתף כטקסט“, the "Kalil sends nothing" note. Reached also from a follow-up / dietitian reminder's
  „הכן סיכום“ and from the week-4 line on Today's card (once; „פתח את הסיכום“ or „לא עכשיו“ hide it for good,
  device-local).
- No new `:core` logic (T566 was test-first). The UI tests came after the screen code: first run 4 red (E1
  `PdfDocument` "document is closed!" under Robolectric → `pageCount` split out of `write`; G1 the same; D1 a pending
  request skips the medication screen, as meant; I1 waited on the render instead of the kept choices). Green: F52 11/11 (G1 budget 2 from the medication screen to the share; the file only under `cache/summary/`;
  G2 the text share and the range/language; B1 no weight → „No weight data in this period“; I1 the choices survive a
  process death; E1 the 12-week golden makes several A4 pages; E2 paginate; R1 the 24 h sweep; D1 the pending
  request opens the screen; G3/M1/E3 the week-4 line). `F47DoseReminderTest › F52_D2`: „Prepare a summary“ on a
  follow-up reminder only, its intent carries the summary extra.
- Robolectric has no native `PdfDocument` (the write fails there), so G1 accepts the plain fallback („Couldn't make the
  file. Share as text instead.“) or the chooser; the real file is the owner's M-PDF. Page count is tested on the
  measured layout (`SummaryPdf.pageCount`, the same code path as `write`).
- Found while reading the Hebrew PNGs: „יום יום חמישי“ (the weekday name already says „יום“) → fixed; his questions
  and name are isolated so „Example question?“ keeps its own direction; the name/questions fields use the content's
  direction. The signed numbers already carry LRI…PDI (Robolectric's renderer draws them like `progress_weekly`, P7).
- Screenshots: `med_summary_*` (8, with the week-4 line), `med_summary_page_*` (8), `med_screen_*` (the new button).

### T573 Copy, names and docs
- `:core` `WhatsNew.items(general, module, moduleOn)` (P13: the module's items only while it is on). Red: the new
  `WhatsNewTest` case did not compile (no `items`). Green 3/3.
- What's new 1.8.0 (`whats_new_version` 1.8.0): one general item (walking minutes, NC-2 (a)) for everyone, and
  `whats_new_items_med` (the card and private reminders; the visit summary) shown only while the module is on (on
  Today after the update and in Settings › About). `TodayRound2FixesTest › FT2-07` now checks 1.8.0's items and that
  nothing about the module shows while it is off.
- `CopyLintTest`: `F47_U1 FR-RX71` (the banned phrases he + en, "missed"/„פספסת“/„החמצת“, and no "mg"/„מ״ג“ in any
  string) and `F47_U1 FR-RX72` (the module's names in both languages). Both were green on their first run — the copy
  already held the line; no red phase to record.
- A read of every module string (he + en): „למי שמקבל טיפול תרופתי…“ (was „לתומכי…“), the repeated low-intake line no
  longer says the doctor would "fit your treatment" („חשוב שהם ידעו“ / "they will want to know"), the fast-loss line
  without a literal % (StringParityTest caught `sum_fast_loss` and two plurals whose `one` forms skipped `%1$d`: the
  plurals now take the count last). Masculine Hebrew throughout.
- Docs: `docs/design-system.md` §O (P13, the red line, the card, chips, care card, summary page, tasks, the module's
  tap budgets) and the §10 `medication` row (v2.3); `ops/claude-review-prompt.md` FR-RX55; `ops/manual-tests.md`
  M-DOSE, M-WALK, M-PDF.
- Screenshots re-recorded: `med_modules_*_he` (the line), `med_protein_*` (the repeated line); Hebrew read.

### T574 QA F46–F52 and the gate
- Coverage: F46–F52 left PLANNED in `android/scripts/qa_coverage.py`; `--check` 703/703, 0 missing. New shapes:
  F46_E4, F46_G3, F46_I1, F46_U1 (×2, `F46FirstTimeTest`), F47_I1, F47_M2, F47_R1/R2, F49_I1, F51_B1/E2/I1/R1, F52_M2,
  F52_U1; eight mislabelled F46 test names corrected to the case they prove. [D] cases in `ops/manual-tests.md` › QA
  pass 1.8.0. The spec's SC-RX8 function table now names the real test classes (rows unchanged).
- `:core` F52_M2 (an ended medication says „הסתיים ב-…“ in the summary): red — did not compile (`endedDay`,
  `SummaryStrings.ended`); green `VisitSummaryTest` 10/10.
- Gate step 1 found two real faults, both fixed: `BackupSchedulerTest › backup trigger watches every Room table` was
  red — a medication change did not schedule the debounced folder backup (only the daily run). Now
  `TABLES = REPO_TABLES + MedTables.ALL`; the sync push watches `REPO_TABLES` only (FR-RX52). `PersonaFixturesTest`
  was red since T560 (fixtures still format 3 / schema 4): regenerated (format 4, schema 5, empty module arrays).
  Lint `LocalContextConfigurationRead` in `MedScreenshotTest` fixed.
- The switch's line moved into the switch row (`LabeledSwitch(supporting=)`, one TalkBack stop); `med_modules_*` and
  `med_protein_*` re-recorded, Hebrew read.
- First-time audit: 0 S1/S2 (one S3 kept, see questions). Privacy audit: a module-full database dumped through the
  repo export, the snapshot, the crash and diagnostics reports — no module key or fixture name.
- Gate: (1) green — core 762/0, app 1667/0 (1 skipped), ktlint/detekt/lint clean; (2) buildSrc 18/0; (3) APK built;
  7 Roborazzi images fail only in the full run, pre-existing (the same 7 fail on the untouched 009 base 0f651f8),
  green when the screenshot classes run alone; (4) coverage 703/703. Report: `ops/qa/report-v1.8.0.md`.

### T575 fixes
Fresh review R1–R7 (`docs/reviews/2026-12-03_009-code-review.md`) and EGM drift D9-01…D9-23
(`docs/reviews/2026-12-03_009_DRIFT_REPORT.md`). Every code fix test-first: red seen (a revert of the fix, or the
`:core` stub), then green. Format: id → test → commit.
- R1 (S2) → `F47DoseReminderTest › R1 a Later that comes due with another medication's dose - both are posted (A-3)`
  (red: only the Later posted; `fireDose` now posts the armed minute's dues plus the snoozed medication) → 4378c85.
- R2 / D9-10 (S2) → `:core MedReminderRulesTest › R2 a task Tomorrow…` (`MedTasks.tomorrow`: quiet → quiet end),
  `F47DoseReminderTest › R2 Tomorrow tapped in quiet hours…` and `› D9-10 a task reminder delivered late inside quiet
  hours is held to quiet end…` (`fireTasks` re-arms to quiet end instead of posting into the gate's Drop) → 4378c85.
- R3 / D9-02 (S2) → `F47DoseReminderTest › R3 two tasks in the same old id bucket…`, `NotificationIdsTest` (a task's
  intents carry `kalil-med-task:<id>` as data; each task posts under its own tag `med-task:<id>` with id 8150) →
  4378c85.
- R4 / D9-03 → `F47DoseReminderTest › R4 no follow-up while a Later is pending past it` (planned and at fire) → 4378c85.
- D9-04 → `:core MedCareRulesTest › D9-04 yesterday's line only the next morning…` (day start until 12:00) → 4378c85.
- D9-08 → `F47DoseReminderTest › D9-08 Prepare a summary only on the reminder the day before the visit`; F52_D2 also
  checks the offer is recorded in `med_settings.summaryOffers` (`task:<id>`, once) → 4378c85.
- D9-22 (A-3, A-2) → `F47DoseReminderTest › A-3 08_00 and 20_00 - both arm in turn`, `› A-3 a task at 09_00 after a
  missed 08_00 dose - the dose still catches up`, `› A-2 a dose answered in one zone - after a zone change no reminder
  for that due` (green at once: coverage, no code change) → 4378c85.
- R5 / D9-11 → `F46ModuleOfferTest › R5 A-13 a folder connected before the GitHub restore - offered, kept until
  answered, module back` and `› R5 A-13 No is an answer - never asked again` (red on the old view model: no offer).
  Backups now checks on open when a folder is set; it looks for the newest folder file that *carries* the module
  (this phone's own later backups never hide it); the flag clears only on his answer or when nothing is there →
  c63f621.
- R7 / D9-09 → `F46PrivacyTest › R7 a crash report also masks instructions, notes and task titles - and before the
  first Room read` (red with the in-memory set only). `MedNames` now holds every module text (names, dose texts and
  changes, instructions, leaflet links, dose/side-effect notes, task titles/notes), saved to
  `noBackupFilesDir/med-names.json` and read synchronously in `Application.onCreate`; delete removes the file →
  c63f621.
- D9-05 → `F52VisitSummaryTest › D9-05 the default range - since the start, then since the last shared summary…`
  (`SummaryRange.SINCE_LAST` default; sharing writes `lastSummaryTo`; the chip „מאז הסיכום הקודם“ shows once one was
  shared) and `F52Week4CardTest › F52_G2…` (the week-4 „once“ is `week4` in `med_settings.summaryOffers`, backed up;
  the device-local flag is gone). No schema change: both columns existed in schema 5 → c63f621.
- D9-06 → `CopyLintTest › F47_U1…` now checks the `med_feel` / `med_feel_title` keys (red: "How do you feel?");
  en label „How are you feeling?“ → c63f621.
- D9-22 (A-5, F52 R1) → `F46ModuleStateTest › A-5 a Replace restore with module rows on a phone that never touched
  the switch - channel and dose post`, `F52VisitSummaryTest › F52_R1 module off - the summary files are removed at
  once and are never in a backup file` (green at once: coverage) → c63f621.
- D9-07 → `F47MedicationScreenTest › D9-07 FR-RX13 a dose's taken-at time and note are edited from the history…` (red:
  no edit). History rows open a bottom sheet (day chips today/yesterday, time picker, note ≤ 200, no future time);
  `MedicationRepository.editDose` re-derives the logical day and returns an Undo. A sheet, not a dialog: an
  AlertDialog with a text field never idles under Robolectric → 1f89267.
- D9-01 → `F46ModuleStateTest › D9-01 every entry point asks the gate in the app code…` (red at c63f621: no entry
  asked `ModuleGate.visible`) and `F49ProteinLowIntakeTest › D9-01 module off after data - every Today entry point of
  the gate is hidden` (an exhaustive `when` over `ModuleEntry`). The hub place, Today card, week-4 offer, protein
  chips/first, low-intake line, fluids line, walking bar, What's new line and notifications now ask the gate; the
  hollow assertion of F46_B1 is gone → 1f89267.
- Docs (no code): D9-12 (amendments folded into spec FR-RX06/08/10/12/13/14/15/17, plan §1/§4/§5/§6, tasks), D9-13
  (spec status "Approved (owner answered 2026-12-03)", D-82/83/85 and the spec's decision lines no longer "pending"),
  D9-14 (the code's safer copy quoted in FR-RX02/RX24/RX44 and QA F52 B2), D9-15 (FR-RX20 = the hero's protein line),
  D9-16 (QA F49 G1 „חסרים עוד 100“), D9-17 (FR-RX30 + QA F48 M1: higher severity by the writer, merge
  last-writer-wins), R6 / D9-18 (walking goal kept; A-15 (b), SC-RX1 and QA F46 M1 list the WALK reminder's
  `walkGoal`/`walkGoalWeek`), D9-19 (FR-RX44 §4: a ≥ 3-week trend span), D9-20 (design-system §O: 28-day dots), D9-21
  (plan: no `DataMutex`, the real file map, no `Adherence`, 48 pt margins), D9-23 (QA report and `qa_coverage.py`:
  "removed from PLANNED"); FR-RX13/23/44/46/54/61 describe the T575 code; questions [T575] → 1d92168.
- Part B (the 7 images red only in a full `verifyRoborazziDebug`: claude_feed, claude_meal_update, components_fab,
  edit_entry, today_selection, review_proposed, my_foods_amount; pre-existing on 0f651f8) →
  `ComposeDispatcherResetTest › a lost dispatch - the queued work never runs until the dispatcher is restarted` (red
  without the fix). Root cause, proven with a probe in the full run: Compose's process-wide `AndroidUiDispatcher.Main`
  had both `scheduledTrampolineDispatch` and `scheduledFrameDispatch` true and a queue of 1–1,162 tasks that never ran,
  and `GlobalSnapshotManager.sent` stayed true (all false when the classes run alone). An earlier test in the same JVM
  ended with the dispatcher's Handler message queued; Robolectric's main-looper reset dropped it, so the dispatcher
  never posted again and global-snapshot writes made outside composition (`onTextLayout`'s „Show more“, a sheet's show
  animation, a remembered selection) never recomposed before a bare `captureRoboImage` (compose test rules send the
  apply notifications themselves, so only the screenshots showed it). Fix in test code: `captureMatrix` calls
  `restartComposeMainDispatcher()` before each capture (after idling, a dispatch still marked as scheduled was lost →
  clear both flags and dispatch once, which re-posts and drains the queue). No golden re-recorded for it, no threshold
  or exclusion; the full verify is green. The med goldens re-recorded only for D9-06 („How are you feeling?“, 8 en
  images) → fd65f91.
- T575 gate (fresh, after fd65f91): `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks` green
  — core 764/764, app 1686 run (1 skipped), 0 failed; `-p buildSrc test` 18/18; `:app:verifyRoborazziDebug
  :app:assembleDebug` green (full run, every golden matches); `qa_coverage.py --check` 703/703, 0 planned.
  `FROZEN_V5_SHA256` and the version are left to the architect.

### T575 Release — v1.8.0 (2026-12-03)
- Fresh code review (`docs/reviews/2026-12-03_009-code-review.md`, R1–R7, no S1) and EGM drift report
  (`docs/reviews/2026-12-03_009_DRIFT_REPORT.md`, D9-01…D9-23, no S1) — all fixed test-first, see "T575 fixes" above.
- Screenshot gate: the 7 full-run-only failures (also on the 009 base) came from Compose's JVM-wide
  `AndroidUiDispatcher.Main` left "scheduled" after a looper reset; `captureMatrix` restarts it before each capture
  (`ComposeDispatcherResetTest`). No golden changed for it.
- `FROZEN_V5_SHA256` 9e9af540…7d5159 set (`MigrationTest › v5_schemaIsFrozen…`); 3.json, 4.json, FROZEN_V3/V4 untouched.
- Gate (fix agent, final): core 764, app 1686 (1 skipped, 0 failed), lint/ktlint/detekt clean, buildSrc 18/18,
  Roborazzi verify + assembleDebug green, qa_coverage 703/703. After the freeze: ktlint, detekt, MigrationTest green.
- Release (D-50, local): `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=112` → `app.kalil.beta` 1.8.0-beta.112, versionCode
  10800112, cert SHA-256 3f247ba3…11684 (fixed key), smoke OK (19.6 MB), `assets/food-bank.json` present, sha256
  41f7f37068b95ab7a88d57621ad2665067c1c81251365faf637562ca5ae4b16d. Next run number 113.
- Owner on the phone: M-DOSE, M-WALK, M-PDF, F47 U2, F50 U2, F52 U2 (`ops/manual-tests.md` › QA pass 1.8.0). Install over
  1.7.0 — schema 4 → 5 and backups move to format 4 by themselves.

## v1.8.1 (010)
Launch readiness (specs/010-launch-readiness, T580–T595; T596 release by the architect). Amendments A-1…A-30 bind.
Red/green lines per task below; docs/workflow parts are exempt from regression-first (A-29) and log a concrete check.

### Owner actions (v1.8.1)
1. **Create the release key** on your own computer: `ops/create-signing-key.sh` (needs JDK keytool + `gh` logged in).
   It creates `~/kalil-signing/` and sets the 4 Actions secrets (`KALIL_KEYSTORE_B64`, `KALIL_KEYSTORE_PASSWORD`,
   `KALIL_KEY_ALIAS`, `KALIL_KEY_PASSWORD`). Back up `~/kalil-signing/` to your password manager. Never paste the key
   or its passwords into a chat. The certificate subject is now just `CN=Kalil` (A-3).
2. **Publish the public app** once 1.8.1 is on main: GitHub › Actions › release › Run workflow (branch main). It creates
   the tag `v1.8.1` itself, refuses the public debug key, uploads `kalil.apk` + SHA-256 and marks it Latest.
3. **Turn on private vulnerability reporting:** GitHub › Settings › Security (Code security) › Private vulnerability
   reporting › Enable. SECURITY.md already points there (checked 2026-12-03: `{"enabled":false}`); until then
   SECURITY.md and the issue chooser offer a no-details "Security contact request" issue as the fallback (T595).
4. **Approve the GitHub release cleanup** (list below, T581): reply "approved" and the old debug-signed `beta-*` /
   `alpha-*` releases are deleted; nothing is deleted before that.
5. **Move your data once** from Kalil beta to Kalil: `ops/install-guide.md` › "Moving from beta to Kalil".
6. **Your personal Claude instructions** (T582): the bundled instructions are generic now; paste your personal
   version (handed to you separately, not in the repo) into your own Claude Project / skill.
7. **Your private context note** (T595, NC-6 (a)): the personal lines removed from CLAUDE.md, the product brief and
   the skills are in one private file handed to you with this report (not committed). Keep it outside the repo.
8. **`downloads` branch README.txt** still says "local release (D-50)" and links `kalil-beta.apk` (K-38): T596
   replaces it with one normal commit (A-15) — this builder never touches other branches.

### T580 Public channel with a private key (FR-L01, A-1…A-4, A-17, A-23)
- Workflow/docs part exempt from regression-first (A-29). Checks: `release.yml` now `workflow_dispatch` only (main),
  reads `version.properties`, refuses an existing `v<version>` tag (`git ls-remote`), refuses missing secrets and a
  missing CHANGELOG section, tests, builds `assembleRelease`, `apksigner verify --print-certs` FAILS the job when the
  cert SHA-256 is 3f247ba3…11684 (D-43 debug key), smoke-tests, creates + pushes the tag itself, publishes `kalil.apk`
  (fixed name), `kalil.apk.sha256`, `kalil-<v>.apk`, `kalil-<v>.apk.sha256`, the mapping, `--latest`, notes = the
  CHANGELOG section (awk checked on 1.8.0). `beta-build.yml`: no `push` trigger, `--prerelease --latest=false`, no fixed
  `kalil-beta.apk`. `dev-build.yml`: no release at all (no `alpha-*`, no `dev-*`), debug APK as a 2-day artifact,
  `contents: read`. All four YAML files parse. `grep kalil-beta.apk .github/` → none.
- `ops/create-signing-key.sh`: `-dname "CN=Kalil"` (A-3), last line → Actions › release › Run workflow; `bash -n` ok.
- `ops/install-guide.md` § "Moving from beta to Kalil" (A-17: what doesn't move — permissions, token, photo sharing,
  Health Connect, widgets).
- Fixture (green at once, coverage): `T580MoveToPublicAppTest › T580 A-17 a folder holding only the beta's latest file is
  found and restored by the public app` 1/1.
- README/SECURITY download links: swapped in T596 (A-4), see ops/questions.md [T580]. SC-L1 apksigner check runs in
  `release.yml` and in T596 (A-4).
- A-1 (1): this commit is pushed WITHOUT `[skip ci]` so `ci.yml` runs once on the public repo; result below.

### T581 GitHub releases (read-only listing, 2026-12-03, `gh api repos/tomerar/kalil/releases`) — waiting for the owner's OK
15 releases, all signed with the public debug key (D-43); `releases/latest` = `beta-1.1.0.8` (November, can't install
over 1.8.0). **Proposed cleanup (A-15), only after the owner says "approved":** delete all 15 (`DELETE
/repos/tomerar/kalil/releases/{id}` + their tags `beta-*`/`alpha-*`); on the `downloads` branch one normal commit
removes `kalil-beta.apk` and points README.txt to Releases › Latest (never force). After the owner's Run workflow,
`v1.8.1` is the only release and is Latest. Nothing was deleted or edited.

| Tag | Type | Created | Assets |
|---|---|---|---|
| `beta-1.1.0.8` | release (Latest) | 2026-11-08 | kalil-beta-1.1.0.8-mapping.txt, kalil-beta-1.1.0.8.apk, kalil-beta.apk |
| `beta-1.0.2.7` | release | 2026-11-08 | kalil-beta-1.0.2.7-mapping.txt, kalil-beta-1.0.2.7.apk, kalil-beta.apk |
| `beta-1.0.1.6` | release | 2026-11-08 | kalil-beta-1.0.1.6-mapping.txt, kalil-beta-1.0.1.6.apk, kalil-beta.apk |
| `beta-1.0.0.5` | release | 2026-11-08 | kalil-beta-1.0.0.5-mapping.txt, kalil-beta-1.0.0.5.apk, kalil-beta.apk |
| `beta-0.10.0.4` | release | 2026-11-08 | kalil-beta-0.10.0.4-mapping.txt, kalil-beta-0.10.0.4.apk, kalil-beta.apk |
| `alpha-31` | pre-release | 2026-11-08 | kalil-alpha-1.1.0.31.apk |
| `alpha-30` | pre-release | 2026-11-08 | kalil-alpha-1.0.2.30.apk |
| `alpha-29` | pre-release | 2026-11-08 | kalil-alpha-1.0.2.29.apk |
| `alpha-28` | pre-release | 2026-11-08 | kalil-alpha-1.0.2.28.apk |
| `alpha-27` | pre-release | 2026-11-08 | kalil-alpha-1.0.1.27.apk |
| `alpha-26` | pre-release | 2026-11-08 | kalil-alpha-1.0.1.26.apk |
| `alpha-25` | pre-release | 2026-11-08 | kalil-alpha-1.0.0.25.apk |
| `alpha-24` | pre-release | 2026-11-08 | kalil-alpha-0.10.0.24.apk |
| `alpha-22` | pre-release | 2026-11-08 | kalil-alpha-0.9.0.22.apk |
| `alpha-21` | pre-release | 2026-11-08 | kalil-alpha-0.9.0.21.apk |

### T581 One update link (FR-L02, A-15)
- Red: `T581UpdateLinkTest › T581 the update link is the Latest release page of the public repo` and `… the Claude
  screen and the backup and restore screens use the same constant` — compile error on 1.8.0 (`SystemIntents.UPDATE_URL`
  didn't exist; two string copies).
- Fix: `SystemIntents.UPDATE_URL = "https://github.com/tomerar/kalil/releases/latest"`; `updateKalil()` and
  `ClaudeApp.UPDATE_URL` (`openUpdate`) use it. Green 2/2 + `F13UpdateFlowTest`.
- Release cleanup: listed above (read-only); waits for the owner's OK (Owner actions 4).
- T580 A-1 (1) result: 41f8214 was pushed alone without `[skip ci]`; GitHub created **no** workflow run for it (`GET
  /commits/41f8214/check-runs` → 0; newest run on the branch is still 2026-11-30, failed with 0 steps; the
  `/actions/permissions` path is blocked by this session's proxy, so the reason — billing or Actions disabled — can't be
  read here). → question for the owner (reported to the architect, A-1): enable Actions billing at a $0 limit, or build
  and sign on his computer (`KALIL_CHANNEL=release ./gradlew :app:assembleRelease` + the 4 env vars).

### T582 Generic bundled Claude instructions (FR-L10, A-30)
- Red: `ClaudeInstructionsTest › T582 FR-L10 the bundled instructions are generic - no owner name, city or account` and
  `… owner text in SKILL_md fails the build` (compile error: no `CLAUDE_INSTRUCTIONS_BANNED`; the 1.8.0 text says
  "Tomer … (Hebrew UI, Bangkok time)" and "One short Hebrew line").
- Fix: `skills/kalil-meal/SKILL.md` speaks of "the user" (they/their), "Reply in the language the user writes in; `name`
  in that language (add `nameEn` when it isn't English)"; `time: null` = when shared, in their time zone; Hebrew-only
  quoted user phrases in the compact parts replaced by neutral ones (examples keep their Hebrew meals). The generator
  `require`s none of `Tomer`, `טומר`, `Bangkok`, `tomerar` (case-insensitive) → the app build fails on owner text.
  The 6,000-char limit held (trimmed wording). Golden updated (header `KALIL-INSTRUCTIONS vad5556a1`, still the first
  line; no runtime injection). Green: `-p buildSrc test` 20/20.
- The owner's 1.8.0 personal SKILL.md is handed to the architect outside the repo (scratchpad
  `owner-private-context.md`); A-30: his installed skill copy changes too — tell him before merge.

### T583 No alarm storm when notifications can't show (FR-L30, K-4, SC-L3, A-5, A-6)
- Red (1.8.0 code, new tests): `F56NotificationsDeniedTest › F56_G1 … POST_NOTIFICATIONS denied (API 33+) - no alarm
  storm` and `… notifications switched off for Kalil (API 29-32 check)` → "expected to be at most: 24 but was: 300"
  (the harness stops at 300 firings; the water pace re-armed `now + 1 s` because a skipped post recorded nothing);
  `F56_B1 … only the water channel turned off` → water was armed. `T583MinGapTest` (core) → compile error (no
  `AlarmPlan.MIN_GAP_MS`).
- Fix (A-5 all three): (1) `NotifyAccess` maps each reminder channel to its Android channel; `AlarmCoordinator`
  doesn't arm a channel that can't show (app off, permission denied, channel or group set to none) — like a channel
  that is off; (2) the water pace records its nudge whether or not the post was shown (`ReminderScheduler`); (3)
  `AlarmPlan.MIN_GAP_MS` = 60 s after the channel's own last firing (reminder channels only). A-6: `MainActivity
  .onResume` → `recomputeIfNotifyChanged()` (one recompute only when what can show changed); the receiver also listens
  to `APP_BLOCK_STATE_CHANGED` and the two channel/group block broadcasts.
- Harness: 24 h of real coordinator firings on the fake clock (`FakeAlarms`/`ShadowAlarmManager`: next alarm → move
  the clock → `dispatching` + `deliver`). API 29 = `areNotificationsEnabled` off (only the API 36 jar is offline). A-5's
  "life-mode Drop" for water doesn't exist (life modes never drop water) → Sick mode case + `F56_E2` (an alarm armed
  before a revoke records its attempt; the next is ≥ 60 min away).
- Green: F56 6/6, `T583MinGapTest` 3/3. Full run: 1696 app tests, the expected FR-L30 changes in 5 older tests
  (F02 ×3, F06_B2, T418 F27_G2 — they now grant POST_NOTIFICATIONS, as the other reminder tests do; F06_B2 renamed
  "…not re-armed until they are back" and asserts the re-arm on grant). `F37AddFoodBudgetTest › F37_G1` failed once
  under load and passed alone (load-flaky).

### T584 Night dose times and a med „אחר כך“ across 04:00 (FR-L40, FR-L41, K-2, K-12, NC-4 (a), A-10, A-13)
- Red (1.8.0 code): `T584NightDoseTest` 7/8 failed — e.g. `FR-L40 weekly Thursday 01_30 rings on Thursday 01_30, not
  Friday` (rang Friday 01:30), `FR-L40 daily 02_00 - a morning answer is for last night's dose, never tonight's` (the
  07:00 card offered tonight's due), DST IL/NY, the card at Wednesday 23:00. `A-10 daily plans keep their 1_8_0
  instants and ids` passed on 1.8.0 too (by design). `F47DoseReminderTest › T584 A-13 FR-L41 a Later at 03_40 on a
  02_00 dose rings at 04_10 and answers that night's due` failed (the Later died at the day start).
- Fix (`:core`): weekly dues are the calendar day he chose (`calendarAt`); daily keep `atClock` (same instants, same
  ids). The card asks about today's due only from 12 h before it (`ANSWER_AHEAD_MIN`), otherwise the nearest past due;
  unmarked lasts until the next due is asked about (never before the due's logical day ends). `LOOK_AHEAD_DAYS` 9 → 10
  (a night due's logical day is the day before — the next weekly due was out of reach). `MedCard`: the answered line
  uses the due's logical day; taken choices skip a day whose clock time is the due itself. A-13: a MED_DOSE snooze
  lives across the day start (`AlarmPlan.channelSlot`, `AlarmCoordinator` lives/afterPlan) and answers its own due.
- A-10: no matching rule needed — weekly ids already carry the weekday he chose (`dose-<m>-<Thursday>`); only the
  instant moves (Friday 01:30 → Thursday 01:30), so 1.8.0 rows keep matching their due (logged in questions.md).
- UI: the Due line of a dose on another calendar day says the day („חמישי · 01:30 · <name>“, new
  `med_card_due_day`/`_cd` en+iw; same isolation as `med_card_due`: `ltr(time)`, `isolate(name)`); „הבא:“ uses the
  dose's calendar day. No screenshot shows a night dose (the seeded doses are daytime); the Hebrew string was read.
- Tests changed for the 12 h rule: `MedCardTest` F47_G1 (06:30, not 04:30) and F47_B3 (06:00), `MedModelTest` F47_B3
  (`until` = next due − 12 h). Green: `:core:test` 780/780; app med suites (`app.kalil.ui.med.*`, `app.kalil.med.*`,
  F46*) green.

### T585 First dose, „רשום מנה שלקחתי“, time choices (FR-L42, FR-L43, K-9, K-16, A-11)
- Red (1.8.0): `T585FirstDoseTest` (core, 7 tests: F53_G1/E1/M1/B1/R1/B2) and `F53FirstDoseTest` (app, Hebrew, 4
  tests) — compile errors (no `FirstDose`, no `answerFirst`, no `med_first`/`med_log_taken`/`med_extra_time`).
- Fix: `:core` `FirstDose.question` (daily: today's passed due; weekly: today and the 6 days before — the same weekday
  a week ago is not asked), `latest` (the last week, start day relaxed), `takenAtFor` (another time: due − 12 h … now,
  nearest the due), `acceptsTakenAt`, `startDayFor`. `MedicationRepository.answerFirst`: one transaction — a due
  before `startDay` moves `startDay` (and the first dose-text entry) back to it, then the scheduled answer
  (`DoseIds.scheduled`, never EXTRA); one Undo restores both (A-11). `MedicationViewModel`: asked once right after a
  NEW medication is saved; `FirstDoseDialog` „כבר לקחת את המנה של <יום>?“ — „כן, ב-09:00“ / „כן, בשעה אחרת“ (time
  picker) / „עדיין לא“ (writes nothing). Empty history → „רשום מנה שלקחתי“ per scheduled medication (same dialog,
  latest due). Today's Due line: „נלקח“ + „שעה אחרת“ at any time. Extra dose: „שעה: עכשיו“ by default, or a clock
  time (today, or yesterday when still ahead). Never a dose amount (D-80).
- UI checks: 48 dp on every new button, TalkBack label on „רשום מנה שלקחתי“ (names the medication), name `isolate`d,
  time `ltr`. Screenshots `med_card_*` re-recorded (the Due line's new „שעה אחרת“): read `med_card_light_he_100pct`
  and `med_card_dark_he_200pct` at native size — RTL order right (נלקח first on the right), nothing clipped at 200 %,
  dark contrast fine. The dialog itself is not in the matrix (a dialog window); its Hebrew text is asserted in F53.
- Green: core med 100 %, `F53FirstDoseTest` 4/4 (Hebrew, per keystroke), `F47MedicationScreenTest` 7/7, all
  `app.kalil.ui.med.*` + `app.kalil.med.*`.

### T586 Schedule timeline (FR-L44, K-10, A-12)
- Tolerance check first (A-12): 1.8.0's `DoseChanges` (frozen copy in `T586ScheduleTimelineTest`) uses
  `ignoreUnknownKeys` and drops rows without a text → schedule rows go in the same column with no `text`.
- Red: `T586ScheduleTimelineTest` (core, 5: `A-12 1_8_0's parser reads the new JSON and returns exactly the dose-text
  rows`, `… text-only JSON is byte-identical to 1_8_0's`, the first-change rule, `past dues use the plan in force each
  day`, `the visit summary counts a Thursday answered before the change - n of n, no extra`) and
  `T586ScheduleChangeRepoTest` (app, 2) — compile errors on 1.8.0 (no `ScheduleChange`, `decodeSchedules`,
  `ScheduleTimeline`); on 1.8.0 a moved weekday made the old Thursdays "unmarked Mondays + extras".
- Fix: `ScheduleChange` rows `{fromDay, schedule, weekday, timeMin}` (no text; nulls are not written, so text-only JSON
  is byte-identical → backup goldens unchanged); `DoseChanges.decodeSchedules`, `encode(texts, schedules)`,
  `withTexts` (every re-encode keeps them: the dose-text timeline, A-11's start-day move). `ScheduleTimeline.append`:
  first change = the old plan from `startDay` + the new one from today; same-day change replaces; no past → nothing.
  `ScheduleTimeline.dues` (the plan in force per day) feeds `VisitSummary` (`SummaryMedInput.schedules`). The card and
  reminders keep the current plan.
- Green: `:core:test` all, `T586ScheduleChangeRepoTest` 2/2, `app.kalil.ui.med.*`, `app.kalil.med.*`,
  `app.kalil.backup.*` (goldens byte-identical).

### T587 Idempotent task done, med copy, Undo of the end (FR-L45, FR-L46, K-14, K-15, A-20)
- Red (1.8.0 logic): `T587TaskAndUndoTest` 3/3 failed — `FR-L45 done twice from the notification - one done stamp,
  one next repeat` (a second „בוצע“ re-stamped and created a second repeat), `A-20 save A, end A, save B, undo the end
  - distinct notification slots` (both live on slot 0), `A-20 with 5 active the undone end keeps the medication ended
  and says so` (a 6th active medication).
- Fix: `MedActions.taskDone` returns early (cancels the notification) when the task is already done;
  `MedicationRepository.setDone` writes nothing when the task is already in the asked state; the app's „בוצע“ cancels
  the task's notification (`MedicationViewModel.setTaskDone`). A-20: `undo` re-checks a medication that comes back
  active — a live one on its slot → the lowest free slot; 5 active → it stays ended, `undo` returns false and Settings
  shows `med_undo_kept_ended` („כבר יש 5 תרופות פעילות — התרופה נשארה בסיום טיפול.“).
- Copy (FR-L46, iw + en): „שנה“ → „שינוי תאריך“; „הסתיים“ button → „סיום טיפול“ (+ its TalkBack label, the snack, the
  5-limit line); „%1$s מ%2$s“ → „%1$s של %2$s“. Re-read every `med_` string: „מנות“ (doses / food portions) →
  „מנות שנרשמו“; the rest reads unambiguously (verbs are imperatives on buttons, nouns on titles).
- Screenshots re-recorded (`med_form_*`, `med_screen_*`, `med_card_he_*`); read `med_screen_light_he_100pct` at native
  size: „סיום טיפול“ fits its 48 dp button, RTL order right.
- Green: T587 3/3, `app.kalil.ui.med.*`, `app.kalil.med.*`, F46* (F47 tests updated to the new English copy).

### T588 The floor rule, the floor setting, adaptive window (FR-L20, FR-L22, K-7, K-19, SC-L5, A-7, A-8, A-9, D-91)
- Constitution IV 1.3.0 and D-91 were already in place (architect, before T588), so A-7's "amend first" held.
- Red: `T588SafeTargetTest` (core) — compile error on 1.8.0 (no `SafeTarget`, no `TargetResult.atMaintenance`); in
  1.8.0 terms SC-L5 gave 1,500 for a woman whose TDEE is 1,172 (a "loss" target that makes her gain), and
  `A-9 FR-L22 two weigh-ins one day apart` returned `Updated` (span 1 day). `T588FloorSettingTest` (app) — compile
  error (no `floorKcal`/`FloorChanged`).
- Fix (`:core`): `SafeTarget.of(raw, floor, maintenance)` = `min(max(raw, floor), maintenance)`, with `atMaintenance`
  (the kind line) — used by `TargetCalculator.compute`, `AdaptiveTdee.safeTarget`, `DayTarget.kcal` (new
  `maintenanceKcal`: the weekly estimate in effect, else the formula's TDEE). The cap only in LOSS mode (D-91 says
  LOSS; maintenance mode keeps `max(estimate, floor)`). `SafeTarget.defaultFloor` = max(1,200, BMR) rounded to 50 in
  1,000–3,000, used ONLY when setup creates a new profile (A-8: `editExisting`, restore and the model default 1,500
  untouched). A-9: the span is between two real weigh-ins (not interpolated, not outliers) ≥ 7 days apart, else
  `NotEnoughData`; the pace exception (`PACE`) unchanged. A-8: `LowIntake.threshold` uses the floor clamped to
  1,200–1,500 (1.8.0's 900 at 1,500; 720 at 1,000; 900 at 2,000).
- UI: Settings › My goal (the setup's goal step when editing): „מינימום קלוריות ביום“ with −/+ (48 dp, TalkBack
  labels), steps of 50, the warning always shown, and under 1,200 a second warning dialog („כן, לשנות“ / „ביטול“).
  The target card shows the kind line when the floor ≥ maintenance (`setup_target_at_maintenance`). iw + en.
- Tests changed on purpose: `F01OnboardingFlowTest › F01_E1` (floor 1,300 for that body, was 1,500) and `F01_E2`
  (1,850). `F02RestoreRearmTest › F02_R3` failed twice under load (a virtual 5 s `withTimeout` around a restore that
  runs on Room's threads) and passed alone → waits in real time now (10 s).
- Green: `:core:test` (T588 11/11), `T588FloorSettingTest` 2/2, `app.kalil.qa.*`, target/domain/onboarding/med
  suites, `verifyRoborazziDebug` (screenshots unchanged: no screenshot shows My goal's editing state).

### T589 The goal against height and the age note (FR-L21, K-8, NC-3)
- Red: `T589GoalCheckTest` (core) and `T589GoalWarningTest` (app) — compile errors on 1.8.0 (no `GoalCheck`, no
  `lowGoalAsk`/`LowGoalConfirmed`/`minor`); 1.8.0 saved a goal at BMI 18 silently.
- Fix: `:core` `GoalCheck` (BMI, `lowGoal` < 18.5, `minor` < 18). Setup and My goal (the same goal step): saving a
  goal under BMI 18.5 opens „היעד הזה מתחת למשקל תקין לגובה שלך“ (a doctor or dietitian suggested) with „לשנות את
  היעד“ / „לשמור בכל זאת“ — one extra confirmation, never silent, never blocked; changing the goal or height asks
  again. Under 18 a kind note on the goal step. iw + en, 48 dp buttons.
- Green: core target 13/13, `T589GoalWarningTest` 2/2, F01 onboarding, F12 goal edit, T588, onboarding UI suites.

### T590 Private-repo check before sync (FR-L12, K-6, A-18)
- Red: `SyncServiceTest › T590 FR-L12 a public repo - nothing is sent, the plain-words error` (and the private and
  A-18 outcome tests) — compile errors on 1.8.0 (no `ERROR_REPO_PUBLIC`, the fake had no `GET /repos/o/r`); 1.8.0
  pushed to any repo the token could write, public or not.
- Fix: `GitHubClient.isPrivate()` (`GET /repos/{repo}`, Metadata:read only). `SyncService.push` checks it before
  anything else, and `pull` checks it when a writing step (the outbox clean-up commit) would run; read-only pulls and
  restore-from-GitHub reads aren't gated (A-18). Outcomes: private → go on; public → nothing sent, `repo_public` →
  „התיקייה ב-GitHub ציבורית, ולכן קליל לא שלח אליה כלום…“ with the next step; 404 → `repo_not_found`; 401/403 →
  token; network/5xx → retry, never "public". `FakeGitHub` answers the repo call (private/public/404).
- Green: `app.kalil.sync.*` (3 new), F07, F28, F02, F04 flows.

### T591 Sync copy, PRIVACY.md, photo default for new installs (FR-L11, FR-L50, K-26, K-18, NC-5, A-16, A-19)
- Red: `T591PhotoDefaultTest` (4) — compile error on 1.8.0 (no `pinPhotoDefault`); 1.8.0 read an absent
  `share_photos_with_claude` as on, so a new install uploaded meal photos to GitHub as soon as sync was set up.
- Fix: the read default is `false`; `SettingsStore.pinPhotoDefault(DeviceLocalStore)` runs once per install at start
  (flag `photoDefaultPinned`, noBackupFilesDir): key absent AND `dataRepo` set → pinned `true` (the owner's 1.8.0
  behaviour kept); his stored choice is never touched. Sync copy: `your-name/kalil-data` (placeholder and wizard step
  3), `sync_intro` says the sync alone sends nothing to anyone else and the hourly review is an advanced, owner-run
  scheduled task, with a 48 dp „איך מגדירים את הסקירה השעתית“ link to `ops/claude-scheduled-task.md`; the photo switch
  says photos are uploaded to his GitHub repo. PRIVACY.md: meal photos (off by default) to the private repo, the
  public-repo refusal, ML Kit / Play services metrics (A-19), the owner-run review. F07_G1 now turns photos on itself.
- Green: `T591PhotoDefaultTest` 4/4, `data.settings.*`, `sync.*`, F07, F28, ReauditFixes, F02, `backup.*`,
  `closeday.*`; `settings_claude_sync` screenshots re-recorded (Hebrew read at native size: RTL, link visible).

### T592 Clock change clears future stamps; the medication channel off is shown (FR-L31, FR-L32, K-13, K-27, A-28)
- Red: `T592ClockChangeTest › F56_R1` (clock +2 h, water fires, clock back 2 h) — "expected to be empty but was
  [<+2 h>]": 1.8.0 kept the future nudge and "fired at", so the next water/medication reminders looked delivered
  (`fired >= due`) or spaced into the future; `F56_R2` — the med `firedAt` stayed 2 h ahead (both red with the
  trigger change reverted). `F56MedChannelTest › F56_B2` — 1.8.0 had no card when the `medication` channel was off.
- Fix: `AlarmLedger.clockChanged(now)` on TIME_SET / TIMEZONE_CHANGED before the recompute (A-28): a future
  `firedAt` moves back to now (a due after it rings; one before it is not caught up twice — the safer reading of
  "cleared", which would re-post a passed due), future nudges and a „Later“ asked in the future go (`SnoozeRecord.createdAt`,
  optional, the ledger is install-local JSON — not a backup), a held notice "dispatched" in the future is due again.
  Medication screen: `RemindersOffCard` (`med_reminders_off`, 48 dp „להדלקת התזכורות“) when an active medication has a
  time and `NotifyAccess.allowed(MED_DOSE)` is false (channel or app), re-checked on resume; opens the channel's own
  settings (`SystemIntents.channel`), then Kalil's notifications, then App info.
- Green: T592ClockChangeTest 2/2, F56MedChannelTest 2/2, `ui.med.*`, `notify.*`, F56, F47, F05, F06;
  `med_reminders_off` screenshots recorded (Hebrew read at native size, 100 % and 200 %, light and dark).

### T593 Private crash reports and DB copy, the internal-action token (FR-L51, FR-L52, K-20, K-28, K-34, A-21, A-24, A-25, D-93)
- Red: `T593PrivateStorageTest` (4) and `ClaudeNotifierTest › 010 FR-L52 …` — compile errors on 1.8.0 (no
  `CrashLog.latest/shareIntent`, `DatabaseVersionGuard.exportCopy`, `InternalIntents`); 1.8.0 wrote reports and the
  DB copy to public `Download/Kalil`, copied the DB without a WAL checkpoint (the test's plain copy shows the last
  writes missing), and `MainActivity` marked any `OPEN_CLAUDE_FEED` message id as opened, from any app.
- Fix: reports move from `files/crash/` (pending) to `files/crash/reports/` (newest 5) after the `<backup>/logs` copy;
  Settings › About „שיתוף דוח קריסה“ (48 dp, shown only while a report exists) shares the latest via FileProvider
  (`files-path crash/` only, one URI, read grant). NewerDataScreen „שיתוף עותק של הנתונים“: `PRAGMA
  wal_checkpoint(TRUNCATE)`, one private copy, the share sheet. `InternalIntents`: a 32-byte token in
  noBackupFilesDir, stamped on the Claude notification tap and the med-summary reminder; MainActivity needs it only
  for `opened(id)` and the summary flag (A-21: navigation stays open). A-25 partly: the guard's own opens use a no-op
  `DatabaseErrorHandler` (the default deletes a corrupt file); the rest → `ops/questions.md`. D-93 added (amends
  D-46); CHANGELOG notes old `Download/Kalil` files are left alone.
- Green: `diagnostics.*` (8), `notify.*`, `med.*`, `ui.med.*`, DatabaseVersionGuardTest, T473LoopStats, F07.

### T594 Input caps, link allow-list, decimal comma, import guards, off-main JSON (FR-L53, FR-L54, K-21, K-29…K-32, A-27)
- Red: `:core` `T594ParserLimitsTest` on 1.8.0 — 100 k unclosed bare blocks took 1,174 ms, 100 k nested blocks 257 ms
  (< 200 ms asked; one scan to the end per match), and no `MACRO_OUT_OF_RANGE` (5,000 g protein was kept).
  `T594InputLimitsTest` (5) — compile errors on 1.8.0 (`BackupIo`, `proposalOf`, `TOO_LARGE`); in 1.8.0
  `withScheme("intent://…")` passed through (it contains "://"), the feed editor's filter turned „1,5“ into 15, an
  import read any size into memory, and `"formatVersion": {}` threw IllegalArgumentException (not a BackupException).
- Fix: `:core` parser — bare objects are scanned last first, at most 32 (`MAX_BARE`), each ≤ 20,000 chars, and after
  an unclosed scan an earlier one may only close before it (A-27's "stop after the first unclosed scan", kept
  behaviour-preserving for a truncated block after a whole one); fences vs bare matches in one pass;
  `MAX_TEXT_CHARS` 100,000 shared by the share and the clipboard (A-27; the spec's "64 kB" is the older figure —
  A-27 binds). `NutritionValidator`: protein/carbs/fat > 1,000 g → `MACRO_OUT_OF_RANGE`. `withScheme`: http, https,
  tel only (else no button; `host:port` still reads as https). Feed editor: `proposalOf` reads a decimal comma.
  `BackupIo.readCapped` (50 MB → `TOO_LARGE` → "couldn't import"), `formatVersion`/`schemaVersion` read with `as?`.
  `BackupIo.cpu` (Dispatchers.Default) wraps export, back-up-now and import parsing; the clip and the round parse
  run on Default too.
- Green: `:core:test` (T594 4/4, parser suites), T594InputLimitsTest 5/5, `backup.*` (goldens byte-identical),
  `ui.claudemeal.*`, `ui.claude.*`, `ui.med.*`, `med.*`, F28.

### T595 Docs and repo hygiene, Gemini leftovers, the flaky test, NC-6 (FR-L03, FR-L55, FR-L56, K-17, K-38…K-40, K-42, A-14)
- Docs part exempt (A-29); checks: `gh api repos/tomerar/kalil/private-vulnerability-reporting` → `{"enabled":false}`
  → owner action 3 + SECURITY.md/issue-chooser fallback ("Security contact request", no details). SECURITY.md: the
  lock-screen line is now true (only medication notifications hide their text), medication data "stays on the phone
  and in Kalil's own backups" (K-42, same in CLAUDE.md), crash reports stay in the app. CHANGELOG: `grep -E
  "\b(D|FR|NC)-[0-9]+|\bT[0-9]{2,3}\b|PR #|Phase [0-9]"` → 0 lines (63 lines cleaned, text unchanged otherwise).
- Code: Open Food Facts User-Agent `Kalil/<version> (Android)` (`OpenFoodFactsTest › 010 K-38…` — red on 1.8.0:
  "Kalil/0.1 (Android; personal food diary)"). Gemini (A-14): `SystemIntents.AI_KEY_URL`/`aiKeyPage` removed;
  `geminiModel`/`aiEnabled` stay in `PortableSettings` and the retired-key clean-up stays; no Gemini string is left
  unused; backup goldens untouched.
- K-40: `T414DrinksTodayTest › F26_U1 … his cups` waited on DataStore, then asserted the UI one frame early under a
  full run's load — it now waits for „מוסתרת“ itself. Green alone; the full gate run confirms.
- NC-6 (a): CLAUDE.md (project line, 2026-11-07 clarification line, "Owner context" → "Working with the owner": Hebrew,
  multiple-choice questions, data safety, concise Claude messages — no personal details), `docs/product-brief.md`
  (generic "who it is for", no name or personal history), `.claude/skills/kalil-release` wording. The removed text is
  kept verbatim in a private scratchpad note (not committed) with the 1.8.0 owner SKILL.md; git history stays.
  `grep -rni "tomer\|OnePlus\|Claude Max" CLAUDE.md docs/product-brief.md .claude/skills skills` → only repo URLs.

### QA F53–F57 and the lint pass (before the gate)
- F55 E1 was a real gap: a schedule change on the due day after the dose was taken moved today to the new plan. Red:
  `T586ScheduleTimelineTest › F55_E1 … today stays under the old plan, the new from tomorrow` and
  `T586ScheduleChangeRepoTest › F55_E1 … that dose counts under the old plan`. Fix: `ScheduleTimeline.append(keepToday)`
  — the repository passes true when today's scheduled dose already has a row. Green, with `:core` med and `app.kalil.med`.
- Catalog: `specs/010-launch-readiness/qa-flows.md` › "Case catalog" (F53–F57, seven shapes), added to `FLOWS` in
  `qa_coverage.py`; existing 010 tests renamed to carry their ids; [D] steps in `ops/manual-tests.md` › QA pass 1.8.1.
  `qa_coverage.py --check` → 748/748.
- ktlint/detekt after the 010 code (no behaviour change): long names/lines wrapped; `NutritionValidator.rangeReason`,
  `ClaudeMealParser.bareObjects` one jump, `SetupViewModel.floorChanged/fieldChanged/lowGoalConfirmed/finishErrors`,
  `MedDeviceEffects` (task snooze + notification cancel, the view model back to 9 params),
  `AlarmCoordinator.recompute(onlyIfNotifyChanged)` replaces `recomputeIfNotifyChanged()`,
  `SyncService.firstPushRefusal`, `KalilApplication.createChannels`, `MedicationRepository.reactivatedSlots`.
  Affected suites green: `:core:test` 805/805, app med/sync/onboarding/F01/F06/F56/T58x/T592/T594 213/213.
- Gate run 1 (step 1) found two: `lintDebug` NewApi — `InputStream.readNBytes` is API 33 (min 29) in T594's
  `BackupIo.readCapped` → a plain buffered loop with the same cap; and `CopyLintTest › F31_G1 F31_B1` — T591's Hebrew
  `sync_intro` used „הסנכרון“ (banned jargon) → „ההעתקה הזו לבדה…“; `settings_claude_sync_*_he` re-recorded and read.
  Both green alone (`CopyLintTest`, `T594InputLimitsTest`, `app.kalil.backup.*`); the gate is re-run from the start.
- Gate run 2 (step 1): ktlint, detekt, lint (0 errors, 85 warnings, 5 hints), `:core:test`
  805/805, `:app:testDebugUnitTest` 1734 (1 skipped) with 1 failure: `T404DeleteAnyWayTest › F23_U1 F24_U1 … the swipe
  hint shows once…` — it also failed alone, so not only load: the same race as F26_U1 (the setting is written, the UI
  is asserted one frame before Today recomposes). The test now waits for „Got it“ to leave the UI; green alone twice.
- Gate end of T595: step 1 as above (ktlint ✓, detekt ✓, lint 0 errors, `:core` 805/805, `:app` 1734/1 skipped after
  the T404 fix); `-p buildSrc test` 20/20; `:app:verifyRoborazziDebug :app:assembleDebug` ✓ (full app suite again:
  1734, 0 failed; screenshots match; APK built); `qa_coverage.py --check` 748/748. Report: `ops/qa/report-v1.8.1.md`.

### T596 fresh review (fix round)
- H1 (docs, A-29 exempt): README badge and Download link and SECURITY.md point to
  `https://github.com/tomerar/kalil/releases/latest` (no direct APK file name); SECURITY says the official download is
  the Releases "Latest" APK with its SHA-256 next to it, signed with the release key; the public-key note now covers
  beta builds before 1.8.1 with the move steps in `ops/install-guide.md`. Check: `grep -n "kalil-beta.apk\|downloads/"
  README.md SECURITY.md` → none. (ops/local-release.md and the kalil-release skill still describe the old downloads
  branch; left for the architect's release step.)
- M1 (workflow, A-29 exempt): `beta-build.yml` publishes no release any more (D-92): the beta APK and `mapping.txt`
  go to an Actions artifact `kalil-beta-apk` (14 days), as in `dev-build.yml`; `permissions: contents: read`; still
  `workflow_dispatch` on main only. Check: YAML parses; `grep "gh release" .github/workflows/beta-build.yml` → none.
- M3 (workflow, A-29 exempt): `release.yml` no longer runs `git tag` + `git push` before publishing; `gh release create
  "$KALIL_TAG" … --target "$GITHUB_SHA"` creates the tag with the release (no `--verify-tag`), so a failed run leaves
  no tag and can be rerun. The "tag exists → refuse" check and the apksigner debug-cert refusal still run before the
  publish step. Check: YAML parses; step order read.
- M2: `ops/claude-scheduled-task.md` (opened by the app via `REVIEW_GUIDE_URL`) and `ops/claude-review-prompt.md` are
  generic: "your time zone" with `CRON_TZ=<Your/Zone> 0 7-23 * * *`, `<you>/kalil-data`, "the user" / "my coach";
  `tomerar/kalil` stays only as the public source repo; the run's time zone is the offset in `state/now.json`
  `generatedAt`. The removed owner lines were kept verbatim in the session's private note (not committed). Guard
  (cheap, buildSrc): red on 1.8.0's text (`\bTomer\b`/`Bangkok` match 3 lines of the review prompt), then green:
  `ClaudeReviewDocsTest › T596 M2 the Claude review docs carry no owner name, time zone or data repo`;
  `-p buildSrc test` green (`ClaudeInstructionsTest` unchanged). Left: `ops/kalil-data-README.md` still names
  `tomerar/kalil-data` (the app does not link it).
- L1: Red: `T593PrivateStorageTest › T596 L1 the newer-data copy leaves a WAL database in WAL mode` — header bytes
  18/19 went from [2, 2] to [1, 1] (the OPEN_READWRITE open without the WAL flag switched the newer app's database to
  a rollback journal). Fix: `DatabaseVersionGuard.exportCopy` opens for the checkpoint only when a non-empty `-wal`
  exists, with `OPEN_READWRITE | ENABLE_WRITE_AHEAD_LOGGING | NO_LOCALIZED_COLLATORS` (no journal switch, no
  `android_metadata` write); `NewerDataScreen` runs it on `Dispatchers.IO` from `rememberCoroutineScope` (button
  disabled while it runs), the share sheet opens on main. Green: `T593PrivateStorageTest` 5/5,
  `DatabaseVersionGuardTest` 4/4, `:app:ktlintCheck`.
- L2: Red: `T596PinBeforeSyncTest` did not compile on the 1.8.1 code (the pin and `syncScheduler.start` ran in
  parallel, with no single place that orders them). Fix: `KalilApplication` runs one IO coroutine,
  `startSyncAfterPhotoPin(pin, startSync)` — `pinPhotoDefault` first (a failure is caught), then
  `syncScheduler.start`. Green: `T596PinBeforeSyncTest › T596 L2 the sync scheduler starts only after the photo default
  is pinned` and `› a failed pin still starts the sync scheduler`; `app.kalil.sync.*` 33/33; `:app:ktlintCheck`.
- L4 (copy): Hebrew `sync_error_public` mixed `›` and `‹`; the Hebrew paths use `‹` (7 strings), so the Hebrew part
  keeps `בהגדרות ‹ Claude` and the English GitHub path becomes words, `(בתיקייה: Settings, ואז Change visibility)` —
  no separator inside the LTR run. `setup_low_goal_body` drops "BMI": "It is below the healthy weight range for your
  height…" / „זה מתחת לטווח המשקל התקין לגובה שלך…“. No golden shows either string (the setup screenshot has no
  dialog; the Claude-sync screenshot shows the "offline" error), so nothing to re-record. Green: `CopyLintTest`,
  `StringParityTest`, `NoGeminiCopyTest`, `T589GoalWarningTest`, `SyncServiceTest` 35/35. Seen, not changed: two other
  Hebrew strings use `›` (`med_restore_hidden`, the walking item of the what's-new list).
- L3 (I/O dispatcher): kept — not in this fix round per the architect (no change).
- L5 (a single second warning): kept — intended per A-7.

### T596 Release 1.8.1 — gate, PR, merge (2026-12-04)
- Fresh review after the build (H1, M1–M3, L1–L4) fixed; L3/L5 kept (above). EGM drift report
  `docs/reviews/2026-12-04_010_DRIFT_REPORT.md` (D10-01…D10-14) fixed or logged (`ops/questions.md` [T596 drift]).
  Ponytail plugin not installed in this environment — not run; the review and drift passes covered simplification notes.
- Gate fixes: `T404DeleteAnyWayTest` import order; `F02_R3` full-suite-only failure → root cause in the app:
  `RestoreService.restoredEvents` (one-slot buffer) dropped the signal when another collector was slow → DROP_OLDEST
  + `RestoredEventsTest` (red without, green with); `T460SnapAppTest` R3-04 steps frames instead of auto-advancing past
  the 3 s focus wait.
- Full gate twice with `--rerun-tasks`, no failure: ktlint, detekt, lint 0 errors, `:core` 805/805, `:app` 1738
  (1 skipped, 0 failed), buildSrc green, Roborazzi verify green, assembleDebug, QA coverage 748/748.
- Old GitHub releases: owner chose to keep them (2026-12-04). 1.8.1 becomes Latest when the owner runs Actions › release.
- Owner next: run `ops/create-signing-key.sh` (a NEW key, even if secrets exist — D10-02), then Actions › release ›
  Run workflow; verify cert ≠ debug, Latest, SHA-256, in-app update link.
- 2026-12-04: PR #30 merged (6deaa8f). Owner: no public release now — beta 1.8.1-beta.113 (`app.kalil.beta`, fixed key,
  installs over 1.8.0, sha256 75a4df43…891512fe) sent as a chat file. `ci` and `dev-build` are manual-only (save
  Actions minutes). The private release key is not created in the repo or secrets yet; the public release waits.

## v1.9.0 (011)

### STEP 0 (2026-12-04)
- Goldfish review `docs/reviews/2026-12-04_011-goldfish.md` committed; Amendments A-1…A-31 in `specs/011-calm-home/tasks.md`
  (A-11 replaced by the owner: local beta, run 114; A-7 recommended option); round 5 owner answers (Q1–Q8 all (a)) in
  spec › Clarifications; C-1…C-12 fixed in the documents.

### T600a Compose BOM → material3 1.5 (2026-12-04)
- No red test (a dependency bump): the gate is the check. BOM `2026.09.00` → `2026.11.01` — the first BOM mapping
  material3 1.5.0 (Compose 1.13.0). `2026.12.00` (1.13.1) also maps 1.5.0; both need `compileSdk` 37.1
  (`checkDebugAarMetadata` failed on 37.0: "requires … compile against version 37.1"), so `:app` compiles against
  `release(37) { minorApiLevel = 1 }` (platform `android-37.1` installed here with sdkmanager; CI's AGP downloads it).
  `targetSdk` stays 37: no runtime behaviour change.
- `KalilTheme` → `MaterialExpressiveTheme(motionScheme = MotionScheme.standard())` (design-system §P). The code had no
  `LocalMotionScheme` use. Expressive APIs (javap of material3 1.5.0 `classes.jar`): `ShortNavigationBar`,
  `FloatingActionButtonMenu`, `FloatingToolbar`, `MaterialExpressiveTheme` carry no `ExperimentalMaterial3ExpressiveApi`
  → stable, no wrapper needed (`SearchBar` still carries `ExperimentalMaterial3Api`, which proves the check reads them).
  New deprecation warnings only (`rememberModalBottomSheetState`, old `ListItem`, `Slider`, `PasswordVisualTransformation`,
  `LocalClipboardManager`); left as they are (no behaviour change, not this task).
- Green: `:core:test` 805/805; `verifyRoborazziDebug` (all `:app` unit tests in verify mode) 1738, 1 skipped, 0 failed —
  the 578 screenshot goldens are unchanged (no diff to review).

### T601 `:core` journal model and revert rules (2026-12-04)
- Red: `:core:compileTestKotlin` failed with the tests alone — "Unresolved reference 'AreaSummaries'" (and
  `ChangeSummary`, `Revert`, `ChangeGroups`, `SummaryOf`).
- `core/journal/`: `Journal.kt` (Area, Kind, Source, Role (A-2), DayAction, RowKey), `ChangeSummary` (locale-free,
  `v` = 1, unknown `v`/enum/JSON → null = the generic sentence; names capped at 2 × 120), `JournalTables` (the 14
  recorded tables, roles: `fast_log` TOUCH (derived, D-54), `library_food` DELTA, bookkeeping-only changes
  (`updatedAt`, `importedAt`, `claudeRef`) TOUCH, `day_status` field-wise), `Revert.plan` (ROW = content precondition
  without `updatedAt`, all or nothing; an added row → tombstone, never a hard delete; DELTA = counter inverse clamped
  ≥ 0, other fields only while unchanged; day_status per changed field, skipped slots as set add/remove, a created
  row → the no-state defaults), `SummaryOf` (the group summary derived from its rows: area, kind incl. MOVE/COPY,
  names, count, kcal and kcal before, slot/toSlot, ml, kg, minutes, day action; MED rows carry no text, D-80),
  `ChangeGroups` (newest first, the bar's group per A-3/A-12, `madeOn` per Q8, the reverted state along an
  undo/redo chain, the count without reverts, bar action Undo/Redo(effect)), `AreaSummaries` (Food line, liters,
  weekly weight change).
- One test fix while going green: two RevertTest assertions read fields the group never changed from the write
  (they are kept by not being written) — now read from `applyTo(now)`. Detekt: `food()`/`delta()`/`plan()` split.
- Green: `app.kalil.core.journal.*` 37 tests (`ChangeSummaryTest` 4, `RevertTest` 12, `ChangeGroupsTest` 9,
  `SummaryOfTest` 9 … incl. `RevertPropertyTest › T601 random apply and revert sequences keep the invariants`,
  1,000 runs, seed 20261204); `:core:test` 842/842; `:core:ktlintCheck :core:detekt` green.

### T602 Schema 6: `change_journal` (2026-12-04)
- Red: `:app:compileDebugUnitTestKotlin` with the tests alone — "Unresolved reference 'MIGRATION_5_6'",
  "'changeJournalDao'", "'V6_TABLES'" (`MigrationTest`, `T602JournalSchemaTest`).
- `ChangeJournalEntity` (data-model §1 + A-2 `role` + A-3 `madeDay`, indexes `(logicalDay, at)`, `(groupId)`,
  `(madeDay, at)`; no column named `updatedAt`, A-22), `ChangeJournalDao` (insert, group, groups flow/now, dismiss,
  prune, clearAll, deleteMedGroups, count), `KalilDatabase` VERSION 6, `MIGRATION_5_6` = CREATE TABLE + 3 CREATE INDEX
  (`V6_TABLES`), `6.json` exported. `FROZEN_V5_SHA256` unchanged. **`FROZEN_V6_SHA256` is not set yet**: 6.json may
  still change before the release (T603–T606 may need a column); it is set at T614 when 6.json is final.
- A-7: `BackupSerializer.BACKUP_SCHEMA = 5` is written as `schemaVersion` and is the newer-file guard (1.8.x keeps
  restoring 1.9 backups); format stays 4; golden fixtures untouched. Tests that read `KalilDatabase.VERSION` as the
  backup's schema now read `BACKUP_SCHEMA` (`BackupServiceTest` SM-D-02, `OldBackupRoundTripTest`, `F45BackupFormat3Test`
  "newer schema" = `BACKUP_SCHEMA + 1`); `DatabaseVersionGuardTest` F46_R2 `isAtLeast(5)`.
- A-23 / Q5: `BackupSerializer.restore` empties the journal inside its transaction (nested in `replaceAtomically`'s);
  a module-only restore removes only MED groups. `RestoreService.finish` sets `DeviceLocalStore.journalResetAt` after
  the commit (the sheet's info line, T606). A-6: `MedicationRepository.deleteAll` purges MED groups in its transaction.
  A-21: no masking step (none exists in 009); nothing logs journal JSON.
- `BackupScheduler.DEVICE_ONLY = ["change_journal"]`: a journal write never schedules a backup; the "watches every
  Room table" test now checks TABLES + DEVICE_ONLY = all tables.
- Green: `MigrationTest` incl. `F62 v5 to v6 - every real-shaped v5 row survives, the change journal is new and empty`
  and `T602 MIGRATION_5_6 only creates - and no journal column is named updatedAt (A-22)` (first run after the schema
  export needed a rerun for 6.json to reach the test assets); `T602JournalSchemaTest` 5/5 (JournalNotExported for every
  `BackupScope`, schemaVersion 5, restore REPLACE/MERGE empties, module-only keeps food groups, deleteAll leaves no
  medication text); `app.kalil.data.*`, `backup.*`, `work.*`, `med.*`, `ui.settings.*`, `T594InputLimitsTest` green;
  `:app:ktlintCheck :app:detekt` green.

### T603 One writer: `ChangeWriter` (2026-12-04)
- Red: `T603ChangeWriterTest` written with the writer; proved red by mutation — `WaterRepository.add` without its
  change → "A-4 every user write path writes inside a change - no stray write reaches a journaled table" FAILED
  (`strays = [INSERT water_entry]`) and "A-5 the source comes from the entry point's context" FAILED. `SummaryOfTest`
  "T603 a My foods edit alone is a FOOD edit…" and "T603 A-24 the meal-move answer is a DAY edit…" FAILED before the
  `SummaryOf` fix (library-only groups read as DAY/FAST).
- `ChangeWriter.change {}` (A-1: NonCancellable + one Room transaction, WriteClock stamps, no `DataMutex`; nested
  changes join the outer group). Rows are recorded structurally by `JournalRecorder`: TEMP triggers on the 14
  journaled tables, active only while a change records (`cj_on`), keep each row's pre-image at its first touch (also
  before an INSERT, so an upsert/REPLACE keeps what it replaced) — a write path inside a change can't be missed (R61).
  A group of only TOUCH rows, or rows that end as they began, is not journaled. `revert(groupId)` = Revert.plan →
  one stamp for the whole revert (CR3-07) → generic UPDATE/INSERT, a REVERT group (`revertsGroupId`); redo = revert of
  the revert; "changed since" writes nothing. A meal put back "unedited since import" keeps importedAt = updatedAt.
- Wired: `FoodRepository.write {}` and `transaction {}` (Library, Claude accept), Water/Weight/DayStatus repositories
  (injected writer), `MovementRepository` logs/deletes/restores, `HabitsRepository.checkIn` + `moveWindow` (A-24
  meal-move answer; other window edits stay settings), `MedicationRepository` dose/extra/edit/symptom/task/done/undo
  with D-80 names read inside the transaction (`namesOf`; `deleteAll` stays unjournaled, A-6). Health Connect: one
  group per sync run (`WeightRepository.logDays`, A-20). `ChangeSource` (A-5) on the notification receivers' scopes,
  the widget cup, the tile and the HC import. `UndoEvent.groupId` (set inside the change; `Logged.with()` keeps it);
  `FoodRepository.undo` reverts the group first, the old inverse stays as fallback until T605 removes the snackbar.
- A-10 (notification Undo → revert): water cup, meal quick log, close-day meals, med dose and task Undo revert the
  newest group that touched the row (`revertWrites`); rows from before 1.9 take the old inverse.
- A-4: `JournalArchitectureTest` (source scan of journaled DAO writers; journal never read by coach/data
  repo/widgets/diagnostics; receivers set their source) + the runtime probe `StrayProbe` (TEMP triggers that catch a
  journaled-table write made outside any change) in `T603ChangeWriterTest`.
- Fixes on the way: the med UI tests (F47/F53) hung because the D-80 name lookup suspended on Main before the write
  (Robolectric's waitUntil never resumed it) → names are read inside the transaction. Not yet journaled (deferred,
  with reason): fast start/end/edit (A-2's DAY fast groups need a fast-field revert through `FoodFastStep`; T605
  maps their Undo) and the launcher shortcut source (it opens the app; its writes are APP).
- Green: `T603ChangeWriterTest` 10/10, `JournalArchitectureTest` 4/4, `SummaryOfTest` 11/11; `:core:test` 844/844;
  `:app:testDebugUnitTest` 1,759 (1 skipped, 0 failed — incl. FoodUndoTest, ClaudeMealsFirstClassTest T420b,
  T419Round3 CR3-07, F47/F53 med UI); `ktlintCheck detekt` green. 6.json unchanged (no column added).

### T604 No destructive gestures (2026-12-04)
- SC-H4 pin before anything moved: `T404DeleteAnyWayTest` "the row menu … Delete takes 2 actions with Undo" (1.8 path
  ⋮ → Delete = 2 taps) stays and is repeated in F60.
- Red on 1.8: `F60NoSwipeDeleteTest` "F60 a day of 20 meals - diagonal drags, flings and full swipes over every row
  delete nothing" and "F60 RTL Hebrew at 360 dp and 200 percent - no gesture deletes" FAILED (the scrubbed row was gone:
  `scrollTo` found no "Food 1" after the swipes).
- Green: EntryRow and the drink row carry no `SwipeToDismissBox`; the swipe/long-press hints, their DataStore keys and
  strings are gone. Progress has no trash icon (A-27, round 5 Q4): a weigh-in opens `WeightDialog` with „מחק“
  (`weight_delete`), a workout opens a detail dialog with „מחק“ (`workout_delete`). Owner clarification 2026-12-04 #2:
  `T604DeleteFromEditorTest` (weigh-in and workout deleted from the editor → one DELETE group in WEIGHT / MOVEMENT →
  `revert` restores the row; the sheet's wiring pinned). `NoSwipeDeleteTest` (no swipe box in `ui/`, no one-tap trash
  outside editors) green. F60 3/3 green; T404, T414, T453, F04, F23, F24 updated (swipes now delete nothing; TalkBack
  „מחק“ kept). Goldens `progress_workouts_*` re-recorded (trash icon gone). Note: a dialog with a text field under the
  `w411dp-h891dp-xxhdpi` qualifier never idles in Robolectric, so the editor test runs without it.

### T605 The change bar (2026-12-04)
- SC-H4 pin: the 1.8 Undo for a Today delete (⋮ → Delete → Undo, F23/T404 `rig.lastUndo()`) stays green; the Undo
  label is the same word („בטל“ / "Undo"), now in the bar.
- Red: `:core` `ChangeGroupsTest` "T605 D-80 a medication change never shows while the module is off" / "the bar's
  count" (no `medOn`, no `barCount`), "after the effect verb … the bar offers Undo" (a redo showed „מחק שוב“ again),
  "groups written in the same millisecond keep the journal's order"; `ChangeBarViewModelTest` (no view model) red.
- Bug found on the way (T602 DAO): `change_journal` has a `rowId` column, and SQLite reads `rowid` as that column —
  `ORDER BY … rowid` sorted by the data row's key, so two groups in the same millisecond (and `latestGroupOf`) came
  back in random order. Now `_rowid_`; the core sort keeps the journal's order on equal `at` (never by id).
- Green: `ChangeJournalRepository` (groups, `medOn`, revert/dismiss, restored rows), `ChangeBarViewModel` (journal-
  driven: no timeout, survives process death, ✕ stored, new logical day hides, „<name> נערך אחרי זה“ writes nothing,
  A-12 background never replaces it, D-80 MED hidden), `ChangeSentence` (copy.md; + `change_restored`,
  `change_edited_short` added to copy.md), `ChangeBar` + `ChangeBarHost` in `KalilApp`'s bottomBar above the navigation
  bar (lists get the bar's height through the Scaffold padding). A-10: Today's journaled UndoEvents, the meal-time
  move, a workout, `MedicationCard` answers and `WeighInsSheet`'s inline row → the bar. `CloseDaySheet` keeps its own
  Undo line (it reverts the journal group): the bar sits under an open sheet — ops/questions.md (safer option).
  Kept (not journaled data or T608): draft restore, `SnapHandoff`, quick calories („שמור לאוכל שלי“), „אל תציע“
  (device-local), saved-to-My-foods, `AddFoodScreen`, `MyFoodsScreen`, Settings module hide — so `UNDO_SNACKBAR_MILLIS`
  stays. Restored meal: Today scrolls to it with the 2 s tint. Tests: `ChangeBarViewModelTest` 7/7,
  `ChangeSentenceTest` 4/4 (en/he, plurals, bidi), `ChangeBarUiTest` 3/3 (delete → Undo → „מחק שוב“ on Today, no
  timeout after 60 s, live region + pane title + „סגור הודעה“, 200 % Hebrew never cut), screenshots
  `change_bar_deleted_*` (8) and `change_bar_undone_*` (4).
  Neighbouring suites updated: F47/F48 (the bar instead of the „Saved · …“ snackbar), LoggingFlowTest F04_G1 (the
  bar's „Added: … · 520 kcal“), DR04 (waits for the screen's Restore — the bar also names the soup). Full run before
  the split: 1780 tests, then the 10 failures above fixed and re-run green.

### T606 The changes sheet (2026-12-04)
- SC-H4 pin: „נמחקו לאחרונה“ (1.8: More › Recently deleted → Restore, 2 taps) stays — DR04 and T419 suites green.
- Red: `:core` `ChangeGroupsTest` "T606 C1 a past-day change lists today and on that day", "rows and verbs",
  "P13 and the area filter", "600 groups under 50 ms" — compile errors (no `onDay`, `GroupMeta.fromDay`, `sheet`,
  `RowAction`); `ChangesViewModelTest` red (no view model).
- Green: core `ChangeGroups.sheet/days/onDay` (C1: madeDay or the affected day, de-duplicated; „הסר / החזר / החזר
  ל־X קק״ל / מחק שוב“ per row; MED rows only with P13 on), `ChangesViewModel` (day chips, „רק מחיקות“, area, refused
  revert writes nothing and says „… נערך אחרי זה“, info line within 30 days of a restore), `ChangesSheet` (bottom
  sheet; source lines; „פתח“ on a changed-since row opens the meal's editor — shared with the bar), entry points:
  the bar's „שינויים (n)“ and Settings › „שינויים“. `RecentlyDeletedViewModel.restore` reverts the journal group
  when one exists, else the 1.8 path. Tests: core 17/17, `ChangesViewModelTest` 3/3 (C1, F62 older-change undo and
  refusal, deleted-only/empty day/info line), `ChangesSheetUiTest` 1/1, `T606RecentlyDeletedRevertTest` 2/2.
- Deferred: the 🕒 pre-filtered entry in each area top bar lands with the area screens (T609–T611; the VM's `area`
  filter is ready); per-row TalkBack „בטל:“ actions → T608 (A-29). 60 fps: the core list build for 600 groups is
  timed (<50 ms); no macrobenchmark here (no device).
- Final gate (`:core:test :app:testDebugUnitTest ktlintCheck detekt`): detekt flagged `ChangeGroups` (TooManyFunctions,
  one long KDoc line) — suppressed with a reason and shortened. `F47DoseCardTest` G1 failed every run since T605: the
  injected touch on the dose line's „בטל“ is lost under Robolectric once the bar docks (bounds are clear of it; the
  same handler through its click action reverts the dose) — the test now invokes the click action; to confirm on a
  device. Second run: 1786 tests, 1 failure `EditEntrySheetTest` T403 L14 — load-only flake (green alone and in the
  first run); `T473LoopStatsAppTest` likewise flaked once, green alone. ktlint and detekt green.

### T607 Retention (2026-12-04)
- Red: `JournalPruneTest` with the test alone — "Unresolved reference 'JournalRetention'".
- `data/journal/JournalRetention` (`prune()` = `ChangeJournalDao.prune(now − 30 d)` on `Dispatchers.IO`, injected
  dispatcher for the test); `DailyChecksWorker.doWork` prunes first, before the self-checks.
- Green: `JournalPruneTest` 4/4 (31 days goes, 29 stays, a second run removes 0; a day later the 29-day group goes;
  the prune hops to its dispatcher; the worker calls it); `app.kalil.data.journal.*` 23/23.

### T608 Food area (2026-12-04)
- SC-H4 pins first: `T608FoodAreaTest` measures each 1.8 Today job on Today (green on the 1.8 layout), then on Food —
  delete via ⋮ 2→2, edit 1→1, move/copy ≤ Today+1, selection delete 2→2, „כמו אתמול“ 1→1, skipped-meal Undo 1→1, a
  past day ≤ +1, a waiting photo's review 1→1, „צלם לאחר כך“ on both. Red: `rig.Food` / `FoodDayScreen` unresolved.
- `ui/food/`: `FoodDayScreen` (top bar „אוכל“ + 🕒 „שינויים“ pre-filtered to FOOD and the day + 📅 „ימים קודמים“;
  day header with ‹ › and a swipe on the header only, RTL-aware; meals, totals, close-the-day footer, FAB/selection);
  `FoodMeals` / `FoodHosts` / `FoodSelection` = the meal list, edit sheet, events, craving sheet and selection hosts
  moved out of `TodayScreen` so Today and Food share them (Today keeps its meals until T611). `HistoryCalendar` →
  `food/HistorySheet`. Past days: „העתק להיום“ on each meal header (1 tap, a journaled COPY into the same meal today).
- A-29: `LocalUndoAction` gives the rows of the changed area a TalkBack action „בטל: <sentence>“ (bar's Undo).
- Deviation (ponytail): no `FoodDayViewModel` — Food reuses `TodayViewModel` (its own nav-entry instance; the day is
  the shared `SelectedDay`), which already holds every meal action; a copy would duplicate ~1,200 lines. T611 then
  renders only summaries on home instead of dropping the lists from `TodayUiState`.
- The Diary tab is replaced by Food now (T612 does the full bar/More); `DiaryScreen` stays unrouted until T612.
- Green: `T608FoodAreaTest` 16/16 (pins, header swipe both directions and RTL, F60 on Food: sideways drags/flings
  delete nothing, copy to today = 1 tap, top-bar callbacks, A-29 action reverts the add); `MainShellTest` updated
  (Today · Food · Progress); new `FoodScreenshotTest` (food_today 8 variants, food_past_day 4). Full
  `:app:testDebugUnitTest`: 1806 tests, the one failure was the shell's tab label (fixed). ktlint, detekt green.

### T609 Add flow without bouncing + meal tray (2026-12-04)
- Red: `:core` `MealTrayTest` — "Unresolved reference 'MealTray'"; `T609AddFlowTest` / `T609AddFlowNavTest` against the
  1.8 code — compile errors (no `onDone`, no tray, the view model's one-log `logged` flag).
- `:core` `MealTray` (line totals, "+" ×N per row, saved-state codec). `ui/add/AddFlow` (A-28: the flow's adds in the
  `SavedStateHandle`, the tray rebuilt from the database; ✕ = a journaled `softDeleteMany`; line 2's „בטל“ reverts that
  change's group). `ui/add/MealTray` (above the keyboard: „צהריים: נוספו 2 · 255 קק״ל“ + „סיום“; tap = the items with ✕
  and „בצהריים עכשיו …“; line 2 „נוסף/הוסר: … · בטל“, after quick calories „נרשם 350 קק״ל · בטל · שמור לאוכל שלי“ with
  the one save writer and its clash dialog). `AddFoodViewModel`: a log no longer closes the screen — a new entry id
  per item (SM-F-05 kept per item), the search clears and keeps focus; „כמו אתמול“ keeps its one-step exit (FR-H33).
  Top bar ✕ „סיום“; system Back = „סיום“. "+" turns ✓ and shows „×2“ for a second portion.
- Navigation: the ten `popBackStack(TodayRoute)` calls → `backToAdd()` (manual, barcode, My foods, My food edit,
  review) or `backToOrigin()` (Add food's „סיום“, Claude meal) — Food stays Food; a barcode from the "+" sheet opens
  Add food underneath. The change bar is hidden on Add food (the tray is its bar). Kept on Today until T611: Review's
  „הזן ידנית“ and Claude's „פתח“ open the edit sheet on Today.
- Deviation (ponytail): no nested `AddGraph` / `AddFlowViewModel` — the flow's state lives with the Add food entry
  (its `SavedStateHandle`), and the steps pop back to it; same behaviour, no graph rewrite. Not built here: tap-to-edit
  a tray item (the item opens from Food), the barcode icon inside the search field, „סרוק עוד“, and the 2 s highlight
  of new rows on return (→ T611/T613 polish, noted in questions).
- Tests changed where 1.9 changes behaviour: `LoggingFlowTest` F04_G1 (the tray counts the item, „סיום“, then the bar),
  `F37QuickSaveTest` (the quick marker moved to the tray), `FoodWritePathTest`/`T508` (`logged` is a count),
  `NoSwipeDeleteTest` (the tray's ✕ is the spec'd journaled delete). A tray read is `catch`ed so a closing database in
  a test teardown never crashes logging.
- Green: core `MealTrayTest` 4/4; `T609AddFlowTest` 6/6 (F63 4 items ≤ 9 taps, Back halfway keeps all, ×2, ✕ + Undo,
  process death rebuilds, quick calories line 2); `T609AddFlowNavTest` 3/3; new `add_food_tray` screenshots (8);
  `add_food*` re-recorded (✕ „סיום“). Full `:app:verifyRoborazziDebug`: 1818 tests, 0 failures; ktlint, detekt green.

### T610 Water and other areas (2026-12-04)
- SC-H4 pins first (`T610WaterAreaTest`): on Today, a coffee cup = tile → sheet → cup (2) and the minus (2); in the
  Water area each is 1, so with the home card's tap (T611) it stays at 2. Red: `WaterAreaRoute` / `AreaScaffold`
  unresolved.
- `ui/areas/AreaScreens.kt`: `AreaScaffold` (title, Back, 🕒 „שינויים“ pre-filtered to the area), `WaterAreaRoute`
  (day header without kcal, the 1.8 drinks card: cups, + last, minus, „אחר…“, the timeline editor with „מחק“, „ערוך
  כוסות“), `WeightAreaRoute/Screen` (A-26: trend chart, „שקילה“, weigh-ins → their editor with a journaled „מחק“),
  `MovementAreaRoute/Screen` (A-26: „+ אימון“ + the workouts card with walking bar and micro „done“), `MedAreaRoute`
  (P13: reads the module flag first; off → shows nothing and leaves at once). Routes `WaterDest`, `WeightDest`,
  `MovementDest`, `MedDest`; Progress › „שקילות“ opens the Weight area (P11). Home cards open them in T611.
- A-25 needs no code here: these areas show no target (the hero and `AreaSummaries` take it from `CurrentTarget` in
  T611). A-27 was done in T604.
- Green: `T610WaterAreaTest` 2/2, `T610AreasTest` 2/2 (weight delete journaled as one WEIGHT/DELETE group, „שקילה“,
  „+ אימון“, 🕒), `T610AreasHiltTest` 2/2 (P13 off: no medication area; on: the 009 place with 🕒). Note: the two
  dialog tests never went idle under Robolectric with the 411dp xxhdpi qualifier (the same dialogs pass without it,
  and in the app tests) — run at the default size; to check on the device. New `area_water` (8) and `area_movement`
  (4) screenshots. Full `:app:verifyRoborazziDebug`: 1826 tests, 0 failures; ktlint, detekt green.

### T611 The new home (2026-12-04)
- Test-first: `:core` `AreaSummaries` (food per slot — logged kcal, missed „—“, now/upcoming skipped; litres; week
  change) red → green 3/3. `T611HomeTest` (10) red on the missing `AreaCard` / `StatusSheet` / `MealDueCard`: FR-H04
  semantics scan (home has no entry row and no delete action), A-14 (usual → „כרגיל: <name> · <kcal>“ + „משהו אחר“;
  no usual → „רשום <ארוחה>“; „צלם ב-Claude“ only when Claude is installed), „בא לי לנשנש“ from 14:00, the four
  cards, an earlier day, the status sheet rows (each banner's sentence and action pinned), the 360 dp first viewport
  (hero, next step, ≥ 3 cards), backup-broken inline.
- Home (`TodayScreen`): header, hero + protein, the next step (`MealDueCard`, tag `next_step`), the area cards
  (`ui/components/AreaCard.kt`: Food „+ הוסף“ → Add food for the current meal (P11 owner rule), Water „+<last drink>“
  (round 5 Q2), Weight „שקילה“, Movement „+ אימון“; pills on today only; a planned day is read-only, A-15), the med
  card (P13, module on only), the status line → `StatusSheet` (restore held, reminders, sync key, Claude keys,
  meal-move, weekly story, the Claude-note spotlight), the footer. No FAB, no meals, no selection, no swipe on home.
  A card's body opens its area (A-13); `KalilApp` wires Food / Water / Weight / Movement; Review „הזן ידנית“ and the
  Claude meal „פתח“ now open the entry in Food (`editInFood`).
- State: `TodayUiState` takes the weight trend (`WeightTrend` + `ConfirmedWeights`, same as Progress, A-25 — the hero
  keeps `CurrentTarget`); the day is built with `flowOn(Dispatchers.Default)` and one shared minute ticker
  (`shareIn`, K-22).
- Deviations: the backup-broken banner sits at the top of home, not 6th (data safety; question in `ops/questions.md`,
  (a) kept); `TodayUiState` keeps the meal lists (Food reuses `TodayViewModel`; no second model); the steps tile moved
  to the Movement area („חבר צעדים“ there); the Food sheet's water / weight / workout now open their areas; the
  workout and meal spotlights sit under the next step, the Claude note in the sheet; F15_G2 checks the hero only (the
  next step is content-sized). A-30 (welcome buttons) is done in T613. Cold start (SC-H5) is an owner-phone item at
  the beta (A-17).
- SC-H4: the 1.8 Today paths are recorded constants (`T608FoodAreaTest.Pin18`: delete 2, edit 1, move 4, copy 5,
  select-delete 2, same-as-yesterday 1, skipped-undo 1, past day 1, waiting photo 1); each new path is ≤ pin + 1.
- Tests moved with the design (not weakened): the meal, selection, move/copy, usual-chip and drinks tests run on
  Food or the Water area (`rig.Food()`, `WaterAreaRoute`); the 1.8 tile-sheet tests (T461) now pin the cards (body →
  area in 1 tap, „+ אימון“, TalkBack „פותח את …“, Hebrew, 200 %); app tests reach Food with `toFoodTab()`. Flake
  fixes: DR04 / LoggingFlow wait for Food's list; F23_U1 waits for the loaded entry; T414b taps once the day is in;
  F48 scrolls to the med card (now under the cards). The day built on `Default` leaked a closed-database read into
  the next test (`WidgetDataTest`): a read that fails while the screen's scope is cancelling now ends as a
  cancellation; while the screen is alive the error is thrown as before.
- Green: core `AreaSummariesTest` 3/3; `T611HomeTest` 10/10; full `:app:verifyRoborazziDebug` 1833 tests, 0 failures
  (1 skipped, as before); 62 home/area goldens re-recorded + 4 new `today_status_line`; ktlint, detekt green.

### T612 Navigation: Today · Food · Progress · More (2026-12-04)
- Test-first: `T612MoreTest` (5: ux §8 order with and without Claude / the module, every row one 48 dp tap, the
  unread mark spoken „Claude, הודעה חדשה“, Hebrew RTL at 200 %, the view model follows Claude's messages and the
  module switch) and `T612NavigationTest` (5: the bar is Today · Food · Progress · More with no Claude or Diary tab;
  an area opened from More returns to More and one opened from Today returns to Today; Back on a tab root → Today,
  Back on Today leaves; Settings from More and back; OPEN_FEED → More › Claude) — red on the missing `MoreRoute`,
  `MoreScreen`, `moreItems`.
- `TopLevelDestination` = TODAY, FOOD, PROGRESS, MORE on a `ShortNavigationBar`; Claude's unread mark (DR-28's rule,
  `TodayRules.latestUnread`) is a badge on More (spoken „עוד, הודעה חדשה מ-Claude“) and on the Claude row.
  `ui/more/MoreScreen.kt` (`MoreScreen`, `MoreRoute`, `MoreViewModel`): Claude (once set up, 003 FR-E10), Water,
  Weight, Movement, Medication (P13: only while on), „צום“ (Settings › היום שלי, where fasting lives), „שינויים“,
  „נמחקו לאחרונה“, האוכל שלי, Settings, About (Settings › About's content in place). Today's Claude note opens Claude
  over Today; OPEN_FEED opens More, then Claude (ux §10). The Diary route is gone (D-87).
- ux §10 rows needing no change were checked: meal reminder (snap), in-notification writes, weigh-in reply, share,
  OPEN_PROGRESS, close-day, the launcher shortcut, and the widgets (Today, snap, the weight dialog on Today) keep their
  targets; Review „הזן ידנית“ / Claude „פתח“ → Food + editor came with T611. No new state-changing links.
- No custom `BackHandler` at a tab root; the manifest keeps `enableOnBackInvokedCallback="true"`. In the tests a
  system Back sent while a screen's enter transition still runs is not taken by the NavHost (it fell through to the
  activity); the tests let the transition end first. Device check at the beta: Back right after opening a tab or an
  area.
- Deviations: the 1.8 Diary day list stays in code but is not reachable (question in `ops/questions.md`, (a) planned
  for 1.9.1); the More row says „האוכל שלי“ like its screen (question, (a) kept).
- Green: `T612MoreTest` 5/5, `T612NavigationTest` 5/5; new `more` / `more_plain` screenshots (16). Full run: 1845
  tests; the one failure per run was a different cross-test leak each time (F37 closed database, F39 `Dispatchers.Main`
  reset) — both pass alone; tracked for the final gate. T610's SC-H4 test now taps the home card once home has its day
  (a tap during the first layout was lost). ktlint, detekt green.

### T612a A closed day locks food (2026-12-04)
- Owner answers 2026-12-04 (binding): (A) the close-day sheet keeps „בטל“ and the bar shows the close once after the
  sheet — already so (one group); (B) D-94 below.
- Test-first: `:core` `DayLockTest` (which closed day a change group writes food on: entry add/edit/delete, an item
  via its entry, a move into or out of a closed day; never an open day, a drink (WATER), a revert or a weight row; every
  `DayStateKind` and a ≤ 1.6 mark close) — red on the missing `DayLock`. `T612aDayLockTest` (9, data):
  every state locks a log, nothing written or journaled, the ask waits; a 1.6 mark locks; a skip / reopened day takes
  food; edit, delete, delete-many, move out, move in and copy in are refused, copy out is fine; water, weight and
  movement stay open; answering the ask reopens (its own group) and writes the same item once, close again → locked
  again; Undo of a food log on a since-closed day (a revert) still works, Undo of the close and Undo of the reopen
  work; the 008 close-day flow (estimates + close in one change) still works; a drink with calories stays open.
  `T612aDayLockUiTest` (6): the Food area's locked line (no per-meal „+“, no FAB, TalkBack „היום סגור. פתח מחדש כדי
  לשנות אוכל“, one tap reopens); home's Food pill „היום סגור ✓ · פתח מחדש“ reopens; every food capture asks first
  while water, weight, workout never do; the dialog's „פתח והוסף“ (close, reopen, add = three groups) and „ביטול“
  (nothing written, still closed); Hebrew. `T612aOutsideFoodTest` (3): a Claude answer (the review keeps its meal;
  „פתח והוסף“ saves it once; „ביטול“ keeps the review), a snap-later photo, a notification's „כמו אתמול“ copy and „העתק
  להיום“ all wait for the reopen and land once.
- Built: one guard in the one write path — `ChangeWriter.change` runs `DayLockGuard` before journaling; food on a day
  closed when the change began throws `DayClosedException` (a cancellation: the transaction rolls back, no crash) and
  leaves a `DayLockAsks.Ask` with the same change to run again. The app's one `DayLockDialogHost` („היום סגור. לפתוח
  ולהוסיף?“ · „פתח והוסף“ / „ביטול“) reopens through `DayStatusRepository.reopen` (journaled „היום נפתח מחדש“,
  revertible) and then runs it. In-app captures ask before opening Add food / the camera (`dayCapture`'s ask, the
  launcher shortcut's camera); a Claude import keeps the review on screen and asks with its own save. Food area:
  „היום סגור ✓ · פתח מחדש“ on top, no per-meal „+“, chips, FAB or long-press selection; the footer's duplicate closed
  line is hidden there. Strings en/iw (`day_locked_*`); copy.md notes `day_locked_pill` and that `day_locked_reopen`
  is the existing `close_day_reopen`.
- D-94 changes 008 behaviour (noted as required): F45 A-4 „food on a FASTED day clears FASTED“ → the FASTED day now
  waits for a reopen; after it the log lands and clears its skip (test renamed and rewritten). The test seed
  `BackupSeed` had its ≤ 1.6 complete mark on „today“ (2026-11-07), which locked food in ~40 unrelated tests; the mark
  moved to 2026-09-01 (same legacy coverage), and `DataRepoContractTest` DR-09 marks today itself. F41–F44 unchanged.
- T611 follow-up: home used a second copy of `AreaSummaries` (`core/today`); it now uses T601's `core/journal` one and
  the copy is deleted. Water reads „0.0 מתוך 2.5 ל׳“ like the Water area (6 home goldens re-recorded).
- Questions (safer option kept): a drink with calories stays open on a closed day; an in-notification meal action on
  a closed day writes nothing and its question waits for the next app open.
- Green: core `DayLockTest`; the four T612a classes; F41–F45, T608, T418, F28, Weekly, Habits and every class that
  failed on the seed; new goldens `food_closed` (8) and `home_closed` (4); ktlint, detekt. Full run before the seed
  fix: 1865 tests, the 5 left are fixed above or the known cross-test leaks (WidgetDataTest, F07_B3) that pass alone.

- T612a follow-ups (recorded in drift D11-24): **8117f88** (owner (b), 2026-12-04, also fresh-review R1) — a drink with
  calories now locks like food and asks; plain water stays open (`DayLock` no longer exempts a WATER change: any food
  row locks). The lines above that say "never … a drink (WATER)" and "a drink with calories stays open" describe the
  first build. **fc8fe56** (owner, drift D11-03) — "Undo of a food log on a since-closed day (a revert) still works" is
  replaced: a revert that leaves the day closed at its end asks „היום סגור. לפתוח ולהוסיף?“ like any food write (undo,
  „הוסף שוב“, a „נמחקו לאחרונה“ restore); the undo of the close itself never asks (`D1103RevertLockTest`).

### T613 "What moved" + copy pass (2026-12-04)
- Test-first: `T613WhatMovedTest` (5: an in-place update with 1.8 rows shows the card until „הבנתי“, then never; an
  empty fresh install never sees it — its journaled first writes don't count, and 40 days later with the journal
  pruned it still doesn't; a restore of older data on a fresh install shows it; „הראה לי“ walks the three tips and
  ends it; Hebrew), `SummaryOfTest` A-19 (a medication change names its part — dose, side effect, task — never a
  dose value), `ChangeSentenceTest` A-19 (en + iw) and `CopyLintTest` T613 (no „אופס/טעות/בטעות/שים לב“ / oops /
  mistake / careful in 011 copy; no swipe/gesture tip strings left) — red on the missing `WhatMovedSource`,
  `WhatMovedCard`, `MedPart` and strings.
- Built: `ui/today/WhatMovedCard.kt` — `WhatMovedSource` (A-16: a food, water, weight or workout row older than this
  install's first 1.9 open — or than the last restore — and never journaled; a "no" is remembered in
  `DeviceLocalStore`, so pruning can't flip it, only a later restore asks again), `WhatMovedViewModel`, and the card
  at the top of home (today only): „מסך „היום“ התחדש“ + body, „הראה לי“ / „הבנתי“; the three tips (coach_1…3) show
  in place, then it ends. The first-Today tour's third tip now points at the area cards with coach_1 (home has no FAB
  since T611); `coach_capture` removed (orphan). A-19: `MedPart` in the change summary (`:core`, additive, summary v1
  unchanged) and sentences for a weigh-in, a workout, a check-in, a side effect, a medical task (added / updated) and
  a dose's status (the name only, D-80); a no-meal undo of a delete already reads „הוחזר: …“. A-30 (K-24): the
  welcome's primary button is „התחל“, the secondary (outlined) „שחזר מגיבוי“; onboarding tests follow the new words.
- Copy: coach_2 / coach_3 name the place („בלשונית „אוכל““, „למטה“) because the tips show in place, without arrows
  (copy.md updated). Device check at the beta: the card after the in-place update on his phone, and once more after a
  restore.
- Flakes (final gate): the cross-test leaks came from view models still reading on `Dispatchers.Default` when a test
  closed its database. `TodayRig.close` and F37 now cancel and join (bounded, 2 s) their view models before closing
  — no assertion changed. EditEntrySheetTest T403 L14 and T473 passed in every run this session.
- The last two full-run failures: WidgetDataTest F19_E2 was a Today view model left running by TodayViewModelTest
  (it read the profile after that test closed its database). TodayViewModelTest, TodayCoachMarkTest and
  TodaySelectedDayTest now stop their view models the same way, and `FoodRepository.observeDay` ends a read that
  fails during cancellation as that cancellation (a live collector still gets the error). F07_B3 clicked the status
  line while home's top was still growing; the click now waits until the line holds still (same assertion).
- T416 L9 P10 once tapped „Previous month“ the frame after the sheet's title appeared; it now waits for the control
  itself (same 3-tap count).
- T611 follow-up: the „כרגיל“ button isolated its name with raw U+2068/U+2069 characters (lint BidiSpoofing); it
  uses `isolate()` now.

## 2026-12-04 — 011 fresh review fixes (R1–R19, `docs/reviews/2026-12-04_011-fresh-review.md`)
- Fixer pass on `ccr-a6cc6426-ttqle1`: every finding checked against the code first; status, commit and red → green
  test per finding in the review's "Fix status" table. Fixed: R1 (8117f88), R2 (b1b876f), R3 + a ThreadLocal group-id
  leak found on the way (bab0601), R4/R5/R12 (bdd670f), R6 (4ebf79f), R7/R8/R15 (dde631c), R9 (1655a44), R11
  (62b2907), R13 (51e5b0e), R14 test side (60a8da6), R16 (ecde617), R19 (fcbd135). Deferred with owner questions
  in `ops/questions.md`: R10 (journal the fast's hand actions), R18 („אל תציע“ stays a snackbar); R14's debug-build
  assertion (the alpha is a debug APK the owner keeps data in). R17 not changed — ux-flows asks for the pane title;
  TalkBack device check.
- No schema change (6.json untouched), backup format 4, nothing hard-deleted, no new strings.
- Gate: ktlintCheck, detekt, lint green; `:core:test` 863/863; `:app:testDebugUnitTest` 1898 (1 skipped) — green in the
  first full run; the second run had two known timing flakes (FT-01 Water card, T416 L9 calendar) that pass alone and
  passed in the first run; `verifyRoborazziDebug` and `assembleDebug` green; `qa_coverage.py --check` 748/748.
- Device checks: TalkBack on the change bar (read once?), a closed-day ask after rotation (taps "+" again), a
  notification Undo after a later edit (nothing written), the what-moved card after the bar's in-place update.

## 2026-12-05 — v1.9.0 (011 calm home) checkpoint + local beta (T614)
- Owner answers 2026-12-05: D11-06 (a) entry rows now, item rows 1.9.1; D11-10 (a) 1.9.1; backup banner (a) top of
  home; „האוכל שלי“ (a); the 1.8 day list **now**: Food's 📅 „ימים קודמים“ opens it (`PastDaysRoute`, same list, full
  screen; SC-H4 row added, 1.8 Diary → day 2 taps, 1.9 Food → 📅 → day 3). New rule in CLAUDE.md: never wait for
  answers; one question round at the end.
- Drift fixes D11-01…D11-25 (fixer): real F60–F65 tests (fast scroll/fling never deletes, SC-H3 budgets, SC-H4 table),
  D11-03 revert rule, D11-08 closed-day ⋮, D11-02 day in sentences, D11-04 one medication card, D11-05 My foods → bar.
- `FROZEN_V6_SHA256` set (88460a1b…); version 1.9.0.
- Gate ×2 (`--rerun-tasks`): run 2 fully green — ktlint, detekt, lint, `:core:test`, `:app:testDebugUnitTest` 1939
  (1 skipped), buildSrc tests, `verifyRoborazziDebug`, `assembleDebug`, `qa_coverage.py --check` 820/820. Run 1: three
  full-run-only failures (F48_M2, F39_G3, F37_B1 — main dispatcher left busy by an earlier test), all pass alone.
- Ponytail: plugin not installed in this container — not run.
- SC-H5 cold start and the upgrade over 1.8.1 on a real phone: device checks (no emulator here); Migration5To6Test
  covers the data path.
- Local beta: `app.kalil.beta` 1.9.0-beta.114 (10900114), fixed key 3F:24:7B…, smoke OK, 20.1 MB, sha256 4c674638…;
  sent as a chat file. Next run number 115.

## v1.9.1 (finish)
- Phase 0 (2026-12-05): branch `finish-1.9.1` from main 189214c. Checklist `ops/qa/finish-1.9.1.json` (506 items: 63
  flows × 7 shapes, J1–J20, I01–I10, D01–D23 owner decisions, Q01–Q12 quality). 27 flow-shapes have no catalog case
  yet (to design in Phase 3). No emulator/device and no ponytail/EGM plugin in this container (noted per item).
- Phase 0 baseline gate (one run, `--rerun-tasks --continue`, 7 read-only reviewers running at the same time):
  ktlint, detekt, lint green; `:core:test` green; `:app:testDebugUnitTest` 1939 tests, **1 failed** (F49ProteinLowIntakeTest
  F49_G2 — full-run only, passes alone), 1 skipped; buildSrc tests, `verifyRoborazziDebug`, `assembleDebug` green;
  `qa_coverage.py --check` 820/820. Flakes are now checklist item B41 (no flaky test allowed at the end).
- Phase 1 ponytail (plugin not installable here; its review skill run by a fresh agent from the plugin's own
  SKILL.md): no Must fix; ~360 lines removable with proof; F03_B1 guards a dead banner rule → fix plan F1-40.
- Phase 2: six fresh hunters → fix plan `ops/qa/finish-1.9.1-fixplan.md` (F1-01…F1-41: 1 S1 security, 1 S1 photo,
  ~12 S2, ~18 S3, S4 polish). Not-bugs and assumed questions logged there and in `ops/questions.md`.
- F1-01 red: F101PhotoPathTraversalTest.`F1-01 a traversal photoPath from a GitHub snapshot is dropped…` —
  StringIndexOutOfBoundsException at GitHubRestore.restorePhotos (a malformed `logicalDay` after the restore committed);
  the restored `photoPath` "../f101-secret.jpg" was kept as is (no check anywhere).
- F1-01 green: same test — `PhotoStore.isSafePath` (`^photos/\d{4}/\d{2}/[A-Za-z0-9-]+\.jpg$`) drops a bad path at
  parse (the meal stays, photo null), `PhotoStore.resolve` (canonical path inside files/photos) guards every read/write
  (export, GitHub/folder photo restore, Claude round, notification, display); a malformed day is skipped in the photo
  restore and the repo export. The code part landed early in e2b90e2 (swept by an unrelated docs commit).
- F1-02 red: F102SnapClosedDayTest (both tests) — `value of: isFile() expected to be true`: after „ביטול“ on a closed
  day the preview photo / the snap-later shot was already moved out of cache/capture (orphaned in files/photos).
- F1-02 green: same tests — `FoodRepository.snapPhoto` (food/SnapPhoto.kt) copies the photo in (`PhotoStore.copyIn`),
  deletes the capture file only once the entry is written; on a closed day it drops its copy and replaces the writer's
  ask with a re-run from the capture file. „שמור לאחר כך“ keeps the preview open until saved (Cancel = the photo and
  the preview stay; „פתח והוסף“ = one entry, preview closes). F42*, T612a*, F30* green.
- F1-03 red: F103UndoRefusedTest (both) — `expected to be false`: `undo` of a log edited since returned true (the legacy
  inverse deleted the edited meal), and of a Claude meal's delete after its re-import revived a second live copy.
- F1-03 green: same tests — `FoodRepository.undo` falls back to the legacy inverse only for an event without a group or
  a `Missing` group; `Changed` returns false and writes nothing. Journal/Revert/Undo/T603 suites green.
- F1-04 red: F104LatestRowGroupTest — `latestGroupOf(food_entry, E)` returned the item-add group (E only TOUCHed there)
  instead of the meal's own group; „נמחקו לאחרונה“ / a notification Undo reverted that one (removed the other item).
- F1-04 green: same test — `ChangeJournalDao.latestGroupOf` takes only groups where the row's role is ROW; T606, T603,
  Journal, Revert, F64 suites green. (The hunter's full scenario needs „הסר“ on the meal add after an item was added,
  which F1-05 now refuses; the test pins the query and `revertWrites` instead.)
- F1-05 red: F105RevertTouchedSinceTest (:core) — `expected: Changed([food_entry e1]) but was: Ready(tombstone e1, i1)`:
  undo of a meal add was planned although a later group added an item to that meal (e1 only TOUCHed).
- F1-05 green: same test (4 cases: refused; allowed once the item add is undone; refused again after its redo; a
  bookkeeping-only Claude round never blocks, R16; the newest group still undoes) + app F105UndoAfterItemAddedTest —
  `Revert.plan(…, later)`: a ROW of the group TOUCHed by a later group still in effect with a real change = changed
  since; `ChangeWriter.revert` passes the later groups (`ChangeJournalDao.after`). :core:test, RevertPropertyTest,
  A17RevertPropertyRoomTest, Journal/Revert/T603/T606/Undo/ChangeBar/F6x suites green (285 tests).
- F1-06 red: F106ReviewClosedDayTest — TimeoutCancellationException waiting for `!saving`: Confirm on a closed day left
  the photo review stuck in "saving" (no finally), the writer's plain re-run never finished the screen.
- F1-06 green: same test — `ReviewProposalViewModel.confirm` catches DayClosedException, asks with its own
  continuation (`instead`: the same Confirm → done) and leaves "saving" in `finally`. ReviewProposal*, F05*, F42PendingReview,
  T612a* green.
- F1-07 red: F107DayLockRerunFailsTest — `expected to be empty but was: [IllegalStateException: the row is gone]`: a
  „פתח והוסף“ re-run that throws (anything but DayClosedException) was uncaught in viewModelScope = an app crash.
- F1-07 green: same test — `DayLockViewModel.openAndAdd` catches it (the writer already rolled back; a closed day again
  is re-asked by the writer), the day stays open, the queue moves on, and the app snackbar says
  `day_locked_not_saved` (en + iw). T612a*, string/i18n tests, lint green.
- F1-08 red: F108RevertDuringRestoreTest — `expected not to be Reverted but was: Reverted(…)`: an Undo that had read its
  group before a restore committed applied the old rows over the restored data and journaled a REVERT of a group the
  restore had removed. (TestDb's single connection blocks reads during a transaction, so the race is reproduced with
  the revert paused between its read and its transaction, by a revert hook, while the restore commits.)
- F1-08 green: same test — `ChangeWriter.revert` re-reads the group inside its transaction (gone/different → nothing
  written, Missing); `RestoreService` drops the waiting closed-day asks (`DayLockAsks.clear`) and the Undo offers
  (`UndoEvents.clear`) when a restore completes (full restore and module-only). Journal/Revert/A17/T603/T606/Undo/
  Restore/Backup/DayLock/T612a/F10x suites green (395 tests, 1 skipped as before).
- Batch A gate (2026-12-05): ktlintCheck + detekt + lintDebug green; `:core:test` 869/869; `:app:testDebugUnitTest` on
  Architecture/Journal/Revert/DayLock/Backup/Restore/Undo/T60x/T61x/F10x/F4x/F0x/Sync/DataRepo/GitHub/Today/
  ReviewProposal/F30/Snap/Claude/String = 1134 tests, 1 skipped (as before), 1 failed: T416HistoryTest L9 (calendar →
  a past day; `eventually` 10 s timeout under load; passes alone, code untouched by Batch A) → flake noted for B41.
- F1-09 red: F109RequestCountersTest (both) — `ComposeTimeoutException` waiting for the close-day heading after
  `scenario.recreate()`: MainActivity's request counters restarted at 0 while Today's saved `handled…` stayed at 1, so
  the next evening-check tap (and weight / „צלם ארוחה“) read as handled. The weight case was red earlier still: a tap
  while Today was showing never showed the dialog (KalilApp's navigate(Today){launchSingleTop} replaced Today's entry
  and the `remember`ed dialog flag was dropped).
- F1-09 green: same tests — MainActivity saves/restores the weight, snap-now and close-day counters
  (`onSaveInstanceState`); KalilApp acts on them through `OnNewRequest` (last handled value saved, so a restored
  counter never re-navigates on recreate) and does not navigate when Today is already showing. The test runs without
  the w411dp qualifier (a dialog with a text field never idles under it, T604 note). AppShell/MainShell, closeday.*,
  F01*, ui.today.* = 286 tests green; ktlint green.
- F1-10 red: F110ChangeBarDayBoundaryTest (both) — with Kalil open across 04:00 (no resume): the bar's Undo deleted
  yesterday's meal (`expected: null but was: 1794085260000` deletedAt), and today's first change never showed — the
  bar still showed yesterday's (its `today` was read only at init and on resume).
- F1-10 green: same tests — `ChangeBarViewModel` reads the clock's day on each update (the stored day is only a
  trigger) and `act` hides (refreshDay) instead of reverting a group made on another day. ChangeBar*, changes.*, T60*,
  F6*, Undo* = 281 tests green; ktlint + detekt green.
- F1-11 red: F111TabsAfterOnboardingTest — `expected [TODAY, PROGRESS] but was [TODAY, FOOD, PROGRESS]`: right after
  onboarding the graph's start is still the onboarding route (not on the stack), so a tab's
  `popUpTo(findStartDestination)` popped nothing and every tab stacked on the last one.
- F1-11 green: same test — every tab switch / jump to Today pops up to `TodayRoute` (`popUpToToday`), the stack's real
  root on a normal start and after onboarding alike; `findStartDestination` is no longer used. F01*, Shell, T608/T609/
  T612, F6*, Nav*, F109 = 141 tests green; ktlint + detekt green.
- F1-12 red: F112MyFoodsOnPastDayTest (3) — `logicalDay expected 2026-11-05 but was 2026-11-07`: My foods and the
  label form (a barcode miss) opened from Add food on an earlier day logged onto today; `MyFoodsDest` /
  `MyFoodEditDest` had no day and KalilApp did not pass one.
- F1-12 green: same tests — both routes carry `day`; Add food passes its day to My foods, the barcode miss passes the
  scan's day to the label form; `MyFoodsViewModel.log` and the label log in `MyFoodEditViewModel.save` hand it to
  `LibraryRepository.logMyFood(day = …)`. ui.library.*, F25/F38/F40, T408/T413/T511, Barcode* = 113 tests green;
  ktlint + detekt green. (Disk full mid-run: the VM volume had 194 MB left; pruned Gradle build-cache entries older
  than 3 h, 15 G → 2.5 G — cache only.)
- F1-13 red: F113StepAddsReachTrayTest › `a food logged in My foods from Add food is in the tray…` —
  `TrayUi(items=[], …)`: a log saved on a step of the add flow (My foods here; manual, barcode, the label form and
  review the same way) never reached the tray — `AddFlow` only knew Add food's own "+" logs (ux §9: "Save returns here;
  the tray updates").
- F1-13 green: same tests (+ a guard: a log offered before the flow opened is not the flow's) — `AddFoodViewModel`
  takes each `UndoEvent.Logged` the steps offer while the flow is open into the tray (`AddFlow.fromStep`, never an
  entry twice; ×N key `step`), and its own logs enter the tray before their Undo is offered. ui.add.*, ui.library.*,
  F37–F39, F63, T612a, Undo* = 354 tests green; ktlint + detekt green.
- F1-14 red: F114StatePushChainTest — `expected SUCCEEDED but was null`: the :50 STATE run re-armed itself first with
  `scheduleStatePush()` (REPLACE) on its own unique name `sync-state`, which cancelled and deleted the running run —
  `state/now.json` was never pushed.
- F1-14 green: same test — `SyncWorker` re-arms the next :50 run in a `finally` (NonCancellable) with
  APPEND_OR_REPLACE, chained after the running run (the next delay is computed when this one ends); a STATE run that
  used up its retries ends SUCCEEDED so the chained next run is not failed with it. F114, *Sync*, F07, work.*,
  ClaudeFeed* = 62 tests green; ktlint + detekt green.
- Batch B gate (2026-12-05, one run `--continue`): ktlintCheck + detekt + lintDebug green; `:core:test` 869/869;
  `:app:testDebugUnitTest` 1960 tests, 1 skipped (as before), 1 failed: T414DrinksTodayTest F26_G1 (`condition still
  false after 10000 ms` under full-run load; passes alone, code untouched by Batch B) → flake noted for B41.
- F1-15 red: F115DeltaPreconditionTest (:core, 3 of 5) — `expected: Changed([library_food f1]) but was:
  Ready(writes=[RowWrite(library_food f1, values={})])`; F115MyFoodsUndoTest — `expected Changed but was Reverted`:
  a My foods rename undone after a second rename wrote only a stamp and journaled a REVERT (DELTA never refused).
- F1-15 green: same tests — `Revert.plan`: in a group of library rows only (a My foods edit) a DELTA row whose
  definition fields (all but `JournalTables.USE_FIELDS` and bookkeeping) changed since, or that is gone, is changed
  since; a log's side-effect delta stays an inverse (T601 DELTA tests unchanged). `:core:test` 874/874; Revert/Journal/
  T603/T606/Library/MyFood/F105 = 142 tests green.
- F1-16 red: F116SheetChainActionTest (both) — `expected Reverted but was Changed([food_entry …, food_item …])`: after
  add → undo → redo → undo (and delete → undo → redo) the sheet offered a verb on an older link of the chain too; its
  revert compared the `deletedAt` stamp the later links had rewritten.
- F1-16 green: same tests — `ChangeGroups.sheet` gives no action to a group that has any revert (the chain's newest
  link carries it; `revertedAt` unchanged). `:core:test` 874/874; ui.changes.*, T606, F6* = 106 tests green.
- F1-17 red: F117MedUndoPreconditionTest (2 of 3) — `deletedAt expected: null but was: 1794031260001` (the answer's
  Undo after a dose edit tombstoned the edited dose) and `expected: 3 pills but was: 1 pill` (the first medication
  edit's Undo overwrote the second): `MedicationRepository.undo` had no precondition.
- F1-17 green: same tests — `MedUndo.Rows.written` (each module row's `updatedAt` as the write left it, `sealed()` at
  every write that returns an Undo); `undoNow` writes nothing when a row's stamp changed since (returns true: no
  „stayed ended“ line). The switch's settings are not compared. app.kalil.med.*, ui.med.*, F46–F52, T58*, *Med* =
  143 tests green.
- F1-18 red: F118RoundOnClosedDayTest — `DayClosedException: day 2026-11-07 is closed`: `FoodRepository.roundRefs`
  (only `claudeRef` + stamp, a TOUCH) on a PARTIAL day was refused as a food write.
- F1-18 green: same test — `DayLock.lockedDay` ignores TOUCH rows (bookkeeping, R16); item and entry content changes
  still lock. `:core:test` 874/874 incl. DayLockTest; F118, *DayLock*, T612*, D1103, F42, F10*, closeday.*, T603 = 162 tests green.
- F1-19 red: F119DayLockAskRotationTest — `ComposeTimeoutException` waiting for „This day is closed. Reopen it and
  add?“ after `scenario.recreate()`: the snap-shortcut ask on a closed day was dropped with the activity
  (`DayLockAsks.dropInApp`), as was every in-app capture ask.
- F1-19 green: same test (the ask is back after the recreate; „Reopen and add“ reopens the day and launches the
  camera) — `DayLockAsks.Ask.key`; `DayLockViewModel.ask(day, kind, key)` + `bind/unbind`; `rememberDayLockAsk`
  (DayLockDialog.kt, host `LocalDayLockHost`) and `rememberDayCapture` (FoodSelection.kt) on Today and Food; the
  snap shortcut uses kind "snap". `dropInApp` keeps keyed asks. `LocalDayLockAsk` and the lambda `ask(day, then)`
  had no caller left and went. F119, daylock.*, T612*, F109, ui.food.*, closeday.*, ui.today.*, Snap*, F01*, F6*,
  Shell = 512 tests green; ktlint + detekt green.
- F1-20 red: F120RerunResultTest (4) — `TimeoutCancellationException` waiting for `done` (edit sheet, manual form,
  label form) and for the copy's Undo: the writer's plain re-run saved after „פתח והוסף“ but the screen never learned
  it. (The test then joins the screen's save before answering: taking the ask in the µs between the writer's post and
  the screen's `instead` raced the replacement.)
- F1-20 green: same tests — `EditEntryViewModel.persist`, `ManualEntryViewModel.persist`, `MyFoodEditViewModel`
  (`logLabel`) and `TodayViewModel.moveCopy` catch DayClosedException, `instead(e) { the same save }` and rethrow (the
  screen still ends its save as before). ui.edit/add/library/today/daylock.*, T612*, *Edit* = 387 tests green;
  ktlint + detekt green.
- F1-21 red: F121OutsideOnClosedDayTest (2; the receiver's Accept and the widget/tile cup first moved, unchanged, into
  `acceptFromNotification` / `cupFromOutside`) — `expected size 1 but was 0` (Accept on a closed day cancelled the
  notification before the write was refused) and `expected [The day is closed, so the drink wasn’t saved…] but was
  []` (the widget cup said nothing): both questions lived only in memory.
- F1-21 green: same tests — Accept cancels the notification only after a write (DayClosedException → it stays; the
  message stays open); `cupFromOutside` posts `drink_not_saved_day_closed` (en + iw) on the water channel, tap opens
  Kalil (`ReminderScheduler.drinkNotSaved`). The in-memory ask still shows while the process lives. notify.*,
  widget.*, *Claude*, T419*, String/I18n/Copy = 382 tests green; ktlint + detekt green.
- F1-22 red: F122CloseDayActionDayTest (2; the receiver's close-day dispatch first moved, unchanged, into
  `CloseDayPlanner.handle`) — „I didn't eat“ / „About: regular“ tapped at 06:00 the next day: `expected [DINNER] but
  was []` and `expected to contain DINNER but was [BREAKFAST, LUNCH]` (they acted on the new day); F122RepeatYesterday
  DayTest — timeout waiting for the row to be read again: „כמו אתמול“ copied the 6th's lunch onto the 7th after 04:00.
- F1-22 green: same tests — close-day actions carry `EXTRA_DAY` = the notification's day; `known/regular/skip` take
  it (`quickLog(day=)`, `EstimateRequest(day=)`; none = today for a question posted before); the answer opens that
  day's sheet. `AddFoodViewModel.repeatYesterday` re-reads the row at the tap and copies nothing when its day changed.
  closeday.*, notify.*, ui.add.*, T505, T511, F4* = 376 tests green, 1 failed: F47DoseCardTest F47_G1 (`condition
  still false after 30000 ms` under load; passes alone, med code untouched) → flake noted for B41. ktlint + detekt
  green.
- F1-23 red: F123TraySlotScopeTest — after Apple for lunch and the picker set to dinner: `condition still false after
  10000 ms: empty dinner tray TrayUi(items=[Item(… name=Apple …)], summary=Summary(count=1, kcal=52), times={…=1}`
  (the tray kept the first meal).
- F1-23 green: same test — `AddFlow(…, slot)` partitions the flow's live entries by the picked meal: the line, items,
  ×N marks and the meal total are that meal's; line 2 of another meal's add/removal waits for it
  (`TrayChange.Removed.slot`). ui.add.*, T609*, F37QuickSave, F113 = 68 tests green; ktlint + detekt green.
- F1-21 follow-up: the gate's lintDebug found `MissingPermission` on `ReminderScheduler.drinkNotSaved`'s notify (the
  permission is checked by `canNotify()` first, as in its neighbours) → the same `@SuppressLint("MissingPermission")
  // checked by canNotify()`. lintDebug, ktlint, detekt, F121 green.
- Batch C1 gate (2026-12-05, F1-15…F1-23, one run `--continue`): ktlintCheck + detekt + lintDebug green (lint's one
  error — `MissingPermission` on the new not-saved notice — fixed in a4e59e7); `:core:test` 874/874;
  `:app:testDebugUnitTest` 1978 tests, 0 failed (1 skipped = BackupFixtureTest "write current fixture", the opt-in
  fixture writer's assumption). Full-run-only flake seen while iterating, not in this run: F47DoseCardTest F47_G1
  (B41). Schema 6 (FROZEN_V6_SHA256), backup format 4 and goldens untouched.
- F1-24 red: F124ItemCapTest (3) — manual `itemProblem` with protein 5000 g: `expected: MACROS but was: null`; the
  amount step at 40 servings of a 700 kcal pizza: `expected: null but was: Nutrients(kcal=28000.0, …)` (Log on);
  barcode 2000 g of a 500 kcal/100 g product: `expected to be false` (`done` — a 10,000 kcal item saved).
- F1-24 green: same tests — `amountStep` marks `overCap` above 2,500 kcal or 1,000 g of a macro (preview null, Log
  off, the field says „between 0 and 2,500“; Add food's and My foods' Log refuse it); the barcode refuses the eaten
  amount above the caps (`overCap`, the kcal message instead of the grams one); manual macros ≤ 1,000 g with a new
  `error_item_macros_max` (en + iw). F124, ui.add.*, ui.library.*, F28*, F40*, F04* = 183 tests green.
- F1-25 red: F125LabelClosedDayTest — after the label form's log met a closed day, „לא עכשיו“, the day reopened and
  a second Save: `expected: null but was: ClashPrompt(name=Bar, …)` (the form clashed with the product it had just
  saved; „שמור כחדש“ would make „Bar (2)“).
- F1-25 green: same test — the label form keeps the saved row's id (`SAVED_ID`, saved state); a second Save updates
  that row and logs it, no clash question. ui.library.*, ui.daylock.* (F120 incl.), T413*, F112* = 54 tests green.
- F1-26 red: F126DoubleTapNavTest (2) — two taps inside one frame on home's Water card and on ⚙: `copies(...)
  expected: 1 but was: 2` (WaterDest / SettingsRoute twice on the stack; one Back left him on the same screen).
- F1-26 green: same tests — home's area cards, ⚙, the section links, My foods, „נמחקו לאחרונה“ and the story open
  only while home is in front (`NavBackStackEntry.ifFront`: RESUMED); request-driven navigation (capture, snap,
  close day) is unchanged. ui.today/more/areas.*, AppShell*, ui.F1*, LoggingFlowTest, ui.deleted.*, F42*, T61* = 275
  tests, 1 failed: TodayT419FixesTest FT-01 coffee (does not use KalilApp; passes alone) → flake noted for B41.
- F1-27 red: F127PastDayCardAskTest — a closed earlier day, home's past-day card „Add a meal to this day“: `expected:
  null but was: 2026-11-06` (manual entry opened for the closed day; no „היום סגור“ ask).
- F1-27 green: same test — the card goes through home's `capture(MANUAL)`, the gated path the Food card's „+ הוסף“
  uses: an open earlier day still opens manual entry for that day (re-audit E-10; F04_M3, T408 unchanged), a closed
  one asks first. The card itself stays (E-10 kept it; ux §2.3 hides the quick actions, not this card). ui.today.*,
  F04*, T408*, ui.daylock.*, ui.food.* = 246 tests green.
- F1-28 red: F128MicroOncePerFiringTest — the posted micro prompt's Done broadcast twice, then its Skip: `expected
  [DONE] but was [DONE, DONE, SKIPPED]` (the action lock only serialised the taps; each wrote a row).
- F1-28 green: same test (the next firing still writes its own row) — each prompt carries `EXTRA_FIRING` (a UUID per
  firing); `logMicro(…, firing)` derives the row id from it and inserts only when absent
  (`MicroWorkoutLogDao.insertIfAbsent`, IGNORE — a DAO method, no schema change), as water's NEW-13 `addOnce`. The
  in-app Done (no firing) is unchanged. movement.*, F10*, notify.*, *Journal* (R61 JournalArchitectureTest), F06* =
  122 tests green.
- F1-29 red: F129HealthUpdateUndoTest (the sync's choice of days first moved, unchanged, into
  `HealthConnectWeights.toImport(Reading…)`, the HC client stays outside) — a scale update 80 → 79.5, its change
  undone, the next sync with the same record: `expected to be empty but was: {2026-11-07=79.5}` (the Undo was
  re-imported).
- F1-29 green: same test (a newer weigh-in still comes in) — a day whose row changed in Kalil after Health Connect
  last changed the record (`updatedAt > metadata.lastModifiedTime`; a revert stamps newer) is left as it is, as a
  delete after the record already was (review M2). health.*, *Weight*, *Health*, *Journal*, ui.changes.* = 56 tests
  green.
- F1-30 red: F130PublishScriptRetiredTest (runs `python3 scripts/publish_release.py` with the network pointed at a
  dead proxy) — `expected: 3 but was: 1`: the retired script still called the GitHub API (and with a token would
  have made a beta the Latest release).
- F1-30 green: same test (`--dry-run` and a full publish both exit 3 with the D-92 line, no API call) — the script is
  a refusing stub; the publish code went (D-92: only Actions › release publishes). Kept as a file because
  ops/local-release.md §5 and the kalil-release skill name it as retired.
- F1-31 red: F131RestoreSafetyAutoBackupTest — `backup_rules.xml expected to contain: file:restore-safety/ but was:
  [… file:crash/, file:restore-pending/]` (each Replace restore's full safety copy counted toward the 25 MB Auto
  Backup quota; above it the cloud backup stops silently, S-3).
- F1-31 green: same test — `restore-safety/` excluded in backup_rules.xml and in data_extraction_rules.xml (cloud +
  device transfer); AutoBackupRulesTest green. „Keep the newest 3“ not done: the backup contract says safety copies
  are never pruned automatically and the phone's copy can be the only one (no folder) — data safety, the safer
  option; logged in ops/questions.md (v1.9.1 finish, item 4, assumed, to confirm).
- F1-32 red: F132AlreadySavedNextTapTest — Add food restored with the id its last "+" already used, then "+" Rice:
  `condition still false after 10000 ms: rice logged TrayUi(items=[] …)` (the write met its own id, AlreadySaved: no
  item, no tray, the id rotated — the tap was lost); F132DoubleDoneTest — two taps on ✕ „סיום“ in one frame, Add food
  opened from Food: `not on FoodRoute: [null, TodayRoute]` (the second `backToOrigin` popped Food too).
- F1-32 green: same tests — `AddFoodViewModel.logOnce`: an AlreadySaved "+" gets a fresh id and writes once more (in
  the same NonCancellable write); Add food's „סיום“ / Back leave only while Add food is the current entry. F132*,
  ui.add.*, ui.more.*, ui.food.*, T609*, F113*, AppShell* = 97 tests green.
- Batch C2 gate (2026-12-05, F1-24…F1-32, one run `--continue`): `:app:testDebugUnitTest` 1991 tests, 0 failed (1
  skipped = BackupFixtureTest "write current fixture", the opt-in fixture writer); `:core:test` 874/874 (up to date,
  :core untouched); lintDebug green. ktlint + detekt found layout/line-length issues in the new code (KalilApp `ifFront`
  lambdas, a KDoc placed between openFood's KDoc and the function, BarcodeScreen/ViewModel lines, an import order,
  F129's DataStore line) → reformatted, no behaviour change; then ktlintCheck + detekt + lintDebug green and F124, F126,
  F129, F132, F40*, F28* = 78 tests green. Full-run-only flake seen while iterating, not in the gate run:
  TodayT419FixesTest FT-01 coffee (passes alone; B41). Schema 6 (FROZEN_V6_SHA256), backup format 4 and goldens
  untouched (no schemas/ or golden file changed; the micro log's `insertIfAbsent` is a DAO method).
- F1-33 red: F133DayStatusRevertTypeTest — close a day that had no `day_status` row, undo it: `typeof(markedComplete)
  expected: integer but was: text` (the field-wise default „no state“ is a JSON boolean; `sqlValue` wrote it as 'false').
- F1-33 green: same test — `ChangeWriter.sqlValue` writes a JSON boolean as INTEGER 1/0. A17RevertPropertyRoomTest's
  "cleared day row" check expected the bug (`markedComplete=false`); corrected to `markedComplete=0` (schema 6: the
  column's affinity is INTEGER). data.journal.*, ui.changes.*, closeday.*, daylock.*, *Day* = 267 tests green.
- F1-34 red: F134NoOpUndoTest — skip lunch, unskip it by hand, then undo the skip (A-2's set arithmetic leaves the
  day as it is): `expected instance of: RevertResult.Changed but was: Reverted(groupId=…)` (a group with no journal
  rows; the row stamped; the skip stayed in „שינויים“ with a „בטל“ that did nothing again).
- F1-34 green: same test (no new journal row, the row's `updatedAt` unchanged) — a revert whose writes leave every row
  of the group as it was (bookkeeping aside) rolls back and returns `Changed` (FR-H41: the rows no longer match
  `after`). data.journal.*, ui.changes.*, closeday.*, daylock.*, *Day* = 267 tests green (A17 incl.).
- F1-38 red: F138JournalClockTest (2) — two water changes, the clock then 400 days ahead, the daily prune: `expected: 0
  but was: 2` (the whole journal went on the clock's word); a water add, the clock 2 h back, its delete: the newest
  group `expected: <the delete> but was: <the add>` (`at` behind the older group; the bar, „שינויים“ and
  `latestGroupOf` read the newest by `at`).
- F1-38 green: same tests — the journal's `at` is never behind its newest group (`ChangeJournalDao.newestAt`, a DAO
  query, no schema change); the prune waits while the clock is more than 60 days (2 × the window) past the newest
  change — a jump or a long break; the next change gives the window its reference again (F62_E2/E3 unchanged: 31 days
  go, 30 days and a bit go). A jump followed by a new change is indistinguishable from a real absence and prunes as
  the spec says (FR-H45). data.journal.*, ui.changes.*, *Journal*, *DailyChecks*, F62* = 93 tests green.
- F1-24b red: F124bMacroCapTest (2) — the meal's edit sheet with protein typed "5000" one character at a time, Save:
  `invalid expected: [0] but was: []` (saved); a My foods meal part with fat 1500: `problem expected: MACROS_MAX but
  was: null` (the meal was saved).
- F1-24b green: same tests — `macrosAboveMax(protein, carbs, fat)` (manual's `macroAboveMax` now delegates to it) in
  the edit sheet's `ItemValues.ok` and My foods' `part`; the sheet says `error_item_macros_max` for that item, My foods
  `FormProblem.MACROS_MAX` (same string) and marks the part's macro field. F124*, ui.edit.*, ui.library.*,
  ui.add.Manual*, F40*, T419*, F120* = 201 tests green.
- F1-39 red: `KALIL_CHANNEL=release ./gradlew :app:preReleaseBuild -Pkalil.allowDebugSignedRelease=true` (no secrets)
  → BUILD SUCCESSFUL: the public app.kalil could be built signed with the committed debug key (the guard checked only
  missing secrets; secrets holding the debug keystore passed too). F139SigningGuardTest (buildSrc): `Unresolved
  reference 'SigningGuard'` (no cert check exists).
- F1-39 green: F139SigningGuardTest (4; buildSrc 25/25) — buildSrc `SigningGuard`: the release variant's signing cert
  (SHA-256, the same digest release.yml's apksigner step refuses) is checked in `preReleaseBuild`; `KALIL_CHANNEL=
  release` with the debug cert is refused, override or not. Gradle runs: release + override → refused (D-92 line);
  release with the debug keystore as the secrets → refused; release with another key → ok; `KALIL_CHANNEL=beta` (alpha
  key, D-44) → ok; local + override (ci.yml's smoke release) → ok; local without secrets/override → refused as before.
- F1-35 red: F135FoodEntryPolishTest (4) — (a) Add food: "+" Apple, "Ric" typed, a process death (a new view model
  from the saved state, the field's saved state restored): `fieldText() expected: Ric but was an empty string` (the
  log counter restarted at 0, so the field's saved „cleared at 1“ mark cleared it; the results stayed on "Ric");
  (b) the tray's „שמור לאוכל שלי“: `line 2 expected: Added(… quickKcal=350.0 …) but was: null` while the dialog is
  open, before any save (a Cancel lost the Undo line); (c) manual entry kcal "1,200": `expected: 1200.0 but was: 1.2`;
  (d) the edit sheet's „מחק“ twice: `[Deleted(…), Deleted(…)]` (two Undo offers).
- F1-35 green: same tests — (a) `AddFoodViewModel`'s log counter is kept in the saved state (`add_logged`); (b) line 2
  is cleared in the dialog's Save, not when it opens; (c) `typedDecimal` (ui/components/Format.kt): a comma in the en/he
  thousands shape ("1,200", "12,500": lead 1–9, groups of three) groups thousands, any other is a decimal comma
  ("12,5", "0,500", "1,20") — used by every food-entry number field (manual, edit sheet, My foods, barcode, review,
  item pick, Claude feed; weights and workouts untouched); (d) `EditEntryViewModel.delete` runs once at a time (as
  `duplicate`, CR-02). Test note: under Robolectric the quick-save dialog over the focused search never lets Compose
  idle (other dialogs do), so (b) drives the clock by hand and reads line 2 from the tray state. F135, ui.add.*,
  ui.edit.*, ui.library.*, ui.claude.*, F04*, F37*, F40*, F124*, T419* = 391 tests green.
- F1-36 red: F136HomePolishTest (3) — (a) the rings legend open, a rotation (StateRestorationTester): `could not find
  … 'Today's three rings'` (plain `remember`); (b) `coach_next expected to contain: below but was: This card always
  shows the one thing worth doing now — tap it.` (011 T613: the tips show in place, no arrows, so a tip names its
  place — „This card“ reads as the tip itself; „always“ is not so on an earlier or a planned day); (c) History opened
  on Sat 7.11 and left open past 04:00, a tap on Sat: `condition still false … (null)` (the pick was made on the stale
  „today“, so it was over at once and home showed Sunday).
- F1-36 green: same tests — (a) home's dialogs are saveable: Today's weight dialog, rings legend, day timeline and
  break-fast question (`PendingCaptureSaver`, also Food's), the Weight area's weigh-in editor (kept by row id), the
  drink editor's time picker; (b) coach_next en „The card below shows the one thing worth doing now. Tap it to start.“,
  iw „הכרטיס למטה מראה את הדבר האחד ששווה לעשות עכשיו. הקש עליו כדי להתחיל.“ („הקש“ as coach_1); (c)
  `HistoryViewModel.open` picks against the clock's day now and the rows read the clock's day at each update. Test
  note: the weigh-in editor (a dialog with a focused field) never idles under StateRestorationTester, so the legend is
  the rotation regression; the editor's fix is the same `rememberSaveable`. F136, ui.today.*, ui.food.*, ui.areas.*,
  ui.diary.*, T416*, i18n*, Copy*, F10*, *Fast* = 308 tests green; no screenshot shows tip 2.
- F1-37 red: F137DayLockPolishTest (4) — (a) „פתח והוסף“ on an in-app ask whose screen is gone: `expected: 1 but was
  : 0` failures (the day reopened, nothing was added, nothing was said); (b) the tray's „בטל“ on a day closed since:
  `value of: getLast() expected: Added(…) but was: null` (line 2 gone before the undo landed — a „ביטול“ lost it); (c)
  the question for Fri 6.11: `contains '6.11'` not found after 10 s (it said only „היום סגור“); (d) an ask whose day
  was reopened meanwhile writes once, journals no second reopen — passes (by design, kept as evidence).
- F1-37 green: same tests — (a) a keyed in-app ask whose kind has no screen showing fails (`error`) into the „didn't
  save“ snackbar line (the day stays open, as the line says); (b) `AddFlow.undoLast` keeps line 2 until the revert ran
  (one at a time, a double tap reverts once); a closed day asks through `DayLockAsks.instead` and line 2 goes when that
  revert lands; „ביטול“ keeps it; (c) `day_locked_ask` takes the day: en "%1$s is closed. Reopen it and add?", iw
  „%1$s סגור. לפתוח אותו ולהוסיף?“ with „יום שבת · 7.11“ (weekday always — no ambiguous „היום“); T612a/F119 expect
  the named question (copy.md row updated); (d) stale asks: by design (D-94: an ask is never lost; named by day now).
  DayLockAsks KDoc corrected (a write's ask runs the write again, not "only data"). Test note: F137b first captured
  line 2 before its name filled — it now waits for "Apple". ui.daylock.*, ui.F1*, ui.add.*, data.journal.*, i18n.*,
  ui.library.F1*, ui.today.F1* = 182 tests (180 green before the two expectation updates, then 24/24 for those).
- Batch D1 gate (F1-33…F1-39, F1-24b): ktlintCheck + detekt (after a layout-only fix: four lines rewrapped in
  ChangeWriter, AddFoodViewModel, FoodDayScreen, TodayScreen — no behaviour change), lintDebug green; :core:test
  874/874; buildSrc 25/25; full :app:testDebugUnitTest 2008 tests, 0 failures, 1 skipped (BackupFixtureTest's
  writer, `assumeTrue(KALIL_WRITE_FIXTURE)`, as before); no B41 timeouts this run. Schema 6 (FROZEN_V6_SHA256),
  backup format 4, goldens and alpha-debug.keystore untouched.
- F1-40 ponytail removals (B40; each removal re-proved by grep over src/main + src/test of every module just before
  it — only the declaration and its own tests remained):
  - 40a: F03_B1 repointed from `BackupStatusViewModel.broken` to the real banner `TodayUiState.backupBroken`
    (`todayViewModel(t, s)`, also counts a stale backup, R06) — green with the old class still present (7/7), then
    `ui/today/BackupStatusViewModel.kt` deleted (no injection site, no screen used it). No test removed.
  - 40b: `MovementUndo` + `MovementViewModel.undo` (flow) / `undo()`, `TodayViewModel.mealMoveUndo` / `mealMoveUndos`
    / `undoMealMove` (nobody collected them; R3: the change bar undoes a workout, a quick exercise and a meal move
    through the journal) and strings `snack_workout_logged`, `snack_micro_logged`, `snack_meal_time_moved` (en + iw).
    Trimmed, not removed: TodayT419FixesTest „FT-09 Move … offers Undo“ → „FT-09 Move … is one journaled change —
    the bar's Undo puts the window back“ (repointed first and green with the old code present: the move's journal
    group, `latestGroupOf(meal_window)`, reverted through `ChangeJournalRepository.revert` — the live path); „FT-09
    FT2-05 Hebrew“ drops only its `snack_meal_time_moved` assert (the deleted string). Proof: `git grep` of the
    symbols and keys in android/ = none left; the window move stays covered by T418MealMoveTest F27_G2 and the
    journal by T603ChangeWriterTest. `MovementRepository.deleteMicro` now has only a test caller (MovementDriftTest)
    — not on the list, kept. Note: TodayT419FixesTest „FT-01 the Water card …“ timed out once in a 68-test filtered
    run and passed alone (19/19) — B41 candidate, not chased.
  - 40c: `TileDetailSheet`, `TileSheetActions`, `enum TileSheet` and the WEIGHT/WORKOUTS/MICRO branches of
    `ui/today/DetailSheets.kt` (+ the generic `SheetBody`, its buttons and `TileSheetSamples.today`); the one live
    use, the steps body at the top of the Movement area (`AreaScreens.kt`), is now `StepsWeekContent(movement)` —
    the same layout (its 6 `tile_sheet_steps_*` goldens verify byte-identical, AreasScreenshotTest 2/2 green).
    Strings `weight_open_chart`, `weight_week_cd`, `workouts_week_cd`, `micro_week_cd`, `tile_workouts` (en + iw).
    Tests: T461DetailSheetsTest „T461 the weight sheet reads its 7 weigh-ins, gaps as none“ removed — it rendered
    only `TileSheetContent(TileSheet.WEIGHT)` (dead branch; `git grep TileSheet` in src/main before = AreaScreens'
    STEPS call only). Today's `weightWeek` stays covered by T461 „Today keeps the last weigh-in of each of the 7
    days“ and „V1-11“ (kept) and is read live by HomeCards' Weight card. ShellScreenshotTest „T461 tile detail
    sheets“ → „T461 steps week“ (steps only); 18 goldens `tile_sheet_{weight,workouts,micro}_*` deleted (no
    producer left), no golden re-recorded. ~200 lines.
  - 40d: `BentoGrid`, `WaterAnchorTile` (+ its private `GAP`) from `ui/components/Bento.kt`, string `cd_open_water`
    (en + iw), `KalilLoadingIndicator` from `ui/components/ReviewV2.kt`; `SpotlightTile` / `STACK_FONT_SCALE` stay
    (Today and NextActionCard use them). design-system.md §I "real names in code" updated. No test referenced them
    (`git grep` = none); i18n.*, components.*, TodayT419FixesTest green. ~125 lines.
  - 40e: `DiaryRoute` (the 1.8 Diary tab's route; no nav graph used it) removed; `DiaryScreen`'s title defaults to
    `food_calendar` („Past days“ / „ימים קודמים“, as `PastDaysRoute` passed it) and string `nav_diary` (en + iw)
    removed. Re-recorded only `HistoryScreenshotTest.diaryList` → the 8 `history_diary_*` goldens (pixel diff
    confined to the title box in each, e.g. he 100 % (828,78)–(1162,134); the title read „Diary“/„יומן“, now „Past
    days“/„ימים קודמים“ — what the owner sees from Food's 📅). No other golden changed; ui.diary.*, T612Navigation,
    i18n.* green. No test removed.
  - 40f: repository helpers without callers — `FoodRepository.possibleDuplicateDrink`, `FoodRepository.restoreWithDraft`
    (wrote outside the journal; „Keep mine“ on a deleted meal is `restoreWithEdit`, journaled), `WaterRepository.addOnce`
    (+ `WaterEntryDao.insertIfAbsent`, reached only from it — a DAO method, no schema change), `WeightRepository
    .restoreWeight`, `LibraryRepository.revertSave`, `AlarmLedger.clearSnooze`, `BackupScheduler.runNow` + `NOW`,
    `SettingsStore.setTheme`. Proof: `git grep` of each name in android/ after the change = none (QuickDrink's KDoc
    reworded). Tests:
    · DrinkLinkTest „T414b L11 the same drink within a few minutes is a possible duplicate“ — removed; it called only
      `possibleDuplicateDrink`. The rule itself stays tested in :core `DrinkCupsTest` (`DrinkCups.isPossibleDuplicate`,
      now without an app caller — a :core change, left for a test-first follow-up like 40i's TodayLayout).
    · T419DrinkFixesTest „CR-04 Keep mine from the old form (restoreWithDraft) brings the drink back too“ — removed;
      it called only `restoreWithDraft`. The live „Keep mine“ path keeps its drink test: the test above it
      (`restoreWithEdit`, line 139, „…brings the drink back too“).
    · WeighInsTest „A-05 remove then Undo brings it back, newer“ and „A-05 Undo after a new weigh-in that day keeps
      one live row“ — removed; they undid through `restoreWeight` only. The live Undo (journal revert of
      `deleteWeight`) is covered by T603ChangeWriterTest „R4 Undo of a weigh-in's delete on a day weighed again
      refuses — one live weigh-in per day“ (both behaviours: refuses while a newer one lives, brings the old one back
      once it's gone) and T606RecentlyDeletedRevertTest.
    · F38SaveToMyFoodsTest F38_B4 and F38_R1 — kept, repointed from `revertSave` to the change bar's path (the save's
      `library_food` journal group reverted through `ChangeJournalRepository.revert`, `undoInBar`); 20/20 green.
    · SettingsStoreTest, BackupServiceTest „settings travel in the backup“ — kept, switched to `setAppearance(mode =
      DARK)` (the setter Settings › Appearance uses; same `THEME` key).
    DrinkLink, T419DrinkFixes, ui.progress.*, data.settings.*, backup.*, F38, data.journal.* (R61 architecture rule
    green), notify.*, F03*, F06*, ui.deleted.* = 339 tests green after the F38 repoint.
  - 40g: 26 unreferenced strings removed from values/ and values-iw/ together (the other 3 of the 29 —
    `snack_meal_time_moved`, `snack_micro_logged`, `snack_workout_logged` — went with their code in 40b):
    add_food_favorites, add_food_recents, add_food_search_all, add_row_added, close_day_round_failed, coming_soon,
    day_complete, day_complete_hint, drinks_add_last_short, drinks_more, edit_entry_title, med_card_due_cd,
    med_card_due_day_cd, med_form_suggestions, my_recipe_pick, my_recipe_search, quick_kcal, ring_water,
    snack_water_added, snack_water_removed, sum_no_doses, tile_open_week, water_custom, water_empty, water_remove,
    water_sheet_title. Proof: re-run of the strings scan after 40b–40g lists no unreferenced key (en 1875, iw 1872;
    the 3 en-only are the language names and whats_new_version, as before); no test named any of them.
    StringParityTest, CopyLintTest, NoGeminiCopyTest green.
  - 40h: first R3OneUndoSurfaceTest „R3 F1-40h every Undo event kind carries the group of the change that made it“
    (new; green before any change, 4/4): Logged, Moved, Copied, Edited, Deleted, DeletedMany, WaterLogged,
    DrinkEdited, WaterDeleted, Replaced from the real FoodRepository each carry a group that is in the journal
    (DayChanged: the class's existing Today and close-day-sheet tests). Then `EntryEvents` (ui/food/FoodHosts.kt)
    shrank to: every event → the change bar; a quick-calories log → its snackbar with `snack_logged` and „שמור
    לאוכל שלי“ (its text was always `snack_logged`). Gone with the per-kind texts, each now without a main caller:
    `dayChangedText`, `movedDay` (TodayScreen.kt), `TodayViewModel.movedTo` / `deletedItemCount` (+
    `DELETED_LOOKBACK_MS`), strings snack_claude_updated, snack_close_unskipped, snack_copied, snack_day_closed,
    snack_day_fasted, snack_day_partial, snack_drink_removed, snack_drink_saved, snack_edited, snack_moved,
    snap_saved, snap_saved_other and plurals snack_deleted_meal, snack_deleted_many (en + iw; the strings scan lists
    none unreferenced after). Tests trimmed:
    · TodayRound2FixesTest „FT2-15 the moved snackbar names the day in words“ — removed; it called only `movedDay`.
      The bar names a moved meal's day from the journal summary (T605/T613 tests, unchanged).
    · TodayT419FixesTest „FT-03 CR-13 D4-06 delete copy counts items …“ → „FT-03 D4-06 delete copy - one item“ and
      the Hebrew twin → „FT-03 FT-13 Hebrew - הפריט נמחק, מחק פריט אחד“: the asserts of the deleted plurals and of
      `deletedItemCount` (dead) dropped; `snack_deleted` (close-day sheet) and `select_delete_n` (selection bar)
      asserts kept.
    · CopyLintTest close-day partial copy: `snack_day_partial` dropped from its key list (deleted string);
      `close_day_closed_partial` still checked, same words.
    ui.changes.*, ui.today.*, ui.food.*, ui.closeday.*, ui.add.*, i18n.*, D1105MyFoodsBar, F04* green (0 failures).
  - 40i (nice): `whats_new_items` — „…and in the steps details on Today.“ → „…and in the Movement area.“ / iw
    „…ובפרטי הצעדים ב„היום“.“ → „…ובאזור „תנועה“.“ (the steps details live in the Movement area since T611; no
    golden shows the dialog; TodayRound2FixesTest FT2-07 + i18n.* green). The `formatDay` / `formatKg` merge was NOT
    done: not a pure move — Today's `formatDay` gives "" for an unparsable day while RecentlyDeleted's gives the
    raw day, and Today's `formatKg` keeps 1 decimal while Setup's keeps 2 (pace 0.25 kg); one shared helper would
    change one of them. `TodayLayout.slots/columns` (core) left as planned.
  - Batch D2 gate (F1-40a…i): ktlintCheck + detekt (after a layout-only fix, 71c1721: an unused import left by 40h
    in TodayScreen, three test lines rewrapped), lintDebug, :core:test 874/874, :app:assembleDebug green;
    :app:testDebugUnitTest 2003 tests (2008 before: −6 removed with proof above — T461 weight sheet, T414b L11,
    CR-04 restoreWithDraft, two A-05 restoreWeight, FT2-15 movedDay — +1 new R3 F1-40h), 1 skipped (BackupFixtureTest
    writer, as before), 1 failure that passes alone (B41): F41CloseDaySheetTest „F43_M1 F42_G3 a pending photo …“
    (10 s `eventually` on its last Undo, 11.2 s in the full run; 12/12 alone). Earlier runs of this batch showed the
    same kind once each: F41 „FR-E08 A-4 Didn't eat …“ (full run whose Gradle daemon was OOM-killed) and
    TodayT419FixesTest „FT-01 the Water card is the visible way …“ (first Compose test of a fork, 12.5 s; green alone
    and in the full run). Roborazzi verify: every screenshot test green — goldens changed only as listed (40c: 18
    `tile_sheet_{weight,workouts,micro}_*` deleted; 40e: 8 `history_diary_*` re-recorded). Schema 6
    (FROZEN_V6_SHA256), backup format 4, backup goldens and alpha-debug.keystore untouched; no migration.
- B41 flaky tests (2026-12-05; commits e703c06, ba7bd35, b556b3d, 0bf692d; test code only — no production change,
  no assertion changed, nothing skipped). Machine: 4 CPUs, cgroup 14.3 GB, one Gradle build at a time,
  `--max-workers=2`, one test JVM (maxParallelForks 1, 3 GB; GC log ≤ 440 MB live — no GC pressure).
  - Red evidence (full runs unless noted): run0 (no load) 2003 tests, 2 failed — T508 F36_B2 + T508 „a manual entry
    is remembered“ (`IllegalStateException` at the @After `resetMain`, caused at TestMainDispatcher: Main used
    concurrently with setting it); load2 (4 `yes` hogs) 1 failed — F135 F1-35d (Truth at :190, an Undo event
    missing); load1 (targeted, 4 hogs) T473 F33_G1 (`eventually` 10 s at :124); gate1 (whole gate, 16 min) F41
    FR-E08 (`eventually` at the helper); prove3 (2 hogs) EditRound3 FT3-01 („missing (1): MEAL_CHANGED, but was []“)
    + F135 F1-35b (line 2 `name=""` vs „Quick calories“); prove4 (no load) T414 F26_G1 (second cup, 10 s). A chaos
    run (a temporary TestDb query/transaction executor sleeping 0–N ms per query, `-Dkalil.b41.slowIoMs`, removed
    again) reproduced the rest deterministically: EditEntrySheetTest T403 P10 G11 / T403 L14 / F23_U1, F23 G2/G4,
    F47 G1/B3/I2, F48 M2/B2, D1104 injection, F41 F43_M1, and in the chaos full run (old tree) F39 F37_B1 + F39_G3
    (Main reset under a live collector, :47). Environment: the Gradle daemon was OOM-killed 3× (dmesg „Memory
    cgroup out of memory“, 4.0–6.7 GB anon RSS; lint + Kotlin daemon ~3.5 GB + test JVM 3 GB); each time its test
    worker survived as an orphan (PPID 1, ~2.6 GB, still running tests) and loaded the next runs — the earlier
    „only in full runs whose daemon was killed“ notes.
  - Root causes (one mechanism, three shapes): Room/DataStore data reaches the screen off the main thread in several
    emissions, and a test acted on a state that was not yet the one it meant. (1) Work left on Main after the test:
    a view model's save `finally` or an unscoped `CoroutineScope(Main)` collector resumed while @After reset Main
    (T508, ManualEntryViewModelTest, F39, MyFoodViewModelsTest, F112, F113) → each test cancels its collectors and
    `stopViewModels` before `resetMain`. (2) An event read before it is delivered: an Unconfined collector's resume
    queues behind its sender (F135 F1-35d end marker; EditRound2/3 join the dismiss and wait for the expected
    Not-saved answers; F1-35b waits for line 2's name). (3) A tap or Undo aimed at a screen still changing: late
    header/banner/area cards moved the scrolled-to node off screen (touch outside the window, or LazyColumn
    disposing the item and its open sheet) → shared `clickOnScreen` (clicks only while the node is visible, else
    scrolls back; still one click) used by `TodayRig.tap`, plus `TodayRig.screenLoaded()` before tapping (F47,
    D1104, F48, T416 L9, T419 FT-01, T414); the change bar still on an earlier group → `TodayRig.barOnNewest()`
    before `bar.act()` (F47_G1, D1104); F41's `onAllNodes(Undo)[0]` could be the bar's Undo of an earlier change →
    the sheet's own Undo (FR-E08, F43_M1); the edit sheet used before its form loaded (EditEntrySheetTest, F23);
    T473 steps before the app saw the handoff flag (read on IO); F47_B3 waited for words both days share → waits
    for the refreshed clock; F47_I2 formatted before the restored view model's first state; T414 tapped the pill
    while the card redrew with the first cup. No timeout raised; no JVM change.
  - Proof (`:app:testDebugUnitTest --rerun-tasks`, full): prove1 (no load) 2003 tests, 0 failed, 1 skipped, 11m43s;
    prove2 (no load) 2003/0/1, 11m01s; prove3 (2 hogs) 2 failed → fixed (b556b3d); prove4 (no load) 1 failed → fixed
    (0bf692d); then on 0bf692d: prove5 (no load) 2003/0/1, 10m59s; prove6 (2 `yes` hogs) 2003/0/1, 11m38s;
    prove7 (no load) 2003/0/1, 10m58s — three green full runs in a row on the final tree, one under a CPU hog.
    ktlintCheck + detekt green. Schema 6 (FROZEN_V6_SHA256), backup format 4, goldens and alpha-debug.keystore
    untouched.
  - Still to watch: F49_G2 and ChangeBarUiTest F61_G1 never failed in these 10+ full runs (both now tap through
    `clickOnScreen`/loaded screens); T606 and other Unconfined collectors that assert „no such event“ right after a
    join have the same queued-resume shape (no failure seen); the test task's 15-min timeout fired once under chaos
    (slowed IO, 1988/2003 run) — real full runs take 11–12 min here; the orphan test worker from an OOM-killed daemon
    (PID 4892) was not killed (not allowed) and stayed through all runs.
- Phase 3a journeys J1–J20 (QA, 2026-12-05): journey tests on the existing rigs; names start `J##` (grep them).
  TodayRig now builds its Water/Weight repositories as Hilt does (the shared stamper + journal writer) — before, a
  weigh-in from the rig's home wrote no journal row; 540 rig tests (closeday, ui.today/med/daylock/food/library/
  diary/areas/claudemeal, F04/F09/F15/F1xx, F23/F24/F124b) green after.
- F1-41 red: F65HomeBudgetTest „J19 BUG-074 04-00 with home open …“ — home moved to Nov 8 at the minute tick, but the
  bar still read „Added: Biscuit“ 10 s later (`condition still false`): nothing re-read the bar's day with Kalil open.
- F1-41 green: same test — `ChangeBarViewModel.dayTicks` (a minute, off the main thread) collected by `ChangeBarHost`
  while resumed calls `refreshDay()`. F65HomeBudgetTest + ui.changes.* green.
- QA-J batch 1 (J2 J3 J11 J16 J19): F65HomeBudgetTest J2/J3/J11/J16/J19 + F06ReminderReceiversTest J16 green; shared
  `journalGroups()` (QaKit) and TodayRig `Today(onCraving)`; F65HomeBudgetTest + ui.changes.* + F06* green.
- F1-42 red: F65HomeBudgetTest „J4 F63_U1 BUG-075 lunch …“ — the tray said „Lunch: 3 added · 308 kcal“, home's Food
  card and Food's day „307“ for 307.5 kcal (Today cut the fraction, the tray rounds).
- F1-42 green: same test — TodayViewModel rounds (`roundToInt`) the day's total, meal totals and rows. Full
  :app:testDebugUnitTest 2010 tests, 1 failure (T473 F33_G1, B41 load flake, green alone); screenshots unchanged.
- F1-43 red: SummaryOfTest „BUG-076 a move of two meals names their items …“ — names [] and count 1 (J15's sheet read
  „Moved  to Dinner“).
- F1-43 green: `SummaryOf.food` names and counts a MOVE from its TOUCH items; :core green, ui.changes/ui.food/
  data.journal green.
- F1-44 red: ChangeSentenceTest „BUG-077 a copy into another day names it once …“ — „Copied 2 items to 5.12 · from
  5.12“.
- F1-44 green: `ChangeSentence.of` adds no day words to a copy whose day is its target; ui.changes green.
- QA-J batch 2 (J1 J4 J5 J18 J20): F01 J1 en/he (typed per character, denied at Android's dialog, DB + journal), F65 J4 (found BUG-075), T420b J5, F02 J18 (journal reset line, What moved once), F41/T609 J20 green.
- QA-J batch 3 (J7 J8 J9 J12 J13 J15; J6 J10 J14 J17 by existing tests): T612Navigation J7, ChangeBarUi J8/J13, ChangesSheetUi J9 en+he, T612aDayLockUi J12 partial+fasted, T608 J15 (found BUG-076/077); device steps in manual-tests (QA pass 1.9.1 finish); questions #5–#6. ktlint + detekt green.
- Phase 3a end: ktlintCheck + detekt green; full :core:test 875/875, :app:testDebugUnitTest 2025 (0 failed, 1 skipped as before). J1–J20: 15 pass, 5 device-only (J1 J4 J5 J16 J18 steps in manual-tests). Bugs BUG-074…077 fixed (F1-41…F1-44).
- Phase 5 visual/a11y review fixes (P5-01…P5-12; P5-08 deferred to 1.9.2, P5-13 to the owner's question round).
- F1-45 red: TodayRulesTest „BUG-078 P5-04 a closed day (D-94) asks for no meal …“ (compile red, then with the bare
  parameter: SnapMeal(LUNCH)); F41CloseDaySheetTest „BUG-078 P5-04 …“ — expected DrinkWater/None, but was SnapFirstMeal.
- F1-45 green: `TodayRules.nextAction(dayClosed)` + TodayViewModel; :core today.* green, F41CloseDaySheetTest 14/14,
  T611HomeTest, TodayViewModelTest green; home_closed 100 % goldens re-recorded (sample without the meal ask).
- F1-46 red: P5LargeTextLayoutTest „BUG-079 P5-01 home's greeting keeps one line at 200 percent“ — expected 1, but was 3.
- F1-46 green: TodayScreen HeaderRow (greeting + chips full width at ≥ 1.5×); re-recorded only 200 % home goldens
  (today_lunch, today_rings_hint, today_usual_chips, home_what_moved, today_ahead light, today_status_line light).
- F1-47 red: P5LargeTextLayoutTest „BUG-080 P5-02 …“ — the Movement card's text 163.7 dp wide, expected > 308 dp.
- F1-47 green: AreaCard stacks the pill under the text at ≥ 1.5×; new home_closed 200 % goldens; re-recorded
  med_card_*_200pct and today_usual_chips_*_200pct (their area cards).
- F1-48 red: P5LargeTextLayoutTest „BUG-081 P5-03 …“ — name 3 lines (≤ 2 expected); with only EntryRow fixed, the
  not-logged line still > 2.
- F1-48 green: EntryRow (no plain tile, kcal under the name at ≥ 1.5×) + MealSlotSection MissedLine (button under the
  line); re-recorded food_today/food_closed/today_selection/components_cards 200 % goldens.
- F1-49 red: ChangesSheetUiTest „BUG-082 P5-11 each row's Remove names its subject for TalkBack …“ — no button whose
  description says „Remove“ and „Toast“.
- F1-49 green: ChangesSheet RowButton (cd „label — sentence“), string changes_row_action_cd en/he; ui.changes.* and
  i18n.* (parity) green; all screenshot goldens byte-identical. (Also: P5LargeTextLayoutTest import order for ktlint.)
- F1-50 red: P5LargeTextLayoutTest „BUG-083 P5-05 …“ — „Planned“ 7 lines, expected 1.
- F1-50 green: HistorySheet Legend → FlowRow; re-recorded history_calendar_{light,dark}_en_200pct (he fitted already).
- F1-51 red: P507ChangesLargeTextTest „BUG-084 P5-07 …“ (native graphics; ChangesSheetUiTest's legacy graphics measure
  no real lines) — the edit's sentence 6 lines, expected ≤ 2.
- F1-51 green: ChangesSheet row stacks at ≥ 1.5×, filters FlowRow; WeighInRow date in Kalil's locale; new goldens
  changes_sheet(+_deleted), recently_deleted, area_weight, change_bar_docked (36); every existing golden byte-identical;
  ui.changes/ui.progress/ui.areas green.
- F1-52 red: SignedKgRtlTest „BUG-085 P5-06 a signed kg in Hebrew - an LRM before the sign …“ — got „⁦-0.4⁩ ק״ג“
  without the LRM.
- F1-52 green: Format.kt `signedRun`/`signedLtr`; signedKg, HomeCards weight trend, WeeklySummaryCard trend use it;
  N-11 (SignedKgRtlTest) asserts the LRM form; qa.*, ui.today.*, ui.progress.*, ui.story.* green; goldens
  byte-identical (the LRM is zero-width). Device check: manual-tests › QA pass 1.9.1 finish — Phase 5 › P5-06.
- F1-53 (P5-09, BUG-086): not reproduced — the FAB shows only with DayFooter, whose 96 dp bottom clears it. Guard
  P509FoodFabClearanceTest (2) green; mutation (96 → 16 dp) turns the 200 % case red. No code change.
- F1-54 (P5-10, BUG-087): no unit test reaches the ring's text (clearAndSetSemantics) — before/after compared in the
  goldens: today_over 100 % caption ~8 sp → body size on three lines; 200 % fraction off the stroke. KalilRing hero:
  caption maxLines 3, +8 dp margin at ≥ 1.5×. Re-recorded today_over_*_100pct and the 200 % home goldens.
- F1-55 red: CopyLintTest „BUG-088 P5-12 no oops, mistake or careful in any Hebrew string“ — [weight_unusual,
  weigh_unusual_text].
- F1-55 green: the two Hebrew strings reworded (a swapped digit / fix the number); i18n.* (parity, copy lint) green;
  goldens byte-identical.
- P5-08 (BUG-089): deferred to 1.9.2 with D11-10 (questions #7); P5-13 (mockup look differences) left for the owner's
  question round, unchanged. questions #8: the closed day's calm next-step card (assumed keep).
- Phase 5 fixes gate: ktlintCheck + detekt green; :core:test 876/876; :app:testDebugUnitTest 2041 (0 failed, 1 skipped
  as before; +16 tests); full :app:verifyRoborazziDebug green (10m29s / 11m41s). Schema 6, backup format 4 and
  alpha-debug.keystore untouched.
- F1-56 red: F19FastingLiveTest „F19_R1 notifications back on mid-fast …“ — `expected not to be: null`: granted again
  and back in the app (`recompute(onlyIfNotifyChanged = true)`), no ongoing notification until the 14:00 edge (BUG-090).
- F1-56 green: same test — `AlarmPlanner.onNotifyAccessChanged` (called by `recompute` when the blocked channels
  changed, outside the lock); `FastingAlarms` runs `FastingOngoing.update()`. F19*, F56*, T419*, AlarmCoordinator* green.
- QA-3b (2026-12-06): D01–D23 pass; I01/I03/I04/I06 pass, I02/I05/I07–I10 device-only. 27 flow-shape gaps → catalog
  cases (added 1.9.1 finish) + tests (one was BUG-090 / F1-56) + device steps; qa_coverage 847/847; the 441 flow-shape
  items set from it (365 pass, 76 device-only). Quality: Q04/Q05/Q07 tests + device steps, Q06/Q12 tests, Q03 device
  only; Q10/Q11 left for fresh-context reviewers. Gate twice (second with --rerun): ktlint, detekt, :core:test 876,
  :app:testDebugUnitTest 2087 (0 failed, 1 skipped), verifyRoborazziDebug green; goldens, schema 6, backup format 4
  and alpha-debug.keystore untouched.
- Fresh review R1–R10 + ponytail (2026-12-06, @2a7b0d0). R1 verified: `popUpToToday(save = true)` keeps AddFoodDest's
  view model collecting the shared `UndoEvents` bus while Today logs.
- F1-57 red: F113StepAddsReachTrayTest „BUG-091 R1 …“ (3, with no-op `stepOpened/stepsClosed` stubs) — expected the
  tray empty, but was [Item(…, name=Toast, kcal=120.0)] in each.
- F1-57 green: same tests; `AddFlow` step flag + day check, AddFoodRoute wraps its step callbacks, KalilApp passes
  `inBackStack`; ui.add.*, F39*, F63*, F65*, ui.daylock.* green (129).
- F1-58 red: F117MedUndoPreconditionTest „BUG-092 R2 …“ (2) — legacy ACTION_UNDO / ACTION_TASK_UNDO without a group:
  dose and next repeat `deletedAt` expected not null, but was null.
- F1-58 green: `undoNow` checks stamps only for a sealed token; med.*, notify.Med*, qa.F4*, qa.F5* green.
- F1-59 red: F114StatePushChainTest „BUG-093 R3 …“ (a configured repo nothing answers at) — expected the chain
  [first], but was [a second STATE run, first].
- F1-59 green: SyncWorker re-arms only on a final outcome; F114*, work.*, sync.*, F07* green.
- F1-60 red: F160NonFiniteKcalTest „BUG-094 R4 a day whose kcal add up to NaN opens without a crash“ (+∞ and −∞ in two
  rows; NaN itself is stored as NULL by SQLite) — `loading` expected false, but stayed true.
- F1-60 green: `roundKcal()` (NaN → 0, else `roundToInt()`); ui.today.* 194 run — F65 J4 failed once under load
  („Lunch now 308 kcal“ asserted without a wait, a second emission), green 3/3 alone → QA-7.
- QA-7: F65HomeBudgetTest J4 waits for „Lunch now 308 kcal“ (the tray's meal total, a second emission) before its
  `assertExists` — same expectation; F65* green.
- F1-61 red: F121OutsideOnClosedDayTest „BUG-095 R5 …“ — expected the notice to contain "Tap to open Kalil", but was
  "…Tap to open the day and add it."
- F1-61 green: drink_not_saved_day_closed en + iw (masculine, no banned words); 011 spec D-94 bullet + copy.md row
  (D191-03); F121*, i18n.* (parity, copy lint) green.
- R6 verified in part: F1-45 hides the meal ask, both FastClosesSoon variants and SuggestLifeMode on a closed day. The
  review's "fast-ending prompt" does not exist (`fastEvent` yields a card only for `Eating` and `Open`, never for
  `Fasting`); both cards read „…— זמן טוב למה שתכננת.“ (an invitation to eat) — kept hidden, logged as questions #11.
- F1-62 red: TodayRulesTest „BUG-096 R6 D191-10 a closed day still suggests a life mode …“ — expected SuggestLifeMode,
  but was None (and BUG-078's test, updated to the same decision).
- F1-62 green: `nextAction` keeps SuggestLifeMode on a closed day; :core:test, ktlintCheck, detekt green; F41*,
  TodayViewModelTest, T611* green.
- F1-63 red: F138JournalClockTest „BUG-097 R7 …“ — expected 1794031200000 (now), but was 1828591200000 (the far-future
  change's time); a clock set back 2 h gave the new change the newest's same `at` (not greater).
- F1-63 green: `changeAt` (60-day cap from JournalRetention.WAIT_MS, newest + 1 ms); data.journal.*, ui.changes.* green.
- PT-01 (R9): Revert.plan's comment names the DELTA-only = My foods edit assumption. PT-02 (R10): WaterRepository.add
  takes in its one-caller `newEntry`; QuickDrink.idFor's comment no longer names the removed `addOnce`.
- R8 (S4, optional) considered, kept: `error("no screen shows …")` in DayLockViewModel.ask is caught by openAndAdd's
  generic handler (F1-37 says „not added“); a dedicated exception type would add a class and change nothing.
- Ponytail must-fix, each verified first: PT-03 PhotoStore.keep (no caller in main or tests since F1-02); PT-04
  dayCapture(askOpen) (only T612aDayLockUiTest used it — the test now checks the same rule through internal
  `gated`/`openCapture`, same expectations); PT-05 dropInApp / Ask.inApp / screenGone / KalilApp's DisposableEffect (the
  one in-app poster, DayLockViewModel.ask, always sets a key, so `removeAll { inApp && key == null }` never removed
  anything; T612aDayLockTest „R13 an in-app ask leaves with the screen …“ removed — it solely tested dropInApp on a
  keyless in-app ask production never posts).
- Ponytail should-consider done: PT-06 NutritionValidator.overItemCap (:core, test-first: compile red → green; barcode
  and My foods use it); PT-07 macrosAboveMax → ui/components/Format.kt; PT-08 CaptureKey ("METHOD|SLOT") for
  PendingCaptureSaver and rememberDayCapture; PT-09 MedicationRepository.undoOf — the one sealing constructor (all 13
  sites); PT-10 `eventuallyIdle` in Eventually.kt replaces the copies in F123, F132AlreadySaved, F136, F137, R8R15 and
  R3OneUndoSurface (which now idles too). Not replaced (not true copies): F102 checks before it idles (an idle first
  runs the work that takes the ask — tried, red, reverted); F42 also waits for Compose; F06/F07/F12/T414e/T418 have no
  such loop (other shapes).
- Ponytail should-consider considered, kept (one line each): cap error message ×5 — each sits in a different field
  layout (item card, edit sheet, recipe part, barcode, amount step); a helper would take the layout as parameters.
  OnNewRequest vs TodayRoute's three handlers — the same pattern; sharing it means moving a private KalilApp helper
  and rewriting three working handlers (one guards the snap with the closed-day ask) for no behavior change.
  StackOnLargeText ×4 — the four stacks differ in alignment and spacing; a shared composable risks golden changes for
  no behavior. CloseDayPlanner known/regular/skip(onDay default) — the receiver passes the notification's day (null
  for one posted before 1.9.1, read as today); the tests use the default.
  publish_release.py stub + F130PublishScriptRetiredTest — the owner's call, kept as instructed.
- Drift report (docs/reviews/2026-12-06_1.9.1-drift-report.md, D191-01…D191-18) committed as QA-6; code-side items:
- F1-64 red: F164BarcodeNoCameraTest „BUG-098 D191-08 …“ (3, with an unguarded `launchPhotoScan` stub and a CAMERA_OFF
  phase showing the old text) — ActivityNotFoundException thrown; no node "The camera didn’t open" (en) / „המצלמה לא
  נפתחה“ (he).
- F1-64 green: guarded launch, CAMERA_OFF message + „סרוק שוב“, strings en + iw; manual-tests I09 expects the built
  message; F164*, Barcode*, F40*, i18n.*, F65* green.
- F1-65 red: CopyLintTest „BUG-099 D191-12 the English weigh-in warning matches the Hebrew - no typo“ — [weight_unusual,
  weigh_unusual_text] still say "typo".
- F1-65 green: en reworded; i18n.*, F08*, T419* green.
- Drift report doc side (doc fixed to match the code; [skip ci]): DOC-01 D191-01 (1.9.1 → 1.9.2 in 011 tasks/spec/ux/§P;
  D11-13 and the ux §11 walk on the 1.9.2 list); DOC-02 D191-02 (the closed-day question names its day: D-94, spec, ux
  §14, §P); DOC-03 D191-04 (data-model "Built as (1.9.1 finish)", plan, A-2/A-3, ux §13.7 redone original); DOC-04
  D191-05 + D191-06 (backup contract: `restore-safety/` out of Auto Backup and device transfer; photo-path validation
  on restore, format stays 4; data-repo-layout); DOC-05 D191-07 (manual-tests and integrations map use the on-screen
  labels, I09 = the built message); DOC-06 D191-11 (copy.md: the four new strings + barcode_camera_off, add_row_added
  removed, a duplicated drink row dropped); DOC-07 D191-13 (§P signed numbers LRI+LRM+PDI, the ≥ 1.5× stacking rule);
  DOC-08 D191-14/15/16 (PastDaysRoute, the past-day card in ux §2.3, 008 snackbars superseded by 011 A-10); DOC-09
  D191-17 (SigningGuard in local-release, the kalil-release skill, P0-02); DOC-10 D191-18 (T615 trace section in 011
  tasks.md); DOC-11 D191-03/D191-10 doc lines (D-94, ux §2.1/§14); DOC-12 D191-09 (function table: life mode stays in
  the avatar menu, questions #2 pending). Owner-pending, no code: D191-05 (A-25 amended after #4), D191-09 (#2).
- QA-11: the gate's lint found 3 RestrictedApi/config errors — F1-57's `navController.currentBackStack` (now the public
  `getBackStackEntry(destinationId)` via `holds(entry)`), F1-59's `result !is Result.Retry` (now a `retry` flag from the
  same rule), and ChangeBarUiTest F12_M1's `LocalContext…resources.configuration` (now `LocalConfiguration.current`,
  same test). F113*, F114*, ChangeBarUiTest, F65* green; ktlint/detekt/lint green.
- Final gate @1c61bb7: `ktlintCheck detekt lint :core:test :app:testDebugUnitTest :app:verifyRoborazziDebug
  :app:assembleDebug` green — :core 878/878, :app 2100 (0 failed, 1 skipped = BackupFixtureTest's opt-in fixture
  writer), goldens verified; `qa_coverage.py --check` 847/847. (Two earlier runs lost the Gradle daemon to memory held by
  stale Kotlin/test workers; stopped them and reran.) finish-1.9.1.json: Q08, Q10, Q11 → pass with evidence.
- Fresh review 2 (RR1–RR4, no S1/S2):
- F1-66 red: F138JournalClockTest „BUG-100 RR2 … a notification's Undo finds the last written group“ — expected the
  restore's group, but was the far-future delete's (`latestGroupOf` ordered by `at` first).
- F1-66 green: `latestGroupOf` and `createdBy` order by `_rowid_ DESC` (query-only; FROZEN_V6_SHA256 unchanged);
  data.journal.*, F129*, TodayT419Fixes*, migration/schema tests green.
- RR2 considered, kept: `groups()`/`groupsNow()` stay ordered by `at` (then `_rowid_`) — the change bar shows only
  groups made today (`madeDay`), and „שינויים“ lists by time; a far-future group is on another day.
- F1-67 red: F114StatePushChainTest „RR4 a state run ended by a cancellation from inside, not a stop, still re-arms the
  next run“ — the run FAILED and the chain had no next run.
- F1-67 green: `SyncWorker` re-arms on `!isStopped` (the CancellationException catch removed); F114*, work.*, sync.*
  green.
- F1-68 red: in the wider ui.* + qa.* run the RR4 test failed again — the run FAILED and WorkManager failed the next
  :50 run chained after it (APPEND_OR_REPLACE while the run is still running makes it a dependant); F1-67 alone passed
  in isolation only by timing.
- F1-68 green: a state run's error that is not a stop is logged and ends as `Result.success()` (F1-14's rule for an
  exhausted retry); push and pull runs still fail. The RR4 test now also expects SUCCEEDED; F114* (twice), work.*,
  sync.* green.
- F1-69 red: KcalRoundingTest (compile red: no `roundKcal`); F169NonFiniteShownTest with the ui changes stashed — 3
  red: "Cannot round NaN value" in MealTray and RecentlyDeletedViewModel, and 16 bare `roundToInt()` sites listed; the
  wider run then showed the meal's delete itself failing in `SummaryOf.kcal` — SummaryOfTest „BUG-102 …“ red (Cannot
  round NaN value).
- F1-69 green: `:core` `roundKcal()` used by every shown kcal/grams in ui/, `MealTray.summary`, `SummaryOf`; TodayViewModel's
  `roundToIntSafe`/`roundKcal` merged into it; F160's KDoc fixed; :core test, F169*, F160*, data.journal.*, ui.* + qa.*
  green.
- RR3 considered, kept: the three bounded `roundToInt()` in ui/ (TripleRings' coerced fraction, WorkoutDialog's checked
  distance, the pace slider); :core's coach/target sums (CoachContext, WeeklySummaryStats, AdaptiveTdee) — they read
  validated averages, not a screen; outside the finding.
- F1-70 red: F170TrayStepTabSwitchTest „BUG-103 RR1 after a tab switch with My foods open …“ (KalilApp, Food › Add food
  › My foods, a save-state tab switch, a lunch logged, back) — the tray showed the lunch. (A first try passed only
  because the test switched tab before My foods' transition ended: Add food was still composed, so its dispose ran off
  the stack; the test now lets the transition end, as on a device.)
- F1-70 green: `AddFlow.stepOpened()` says whether it is the first step; the route then calls `watchSteps`, which
  KalilApp wires to `whenLeft(entry)` — an OnDestinationChangedListener (public API) that closes the steps once
  `holds(entry)` is false and removes itself. F170* (2), ui.add.*, F132*, F126*, LoggingFlow*, T612Navigation* green.
- F1-69's test file renamed F168 → F169NonFiniteShownTest (fix ids: F1-68 was RR4's second step); same tests.
- RR1 considered, kept: an Activity recreated (rotation) with a step on top drops the listener while the view model
  keeps the flag; Add food's own dispose check still closes it when Add food leaves off the stack. Rare (rotate on My
  foods, then a notification's tab switch, then a log elsewhere); a fix would need the flag in the entry's saved state.
- Leave (review 2), considered, kept: AddFlow.fromStep's null day read across 04:00 (a step's log at 04:00 checks
  against the new day — the tray is today's flow); T612a covers `gated` directly (the route is covered by F1-37's tests).
- QA-14: the confirming gate's detekt flagged `SyncWorker.doWork` (CyclomaticComplexMethod 17 > 15) after F1-68's
  catch; the outcome → Result mapping moved to `resultOf` (same rules). ktlint/detekt, F114*, work.* green.
- Final gate @a4a4840: `ktlintCheck detekt lint :core:test :app:testDebugUnitTest :app:verifyRoborazziDebug
  :app:assembleDebug` green — :core 882/882, :app 2107 (0 failed, 1 skipped = BackupFixtureTest's opt-in fixture writer),
  goldens verified unchanged; `qa_coverage.py --check` 847/847. Schema 6 / backup format 4 untouched.
- Fresh review 3 (@adb77b1, RX1–RX5, no S1/S2).
- F1-71 red: F171TrayStepRecreateTest „RX1 BUG-104 after a recreate with My foods open from Add food, a tab switch
  still ends its step“ (MainActivity: Food › „+“ › Add food › My foods, `scenario.recreate()`, open-progress intent, a
  meal per slot logged, Food, Back) — the tray showed the meal. Controls: the same without the tab switch (with and
  without the recreate) shows it in the tray, so the step survives the recreate and only the watch was lost.
- F1-71 green: one app-level watch in KalilApp (`DisposableEffect(navController)`, OnDestinationChangedListener) marks
  `AddFlowSteps.left()` once the Add food entry it saw is off the back stack; AddFlow compares the mark its step opened
  at. The per-step `whenLeft`, `holds`, the route's dispose check and `inBackStack`/`watchSteps` removed (the app watch
  covers a pop, „סיום“ and a tab switch whether Add food is composed or not). The lookup is by destination id — the
  KClass `getBackStackEntry<AddFoodDest>()` read the stack one change late inside the listener (seen while fixing).
  F171, F170* (2), ui.add.*, F132*, F126*, LoggingFlow*, T612Navigation*, F119* green.
- F1-72 red: ReviewProposalViewModelTest „RX3 the review's total reads as the tray rounds it - 306,6 kcal is 307, not
  306“ — 306 (`toInt()`).
- F1-72 green: the review's item row and total, the planned snack row and `plannedKcal` use `roundKcal()` (display
  only; saved values untouched). ui.add.Review*, ui.claudemeal.*, ui.today.*, *Craving*, *Snack* green; the goldens'
  samples are whole numbers (no golden changes).
- RX4 considered, kept (verified): `groups()`/`groupsNow()` ordering by `MAX(_rowid_)` would change nothing on its own
  — the bar and the sheet re-sort in `:core` (`ChangeGroups.newestFirst`, by `at`; `isReverted` reads the same order),
  so it is not a query-only change. `ChangeWriter` keeps `at` monotonic (`newestAt + 1`), so `at` order is write order
  except after a clock set more than 60 days ahead, whose group is on a later `madeDay` and never in today's bar.
  Documented in `specs/011-calm-home/data-model.md` (Order). No test changed.
- RX5 considered, kept: `roundKcal()` also rounds grams on screen (same safe rule: a finite value rounds, NaN/∞ read
  0); a second name for the same function would add nothing.
- RX2 assumed, to confirm (ops/questions.md #14): `AddFlow`'s open step is not saved across a process death.
- QA-18/QA-19: the gate's ktlint (F171's comment line) and detekt (F1-71's comment line) asked for shorter lines.
- Final gate (review 3) @QA-19: `ktlintCheck detekt lint :core:test :app:testDebugUnitTest :app:verifyRoborazziDebug
  :app:assembleDebug` green — :core 882/882, :app 2109 (0 failed, 1 skipped = BackupFixtureTest's opt-in fixture
  writer), goldens verified unchanged; `qa_coverage.py --check` 847/847. Schema 6 / backup format 4 untouched.
- Fresh review 4 (adb77b1..85b6504, F1-71/F1-72): no S1/S2/product bug. Carried to 1.9.2, test hygiene only (no
  behavior change, so no new gate round): (S3) `AddFlow.stepsClosed()` has no production caller and
  `F113StepAddsReachTrayTest:159` drives it instead of `AddFlowSteps.left()` (the real path is covered by F170/F171 UI
  tests) — point F113 at `AddFlowSteps.left()` and drop or mark `stepsClosed()` test-only; (S4) reword the KDoc note
  "the KClass lookup reads it one change late" (KalilApp.kt:280) or cite it; a 306.6 → 307 assertion for
  `TodayViewModel.plannedKcal` / HabitCards; a KDoc line that `AddFlowSteps` is process-wide.
- QA-21 gate stability (2026-12-06; test code + the test task's timeout only — no production change, no assertion
  weakened, nothing skipped, no timeout raised as a fix). Machine: 4 CPUs, one Gradle build, `--max-workers=2`.
  - T473 F33_G1 red: reproduced under load (`app.kalil.qa.*`, 6 `yes` hogs: 1 of 2 runs; alone 10/10 green even with
    4 hogs). The failing wait is the OFF Snap's `waitClock { opened.size == 1 }` (:181), not the Send — the UI dump
    showed „Did it work?“ still open on Food and events SNAP_TAP, SOURCE_PICK, HANDOFF_SENT, ANSWER_IMPORTED, SAVED.
    Root cause (test-only): the first import read `local.handoffAskPending()` to decide whether to answer the
    question, but the app stores the send (HANDOFF_SENT + „ask at the next import“) on Dispatchers.IO after the share
    (`SnapLoop.handoffSent`); under load the read came first, the answer was skipped, the import then asked (A-15),
    the dialog stayed up and the next Snap was rightly ignored behind it (KalilApp's `askWorked` guard). Not a user
    race: he is in Claude far longer than that write. Fix: wait for the stored send after the share (`sendStored()`),
    and `importAndConfirm(asks = …)` says which import asks (ON: must ask; OFF: asserts it does not).
  - T473 green: 10/10 consecutive runs of `app.kalil.qa.*` (475 tests each) under 6 `yes` hogs, T473 8/8 every run.
  - Step A timeout red (run 2 of the last double gate): a real hang, caught with `CI=true` started-logging + jstack —
    T610AreasTest „D21 R4 …“ parked at :101 `runBlocking { weights.logToday(81.6) }` on the Robolectric main thread,
    every other thread idle, load 0.04. Root cause (test-only): the editor's Delete (`viewModelScope`, Main) holds
    `WeightRepository.writeLock` until it resumes on Main after its commit; `eventually` saw the committed
    `deletedAt` in that window, and the runBlocking write blocked Main while waiting for the lock — a deadlock
    (production has no runBlocking). A probe (Main-launched delete, commit seen without idling Main, then a
    runBlocking write) hung deterministically; with the write off Main while Main idles it finished. Fix: `offMain {}`
    in T610 (the write runs on IO, `compose.eventually` idles Main until it is done). Same shape searched: the other
    test-side Weight/Water writes (ChangeBarViewModelTest, T604) follow no app-launched write. T610 10/10 under 6 hogs.
  - Found on the way (full runs under load / at 08:14 UTC): F07_M5 „Keep mine …“ (TimeoutCancellation, once in 10
    stressed qa runs): `conflict = true` and `saving = false` are two updates that run on Room's thread under the
    test's Unconfined Main, so a Keep mine sent between them found the save still running and did nothing → waits
    for the conflict as the sheet shows it (`awaitConflict`: conflict, not saving); 10/10 under 6 hogs. F01 J1 (en +
    he) red at 08:14 UTC, deterministic in the breakfast window: home's lazy list starts with the „Breakfast time“
    card, the area cards are below the fold and not composed → each card is scrolled to before `assertExists`; green
    at 08:16 (inside the window). T608 J15 (once): `bar("Copy")` found no selection bar after the move — the second
    selection now starts once the screen shows the move (both rows under Dinner, bar on the move; B41 shape) and
    asserts „2 selected“ as the first one did; 10/10 under 6 hogs. (T608's root cause is inferred, not reproduced.)
  - Suite timing (no hang, `--rerun-tasks`, CI=true): `:app:testDebugUnitTest` alone 2109 tests in 10m52s of test
    time (13m59s build incl. recompiles), slowest class F41CloseDaySheetTest 48.5 s, slowest test 10.4 s; step A
    shape (`clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest`, lint next to the tests) test task
    10m57s / 10m52s (lintAnalyzeDebug 3m46s–4m06s), step total 15m35s. The task timeout goes 15 → 30 min
    (infrastructure: it guards against hangs; the measured ~11 min run had ~4 min margin, which load ate once).
  - Final step A on the fixed tree: green — :app 2109 (0 failed, 1 skipped), ktlintCheck + detekt + lint green.
    Schema 6, backup format 4, goldens untouched.

### 2026-12-06 — Phase 6 gate ×2 green (after QA-21), HEAD 8b25303
- `scratchpad/gate2.sh` twice in a row with `--rerun-tasks`: run 1 A/B/C green (step A 16m36s, C 12m57s); run 2
  A/B/C green (step A 16m41s). `:core` 882/882, `:app` 2109 (0 failed, 1 skipped — BackupFixtureTest's opt-in writer),
  buildSrc tests, ktlint, detekt, lint, `verifyRoborazziDebug` (goldens unchanged), `assembleDebug`, qa_coverage
  847/847. No flaky test in either run. Schema 6 (`FROZEN_V6_SHA256` unchanged), backup format 4.

### 2026-12-06 — v1.9.1 local beta (run 115) + upgrade over 1.9.0
- `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=115 :app:assembleRelease` → `app.kalil.beta` 1.9.1-beta.115 (versionCode
  10901115), 20.1 MB, SHA-256 5e9fbb234bb750ff781c0a94a2479479bfc624ad1cdd9977aca10c208bb7ccac. `release_smoke.py` OK.
- Upgrade over 1.9.0: aapt2 — same package as `kalil-beta-1.9.0.114.apk` (versionCode 10900114 → 10901115); apksigner —
  same fixed beta certificate (D-43/D-44), so it installs over 1.9.0 and keeps the data. Data path: Q12UpgradeFrom190Test
  (a 1.9.0 schema-6 file with real-shaped seed + module + journaled changes reopened by 1.9.1 — identity hash equal, every
  row count equal, the 1.9.0 delete still revertible) green in both gate runs. Delivered as a chat file. Next run number 116.
- Build note: `clean` on a non-UTF-8 locale fails on Hebrew test-class file names → run Gradle with `LC_ALL=C.UTF-8`.

### 2026-12-06 — v1.9.1 merged (PR #33, e6e2ba8) + the one question round
- PR #33 merged to main (after merging main's 012/013 docs in; no android/ change from main). Beta 1.9.1-beta.115
  sent as a chat file; Hebrew report with a 15-minute phone test sent.
- One AskUserQuestion round (four groups covering `ops/questions.md` 2026-12-05 #1–#14): the owner took (a), the
  recommended option, on every one — nothing to change; recorded as answered in `ops/questions.md`.
- **v1.9.1 closed** (merged to main 6ade5b0; beta 1.9.1-beta.115; next run number 116).

## v1.9.2 (012)
Branch `012-watch-and-finish` from main 6ade5b0. State: `ops/qa/release-chain.json` (1.9.2 + 1.9.3 in one run).
- Conflict logged (STEP 0 input): T631/T632 "prune to 3" vs the owner's 2026-12-06 answer to 1.9.1 question #4 (keep
  every restore-safety copy) → the safer reading: nothing in `restore-safety/` or `corrupt/` is pruned automatically
  (`ops/questions.md` › v1.9.2).
- T620 STEP 0: Goldfish review `docs/reviews/2026-12-06_012-goldfish-review.md` — 32 findings (S1 2, S2 7, S3 15,
  S4 8), all accepted → tasks.md › Amendments A-1…A-32 (binding); plan refs re-checked (table in the review); barcode
  doors listed (Add food „ברקוד“ + Food "+" sheet; FR-W61 condition met). No schema/backup change needed. Baseline gate
  = the 1.9.1 double gate (android/ unchanged since e6e2ba8: green ×2, :core 882, :app 2109, coverage 847/847). HC data
  check on the owner's phone: owner item, not waited for (A-26 Toolbox fallback).
- T621 `:core` `WatchWorkouts` (commit "T621: …"): typeOf (A-17 explicit HC ints, verified against connect-client 1.1.0), filters 10/30-walk/600 (FR-W07, A-18), overlap groups ≥ 50 % same type keep the longer (FR-W09), group skipped when any member is stored by id or re-issued (same day+type, start ±5 min, HC source; A-8), typed wins (FR-W08), createdAt = start, 04:00 day + DST. `WatchWorkoutsTest` 60 cases (incl. F66 G1/M1/M2/E1–E4/I1/R1–R3): red 40/60 failing on a stub → green 60/60; `:core:test` 942/942, ktlint + detekt green.
- T622 `:core` `SleepNight` + `SleepLine` (commit "T622: …"; T621 = 674402f): night of D = union of sessions ending D−1 18:00…D 14:00 local (edges included), awake/out-of-bed/awake-in-bed stages (HC ints 1/3/7, verified against connect-client 1.1.0) subtracted once inside the night, < 60 min = unknown, real elapsed time on DST nights (FR-W31); line = known night < 360 min, day == today, 04:00 ≤ now < 14:00, not dismissed that day (FR-W34). `SleepNightTest` 27 + `SleepLineTest` 8 (F68 G1/G2/B1/B2/M1/E1–E3): red 23/35 failing on stubs → green 35/35; gate `ktlintCheck detekt :core:test` green, :core 977/977.
- T623 workouts from the watch — reader + import (commit "T623: …"): manifest READ_EXERCISE/DISTANCE/SLEEP/BACKGROUND (A-12/A-13), `HealthReader` seam + `HealthConnectReader` (A-30, pause/rest segments subtracted, paged), `HealthConnectWorkouts` (only READ_EXERCISE required, distance/background optional; Mutex; foreground from `MainActivity.onStart` throttled 10 min, A-7), `MovementRepository.importWatchWorkouts` (one journaled HEALTH_CONNECT change, plan by `:core` inside the transaction + explicit exists-check, A-10) and `updateWorkout` (A-6 data path), `SettingsStore.healthConnectWorkouts` + denied flag (not portable, A-14), rationale/usage intents → Settings › Health (A-13). Tests: `T623WatchWorkoutsImportTest` 17 (G1, re-import, R1 edit/R2 delete + re-issued id, M1/M2, closed day FR-W16, SC-W2 switch off reads nothing, B1–B3, distance optional, A-10 two runs, A-7 throttle, 7-day window, A-14 portable), `T623HealthConnectContractTest` 5 (A-17 exercise + sleep-stage ints vs connect-client, manifest bans calories/routes, routing); `JournalArchitectureTest` A-5 list + HealthConnectWorkouts. Written with the code (first run red on a compile error in the routing test) → green 26/26; ktlint + detekt green.
- T624 Settings › Health & watch + Movement link (commit "T624: …"): `settings_health` retitled „בריאות ושעון“ (A-21), switch „אימונים מהשעון“ + sub line + status line following `granted()` („אחרון: ריצה, היום 7:10“ / „עוד לא הגיעו…“), denied banner when the flag is on without the grant (A-12), „מה שכבר נכנס נשאר“ when off after imports (FR-W15, questions #7), generic unavailable/needs-update lines, `hc_rationale_extra` ends the section (A-13); `HealthConnectWorkouts.onPermissionResult/disable/recheck`; Movement „לחבר את השעון“ + ✕ „הסתר“ (FR-W02, `DeviceLocalStore.watchLinkHidden`, hidden for good on connect), Movement area open imports (FR-W03 c). Tests: `T624WatchSettingsTest` 9 (status on/none, denied, off keeps, outdated, SC-W2 no watch block, link connect/✕/absent, dialog answer + recheck + disable keeps rows, link persistence); new golden `settings_health` ×8 (looked at each); F08, T610, Areas goldens unchanged and green. Red → green: link test failed (item off-screen in the lazy list) → scroll fix; ktlint + detekt green.
- T625 imported rows (commit "T625: …"): watch mark (Outlined.Watch, decorative) + „מהשעון“ after the duration in the workouts card (Movement area and Progress), start time from `createdAt` on watch rows (A-18), one TalkBack sentence per watch row (`<plurals>` with/without distance, A-21), „ערוך“ in the row dialog → `WorkoutDialog` prefilled (type, minutes, distance, note) → `MovementRepository.updateWorkout` (A-6; one editor for typed and watch rows). Typed rows look exactly as in 1.9.1 (existing goldens unchanged). Tests: `T625WatchRowTest` 2 (mark/time/sentence, typed row unmarked; Edit prefilled, per-keystroke minutes, saves id/type/40/5100), `T625WatchWorkoutCountsTest` 4 (FR-W11: week, move ring, Claude `workoutsThisWeek`, repo day file — each counts the run once after two imports); new golden `workouts_card_watch` ×8 (looked at). Red → green: editor test picked the field by its value (node replaced on input) → by label; ktlint + detekt green.
- T626 the watch before a workout reminder (commit "T626: …"): `MovementAlarms.post()` imports from the watch (when the switch is on) before WORKOUT, WORKOUT_LATER and NUDGE, after the mute check, inside a 5 s `withTimeoutOrNull` + `runCatching` — a failure or a slow Health Connect posts exactly as in 1.9.1 (FR-W14, A-22: the recompute never reads). Tests: `T626WatchBeforeReminderTest` 5 (F67_G1 run imported → no workout reminder, F67_G2 nudge, B1 reader throws → posts, E1 slow reader → posts after the timeout, SC-W2 off → never reads). BUG-106 (Hebrew plural `one` without %2$d, StringParityTest) fixed. Full gate: testDebugUnitTest 2153 tests — gate 2 had F41CloseDaySheetTest and gate 3 had F01OnboardingFlowTest fail once each under full-run load, both green 3/3 alone with --rerun (unrelated flows, no shared code with 012); lintDebug, ktlint, detekt, :core:test 977 green; every Roborazzi golden verified.
- T627 sleep from the watch (commit "T627: …"): `HealthReader.sleepSessions` (sessions + stages, paged) + `HealthConnectSleep` (only READ_SLEEP; foreground from `MainActivity.onStart` after 05:00, ≤ 1 per 30 min, stop once today's night is known — A-16; the night only in a StateFlow in memory, never Room/DataStore/backup/repo/Claude/log — FR-W33, A-15 logs the exception class only), `SettingsStore.healthConnectSleep` + denied flag (not portable, A-14), `DeviceLocalStore` keeps only the dismissed day (`sleepLineHidden`), off clears it and the night (FR-W36); Settings › בריאות ושעון „שינה“ switch + status „אתמול בלילה: ‎5:10‎“ / „עוד אין לילה מהשעון“ / sleep denied line (A-21 string added to copy.md). Tests: `T627SleepReadTest` 15 (F68 G1/G2/B1/B2/M1/R1/I1, A-16 timing, A-12, failure, he bidi) + `T627SleepPrivacyTest` 8 (`SCW3_room/stores/backup/repo/coach/crash/switch_off`, A-15 diagnostics/widgets source scan). Written with the code → green 23/23 first run (the SC-W3 scans check for the 5:10/310 value and the word "sleep"); ktlint + detekt green. Assumption: the night's minutes in memory only (questions #8).
- T628 home sleep line (commit "T628: …"): `SleepLineViewModel` (night from `HealthConnectSleep` + dismissed day + a tick at 14:00 → `sleepLineMinutes` = `:core` `SleepLine.show`), `SleepLineCard` (surfaceContainerHigh line, decorative Bedtime icon, copy `sleep_line` with the time as one LTR run, ✕ „הסתר להיום“ 48 dp touch target), placed on today's home under the header and below the backup banner (never a past day); ✕ writes only the day. Tests: `T628SleepLineTest` 8 (F68 G1 VM + ✕ + I1 + FR-W35 no journal write, G2 7:20, E3 14:00 edge + next day, below the banner + past day, TalkBack/48 dp, he bidi, 200 %, U1 copy). First run red 5/8 (two test-harness fixes: preferences file name; IconButton node is 40 dp → assert the touch bounds) → green 8/8. Goldens: new `home_sleep_line_*` (8) and `settings_health_*` (8) re-recorded intentionally (T627 sleep switch + status line, mockup 1), each looked at. Gate: ktlintCheck + detekt + :app:lintDebug (0 errors) + :core:test 977/977 green; :app:testDebugUnitTest 2185 with 1 failure P507ChangesLargeTextTest (UncaughtExceptionsBeforeTest: a ChangesViewModel coroutine from the preceding ChangesScreenshotTest read the closed TestDb — order/load flake outside 012) → P507 + ChangesScreenshotTest rerun together 3× green; :app:verifyRoborazziDebug full run 2185/2185 green (1 skipped, as before).
- T629 Food item rows (commit "T629: …"; T628 = 02899cc): regression pins first — `T629FoodRowsPinTest` 6 (SC-W2: one-item ⋮ Delete 2 taps/one DELETE group, two selected = one group of 2, meal checkbox = one group of 3, ⋮ Move keeps the id, VM meal ids move/copy the whole meal, one-item row opens the meal editor) written and green on 1.9.1 before the change, green after; SC-W5 baseline measured on 1.9.1 = 4 taps (row → amount → type → Save; `Pin191.SC_W5`). Then: counted meals of 2+ items show one row per item keyed by `FoodItemEntity.id` under a group label (A-20: „מ-Claude“ / „הועתק“ / My-foods meal name / time only; parts FSI-isolated), item ⋮ Move/Copy/Duplicate/Select/Delete, item selection (meal checkbox selects its item rows), `FoodRepository.moveParts/copyParts/deleteParts` (moveItem = moveParts of one, A-9: split on move with ids kept, re-join on revert, last item deletes the meal, one journal group each, partial copies take only their own drink — T420b re-run), item editor in the one edit sheet (×½ ×1 ×2 of the item as logged, `<plurals>` „כל הארוחה (N פריטים)“ keeps the draft, Delete item), TalkBack sentence per item row (name, kcal, source), D-94 lock respected. Bar sentences reuse change_deleted/change_moved(_many) (A-21). Tests: `T629FoodItemRowsTest` 13 (FR-W50…W55, SC-W5 = 3 taps incl. Save ≤ 1.9.1 − 1, D-94, he RTL 200 %), `T629EntryPartsTest` 9 (repo + T420b re-run); new goldens `food_item_rows` ×8 + `food_item_editor` ×8 (each looked at; existing goldens unchanged). Expectations changed with a spec line: F23_G2 taps the item row „Rice“ instead of the joined „Rice + Chicken“ row (FR-W50: a 2-item meal shows item rows; the rig's item tap opens the meal editor, taps unchanged); TodayT419 D4-06 waits for 3 selected rows instead of 2 (A-9: selection keyed by item rows; the dialog „Delete all 3 items of this day?“ unchanged). Red → green: full run 2215 → 3 failed (F23_G2, D4-06 = the two above; P507 known flake, green alone) → fixed; gate ktlintCheck + detekt + lintDebug + targeted tests green.
- T630 add-flow details (commit "T630: …"; T629 = 42357d1; gate: ktlintCheck + detekt + :core:test + :app:testDebugUnitTest 2227 (0 failed, 1 skipped) + lintDebug + verifyRoborazziDebug green): tray item tap → the one editor sheet (A-32: a one-item entry opens the T629 item editor, several items the meal editor; ✕ stays; closes back onto the tray; 1 tap from the expanded tray, A-19), barcode icon at the search field's end (QrCodeScanner, label „סריקת ברקוד“ `search_scan_barcode`, 48 dp touch target, left in Hebrew) and Add food's „ברקוד“ method button removed (A-31; Food's "+" sheet keeps it), „סרוק עוד“ (`tray_scan_more`) as the tray's first line for 10 s after each barcode log of the flow (`AddFlow.scans`, BARCODE source only) → the scanner again, „סיום“/Back from a flow begun in Food hands Food the flow's entry ids (`finishAdd` → `HIGHLIGHT_REQUEST`) → `EntryFocus.highlight: Set<String>` tints them (items of an item-rows meal too) for 2 s and scrolls to the latest; reduce motion = a static tint, no fade (A-11, `Modifier.highlighted`). Tests: `T630AddFlowDetailsTest` 11 (FR-W61 en + he RTL, FR-W62 F63_G6 scan → Scan another first, re-open, gone after 10 s, F63_B2 search/manual never, FR-W60/A-32/A-19 one-item → item editor ×2 Save one EDIT group back on the tray, several items → meal editor, TalkBack „Edit“ + 48 dp, FR-W63 nav from Food / F63_G5 from Today, EntryFocus set, A-11 reduce-motion pixel = the tint at the first frame); F63 re-run: T609AddFlowTest, T609AddFlowNavTest, F170TrayStepTabSwitchTest, F65 J4 green. Expectations changed with a spec line (A-31, the barcode door moved to the field icon): T504 F34_B1 and T477 F32_G2 check the icon „Scan a barcode“ instead of the „Barcode“ button; F65 J4 taps the icon (same tap count); TodayPolishUiTest passes `highlightIds = setOf("e1")` (A-11 rename). Goldens re-recorded intentionally: add_food, add_food_search, add_food_tray, add_food_usual ×8 (field icon, no „ברקוד“ button) + new add_food_scan_more ×8 (first layout squeezed the meal line at 200 % → „סרוק עוד“ moved to its own top line); each looked at. Red → green: first run 1/11 red (IconButton node is 40 dp → assert the touch bounds), then a DB-closed late read and an unsynchronised ×2 → stop VMs before close (as TodayRig), wait for 200 → 11/11 green ×3.
- T631 corrupt-database protection (commit "T631: …"; T630 = a6dbdba): `SafeOpenHelperFactory` wraps Room's callback and replaces `onCorruption` (the framework deletes the file) with `CorruptionState.moveAside` → pure `CorruptMover` (copy db/-wal/-shm/-journal into `files/corrupt/<stamp>/`, fsync, size check, marker `corrupt/PENDING` via temp+rename, then delete side files and the db last; any failure before = originals untouched; never prunes, A-1); `DatabaseVersionGuard.isDamaged` at start → `KalilApplication` flags, moves aside on IO and returns early (A-2 b; `startAfterRecovery()` once the marker clears); `MainActivity` observes the marker (A-3) → `CorruptDataScreen` (NewerDataScreen layout, copy.md strings; also mid-session; before the newer-data screen, F70 M1); restore = Replace of the newest backup exported ≤ the damage (`:core` `RestoreList.preselect(atOrBefore)`, A-2 e), success clears the marker; „התחל מחדש“ asks twice → `SettingsStore.restartOnboarding` → the first-run restore offer, `DataIntegrity` untouched (A-23); share = the kept copy (zip with a non-empty -wal) via `CrashLog.shareIntent` + `files-path corrupt/` (A-4); hard guards while marked: folder backup (incl. Back up now), sync push/pull, repo export, HC workouts (also before a reminder), sleep, weights (A-2 d). No schema/backup change. Tests: `CorruptMoverTest` 8 (G1, I1 copy fails / disk full / short copy / marker rename / delete fails, E1 4 folders), `F70CorruptDatabaseTest` 5 (DoD: real Kalil file garbled header+page → Room callback moves it byte-identical, marker, backup refused and folder bytes unchanged, restore brings the seed back + clears the marker, copy still identical; start check path; callback called directly; R1 start over; share zip/FileProvider), `T631CorruptGuardsTest` 2, `F70RecoveryScreenTest` 3 (Hilt MainActivity: at start, mid-session, M1 with newer data), `RestoreListTest` +1 (:core). Red → green: F70 G1 red with the factory removed (the framework deleted the file) → green; CopyLintTest F44_U1 red on en „Start over“ (a banned loss word) → copy.md en changed to "Start fresh". New goldens `corrupt_*` ×8 + `corrupt_no_backup_*` ×2, each looked at. [D] step in ops/manual-tests.md. Assumptions: questions #15–#17.
- T632 Auto Backup exclusions + one read (commit "T632: …"; T631 = ead25b9; gate: ktlintCheck + detekt + :app:lintDebug 0 errors + :core:test + buildSrc test + :app:verifyRoborazziDebug full unit run 2250 tests, 0 failed, 1 skipped, every golden verified): `corrupt/` added to `backup_rules.xml` and both sections of `data_extraction_rules.xml` (`restore-safety/` was already there, A-27); no pruning of `restore-safety/` or `corrupt/` (A-1 overrides FR-W72's "newest 3"); `FolderBackupWriter.preserveExisting` reads the kept file once and writes those same bytes (FR-W73, A-28). Docs: backup-format.md › damaged database + the Replace side effect (A-29), qa-flows F66 R4. Tests: `T632AutoBackupExclusionsTest` (F70 R2, both paths × legacy/cloud/transfer), `FolderBackupWriterTest` FR-W73 (a second read returns null). Red → green: both red first (missing exclude; `read(source)!!` NPE) → green; backup goldens unchanged. BUG-107 (T631 share test left FileProvider roots cached → T593 red in the full run) fixed with clearFileProviderCache.
- T633 QA F66–F70 (commit "T633: …"; T632 = 2a0e928): `specs/012-watch-and-finish/qa-flows.md` in `qa_coverage.py` FLOWS →
  `--check` 882/900 (18 missing) → 903/903. Catalog: F66 M3/R3 (A-24 pins, assumed #18/#19), F70 M2 (smart-scale refusal).
  New tests: T623 F66_M3, F66_R3 · T626 F67_M1 · T628 F68_I1 (rotation, ✕ kept) · T629EntryParts F69_B1, F69_M1 · T630
  F69_G3 (3 scans, 1+1+1 taps), F69_I1 (process death with the tray editor open) · F70RecoveryScreen F70_B1 (restore
  disabled with its reason, the copy shares via the chooser) · CopyLint F70_U1 (recovery copy = copy.md, no alarm words) ·
  T631CorruptGuards F70_M2 through the new `HealthConnectWeights.WeightSource` seam (gap (a); grant + read behind it, order
  and behaviour unchanged, I05/F129 green; assumed #20 vs A-30). Existing tests renamed with their case ids only (F68_R2 on
  SCW3 backup/repo/coach; F69 G1/U1, G2, E1, E2 ×2, E3, R1). Red → green: F70_B1 failed in full run 1 only (FileProvider
  root cache from an earlier test's files dir — `clearFileProviderCache()` in setup, as F42/T473); compile fixes
  (`Source` name clash → `WeightSource`; `emulateSavedInstanceStateRestore`). Spec: FR-W70/W72 "newest 3" → every copy
  kept (A-1, A-27). [D]: F66 R4, F67 I1 in manual-tests "QA pass 1.9.2 — watch, sleep line and the rest" (Health Connect
  Toolbox, A-26). SC-W1 T623 F66_G1/re-import/F66_R1 + T625 F66_G2; SC-W2 T623/T626/T624/T627 SC-W2 + T629FoodRowsPin ×6;
  SC-W3 T627SleepPrivacy SCW3_* ×7; SC-W4 F70CorruptDatabase „F70_G1 SC-W4“; SC-W5 T629FoodItemRows „F69_G1 F69_U1 SC-W5“.
  Report `ops/qa/report-1.9.2.md`. Full run 1 (before QA-23): 2260 tests, 2 failed (F70_B1 above; F39MealPickerTest
  F39_E1 = the QA-23 flake family).
- QA-23 full-run flakes root-caused (commit "QA-23: …"; test harness only — no production change, no assertion
  weakened, nothing skipped, no retry, no timeout raised as a fix):
  - F39MealPickerTest F39_E1 (red in T633 full run 1: "connection pool has been closed" from
    `LibraryFoodDao.observeRecents`, the cause `TestDb.close` in F39's @After) and P507ChangesLargeTextTest (T628 note:
    UncaughtExceptionsBeforeTest) — one mechanism: a hand-built view model still observes a Room query when the test
    ends; the test's last write makes Room re-run it and the test closes the in-memory database under it; the failed
    coroutine has no handler and kotlinx-coroutines-test (which Compose's v2 rule runs under) reports it in that test or
    the next runTest — P507 follows ChangesViewModelTest/F110/F116 in the same package, none of which stopped its
    ChangesViewModel/ChangeBarViewModel. Red: `TestDbCloseTest` (40 rounds of observe → write → close) failed 2/40
    without a stop ("connection is closed"; with the collector-side `inTransaction` check also "re-open an
    already-closed object") → green 3×40 with `stopViewModels` before the close. Fix: every view model those classes
    build is stopped before `TestDb.close()` (F39MealPickerTest, ChangesScreenshotTest, ui.changes ChangesSheetUi /
    ChangesViewModel / F110 / P507 / Q04 / ChangeBarViewModel, and through `rig.made` ChangeBarUi, R3OneUndoSurface).
  - F41CloseDaySheetTest: TodayRig stopped Today/Close/Med/History view models but not its change bar (`rig.bar`, a
    journal observer every close-day test hosts) nor a second `newVm()` — the same leak, now in `made`. And
    `stopViewModels` itself: its `runBlocking { join() }` ran on the Robolectric main thread, where a cancelled
    `viewModelScope` coroutine coming back from a read must resume — so it gave up silently after 2 s and the database
    closed under the read. It now idles the main looper while it waits, and a view model still running after 10 s fails
    its own test (loud, never silent; not a longer wait as a fix).
  - F01OnboardingFlowTest J1 (gate3 12:10 UTC: AssertionError at the area card's `assertExists` right after the scroll
    to it): not reproduced (3 runs under 4 CPU hogs, and at a faked 12:07 local via TZ, all green); inferred: home is a
    lazy list fed by several flows and one arriving late (first-run tips, banner, status line) moved the just-scrolled
    card out of composition before the separate check. `scrollHomeTo` scrolls and checks "exactly one composed" in one
    wait until the list has settled (same assertion); the status line is clicked with the B41 `clickOnScreen`.
  - Proof — gate script twice in a row (`clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks`,
    buildSrc test, verifyRoborazziDebug + assembleDebug, qa_coverage): run 1 A/B/C green — :app 2261 tests, 0 failed,
    1 skipped (BackupFixtureTest's opt-in writer); :core 978/978; buildSrc 25/25; verifyRoborazziDebug + assembleDebug
    green (12m05s); qa_coverage 903/903. Run 2 A/B/C green — :app 2261, 0 failed, 1 skipped; :core 978/978; buildSrc
    25/25; step C from the build cache (same inputs as run 1's verified goldens); qa_coverage 903/903. No flaky test in
    either run. Schema 6 (`FROZEN_V6_SHA256` unchanged), backup format 4, goldens untouched.
- T634 review fixes (code `117ee22` "T634: review fixes — code"; docs "T634: review fixes — docs"): release-owner rulings
  on the fresh review (R-1…R-14), ponytail (PT-1…PT-15) and drift (D12-01…D12-12); Resolution sections appended to
  the three review files. Code: R-1 (D-79, question #22 assumed (a)) share offered only for a readable copy with the
  module off, after `corrupt_share_confirm`; R-2 (BUG-109) re-read every 30 min until a full night or 14:00 (`:core`
  `SleepLine.readAgain`); R-4 `corrupt_no_folder` / `corrupt_no_backup`; R-6 DeviceLocalStore I/O off Main at the call
  sites + `DatabaseVersionGuard.probe` (PT-15); R-7 `todaysNight`; R-8 re-issued match ignores an edited type (`:core`);
  R-9 no auto-hide under TalkBack; R-10 `Role.Button`; R-11 `day_and_time`; PT-4 (BUG-108) `moveParts` takes an
  itemless whole meal like `move()`; PT-1/2/3/5…15 applied (kept what the review kept); D12-11 comment + contract line
  (no new enum value). Tests added: SleepLineTest ×3 (R-2), T627SleepReadTest R-2 partial→full night + R-7,
  T629EntryPartsTest BUG-108, T624WatchSettingsTest PT-8, T630 R-9 + Role.Button assert, F70CorruptDatabaseTest T634_R1,
  F70RecoveryScreenTest ×2 (module on / module off + confirm), CorruptScreenshotTest no-folder matrix. Red → green: with
  the main sources at 1f69d74, 5/43 targeted tests failed (BUG-108, R-2 ×2, T630 Role.Button, R-9) → green with the
  fixes. Expectations changed with a ruling line: T627 A-16 (A-33, R-2: reads again at 08:40), WatchWorkoutsTest A-8
  (A-33, R-8: an edited type still matches), F70 "No backup folder is set" (A-34, R-4), F70_B1 an unreadable copy is
  not shared (A-34, R-1). Goldens: `corrupt_no_backup_light_{en,he}_100pct` re-recorded (new wording), new
  `corrupt_no_folder_light_{en,he}_100pct`; each looked at; other goldens unchanged. Full run 1: 2270 tests, 1 failed
  — F70RecoveryScreenTest start-over ("no such table: weight_entry"): the test's @After deleted the database while the
  onboarding screen's view models still queried Room (@After runs inside the activity rule) — QA-23 family, harness
  only: the delete moved to the setup rule's `after()` (outer to the activity rule); class 6/6 green. No schema change
  (6, `FROZEN_V6_SHA256`), backup format 4, backup goldens untouched.
  - T634 double gate (`clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks`, buildSrc test,
    verifyRoborazziDebug + assembleDebug, qa_coverage) at e80ed97, twice in a row: run 1 A/B/C exit 0 (13m59s / 8s /
    11m02s), qa_coverage 903/903; run 2 A/B/C exit 0 (15m38s / 10s / 9s, step C from the build cache) — :app 2270 tests, 0 failed, 1 skipped (BackupFixtureTest's
    opt-in writer); :core 981/981; buildSrc 25/25; qa_coverage 903/903. No flaky test in either run (F70 start-over
    green both times). Schema 6, backup format 4, backup goldens untouched.

### 2026-12-06 — v1.9.2 release checkpoint (T635)
- REL commit `58dc739`: `android/version.properties` PATCH=2 (1.9.2); CHANGELOG `[1.9.2]` (en + he lines, known issues
  A-29 and R68's residual, counts); README current version + optional watch features; PRIVACY's Health Connect row
  (workouts, sleep in memory only, calories burned never); D-95…D-98 and R67…R71 shipped in 1.9.2 (A-25, no new rows;
  R68 residual kept); CLAUDE.md D-01…D-102, 012 "Amendments A-1…A-34 bind", current state 1.9.2.
- `whats_new_version` stays `1.8.0` (1.9.0 showed the „מה זז“ card, 1.9.1 kept it — owner (a) 1.9.1 #12): no What's new
  dialog for 1.9.2; `ops/questions.md` 2026-12-06 #23 assumed (a), to confirm.
- Gate after the bump (`scratchpad/gate2.sh`, `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest
  --rerun-tasks`, buildSrc test, verifyRoborazziDebug + assembleDebug, qa_coverage) at 58dc739: A/B/C exit 0 (14m56s /
  4s / 10m39s) — :app 2270 tests, 0 failed, 1 skipped (BackupFixtureTest's opt-in writer); :core 981/981; buildSrc
  25/25; goldens verified; qa_coverage 903/903. No flaky test.
- Migration proof (kalil-migration check, no schema/backup change in 1.9.2):
  - `MigrationTest.FROZEN_V6_SHA256` = 88460a1b68b7161f467388d312eae99977ae64911b25a915e44293c4de2f90bc, unchanged vs
    origin/main 800b41f; `sha256sum android/app/schemas/app.kalil.data.KalilDatabase/6.json` = the same value on this
    branch and on origin/main (schema JSON 6 unchanged; no 7.json).
  - `BackupSerializer.CURRENT` = 4 on both (backup format 4 unchanged).
  - `git diff --stat origin/main -- android/app/schemas android/app/src/test/resources/fixtures` is empty (backup
    goldens backup-v1…v4.json byte-identical). `contracts/backup-format.md` only gained the 1.9.2 "Damaged database"
    and A-29 notes (documentation; no field changed). MigrationTest 13/13 and Q12UpgradeFrom190Test green in the gate.
- Local beta run **116**: `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=116 :app:assembleRelease` → `app.kalil.beta`
  1.9.2-beta.116 (versionCode 10902116), 21,236,196 bytes (20.3 MB; +135,416 bytes vs 1.9.1-beta.115), SHA-256
  0f4332dc871bf9aaf6e151faf480815a87f1d141be47ee20d02cc16e32950327. `release_smoke.py` OK (117 serializers, 12
  components, 5 workers, 0 missing). Upgrade over 1.9.1: aapt2 — same package as `kalil-beta-1.9.1.115.apk`
  (10901115 → 10902116); apksigner — same fixed beta certificate (SHA-256 3f247ba3…13d11684), so it installs over
  1.9.1 and keeps the data; schema 6 unchanged, so the 1.9.1 database opens as is. Internal chat file only (D-92),
  never published. Next run number 117 (`ops/local-release.md`).
- Checkpoint: T620–T635 done; Goldfish A-1…A-32 + review amendments A-33/A-34; fresh, ponytail and drift reviews
  resolved (T634); BUG-106…109 fixed with regression tests; QA 903/903 (F66–F70 added); [D] cases F66 R4, F67 I1 and the
  device corrupt-file path in `ops/manual-tests.md`. Owner actions: the one AskUserQuestion round (`ops/questions.md`
  2026-12-06 v1.9.2 assumed list, incl. #21–#23), PR/merge by the release owner, then Actions › release (D-92).
- **v1.9.2 closed** (branch `012-watch-and-finish`; beta 1.9.2-beta.116; next run number 117).

## v1.9.3 (013)
- 2026-12-06: v1.9.2 merged to main (PR #35, 0ab3219); beta 1.9.2-beta.116 sent. Branch `013-bubble-brand` from
  0ab3219 (includes the owner's restored companion 16 and the Design/android-skills plugin declaration). Plugins are not
  loaded in this session; reviewers read their SKILL.md files from clones. Skill advice is input, not authority
  (owner 2026-12-06): P1–P16, design-system §P/§Q and the constitution win. T651: edge-to-edge on every screen.
- Baseline: android/ at 0ab3219 equals the 1.9.2 release tree (gate green at 58dc739 + doc-only merge c366dfd).
- T640 STEP 0 (docs only, no code, no Gradle): Goldfish review `docs/reviews/2026-12-06_013-goldfish-review.md` —
  36 findings (S1 2 · S2 11 · S3 15 · S4 8, 5 rejected) → tasks.md Amendments A-1…A-36 (S1: `planStart` = earliest of
  createdAt / first weight / first target row, so a reinstall + Merge never freezes the owner's target; safety offers
  applied through the existing writers with an in-screen „בטל“, never journaled or labelled). plan.md file:line refs
  re-checked against 0ab3219 ("re-checked T640"). `specs/013-bubble-brand/placement-map.md`: 51 screen rows + 17 empty
  states (19 + 6 bubbles placed) and 21 `setSmallIcon` calls in 11 files + the tile (4 medication → `ic_stat_plain`).
  No schema / backup change confirmed. Questions 1–11 logged.
- T641 assets: `android/scripts/export_bubble.py` (Pillow, deterministic; `--check` re-exports and compares bytes —
  OK) wrote 52 WebP files from `docs/brand/bubble/chatgpt/` (sources untouched): launcher foreground/background/
  monochrome × 5 densities (lossless), the alpha's slate background in `src/debug` (the same gradient, #56645F→#3E4C47),
  `ic_stat_kalil` + `ic_stat_plain` (face holes filled by an outside flood fill) × 5 densities, and 22 bubbles at 480 px
  (q90, lossless alpha; moods × 0.94; A-29: no REMINDERS, suitcase, draft_05/07; BREAK reuses `bubble_sleepy`, A-21).
  Budget: 372,594 bytes of 1,500,000 (bubbles 326,886 · launcher 38,284 · notification 7,424); debug APK entries
  +370,122 bytes vs the 1.9.2 tree. Deleted the aperture vectors (`ic_launcher_foreground.xml`,
  `ic_launcher_monochrome.xml`, `ic_stat_kalil.xml`, A-31) and `kalil_launcher_background` (main + debug);
  `mipmap-anydpi/ic_launcher.xml` points at the mipmaps. Tests: new `T641BubbleAssetsTest` (5: sources unchanged since the
  export, outputs byte-identical to the lock, no stray brand asset / launcher colour, densities + alpha slate + budget,
  A-29 kinds) red (no lock/assets) → green; `T492AppLabelTest` slate check now compares the alpha's and the daily
  app's background WebPs and the monochrome ref is `@mipmap/` (FR-B01: the colour layer became the gradient) — 3/3 green.
- T642 theme (FR-B06, A-9, F73): the brand lives in `android/tools/gen-colors.mjs` (`BRAND` ink/cream/mint/night;
  KALIL seed = ink, neutrals from each mode's surface hue — cream by day, night by night); regenerated `Color.kt` (+
  `BrandInk/BrandCream/BrandMint/BrandNight`) and `KalilSchemes.kt` — only the six `kalil*` schemes changed, Forest/
  Ocean/Sunset/Mono byte-identical, `KalilDataColors.kt` untouched. Light: surface/background cream and primary ink at
  every contrast level; standard: onPrimary cream, primaryContainer mint, onPrimaryContainer ink. Dark: surface night;
  standard primary mint / onPrimary ink. Medium/high keep their generated stronger pairs. `ThemeQualityTest` +3 (brand
  roles in all six schemes and the v1 `KalilLightColors/KalilDarkColors` names; "mint never text on cream": mint/cream
  1.29:1 and no Kalil light text role is mint, each ≥ AA on cream; medium/high never weaker than standard for the text
  pairs) red (no brand tokens) → green 7/7; F14_G2/G3 and the data-colour tests unchanged and green. Container pairs
  in medium contrast are M3's (AA, not ≥ standard — question #13). Goldens: 740 Kalil-theme PNGs re-recorded (the
  other-theme 8 unchanged), reviewed as contact sheets light/dark/he/en/200 %: cream surfaces, ink buttons, mint
  containers, night dark; no clipping or layout change.
- T643 `KalilBubble` (FR-B04, plan §2, A-21, A-29, A-35, SC-B2): `ui/components/KalilBubble.kt` — `BubbleKind` (23 kinds;
  no REMINDERS, A-29; BREAK → the SLEEPY art, A-21), `BubbleSize` 40/72/160 dp, idle float ±2 % over 3 s and a GLOW alpha
  pulse in the draw layer only; active only when animate && !reduce-motion && on screen (non-empty `boundsInWindow`)
  && lifecycle ≥ STARTED. Infinite animation (`withInfiniteAnimationFrameMillis`, so compose-rule tests never wait on
  it) with a 1 ms yield between frames: without it a paused Robolectric looper's idle() looped forever in
  `captureRoboImage` (found while recording; the future T645 screenshots need it too). Decorative unless a description
  is passed. `EmptyState(…, bubble: BubbleKind? = null)` draws one LARGE bubble above the title (A-35). Not placed on any
  screen (T645); launcher/splash/notifications untouched (T644). Tests: `T643KalilBubbleTest` 4 (every kind → its
  drawable and loads, sizes, decorative vs described, EmptyState bubble decorative) + `F72BubbleFramesTest` 8 (frame
  clock via `LocalBubbleFrameObserver`: frames while seen, GLOW, none under reduce-motion / off-screen / background /
  animate=false, stops in background and resumes, screenshot harness still) red (no component) → green 12/12 (4 + 8).
  The first full verify failed on the 2 new bubble goldens only (the float had run some frames before capture in
  the full order): `captureMatrix` now provides `LocalBubbleMotion = false`, so goldens hold the rest pose (phase 0,
  the first frame a person sees); re-recorded, identical bytes expected in every order. Goldens: `components_bubble_*` and
  `components_empty_bubble_*` (8 + 8, new), looked at light/dark/he/en/200 %. ThemeQualityTest: one T642 test renamed
  for ktlint's line length (no assertion changed).
- T644 icon, splash, notifications (FR-B01…B03, A-14, A-27, SC-B1): `res/values-v31/themes.xml` (`windowSplashScreenBackground`
  = `kalil_splash_background` #0F3B30; no splash library; API 29–30 unchanged). `ui/ColdStartBlink.kt`: launcher cold start
  only (`ACTION_MAIN` + `CATEGORY_LAUNCHER`, fresh activity, once per process), not in onboarding, none under reduce-motion,
  frame #1 → closed eyes → frame #1 → fade = 480 ms, no pointer input, semantics cleared (test tags only); wired in
  `MainActivity.AppContent` (a candidate keeps the splash ink until the start screen is known). The blink frame
  `ic_launcher_foreground_blink.webp` × 5 densities comes from `export_bubble.py` (+ `icon-foreground-blink.png` input,
  lock regenerated, `--check` OK): 57 files, 395,848 bytes (+23,254 vs T641) of 1,500,000. The 4 medication `setSmallIcon`
  calls (MedActionReceiver main + public, MedAlarmPlanner main + public) → `ic_stat_plain`; the other 17 and the tile keep
  `ic_stat_kalil`. Tests: `F71MedicationGlyphTest` 2 (dose, answer, task: main + public icon) red (ic_stat_kalil) → green;
  `T644NotificationIconsTest` 2 (21 calls in 11 files per placement-map §3, nothing else names ic_stat_plain, tile);
  `T644ColdStartBlinkTest` 4 (intent rule, once/onboarding/reduce-motion, timeline with a click through the overlay, v31
  theme) + `T644ColdStartAppTest`/`T644ColdStartOnboardingTest` (real MainActivity: blinks once over Today, not after a
  recreate, never in onboarding) red (no ColdStartBlink) → green; `BrandIconScreenshotTest` 4 — goldens `brand_icon_48dp`
  (daily ink, alpha slate, themed light/dark), `brand_glyph_24px` (24 dp + 24 px, both glyphs), `brand_splash` (looked at;
  unit tests use debug resources, so the splash golden shows the alpha's slate) + a 24 px white/alpha pixel check.
  `T641BubbleAssetsTest` brand regex + density list extended with the blink frame (an extension, the T644 line of
  plan §1/FR-B03). Question #15.
- T645 placements (FR-B05, A-3, A-4, A-13, A-16…A-22, A-36): 21 of the map's T645 placements — Welcome WELCOME + wordmark
  „קליל“ / „קליל. ושבע.“ (new `tagline` string, Rubik ExtraBold), Your day MORNING (onboarding only), last step NICE_JOB,
  calm hero SICK_DAY / BREAK (none with the medication card or in Travel), Water / Movement header SMALL, Settings place
  titles BACKUP / FASTING / WATCH (`placeBubble`), Claude problem OOPS, close-day all-logged CLOSED (none with the
  medication module), photo sheet PHOTO, craving wait CRAVING (only with the coach row between it and the kcal line),
  corrupt SAFE / restore-failed OOPS, newer data SAFE (screen now scrolls), empty states E1 THINKING, E2/E3 PROGRESS,
  E6 WEIGHT, E7 FOOD, E8 SETTINGS. Each replaces an icon or fills an empty space; no medication route, celebration or
  safety screen has one. `BubbleKindKey` semantics marker (decorative, never read). `T645BubblePlacementTest` 74 (every
  row of the map at 100 % + 200 %, banned kcal/kg/g/protein/BMI text never in the row or within 48 dp; a self-check
  that the walker fails a bubble beside a kcal number) red (no marker, no placements) → green. Goldens: new
  `BubblePlacementScreenshotTest` 14 tests + `changes_sheet_empty`; re-recorded area_water/movement,
  claude_no_block, corrupt ×3, handoff_source ×2, onboarding_found/restore — all looked at; verify before recording
  failed in exactly those 9 tests, every other golden unchanged. Full gate found BUG-110 (More ways revealed GitHub restore
  under the fold on a small screen once the bubble was there): failing WelcomeMoreWaysTest A-08 → bring-into-view fix → green;
  the A-08 test now scrolls to "More ways" first (Robolectric 320×470 dp default). Checklist: manual-tests › "QA pass 1.9.3".
  Question #16.
- T646 `:core` early weeks + activity default (FR-C01/C02, A-1, A-8, A-28, A-33, A-34; commits 88e3088 golden + T646).
  **Golden first (T646a, 88e3088)** from the unchanged 1.9.2 code: fixture `core/src/test/resources/sc-c1/fixture-60d.csv`
  (60 owner-like days); `:core` `ScC1GoldenTest` → `adaptive-golden.txt` (75 AdaptiveResult lines: four profiles chained
  over Sundays + a daily sweep; UPDATED/CLAMPED/FLOOR/not-enough) and app `ScC1TargetHistoryGoldenTest` →
  `target-history-golden.txt` (32 target_history rows: week, estimate, target, complete, reason text, algorithm 1, for a
  profile created 400 days ago / on day 0 / re-created today by a Merge restore). Golden evidence: green on the old code
  (core 2/2, app 1/1) and green, byte-identical, on the new code — plus new variants `planStart` null / 400 days ago /
  Merge (`AdaptiveTdee.planStart`) all equal the same file; never re-recorded. Code: `AdaptiveInput.planStart`,
  `NotEnoughReason {DATA, EARLY_WEEKS}`, `EARLY_SKIP_DAYS` 14, `EARLY_WEEKS_DAYS` 28; the first two weeks are dropped
  (intake + weights, before the trend) only while they reach into the 21-day window, so from day 35 the result is the
  null one; `AdaptiveTdee.planStart` = earliest of profile day / first weigh-in / first target week (A-1), null before
  `EARLY_WEEKS_FROM` 2026-12-07 (existing plans keep 1.9.2 targets — question #17); `WeeklyTarget` passes it;
  `Reason.notEnough` stores `EARLY_WEEKS;weighins=…;complete=…;required=…;history=…` (wins over NO_WEIGH_INS); worker +
  Progress show `reason_early_weeks` (= calc_early). `ALGORITHM_VERSION` stays 1; no schema/backup change.
  `Onboarding.DEFAULT_ACTIVITY` = SEDENTARY in `SetupUiState`; rows show copy.md §3 `act_*` + `act_hint` (old
  `activity_*_hint` removed; labels kept for T648 „{level}“ — question #18). Tests: `EarlyWeeksTest` 11 (day 27
  EARLY_WEEKS / day 28 Updated, water weeks ignored, D-91 never above maintenance, precedence, null = old = day −35,
  Merge, gate, default) red (compile) → green; `EarlyWeeksWeeklyTargetTest` 3 (SC-C2 rows, Merge restore day 60, stored
  code + notification) red with `planStart` unwired (2 of 3 failed) → green; `SetupViewModelTest` +2 (SEDENTARY default
  saved; A-33 editing LIGHT keeps LIGHT); `CopyLintTest` +1 (act_*/reason_early_weeks = copy.md). Expectation changes
  justified by FR-C02: `SetupViewModelTest` picks LIGHT explicitly for its LIGHT numbers; `F01OnboardingFlowTest`
  expects the untouched default (SEDENTARY) with the app's per-body floor (1,850) and taps the new „Sedentary — …“ row.
  BUG-111 (test harness: F01 clicked a clipped „המשך“ while „היום שלי“ was still growing) red 3/6 → green 8/8.
  Goldens re-recorded only for `onboarding_setup_profile` ×8 (looked at). Gate: ktlint, detekt, `:core:test` 996/996,
  `:app:testDebugUnitTest` 2403 (1 skipped, 0 failed), lintDebug, verifyRoborazziDebug — green.
- T647 safety check (FR-C03, A-2/A-5/A-11/A-12/A-15/A-32/A-36, F75): `:core` `SafetyCheck` (five answers → offers:
  pregnant → maintenance, breastfeeding → pace ≤ 0.5 + floor ≥ 1,800 (loss only, never if stricter), eating disorder →
  professional support, low-sugar medicine → talk to a doctor, kidney → protein 0.8 g/kg of the latest weigh-in; „חזרה
  לירידה במשקל“ only with none in maintenance and goal < trend; `apply` only tightens, maintenance wins) test-first.
  `SafetyApplier` uses the existing writers (`ProfileRepository.save`, `WeeklyTarget.startMaintenance`) in one
  transaction with an in-memory before-snapshot for „בטל“ (A-2: not journaled, R61 green). Answers live only in
  `SafetyCheckViewModel` memory (no SavedStateHandle/rememberSaveable; forgotten on finish and onCleared); only
  `safetyCheckDone` in DeviceLocalStore. Onboarding step after the profile save in the profile frame (no new stored
  step), Settings › „היעד שלי“ button (editing only), home card after „מה זז“ with ✕. `SetupViewModel` editing follows
  stored pace/floor changes so a later Save keeps an accepted offer. Tests: `SafetyCheckTest` 18 (G1–G5, M1 every
  combination, E1 stricter, A-11 trend, apply, D-91 grid 2,048 cases, A-12 toString) red (compile) → green;
  `T647SafetyCheckTest` 14 (G1 + undo tombstone, R1 restore, G2–G5, M1, decline, none, E1, A-11, Back, I1 process
  death, toString, Settings sync) red → green; `T647SafetyPrivacyTest` 6 (SC-C4: onboarding accept, decline, Settings,
  card, process death — Room all tables + change_journal 0, DataStore, DeviceLocalStore, backup JSON format 4,
  data-repo export, coach context/prompt, logs, crash report; plus a planted-answer control that must be found);
  `T647SafetyAppTest` 2 (Hilt app: saved-instance Bundle has no answer, viewModelStore.clear + recreate → clean; A-32 ✕);
  `T647SafetyUiTest` 8 (TalkBack checkboxes, before → after, 48 dp at 100/200 %, RTL bidi, card, A-15, source scan);
  `CopyLintTest` +1; `T645BubblePlacementTest` +4 (A-36). Expectation changes justified by A-5 (the safety step comes
  right after the profile save): `F01OnboardingFlowTest`/`F01OnboardingResumeTest` pass the step after „Start using
  Kalil“, and SM-F-02 Back from „היום שלי“ lands on the safety step first, then the goal. Goldens new: safety_question,
  safety_offers, safety_applied, home_safety_card, settings_goal_safety (×8 each, looked at); none re-recorded. Gate:
  ktlint, detekt, `:core:test` 1014/1014, `:app:testDebugUnitTest` 2443 (1 skipped, 0 failed; one run timed out
  `F23F24DataTest` F23_B1 under parallel lint — 6/6 alone and green in the verify run), lintDebug, verifyRoborazziDebug
  — green. Questions #19–#25.
- T648 „על קליל“ (FR-I01/I02, A-6/7/10/15/22/23/24/25/26/30): docs first — copy.md §1–§2 (A-7 Claude line, A-10 keys
  `calc_at_maintenance`/`calc_learned`/`calc_rest_days`/`calc_protein_set`, reworded `calc_weekly`, A-26, A-30 masculine
  „איך קליל מחשב“; + section headings, „למה?“ texts, sources and `calc_bmi` from nutrition-method §1–§5, question #27);
  `docs/nutrition-method.md` §1.4/§1.5 (maintenance below the floor; floor default for new profiles), §2 (rest days,
  PACE exception), §4 (stored protein), Constants `Bmr.*` + more rows, parse rule. `:core`: `Bmr.*`, `PROTEIN_G_PER_KG`,
  `PROTEIN_ROUNDING`, `KEEP`, `NEW` → internal (no behaviour change); `MethodConstantsTest` (2: doc = code for 38
  constants both ways, parser catches drift) reads the doc via `kalil.methodDoc` + `inputs.file` — red with a drifted
  alpha (0.12) → green. App: `AboutDest(page, section)` replaces the More dialog (row label `about_row` „על קליל“);
  `ui/about/AboutScreen.kt` (page 1 WELCOME LARGE + wordmark/tagline + A-7 text + rows to pages 2/3 + the unchanged
  `AboutSection()`; page 2 six sections with his numbers, „למה?“ + source each, disclaimer; page 3 the A-22 static mood
  row); `CalcExplain` reads `CurrentTarget.initial`/`kcal` and the latest live estimate (learned only after a real
  update), example before setup. Links (48 dp text buttons, `CalcLink`): Today under the ring (not in CALM), Progress ›
  targets (weekly section), Settings › „היעד שלי“ (question #25 closed). Tests: `T648AboutTest` 14 (3 personas = the
  app's numbers, manual, at-maintenance + protein set, example, why/source at 200 %, link lands, page 1, More row, he
  title, 3 links), `T645BubblePlacementTest` +6 (rows 21/22/23 × 100/200 %), CopyLintTest +2 (word for word; A-25
  dietitian-claim ban) — red (no keys/screens; BUG-088 judging word „לטעות“ and StringParity % in English caught on the
  way, reworded) → green. Expectations changed per A-6: `T612MoreTest` Hebrew row „על קליל“, `Q05MainThreadDbTest`
  walks About as a place (+ the calc page). Goldens: new `about_*` (28), `today_calc_link`/`progress_target_calc_link`
  (4+4); re-recorded `more*` (row label, 16) and `settings_goal_safety` (both A-15 buttons, 6) — all looked at.
  Note: the first runs failed with "Unable to load Robolectric native runtime" / corrupt test metadata — the disk was
  full (178 MB free); freed the Gradle build cache (11 GB), stale Robolectric extracts and build reports.
- T649 What's new + consistency pass (FR-B08/B09, A-22, A-35): `whats_new_version` 1.9.3 with one line (en „Kalil has a
  new face, and now explains how it calculates.“ / he „לקליל יש פנים חדשות, ועכשיו הוא גם מסביר איך הוא מחשב.“), the
  1.9 medication line array emptied. Expectations changed per FR-B09 (one line for 1.9.3): `TodayRound2FixesTest` FT2-07
  ×2 and `F46FirstTimeTest` F46_U1. Token audit (no Color literals, no raw sp): `AreaCard` 12 dp → `ChipShape`,
  `StoryScreen` 28 dp → `HeroShape`; the About footer no longer doubles the 16 dp screen margin (`AboutSection(modifier)`);
  the rest matched. D-65 aperture files → `docs/brand/archive/` (`git mv`, „retired“ note), README header, design-system
  §N/§Q/Part B §8 (A-35), decisions D-65 updated; no app resource of the old mark remains. Gate: ktlintCheck, detekt,
  `:core:test` 1016/1016, `:app:verifyRoborazziDebug` (full `testDebugUnitTest`) 2471 (0 failed, 1 skipped; F23_B1 green;
  no golden diff after the token fixes), `:app:lintDebug` 0 errors — BUILD SUCCESSFUL.
- T650 QA F71–F76 (seven shapes, kalil-qa): `specs/013-bubble-brand/qa-flows.md` in `qa_coverage.py` › FLOWS;
  `--check` 964/964 (61 new cases: 53 [A], 8 [D] → `ops/manual-tests.md` › "QA pass 1.9.3 — icon, colours, about").
  Catalog (assumed #29/#30): F1 → U1, S1 → E3, G1–G5 one line each, ids added for every table cell without a bullet;
  F72 B1 reworded (a kind is a compile-time enum: no runtime "missing picture" path). 18 new tests, red → green while
  writing (setContent twice, the merged IconButton description, touch bounds, a page too short to scroll — test fixes,
  no product change): `F72BubbleQaTest` 5 (B1 M1 E3 I1 U1), `F71WelcomeLargeTextTest` E3, `F73ThemeSwitchTest` M1 I1,
  `:core` `F74EarlyWeeksQaTest` B1 E1, `F74EarlyWeeksAppTest` E2 (02:30 → logical day 0, first update day 28; 04:30 →
  day 35) E3 (Jerusalem DST day 19, first update day 28) I1 (killed Sunday run → one row on day 29) R1 (old backup →
  no early weeks), `F74SetupActivityTest` U1 ×2, `F76AboutStateTest` I1 R1. ~50 existing tests got their case ids in the
  name (bodies unchanged; six names shortened for the 120-column limit). SC-B1…B5 / SC-C1…C4 → tests and the owner's
  definition of done in `ops/qa/report-1.9.3.md`. APK (SC-B5): beta-channel release build 21,736,720 bytes =
  +500,524 vs 1.9.2-beta.116 (≤ 1,500,000). No bug (BUG-112 stays free). Recommendation: ship to T651.
- T650 double gate (`clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks`; buildSrc tests;
  `:app:verifyRoborazziDebug :app:assembleDebug`; `qa_coverage.py --check`), two consecutive runs at ee90719, both fully
  green: run 1 — `:core` 1018/0, app 2487 (0 failed, 1 skipped), buildSrc 25/0, lint clean, Roborazzi verified (no golden
  diff), APK built, coverage 964/964; run 2 — identical counts, all green. No flaky test under load.
- T651 review fixes A (10aa2a0; fresh review R-1…R-14 per the release owner's rulings; T651 stays open for part B):
  R-1 BUG-112 `PlanStart.of` = the day a weigh-in was written (`createdAt`), so Health Connect back-dated readings never
  shorten a new plan's early weeks (A-1 Merge case holds; SC-C1 goldens byte-identical). R-2 BUG-113 pregnancy offer
  also turns a manual target off (`ProfileSnapshot.manualTargetKcal`, before → after `safety_manual_off`, „בטל“ restores).
  R-6 BUG-115 onboarding goal step follows the stored profile. R-3 BUG-119 `Modifier.navHostFrame` consumes the root
  insets (all 14 top-bar screens checked); R-4 BUG-120 recovery screens `safeDrawingPadding`; R-10 BUG-121 `imePadding`
  on scrolling forms. R-9 BUG-122 `SecureWindow` on the safety check. R-7/R-12 BUG-123/124 blink + ink only API 31+,
  `SystemBarIcons` follows the app's Light/Dark and stays light over the ink, What's New behind `AfterColdStartBlink`,
  ink until the appearance is read. R-11 BUG-117 early-weeks line only for a new plan; R-14 BUG-114 offers' toString
  hidden, BUG-116 calm `safety_failed` on a DB error (nothing logged, SC-C4), BUG-118 merged wordmark heading, About
  `contentPadding`, BUG-125 window background cream/night (= PT-7). R-5 kept (cutoff 2026-12-07 noted in
  nutrition-method §2); R-8 → question #31 (also #32 secure window scope, #33 failure copy). Copy: copy.md §4 +2 keys;
  CopyLintTest safety key count 21 → 23 (justified by R-2/R-14 rulings). Red → green: 4 behavioural tests red on the
  old code (BUG-112, BUG-113, BUG-115 ×2), then all 19 new app tests red with each fix neutralised (`EdgeToEdgeInsetsTest`
  8 — real 40 dp status / 48 dp nav / 500 dp keyboard insets, `T644` 3, `T648` 2, `T647` 6) and `:core` 2 red → all
  green. Goldens: none changed (zero insets in Robolectric; verify clean). Gate: ktlintCheck, detekt, `:app:lintDebug`
  clean, `:core:test` 1020/0, `:app:testDebugUnitTest` 2508 (0 failed, 1 skipped), `:app:verifyRoborazziDebug` 2508
  (0 failed, 1 skipped, no golden diff) — BUILD SUCCESSFUL.
- T651 review fixes B (6c9668d; ponytail PT-1…PT-11, design DS-1…DS-24 per the release owner's rulings): PT-1 BUG-126
  `formatPace` (2 decimals) everywhere; PT-2 `CurrentTarget.learnedMaintenance`; PT-3 About reads `observeLatest()` +
  `observeFirstWrittenAt()` (a DAO query; R-11's day 0 kept, AboutViewModelTest ×2); PT-4 `components/CalcLink`; PT-5
  `CalcSection(heading, why, source)`; PT-8 `TargetCalculator.proteinG`; PT-9 `Reason.notEnoughCode` in the worker;
  PT-10 `BubbleTitle(size, style, heading)`; PT-11 `TargetCalculator.DEFAULT_ACTIVITY` (`Onboarding.kt` gone); PT-6 kept.
  DS-1 BUG-127 Hebrew ranges in LRI…PDI + CopyLint rule; DS-2 BUG-131 1 dp ink outline at 12 % on light surfaces;
  DS-3 BUG-128 footer out of the FAB lane; DS-4/DS-5 empty states (copy.md §6); DS-6 „לגביך/ייך“; DS-7 card copy +
  „להתחיל“; DS-8 72 dp moods in a sideways row; DS-9 BUG-129 contrast 3.8 → 8.2:1; DS-12 `brand_splash_public`; DS-13
  „היעד עודכן ✓“ + one row format; DS-16 one activity name; DS-17 a–d; DS-22 ’ “ ” in 013 English; DS-24 Hebrew sample
  from resources; QA note BUG-130 (calc page waits for its numbers after process death, scroll kept). DS-11, DS-14/15/
  18–21/25–27 later; DS-10 question #14; DS-23 kept. Questions #34–#38. Copy: copy.md first; CopyLintTest safety key
  count 23 → 28 (DS-7 `safety_card_start`, DS-13 `safety_applied_title` + 3 `safety_row_*`). Test expectations changed
  only with their DS line: T648 target/manual/protein lines (DS-17 b/c, DS-22), T647 card copy (DS-7), saved title and
  rows (DS-13), „לגביך/ייך“ (DS-6), „aren’t“ (DS-22), T645 brand row = one row at every scale (DS-8). Red → green: 7 new
  bug tests red with each fix neutralised (BUG-126, -127, -128 ×2, -129 at 3.81:1, -130, -131), then green; + DS-4,
  DS-5, DS-16, DS-17, DS-22 tests. Goldens: 180 PNGs in 44 tests re-recorded, all intentional — light bubble placements
  (outline), Food (footer lane, „בהמשך היום“ colour), About (copy, moods), safety (copy, rows), home card, Claude feed
  (empty state, isolated hours), Weight empty, setup profile he („3–5“), photo sheet (12 dp gap), new public splash;
  each group looked at. No schema/backup change; SC-C1 goldens untouched.
- T651 double gate after part B (66fc990; `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest
  --rerun-tasks`, buildSrc test, `:app:verifyRoborazziDebug :app:assembleDebug`, qa_coverage): run 1 and run 2 both
  green — core 1020 / 0 failed, app 2523 / 0 failed (1 skipped, as before), buildSrc 25 / 0, Roborazzi verify clean
  (run 2's verify reused run 1's identical inputs: up-to-date), APK built, QA coverage 964/964.

### 2026-12-07 — v1.9.3 release checkpoint (T652)
- Drift fixes `80d8fc1` (D13-01…D13-11, all doc-side; Resolution in `docs/reviews/2026-12-07_013-drift-report.md`):
  inline "as built" notes in spec / A-1 / A-14 / plan / placement-map (amendments win, history kept), R75 prevention =
  the `EARLY_WEEKS_FROM` cutoff + SC-C1 goldens, R73 → F75 E3, D-100 places, design-system §A (ink / cream / night) +
  Part B §3.1 superseded + §Q/§P items, copy.md key notes, `SafetyCheck.kt` KDoc, brand README "In the app (1.9.3)",
  Done lines T649–T651, a new device block "QA pass 1.9.3 — edge-to-edge and the window" (6 steps) in
  `ops/manual-tests.md`. D13-02: `nutrition-method.md` Constants row `AdaptiveTdee.EARLY_WEEKS_FROM` 2026-12-07 and
  `MethodConstantsTest` parses ISO dates — 2/2 green; red with the doc's date set to 2026-12-08, then restored.
  Questions #14, #20 and #27 rewritten to what was built (outline drawn #35; „היעד עודכן ✓“ + before → after rows; the
  early-weeks line only for a 1.9.3 plan, label „קל“) — the owner confirms them in the round.
- REL commit `6d305b7`: `android/version.properties` PATCH=3 (1.9.3; `whats_new_version` already 1.9.3, What's new shows
  one line); CHANGELOG `[1.9.3]` (en + he lines; BUG-110…131, BUG-111 test harness; known issues R-14 BackToLoss, DS-11,
  DS-20, DS-27); README current version, tagline „קליל. ושבע.“, how Kalil calculates (no dietitian claim); D-99…D-102 and
  R72…R76 shipped in 1.9.3; CLAUDE.md 013 line (placement-map, "Amendments A-1…A-36 bind"), the 2026-12-05 history line
  keeps „איך קליל מחשבת“ with a note (built „איך קליל מחשב“, A-30), the 1.9.2 entry already existed, new 1.9.3 entry.
- Gate after the bump (`scratchpad/gate2.sh`, RUNS=1): the first run's step C (`verifyRoborazziDebug`, which re-runs the
  unit tests) had 2 red tests that were green in its step A — both test-harness timing (BUG-132): `T627SleepPrivacyTest`
  SCW3_crash ran at 05:10 UTC, so the crash report's own `time:` line contained the night's "5:10"; F49_G2 searched
  `SemanticsConfiguration@9007300`'s toString for "900". Fix: the T627 check allows only the report's own `time:` line;
  F49_G2 reads the line's Text / ContentDescription (and asserts the words are there). No app change. Re-run in full:
  A/B/C exit 0 (16m02s / 8s / 11m47s) — `:core` 1020/0, `:app` 2523/0 (1 skipped, BackupFixtureTest's opt-in writer),
  buildSrc 25/0, lint/ktlint/detekt clean, Roborazzi verified (no golden diff), debug APK built, qa_coverage 964/964.
- Migration proof (kalil-migration check, no schema/backup change in 1.9.3):
  - `MigrationTest.FROZEN_V6_SHA256` = 88460a1b68b7161f467388d312eae99977ae64911b25a915e44293c4de2f90bc, unchanged vs
    origin/main (0ab3219, no diff in the line); `sha256sum android/app/schemas/app.kalil.data.KalilDatabase/6.json` = the
    same value; `git diff origin/main -- android/app/schemas` empty (no 7.json).
  - `BackupSerializer.CURRENT` = 4 (backup format 4 unchanged).
  - `git diff --stat origin/main -- android/app/schemas android/app/src/test/resources/fixtures` is empty (backup
    goldens backup-v1…v4.json byte-identical).
  - `WeeklyTarget.ALGORITHM_VERSION` = 1.
  - SC-C1 goldens unchanged since T646a: `git diff 88e3088 -- android/core/src/test/resources/sc-c1
    android/app/src/test/resources/sc-c1` empty (fixture-60d.csv, adaptive-golden.txt, target-history-golden.txt). The
    two golden test classes only gained case ids in their names and new byte-for-byte checks (planStart null / 400 days /
    Merge restore; an existing plan never reads EARLY_WEEKS) — no assertion was loosened.
- Local beta run **117** (from android/, `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=117 :app:assembleRelease`) →
  `app.kalil.beta` 1.9.3-beta.117 (versionCode 10903117), 21,758,204 bytes (20.8 MB), SHA-256
  a0dc6cf5b3bc87fc90479be07d68e2617e56545a0b9e9e4e94796f0442e082f8. `release_smoke.py` OK (120 serializers, 12
  components, 5 workers, 0 missing). APK budget (A-31, SC-B5): +522,008 bytes vs 1.9.2-beta.116 (21,236,196) — within
  1.5 MiB (1,572,864) and within 1,500,000 (decimal). apksigner: the same fixed beta certificate as 1.9.2-beta.116
  (CN=Kalil Alpha Debug, SHA-256 3f247ba3…13d11684) — installs over 1.9.2 and keeps the data; schema 6 unchanged, so the
  database opens as is. Internal chat file only (D-92), never published. Next run number 118 (`ops/local-release.md`).
- Checkpoint: T640–T652 done; Goldfish A-1…A-36; fresh (R-1…R-14), ponytail (PT-1…PT-11), design (DS-1…DS-27) and EGM
  drift (D13-01…D13-11) resolved; BUG-110…BUG-132 verified with regression tests; QA 964/964 (F71–F76); [D] cases in
  `ops/manual-tests.md` (placements, icon/colours/about, edge-to-edge). Owner actions: the one AskUserQuestion round
  (`ops/questions.md` v1.9.3 #1–#38, with screenshots of the icon, welcome, Food header, an empty state, About › calc
  page and the safety check), the device passes, PR/merge by the release owner, then Actions › release (D-92).
- **v1.9.3 closed** (branch `013-bubble-brand`; beta 1.9.3-beta.117; next run number 118).


## v1.9.4 (014)
Branch `014-pro-redesign` (from `main` after the 1.9.3 merge). Plan: `specs/014-pro-redesign/` (T660–T692).

**Baseline (T660)**, on the start tree (`d53659b`: 1.9.3 code + the 014 docs and Amendments), 2026-12-07:
- **Tap tests (SC-H3 / SC-H4):** `:app:testDebugUnitTest --tests` F65HomeBudgetTest (16), T608FoodAreaTest (20),
  T610WaterAreaTest (3), F60NoSwipeDeleteTest (8), T416HistoryTest (10), T609AddFlowTest (7) — **64 tests, 0 failed,
  0 skipped** (5 m 16 s). These six classes are every test tagged SC-H3 / SC-H4; their counts are the ones 1.9.4 must keep.
- **Roborazzi goldens:** **916** PNGs in `android/app/src/test/screenshots` (the `roborazzi.outputDir`).
  `:app:verifyRoborazziDebug` **green** (BUILD SUCCESSFUL in 11 m 43 s; it runs the whole unit suite: 454 classes,
  2523 tests, 0 failed, 1 skipped — BackupFixtureTest's opt-in writer — and no golden diff).
- **Macrobenchmark:** not run — it needs a device and this machine has none (no adb / emulator). The module is
  `:benchmark` (`android/benchmark/src/main/kotlin/app/kalil/benchmark/KalilBenchmarks.kt`): `TodayBenchmark.startupToToday`
  (StartupTimingMetric, cold), `TodayBenchmark.scrollToday` (FrameTimingMetric, fling down/up) and
  `BaselineProfileGenerator.generate`; no Food scroll yet (T685 adds it). No earlier numbers exist in this log
  (`ops/manual-tests.md` holds only the targets: startup median < 1.5 s, scroll jank < 1 %; SC-V4 < 5 % janky, no frozen
  frames). The 1.9.3 baseline for SC-V4 is therefore an owner step on the device, before the 1.9.4 beta is installed.
- **Release-size baseline:** the 1.9.3 beta, `kalil-beta-1.9.3.117.apk` = **21,758,204 bytes**.
- **T660 docs:** `specs/014-pro-redesign/screen-map.md` (32 routes, 29 sheet/dialog groups, the SC-V8 function table:
  111 rows, 4 still ⚠ → `ops/questions.md` v1.9.4 #5–#7), plan.md's 20 file:line references re-checked (none drifted),
  questions v1.9.4 #1–#7, BUG-089 reopened (the chip is still not in Add food).
- T660 STEP 0 — Goldfish 79fd81e (33 findings: S1 1, S2 11, S3 15, S4 6 → Amendments A-1…A-33, d53659b); screen map + SC-V8 function table + plan refs + assumptions + baseline ea163f1; function-table leftovers → A-34…A-37 (questions #5–#7 (a), BUG-089 → T674). No code, no goldens.
- T661 area colour roles (this commit): `KalilAreaColors` (accent, container, onContainer, track, text, button, onButton; plan §1.1 hex, light + dark, same in every theme, `KalilTheme.area`); `KalilDataColors` area fields delegate (A-33: waterStrong = water button, movementStrong = movement text), dark macros #A07CFF/#2FA8C8/#BE9220; `colors.xml` data_water → #1D6FC2 (data_fasting already the accent); the ring over-lap = its own accent at 40 % drawn on the track (`caloriesOver` paints nothing). Tests: ThemeQualityTest +4 (SC-V2 every role pair in 30 schemes, FR-V01 values, A-33 delegation, colors.xml = accents), NoCaloriesOverTest 2. Red → green: NoCaloriesOverTest red (the ring KDoc named the field) → green; all role pairs passed first run, no value snapped. Goldens re-recorded 184 (data colour change: area accents, dark macros, ring over-lap; Today/Food/Progress light+dark he+en looked at). Gate: ktlintCheck + detekt + :app:lintDebug green; full :app recordRoborazziDebug run 2529 tests, 0 failed, 1 skipped.
- T662 shape, type and motion (this commit; T661 = 3fc490f): `CardShape` = largeIncreased 28, `KalilShapeScale.fab` 22 / `hero` 40 (A-29); `KalilTheme.type` (heroNumber 40/800 proportional, display 56/800, screenTitle 26/800, cardTitle 20/700, axis 12/400 tabular), `labelSmall` 11 → 12 sp, the ring unit never below it; `MotionScheme.expressive()` (A-23: M3 components on Kalil screens that read the scheme — buttons, icon buttons, chips, checkbox, switch, radio, segmented buttons, bottom sheets, the nav bar, the FAB menu, text fields, snackbar, date/time pickers, pull-to-refresh, menus, list items, top app bars; no value-showing M3 component (progress indicators, slider) reads it); `KalilMotion.countUp` (800 ms EaseOutCubic, snap when reduced); test helper `SpatialFrames.assertNoSpatialFrames` (SC-V3: bounds per frame + the bubble frame seam). Tests: T662FoundationsTest 9 (shapes, type roles, ≥ 12 sp in the scale and in ui/ literals — Progress's 1.9.3 autosize shrink floor 9 sp listed until T675 replaces the tabs, no-overshoot sampling of value/ringFill/countUp, data marks use them, expressive scheme), SpatialFramesTest 4. Red → green: the reduce-motion helper test was red (a snap counted as a move) → a move = bounds changing on ≥ 2 frames → green. Goldens re-recorded 370 (card corner 24 → 28 and labelSmall 11 → 12 sp; Today/Food light he/en diffed against T661: corners and the unit only). Gate: ktlintCheck + detekt + :app:lintDebug green; full :app recordRoborazziDebug 2542 tests, 1 failed F01OnboardingFlowTest F01_G1 (a 10 s wait under full-suite load) → rerun alone and with F01*/F02*/F111*/F20* green.
- T663 haptics (this commit; T662 = c10792b): close day plays CONFIRM once before the sheet goes (`CloseDayClosedHaptic` on `CloseDayViewModel.closed`); the save keeps the one CONFIRM `ConfirmMorphButton` already plays (the save moment of T671 adds none); the chart scrub keeps `SEGMENT_FREQUENT_TICK` (KalilChart reuses it in T669). All through `View.performHapticFeedback`, i.e. the phone's haptics setting; no new vocabulary. Tests: T663HapticsTest 4 (F80_G3 one CONFIRM per save across a recomposition, close day one CONFIRM + dismiss, a second CONFIRM within the moment dropped, the scrub constant + fallback). Red → green: written with the wiring (the close-day case has no CONFIRM on the 1.9.3 code path) → green 4/4 with the CloseDay* suites. No goldens. Gate: ktlintCheck + detekt + :app:lintDebug green.
- T690 `:core` small rules (this commit; T663 = ed4cc32): `GoalProgress.of` ((start − trend) ÷ (start − goal), 0–1, `Mode.LOSS` with start > goal, else null; start = the first confirmed weigh-in — not interpolated, not an outlier, A-27) + `percent` (floor, never 100 before the goal); `WalkMinutes.forRemaining` (⌈remaining ÷ 100⌉, cap `MAX_SUGGESTION_MIN` 90, null at the goal); `FastWeek.of` (7 pills oldest → today, the logical day the fast started with `dayStartHour`, FULL > ACTIVE > SHORT per day, FULL/SHORT counts; A-17); backup: no new rule (reuse `BackupAge.stale`). `docs/nutrition-method.md` §3/§5: the road to the goal, the walk suggestion, near target ±10 % and protein ≥ 90 % (display rules), Constants rows `WalkMinutes.BRISK_STEPS` / `MAX_SUGGESTION_MIN` (A-26, MethodConstantsTest). Tests: GoalProgressTest 7, FastWeekTest 8, WalkingTest +2. Red → green: the three suites failed to compile (no GoalProgress, FastWeek, forRemaining) and MethodConstantsTest knew no walk constant → green 27/27 first run. No goldens. Final gate (T661–T690 tree): ktlintCheck + detekt + :core:test 1037/1037 + :app:lintDebug + :app:verifyRoborazziDebug full 2546 tests, 0 failed, 1 skipped (as before) — green.
- T664 `KalilScaffold` + FAB (this commit; T690 = f4cd4cf): the frame (`ui/components/KalilScaffold.kt`) draws the floating pill (theme primary, the selected tab on `primaryContainer`; never hides on a tab, absent off the tabs and in `AddFoodDest`; ≥ 150 % unselected icon-only, the „+“ above the pill — BUG-133) and the 64 dp „+“ (`primaryContainer`, `capture_open_menu`, tap = the „+“ sheet, long-press = Claude) for the shown tab through `FrameFab` slots: Today/Food for the day on screen with the FT3-05 / F-D94 / selection hide rules, Progress/More for today via an activity-scoped `TodayViewModel` and `rememberDayCapture` (A-18: a closed today asks); the change bar floats over the row; content padding = the measured stack; Food's and Today's FAB lanes removed; SharedTransitionLayout moved into the frame (FAB → Review kept). D-109: `T612NavigationTest` D01 → "the frame FAB on all four tabs", F01 J1 ×2 "no FAB on home" → exactly one. Tests: F77FrameTest 10 (G2, G3/A-18, E1/E3, E5/B1, E6, I1, M1, BUG-133 en/he); rigs host the frame FAB (`FabFrame`/`InFrame`: TodayRig, TodayRound3Fixes, F16, F39, P509, Occlusion, ChangeBar docked); T612 `on()` waits for RESUMED (F1-26 drops a tap mid-transition; full-run-only failure). Red → green: F77 E1 (40 dp icon-only tab), G3 (water), D01 (Back) red on the first draft → green; BUG-133 red on the draft → green. Goldens re-recorded 32 (change_bar_docked ×8: the floating bar + pill + „+“; food_today ×8, food_item_rows ×8, food_past_day ×4, food_empty_day ×4: no FAB drawn by Food, footer lane gone). Gate: ktlintCheck + detekt + :core:test + :app:lintDebug green; full record run 2556 tests, 0 failed, 1 skipped; tap tests (F65HomeBudget, T608, T610, F60, T416, T609) unchanged and green.
- T665 `ScreenHeader` + `BubbleSize.HEADER` + `BubbleMood` (this commit; T664 = 30d1f17): `:core` `brand/BubbleMood.kt` (`BubbleMood`, `BubbleEvent` objects with no fields, `BubbleMoods.of(minute, dayStartHour, closeDayMinute?, event?)`: bands in minutes from the day start, SLEEPY from the close-day time, off → 21:00, a close at or before 11:00 leaves no COMPANION; events NICE_JOB 1.8 s / CLOSED / THINKING; `Greeting.forHour` untouched); `BubbleSize.HEADER` 56; `ScreenHeader` (bubble at the start, title 26/800 heading, subtitle, actions; stacked at ≥ 150 %) + `LocalBubbleClock` (12:30 for screens alone) + `BubbleClockViewModel` (minute, day start, close-day minute, once a minute while collected) handed to `KalilScaffold`; Today (FOOD companion; none with the dose card / protein chips (A-1) or the calm hero's bubble; ⋮ keeps `cd_avatar_menu`; ‹ date › 📅 ⚙ rings legend, planned words, life-mode chip and week chip beside the bubble, every 1.9.3 tap count, about the 1.9.3 height), Food (FOOD; none on an empty day; 36 dp to the summary), Progress (PROGRESS; none with an empty state), More (SETTINGS), `AreaScaffold` (the area's kind at the end; Weight WEIGHT unless empty, 24 dp above the chart). Tests: BubbleMoodTest 8 (:core), T665ScreenHeaderTest 15 ×2 font scales (sizes, bands incl. day start 6 and close-day, area kind at any hour, 48 dp from numbers on Today/Food/Weight, A-4 controls); T645 rows 10, 14, 16, 19 amended (D-104) + rows "Today normal with the dose card → none" (A-1), "Today normal → FOOD", More ×2; ReauditFixesTest F02_R4 scrolls home back to the top before finding the header (harness). Red → green: BubbleMoodTest red (no BubbleMood: compile) → green 8/8; Food's 48 dp check red at a 24 dp gap (40 dp) → 36 dp → green; the tap tests went red with a 160 dp header (F65 ×4, T608 ×4, T612a, T611) → the compact header → green, unchanged. Goldens re-recorded 208 (area_*, change_bar_docked, food_*, home_*, more*, progress*, today_*: the header bubble and header layouts; light/dark, he/en, 100/200 % looked at). Gate: ktlintCheck + detekt + :core:test 1045 + :app:lintDebug green; full record 2592 tests, 0 failed, 1 skipped.
- T666 `RingCluster` (this commit; T665 = 3d50ae7): `ui/components/RingCluster.kt` (calorie ring 150/15 in the food accent and track, hero number `heroNumber`, protein ring 42/6 only with a protein target — no carbs/fat, A-3; fill from 0 and count-up on first show, from the old value on a change, value spring + `countUp`, no overshoot, snap under reduce motion; waits at 0 under the cold-start blink, shows the value at once in an unfocused window; 200 %: the protein ring beside the calorie ring while its words fit, else under it), `TripleRings` removed, `KalilRing` (`trackColor`, `heroStyle` ≤ 56 sp, `animate`, no text column for a macro ring, caption floor 12 sp as seen within the 1.3× cap, line height follows the size — FR-V02, the T662 exception gone); `ui/today/TodayHero.kt`: the hero card (raised surface) with A-4's top row (week chip in every variant under its 1.9.3 conditions + the 48 dp „מה הטבעות אומרות“ → the rewritten legend: big ring %, over-lap, protein %), the cluster (tap = Progress, long-press = timeline), the medication protein line and chips inside the card, and the Food part in every variant (A-2: eaten/target or „אכלת N“ in Sick/Break, the per-meal line, „+ הוסף“ / „היום סגור ✓ · פתח מחדש“; the 1.9.3 Food card's selectors „Opens Food“, „Add food“ and the closed-day pill unchanged); Today's area cards are Water · Weight · Movement (T667 makes them tiles). Tests: T666RingClusterTest 13 (A-3, over target, fill/count frames, SC-V3 reduce motion, A-2 every variant, closed day, A-4 chip + legend every variant, legend words, med inside the card, TalkBack order, 200 % never cut + caption whole in native graphics, caption floor, A-4 control on the hero); selector moves per T660's map: F15_U1, F136, T478 („Today’s rings“, the legend opens from „What the rings say“), F49 F46_M1 (the protein ring's sentence), F169 and T662 DATA_MARKS file lists, ComponentsScreenshotTest `components_rings` (RingCluster samples). Red → green: T666RingClusterTest written with the code; F08, F65 G3/J16, T461 200 %, T611 360 dp, T645 row 11 at 200 % red on the first draft (hero +64 dp) → the hero's one height only below 150 %, the cluster's flow layout, the calm gap → green; BUG-134 (T644 F71_G4), BUG-135 (T460 V1-01), BUG-136 (200 % caption) red → green. Goldens re-recorded 116 (today_* / home_* with the hero card, cluster and Food part; components_rings: the cluster; components_claude: the fasting timer's caption line height; light/dark, he/en, 100/200 % looked at). Gate: ktlintCheck + detekt + :core:test + :app:lintDebug + :app:verifyRoborazziDebug — see the commit body.
- T667 `AreaTile` + `AreaHero` (this commit; T666 = a962cfc): `ui/components/AreaTile.kt` — `AreaTile` (area container + onContainer, corner 28, ≥ 120 dp, title in the text tone, value `screenTitle`, caption, one 48 dp pill: water's filled `button` role, else a light pill in the text tone; the tile is one TalkBack node with the 1.9.3 `a11y_area_card` sentence, the pill its own node — A-10, `drinks_add_again_cd` kept; caption + pill on one line while both fit whole, else the pill under it, intrinsics by the same rule — BUG-137), `AreaTileGrid` (`TodayLayout.columns`, A-20: two per row as tall as the tallest, a lone last tile spans the row), `AreaHero` (container, corner 40, for T676/T677/T691), `WaterWave` (level on the value spring, snaps under reduce motion; drift = an idle loop), `TileSparkline` (7 days, LTR, R-02); `IdleLoop.kt` (`rememberIdleLoop` + `trackOnScreen`, the bubble's float logic shared with the wave — no frames off-screen, in the background, under reduce motion or in the screenshot harness); `SharedKeys.AREA_*` (tile ↔ AreaHero, FR-V50). Today: `HomeAreaCards` = Water · Movement / Weight · Fasting (the new fasting tile only while a plan is on; else Weight spans the row); water „+N“ = the last drink again (J16 label unchanged), „Weigh in“ / „+ Workout“ unchanged, fasting „עד HH:MM“ + state words, „התחל“ (Eating) / „סיים“ with the 1.9.3 confirmation (Fasting), none for a cut-off kitchen (questions #14); actions on today only (A-21), another day shows that day's fast or „—“; the fasting tile opens Settings › My day until T691. New strings `tile_water_of`, `water_of`, `tile_fast_start/end/until/open` (he + en). Tests: T667AreaTileTest 13 (J16 label + one tap, weigh/workout words, E3 wide weight, 2×2 with fasting, A-17 eating/fasting/cut-off, A-21, A-20 one column, FR-V01 container colours (native pixels), SC-V3 `SpatialFrames` water „+N“ under reduce motion, AreaHero + keys, BUG-137) + T667WaterWaveFramesTest 5 (frames while seen; none under reduce motion, off-screen, in the background — resumes —, in the screenshot harness); T611 360 dp re-measured on purpose (screen-map R1: Food part + the first tile row Water · Movement). Red → green: BUG-137 test red on the first row layout („of 8,000“ broke at 7) → green; the pill-inside-tile check red with a FlowRow (pill clipped to 36 dp) → green; T611 360 dp red (Weight in the 2nd row) → re-measured; the A-17 confirm and a 1 px width tolerance were test errors on the first run. Goldens re-recorded 76 (68 today_*/home_* with the 2×2 tiles: home_closed, home_safety_card, home_sleep_line, today_ahead/break/calc_link/claude_note/empty_banner/lunch (+4 themes)/over/rings_hint/sick/status_line/usual_chips; + 8 new components_tiles; light/dark, he/en, 100/200 % looked at). Gate: ktlintCheck + detekt + :core:test 1045 + :app:lintDebug + :app:verifyRoborazziDebug — see the commit body.
- T668 `:core` `ChartSeries` (this commit; T667 = 9c5ebcb): `core/chart/ChartSeries.kt` — `ChartRange` (WEEK 7 d, MONTH 30 d, QUARTER 13 rolling 7-day buckets, YEAR the 12 calendar months ending this month, assumption #5), `ChartTopic`, `ChartDayKind` (A-6 order TODAY, PENDING, FASTED, PARTIAL, LOGGED, EMPTY; 008 A-4: FASTED + entry → LOGGED, FASTED + pending → PENDING, FASTED = 0 for calories only), `DayInput.calories` (reuses `DayHistory.mark` → `LoggedDay.isLogged`) / `DayInput.measured` (water, steps, protein: value → LOGGED, nothing → EMPTY), `ChartPoint` (own target per day, bucket = average of its days' targets, loggedDays/totalDays, partialData, trend), `summary` (LOGGED + FASTED only), `weight` (daily in every range, trend on days without a weigh-in), `weightSummary`, ok rules `NEAR_TARGET` 0.1 / `PROTEIN_OK` 0.9 (nutrition-method Constants rows + MethodConstantsTest), `missingProtein` (A-32), `ticks` (1/2/2.5/5 × 10ⁿ, 2–4 ticks, bars from 0). `ProgressScreen.ChartRange` + `windowed` replaced: `ProgressUiState.weightPoints(range)` over `ChartSeries.weight`, `ProgressUiState.today` from the clock; range chips `range_week/month/quarter/year` (copy.md), `chart_range_2w/1m/3m/all` removed. Tests: ChartSeriesTest 28 (:core, every SC-G1 case incl. DST 25 h day, day start 4 vs 6, year across Jan 1, the rolling week vs D-73's, water goal + FASTED water, 60-day and 400-day fixtures `ChartFixtures`), ChartRangeTest rewritten against ChartSeries (4 cases, none dropped), ProgressTabsTest selector „2W“ → „3 months“ (plan §3.1 replaces the ranges). Red → green: ChartSeriesTest red (no ChartSeries: compile) → green 28/28 first run. Goldens re-recorded 16 (progress_* light/dark he/en 100/200 % and area_weight_* ×8: the range chip labels and the 30-day window ending today; looked at). Gate: ktlintCheck + detekt + :core:test 1073 + :app:lintDebug green; progress/area/shell/bubble/about screenshot classes verified.
- T669 `KalilChart` (this commit; T668 = 0de3b769): `ui/components/KalilChart.kt` on Vico 3.3.1 — one chart for every topic: bars (calories, water, steps, protein; per-day colour by `ChartDayKind`, a missing day is a dot at the baseline, never a 0 bar; FASTED a real 0 for calories; TODAY/PARTIAL/PENDING muted and out of the average) and a line (weight trend + weigh-in dots); LTR with today on the right, the value axis on the right only (`ChartSeries.ticks`), solid guidelines, a one-line goal label on its own background, no second axis, no floating tooltip; selection held by the chart (`rememberSaveable`, survives finger-up, a tap on the selected day clears it, A-12) and read from a `State` at draw time (no model update, data marks never re-animate); readout above the plot with count-up (`KalilMotion.countUp`, snap under reduce motion); `SEGMENT_FREQUENT_TICK` per day crossed on scrub (T663 reuse); keyboard/switch: `focusable()` + focus ring + ←/→ and TalkBack custom actions previous/next day (A-31), a TalkBack summary of the range; range row 4 segments (2×2 at ≥ 150 %, BUG-139); x labels count back from today and one closer to the plot start than half a step is left out. **Spike (A-12):** `rememberShowOnPress(consumeMoveEvents = true)` follows a sideways drag but also eats a vertical one (Vico reads the flag once at composition) → `ScrubController` wraps it, leaves moves unconsumed and drops a drag that goes vertical first (8 px slop), so the page scrolls and the selection stays; selection, drag and dimming proven in T669KalilChartTest before the topics were wired. Progress weight chart and the Weight area moved onto it (16 dp gutters). Tests: T669KalilChartTest 16 (SC-G3 pixels: missing = dot / FASTED 0 / over target same colour, selection survives finger-up + tap clears, vertical drag scrolls the page, sideways scrub ticks, keyboard + TalkBack actions, summary, readout count-up, reduce motion, goal line), ChartsScreenshotTest 10 (4 ranges × bar/line × light/dark × he/en + 200 % ×2); T663HapticsTest scrub check reads KalilChart (plan §3.2). Red → green: T669 spike tests red on show-on-press alone (vertical drag consumed) → ScrubController → green; BUG-138 (F169 roundToInt) and BUG-139 (F12_E1 200 % „3 months“ cut) red → green. Goldens: 36 new `chart_*`, re-recorded 16 (area_weight_* ×8, progress_* ×8: KalilChart, range row, gutters; looked at). Gate: ktlintCheck + detekt + :core:test 1073 + :app:lintDebug + :app:verifyRoborazziDebug full 2650 tests, 0 failed, 1 skipped.
- T670 chart full view (this commit; T669 = 74545e04): `ChartFullDest(topic, range, section?)` (@Serializable, `TARGET`), `ChartFullViewModel` (read-only: food/water/steps/weights/targets over 400 days, `FoodEntryDao.observeDayMacros` a SUM projection — no schema change; `openDay` → `SelectedDay.jumpTo`), `ChartFullScreen`: KalilChart 220 dp, summary tiles (average / lowest / highest / days near the target; weight: trend now / change / weigh-ins / lowest), the macro split for calories (`:core` `MacroSplit.of`, 4/4/9, largest remainder; grams and share of kcal only, no target — A-3; A-32 missing macros), „איך נקבע היעד“ (`targetCards` moved out of Progress's Target tab; `section = TARGET` opens there once — A-15), the table (newest first, 31 rows then „ועוד N“ plurals; week/month rows expand to their days; row taps: calories/protein → Food on that day, water → Water, weight with a weigh-in → its editor, steps nothing). Progress: the weight chart's ⤢ and More's „איך נקבע היעד“ open it in 1 tap (A-36); nav slide from the end side, fade under reduce motion. Tests: MacroSplitTest 4 (:core), T670ChartFullTest 15 (SC-G2 month/week/quarter/year/weight quarter + expand, row taps, A-15, A-3, tiles, Hebrew plural, BUG-141, A-36), T670WeighInRowTest 1 (its own class: Robolectric never idles with the dialog under native graphics + screen qualifiers — the dialog alone shows it), T669 + BUG-140. Red → green: MacroSplitTest red (no MacroSplit: compile) → green 4/4; BUG-140 (a 0.25 axis step shown rounded) and BUG-141 (Hebrew „יום יום ב׳“) red → green; first T670 run: 3 test-harness errors (an off-screen „more“ tap, „23%“ in bar and legend, the dialog idling) fixed in the tests. Goldens: 16 new `chart_full_*` (calories + weight × light/dark × he/en × 100/200 %; looked at), none re-recorded. Gate: ktlintCheck + detekt + :core:test 1077 + :app:lintDebug + :app:verifyRoborazziDebug full 2669 tests, 0 failed, 1 skipped; tap tests unchanged and green.
- T671 save moment (this commit; WIP = 799f7275, T670 = 5da32746): `:core` `brand/SaveMoment.kt` (`SaveMomentEffects(fab, bubble)`, `SaveMoments.of(kind, area, source, dayAction)` = the FR-V40 table: ADD/COPY in food/water/weight/movement → LOGGED (FAB ✓ + NICE_JOB), DAY CLOSE → CLOSED, FAST (A-5, explicit) → hop only, edits/moves/deletes/undo/redo/other day actions → none (the data's own count-ups), MED → none (P13), not APP → none (A-12)); `ChangeBarViewModel.moments` reads new journal groups (the journal at collection start is the baseline: a bar restored after process death plays nothing; reads only); `ui/components/SaveMoment.kt` `SaveMomentController` (`LocalSaveMoment`, provided by `KalilScaffold`, each moment ends after `HOP_MILLIS` 1.8 s; held while `AddFoodDest` shows and played once — hop only — when the flow returns), `tabBubble` takes the moment's `BubbleEvent` by default, `Modifier.saveHop()` on the tab and area header bubbles (graphics layer), the frame FAB's „+“ → ✓ (quarter turn on the spatial spring, label unchanged, A-10), inside Add the row ✓ turns in (`checkTurn`) and the tray count pulses (`countPulse`); Today's fast start/end (tile + hero) call `fast()`; nothing under reduce motion (only the change bar), no haptic added (the save's one CONFIRM). Tests: SaveMomentTest 6 (:core), T671SaveMomentFlowTest 3 (F80 G2 per write kind in order, process-death baseline, writes nothing), T671SaveMomentTest 9 (FAB ✓ + NICE_JOB 1.8 s then back, CLOSED / fast hop only, SC-V5 no value field, Add hold → one hop on return, SC-V3 reduce motion `SpatialFrames` + bar shown, helper sanity, F80 G3 one CONFIRM, row ✓ / tray pulse none under reduce motion and moving without). Red → green: SaveMomentTest red (no SaveMoments: compile) → green 6/6; T671SaveMomentTest's SC-V5 check red on a kotlin-reflect call (test error) → Java reflection → green. Goldens: none re-recorded (moments only show after a save). Gate: ktlintCheck + detekt + :core:test + :app:lintDebug green; :app:verifyRoborazziDebug 469 classes, 2681 tests, 0 failed, 1 skipped, no golden diff; tap tests unchanged and green.
- T672 Today (this commit; WIP = 938600ac, T671 = 4e7a1897): every 1.9.3 key in the 1.9.3 order (safety_card included); CoachMark 2 reads `coach_fab` (he + en, key `coach_cards` kept, coach_1…3 stay „מה זז“'s, A-19); the ring's tap opens the Calories full view (month) at „איך נקבע היעד“ with the RING shared element on that heading and click label `full_how_target` (D-110, A-15; was Progress), long-press = the day's timeline; the next step (`NextActionCard`, `MealDueCard`) in ink/mint (`primary`) with cardTitle text; the fasting hero in the fasting container with the Food part as its own card right under it (A-2); fasting tile + hero Start/End play the hop (A-5). Tests: T672TodayTest 5 (F78 G2 order, F78 G4 ring tap/label/long-press + CalcLink under the hero, A-5 fast hop, next step = primary light/dark), TodayStatesScreenshotTest 3 × matrix (today_fasting, today_med A-1, today_past A-21). Red → green: written with the code (one Robolectric qualifier-order test error fixed). Goldens: 136 = 112 re-recorded (ink next step, fasting container, coach_fab: components_cards, home_closed, home_safety_card, home_sleep_line, home_what_moved, morning_cards, today_ahead/break/calc_link/claude_note/empty_banner/lunch(+4 themes)/over/rings_hint/sick/status_line/usual_chips) + 24 new. Gate: ktlintCheck + detekt + :core:test + :app:lintDebug green; :app:verifyRoborazziDebug 471 classes, 2689 tests, 0 failed, 1 skipped (the record run's F01 J1 timeout = known full-run flake, 12/12 alone); tap tests unchanged and green. Questions #23–#25 assumed (a).
- T673 Food timeline (this commit; WIP = b1548722, T672 = 6206d948): `ui/food/MealTimeline.kt` (`MealTimeline` = a 40 dp rail — time capped at 1.3×, dot, line; 48 dp at ≥ 130 % — beside one card per meal; `TimelineKind` LOGGED / NOW / LATER / MISSED: logged = solid food-accent dot + raised card, now = brand dot with a mint halo pulsing every 2 s on the idle loop (none off-screen, in the background or under reduce motion) + 2 dp brand outline + „עכשיו“ chip, later = outlined dot + dashed card ≥ 56 dp whose tap opens Add for that meal (off while selecting), missed / a closed day's empty meal = outlined dot + raised card); the now card (A-34) holds „צלם לאחר כך“ (`snap_later`, TalkBack `snap_later_cd`), „כרגיל · N“ (the first usual chip as a 48 dp pill, same label, menu and TalkBack action; `usual_button`) and „+ הוסף“ (cd `add_to_meal_cd`, the header „+“ gives it its place); `FoodDaySummary` („1,130“ 20/800 food text tone + `food_day_of`, ‹ day › with the swipe on the row, `DAY_HEADER_TAG` kept, TalkBack `food_day_total` + target) + an 8 dp macro bar by grams (TalkBack `food_totals`; `DayTotals` line folded into it); the header subtitle „יום שבת · 7.11“; the heading drops the window range (the rail shows the time; it was cut at 200 %); the 36 dp header gap (questions #11) unchanged; every item row visible (A-35); no swipe delete, D-94 lock and Food's 📅 unchanged; `LocalEntryRowColor` lets rows sit on the card colour. Tests: T673FoodTimelineTest 7 (A-34 now card, later card tap + label, BUG-142, A-35 six items, day summary words, D-94, 200 % buttons + rail); P5LargeTextLayoutTest BUG-081 on purpose (A-34: the not-logged line is checked on a missed lunch, the open lunch is now the now card). Red → green: BUG-142 red (later card < 56 dp while selecting) → green; the other T673 cases written with the code; the first T673 run had 2 test-harness errors (merge boundaries) fixed in the test. Goldens re-recorded 52 (food_today/item_rows/closed ×8, food_past_day/closed_past_day/empty_day ×4, change_bar_docked ×8, today_selection ×8: the timeline, day summary + macro bar, header date; light/dark, he/en, 100/200 % looked at). Gate: ktlintCheck + detekt + :app:lintDebug green; :core:test + :app:verifyRoborazziDebug 472 classes, 2695 tests, 0 failed, 1 skipped (before the BUG-142 fix; the Food screenshot classes and the tap tests re-run after it, green); tap tests (F65HomeBudget, T608, T610, F60, T416, T609) unchanged and green. Questions #26–#29 assumed (a).
- T674 Add (this commit; WIP = c325579b, T673 = c4afb5b0): `AddFoodDest` stays a route, drawn as a sheet (45 % scrim, top corners 32, 70 dp under the status bar, handle, „מה אכלת?“ heading `add_title`, ✕ = „סיום“; no navigation bar); the search field rounded 28 with the scan icon (FR-W61); the two 64 dp way tiles (`WayTiles`: צלם = CLAUDE `capture_claude`, הדבק = PASTE `capture_paste_claude`, lit after a Claude visit; A-9) then „הזן ידנית“, „האוכל שלי“ (1.9.3 tap counts) and „צלם לאחר כך“ (A-37, D-71 capture via the activity-scoped TodayViewModel, today's flow only; BUG-089 closed); the typed part of a result underlined in the food text tone; a row's „+“ a 40 dp food-track circle → ✓ on food.button once added (TalkBack state `add_row_added_a11y` „נוסף“; each saves at once, D-90); MealTray floats (16 dp inset, above ime ∪ navigation bars, ≥ 64 dp, corner 32, ink, mint „סיום“; last change + „בטל“ and „סרוק עוד“ unchanged); `tray_line` Hebrew two = „שני פריטים“ (A-13); D-94 question at capture unchanged; design-system §P MealTray amended (v2.9). Tests: T674AddSheetTest 7 (A-37 chip, none on another day, A-9 tiles + manual + scan, header + ✕ + sheet top, underline, added state + floating tray, Hebrew two); on purpose (FR-V31: the ways sit under the field, so lists start lower): T504 F34_M1 and LoggingFlowTest F04_G1 scroll to the row (no extra tap); StringParityTest's dummy-argument check made positional (A-13: a Hebrew two form may skip %2$d). Red → green: A-37 red on 1.9.3 (no chip) → green; F04_G1 red after the restyle (row below the fold) → green; StringParity red on the two form → green. Goldens re-recorded 40 (add_food, add_food_usual/search/tray/scan_more × light/dark × he/en × 100/200 %: the sheet, tiles, rows, floating tray). Gate: ktlintCheck + detekt + :app:lintDebug green; :core:test + :app:verifyRoborazziDebug 2703 tests, 1 failed (StringParity, fixed and re-run green), 1 skipped; tap tests (F65HomeBudget, T608, T610, F60, T416, T609) unchanged and green. Questions #30–#32 assumed (a).
- T675 Progress (commit "T675: …"): `ProgressScreen` = header (PROGRESS bubble, the dates in view) + `TopicSelector` (קלוריות · משקל · צעדים · חלבון, 48 dp pill, ink indicator slides with the spatial spring and jumps under reduce motion; two rows from 150 %, the T662 9 sp autosize exception removed) + one `KalilChart` per topic in a surface card (bar topics read `ChartFullViewModel` — the full view's own days, so plot = table; `ChartFullData.topic` keeps one topic's days off another's chart) + the D-110 cards (Weight: summary tiles, „שקילה“ pill, maintenance/regain/unconfirmed notes; Calories: Story + weekly summary; every topic: „ימים עם רישום“, patterns) + „עוד“ on every topic (כל השקילות, צומות קודמים, אימונים → Movement, איך נקבע היעד → `ChartFullDest(CALORIES, MONTH, TARGET)`). Opens on Weight; topic and per-topic ranges in memory only (A-7). Tests: `T675ProgressTest` 13 new (topics, A-7/A-36 rows ×4 topics, Weight notes, D-110 cards per topic, header dates + ⤢, ranges, first-week line, no cross-topic days, 200 % two rows, Hebrew, reduce-motion frames + the motion control). On purpose (D-107/D-110): `ProgressTabsTest` → topics; T645 E3 / `BubblePlacementScreenshotTest` Insights → the Calories topic's first week; T648 F76_G2 + `AboutScreenshotTest` targets link → the Calories full view; F12/A11ySweep drop the removed `movement` argument; T662 12 sp check has no exception left. BUG-143 (T645 counted clipped-out text at (0,0); red at font 2 → green). Red → green: T675 rows/topics red before the screen (no topics, no Workouts row) → green. Goldens re-recorded 20 (`progress_*` 8: topics + card; `progress_empty_*` 4, `progress_insights_empty_*` 4: the selector; `progress_target_calc_link_*` 4: now the full view's „איך נקבע היעד“). Gate: ktlintCheck + detekt + :app:lintDebug green; :core:test + :app:verifyRoborazziDebug 2716 tests, 3 failed under full-run load (T628SleepLineTest, F41CloseDaySheetTest, T629FoodItemRowsTest — no shared code with Progress) → green 3/3 alone with --rerun; 1 skipped. Questions #33–#35 assumed (a).
- T676 Water + Weight (commit "T676: …"; WIPs ece58632, 1054b781 + goldens): `AreaScaffold` restyled (FR-V23: back 48 tonal circle, title + subtitle, 🕒 „שינויים“, the area bubble at the end, 24 dp to the content; a page background and an `AreaAction` pill — 60 dp in the area's button tone, under the frame's change bar via `LocalAreaActionSlot`/`FrameAreaAction`, else its own bottom bar). Water (ux §6, A-14): on the water container, „יעד N ליטר“, ‹ date › kept, the 270 dp glass (`WaterWave`, litres 60/800, „ליטר מתוך N“, shared `AREA_WATER`), his own cups 56 dp in the water button tone, „עוד“ (outlined, the 1.9.3 drink editor), „ערוך כוסות“ (`CupsEditor`), „שוב“ + remove-last and the timeline unchanged, „On <day>“ on an earlier day, `KalilChart(WATER)` against `waterGoalMl` (the app reads `ChartFullViewModel`; rigs fall back to the day's `fluidWeek`), ⤢ → the water full view. Weight (ux §7, A-27): the chart as hero in the weight container (shared `AREA_WEIGHT`), „הדרך ליעד“ (LOSS: 10 dp bar + „N% מהדרך“ from `GoalProgress`, start → goal; otherwise „שמירה על משקל“, no bar; `ProgressUiState.goalShare/startKg`), the last 5 weigh-ins + „כל השקילות“, the „שקילה“ pill; `WeightDialog` typed first, ± 0.1 kg 56 dp steppers (from the typed value, else the trend; a hold repeats after 500 ms every 90 ms, the release adds nothing; TalkBack „פחות/יותר: 0.1 ק״ג“), the typed text survives rotation. Tests: `T676AreasTest` 14 new. On purpose (FR-V23: the header names the area, „עוד“ replaces "Other…"): T414DrinksTodayTest / TodayRound3FixesTest wait for „ערוך כוסות“ instead of the card title "Drinks", T414b + TodayT419FixesTest FT-01 tap „עוד“; T610 Movement scrolls to „+ Workout“ (taller header); T645 rows 15/16 → the real Water area and the Weight road. Red → green: the T676 water/weight cases red before the restyle (no glass, no road, no steppers) → green; the steppers' first press-interaction loop hung the dialog test → pointer-input gesture → green (dialog tests on the F65 mdpi qualifiers: a Robolectric AlertDialog never idles on xxhdpi, pre-existing). Goldens re-recorded 24 (`area_water_*` 8, `area_weight_*` 8, `area_weight_empty_*` 4, `area_movement_*` 4: the new header/glass/road/pill; light/dark, he/en, 100/200 % looked at). Gate: ktlintCheck + detekt + :app:lintDebug green; :core:test + :app:verifyRoborazziDebug 2730 tests, 2 failed under full-run load (LoggingFlowTest F04_G1, T629FoodItemRowsTest FR-W52 — Add/Food, untouched) → green alone with --rerun; 1 skipped; tap tests (F65HomeBudget, T608, T610, F60, T416, T609) unchanged and green. Questions #36–#38 assumed (a).
- T691 Fasting area `FastingDest` (commit "T691: …"; WIP = 391115ae): `:core` `habits/FastDial.kt` (side of the window, ring progress clamped 0–1, minutes left, open/close minutes for intermittent and cut-off, `remainingSeconds`, `clock` H:MM:SS); `ui/fasting/FastingAreaScreen.kt` — `FastingAreaViewModel` (plan + fast log + a 1 s tick while collected; always the fast NOW, not Today's chosen day — question #39; start/end/edit = Today's calls: not journaled, A-5) and the screen on `AreaScaffold`: `AreaHero` in the fasting container (shared `AREA_FASTING`) with a 210/18 `KalilRing`, the side words, the countdown 44/800 tabular (seconds tick, nothing moves; TalkBack reads hours + minutes once), „עד שהוא נסגר/נפתח“, the two times (a running fast's start/end are the DR-33 edit buttons → `TimeDialog`), the FR-035 floor note; the week (`FastWeek`, 7 pills 36/12: FULL solid, SHORT 35 %, ACTIVE dashed, NONE outlined) + the plural line (#40); „צומות קודמים“ → `FastHistorySheet`; „במסך הנעילה“ = the `fasting_live` channel's own switch, opens its system page (#41); „הגדרות צום“ → `SettingsRoute(MY_DAY)`; the 60 dp pill „התחל צום עכשיו“ / „סיים צום“ (end asks `BreakFastDialog` first; a cut-off has no pill); fasting off → the route leaves at once. The fasting tile opens it (`TodayRoute.onOpenFasting`, screen tests keep MY_DAY); More › צום: plan on → `FastingDest`, off → MY_DAY (A-8, `MoreUi.fasting`). Strings (copy.md, he + en): fast_until_close/open, fast_week_line + fast_full_count/fast_short_count plurals, fast_lock, fast_settings; reused fast_start_now, live_end_fast, tile_fast_open, live_fasting_title, fasting_started/ends, progress_past_fasts, readout_range_week, channel_fasting_live. Tests: FastDialTest 10 (:core), T691FastingAreaTest 9, T691FastingAreaViewModelTest 4 (F80_G2 A-5 start/end write the fast log and no journal row, D-110 Today on another day, F82_G3 A-8 More off/on/off). Red → green: FastDialTest failed to compile (no FastDial) → green 10/10; the UI tests were written with the screen (first run: ring words are one TalkBack node, the line moved from the pills' description to its own text) → green. Goldens: 12 new (`area_fasting_*` 8 matrix, `area_fasting_fast_*` 4 at 100 %), none re-recorded; light/dark, he/en, 200 % looked at (cards moved to surfaceContainerLow after the first look: they vanished on the page). Gate: ktlintCheck + detekt + :core:test + :app:lintDebug green; targeted :app suites (T612*, T667*, *Fast*, T672*, T645*, CopyLint) green; the full verify runs with T677. Questions #39–#42 assumed (a).
- T677 Movement (commit "T677: …"; WIP = 321495b5, T691 = 751b9da8): `MovementAreaScreen` rebuilt on the T676 frame (ux §8): `AreaHero` in the movement container (shared `AREA_MOVEMENT`) with a 136/14 steps `KalilRing` („6,240 צעדים“, TalkBack value + goal) and beside it „עוד 1,760 ליעד“ (`move_left`, isolated number) and one suggestion `move_suggest` (plural) from `:core` `WalkMinutes.forRemaining` (⌈remaining ÷ 100⌉, cap 90; none at the goal); `KalilChart(STEPS)` against his step goal in a card (the app reads `ChartFullViewModel`, ⤢ → the steps full view; rigs fall back to `MovementUi.stepsWeek` ending on the new `MovementUi.today`); `WorkoutsCard` unchanged (walking bar, micro, workouts + editor, „מהשעון“: counted once, typed wins — 012); the watch link row unchanged (#43); „+ אימון“ is the 60 dp `AreaAction` pill in the movement button tone (under the frame's change bar, A-22) → `WorkoutDialog`; steps off → no ring/chart, the 1.9.3 connect link (#45). No calories burned anywhere (D-97). Strings (copy.md, he + en): move_left, move_suggest. Tests: T677MovementAreaTest 9 (F82_G4 ring + walk 18 min, 80 from zero, cap 90, none at the goal, D-97 no calorie words, the steps chart + full view, the 60 dp pill → dialog, steps off, Hebrew). On purpose (FR-V23 / A-22: the primary action is the area's pill): `T610AreasTest` „Movement area - Changes and + Workout“ taps the pill instead of scrolling the list to it. Red → green: written with the screen (first run: the isolated number inside „to the goal“, two setContent in one test, the dialog on the xxhdpi qualifiers → F65 dialog qualifiers) → green. Goldens re-recorded 4 (`area_movement_*` light/dark × en/he at 100 %: the ring hero, the chart, the pill; sample `MovementSamples.area` = the week + its steps ending 2026-11-07); looked at he light and en dark. Gate (T691 + T677 tree): ktlintCheck + detekt + :core:test 1093/1093 + :app:lintDebug green; :app:verifyRoborazziDebug 2754 tests, 3 failed under full-run load (ClaudeClipboardViewModelTest F05_G4 / F05_B2, T608FoodAreaTest J15 — untouched by T691/T677) → green alone with --rerun; 1 skipped; no golden diff. Questions #43–#45 assumed (a).
- T678 More (commit 29f99d50; WIPs 4a4b7373, aa0cdc1e; T677 = 6b95140e): `:core` `backup/BackupRow.kt` (`BackupLine` Paused / Stale(days) / Never / Today / Earlier, `broken` = Today's banner) + `BackupAge.broken` (no folder, a failed backup or `stale`) — Today's `backupBroken` now calls it (one rule, A-25). `MoreScreen` rebuilt (ux §10): header with the SETTINGS bubble; tiles in area roles (שתייה, משקל, תנועה, צום — always, „כבוי“ as its state when no plan, A-8 — האוכל שלי in the food roles, Claude in brand mint with the unread dot, „התרופה שלי“ neutral with the module on, A-1), 3 per row, 2 from font scale 1.5; the list card (שינויים, נמחקו לאחרונה, „צומות קודמים“ → `FastHistorySheet` over More, הגדרות, the backup row → Settings › BACKUP, על קליל with the mint icon); broken → the `BackupBanner` colours, CloudOff, the banner's words or „הגיבוי האחרון לפני N ימים“, „גבה עכשיו“ under the words (same action). New `MoreExtrasViewModel` (settings + fast history, read-only); `MoreItem` gains BACKUP / PAST_FASTS, `moreItems` stays the 1.9.3 eleven. Strings (copy.md, he + en): backup_row_title, backup_last, backup_row_age (he dual), backup_row_never. Small fix (question #44 → fixed): English `move_suggest` = "Walk for 1 minute" / "Walk for %d minutes" (copy.md updated, Hebrew unchanged). Tests: BackupRowTest 4 (:core), T678MoreTest 8 (F83_G5 tiles/order/48 dp, A-8 Off state, A-25 past fasts sheet, backup row, F83_B2 stale + paused/never, he 200 %, the view model). On purpose: `T677MovementAreaTest` English walk words (#44); `Q05MainThreadDbTest` leaves PAST_FASTS out of the navigation walk like CHANGES (a sheet over More, A-25). Red → green: BackupRowTest failed to compile (no BackupRow / broken) → 4/4; UI tests written with the screen (first run: Q05 walked into the new sheet) → green. Goldens: `more_*` 8 + `more_plain_*` 8 re-recorded (FR-V24 rebuild), `more_backup_broken_*` 8 new, `area_movement_*_en_*` 2 re-recorded (#44 words); looked at he light 100 %, broken en dark 200 % (fixed: the button pushed the title to wrap → under the words), he 200 %, movement en.
- T679 Sheets (commit "T679: …"; T678 = 29f99d50; WIPs 29437f4c, e121e16f, 591d0d4e, d13310c9): `ui/components/KalilSheet.kt` — every `ModalBottomSheet` (22 call sites in 20 files) now goes through `KalilSheet` (`SheetShape` 32 top, `BottomSheetDefaults.DragHandle`, scrim `scrim` at `SHEET_SCRIM_ALPHA` 0.45, the theme's expressive spec in, predictive back out); Add's sheet-styled route reuses the constant. Close day (FR-V32, ux §11): all logged → „הכל רשום“ 24/800 heading with the CLOSED MEDIUM bubble popping in (spatial default, none under reduce motion or with the medication line) and the sheet's name under it (still a heading); the answered meals in a card, each with a mint ✓ 30 drawn one by one 120 ms apart (tween delay; drawn at once under reduce motion), a skipped meal „· לא אכלת“; no number on the sheet when all is logged; every 008 option, „סגור כחלקי“, „לא אכלתי היום בכלל“ and its „בטל“ unchanged; on close CONFIRM once, the button reads „היום נסגר ✓“ (`close_done`) and the sheet leaves 900 ms later (an animation on the frame clock, so tests and reduce motion run it like every timed thing). Hebrew `close_day_close` → „לסגור את היום“ (copy.md, D8-08). Tests: T679SheetsTest 7 (FR-V30 source scan + handle, F83_G2 all logged no digits, F83_G2/B1 every option + Cancel, the 900 ms hold, the done footer, he 200 %). Red → green: first run T663 FR-V04 and F41_G1 failed — the hold was a bare `delay`, which the test clock never runs (nor would a frame-driven screen) → moved onto an animation → green, no test changed. Goldens re-recorded 20 (`close_day_sheet_*` 8 and `close_day_all_logged_*` 4: ✓ rows, header; `components_fab_*` 8: the „+“ sheet's handle and scrim); looked at he light, en 200 %, fab dark. Gate (T678 + T679 tree): ktlintCheck + detekt + :core:test green; :app:verifyRoborazziDebug 2770 tests — only the 3 golden captures above failed before re-recording, no flaky failure this run; 1 skipped; :app:lintDebug green (no issue in touched files). Questions #46–#47 assumed (a).
- T680 Empty and first-time states (commit "T680: …"; WIPs in this task; T679 = 95f4f906): `:core` `brand/EmptyDay.kt` (`EmptyBand` MORNING/NOON/EVENING with its `BubbleMood`; `EmptyDay.of` = `BubbleMoods.of`'s bands, A-16 — an earlier day → EVENING, a day ahead or a day with a state → none) and `ChartSeries.firstWeek` (< 7 days from the first point with data to the last). `ui/food/FoodEmptyDay.kt` `EmptyDayPage` (LARGE 160 band bubble, `cardTitle` sentence, sub-line, two 56 dp actions; the bubble pops in on the spatial spring, the text and buttons fade 40 ms apart once per showing; nothing moves under reduce motion or in the golden harness) replaces Food's MEDIUM `empty_bubble` after the meals (every meal keeps its taps), header bubble dropped while it shows; actions are existing doors (A-24): „צלם ארוחה“ = `onSnapNow` (D-71), „כמו אתמול בבוקר“ = T406 `sameAsYesterday(BREAKFAST)` only when yesterday had a breakfast, „+ הוסף“ = Add, „הערכה גסה“ = the close-day sheet. The chart readout and the full view's average tile say „אחרי שבוע אראה ממוצע“ in the first week. Tests: `EmptyDayTest` 9 + `ChartSeriesTest` +2 (red: unresolved `EmptyDay`/`firstWeek` → green); `T680EmptyStatesTest` 12 (F83 G1 three bands, E1, E2 22:30, E3 200 %, earlier/ahead/with entries, SC-V3 reduce motion, A-24 one journal group per tap) — red 9/12 on the 1.9.3 Food screen → green. `OcclusionTest` BUG-128 ×2 changed on purpose (FR-V41: the longer empty day; the footer is checked scrolled to the end of the list, where it rests). Goldens re-recorded 4 (`food_empty_day_*`: the band page replaces the MEDIUM bubble; first capture showed the text at alpha 0 → rest pose in the harness, re-recorded; looked at light he, dark en). Gate: ktlintCheck + detekt + :core:test green; :app:verifyRoborazziDebug 2782 tests — only the 3 expected failures (the golden above, Occlusion ×2), fixed and re-run green; :app:lintDebug green. Questions #48–#49.
- T681 Claude screen (commit "T681: …"; WIPs in this task): `:core` `claude/ClaudeChips.kt` (`DataChip`, `areaOf` by word-start keywords en/he, at most 3) — `ClaudeChipsTest` 5, red (unresolved `ClaudeChips`) → green. Header = `ScreenHeader` with the THINKING bubble (only when there is a feed), „מחובר · עודכן ב-HH:mm“ or „עדיין אין בדיקה“; filter chips in pill shape, All first; not connected → the empty state offers „חבר את Claude“; a typing row (live region, idle-loop dots) while a pull runs; new cards fade in (reduce motion: nothing). `ClaudeCard` / `ProposalCard` on the white card, bold titles, data chips in area colours above the unchanged body (Progress/Table rows; TalkBack label+value); proposals say „עדכן“ / „השאר“ and, when the meal changed since Claude saw it, „מבוסס על נתונים מ-HH:mm“ (`ClaudeActions.staleSince` = the existing Accept staleness rule). Tests: `T681ClaudeScreenTest` 9 + `F07ConcurrentEditTest` +1 (F83_M1 stale line); no existing test changed. Goldens re-recorded 30 (claude_feed ×8, claude_feed_empty ×4, claude_feed_empty_synced ×4, claude_feed_fixtures ×2, components_cards ×4, components_claude ×8: new header, chips, card colour, data chips, button words; looked at light he, dark en 200 %, empty light en, components light he). Gate: ktlintCheck + detekt + :core:test (1113) green; :app:verifyRoborazziDebug 2792 tests — only the 6 expected golden failures, re-recorded and verified green; :app:lintDebug green.
- T682 Token-only restyle of everything else (commit "T682: …"; WIP acded2fb): the remaining screens already take colours, type and the sheet shape from the theme (no `Color(0x…)`, no `sp` literals, no hand-made shapes in settings/onboarding/med/changes/deleted/about/corrupt); the cards that kept 1.9.3's 24 / 16 corners now use `CardShape` (28, FR-V02): the safety check's offers and home card, Settings › Backups' three cards, Settings › Movement's info panel. Copy (P-45, copy.md): the five remaining „הכול“ → „הכל“ (`weekly_not_enough`, `select_all`, `life_mode_normal_effects`, `story_focus_one_meal`, `health_unavailable_any`). `T405SelectionModeTest` changed on purpose (P-45: it taps „בחר הכל“). No layout or behaviour change. Goldens re-recorded 36 (home_safety_card ×8, safety_offers ×8, settings_backups ×8, settings_movement ×4: the 28 corner; life_mode_sheet he ×4, today_selection he ×4: „הכל“); looked at settings_backups light he, safety_offers dark en. Gate: ktlintCheck + detekt + :core:test green; :app:verifyRoborazziDebug 2792 tests — 6 expected golden failures (re-recorded, verified green) + T629FoodItemRowsTest FR-W52 (known flake, green alone); :app:lintDebug green.
- T683 Transitions (commit "T683: …"; WIPs 4b344adb, e0d13ea9; T682 = 8e44f790): tile → area shared element (FR-V50, D12-01) now real — the area destinations (Water, Weight, Movement, Fasting, Med) and More get the nav scope (`AreaNavScope` / `ProvideNavScope`; 1.9.3 had the keys but no scope, so nothing paired); `kalilShared(key, area = true)`: container on `spatial.slow`, the hero's content fades in from 250 ms; the area screen itself only fades in when opened from a tile (`KalilNavTransitions.navEnter/areaEnter`), back = a plain fade while the container shrinks to the tile (`navPopEnter/tileReturn`); More's tiles (water, weight, movement, fasting when on, „התרופה שלי“ → new `AREA_MED` on the medication place) have their own key suffix `@more` (`SharedKeys.area`, `LocalAreaFromMore`), so a Today ↔ More tab switch never pairs tiles; predictive back seeks it (Navigation 2.10). Full view: the T670 slide pair moved into `KalilNavTransitions.fullViewEnter/fullViewPopExit`. BUG-144 (S2): Navigation's default `predictivePopExitTransition` (scaleOut 0.7) ran during the back gesture — also under reduce motion — and the full view shrank instead of sliding → the NavHost passes `predictivePopEnter/ExitTransition` (fade under reduce motion; the full view a linear slide toward the end side). Food (question #29 → #52): the meals stagger in on Food's first open of the session and a day change slides the content 24 dp in from the swipe's side (`ui/components/Entrance.kt`: `EntranceLedger` in memory + instance state, `rememberEntrance`, `Modifier.staggerIn` rise 14 + fade, `staggerDelay` cap 6; `rememberDayShift`/`dayShift`); Today's cards enter the same way (ux §1), except on a launcher cold start (the blink is the opening; T644 F71_G4 caught the entrance hiding under it → skipped while `LocalColdStartBlinking`). Reduce motion: nothing spatial anywhere. Tests: `T683TransitionsTest` 15 (fasting tile → area grows from the tile — T691's open item; predictive back halfway/cancel/release; SC-V3 reduce motion tile↔area + predictive back + full view; More's tile grows with its own key; More keys table; full view from the end side LTR/RTL; BUG-144 full view slides on the gesture; Food day slide; SC-V3 Food day change; Food stagger first open only; SC-V3 no entrance; stagger cap; SC-V3 Add tray). Red → green: the three grows/predictive tests red without the area scope (run with the scope removed: 3 failed) → green; SC-V3 predictive back red (area_list, fast_clock … scaled 0.7) → BUG-144 → green; BUG-144 full-view test red (off-screen at once with a spring seek) → linear seek → green; T644 F71_G4 red with the entrance (blink never seen) → blink rule → green. Chart SC-V3 is T669's G8; the save moment's is T671's. Goldens: none re-recorded (no golden diff; entrances only with the app's ledger). Questions #50–#52. Gate: ktlintCheck + detekt + :core:test 1113 + :app:lintDebug green (RestrictedApi on `currentBackStack` fixed: the origin is read with `rememberSaveable` from `previousBackStackEntry`); :app:verifyRoborazziDebug 2811 tests — F20 F05_G1 (BUG-145, fails the same on 8e44f790, time-of-day: Food's empty page „Snap a meal“, open → T687) and T608 J15 (known flake, green alone) failed; T647SafetyAppTest A-32 failed in one full run and one 3-class run, green in 4 later runs (new flake, a lost ✕ tap at line 181 — watch in T687).
- T685 Performance (commit "T685: …"; WIP 609a5f99; T683 = 3e4a7c5a). **No device here** — what was done locally: Food scroll Macrobenchmark `FoodBenchmark.scrollFood` added next to `TodayBenchmark.scrollToday` (`:benchmark:compileBenchmarkKotlin` green; runs on a device only); stable keys for every item of Today's list (`header`, `coach_0`, `coach_1`) and Add food's list (`picker`, `search`, `no-favorites`, `no-match`, `more-bank`) — Food, Progress, More, the areas already keyed everything; the infinite transitions (Food's now pulse, the water wave, the bubble float; Claude's typing dots share the same `IdleLoop`) pause off-screen and under reduce motion — `T685PerformanceTest` 4 (frame-clock: 0 frames off-screen, frames once scrolled into view, 0 under reduce motion; pins existing `IdleLoop` behaviour, green on first run, so no red step); Compose compiler stability report behind `-PcomposeReports` (app/build.gradle.kts, off by default): 633 restartable composables, **0 non-skippable** (strong skipping) — TodayScreen, HeroSection, HomeAreaCards, AreaTile, RingCluster, FoodDayScreen, MealTimeline, Meal, KalilChart, KalilBubble, ScreenHeader, KalilScaffold all skippable; `TodayUiState` is an unstable class (lists), compared by instance — one new state per emission, as designed; APK delta: local R8 beta build (`KALIL_CHANNEL=beta :app:assembleRelease`, debug-signed, not distributed) **22,063,644 bytes vs 1.9.3 beta 21,758,204 = +305,440 (+1.4 %)**, under the 30 MB budget. **Needs a real device** (steps in `ops/manual-tests.md` › "Performance 1.9.4"): the 1.9.3 Macrobenchmark baseline and the 1.9.4 Today/Food scrolls (< 5 % janky, no frozen frames), Today's first render < 300 ms, log → UI < 100 ms (Perfetto), the off-screen loops on GPU bars, the T683 transitions and predictive back by hand. Goldens: none. Gate: ktlintCheck + detekt + :core:test 1113 + :app:lintDebug green; :app:verifyRoborazziDebug 2811 tests (run with T683): 2 failed = BUG-145 (pre-existing) + T608 J15 (known flake, green alone).
- T686 What's new 1.9.4 (commit "T686: …"; code in WIPs a0a58457 and the T692 WIP; T685 = 0e9726f0): `whats_new_version` 1.9.4, the three copy.md lines in `whats_new_items` (he + en), `whats_new_items_med` stays empty; `WhatsNew.shouldShow` unchanged. `WhatsNewDialog(onWalk)` adds „להראות לך איפה הכל?“ (`whats_new_walk`) only on the after-update dialog (`WhatsNewOnUpdate`); it ends the notes exactly as „הבנתי“ (existing `whats_new_seen`, so offered once, no new key); Settings › About has no offer. Tests: T692WalkTest T686 ×3 (offer → onWalk, About none, Hebrew). On purpose (T686, the notes describe 1.9.4): TodayRound2FixesTest FT2-07 ×2 and F46FirstTimeTest F46_U1 pin the new lines. Red → green: the FT2-07 pins failed on the new array → updated; the offer tests failed to compile (no onWalk) → green. Goldens: none (no What's new screenshot).
- T692 „הראה לי“ walk (commit "T692: …"; WIPs ce3c345a a0a58457 ; T686 = e98d99fe): `ui/today/WalkOverlay.kt` — `WalkState` (memory only) in `KalilScaffold` (`LocalWalk`), anchors published by `HeroFoodPart` (every hero variant, A-2), the „אוכל\“ nav item and the pill; a 45 % scrim with a cut-out, the ink card (corner 20) with `coach_step` + `coach_1…3`, „הבא\“ (`coach_next_tip`) and „הבנתי\“ (`coach_done`) on every step (A-11), step 3's demo bar (`walk_demo_bar`, a picture, never ChangeWriter). Back or „הבנתי\“ ends it at any step. Modal for TalkBack (the frame leaves the tree while it shows; card = polite live region, then the anchor node). Reduce motion: cards just appear (else a spring scale/fade). `WhatMovedCard(onShowMe)`: in the frame „הראה לי\“ starts the walk (its end = the card's 1.9.0 done); alone it keeps the in-place tips — `T613WhatMovedTest` not edited, green. What's new's offer starts it (T686). Tests: T692WalkTest 6 (F78_U1 anchors/order/end once, end + back, F78_U2 TalkBack modal + anchor node, A-11 standalone tips, he 200 %, SC-V3 SpatialFrames) + T692WalkWritesNothingAppTest (SC-V9 in the real app: every table's rows incl. change_journal, `AppSettings` and the settings DataStore file identical before/after; only DeviceLocalStore's `whatMovedDone`). Red → green: first run 3 failures (counter read via text not cd; step-3 card jumped twice → demo bar laid out from step 1, hidden; DB on main in the test) → green; full run caught F169 RR3 (`roundToInt` in ui) → `toInt()` → green. Goldens: 12 new (`home_walk_1_*` 8, `home_walk_3_*` light 4), none re-recorded; looked at he light 100 %, en light 200 % step 3, en dark 200 %. Gate: ktlintCheck, detekt, :core:test, :app:lintDebug green; :app:verifyRoborazziDebug 2823 tests, 1 skipped, only F20FirstRunAppTest F05_G1 failing (BUG-145, open for T687, fails alone too, untouched) after the F169 fix. Questions #53–#55.
- T684 Accessibility pass (commit "T684: …"; WIPs 29760c8a, fe707a36, 08595ad2, 948d2ddd; T692 = 0526af51): the Design plugin's critique + accessibility-review method (read from a scratch clone, nothing run) applied to the 1.9.4 goldens → `docs/reviews/2026-12-08_194-design-a11y-review.md` (S1 0, S2 7 all fixed, S3 9: BUG-146 fixed, 8 logged with reasons). Fixes: small rings fit their numbers at 200 % (autosize, em line height, capped unit floor) and the fast's Started/Ends wrap (BUG-147); More's tile labels never break a word (`WholeWordText`, BUG-148); the water glass's words in the area's button/onButton roles, the part under the wave drawn as a clipped second copy (BUG-149, ≥ 4.5 / ≥ 3 measured); the selected chart range in ink/mint, not a 1.1:1 tint (BUG-150); the bottom axis measures every label and keeps an 8 dp gap, so Hebrew 200 % dates no longer run together (BUG-151); the quick exercise's „+1“ reads „Quick exercise, Done“ (BUG-152); Settings › Movement's time button gets its own line at large font (BUG-146). Tests: `A11ySweepTest` 6 → 16 screens (today, fasting today, progress, Claude, movement/habit settings, food, add, water, weight, movement, fasting, more, full chart, frame, walk) × LTR/RTL × 100/200 % with real text measuring (`@GraphicsMode(NATIVE)`): names, 48 dp targets, a heading, no cut text, no broken word; + `A11ySweepHebrewTest`; `T684AccessibilityTest` 5 (water light/dark contrast, range light/dark, +1 name). Red → green: the sweep's first real run red (30 min, 13:10, Steps/צעדים, My medication) → green; water 2.00/3.34 → green; range light 1.23 → green; +1 red without the description → green. Goldens re-recorded 110 (area_movement 4, area_water 8, area_weight 8, chart_calories_* 18, chart_weight_* 18, chart_full_calories 8, chart_full_weight 8, components_claude 8, components_rings 8, more 2, progress 8, progress_insights_empty 4, today_fasting 8): ring text fit, water role colours, range ink, axis labels; looked at today_fasting he/en 200 %, water, progress he 200 %, chart_weight_month_large he 200 %, area_movement he, chart_weight_year en. Questions #56–#57. Gate: ktlintCheck + detekt + :core:test 1113 + :app:lintDebug green; :app:verifyRoborazziDebug 2855 tests, 1 skipped — F20 F05_G1 (BUG-145, open for T687) and T647 A-32 (known flake, green alone) failed; earlier record runs also showed F04_G1 / T629 FR-W52 (known flakes, green alone).
- T687 QA F77–F84 (commit "T687: …"; WIPs 534867fd, 07bda289, 069d772c, f340cb14, e87f2916; T684 = 27355453): `specs/014-pro-redesign/qa-flows.md` registered in `qa_coverage.py`; F77–F84 = 113 cases (106 [A] as named tests, 7 [D] as manual steps in `ops/manual-tests.md` › QA pass 1.9.4: F77 E7, F77 U1, F78 U3, F81 U1, F82 U1, F83 U1, F84 U1); coverage 1077/1077. New tests T687AppQaTest, T687TodayQaTest plus tagged cases in T609/T612/T630/T645/T665–T683; F84 tags (G1 reduce motion, G3 SC-V8 walk). Bugs: BUG-145 (F20 F05_G1 fixed clock per day part, scoped selector, question #58), BUG-153 S2 hero caption cut at 200 % with 9,999 kcal (`KalilRing` value row `weight(1f, fill = false)` + proportional hero lineHeight; 52 goldens re-recorded in 14 captures, checked), flake pass BUG-154 lost taps on moving rows (`clickWhenStill` / `scrollAndClickWhenStill`: T647, TodayRig, LoggingFlowTest F04_G1), BUG-155 clipboard VM Room reads after DB close (ClaudeClipboardViewModelTest stops VMs and scopes; explains T608 J15 and F05_G4/B2), BUG-156 resetMain raced VM work (rig/VM stop before resetMain in 10 classes), BUG-157 T629 FR-W52 waits for Food to re-emit, BUG-158 T628 leaked scopes, BUG-159 T627 privacy check matched 310 inside a UUID, BUG-160 T628 waited for the stored day after ✕; F41CloseDaySheetTest not reproduced in stress (victim of the leaks). No assertion weakened, tap-count selectors/counts unchanged. SC → tests: SC-V1 F65 (18), T608 (20), T610 (3), F60 (8), T416 (10), T609 (9); SC-V2 ThemeQualityTest SC-V2 F84_E3 ×2; SC-V3 F84_G1/F84_B1 in T666, T669, T671, T675, T680, T683; SC-V4 T685 F84_E2 ×3 + F84_E1 (device); SC-V5 F78_M1 ×2; SC-V6 T645/T665 F77_E2/F77_E4; SC-V7 MigrationTest v6 frozen + F46_R1 v4 backup round trips; SC-V8 F84_G3 walk (T665, T666, T667, T672, T673, T675, T678, T612, T676); SC-V9 T692WalkWritesNothingAppTest + T692 F78_U2; SC-G1 ChartSeriesTest F81_*; SC-G2 T670 F81_G3 ×5 + T669 F81_I1; SC-G3 T669 F81_B1 ×2 + ChartSeries F81_B1/B2. Full `:app:verifyRoborazziDebug :app:testDebugUnitTest --rerun` (490 classes): run 1 1 failed (→ BUG-159), run 2 green, run 3 1 failed (→ BUG-160), runs 4 and 5 back to back green (2895 tests, 0 failed, 1 skipped, ~14 min each). Gate: ktlintCheck, detekt, :core:test 1119/0, :app:lintDebug green. No schema/backup change. Question #59 (≈30 older VM tests close the DB without stopping VMs; assumed leave, fix on first failure). QA report: Ship → T688/T689; `ops/qa/report-1.9.4.md` to be committed by the coordinator from the handback text.
- T688 Fresh review + drift + ponytail (commit "T688: …"; WIPs 3024567b 6a8561de 3e3fff64 e32d993c; T687 = 89b85a90): the three read-only reviews (code at e87f2916) copied to `docs/reviews/2026-12-08_194-{fresh-review,drift-report,ponytail-review}.md`, each with a Resolution section, every finding verified against HEAD. **Fresh review 11/11 fixed** (BUG-161…171): M1 summary tiles count/average days (`ChartPoint.days`; `ChartSeriesTest` `daysCounted == 13` changed ON PURPOSE, SC-G1/FR-G07; app `bucketDays` removed), M2 grow keyed on topic+range, M3 `dailyLabelIndices` for weight on 3 months/year, M4 one bubble per screen with sheets (`LocalInSheet` + frame `SheetBubbles`; app-level T645 cases frame+Today+sheet), L1 `DayInput.protein` (unknown ≠ 0), L2 `TodayUiState.fastAtMinute`, L3 `DayClock.todays()`/`dayTicks` in Progress + full view, L4 selection key adds the window start (hand-off → question #60), L5 `openDay` synchronous, L6 goal line = today's target on buckets, L7 tray no `animateContentSize` under reduce motion. Red → green: :core 2+1 red (M1, L1) → green; :app 12 red (all except M2 at first; M2's test tightened to 600 ms of frames → red at frame 1) → green. **Drift 9/11 fixed** in the docs (inline "superseded by A-n / as built" notes in spec, plan, ux-flows, A-13/A-17; copy.md „Reused or dropped at build“; screen-map A-1…A-37; design-system §P AreaCard/ChangeBar amended lines, §R „As built in 1.9.4“); D14-04 also in code; D14-03 and D14-11 left to T689. **Ponytail 7/11 applied** (PT-01 `animatedCount` gone, PT-05 one `hhmm` + `TimeText` reuse, PT-06 `BackupRow` branches on `BackupAge.broken`, PT-08 `caloriesOver` gone, PT-09 `ClaudeReading`/THINKING mood gone, PT-10 aliases/`shortDate`, PT-11 documented in stack.md §4); PT-02/03/04/07 deferred → question #61. Tests changed on purpose: ChartSeriesTest G1 (BUG-161), BubbleMoodTest + T665ScreenHeaderTest mood lists (D14-04/PT-09), ThemeQualityTest colour list (PT-08). Tests added: ChartSeriesTest 3, T669 4, T670 1, T667 1, T645 3 (×2 fonts), T683 1, DayTicksTest, ChartFullOpenDayTest. Goldens re-recorded 16 (chart_weight_year/quarter ×8 labels; chart_calories_quarter/year ×8 day-weighted average + today's goal line); looked at weight year he light, weight quarter en dark, calories quarter en light. Questions #60–#62. Gate: ktlintCheck, detekt, :core:test 1121/0, :app:lintDebug green; :app:verifyRoborazziDebug 2910 tests, 0 failed, 1 skipped (run 1: the 4 expected chart goldens + T665 THINKING list → fixed; run 2 fully green).
- T689 Release 1.9.4 (commit "T689: …"; WIP 9bb730e7; T688 = 86aa7dc8): `android/version.properties` PATCH=4 (1.9.4; `whats_new_version` already 1.9.4 from T686); CHANGELOG `[1.9.4]` (en + he line: charts, area colours, the bubble in every header, Fasting area, the walk, the save moment, a11y fixes; BUG-133…172; known issues = questions #60–#62; no schema/backup change); README current version 1.9.4 + a charts line; CLAUDE.md 2026-12-08 entry, the 014 line names screen-map.md, "Amendments A-1…A-37 bind" and the Goldfish review — drift D14-03 / D14-11 closed in `docs/reviews/2026-12-08_194-drift-report.md`. **SC-V7 migration proof** vs origin/main: `git diff origin/main -- android/app/schemas android/app/src/test/resources/fixtures android/app/src/test/resources/sc-c1` empty; `FROZEN_V6_SHA256` 88460a1b…2f90bc unchanged and = sha256 of `schemas/…/6.json` on both main and HEAD; `BackupSerializer.CURRENT` 4 on both; `ALGORITHM_VERSION` 1; the only `data/` changes are read-only DAO queries (`observeDayMacros` SUM projection, `StepDayDao.observeSince`) and `DayClock` helpers — no entity, column or table. **Gate:** first run red — BUG-172 (test harness: `T692WalkWritesNothingAppTest` seeded `whats_new_seen` "1.9.3", so with versionName 1.9.4 the 1.9.4 What's new opened over the walk and „Got it“ matched 2 nodes; now seeds `R.string.whats_new_version`, no app change) red → green; re-run `ktlintCheck detekt :core:test :app:lintDebug :app:verifyRoborazziDebug :app:assembleDebug` BUILD SUCCESSFUL — :core 1121 (0 failed), :app 2910 (0 failed, 1 skipped), lint and Roborazzi green; `qa_coverage.py` 1077/1077. **Local beta run 118:** `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=118 :app:assembleRelease` → `app.kalil.beta` 1.9.4-beta.118 (versionCode 10904118), 22,081,332 bytes (21.1 MB, +323,128 vs 1.9.3-beta.117), SHA-256 a6aafbeff787a5bbaf7ec5016b840f40b5b05b2320f652f0187b806922e0acab, `release_smoke.py` OK, apksigner V2 cert SHA-256 3f247ba3…13d11684 (the fixed beta key, installs over 1.9.3-beta.117); copied to the git-ignored `kalil-1.9.4-beta.118.apk` at the repo root. `ops/local-release.md` run 118, next 119. Pending (coordinator): PR/merge to main, the owner's Actions › release run (D-92), the questions round.
- T689 acceptance O-1/O-2 (owner 2026-12-08, S2, `ops/acceptance-1.9.4.md` §A+; commits 23ca2cd0 O-1, 8b1f633d O-2; WIP 121e19e4): **O-1 (BUG-173)** one `WordsAndAction` layout — the button beside the words only while they keep ≥ 60 % of the width, else under them at the end — on `HeroFoodPart`, `NextActionCard`, `AreaCard`, the meal header + not-logged line (`MealSlotSection`), the change rows; ≥ 150 % paths unchanged. Test `O1WordsBesideButtonTest` (360/411 dp × en/he; words ≥ 60 % of every row, no line of the Food part / past-day card holds a single word) 4/4 red (old Row rule) → green; goldens new `today_past_closed{,_360}_*` (8), re-recorded 21 (today_past 100 % 4, home_closed 4, components_cards 4, food_past_day 4, med_card 2, today_ahead 1, today_selection 4 — the button now under the words). **O-2 (BUG-174)** weigh-ins solid 6 dp accent dots in a card-coloured ring; the chart gets every stored weigh-in (an unconfirmed outlier at its logged value, the trend unchanged — #63); `ChartSeries.ticks` ≥ `MIN_TICKS` 3; readout „שקילה אחרונה“ (`readout_last_weighin`, he + en, copy.md). Tests `ChartTicksO2Test` (:core) red → green, `O2WeightChartTest` 5/5 red → green (trend today 117.36 → „117.4“; tap 5.12 → 120.0 + that day's trend, week + month, en + he; the table lists all three, en + he); `ProgressViewModelTest` outlier line changed on purpose (O-2). Goldens new `chart_weight_o2_{week,month}_*` (8), re-recorded 52 (chart_weight_* 18, chart_full_weight 8, area_weight 8, progress 8, … — solid dots + the readout's last weigh-in); looked at o2 week he light, o2 month en dark, weight month en light, area_weight he 200 %, home_closed, food_past_day, components_cards, med_card. Questions #63–#66 (#66 open for 1.9.5). **Gate:** ktlintCheck, detekt, :core:test 1124/0, :app:lintDebug, :app:verifyRoborazziDebug 2922 (0 failed, 1 skipped), :app:assembleDebug — BUILD SUCCESSFUL (one pre-gate F169 RR3 hit on a draft `roundToInt`, fixed before commit); `qa_coverage.py` 1077/1077. **Beta 118 rebuilt:** 1.9.4-beta.118 (10904118), 22,081,800 bytes, SHA-256 210180a775f7c89493bace2dd6d2af908919a3fec8552ec14d0c5294b9cb52c5, cert 3f247ba3…13d11684, smoke OK; `kalil-1.9.4-beta.118.apk` overwritten.

## v1.9.5 (fix pass, T693)
- 2026-12-08, branch `fix-1.9.5` from main e0cbbddb. Plan `ops/qa/fix-1.9.5-plan.md`: acceptance #1–#28 + question #66 →
  BUG-175…203, each with a regression test and its bug entry (`ops/qa/bugs.md`); assumptions in `ops/questions.md`
  (2026-12-08 — v1.9.5, #1–#8). No schema/backup change (schema 6, backup format 4, `ALGORITHM_VERSION` 1).
- Fresh-context review of the diff: R1 (restore preselect tiers inside REGULAR), R2 (bucket readout on day one), R4
  (AddFlow checks `RevertResult.Changed`) fixed in d2153e36; ktlint/detekt clean (70b47a03).
- Gates (Windows PC, `--rerun-tasks`, ktlint + detekt + lint + :core:test + :app:testDebugUnitTest incl. Roborazzi verify +
  assembleDebug + `qa_coverage.py --check`): :core 1130/1130 every run; lint 0 errors; QA 1077/1077; buildSrc tests green.
  :app 2974 tests: run 2 — 2 failed (DataStore rename, BUG-205); run 3 — 1 failed (T462 R3-06 race → BUG-204, fixed);
  run 4 — 1 failed (CopyLintTest caught „start over“ in the new What's new copy → reworded); run 5 (final code) — 1 failed
  (F1-19, DataStore rename, BUG-205). The failed tests pass on re-run (4/4). Not two fully green :app runs on this PC:
  the DataStore rename failure is a Windows host issue (BUG-205, question #8).
- Emulator (Pixel_8, app.kalil.dev 1.9.5, made-up data only): What's new 1.9.5 (he); the walk — step 1 anchor on screen,
  one card, below the status bar, step 2 survives rotation; CLOSE_DAY `--es day x` warm and cold — no crash; Today on
  yesterday → Progress „+“ → „בא לי לנשנש“ shows today's „נשארו 1,188“ (he and en); Calories week 2.12–8.12 with 2.12
  empty shows the daily average 1,435; „ימים עם רישום“ today on the right, one-line labels (he/en, light/dark, 200 %);
  weight readout stacked at 200 %.
- Local beta 1.9.5-beta.119 (`app.kalil.beta`, code 10905119), fixed key 3F:24:7B…, smoke OK, 21.1 MB, sha256
  f27faa14…cfac243a; a chat file only. Next run number 120.

## v1.9.6 (015)
- 2026-12-08, builder clone `C:\dev\kalil-196` (core.autocrlf=false), branch `015-data-charts` from main 0d21c468
  (1.9.5 merged). Baseline `:core:test` 1130/1130.
- **BUG-205** (01cd5059): root cause = DataStore's atomic rename of `settings.preferences_pb.tmp` fails when the host
  briefly holds the fresh file (Windows only). Fix in the test setup: `TestSettingsModule` (`@TestInstallIn` replacing
  `SettingsModule`) gives every Hilt test an in-memory `DataStore<Preferences>`; tests of persistence, encryption and
  migration keep their own file DataStore. Tests: `InMemoryPreferencesDataStoreTest`, `TestSettingsModuleTest` (no
  settings file in a Hilt test). On purpose: T692 compares every stored key from the injected store, not the file
  bytes. Three full `:app` runs: see the line below when they end.
- **T700 STEP 0:** Goldfish review (3 fresh reviewers) → `docs/reviews/2026-12-08_015-step0-goldfish.md`, 33 findings
  (4 High, 18 Medium, 11 Low); accepted → spec › Amendments A-35…A-67 (G0-2, G0-4 in part; G0-3, G0-24, G0-25
  rejected: they undo a line of the builder prompt). gaps.md and plan.md re-checked against the 1.9.5 code (A-67
  table, "Re-checked T700"); 1.9.5 #2 (BUG-176), #7 (BUG-181, a readout — A-35) and #12 (BUG-186) are on main.
  Assumed #1–#6 and the new #7–#9 logged in `ops/questions.md`. **Baseline (SC-D5):** not measured — the benchmark
  app has no data and a meaningful year-of-weight run needs a seeded device (question #9); the benchmarks are added in
  T716. T703 therefore keeps the 1.9.4 grow (A-23's default) with the rebuild-counter test.
- **BUG-205 gate run 1** (01cd5059, full `:app`): 2975/2976 green; the one red was `T473LoopStatsAppTest` F33_E4, which
  asserted the settings file exists — Hilt tests no longer write one (deterministic, not a flake). Changed on purpose
  in 731d0667: it checks every key the in-memory store holds, as T692 does. The three runs restart on 731d0667.
- **T701** (0071e4b7): Vico 3.3.1 → 3.4.0, version only. No Vico default formatter is used (every axis, goal and label
  formatter is Kalil's own), so 3.4.0's number-formatting change does not reach the app; no API change needed. Chart
  goldens byte-identical on 3.4.0 except the Calories full view (T702's lowest tile).
- **T702** (e806d37c): `ChartSeries.summary` min/max over LOGGED days only. Tests `ChartSeriesTest` F85_B1, F85_M1; on
  purpose F81_B1 (min = max = 2000). Goldens `chart_full_calories_*` re-recorded (lowest 0 → 1,622).
- **T702b** (0af4f474): `ChartTopic.MICRO` + `ChartSeries.micro`, read-only `MicroWorkoutLogDao.observeSince` /
  `observeFirstDay` (no schema change), every `when (topic)`. Tests `MicroSeriesTest`, `T702bMicroLoadTest`.
- **T703** (next commit after 731d0667): no baseline (question #9) → the 1.9.4 grow stays (A-23). `modelBuilds`
  counter + `T669KalilChartTest` "T703 FR-D07 a tap, a scrub and clearing the selection build no new model" (the pan
  case joins in T707); T669 reduce motion, BUG-162 and the stagger green (22/22).
- **T704** (see the commit after 0c7bf10e): `core/trend/WeightPace.kt` — `Pace.Known(kgPerWeek, percentPerWeek,
  trendNow, lastWeighIn)` / `Pace.NotEnough(weighInsNeeded, daysNeeded)`; OLS of the trend over the 21 days ending on
  a day, fitted to the last real weigh-in (A-1); `tooFast` = both windows (ending today and 7 days ago) losing > 1 %
  a week (A-52, reuses `TargetCalculator.MAX_WEEKLY_LOSS_FRACTION`). Red → green: `WeightPaceTest` (13). A-16: rows
  `WeightPace.MIN_WEIGH_INS` / `MIN_SPREAD_DAYS` in `docs/nutrition-method.md` + `MethodConstantsTest`; §3 says how the
  pace is made (P18). Test data note: daily data faster than ~1.3 kg a week sits > 2 kg from the lagging trend
  (outliers), so the fast cases build trend points directly.
- **T705** (the commit after 2854e2c6): `core/target/GoalDate.kt` — None → Reached → NotEnough → NotDown → the weeks
  at the capped pace (`TargetCalculator.maxPaceKgPerWeek`) → Far (> 104) → OnDate; the day = last weigh-in +
  round(weeks × 7), Sunday on or after, never before today (A-29). Red → green: `GoalDateTest` (11: 20 weeks, a 2 %
  slower pace same date, the cap, Far at 105 / a date at 104, NotDown flat/gain/−0.1 boundary, NotEnough, Reached
  equal/below/before the pace, None ×3, read 6 days later same date, a past day → this Sunday, the snap incl. the year
  end). A-16: `GoalDate.MOVING_KG` / `FAR_WEEKS` rows + §3 "The projected date" (P18).
- **BUG-205 verified:** three full `:app:testDebugUnitTest` runs at 731d0667 in the gate clone, each 2977/2977 green
  (11.1, 10.6, 10.8 min; runs 2 and 3 with `--rerun --no-build-cache` — a first try of runs 2–3 took 0.1 min from the
  build cache and was not counted). `ops/qa/bugs.md` BUG-205 → verified.
- **T706 look** (FR-D01…D05, A-6, A-17, A-24, A-25, A-28, A-33): plot 220 dp (full 300 dp), guidelines at 50 % with
  none within 8 dp of the goal (`clearOfGoal`), the base line whole, the unit above the value axis (`axisUnitOf`:
  steps/times words), the calorie band ±10 % under the layers (`BandDecoration`), named in the card's readout and in the
  full view's legend row; calorie ticks reach goal × 1.1 (A-6). The crosshair is now our own decoration on every topic
  (Vico's persistent marker drew none on bars after a tap). The readout's band line keeps its room while a day is
  selected (alpha 0), so the plot doesn't jump mid-scrub (the T669 scrub lost a tick otherwise). A-33: the band reads
  on the dark card — alpha unchanged. Tests: T706ChartLookTest (7), T669 22/22, chart/progress packages green;
  goldens re-recorded.
- **T707 zoom and pan** (FR-D10, D12, D13, A-7, A-8, A-14, A-22, A-32, A-40, A-56): `ChartWindow(end, count)` in the
  full view's `rememberSaveable(range)` (a range change resets); the plot draws the window's slice, the readout, tiles
  and table keep the whole range, the selection stays a full-series index. Own gestures (`ChartZoom.kt`, Initial pass;
  Vico scroll/zoom stay off, `ScrubController` refuses while zoomed): pinch around the day under the fingers (fit … 7
  days / 4 buckets, SEGMENT_TICK at a limit), zoomed pan by whole slots with a SEGMENT_FREQUENT_TICK (finger right =
  older), long-press then drag scrubs, tap selects/clears, vertical = the page. The gesture keeps its own current window
  (several moves can arrive before a frame). Slot geometry comes from a probe decoration (Vico's own x0/xSpacing).
  No double-tap (A-56 wins over the task line). „הכל“ chip (48 dp) and the `chart_all` TalkBack action; stateDescription
  adds „בתצוגה מוגדלת“. Zoomed labels ≈ 4 over the window (≥ 3 in 7 slots), by date; no today ring/label unless the
  window ends today. A-14: `ChartFullDest.TABLE`, landings by item key (`scrollToKey`, waits for the first layout).
  Tests: T707ZoomTest (8: pinch/R-02/A-40 summary, pan direction en + he, vertical vs long-press scrub, tap/clear and
  one model build per pan, „All“/action/range reset, WEEK no zoom, TABLE landing), T707ChartWindowTest (7); all goldens
  unchanged.
- **T708 landscape and saved state** (FR-D01, FR-D11, SC-D6, F86 I1/R1): in landscape the full view's app bar is 56 dp,
  the readout and the range chips (+ „הכל“) share one row (`KalilChart(wide = true)`), and the plot takes the viewport
  height left after the bar and the readout row, at least 200 dp (shortcut: the row is taken as 72 dp × font scale).
  Range, selection and `ChartWindow` are `rememberSaveable`. Tests: T708LandscapeTest — the row layout + plot ≥ 200 dp
  on the first screen; SC-D6: a state restore keeps 3 months, the zoom and the selected day. Goldens: chart_full_
  {calories,weight}_land (he/en) and chart_full_calories_zoomed_land; all others unchanged.
- **T707 follow-up** (f6c1da4f): `ChartWindow.zoomed` / `PlotGeometry.slotAt` used `roundToInt` (F169 BUG-102 RR3
  forbids it in ui/); now `Math.round`, and a NaN/zero/infinite pinch leaves the window as it was (new test).
- **T709 pace and date on Progress › Weight** (FR-D20…D23, A-1, A-3, A-4, A-30, G-17): `ProgressViewModel.build` gets
  today and computes `WeightPace.of` / `GoalDate.of` / `WeightPace.tooFast` (LOSS only) from the `TrendPoint`s; the
  Summary is four tiles 2×2 (stacked at large font) with „קצב“ (signed U+2212 kg a week + the share, or what is still
  needed); under the chart, inside the card, the date line for every `GoalDate` state and the too-fast line in the
  weight `text` tone (`pace_fast` takes the 1 as an isolated argument — a bare „1%“ broke String.format). „הכי נמוך“
  shows once (G-17). The „איך חישבתי“ button comes with its sheet in T711. Tests: T709PaceTest, PaceScreenshotTest
  (progress_pace_*). On purpose: T479 F32_E1 (tiles 2×2), T675 (scrolls to the Calories topic), goldens
  progress_{light,dark}_{he,en}_100pct (the 2×2 tiles).
  T709 commit: 221a307d.
- **T710 the date on the Weight area** (FR-D22, D-112 amends 014 FR-V23): `GoalDateLines` sits inside the
  „הדרך ליעד“ card under the bar (nothing in MAINTENANCE: `GoalDate.None`). 014 FR-V23 now points to D-112. No test
  asserted "no date" on the road; T676 maintenance test adds "no date line". New test: T676AreasTest F87 FR-D22 (the
  line inside the road card). Area goldens unchanged (the sample has no goal date).
  T710 commit: 002211cc.
- **T711 „איך חישבתי“ + the Weight full view tiles** (FR-D24, D25, FR-D14, A-16, A-45): `Pace.Known.trendStart`
  (:core, test-first: the trend on the first fitted day). Under the date line a 48 dp „איך חישבתי“ (known pace + a
  date state) opens a `KalilSheet` with his numbers: from → to and the pace (0.01 kg), the division to the weeks (with
  a date), the capped line only when capped, the note, and `CalcLink` → the method page's new section „קצב ותאריך
  משוער“ (`CalcSection.PACE`; 013's trend copy is locked word for word, questions #10). Progress and the Weight area
  pass `onOpenMethod`. The full view's weight tiles are six (five with `GoalDate.None`) through one `TileGrid` shared
  with Progress, stacked at 150 % font (new for the full view). `KalilChart(summary)` speaks `chart_a11y_weight`
  (range, trend, change, pace, date line) on Progress, the area and the full view. `pace_fast` / `how_pace_capped`
  take the 1 as an argument (a bare „1%“ breaks String.format). The A-16 method rows and `MethodConstantsTest` entries
  were already in place (T701/T702). Tests: WeightPaceTest FR-D24 trendStart; T711HowPaceTest (8). Goldens re-recorded
  on purpose: chart_full_weight_* (six/five tiles), chart_full_calories_*_200pct (tiles now stack), about_calc_weekly_*
  (the new section shows at the end), progress_pace_* (the „איך חישבתי“ button). No sheet golden (a dialog window).
  T711 commit: 83f2f07a.
- **T712 energy balance** (FR-D31, D32, A-5, A-27, A-57): `:core` `ChartSeries.energy` (each day takes the latest
  learned week starting on or before it; a bucket averages its days) and `balance` (counted days with both an intake
  and an estimate; the delta rounded to 10). Only `target_history` rows with `observed=` (live) count
  (`learnedWeeks`): early weeks and not-enough rows never draw. The Calories full view draws a dashed step line
  (food text tone, haloed) labelled „הוצאה משוערת N“, and the tile „מאזן משוער / ‎−570‎ ליום / אכלת · הוצאה“ („—“ +
  „אחרי 4 שבועות של רישום ושקילות“ before the first learned week). Its „איך חישבתי“ scrolls to „איך נקבע היעד“, whose
  new first line says it is a backward-looking estimate and never watch calories (A-57: no separate sheet). No Health
  Connect read (T623 already bans calories burned). Tests: EnergyTest (5), T712EnergyTest (7, incl. SC-D3 en + he).
  Goldens re-recorded on purpose: chart_full_calories_* (the line and the tile; the sample now has two learned weeks).
  Also progress_target_calc_link_* (the note under â××× × ×§××¢ ×××¢×â). F01 I1 failed once on a Windows DataStore rename
  (temp-file lock), passed on re-run.
  T712 commit: d4a069b6.
- **T713 comparison with the period before** (FR-D30; F88 G1, B2, M1, E1): `:core` `ChartSeries.previous` (the same
  length just before; YEAR the 12 calendar months before) and `compare` → `Comparison.Known(delta, before)` /
  `NotEnough` under max(3, 40 % of the days that could count; integer 2/5 so 12 of 30 is enough, 11 is not), the
  same counted-day rule as the average. Every bar topic's full view (CALORIES, PROTEIN, STEPS, WATER, MICRO) gets the
  „לעומת …“ tile: signed with U+2212 (0 unsigned), the unit (none for counts), „לפני: …“; no colour for direction.
  Weight has none (pace). `HISTORY_DAYS` 400 → 800. Load measured on the JVM: 801 inputs + the YEAR compare 0.6 ms
  (plan §3.3 budget 50 ms; the device number comes with the T716 benchmark). Tests: CompareTest (6), T713CompareTest
  (5). Goldens re-recorded on purpose: chart_full_calories_*_100pct (the new tile).
  T713 commit: a52e9e77.
- **T714 calories and weight together** (FR-D33, D-114, plan §2.5, §3.4; F89 G1, G2, B1): `:core`
  `ChartSeries.weightAt` (test-first: a day takes its own trend and weigh-in; a QUARTER / YEAR bucket the trend on its
  last day with one, no dot). `KalilChartPair` (new file): the pair title, the range line and one readout
  (`pair_readout_range` / `pair_readout_day`), the calories plot (200 dp, goal line, no band, no time labels) over the
  weight plot (160 dp), both with the same value-axis width (`BaseAxis.Size.Text`) so a day sits at the same x; one
  selection and one haptic tick for both, one `ChartWindow` with the pinch/pan on a Box around both plots. `ChartPlot`
  became internal with three switches (`timeAxis`, `axisSize`, `showBand`), so `KalilChart` and every caller are
  unchanged. Simpler than plan §2.5: no `ChartSelection` class — the pair owns its selection and hands it to both
  plots (the same effect, no change to `KalilChart`). The Calories full view uses its own data; the Weight full view
  loads the calories through a second `ChartFullViewModel` (`key = "pair"`, A-10). In the Calories view after the
  split, in the Weight view after the tiles. SC-D2: the calories plot is `fullPoints` (the table's list) and the weight
  plot is `weightAt` over the same days (WeightAtTest). Found on the way: BUG-206 (a fake weigh-in dot on weight YEAR),
  fixed in the shared plot. Tests: WeightAtTest (3), T714PairTest (6). Goldens: chart_pair_week_* / chart_pair_quarter_*
  (new, he/en, light/dark, 100 / 200 %); chart_weight_year_* re-recorded on purpose (BUG-206).
  T714 commit: 2accb905.
- **T715 movement and sparklines** (FR-D40, D41, D42, D14; SC-D7): micro-workouts are `KalilChart(MICRO)` in
  `WorkoutsCard` (done ones per day, no goal, the four ranges, ⤢ and the table; one line when none are done yet), fed
  by a second `ChartFullViewModel` (`hiltViewModel(key = "micro")`, the T702b MICRO query) in `MovementAreaRoute`; a
  rig without it draws `MovementUi.history`. `MovementCharts.kt` deleted (the 7/30-day steps and micro bars; steps
  have the T677 chart) with its unused strings (`chart_goal`, `progress_days_7/30`, `progress_steps_*`,
  `progress_micro_days_cd`; the micro title and empty line stay). `WeekSparkline`: today on the right in both
  languages (the RTL flip removed, R-02). FR-D14: every card chart speaks `chart_a11y_full` (topic, range, average,
  lowest, highest, latest, target; `chart_a11y_nogoal` for MICRO or no goal) and offers „פתח את הטבלה“ (Progress
  cards, Weight, Water, Steps, Micro → `ChartFullDest.TABLE`). Tests: T715MicroCardTest (3) + Hebrew (2),
  T715SparklineDirectionTest (he/en pixels). Changed on purpose: MovementHistoryCardTest removed (its bars are gone,
  replaced by T715MicroCardTest); WeekSparklineTest T461 "right→left in Hebrew" → T715 "today on the right";
  T677MovementAreaTest clicks the first ⤢ (the workouts card now has its own). Goldens re-recorded on purpose: the
  Movement area, the workouts card and the Hebrew sparklines.
  T715 commit: c49add1a.
- **T716 review fixes** (fresh R-1…R-5, design DS-1…DS-14, drift D15-01…D15-15):
  - DS-1: `pace_pct` / `pace_fast` / `how_pace_capped` take the number with its „%“ inside one isolate („‎0.5%‎“, never
    „%0.5“). Tests: T716ReviewFixesHebrewTest „DS-1 the share reads 0_5% inside the isolate“, „DS-1 the too-fast line…“.
  - DS-2: the 7-day / 30-day tiles use `minusKg` (U+2212, the pace tile's minus). Test: „DS-2 the 7- and 30-day tiles…“.
  - DS-3: cause = `ProgressSamples.sample` was built by hand and never ran `WeightPace` (production does, in
    `withPace`); the sample now takes `WeightPace.of` of its own weigh-ins (−0.4 kg a week; the date stays None so the
    screens that copy it keep their layout). A null pace (no trend) now says „עוד 6 שקילות“. Tests: „DS-3 …“ (2).
  - DS-4 / D15-05: `ChartLegend` gains „הוצאה משוערת“ (`legend_burn`) with the line's dash (food text, 1.5 dp, 4/4), only
    when the line is drawn in the window; FlowRow so it wraps at 200 %. Tests: „DS-4 …“ (2).
  - DS-5: the burn label sits at today's end under its line (copy.md „end label“), value = the last visible day's
    estimate (A-53) in the tile's rounding (`%,d`). The tile stays the range average by design (A-5). Checked in goldens.
  - D15-01: `GoalDate.moving` (:core, A-52) decides both the NotDown date and the tile's „0.0“. Tests: GoalDateTest
    „D15-01 …“, T716 „D15-01 …“ (2).
  - D15-03: `energy_no_days` („אין ימים עם רישום בטווח“) when weeks are learned but no day has both. Tests: „D15-03 …“ (2).
  - D15-04: A-51 date tile — OnDate the day, Far „—“ + why, NotDown/NotEnough „—“ + `goal_date_none_short` („עוד אין“),
    Reached `goal_date_reached`; OnDate/Far with a known pace = one ≥ 48 dp tile that opens „איך חישבתי“. Tests: „D15-04 …“ (3).
  - D15-06: `ChartSeries.COMPARE_MIN_DAYS` / `COMPARE_MIN_PERCENT` public, a row in `docs/nutrition-method.md`, in
    `MethodConstantsTest`. Not on „איך קליל מחשב“ (it lists only some constants, e.g. not NEAR_TARGET).
  - R-2: `GoalDate.OnDate.kgLeft` / `kgPerWeekUsed` set in `dated`; the sheet only formats them. Test: GoalDateTest „R-2 …“.
  - R-3: `microOf` (rig fallback) now goes through `ChartSeries.micro` — days before the first done one are unknown.
    Test: T715MicroCardTest „R-3 …“.
  - R-4 / D15-02: `ChartFullViewModel.state` `.flowOn(Dispatchers.Default)`; `nowMillis()` once per emission. 800 days kept.
  - R-5: the two double-encoded KDoc lines retyped.
  - Left for the owner/next: DS-6 band contrast (design decision), DS-7 partial-bar outline (design decision), DS-8 labels
    at 200 % (layout redesign needed), DS-9 weight axis padding (owner O-2 ruling), DS-10 year saw-tooth (smoothing
    rule choice), DS-11 micro unit/dot (owner design call), DS-12 inline link (layout design call), DS-13 pair divider
    (design decision), DS-14 200 % corner (layout redesign needed), D15-07…D15-15 (doc/owner rulings pending).
- **T716 QA gate and release 1.9.6** (F85–F90, SC-D5, SC-D8): QA 1146/1147 by the `qa_coverage.py` rules (a Perl port:
  no Python here); F90 E1 (Macrobenchmark `ChartsBenchmark.scrubWeightYear`) compiled, not run — no device (#9, manual
  "Performance 1.9.6"). Reviews fresh / design / drift fixed (above); SC-D8 `specs/015-data-charts/function-table.md`
  proved by F90 G3. Docs: design-system §S v2.11, CHANGELOG 1.9.6, README, `ops/qa/report-v1.9.6.md`, manual "QA pass
  1.9.6" + owner check, CLAUDE.md, roadmap, questions #12–#14. Commits: 9253a65e, 1a855ad7, abbefe2c, then the release
  commit. version 1.9.6.
  Beta 1.9.6-beta.120 (main 927a0955, sha256 55cdcc07…895ee8e2) sent as a chat file; next run number 121.

## v1.9.7 (016)
The medication area from zero (P19, D-119…D-127). Branch `016-medication-area` from main 1b2624e, the architect docs
merged (0cfebc3, clean). Builder environment: Android SDK in `/opt/android-sdk` (platforms 37.0/37.1, build-tools
37.0.0/36.0.0); Maven Central answered 429 here, so a local Gradle init script tries Google, its Central mirror, then
the plugin portal (machine only, not in the repo).
- **T720 STEP 0** (38fe316): Goldfish G1-01…G1-14 → A-23…A-36, the label check → A-37 (semaglutide 168 h);
  `docs/reviews/2026-12-10_016-builder-goldfish.md`; `docs/medication-method.md` constants checked with sources;
  questions #1–#13 assumed. The Macrobenchmark baseline needs the phone ([D]).
- **T721 Schema 7** (f088206): `MIGRATION_6_7` additive (medication + 7 columns, med_dose.doseMg, CREATE med_hunger);
  `FROZEN_V7_SHA256` f80c7935…31c5430; F97 G1 v6 → v7 with every row and value; schema 6 kept frozen
  (`F90 E2 schema 6 frozen in 1_9_6`). On purpose: Q12UpgradeFrom190Test compares with the current version's JSON.
- **T722 Backup 5** (5173413): `medHunger` (module, REPO-empty), `v4ToV5` defaults, `Ingredient` tolerant to null,
  fixture `backup-v5.json`; F97BackupFormat5Test (7). On purpose: F46 R1/R2, BackupRoundTripTest, T602, T647, T627
  (format 5, schema 7).
- **T723 Repository and journal**: `:core` — `DoseChange` carries mg + ingredient (old rows byte-identical),
  `DoseChanges.inEffect` (A-17), `ScheduleTimeline.startOf` / `change` (A-5, A-23: a plan change starts once, at save,
  a week after the latest answered due, nothing due between); journal `MEDICATION`, `MED_HUNGER`, `MedPart` MEDICATION /
  HUNGER / SUPPLY with the dose's status, time, site, hunger value and supply in the summary (A-8). Red → green, honest
  note: the `:core` helpers were written together with T723DoseTimelineTest (8), not strictly test-first; from T724 on
  each `:core` file is red first. `:app` — `saveMedication` / `endMedication` journaled; `answerDue` (A-16, A-17 floor,
  snapshots the amount in effect on the due's date), `correctDose` (A-28), `setSupply`, `boughtPack` (max(left, 0) +
  per pack), `supplyLeft` (derived), `backfillMg` + `pastWithoutMg` (FR-MA105), `saveHunger`; `INSTRUCTIONS_MAX` 1000 and
  the cuts are a logged last guard (`guardHits`, FR-MA103); `deleteAll` scrubs mg, ingredient, supply and hunger (A-9);
  `MedRevertGuard` in every journal revert (A-6: lowest free slot, 5 active → refused `TOO_MANY_ACTIVE`, a plan change
  with a later dose → changed since; a creation counts as a plan change). Tests: T723RepositoryJournalTest (11, each
  reverts its own group, A-8), F46PrivacyTest „016 A-9 …“. On purpose: T586ScheduleChangeRepoTest F55_E1 and F55_M1
  (A-5/A-23: the new day starts a week after the dose, a NONE row between; F55_M1 renamed „…the new a week after the
  dose“), F46ModuleStateTest MODULE_KEYS 6 (A-9). Bar sentences for the new parts: T730c.
  Persona fixtures regenerated on purpose (`-Pkalil.writeFixtures=true`): format 5, schema 7 (they still said format 4,
  schema 5). Phase-1 gate (ktlint, detekt, lint, `:core:test`, `:app:testDebugUnitTest`, assembleDebug): 3123 tests,
  2 failed — PersonaFixturesTest (the stale fixtures, fixed) and T692WalkWritesNothingAppTest (the `life_mode` row of
  the seed was closed by the app-start job while the walk ran: a start-up race in the test, not 016; passes alone,
  watched in T736).
- **T724–T727 `:core`, red → green**: the tests were written first, over stubs that answer NONE / 0 / empty; red =
  `:core:test --tests 'app.kalil.core.med.*'` 147 run, 48 failed (MedWeekTest 19 of 20, DoseLevelTest 8, T726MedCountsTest
  8, MedReminderPlanTest 11, MedicationMethodTest 2); green = all 49 new pass, `:core` 1237.
  - **T724 `MedWeek`** (FR-MA20…MA34, MA40): the hero states in rank order from the schedule timeline (A-23), DUE start
    min(day start, due − 60 min) never before eveAt (A-24), LATE until eveAt(next) weekly / the next DUE start daily
    (A-27), k from the previous scheduled due (A-3), `previousLate` (A-26), `canMark` (A-25), `nextChangeAt` (A-31),
    History rows (`ASKING` / `UNMARKED`, never „החמצת“), `rank`. `DoseMark` carries the time, mg, site and text (A-16);
    `DoseSchedule.calendarAt` is internal for the evening instant. MedWeekTest (20) incl. F91 G1, E1–E5, E7, R1, M1,
    DST (Asia/Jerusalem's own rules).
  - **T725 `DoseLevel`** (FR-MA70…MA73, D-120): one compartment, first-order absorption; tirzepatide 120 h / F 0.80 /
    ka 0.10 h⁻¹, semaglutide 168 h / F 0.89 / ka 0.05 h⁻¹ (A-37); a 3-hourly series ending now; only weekly injections of
    the two ingredients with a typed mg, counting marks of the current ingredient (A-30). Golden 4 × 2.5 mg table from an
    independent Python computation (±0.01 mg); A-13 steady state ≈ 1.6× (±0.08). `MedicationMethodTest` reads the
    constants table in `docs/medication-method.md` (Gradle passes the path, the file is a test input).
  - **T726 `Supply`, `MedHunger`, `DosePeriods`, `LearnPick`** (FR-MA63…MA65, MA77…MA79, MA83, MA92; A-15, A-21, A-36):
    the derived count (never below 0), the 14-day line, the evening supply line; hunger weeks (Sun–Sat, half-up) with
    A-21's base week; dose periods by mg (else text) — „בזמן“ only for ≥ 14 days with 2 trend points; the one card.
  - **T727 `MedReminderPlan`** (FR-MA50…MA57, A-10, A-25): per reminding medication the next 3 open dues: EVE (weekly,
    on, ahead), DOSE, FOLLOW (+2 h; never ≥ 22:00, before the morning edge — the quiet end when quiet hours wrap
    midnight, else 07:00 — inside quiet hours or an off range); `until` = when the dose stops asking; `onlyOne`.
    MedReminderPlanTest (11) incl. plan §5.6's quiet-hours cases, A-10 23:00 / 00:30, two medications, DST.
- **T728 Planner, channel, actions** (FR-MA50…MA60, A-10, A-11, A-20, A-24…A-26): `MedAlarmPlanner` plans from
  `:core` `MedReminderPlan` (no logic of its own): four channels — MED_DOSE, MED_FOLLOW_UP, MED_EVE (new,
  `NotificationKind.MEDICATION_EVE`, the gate posts it silent always), MED_TASK — appended last in both enums. Fire
  re-reads the plan as it stood a minute before the armed time and re-checks now: answered or past its asking time →
  nothing (A-25). The evening notice on `medication_quiet` (IMPORTANCE_LOW, created and deleted with the module):
  „מחר / הלילה: {name} {dose} · {time}“, the site, the supply line computed at fire, no buttons, times out at the due.
  The dose: „{name} {dose} · {time}“, the weekly shot or pill line, A-26's previous-late fact, „זו התזכורת היחידה
  היום.“, his instructions; „נלקח · אחר כך · לא לקחתי“; clears the evening notice; times out at eveAt(next) / the next
  DUE start. The follow-up replaces it (same id): „{name} · עוד לא סומן היום“, „נלקח · לא לקחתי“. „אחר כך“ only
  cancels (the 30-minute snooze path is gone; `LATER_MIN`, `MAX_LATER` removed); „לא לקחתי“ = `ACTION_SKIP` → SKIPPED
  with „נרשם: לא נלקח · בטל“; the 1.9.6 „לא עכשיו“ intent still only cancels. Every module notification
  `setLocalOnly` (A-20) and carries its due id, so `ModuleState`'s dose observer clears it when a mark lands anywhere
  (A-11, FR-MA57). Upgrade (§5.5): once (`LedgerState.medPlan` = 1) the 1.9.6 MED_DOSE snoozes leave the ledger and the
  dose / evening / answer ids are cancelled, then the plan re-arms. Task date in words (G-12; Hebrew adds „ב“, #15).
  Six 1.9.6 strings that nothing reads any more removed (`med_notif_title`, `med_notif_follow_up`, `med_action_later`,
  `med_action_not_now`, `med_answer_taken_site`, `med_task_on`). Tests: F92NotificationsTest (16: G1, G2, M1, the skip,
  R2, E1, E3 ×2, E4, E5, E6, I1, R1, A-24, A-25, A-26, the channels on/off), NotificationIdsTest (eve range),
  NotificationGateTest / MedReminderRulesTest (the new kind). The channel test lives in F92 (not F56MedChannelTest: the
  quiet channel is not a Settings screen case). On purpose in F47DoseReminderTest: G1 (title, three actions,
  „Recorded …“), B2 (the follow-up's words and buttons), A-4 (no 01:00 follow-up is armed, A-10), F47_R2 / R1 / R4
  (the Later snooze is gone → Later only cancels, never takes another dose away, never moves the follow-up), F54_M1
  (no snooze: Taken at 03:40 answers that night's due; the notification times out at the 04:00 day start).
- **T729 Every notification opens the area** (FR-MA03, MA04, A-11, A-12, plan §5.4): `MedLinks` (ui/navigation) is
  the module's one way in: an `InternalIntents`-stamped explicit `app.kalil.OPEN_MED` with a `MedTarget` (AREA ·
  TOOLS_SUMMARY · TOOLS_TASKS), request codes 8300 + ordinal, so a task notification never changes where a dose one
  leads (A-12). Dose, follow-up, evening notice and „נרשם“ → AREA; the task → TOOLS_TASKS; „הכן סיכום“ → TOOLS_SUMMARY.
  `MainActivity` reads it first (untrusted → nothing; module off → stays where it is) and `KalilApp.openMed` builds
  Today › More › MedDest, so Back goes to More, then Today (SC-MA4). A 1.9.6 trusted `SettingsLinks` MEDICATION intent
  already sitting in the shade opens the area too (A-11; with its summary flag → the summary). Until T734a's
  MedToolsDest exists the two Tools targets open the 1.9.6 MEDICATION section on top of the area. The old summary
  branch in `MainActivity.handle` is gone (MedLinks owns it; an untrusted settings intent still only opens the section).
  Tests: F92NotificationTapTest (4, Hilt + MainActivity: SC-MA4 back stack, A-11 old intent, untrusted, module off),
  F92NotificationsTest F92_G3 (targets + trusted), NotificationIdsTest (8300/8301/8302). On purpose in
  F47DoseReminderTest F52_D2: „Prepare a summary“ is checked through `MedLinks.EXTRA_MED_TARGET` = TOOLS_SUMMARY
  instead of `SettingsLinks.EXTRA_MED_SUMMARY` (A-12).
- **T730a Area colour and the More tile** (FR-MA02, MA23, MA110, A-19, A-21, A-31): `AreaRoles.med` (berry) joins
  `KalilAreaColors`, the same in every theme, its own table (light button = the accent; dark track and ink berry).
  Measured (WCAG): light text/container 6.81, onContainer 9.66, onButton/button 6.37, accent/track 4.07,
  accent/container 4.97, text/white 8.72; dark text/container 7.55, onContainer 12.0, onButton/button 8.11,
  accent/track 5.73 — and every pair passes on all 30 schemes' surfaces (ThemeQualityTest SC-V2 now includes med).
  A-19 hue distance (HSL) of the container: light `#F7DCE8` was 18.7° from Movement's → fails → moved toward violet to
  `#F7DCEC` (27.6°; food 65.6°, water 114.4°, weight 171.1°, fasting 91.4°), contrast unchanged; dark `#3A1A2D` 25.6°,
  kept. The accent stays `#A23670`. Logged in design-system §T. `:core` `MedTile` (test-first: red 7/8 → green 8/8):
  the short line (TODAY / TOMORROW / ON_DAY compare calendar dates, so a 01:30 dose in EVE after midnight says „היום“,
  A-24; TAKEN for TAKEN and EARLY; LATE; SKIPPED week / today) and the ring fill (DUE, LATE full; SKIPPED and no mark
  empty; else day k), the ring only for a weekly hero (assumed #5). `heroOf` (app, FR-MA34: the scheduled medication
  whose state ranks first; ended ones stay in for A-23's 6 days). `MedTileViewModel` re-reads at `nextChangeAt`, on
  any change and on More's resume (A-31). `WeekRing` (7 segments, from the top, clockwise LTR / mirrored RTL, a local
  40 ms × index stagger, a tween (no overshoot), snap with reduce motion, an empty segment draws only its track; 64 dp
  on the tile, 118 dp default for T730b). `MedMoreTile`: the full-width berry row after the other tiles (its 1.9.6
  place, screen-map row 33), „טיפול תרופתי“, the line, the ring; ring under the words at ≥ 150 % font; one TalkBack
  sentence; never a name or dose. `area_med` → „טיפול תרופתי“ / "Medication" (copy §A). Strings `medx_tile_*` (7).
  Tests: MedTileTest (8), T730aMedTileTest (6: off, DUE → LATE at the boundary on a fake clock, taken + no name or
  dose on screen, daily no ring, the TalkBack sentence and tap, no state yet), ThemeQualityTest (+2: the table, A-19).
  Goldens: med_tile_due / taken / between / daily × 8 (new). On purpose: `more_*` ×8 re-recorded (the berry tile);
  T612MoreTest and T678MoreTest read „טיפול תרופתי“ instead of „התרופה שלי“, T610AreasHiltTest and
  F92NotificationTapTest "Medication" instead of "My medication" (the renamed area, copy §A).
- **T730b Hero, ring, rows, pill** (FR-MA10…MA13, MA20…MA35, A-3, A-4, A-16, A-21, A-26): MedDest now opens the new
  area (`MedAreaHost`). Order (FR-MA11): the notifications-off row (timed medications and MED_DOSE not allowed), one
  hero, the rows of the other medications, then the three rows „איך אתה מרגיש היום?“ · „ידע קצר“ · „כלים“, and one
  bottom pill (`MedArea.pill`: DUE „סימנתי שלקחתי“ marks now with the suggested site; LATE / EVE open the sheet; else
  „איך אתה מרגיש?“, tonal; nothing yet → „הוסף תרופה“). The header names the hero medication in one line (FR-MA10) and
  carries the new `AreaHeader` menu slot after 🕒 (A-16): add, edit, extra, about, help, turn off, delete (two steps,
  the 1.9.6 `DeleteDialog`). `MedHero` speaks every state (LATE, DUE, EVE, EARLY, TAKEN, SKIPPED, BETWEEN; the night
  wording before the day start, A-24; the previous late mark, A-26; his own instructions in LATE, „עוד“ after 4
  lines, FR-MA21; drift D16-08): words on the start side, the 118 dp `WeekRing` on the end side with one centred block in dp-sized text
  (never meets the stroke at 200 %, measured), stacked at ≥ 150 %. The daily hero shows 7 dots, newest on the right
  (R-02), no ring; an as-needed medication alone gets a plain hero with „רשום מנה“. A row: name, the tile line, a 48 dp
  circle that marks the open dose now (`answerDue`, journaled). Empty: „עוד אין תרופה כאן“ + only „ידע קצר“; all ended:
  „הטיפולים הסתיימו“ (A-3). `MedAreaViewModel` re-reads at the soonest `nextChangeAt`; writes go through the repository
  (`answerDue`, ChangeWriter); a second mark of the same dose shows „כבר סומן“ only. Bridge until T731/T733/T734: the
  sheet, feel, learn, tools and log entries open the 1.9.6 medication place inside the area frame („כלים“), the form
  is the 1.9.6 form, „מה זה“ the 1.9.6 intro — nothing of 1.9.6 is lost on the way (screen-map). `AreaAction` gains
  `tonal` (the feel pill on the container colour). No bubble on the page (FR-MA05).
  Tests: T730bMedAreaTest (17: every state's words and buttons, the pill per state, daily dots, two medications, empty,
  all ended, NONE, the order, A-26, no bubble, the ring centre inside the stroke at 200 % Hebrew), T730bMedAreaWritesTest
  (3 FlowTests: one tap marks DUE with the suggested site, a row's circle marks, LATE → „לא לקחתי“ is SKIPPED and never
  asks why, each one journal group). Goldens: med_area_{between,eve,due,late,taken,early,skipped,daily,two,empty} × (he light 100/150/200,
  en dark 100), new. On purpose: `FastingAreaScreen` names its `onClick` argument (the new `tonal` parameter),
  `DeleteDialog` is internal (reused by the menu). `:app` 3187 tests (1 skipped), 0 failed; ktlint, detekt, lint green.
- **T730c The confirm moment and the change bar** (FR-MA14, MA45, A-1, A-8): the DUE pill „סימנתי שלקחתי“ is a confirm
  pill — once `answerDue` has written (never for „כבר סומן“), the pill stays on screen although the hero is TAKEN, morphs
  to a circle (spatial fast spring), draws its ✓ (160 ms), plays one CONFIRM haptic and hands back; then the page's
  pill is the next job. `ConfirmMorphButton` gains colours, the morph spec and a text style, and snaps back to a pill
  when `confirmed` turns false (the add flow passes nothing: its goldens are byte-identical). The hero's words swap
  14 dp up with a fade (spatial default), fades only with reduce motion; the ring refills (T730a). A-1: the frame tells
  the bar whether `MedDest` is on screen (`ChangeBarViewModel.medAreaShown`); outside it MED groups are as if the module
  were off (no bar, no count). The bar's „שינויים“ inside the area opens the MED list; „שינויים“ from anywhere else lists
  no MED group — only the area's 🕒 does (`ChangesViewModel.area(MED)`). A-8 sentences (`ChangeSentence`): a new mark
  „נרשם 10:03 · ירך ימין“ / „נרשם 10:03“ / „נרשם: לא נלקח“; hunger „נשמר: רעב 4“; supply „נוספו 4 מנות · עכשיו 5“
  (plural; „נוספה מנה אחת“) or a correction „יש לי עכשיו 5 מנות“; a medication's add „נוסף: <name>“; an edit keeps the
  1.9.6 „עודכן: <name>“. Never a dose value (D-80). New strings `medx_bar_feel`, plurals `medx_bar_bought`,
  `medx_supply_fix`.
  Tests: T730cMedBarTest (2: the bar only in the area, then gone; the sheet lists MED only from the area's 🕒),
  T730cMedSentenceTest (3, en + he), T730cMarkThenTodayTest (Hilt + MainActivity, SC-MA1: a MED change of today — bar
  in the area, none on More or Today, no medication text on Today), T730cConfirmTest (the held pill, „Saved“, then the
  next job; writes nothing). On purpose: F47DoseCardTest F47_G1, D1104MedAreaCardTest "a tablet", F48SideEffectTest
  (G2, B2, R1) — the 1.9.6 Today card's change no longer shows on Today's bar (A-1); each now asserts that, then undoes
  the same group from the area's bar (`medAreaShown(true)`). T733 removes that card. Goldens med_area_{due,two,daily} ×4
  re-recorded (the DUE pill's label is drawn by the confirm pill: a sub-pixel move). `:app` 3194 tests (1 skipped),
  0 failed; ktlint, detekt, lint green.
- **T731 Mark sheet and site grid** (FR-MA40…MA47, MA63…MA66, A-15, A-17): `:core` `MarkTime` (test-first, red 7/7 →
  green 7/7): the „מתי“ chips (DUE / EARLY: „עכשיו“, „במועד“ only once the due has passed, „שעה אחרת“; LATE: „ביום
  המועד“ preselected, „היום, עכשיו“, „יום ושעה אחרים“), each chip's instant, the A-17 floor (the later of the due − 6
  days and a minute after the previous due's `takenAt`, or that due when never taken) and the clamp (never the future;
  now wins over a later floor). `MedMarkSheet` (`KalilSheet`): the title by form (A-15: „סימון הזריקה“ / „הכדור“ /
  „המנה“), the subtitle „זה יירשם למנה של {day} {date}“ always (FR-MA40; + „בחר מתי זה היה באמת.“ in LATE), the chips,
  a time picker (today) or a date picker (floor day … today) then a time, and for an injection `SiteGrid`: rows „בטן“,
  „ירך“ (+ „זרוע“ only when arms are on; else „זרוע כבויה, כמו בעלון. אפשר להפעיל בכלים.“), columns „ימין“ then
  „שמאל“ (the right column first in RTL), 60 dp buttons, „מוצע“ in the accent and preselected, „בשבוע שעבר“ on the
  previous mark's site, the selected one with the container fill, an accent border and a ✓; TalkBack „ירך ימין,
  מוצע“ (radio, selected). „סיום“ writes through `answerDue` (journaled, the area's bar). The sheet opens from the hero's
  „שעה או מקום אחר“ / „לקחתי מוקדם“, the LATE and EVE pills, and a row tap (FR-MA31, the row's own target); the DUE
  pill stays one tap (FR-MA43). SC-MA3: another site = 3 taps (open, site, „סיום“). The supply line (FR-MA63…MA66):
  derived with `Supply.left`, shown when `Supply.showLine` (a weekly pen at ≤ 2), „נשארו 2 מנות בעט“ / „נשארה מנה אחת
  בעט“ / „העט נגמר“ (A-36: counts only; pills: „נשארו N כדורים“ / „החבילה נגמרה“), „קניתי עט“ / „קניתי חבילה“ → `boughtPack`
  (journaled; the bar says „נוספו 4 מנות · עכשיו 5“). Counting only — no link, no "order" (FR-MA66). Assumed #16, #17.
  Tests: MarkTimeTest (7), T731MarkSheetTest (9: DUE before/after the time, LATE, an early mark from BETWEEN, a pill, arms
  off + 60 dp + TalkBack, a row's sheet, the supply line + „קניתי עט“, when the line shows), T731MarkWritesTest (3
  FlowTests: a late mark keeps the due's time and the chosen site; an early mark answers the next open due and the
  schedule stays; „קניתי עט“ = left + a pen, journaled). Goldens: med_mark_{due,late,arms_off,pill} and
  med_area_supply × 4, new. :core 1252, :app 3211 (1 skipped, 0 failed).
- **T732 Charts** (FR-MA70…MA80, plan §6, A-13, A-16, SC-MA6): `:core` `MedChart` (test-first, red 8/9 → green 9/9;
  the A-13 steady-state case passed from the start, it checks the T725 model): the tab the card opens on (weight when
  there is no curve, when a dose is LATE or DUE — FR-MA73 — or with fewer than 2 marks with mg), the weight span (the
  start day or 28 days, whichever is longer), the level axis (0 to the next whole mg above the peak, even, 3 ticks;
  assumed #20), the 12:00 table, the hint rule; `ChartSeries.weightSpan` (the 30-day range's points for any span,
  shared code with `weight`). `KalilChart` gains `bands`, `marks`, `customFrom` (no range chips, no zoom) and `readout`
  (shown while no day is selected); the overlays live in `ChartOverlays.kt` (`DoseBandDecoration` under the layers at
  the medication container 45 % with „בזמן 2.5 מ״ג“ at the top start; `DoseTickDecoration` ▲ 6 dp on the base) with
  the shared `SelectListener`, `canvasX/Y` (moved, not changed); without them the plot is the 1.9.6 one —
  `verifyRoborazziDebug` over every screenshot test passes unchanged. `LevelChart` (Vico line every 3 h over 28 days,
  today on the right, axis right in „מ״ג“, 12 % fill, ▲ per counted mark, a ring on now, the 015 scrub with one tick a
  day; TalkBack „רמה משוערת לפי מודל, עכשיו … מיליגרם. הערכה, לא מדידה.“ + previous / next day + „פתח את הטבלה“).
  `MedChartCard`: chips when several medications (assumed #18), the tabs only when the level exists, the readouts
  (A-13: never beside a dose text), „מאז שהתחלת“ through `signedRun` (the minus on the left in Hebrew, never coloured),
  „צריך עוד כמה שקילות…“ under 2 trend days, one line per period ≥ 14 days, newest first; both „איך חישבתי“ sheets
  (A-13 accumulation, A-14 wording, A-30 „נספר מאז“, the label source; weight → About › „קו המגמה“), the table sheet,
  the one-time hint row (assumed #19, `DeviceLocalStore` flag, cleared with „מחק את נתוני הליווי“). The area reads his
  weigh-ins and trend (as Progress; never stored). A-36 fix: `medx_supply_1/_0` count only („נשארה מנה אחת בעט“,
  „העט נגמר“) — T731 had added a second half; med_area_supply ×4 goldens re-recorded for it.
  Tests: MedChartTest (9), T732MedChartTest (11: F94 G1, G2/G3, B1 ×2, E1, FR-MA73, FR-MA11 hidden, How sheet,
  TalkBack table/steps, chips, a gain with a plus), T732NeverAdviceTest (3: SC-MA6 grep — only MedCharts / MedChartCard
  / LevelChart read `DoseLevel`, no line/band/colour scale on the level, one accent; band and ▲ mapping; a band keeps
  the line's colour). Goldens med_chart_{level,weight}, med_how_level, med_level_hint ×3, med_chart_weight_only, new.
  Changed on purpose: T730bMedAreaWritesTest / T731MarkWritesTest build the view model with its two new inputs (the
  weight repository and the device flags); no assertion changed. `CopyLintTest` F47_U1 (FR-RX71, 1.8 "no mg in any
  string"): D-120 amends D-80, so the four 016 level keys (`medx_need_mg`, `medx_unit_mg`, `medx_mg_value`,
  `medx_how_level_in`) may name mg; every other string keeps the rule, and the banned phrases still apply to all.
  The How sheet's whole numbers come from `:core` (`PkParams.peakHours`, `bioavailabilityPercent`, +1 MedChartTest
  case written after them) — no rounding in `ui` (BUG-102 RR3 stays as it is).
  Counts: :core 1262, :app 3230 (1 skipped, 0 failed: the full run had the two above red, both re-run green).
- **T733 Feel, hard day, knowledge; leaving Today and Water** (FR-MA81…MA93, MA01, A-2, A-7, SC-MA1): the area's
  „איך אתה מרגיש היום?“ row opens `MedFeelSheet` (KalilSheet): hunger 0–10 (stock slider, steps 9; unset = the thumb in
  the middle on one even grey track, „—“, TalkBack „לא נבחר“, „שמור“ saves nothing — assumed #25), one row a day
  (`hunger-<day>`, replaced, journaled: „נשמר: רעב 4“, the row then says „היום: רעב 4 · נשמר“), the week line
  (`MedHunger.weekLine`, 3 answers, whole numbers); „והגוף?“ ok / hard (never stored); „קשה לי היום“ reveals the help
  in order (40 ms apart, none with reduce motion): the 1.8 symptom chips (ids `se-<day>-<SYMPTOM>`, the 1.8 auto-open
  of the help kept — assumed #22), the fluids line, today's protein and water (only with a goal — assumed #23), the
  first-meal line, the protein chips, „מה עוזר להרבה אנשים“, „זה בדרך כלל עובר“ (GLP-1 only, A-15) and the full 1.8
  help card with both tiers (A-7) and „חייג 101“ (`ACTION_DIAL`, Hebrew only). The bar's help opens `MedHelpSheet`.
  `MedLearnSheet`: a pager of the seven §I cards by ingredient and form (A-15), opening on `LearnPick.pick` — the row's
  subtitle names that card. New: `MedFeelSource` (today's intake for the sheet, no writes), `MedFeelViewModel`,
  `MedCareLines.kt` (`ProteinGapChips`, `LowIntakeText` moved from `ui/today`, unchanged), the low-intake line under
  the area's hero (FR-MA90), the area's one-time „האזור התחדש“ line (A-2, device flag `medAreaNewSeen`; only for whoever
  saw the 1.8 intro — assumed #24). Removed (plan §4.4, A-2): Today's medication card, the hero's protein line and
  chips, the close-day low-intake header and bubble, the fluids line on Today's water card and in the Water area —
  `MedicationCard.kt`, `MedProtein.kt`, `LocalMedHero`, `LocalFluidsLine`, `MedCardViewModel`'s care part.
  `chosenMark` moved to `ui/med/SideEffects.kt` (internal, unchanged).
  Tests: T733TodayWithoutMedTest (6: SC-MA1 Today with the module on = off pixel for pixel and the same NextAction;
  Water with vomiting — no line, goal unchanged; a low finished day — nothing on Today or close-day, the area has it;
  a source grep over ui/today, food, progress, story, widget and the area screens; What's new has no medication line;
  F46_B1 on → off), T733FeelSheetTest (11), F48SideEffectTest and F49ProteinLowIntakeTest rewritten onto the area
  (the same cases, the same assertions on the data), goldens med_feel, med_feel_hard, med_learn, med_help (×3 each);
  med_area_* re-recorded (the learn row's subtitle is now the card's title). `TodayRig.watchFeel()`: a collector on the
  main looper so a test can read `feelVm.ui.value` without the area on screen (`runBlocking` there deadlocks
  `stateIn` — seen once as a hung run, fixed before the gate).
  Changed on purpose (the card is gone from Today, FR-MA01): deleted F47DoseCardTest and D1104MedAreaCardTest
  (replaced by T730b/T731 area tests — DUE pill, site sheet, late mark, skip — T723 AlreadyMarked and
  T733TodayWithoutMedTest), goldens med_card_* ×8 and today_med_* ×8 (replaced by med_area_* and med_feel_*);
  MedScreenshotTest without `med_card`; TodayStatesScreenshotTest without `today_med`; T666RingClusterTest without
  "FR-V20 the medication protein line…" (→ T733FeelSheetTest / F49 first-meal and chips); T672TodayTest without the
  `medCard` slot; T645BubblePlacementTest without rows 10/11 (Today with the card) and F77_E2 now on the area's
  low-intake line; the WaterAreaRoute calls in T610/T414/TodayT419/TodayRound3 drop `medVm`; T730bMedAreaTest names
  its arguments (a new `feel` parameter).
  Gate fixes: lint's NewApi caught `LocalDate.EPOCH` (API 34, min 29) in two UI defaults — a crash on older phones —
  now `NO_DAY`; the feel data asks `ModuleGate.visible` for each line it took over from Today (PROTEIN_FIRST,
  PROTEIN_CHIPS, LOW_INTAKE_LINE, FLUIDS_LINE; D9-01's "every entry asks the gate" rule); „כל 3–4 שעות“ isolated
  (BUG-127's bidi rule). `ScreenMapLedgerTest` row T44 (014's Today card → the area) changed on purpose: 016 FR-MA01
  supersedes it, so it now names T733TodayWithoutMedTest (SC-MA1) and T730aMedTileTest (the tile opens the area in one
  tap) instead of the deleted D1104MedAreaCardTest.
  Counts: :core 1262, :app 3232 (1 skipped; the full run had the three gate fixes above red, each re-run green).

### T734a Tools + History, Sites, Symptoms, Hunger (FR-MA94, MA95, G-20) — 2026-12-10
- `:core` test-first: `T734MedToolsTest` (5) red as a compile failure (no `MedHistory`), then green — `MedHistory.weeks`
  (Sun–Sat weeks newest first, lines newest first; TAKEN shows when he took it, the rest their due time; extras by
  their logical day; schedule changes in the week they start, G-20) and `SymptomDays.of` (the last 28 days, one day a
  line, the chips' order). The new row type is `SymptomEntry` (1.8's `VisitSummary.SymptomRow` keeps its name).
- Repository: `setSitesOff` (journaled; all-off or no change refused) and `removeSymptom` (tombstone, journaled, undo).
- `MedToolsDest` („כלים“) on top of the area (A-1: the area's change bar shows Tools' writes); the area's „כלים“ row
  and the TOOLS_TASKS / TOOLS_SUMMARY notification targets open it (Back → the area → More). Eight rows in the spec's
  order, each one TalkBack sentence; History (by week, edit a line: „נלקח“ → the mark sheet, „לא נלקח“; FR-MA95 one
  row per due, the schedule never moves), Sites (next in the rotation, the last 8 with their days, one switch row per
  site in the area's berry, the last one on stays on), Symptoms (a day opens its editor: strength, „הסר“, add for that
  day; today goes through the 1.8 write so the help card still opens), Hunger (weekly averages). Rows 5–8 open the 1.9.6
  place until T734b.
- Tests: T734aMedToolsTest (10), F92 "a task reminder - Tools over the area, back to the area, back to More",
  goldens med_tools, med_tools_history, med_tools_sites, med_tools_symptoms, med_tools_hunger (×3 each, reviewed).
- Fixed while testing: a site row was not itself a switch (only the small Switch was) → the whole 48 dp row is one
  `toggleable` switch; two test expectations were wrong — the fixture now marks 15.10 taken at its due time (the
  default stamps "now"), and a mark's bar sentence names its time and day, not the medication (copy §C).
- Noted for T735: „בחילה (קל)“ — the 1.8 strength words do not agree with the symptom's gender. In tests the bar's time
  reads the JVM's zone, not the rig's (the phone's zone is both, so no product change).
- No tests changed on purpose. Assumptions #26–#28 (Tools' own lines, hunger as a list, past-day symptoms editable).
- Flaky harness root-caused (the full run): T730bMedAreaWritesTest's `reset()` cancelled only its collector, while
  the view model's `stateIn(WhileSubscribed)` kept the Room upstream alive on viewModelScope — an emission could then
  dispatch to Main during `resetMain()` ("Dispatchers.Main is used concurrently with setting it", 2 of 3248). The
  view models' scopes are now cancelled and joined first; the same latent race fixed in T731MarkWritesTest and
  T730aMedTileTest. No assertion changed.
- Counts: :core 1267, :app 3248 (1 skipped; the 2 harness failures above, re-run green after the fix).

### T734b Tasks, Summary, My medications, Reminders (FR-MA94 rows 5–8, MA96, MA97, A-6, A-21) — 2026-12-10
- Tools' rows 5–8 are its own pages now (the 1.9.6 place no longer opens from Tools): „משימות רפואיות“ (the 1.8
  section; a tap opens the task filled in — „שמור“ keeps the same row, „מחק“ is a journaled tombstone, gaps G-13),
  „סיכום לביקור אצל הרופא“ (the 1.8 summary, unchanged; a TOOLS_SUMMARY target, the row, and a „הכן סיכום“ request
  while Tools is open all land there, FR-MA96/A-11), „התרופות שלי“ (edit → the form, ↑ ↓ order, „ספירת מנות“ start /
  correct / stop, „סיום טיפול“ asks once — FR-MA97 — then „הסתיימו“), „תזכורות“ (dose reminder and, weekly, the
  evening notice with its time; „שנה“ opens the form; the follow-up rule; the area's notifications-off line).
- Repository (all journaled): `setReminders`, `moveMedication` (renumbers so equal old sort orders still swap),
  `deleteTask` (tombstone). A-6's revert rules were already in T723 (`reactivatedSlots`, `MedRevertGuard`).
- The add / edit form is a slot: the 1.9.6 form and its save with the first-dose question until T734c.
- Tests: T734bMedToolsPagesTest (9: tasks add/edit/delete + undo; summary from the row, a target and a request while
  open; end asks once, Ended, undo; order + undo, the top cannot move up; the dose count typed one character at a time,
  letters dropped, stop counting; reminders switches, the follow-up line, „שנה“ → the form and back to Reminders; a
  daily pill has no evening notice, no set time says so; the repository writes nothing at either end / unchanged /
  for a missing task), goldens med_tools_meds and med_tools_reminders (×3, reviewed: berry switches and text actions).
- Changed on purpose: T734aMedToolsTest's rows check — „משימות רפואיות“ opens the tasks page, not the 1.9.6 stand-in
  label (replaced by T734bMedToolsPagesTest); F92 G3 — a task reminder lands on the tasks page (then Back → the list →
  the area → More, the same walk out); `TodayRig.MedTools` takes summary / form stand-ins and a target instead of
  `legacyPlace`.
- Assumptions #29–#31.
- Counts: :core 1267, :app 3259 (1 skipped), 0 failed; ktlint, detekt, lint and the Roborazzi verify of MedTools/MedArea green.

### T734c The form (FR-MA100…MA106, A-5, A-17, A-29) — 2026-12-10
- `:core` `MedFormRules` test-first (T734cMedFormRulesTest 5): red 4/5 on a stub (the 80 % counter, the mg number with
  a dot or a comma > 0 and < 1,000, the typing shape, the name → ingredient for the listed names only, ׳ and ' alike),
  then green 5/5.
- `MedFormPage` + `MedFormViewModel` + `MedFormRoute` / `MedFormDialogs` (ui/med/area): a new medication = 3 steps
  („שלב 1 מתוך 3“ what · when · dose and instructions, „המשך“ / „חזרה“, Back steps back); the edit = one page. FR-MA101
  defaults (injection, weekly, today's weekday, 09:00, dose reminder on, evening on at 20:00). The ingredient is
  prefilled from the name until he picks one (FR-MA102). The mg field only for an injection with a listed ingredient,
  digits and one separator (FR-MA104). Limits (name 60, dose 40, instructions 1,000) show a counter from 80 % and stop
  at the limit with „הגעת למקסימום“ in the error colour; nothing is cut in the UI (`LimitedField`; the supply digits
  too) and `guardHits` stays 0 (FR-MA103). Supply folded in step 3 (FR-MA63). The A-5 line before saving
  („המנה של השבוע כבר סומנה. היום החדש מתחיל מ…“) from `MedicationRepository.planStartPreview` (read only; the same
  `ScheduleTimeline.startOf` the save uses). After the save: the 1.8 first-dose question for a new one (FR-L42) and the
  FR-MA105 backfill question after the first mg (`backfillMg`, one journaled change, undo in the bar). A-17 / A-29 /
  FR-MA106 were already in the repository (T723); the form only passes the values.
- The dialogs are hosted by the destination (they outlive the page): Tools' `form` slot + `formDialogs`, the area's
  FORM mode; one view model per destination (`MED_FORM_VM_KEY`). FR-MA04: „הבנתי“ on the intro opens the form when
  there is no medication yet. Sites left the form (Tools › Sites, screen-map row 22). P17: berry chips, buttons,
  „שינוי תאריך“ and the evening time; the leaflet label without „לא חובה“ (copy §L).
- Bug found while testing: the edit prefilled the mg through `isolate()` (invisible marks in the field would not
  parse) — fixed (`mgPlain` for the field, `mgText` in sentences) and covered by the FR-MA105 „No“ test's reopen.
- Tests: T734cMedFormTest (8: the 3 steps with the defaults and the first-dose question; his ingredient pick wins,
  mg only for a listed injection, letters / a second separator not taken, 0 and 1,000 not saved; limits typed one
  character at a time (name 60, dose 40, instructions 1,000) and guardHits unchanged; the edit on one page keeps the
  id; FR-MA105 yes + Undo; „No“ and no second question; the A-5 line (Friday no, Sunday „15.11“, back no); the dose
  count folded, a new pen full), goldens med_form_new and med_form_edit (×3, reviewed).
- Changed on purpose: CopyLintTest F47_U1's D-120 mg keys gain `medx_dose_mg` (copy §K, FR-MA104's own field; the
  backfill question takes its amount through `medx_mg_value`, already allowed). copy.md §K en `medx_instructions`
  „…if you forget a dose“ (the en copy had „missed“, on the §L banned list; the Hebrew already says „כששוכחים“).
- Harness race fixed (full run only, 2 of 3269): an Undo clicked while the bar still showed the previous change
  undid that one (T734bMedToolsPagesTest tasks; T734cMedFormTest FR-MA105). `undo(before)` now waits for the bar to
  show the write's own group; the same applied to the end and order undos. No assertion changed.
- The 1.9.6 `MedicationForm` stays for the 1.9.6 place until T734d.
- Assumptions #32–#35.
- Counts: :core 1272, :app 3269 (1 skipped), 0 failed; ktlint, detekt, lint green.

### T734d Removals (plan §4.4) — 2026-12-11
- Grep first: every 1.9.6 medication screen piece with no caller left after T730–T734c went; each deletion with the
  test that now covers it:
  - `MedicationScreen.kt`, `MedicationPlace.kt`, `MedicationViewModel.kt`, `MedCardViewModel.kt`, `MedicationForm.kt`
    (the 1.9.6 place and the 1.8 Today card) → the area (T730b/T731 tests), Tools (T734a/T734b), the form (T734c).
    What the rest of the app still uses moved to `ui/med/MedShared.kt` (the intro, the footer, the delete and
    first-dose dialogs, the schedule line, `StartDay`, `withScheme`); the dialogs take the berry roles (P17).
  - The Settings place (`SettingsPlace.MEDICATION`, its menu, about, ended list, delete): the hub row, the switch
    turned on and an old `SettingsSection.MEDICATION` link open the area (`onOpenMedication` → `MedDest`, FR-MA04);
    off and delete live in the area's ⋮ (FR-MA12). The switch stays in Settings › מתקדם.
  - `week4Offer` (FR-MA96, screen-map row 7): `F52Week4CardTest` now proves no offer card is drawn anywhere and the
    summary stays in Tools; `summaryOffers` stays in the data.
  - `ModuleEntry.TODAY_CARD` / `WALKING_IN_MODULE` (the walking bar left the module; it stays in Movement):
    `MedModelTest` asserts both are gone.
  - `:core` `MedCard` (+ `MedCardTest`, T584's card case): the night dose's state is `MedWeekTest` F91_E5 (A-24).
  - `SymptomDots`, `CareCardSheet`, `SideEffectSheet`, `symptomSaved` and `:core` `SideEffects.recent` (+
    `SymptomDotsTest`): the dated table is Tools › Symptoms (T734aMedToolsTest, screen-map row 17); the help card is
    `MedHelpSheet` (T733FeelSheetTest).
  - Goldens `med_form_*` (1.8 form), `med_screen_*`, `med_reminders_off_*` → `med_form_new` / `med_form_edit`, the
    area goldens (T730b, the notifications-off row FR-MA11).
- New in the area (the 1.9.6 place's last jobs): an as-needed row's „רשום מנה“ and ⋮ › „מנה נוספת“ open the mark
  sheet for a dose with no due (`extraSheet` / `logExtra`; title „מנה נוספת“ + „רק אם הרופא הורה כך“ for a scheduled
  one; journaled, Undo in the bar; never answers a due, FR-MA46). ⋮ › „כבה את הליווי“ keeps the 1.8 Undo (P9) in
  the area; delete closes the area once the data is gone (`ModuleState.deleteAll(deleted)`), not after the alarms.
- Nothing lost (SC-MA2): a 1.8 dose note stays readable at the end of its History line (`DoseMark.note`); editing it
  is question #36.
- Tests changed on purpose (each with its replacement):
  - `F47MedicationScreenTest` (deleted): D9-07 → T734aMedToolsTest FR-MA95 (time) + „SC-MA2 D9-07 a 1_8 dose note
    stays readable“; F46_G1 / T567 → T734cMedFormTest FR-MA100 (3 steps, „Fill in a name…“); F47_M3 / F47_E3 / F47_M1
    → T734cMedFormTest (same ids: dose-text timeline + Undo, a sixth refused, the quiet-hours line); F48_G1 →
    F48SideEffectTest F48_G1 + T734a symptoms; F48_G3 → T733FeelSheetTest FR-MA88; F47_U1 → T734dExtraDoseTest
    F47_U1.
  - `F46ModuleSwitchTest`: G1 now lands in the area's intro, then the form; R3 opens the area from the hub row and
    turns off from its ⋮ with Undo; a new R3 case for the old link; B2 deletes from the area's ⋮ and leaves it.
  - `F52Week4CardTest`: three 1.8 card cases → two FR-MA96 checks (above).
  - `F48SideEffectTest` F48_U1: the dot-row half removed with `SymptomDots` (the chip half stays).
  - `MedScreenshotTest`: the 1.8 form / screen / reminders-off shots removed; the intro shot keeps only the intro.
  - `T645BubblePlacementTest` row 18/30/31: the deleted screens leave the composition; the intro stays (no bubble).
  - `MedModelTest`, `F49ProteinLowIntakeTest`: the two removed `ModuleEntry` values.
  - The 1.8 flow tests that opened the Settings place now open the 016 home of the same job, same checks:
    `F51MedTasksTest` → Tools › tasks (the 1.8 „Saved …“ / „next on“ snackbars → the save is one journaled change,
    Undo = a revert of that group, FR-MA14); `F52VisitSummaryTest` → Tools › summary row (still tap 1) and a
    pending request; `F56MedChannelTest` → the area's notifications-off row (FR-MA11); `F46FirstTimeTest` → the
    switch opens the area's intro, „הבנתי“ then the form (FR-MA04); `F53FirstDoseTest` → the empty area's „הוסף
    תרופה“, the 3-step form, the first-dose question (G1, B1, and A-11 for a Thursday med added Saturday; the 1.8
    „רשום מנה שלקחתי“ button is gone, screen-map row 20) and an as-needed row's „רשום מנה“ (E2, now by default).
  - `:core` `FirstDose.latest` (the 1.8 „רשום מנה שלקחתי“ button's only reader) removed with its T585 case.
  - Full-run harness races fixed, no assertion changed: F48SideEffectTest F48_R1 and T734b row 5 wait for the bar's
    own group / the row's text before clicking.
  - Golden `med_intro` (only the intro now) and `med_summary` (no week-4 line) re-recorded, reviewed.
- New: `T734dExtraDoseTest` (as-needed „רשום מנה“ + Undo; ⋮ extra with the doctor line, the due stays open; an ended
  one has no sheet; F47_U1 TalkBack names).
- Assumptions #36–#37.
- Unused strings (lint UnusedResources, none referenced by a test): 81 1.8 `med_*` keys and two bare `medx_*`
  formats, he + en. `CopyLintTest` D9-06 now checks the names on `medx_pp_feel` / `medx_feel_title` (the 1.8
  `med_feel` / `med_feel_title` left with the screen; same words).
- Lint caught `LocalDate.ofInstant` (API 34; min 29) in the new `extraSheet` — fixed before it shipped.
- Gate (before the string cleanup): :core 1260, :app 3265 (1 skipped), 0 failed; ktlint, detekt green; lint green
  after the cleanup.
- For T736's design review: the visit summary page (Tools › summary, the 1.8 `VisitSummaryScreen`) still draws its
  chips and the PDF button in the default mint, not the area's berry roles (P17).

### T735 Copy and nothing lost (2026-12-11)
- copy.md against strings.xml, he + en (182 rows): every key exists except two on purpose — `medx_undo` is the app's
  one `action_undo` („בטל“) and `medx_hero_a11y_between` is said in parts (the ring's day + the hero's lines, T730a).
  Words that differ from copy.md follow the Amendments/spec that came later: `medx_instr_none` (A-14 "if a dose was
  not taken"), `medx_early_line` (spec FR-MA „בקליל היום הקבוע עדיין“), `medx_supply_1/_0` (A-36: the count only).
- New `MedCopyTest` (6): copy §L banned words over every medication string (`med_*`, `medx_*`, `change_med_*`,
  `area_med`, `sum_h_medications`), he + en, plus „שכחת“ (copy.md's voice rule); „לא חובה“ allowed; the help card
  (`med_help_*` / `medx_help_*`) is the one exception; a self-check that the scan catches a word; A-14 wording;
  every copy.md key in both languages; the feminine symptom set. Result: no banned word anywhere (red first: the
  scan's self-check).
- Hebrew agreement: a feminine symptom name takes a feminine severity word („בחילה (קלה)“, „כאב ראש (קל)“) — in
  the Tools symptom lines, the day editor's chips and the feel sheet's chips/buttons. `bools.xml` `med_sym_f_*`
  (values: all false; values-iw: בחילה, עצירות, הקאה, צרבת, עייפות, נפיחות, סחרחורת) + `med_sev_f_*`; English
  unchanged. The visit summary keeps „הכי חזק: …“ (the level, not the symptom; goldens unchanged).
  New `T735SymptomWordsTest` (he + en). Goldens `med_tools_symptoms_light_he_{100,200}pct` re-recorded, reviewed.
- Nothing lost (SC-MA2): `screen-map.md` Test column filled for all 40 rows; rows 30–32 also on the phone week
  (SC-MA9). New `T735MenuEntriesTest` (5): ⋮ add → an empty form (row 12), ⋮ edit → the form with his medication
  (row 9), ⋮ about → the intro and back (row 25), ⋮ help → the help sheet (row 26), and a scan that the area never
  draws `WalkingBar` (row 23, G-18).
- Changed on purpose: `T734aMedToolsTest` symptoms — a full-run race (Undo clicked the strength change's bar): it now
  waits for the removal's own journal group before Undo; no assertion changed.

- Gate (run with the first T736 edits in the tree): ktlint (one multiline condition in `MedCopyTest`, fixed), detekt,
  :core 1260, :app 3278 (1 skipped), lint, assembleDebug, `:benchmark` compile green. The one failure was
  `ScreenMapLedgerTest` citing a test T736 renamed (not in this commit; fixed with T736).

### T736 QA gate, reviews and release 1.9.7 (2026-12-11)
- **Reviews** (`docs/reviews/2026-12-11_016-reviews.md`): fresh R-1…R-7 all fixed (R-1 High: `LocalDate.ofInstant`
  is API 34 → a crash on 29–33; new `:core` `AndroidApiGuardTest`); EGM drift D16-01…D16-05 fixed in code,
  D16-06…08 docs; ponytail PT-02/03/04/06/09/10 fixed, PT-01/05/07/08/11/12 kept (#43); design/a11y DS-1…6, DS-10,
  DS-16 fixed, DS-9 docs, DS-7/8/11/12/13/14/15 kept (#41, #42).
- **Red → green** (each fix undone, the test red, restored): R-7 `SummaryOfTest`; R-2 `T736ToolsCasesTest` F96_G3
  (after a taken dose the bar's added count was wrong; now "Added 4 doses · now 5"); R-4 `F92NotificationsTest` at 22:10 (22:45 sits
  in quiet hours and stayed green without the fix, so the case moved to 22:10).
- **QA F91–F97 in seven shapes** + F46–F56 re-run: `qa_coverage.py` FLOWS has 016; coverage 1227/1228 (the one
  missing case is F90 E1, the 1.9.6 Macrobenchmark on the phone, #9 of 1.9.6). New: `MedAreaCasesTest` (F91 B1/I1/R1,
  F94 I1/R1), `F91RingTest` (ring centre inside the stroke at 100/200 %, en/he; an empty ring has no accent pixels),
  `F93MarkSheetCasesTest` (G1/B1/M1/E1/I1 + the D16-01 early note), `T736ToolsCasesTest` (F92_B1, F96_G2/G3/B1/I1,
  R-2, R-6, D16-04), `MedScreenMapLedgerTest` (F97_R1: all 40 screen-map rows cite a test that exists, or manual),
  and cases added to F92Notifications (F47_B1, F47_I2, R-4, R-5, F96_E1/E2, D16-05), F48 (M1, F95_R1), F49 (F95_G2),
  T733Feel (F95_B1), T730a (F97_E2), Charts screenshot F94_E2 (the weight chart without bands = its 1.9.6 golden).
- **Macrobenchmark** `MedAreaOpen` (compiles; runs on the phone, `ops/manual-tests.md` "QA pass 1.9.7").
- **Tests changed on purpose — renames only, assertions unchanged** (a QA id added, or shortened to 120 columns):
  F46ModuleState G1, F46Privacy ×2, F92 A-11, T723 ×4, F48_M2, T730a FR-MA02, T733TodayWithoutMed ×2 (+
  `ScreenMapLedgerTest` row), T731 ×3, T732 weight by dose, T733Feel ×4, T734c FR-MA105, T734d FR-MA12,
  T726 MedHunger + LearnPick. `T735MenuEntriesTest` row 25 renamed and now also asserts the About footer (D16-03).
  `MedCopyTest` lists one word per line (ktlint), the same words. `MedToolsScreenshotTest.list()` is taller (DS-16).
- **Goldens** re-recorded, reviewed as montages: 48, all `med_*` (area daily/late, care, chart weight, feel hard,
  form edit/new, help, level hint, summary, tasks, tools, tools reminders). No other golden changed.
- **Gate:** ktlint, detekt, `:core` 1261, `:app` 3320 (1 skipped), verifyRoborazzi, lint, assembleDebug, `:benchmark`
  compile green. One full-run failure: `BUG191WalkRotationAppTest` timed out waiting 10 s for the walk's first step
  under full-run load; it passes alone and 3 × `--rerun` (not changed; same class was green in the T735 full run).
- Docs: design-system §T as built, risks R87–R90 as built, roadmap, `ops/manual-tests.md` "QA pass 1.9.7" (SC-MA9),
  questions #38–#43; no schema change since T721 (schema 7, `FROZEN_V7_SHA256`, backup format 5).

### Release 1.9.7 (local beta, 2026-12-11)
- Fresh gate on `016-medication-area` 13b6903 (`clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest
  --rerun-tasks`): ktlint, detekt, lint, `:core` 1261 green; `:app:testDebugUnitTest` hit the 30-min task timeout
  with lint running beside it (no test failed, no results written) → re-run on its own by `:app:verifyRoborazziDebug`:
  `:app` 3320, 0 failed, 1 skipped, Roborazzi verified; assembleDebug, `:benchmark` compile, `buildSrc` tests green.
- Beta: `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=121 :app:assembleRelease` → `app.kalil.beta` 1.9.7-beta.121 (10907121),
  fixed key 3F:24:7B…, `release_smoke.py` OK, 21.5 MB, sha256 ae744570…3320c52d. Sent as a chat file; not published
  (D-92). Next run number 122. The public 1.9.7 only through Actions › release, by the owner, after the SC-MA9 week.

## v1.9.8 (016 T737 — the owner's phone check of 1.9.7)

### T737 The site is always his (A-38, BUG-207…BUG-210) — 2026-12-11
- Owner's report (screenshot of 1.9.7-beta.121): he marked belly right, the area shows „האחרונה: … בטן שמאל“; no
  visible way to fix it or to see the doses over time; the bar read „הוסר שוב:“ with nothing after it.
- Causes found: (1) `MedToolsUi.sheetFor` opened a History correction like a new mark — the due time and the
  rotation's next site preselected — so „סיום“ rewrote both (BUG-207, data); (2) FR-MA43's one-tap pill and the
  notification's „נלקח“ saved the suggested site without showing it (BUG-208); (3) History only via ⋮ › כלים, and a
  taken dose's button said „נלקח“ (BUG-209); (4) the undo sentence of a dose had no subject (D-80) (BUG-210).
- Fixes: `MarkSheetUi.keepAt`/`keepSite` (a correction opens on its own time and site, no „מוצע“); an injection's pill
  and row circle open the mark sheet with the suggested site selected (pills keep one tap); the notification's button
  „נלקח · <site>“; the hero's site chip (48 dp now) opens `MedToolsDest("HISTORY")`; „שנה שעה או מקום“ / „שנה שעה“;
  „הסימון בוטל“ (`removedAgain`). Spec A-38 amends FR-MA43 / SC-MA3 (2 taps for an injection; another site stays 3).
- Red → green: `T737SiteFixesTest` (6) with each fix's behaviour switched off: 4 red (BUG-207 ×2, BUG-208, BUG-210);
  the pill test and the chip test stay green either way (no-regression / wiring); all 6 green with the fixes.
- Changed on purpose: F47DoseReminderTest G1/R1 and B2, F92NotificationsTest G2 and M1 — an injection's action is now
  "Taken · Abdomen right" (was "Taken"); nothing else in those tests changed. Goldens: 16 `med_area_*` (the site chip
  40 → 48 dp, reviewed side by side; nothing else moved).
- Gate: ktlint, detekt (one complexity finding fixed by extracting `removedAgain`), `:core` 1261, `:app` 3326 (1 skipped),
  verifyRoborazzi, lint, assembleDebug, `:benchmark` compile — green. No schema/backup change (schema 7, format 5).
- Questions #44, #45 (assumed (a), the safer option, to confirm).
- Beta: `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=122 :app:assembleRelease` → `app.kalil.beta` 1.9.8-beta.122 (10908122),
  fixed key 3F:24:7B…, `release_smoke.py` OK, 21.5 MB, sha256 ad19d9fc…f768def0. A chat file; not published (D-92).
  Next run number 123.

### T738 One dose, one entry (A-39, BUG-211, BUG-212) — 2026-12-11
- Owner's report (History screenshot of 1.9.8-beta.122): Thursday 10.12 shows „10:00 • בטן שמאל • נלקח“ and „12:57 •
  בטן שמאל • נוספת“ — "why twice". Cause: two writes, not a copy — the week's dose answered at 10:00 and an unscheduled
  extra log („רשום מנה נוספת“, a UUID row → „נוספת“) at 12:57, both on Thursday (still 1.9.6 then). Gaps: History could
  only re-time an extra entry, never delete it (BUG-211); nothing said this week's dose was already recorded (BUG-212);
  a dose deleted or restored would have said „הוסר:“ / „הוחזר:“ with no name (D-80).
- Fixes: `MedicationRepository.removeExtraDose` (tombstone through `ChangeWriter`; refuses a scheduled id —
  `DoseIds.dueDate` must be null); History's edit sheet „מחק את הרישום“ for a „נוספת“ line only; the bar says „הרישום
  נמחק“, Undo „הרישום הוחזר“ (`ChangeSentence.restored`; a blank subject says „בוצע שינוי“); `MarkSheetUi.weekTakenAt`
  — the extra sheet of a weekly medication with a TAKEN mark in the last 6 days says „המנה של השבוע כבר נרשמה: <day>
  <time>“ (the fact only, the log stays his).
- Red → green: `T738ExtraEntryTest` (3) with the fixes off: 2 red (BUG-211 delete + bar, BUG-212); the scheduled-dose
  guard test stays green either way (a no-regression guard on the repository); all 3 green with the fixes.
- Gate: ktlint, detekt, `:core` 1261, `:app` 3329 (1 skipped), verifyRoborazzi (no golden changed), lint,
  assembleDebug, `:benchmark` compile — green. Two full runs each had one load timeout in a different test
  (T738 BUG-211 guard under an OOM kill; F46_R3 the next run); each passes 3/3 alone; no test changed.
  No schema/backup change (schema 7, format 5).
- Beta: `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=123 :app:assembleRelease` → `app.kalil.beta` 1.9.8-beta.123 (10908123),
  fixed key 3F:24:7B…, `release_smoke.py` OK, 21.5 MB, sha256 3c3cafed…8ca2ef1b. A chat file; not published (D-92).
  Next run number 124.

### T739 Icons in the main bar (A-40, amends 014 FR-V10) — 2026-12-11
- Owner (screenshot of the 1.9.8 bar, text only): „מה עם הסרגל הראשי — היה לך גרסה עם אייקונים כזה יפה“ (the 1.9.3
  bar had icon + name). `KalilScaffold.NavItem`: below font scale 1.5 every tab is a column — icon (24 dp, with the
  Claude dot on „עוד“) above its name (`labelMedium`, bold when selected); the ≥ 1.5 layout is unchanged.
  Progress: `BarChart` instead of the auto-mirrored `ShowChart` (in Hebrew the mirrored line read as falling; charts
  keep today on the right, R-02).
- Goldens re-recorded on purpose (20): `change_bar_docked_*` (8), `home_walk_1_*` (8), `home_walk_3_light_*` (4) —
  100 % and 200 % (the 200 % bar shows the new Progress icon); reviewed side by side — only the bar changed. The T739
  commit body lists 9 of them by mistake; this is the full list. No test changed.
- Gate: ktlint, detekt, `:app` 3329 (1 skipped, 0 failed), verifyRoborazzi, lint, assembleDebug, `:benchmark`
  compile — green; `:core` untouched (1261). No schema/backup change.
- Beta: `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=124 :app:assembleRelease` → `app.kalil.beta` 1.9.8-beta.124 (10908124),
  fixed key 3F:24:7B…, `release_smoke.py` OK, 21.5 MB, sha256 f042c61f…8b818805. A chat file; not published (D-92).
  Next run number 125.

## v1.10.0 — the first stable public release (2026-12-11)
- Owner: "update all the docs, delete what is no longer relevant, and release 1.10.0 as the latest stable version;
  update the README and the public docs for other developers". Code = 1.9.8 (T720–T739); `version.properties` 1.10.0.
- Two read-only audits (public claims vs code; developer docs vs build) found ~50 stale statements; all fixed:
  README (features since 1.9.0, the medication area, charts, status, 6 new screenshots from the goldens), PRIVACY
  (scanner, Health Connect distance/background, what backups leave out, crash report path and contents), SECURITY,
  CONTRIBUTING (JDK 21, SDK 37.1, project map, releases), install guide (current menu names), bug template, food-bank
  README, `docs/stack.md` (no Gemini/`AiProvider`, workflows, packages), `docs/roadmap.md` (rewritten),
  `docs/risks.md`, `docs/qa-strategy.md`, `docs/decisions.md` (header; D-08/D-49 superseded), constitution 1.3.2
  (PATCH wording: D-52/D-64/D-92, `kalil-qa`), `ops/local-release.md`, `ci.yml` header, the maintenance prompt.
- New indexes: `specs/README.md`, `ops/README.md`. CLAUDE.md "Current state" → the current state + a history table.
- Removed (finished one-off files, in git history): 19 builder prompts and handoffs in `ops/`, `ops/acceptance-1.9.4.md`,
  `ops/morning-report.md`, `ops/qa/release-chain.json`. Kept as evidence: reviews, QA reports, fix plans, build log.
- Kept the in-app What's new as 1.9.6–1.9.8 did (question #23 (a)); asked again (#46).
- Gate (fresh, `clean --rerun-tasks`): ktlint, detekt, `:core` 1261, `:app` 3329 (1 skipped, 0 failed), Roborazzi,
  lint, assembleDebug, `:benchmark` compile, buildSrc tests; `qa_coverage` 1227/1228 (F90 E1 = the phone). QA report
  `ops/qa/report-v1.10.0.md`.
- Beta: `KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=125 :app:assembleRelease` → 1.10.0-beta.125 (11000125), fixed key,
  smoke OK, 21.5 MB, sha256 0f47dfe2…a47da1f3. A chat file. Next run number 126. Public release: the owner's
  Actions › release (D-92).

