# Implementation Plan: Kalil MVP

**Branch**: `001-mvp-core` | **Date**: 2026-11-07 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/001-mvp-core/spec.md`

## Summary

A local-first native Android app (Kotlin + Compose) with a pure-Kotlin deterministic core
(targets, trend, adaptive TDEE, streaks, reminder rules), AI at the edges through a
swappable `AiProvider` (default: Gemini Flash free tier), four independent backup layers
so data survives any reinstall, an optional GitHub "data repo" that doubles as Claude's
long-term memory, and GitHub Actions producing signed APKs for every version.
Technology decisions and their alternatives are in [research.md](./research.md).

**Superseded by D-52 (1.3.0)**: there is no AI provider in the app. Food recognition runs in
the owner's Claude app (skill `skills/kalil-meal/`); Kalil imports the `kalil` block via
Share or clipboard and validates it in `:core` (`claude/ClaudeMealParser.kt`,
`food/NutritionValidator.kt`). See §3. **Releases are local since D-50** (§6).

## Technical Context

**Language/Version**: Kotlin 2.x, JDK 21 runtime with bytecode target 17 (D-25), Gradle (Kotlin DSL) with version catalog
**Primary Dependencies**: Jetpack Compose + Material 3, Navigation Compose, Hilt, Room,
WorkManager, DataStore, Tink (secret encryption), kotlinx.serialization, OkHttp,
ML Kit Barcode Scanning (bundled, on-device), Health Connect client, Vico (charts)
**Storage**: Room/SQLite on device (source of truth) + JSON snapshots in a user-chosen
folder (SAF) + Android Auto Backup + optional private GitHub data repo
**Testing**: JUnit 5 + Truth for `:core`; Room migration tests (MigrationTestHelper);
backup round-trip tests; Compose UI tests for critical flows. Migration and UI-flow tests
run under Robolectric in `src/test` (no emulator, D-25)
**Target Platform**: Android 10+ (minSdk 29), targetSdk = latest stable; primary device
OnePlus 10T (OxygenOS — battery-optimization exemption required for reliable reminders)
**Project Type**: Mobile app (single user, no backend)
**Performance Goals**: cold start < 1.5 s; Today screen renders < 300 ms from DB;
photo compression < 1 s
**Constraints**: offline-capable; $0/month; no own server; secrets never in backups or
git; English default + Hebrew (RTL) i18n
**Scale/Scope**: 1 user; ~10 screens; ~10 years of data (< 20 MB without photos)

## Constitution Check

| Principle | How this plan complies | Status |
|---|---|---|
| I. Data Is Sacred | 4 backup layers, restore-first onboarding, versioned backup contract, Room migrations with tests, one permanent signing key in CI | ✅ |
| II. Deterministic Core | All math in `:core` pure-Kotlin module with unit tests; AI only returns proposals parsed against a schema | ✅ |
| III. Local-First, $0 | Room is source of truth; Claude app on the owner's Max plan (D-52; was Gemini free tier), Open Food Facts, GitHub free; everything degrades gracefully | ✅ |
| IV. Health Safety | Floor + pace cap enforced inside `TargetCalculator`, not UI; kind copy guidelines in `docs/` | ✅ |
| V. Low Friction | Favorites/recents, notification actions, photo flow ≤ 20 s | ✅ |
| VI. Spec-Driven & Tested | This plan + tasks per story; tests-first for `:core` | ✅ |

Re-check after Phase 1 design: ✅ no violations.

## Project Structure

### Documentation (this feature)

```text
specs/001-mvp-core/
├── spec.md              # What & why
├── plan.md              # This file — how
├── research.md          # Tech decisions & alternatives
├── data-model.md        # Entities, tables, invariants
├── contracts/
│   ├── backup-format.md      # Versioned backup JSON contract
│   ├── ai-food-analysis.md   # AI request/response schema & validation
│   └── data-repo-layout.md   # GitHub data repo (Claude memory) layout
└── tasks.md             # Created by /speckit.tasks after clarifications
```

### Source Code (repository root)

```text
android/
├── settings.gradle.kts
├── gradle/libs.versions.toml
├── core/                         # Pure Kotlin/JVM — NO Android deps
│   └── src/
│       ├── main/kotlin/app/kalil/core/
│       │   ├── target/           # BMR, TargetCalculator, AdaptiveTdee
│       │   ├── trend/            # WeightTrend (EWMA + interpolation)
│       │   ├── habits/           # Streaks, adherence, meal-window logic, InsightStats.kt (pattern stats)
│       │   ├── claude/ food/     # ClaudeMealParser, NutritionValidator (D-52)
│       │   ├── reminders/        # Rules: should this reminder fire now?
│       │   └── logicalday/       # Day-start hour handling
│       └── test/kotlin/...       # Written first (Constitution VI)
└── app/
    └── src/
        ├── main/kotlin/app/kalil/
        │   ├── data/             # Room entities, DAOs, repositories, migrations
        │   ├── backup/           # Snapshot writer/reader, SAF, restore, merge
        │   ├── sync/             # GitHub data-repo sync
        │   ├── claude/           # Claude meal import (Share/clipboard); was ai/ + Gemini (removed by D-52)
        │   ├── food/             # Barcode (ML Kit + Open Food Facts), library
        │   ├── health/           # Health Connect (steps, weight)
        │   ├── notify/           # Alarms, notification actions, boot receiver
        │   ├── work/             # WorkManager workers
        │   └── ui/               # Compose screens, theme (RTL), navigation
        └── test/                 # Unit + Robolectric: migrations, backup round-trip, UI flows, QA F01…
.github/workflows/               # Not run since D-50 (Actions minutes ran out); see §6
├── ci.yml                       # push: lint + unit tests
├── dev-build.yml                # push to main: alpha pre-release "alpha-N" (D-43)
├── beta-build.yml               # version bump: beta "Latest" release (D-44)
└── release.yml                  # tag v*: signed release APK + GitHub Release
```

**Structure Decision**: Mobile-only variant (no `api/`). A separate `:core` JVM module
keeps every deterministic rule testable in milliseconds without an emulator.

## Key Designs

### 1. Data safety — four layers

| Layer | What | When | Survives uninstall? | Restore path |
|---|---|---|---|---|
| L1 Room DB | Source of truth | Always | ❌ | — |
| L2 Folder snapshots | `kalil-latest.json` + 14 dated daily snapshots in a folder the owner picks (e.g., `Documents/Kalil`) via Storage Access Framework | Debounced 15 min after changes + daily | ✅ | First-launch picker → select folder → restore |
| L3 Android Auto Backup | DB + settings to owner's Google Drive (system-managed, ≤ 25 MB) | System schedule (~daily, idle/charging/Wi-Fi) | ✅ | Automatic on reinstall |
| L4 GitHub data repo | Daily JSON files + full snapshot. Meal photos only for entries that have one, and only while "Share photos with Claude" is on (legacy since D-52, `contracts/data-repo-layout.md`) | Daily + after weekly summary | ✅ | First-launch "Restore from GitHub" |

- Restore precedence: owner chooses; default suggestion = newest `exportedAt` among
  available sources.
- Merge rule: by entity `id`; newer `updatedAt` wins; tombstones (`deletedAt`) win over
  older edits.
- Signing: one release keystore, created once, stored as GitHub Actions secrets
  (base64) and in the owner's password manager. **Losing it = no in-place updates**, so
  it is backed up in two places before v0.1.0.
- Debug builds use `applicationIdSuffix = ".dev"` so experiments never touch real data.

### 2. Deterministic core algorithms (`:core`)

- **Logical day**: an entry's day = local date of (timestamp − dayStartHour), default 04:00.
- **Initial BMR** (Mifflin-St Jeor, male): `10·kg + 6.25·cm − 5·age + 5`;
  TDEE₀ = BMR × activity factor (1.2 / 1.375 / 1.55 / 1.725).
- **Deficit**: `min(pace·7700/7, 0.01·weight·7700/7, 1000)` kcal/day;
  target = `max(TDEE − deficit, floor)`.
- **Weight trend**: linear interpolation over missing days, then EWMA with α = 0.1.
  Reject/confirm entries differing > 2 kg from previous trend value.
- **Adaptive TDEE (weekly, Sunday)**:
  - Window: last 21 days (min 14). A day is "complete" if marked complete or has ≥ 2
    meals and ≥ 60% of target logged.
  - Require ≥ 10 complete days in last 14; else no change + explanation.
  - observed = mean(intake on complete days) − (trend_end − trend_start)·7700 / days.
  - estimate = 0.7·previous + 0.3·observed (smoothing against noise).
  - New target change clamped to ±150 kcal vs. last week; floor and pace cap re-applied.
  - Each update stored in `TargetHistory` with a human-readable reason.
- **Maintenance mode**: target = estimate; alert when trend > goal + 1.5 kg for 7 days.
- **Streaks/adherence**: weekly workout adherence = done/planned; streak = consecutive
  weeks with adherence ≥ plan minimum.
- All above implemented test-first with fixture datasets.

### 3. AI layer

**Superseded by D-52 (1.3.0).** There is no `AiProvider`, no Gemini, no AI key, no rate
limiter and no pending-photo queue in the app (removed in T354; the key is wiped on first
start by `claude/RecognitionRetired.kt`). What holds now:
- Recognition: the owner sends a photo or text to his Claude app; skill
  `skills/kalil-meal/` replies with a `kalil` JSON block.
- Import: Share into Kalil (clipboard fallback) → `:core` `ClaudeMealParser` +
  `NutritionValidator` (same bounds as below: ≤ 2,500 kcal and ≤ 2,000 g per item, macros
  ± 25 %) → review screen → nothing saved until Confirm. Contract:
  [contracts/claude-meal-share.md](./contracts/claude-meal-share.md).
- Coach: no in-app chat; the Claude companion (§4) is the coach.

The original design, kept for history:

- `interface AiProvider { analyzeFood(photo|text, hints): FoodAnalysis; chat(context,
  messages): String; weeklyNarrative(stats): String }`
- Default `GeminiProvider` (free tier Flash model; model name in settings, not hardcoded).
  A `ClaudeProvider` can be added later with no feature changes.
- Strict JSON response schema ([contracts/ai-food-analysis.md](./contracts/ai-food-analysis.md)),
  validated: unknown fields ignored, missing fields → reject, per-item sanity bounds
  (e.g., ≤ 2,500 kcal per item, kcal ≈ 4P+4C+9F ± 25%).
- Prompts include the owner's library foods with corrected values (top 30 by use) as
  few-shot hints → AI improves for *his* food without fine-tuning.
- Client rate limiter (default 4/min, 60/day) + queue for pending photos (WorkManager,
  network-constrained, exponential backoff on 429).
- Context for coach = deterministic `CoachContext` built in code (≤ 2k tokens): profile,
  today, 14-day stats, target history, pattern stats, latest coach notes.
- API key stored encrypted (DataStore + Tink, Android Keystore), excluded from all backups.

### 4. Claude companion via GitHub data repo (Max subscription, $0 extra)

```text
 Phone (Kalil)                    kalil-data (private repo)              Claude (Max plan)
 ─────────────                    ─────────────────────────              ─────────────────
 Room DB ──push ≤10 min──────────▶ days/ state/ photos/ replies/ ──read──▶ hourly task
                                                                           07:00–23:00
 Feed + notifications ◀──pull 15m── outbox/ memory/ review/   ◀──write──  (review prompt
 (delivery rules in :core)                                                 from ops/)
```

- Separate private repo `tomerar/kalil-data`; fine-grained token scoped to it only
  (Contents read/write), entered once in settings, encrypted. Layout & message schema:
  [contracts/data-repo-layout.md](./contracts/data-repo-layout.md).
- Writes use the Git Data API (one commit per sync batch: tree + commit + ref update) to
  avoid one commit per file and to stay atomic.
- **Hourly review** = a Claude scheduled task on the owner's account, cron `0 7-23 * * *`
  (Asia/Bangkok), whose prompt says: attach `kalil-data`, read
  `ops/claude-review-prompt.md` from `tomerar/kalil`, follow it. The review logic is
  therefore versioned and improvable via PRs.
- Each run: diff since `review/last-run.json` → review new meals (photos), water pace,
  fasting state, workouts, weight trend → write 0..n messages + update `memory/*` →
  commit. No new data and nothing time-relevant → write only the run log.
- `:core` `MessageDeliveryPolicy` implements delivery rules (deliverAt, expiry, quiet
  hours, push budget, dedupe, bundling) — unit-tested.
- Proposed changes go through the same validator (`NutritionValidator`) as Claude meal
  imports before they can be accepted.
- Memory files are plain Markdown → human-readable, diffable, versioned by git. The app
  reads `memory/coach-notes.md` and `food-knowledge.md` (there is no in-app coach since
  D-52).
- Usage: ~17 runs/day count toward the Max plan's usage limits; runs are short (diff only).

### 5. Reminders

- Exact alarms (`setExactAndAllowWhileIdle`) for scheduled reminders; the receiver asks
  `:core` reminder rules whether to show (e.g., skip water if goal met, skip meal if
  logged). Fallback to inexact alarms if permission denied.
- `BOOT_COMPLETED` + `MY_PACKAGE_REPLACED` receivers reschedule everything.
- Notification actions (`+250 ml`) handled by a BroadcastReceiver writing directly to Room.

### 6. APK versions & CI (GitHub Actions, free minutes)

- `ci.yml` (PR): `./gradlew lint :core:test :app:testDebugUnitTest`.
- `dev-build.yml` (push to `main`): signed APK `0.x.y-dev.<run>` uploaded as a GitHub
  pre-release → owner can install the latest build from the phone at any time.
- `release.yml` (tag `v*`): signed release APK, changelog from commits, GitHub Release.
- `versionCode` = `base*1000 + n`, where `base` comes from `major.minor.patch`; dev
  `n = min(run, 998)`, release `n = 999`; a dev build after a tag counts as the next patch
  (D-24, `android/app/build.gradle.kts`). Updates always install in place.
- Channels: **alpha** (`app.kalil.dev`, every merge to main, fixed non-secret debug key,
  D-43), **beta** (`app.kalil.beta`, R8, each version bump, the "Latest" release, D-44),
  release (signed, later).
- **Local releases (D-50)**: since Actions minutes ran out (Nov 2026) the builder gates
  locally, merges via REST, builds the beta locally with the fixed key (run numbers 100+)
  and publishes it via REST; fallback = APK as a chat file. Steps:
  [`ops/local-release.md`](../../ops/local-release.md). The workflows above stay in the
  repo but are not run.

## Phases

- **Phase 0 — Research** ✅ [research.md](./research.md)
- **Phase 1 — Design** ✅ [data-model.md](./data-model.md), [contracts/](./contracts/)
- **Phase 2 — Tasks**: run `/speckit.tasks` after the 3 open clarifications in spec.md are
  answered. Tasks will be grouped by user story in release order (v0.1.0 first: project
  skeleton + CI + signing → `:core` logical day/targets → Room + backup L2/L3 → food
  logging → photo AI → restore-first onboarding).

## Complexity Tracking

| Item | Why needed | Simpler alternative rejected because |
|---|---|---|
| Separate `:core` module | Fast, emulator-free tests for all math (Constitution II/VI) | Single module mixes Android deps into logic → slow, brittle tests |
| 4 backup layers | Constitution I; owner reinstalls often | Auto Backup alone is unreliable timing-wise (system decides when) |
