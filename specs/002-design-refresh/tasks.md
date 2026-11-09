# Tasks: Kalil Design Refresh (002) → v0.8.0 … v1.0.0

**Input**: [spec.md](./spec.md), [plan.md](./plan.md), [design-system-v2.md](./design-system-v2.md),
[qa-flows.md](./qa-flows.md), mockups https://claude.ai/artifact/B85XBbDGqU3ub3ef6En9dw
**Precondition**: 001 Phase 12 stable gate green (`specs/001-mvp-core/tasks-qa.md`).
Phase 12.5 (T250–T259) runs first.
**Format/skills**: same as 001 (`kalil-task`, `kalil-screen`, `kalil-migration`,
`kalil-checkpoint`, `kalil-qa`, `kalil-release`). 🧪 = test first. Branch `002-design-refresh`.
Every UI task is checked against the mockup board named in brackets.

---

## Phase 12.5 — Carry-over hardening from 001 QA (before T201) → v0.7.2

Source: `ops/architect-answers-2026-11-08.md`, `ops/qa/report-v0.7.1.md`. Same QA method;
each fix gets a regression test. Ends with a `kalil-checkpoint` and a v0.7.2 release.

- [x] T250 🧪 Weekly summary schedule → Sunday 21:00 (A1); update reminder/worker rules and
  tests — `core/`, `work/`
- [x] T251 🧪 Daily SUMMARY delivery at 22:00 or 30 min before quiet start (A2); delivery
  policy tests incl. owner-changed quiet hours — `core/delivery/`
- [x] T252 🧪 Edit conflict keeps the owner's draft: "Keep mine / Use latest" (A10) —
  `ui/log/`, `data/`
- [x] T253 🧪 Optimistic-concurrency check + save in one Room transaction (A10) — `data/repo/`
- [x] T254 🧪 S4 fixes (A11): PortableSettings include Claude hourly limit + HC steps switch
  (backup contract, skill `kalil-migration`); ENTRY_GONE messages auto-close; bundle dismiss
  also clears its summary — `backup/`, `sync/`, `ui/feed/`
- [x] T255 Onboarding day-setup step (wake/sleep, meal times, quiet hours) + 3 coach-marks
  on first Today (A8) — `ui/onboarding/` (skill `kalil-screen`)
- [x] T256 Settings › Backups: list restore safety copies with date/size + restore/delete (A9)
  — `ui/settings/BackupSettings.kt` (`SafetyCopies`)
- [x] T257 🧪 `basedOn.entryUpdatedAt` (A3): day file exports meal `updatedAt`; outbox parser
  accepts optional `basedOn`; stale iff mismatch, time-window fallback; contract fixtures —
  `sync/`, `core/claude/`
- [x] T258 Re-run affected flows F02, F06, F08, F11 in six shapes; update
  `ops/qa/report-v0.7.2.md`
- [x] T259 ✅ Checkpoint + release v0.7.2 (`kalil-checkpoint`, `kalil-release`)

---

## Phase 13 — Foundation: tokens, haptics, themes (US-D1, US-D2) → v0.8.0

- [x] T201 Merge `design-system-v2.md` into `docs/design-system.md` (v2), keep v1 history
  section; update CLAUDE.md "Required reading" — `docs/design-system.md`
- [x] T202 Version check: if material3 1.5.0 is stable now, record decision in
  `ops/questions.md` and plan T249 earlier; otherwise continue with wrappers — `android/gradle/libs.versions.toml`
- [x] T203 🧪 [P] Theme generation tests: distinctness ΔE ≥ 12 and AA contrast for every
  scheme (5 themes × light/dark × 3 contrast) — `android/app/src/test/kotlin/app/kalil/ui/theme/ThemeQualityTest.kt`
- [x] T204 Generate schemes (script P0-10 extended) + `KalilThemeSpec`, `KalilDataColors`
  (v2 strong tones), `KalilShapes` (shape scale) — `android/app/src/main/kotlin/app/kalil/ui/theme/`
  (schemes in `KalilSchemes.kt`, shapes `KalilShapeScale`/`KalilShapes` in `Shape.kt`)
- [x] T205 [P] `KalilMotion` v2 (spatial/effects/value/tweens/stagger) + `rememberReduceMotion()`
  + animator-scale awareness — `ui/theme/KalilMotion.kt`
- [x] T206 🧪 [P] `KalilHaptics` with API fallback table + per-type rate limit; tests with
  fake view — `ui/haptics/KalilHaptics.kt`
- [x] T207 AppearanceSettings in DataStore + backup inclusion (optional `appearance` object)
  + restore tests — `data/`, `backup/` (skill `kalil-migration` for the backup contract)
- [x] T208 Settings › Appearance screen [Themes] with circular reveal and outlined switch —
  `ui/settings/AppearanceScreen.kt`
- [x] T209 Apply value spring + CONFIRM-on-commit + `ConfirmMorphButton` to all existing log
  confirmations [Motion] — `ui/components/`
- [x] T210 Screenshot matrix extended to themes × light/dark × en/he × 100/200% + occlusion
  assertions (FR-D13) — `src/test/.../screenshot/`
- [x] T211 QA F14 six shapes; ✅ checkpoint + release v0.8.0

## Phase 14 — Bento Today, capture, continuity (US-D3, US-D4, US-D5) → v0.9.0

- [x] T212 🧪 [P] `TodayLayoutPolicy` tests (personas: morning, lunch window, active fast,
  workout evening, all done, life modes, font scale) — `android/core/src/test/kotlin/app/kalil/core/layout/`
- [x] T213 [P] Implement `TodayLayoutPolicy` (hero variant, single spotlight, fixed anchors,
  columns) — `android/core/src/main/kotlin/app/kalil/core/layout/`
- [x] T214 `BentoGrid`, `WaterAnchorTile`, `SpotlightTile`, `FastingHero` [Main, TodayFasting,
  TodayHe] — `ui/components/`
- [x] T215 Rebuild Today with header avatar → Settings & Life mode, re-layout on resume only,
  bottom padding rule, depth-2 sheets per tile — `ui/today/`
- [x] T216 `KalilFabMenu` (camera icon; long-press + a11y custom action "More ways to log") —
  `ui/components/KalilFabMenu.kt`
- [x] T217 Review v2 [Review]: `KalilLoadingIndicator`, staggered items, `ConfidenceBadge`
  (shape + text), `KalilFloatingToolbar` above keyboard, Confirm disabled until done —
  `ui/add/ReviewProposalScreen.kt`
- [x] T218 `SharedTransitionLayout` + container transform FAB→Review, entry→slot with fade
  fallback; ring→Target, weight→chart, meal→detail, Claude card→detail; predictive back —
  `ui/navigation/`
- [x] T219 Fade-through tab transitions; autoMirror directional icons; sheet scrim blur
  only when supported — `ui/`
- [x] T220 Macrobenchmark + Baseline Profile for Today and Review (jank < 1%) — `android/benchmark/` (owner action: run on the phone — ops/manual-tests.md › v0.9.0 performance)
- [x] T221 QA F15 + F16 six shapes; ✅ checkpoint + release v0.9.0

## Phase 15 — Lock screen, widgets, charts (US-D6, US-D7) → v0.10.0

- [x] T222 🧪 Fasting notification content model + cadence rules (phase edges, ≤ 15 min) in
  `:core` — `core/fasting/FastingNotificationModel.kt`
- [x] T223 `FastingOngoing` (planned as `FastingNotificationController`): P1 ongoing notification (API ≤ 35) [LiveUpdate];
  restores after reboot — `habits/FastingOngoing.kt` (class `FastingOngoing`)
- [x] T224 API 36+ promoted Live Update (ProgressStyle) with requirement checks + automatic
  fallback — also in `habits/FastingOngoing.kt`
- [x] T225 Widgets on canonical layouts: Expressive toolbar, Checklist, Text; theme-aware —
  `widget/`
- [x] T226 Notification polish: channel accents, meal photo large icon on corrections,
  water progress text — `notify/`
- [x] T227 Charts v2: scrub indicator + bubble + `SEGMENT_FREQUENT_TICK`, range chips with
  animated rescale, trend band + goal + milestones, RTL direction, labels never overlap —
  `ui/progress/`
- [x] T228 QA F19 (+ F14/F15 regressions); ✅ checkpoint + release v0.10.0

## Phase 16 — Life modes, Weekly Story, celebrations, full QA (US-D8) → v1.0.0

- [x] T229 🧪 `LifeModeRules` tests (FR-D09 table, adaptive TDEE exclusion, streak pause,
  planned end) — `core/lifemode/`
- [x] T230 Implement `LifeModeRules`; integrate with ReminderRules, streaks, AdaptiveTdee,
  Today hero, exporter (`profile.json`) — `core/`, `app/`
- [x] T231 `life_mode` table + migration + backup optional array (skill `kalil-migration`)
- [x] T232 Life mode sheet [LifeModes] (radio semantics, neutral colors) + entry points
  (avatar menu, NextActionCard after 2 unlogged days) — `ui/lifemode/`
- [x] T233 🧪 `WeeklyStoryBuilder` tests (Mon–Sun, rough-week variant, deterministic) —
  `core/story/`
- [x] T234 Implement `WeeklyStoryBuilder` + `weekly_story` table/migration + Monday 06:00
  worker + optional Claude narrative — `core/story/`, `work/`
- [x] T235 Story UI [Story]: `StoryPager`, no auto-advance, RTL tap zones, TalkBack —
  `ui/story/`
- [x] T236 Earned celebrations (≤ 1 s particles + success haptic, once per milestone,
  reduce-motion aware) — `ui/components/Celebration.kt`
- [x] T237 Hidden delights (≤ 5, documented in `docs/design-system.md`) — `ui/`
- [x] T238 Update `ops/claude-review-prompt.md`: life-mode tone rules, weekly-story narrative
  format — `ops/`
- [x] T239 QA F17 + F18 six shapes
- [x] T240 Full regression: F01–F19 all shapes, all themes, en/he, 100/200%; risk register
  review (add design-related risks); QA report `ops/qa/report-v1.0.0.md`
- [x] T241 Owner manual script for 1.0 in `ops/manual-tests.md` (themes, bento states, lock
  screen on the OnePlus 10T, widgets, life modes, story)
- [x] T242 ✅ Kalil 1.0 checkpoint + release v1.0.0 via `kalil-release` (owner tags)

## Deferred / conditional
- [ ] T249 (conditional) material3 1.5.0 stable → swap wrappers for `MaterialExpressiveTheme`,
  `FloatingActionButtonMenu`, `HorizontalFloatingToolbar`, `LoadingIndicator`; screenshot
  diff ≈ 0; separate PR.

## Dependencies
Phase 13 → 14 → 15 → 16. Within a phase, 🧪 before implementation; [P] = parallel.
`TodayLayoutPolicy` (T213) needs `LifeModeRules` inputs as an interface first (stub until T230).

## Traceability
| FR | Tasks |
|---|---|
| FR-D01 | T202, T216–T217, T249 |
| FR-D02 | T205, T209 |
| FR-D03 | T206, T209, T227 |
| FR-D04 | T203–T204, T207–T208 |
| FR-D05 | T212–T215 |
| FR-D06 | T218–T219 |
| FR-D07 | T222–T224 |
| FR-D08 | T225 |
| FR-D09 | T229–T232 |
| FR-D10 | T233–T235 |
| FR-D11 | T208, T210, T217, T232, T235 |
| FR-D12 | T220 |
| FR-D13 | T210, T215 |
