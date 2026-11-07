# Build Log

## Status: Phase 3 — US2 data safety (T025…) — updated 2026-11-07

## Morning report
- Done: —
- Releases merged to main (dev APK links): —
- Blocked: —
- Owner actions needed (in order): —
- Questions/assumptions: see `ops/questions.md`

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
