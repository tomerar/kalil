# Implementation Plan: Kalil Design Refresh (002)

**Branch**: `002-design-refresh` | **Date**: 2026-11-08 | **Spec**: [spec.md](./spec.md)
**Design**: [design-system-v2.md](./design-system-v2.md) · mockups
https://claude.ai/artifact/B85XBbDGqU3ub3ef6En9dw
**Starts**: immediately after the 001 Phase 12 stable gate (D-28).

## Summary
A UI/UX layer over the 001 architecture: theme engine (5 themes × light/dark × 3 contrast
levels) with fixed data colors, Kalil motion/haptic tokens, bento Today driven by a
deterministic `TodayLayoutPolicy` with fixed anchors, capture continuity, Life modes and
Weekly Story (small `:core` additions), fasting lock-screen notification (P1 fallback,
Live Update bonus), canonical-layout widgets and explorable charts.

## Technical Context
- **material3**: stable 1.4.x. Kalil wrappers mirror the 1.5 Expressive API; swap task
  T249 runs only if 1.5.0 is stable at that time. Shapes via
  `androidx.graphics:graphics-shapes` (stable).
- **Navigation**: Navigation Compose ≥ 2.8, `SharedTransitionLayout`, predictive back
  (`android:enableOnBackInvokedCallback="true"`).
- **Notifications**: P1 = ongoing notification (`setUsesChronometer`,
  `setChronometerCountDown`, `setProgress`, `VISIBILITY_PUBLIC`, actions). API 36+ =
  `Notification.ProgressStyle` with `setRequestPromotedOngoing` when
  `canPostPromotedNotifications()`; requirements: ongoing, title, not colorized, no custom
  RemoteViews, not a group summary; permission `POST_PROMOTED_NOTIFICATIONS`. Updates via
  exact alarms at phase edges + ≤ every 15 min.
- **Widgets**: Glance canonical layouts (Expressive toolbar, checklist, text).
- **Haptics**: `KalilHaptics` with the API table in design-system-v2 §D.
- **Storage**: `AppearanceSettings` in DataStore (backed up); Room tables `life_mode`,
  `weekly_story` via `kalil-migration`; backup optional arrays.
- **Testing**: `kalil-qa` with flows F14–F19 ([qa-flows.md](./qa-flows.md)); screenshot
  matrix themes × light/dark × en/he × 100/200%; occlusion checks (FR-D13); distinctness and
  contrast unit tests (FR-D04); Macrobenchmark jank (FR-D12).

## Constitution Check
| Principle | Compliance |
|---|---|
| I Data | Migrations + tests; appearance and new tables in backups; old backups restore ✅ |
| II Deterministic | `TodayLayoutPolicy`, `LifeModeRules`, `WeeklyStoryBuilder` in `:core`, test-first ✅ |
| III Local/$0 | No services or paid deps; no Rive/Lottie ✅ |
| IV Health/kind | Life modes pause, never shame; adaptive TDEE excludes non-normal days ✅ |
| V Low friction | Fixed anchors protect muscle memory; one primary action per region ✅ |
| VI/VII | Spec-driven, skills, QA per release ✅ |

## Key designs
1. **Theme engine** — `KalilThemeSpec(theme, mode, contrast)` → generated `ColorScheme` +
   fixed `KalilDataColors(light|dark)`; `LocalKalilTheme`; circular reveal via snapshot
   overlay.
2. **Motion** — `KalilMotion` (spatial/effects/value/tweens) + `rememberReduceMotion()`
   (in-app toggle) + system animator scale awareness.
3. **Bento** — `TodayLayoutPolicy.compute(input): TodayLayout(hero, spotlight, slots,
   columns)`; `TodayViewModel` recomputes on `ON_RESUME`; `LazyVerticalGrid` with spans;
   `animateItem(spatial.default)`.
4. **Capture continuity** — `SharedTransitionLayout` container transform keyed
   `capture:fab` → Review; return animation keyed `entry:<id>` if the slot is visible, else
   fade.
5. **Life modes** — `LifeModeRules.effects(mode)` consumed by ReminderRules, streaks,
   AdaptiveTdee (exclude days), Today hero, exporter (`profile.json`).
6. **Weekly Story** — `WeeklyStoryBuilder.build(week)` → 5 cards (+ rough-week variant);
   generated Monday 06:00 by worker; Claude narrative optional.
7. **Lock screen** — `FastingOngoing` (`habits/FastingOngoing.kt`) picks P1 fallback or promoted Live
   Update by API level/permission; same content model.

## Structure additions
```text
android/core/src/main/kotlin/app/kalil/core/
  layout/TodayLayoutPolicy.kt   lifemode/LifeModeRules.kt   story/WeeklyStoryBuilder.kt
android/app/src/main/kotlin/app/kalil/
  ui/theme/(KalilThemeSpec, KalilSchemes, KalilDataColors, KalilMotion, Shape.kt = KalilShapes)
  ui/haptics/KalilHaptics.kt   ui/components/(Bento.kt = BentoGrid + SpotlightTile, …; FastingHero not built, DR-33)
  ui/story/   ui/lifemode/   habits/FastingOngoing.kt (ongoing notification + Live Update)
  ui/settings/BackupSettings.kt (Backups, restore safety copies)
```

## Phases → releases
P13 foundation (v0.8.0) → P14 bento/capture/continuity (v0.9.0) → P15 lock screen,
widgets, charts (v0.10.0) → P16 Life modes, Weekly Story, celebrations, full QA (v1.0.0).
Details: [tasks.md](./tasks.md).
