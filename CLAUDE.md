# CLAUDE.md — Agent Instructions & Project Memory

## Project
Kalil: a local-first Android weight-loss app, built first for its owner. English by
default, full Hebrew (RTL) i18n.
Read `.specify/memory/constitution.md` before any change — it overrides everything else.

## Required reading for any code change
- `docs/product-brief.md` — who the owner is and what Kalil must solve
- `docs/decisions.md` — settled decisions D-01…D-127 (don't re-litigate)
- `docs/roadmap.md` — what is shipped and what comes next; `specs/README.md` — the index of every feature folder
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
- `specs/016-medication-area/` — **P19 one weekly job on top; Kalil counts and reminds, the leaflet decides** (1.9.7, D-119…D-127): the medication area from zero — research report, owner-answers (rounds 1–6), spec FR-MA01…MA123, plan (schema 7, backup format 5), gaps, screen-map (nothing lost), ux-flows, copy, tasks T720–T739 (1.9.8 fixes: A-38 sites, A-39 one dose one entry, A-40 nav icons), qa-flows F91–F97, screens/ + prototype.html (approved), `docs/medication-method.md` (D-120 estimated level)
- `specs/005-polish-flow/` — polish + shorter Claude loop (1.4.2): research, gaps (with evidence), spec, tasks T470–T482, qa-flows F30–F33
- `ops/README.md` — what each ops file is (local gate and release, build log, manual tests, QA, questions)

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
- **1.10.0 (2026-12-11) — the first stable public release**: the code of 1.9.8 (016 T720–T739) with the docs
  refreshed and cleaned (one-off builder prompts removed; `specs/README.md`, `ops/README.md`; constitution 1.3.2
  wording). Schema 7 (`FROZEN_V7_SHA256` set), backup format 5, `ALGORITHM_VERSION` 1. Local beta 1.10.0-beta.125;
  **next run number 126**. Next: the owner presses **Actions › release › Run workflow** on `main` (D-92), which tags
  `v1.10.0` and publishes `kalil.apk` as Latest (until then `releases/latest` still points at the old `beta-1.1.0.8`).
- **Release path (D-92):** the public app `app.kalil` is signed only by `release.yml` from the owner's 4 secrets.
  `app.kalil.beta` (the fixed, non-secret debug key D-43 — never change or delete it) is only for the owner's old
  install and local betas sent as chat files; `dev-build`/`beta-build`/`ci` run only by hand and publish nothing. The
  local gate (`ops/local-release.md`, fresh `--rerun-tasks`) is the merge check; every commit subject ends `[skip ci]`.
- **Test-suite facts:** `:core` 1261 tests, `:app` 3329 (1 skipped) as of 1.9.8. A full `:app` run takes ~16–21 min
  in a cloud session; don't run lint in parallel with it (memory). Under memory pressure one Compose test can time
  out in a full run (a different one each time) — re-run it alone 3× before calling it a bug, and log it.
- **Open with the owner:** the in-app What's new still lists 1.9.5's notes (since 1.9.6 releases have not changed
  `whats_new_version`, per question #23 (a)); `ops/questions.md` holds the rest.

## History (details: `CHANGELOG.md`, `ops/build-log.md`, each spec's tasks)
| Date | Version | What |
|---|---|---|
| 2026-11-07…08 | 0.1–0.7.x | 001 MVP core, Phase 12 QA (seven shapes, D-48); constitution 1.0–1.2 |
| 2026-11-08 | 0.8–1.0.2 | 002 design refresh; 1.0 merged (PR #10); crash and keyboard hotfixes (lesson: type one character at a time in UI tests) |
| 2026-11-08…09 | 1.1–1.3 | 003 Easy Mode (D-47); local releases when Actions minutes ran out (D-50); 1.3.0 recognition in the owner's Claude app (D-52, Gemini removed) |
| 2026-11-09…12 | 1.4.0–1.4.4 | 004 stability (D-54) + logging power; 005 polish, photo handoff off by default (D-64), brand mark; reminder fixes |
| 2026-11-30…12-02 | 1.5.0–1.7.0 | 006 food bank (D-66/67), 007 one add (P11), 008 no empty day (P12, schema 4, backup 3) |
| 2026-12-03…04 | 1.8.0–1.8.1 | 009 medication module (P13, schema 5, backup 4); 010 launch readiness (D-91 safe targets, D-92 public signing, D-93 private crash reports) |
| 2026-12-05…06 | 1.9.0–1.9.2 | 011 calm home (P14, change journal, schema 6), 1.9.1 finish pass (69 bugs), 012 watch workouts and sleep (P15) |
| 2026-12-07…08 | 1.9.3–1.9.5 | 013 the Kalil bubble (P16), 014 pro redesign (P17, `KalilChart`), 1.9.5 acceptance fixes |
| 2026-12-09 | 1.9.6 | 015 data charts (P18): pace, goal date, compare, balance, zoom |
| 2026-12-11 | 1.9.7–1.9.8 | 016 medication area (P19, schema 7, backup 5); phone-check fixes T737–T739 |
| 2026-12-11 | 1.10.0 | First stable public release; docs cleanup |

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
