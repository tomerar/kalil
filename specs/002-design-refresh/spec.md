# Feature Specification: Kalil Design Refresh ("Kalil 2.0 look")

**Feature Branch**: `002-design-refresh`
**Created**: 2026-11-08 · **Revised**: 2026-11-08 (after independent design review)
**Status**: **Approved for build** — starts immediately after the 001 Phase 12 stable gate
**Input**: Owner: "Improve the layout and design — more innovative, more beautiful,
user-friendly, with animation and themes."
**Research**: [research.md](./research.md) · **Design**: [design-system-v2.md](./design-system-v2.md)
· **Mockups**: https://claude.ai/artifact/B85XBbDGqU3ub3ef6En9dw
· **Plan**: [plan.md](./plan.md) · **Tasks**: [tasks.md](./tasks.md) · **QA**: [qa-flows.md](./qa-flows.md)

## Clarifications

### Session 2026-11-08 — owner decisions
- material3 1.5 Expressive: **wait for stable**; build Kalil wrappers with the 1.5 API
  shape now, swap later (FR-D01).
- **No companion character**; no Rive/Lottie.
- Themes: **Kalil (default) + Forest · Ocean · Sunset · Mono**, light/dark following the
  system. No wallpaper colors, no true-black for now.
- Top priorities: bento Today, motion + haptics + transitions, fasting on the lock
  screen, Weekly Story + Life modes.
- Timing: start right after the 001 stable gate (no waiting period) — D-28.
- Mockups approved (2026-11-08) after the review fixes below.

### Session 2026-11-08 — independent design review (accepted)
- The owner's **OnePlus 10T is not expected to receive Android 16**, so the **fallback
  ongoing notification is the P1 lock-screen experience**; the Android 16 Live Update
  is a bonus.
- **Bento uses fixed anchors**: water tile and capture FAB never move or resize; only one
  "spotlight" slot changes; layout changes apply only on resume.
- **Data colors are not harmonized** to themes; a ΔE test guarantees they stay distinct in
  every theme. Theme seeds re-chosen to avoid data-color clashes (Forest = moss, Ocean =
  teal, Sunset = plum dusk).
- **Rings never mirror** in RTL; numbers/signs are bidi-isolated (+250, −0.6).
- No red for "planned"; one filled primary action per screen region; no new product
  features hidden in UI (the "Save plan" idea was removed).
- Capture FAB shows a **camera icon**; the continuity transition starts from the FAB
  (container transform), not from the external camera app.
- Values (rings, bars, numbers) animate with a **no-overshoot value spring**; CONFIRM
  haptic fires **on commit**.
- Life modes are a (small) product-logic change and are specified below (FR-D09).

---

## Design pillars
1. **Expressive, not decorative** — color, size, shape and motion point at the one thing to
   do now.
2. **Three depths** — glance → focus → explore on every metric.
3. **Stable muscle memory** — anchors never move; only one spotlight changes.
4. **Continuity** — elements travel between screens instead of screens swapping.
5. **Kind** — life modes, no guilt, earned celebrations.
6. **Fast & accessible** — smooth on the OnePlus 10T, AA contrast, TalkBack, 200% font, RTL.

---

## User Scenarios & Testing *(mandatory)*

### US-D1 — Expressive foundation: tokens, motion, shape, haptics (P1)
**Independent Test**: log water, a meal and a weight in each theme; each action shows the
defined motion and exactly one haptic; system animations off → no animation; in-app
"Reduce motion" → 150 ms fades.
1. Kalil motion tokens (spatial / effects / value / tweens) are the only animation specs in
   the codebase; values animate with the **value spring** (no overshoot).
2. Confirm on any log: press = commit → `CONFIRM` haptic immediately → pill morphs to a
   circle → check draws → return to Today (ring/number update with value spring).
3. Water +250: tile fill rises with the value spring; tick haptic; rapid taps each count
   and each tick is rate-limited per type (no lost logs, no haptic spam).
4. Invalid input (e.g., 900 kg): one shake + `REJECT` haptic + inline message; never a red
   full-screen error.
5. System "Remove animations" (animator scale 0) → animations are instant; in-app
   "Reduce motion" toggle → 150 ms fades. Haptics unchanged in both.

### US-D2 — Themes (P1)
1. Settings › Appearance: theme Kalil · Forest · Ocean · Sunset · Mono; mode System / Light /
   Dark; contrast Standard / Medium / High (follows system on API 34+, in-app override).
2. Data colors keep identical meaning in every theme and pass the distinctness test
   (FR-D04); light theme uses the "strong" data tones from design-system-v2 §B.
3. Theme change animates as a circular reveal from the tapped swatch (≤ 400 ms) or a fade
   with reduce motion. Choice persists and is included in backups.

### US-D3 — Bento Today with fixed anchors (P1)
1. Order: header (date, greeting, streak chip, **avatar → Settings & Life mode**) → hero
   (kcal ring + macros, or fasting hero during an active fast) → **NextActionCard** →
   anchor row (**water tile at start**, weight + steps stacked at end) → **spotlight**
   (workout / micro-workout / meal window / Claude note) → meals strip.
2. **Anchors never move or resize**: hero position, NextActionCard, water tile, capture FAB,
   bottom nav.
3. `TodayLayoutPolicy` (`:core`) chooses the hero variant and the single spotlight from
   state (time, fast, meal windows, workout plan, water pace, life mode, font scale); output
   = ordered slots + size class. Changes apply **on resume only**, never while visible.
4. Every tile opens depth 2 (bottom sheet: today + 7-day sparkline) → depth 3 (full chart).
5. Content bottom padding = nav + FAB + 16 dp; **no text ever sits under a floating element**.
6. At font scale ≥ 1.5 the grid becomes one column, same order.

### US-D4 — Capture that feels instant (P1)
1. Capture FAB (camera icon): tap = camera; long-press or accessibility action "More ways
   to log" = menu (Favorite, Barcode, Text, Water, Weight, Workout).
2. Continuity: container transform from the FAB to the Review screen; after Confirm the
   entry animates into its meal slot if visible, otherwise fades in.
3. Review: analyzing indicator inside the photo with plain status text; items appear as
   parsed; confidence = shape **and** text (high: none; medium: soft-burst + "Check
   portion"; low: outline + "Not sure — please edit").
4. Floating toolbar (Add item · Slot ▾ · total · Confirm) stays visible above the keyboard;
   **Confirm is disabled until analysis finishes** (or fails → manual path).

*Changed by 003 FR-E09 and D-52 (1.3.0)*: one tap on the FAB opens the labelled logging sheet
(צלם ב-Claude · הדבק מ-Claude · מהאחרונים · ברקוד · ידני · בא לי לנשנש, then water, weight,
workout); long-press goes straight to "צלם ב-Claude" (the Claude app). There is no in-app camera
analysis: the Review screen opens with Claude's items already parsed, so #3's analyzing indicator
applies only to legacy rows. The confidence styling and the floating toolbar (#3–#4) stay.

### US-D5 — Continuity & navigation (P1)
1. Shared elements: ring → Progress › Target; weight tile → weight chart; meal thumb →
   entry detail; Claude card → detail. Predictive back reverses them with the gesture.
   *As built: since 003/D-52 the FAB opens the logging sheet, not Review; Review opens after a Claude
   share or paste. So "FAB → Review" (US-D4 #2) is no longer a direct path, though the FAB keeps its
   shared key (`SharedKeys.CAPTURE`). The Claude card → detail transform is still missing (DR-34). Since 1.4.1
   (T461, DR-31) a tap on the weight tile opens its 7-day sheet first; the sheet's "Open weight chart" runs the same
   weight tile → chart shared element (the tile stays composed under the sheet), so the chart is 2 taps away.*
2. Tab switches use fade-through; directional icons auto-mirror in RTL.
3. Bottom sheets spring in; scrim dims (blur only if the device supports it and battery
   saver is off).

### US-D6 — Fasting on the lock screen, widgets, notifications (P1 fallback, P2 rest)
1. **P1 (Android ≤ 15, the owner's phone)**: ongoing fasting notification with a countdown
   chronometer, progress bar, public lock-screen visibility, actions End fast · +250 ml;
   re-posted at phase edges and at most every 15 min.
2. **Bonus (Android 16+)**: same content as a promoted Live Update (ProgressStyle with
   segments per preset, tracker, end time) when all promotion requirements are met.
3. Widgets on canonical Glance layouts: Expressive toolbar (water · camera · weight),
   Checklist (today's habits), Text (kcal left + next action); theme-aware; `SizeMode.Exact`.
4. Notifications: channel accent color, meal photo as large icon on Claude corrections,
   progress text in water reminders.

### US-D7 — Charts you want to explore (P2)
1. Scrub with indicator + value bubble + `SEGMENT_FREQUENT_TICK` haptics; range chips
   2W · 1M · 3M · All with animated rescale; charts follow reading direction in RTL.
2. Weight chart: trend band, goal line, milestone badges; labels never overlap data.
3. Insights cards: plain-language headline first, numbers second.

### US-D8 — Life modes & Weekly Story (P1), hidden delights (P3)
1. **Life modes** (Normal · Sick · Travel · Break) from the avatar menu and from a
   NextActionCard after 2 unlogged days. See FR-D09 for exact effects.
2. **Weekly Story**: Monday morning for the week Mon–Sun just ended; 5 cards (best habit,
   calories vs target, movement, weight trend, one focus) + optional Claude narrative;
   manual navigation only (no auto-advance); a kind "rough week" variant; RTL-aware.
3. **Earned celebrations only**: first time a ring closes today, fast completed, weekly plan
   met, new trend low — subtle particles ≤ 1 s + success haptic, once per milestone.
4. Hidden delights (≤ 5, never required for any function), e.g., long-press the ring for a
   mini timeline of the day.

---

## Requirements *(mandatory)*

- **FR-D01**: Stay on stable material3 1.4.x. Build Kalil components (`KalilFabMenu`,
  `KalilFloatingToolbar`, `KalilLoadingIndicator`, `ConfirmMorphButton`) as thin wrappers
  whose API mirrors material3 1.5 Expressive; shapes via stable
  `androidx.graphics:graphics-shapes`. Swap to material3 1.5 when it is stable (separate
  task; screenshot diff ≈ 0).
- **FR-D02**: Motion spec = design-system-v2 §C (spatial, effects, **value**, tweens,
  stagger, reduce-motion rules). No ad-hoc animation values.
- **FR-D03**: `KalilHaptics` wrapper: vocabulary §D with an explicit API-level fallback
  table (minSdk 29); per-type rate limits; `CONFIRM` on commit; uses
  `View.performHapticFeedback`.
- **FR-D04**: Theme engine: 5 themes × light/dark × 3 contrast levels generated from seeds;
  **data colors are not harmonized**; unit test asserts minimum distinctness (CIEDE2000 ΔE
  ≥ 12) between all data colors and between each data color and the theme primary, and
  AA contrast for all text roles, in every generated scheme. Exceptions: calories/claude,
  protein/fasting, carbs/water and water/fasting are held at ΔE ≥ 7.5 and never share one chart
  (`ThemeQualityTest.KNOWN_CLOSE`).
- **FR-D05**: `TodayLayoutPolicy` in `:core` (test-first): inputs (time, fast state, meal
  windows, workout plan, water pace, life mode, font scale) → hero variant + one spotlight +
  slot order + size class; anchors fixed; re-evaluated on resume only.
- **FR-D06**: Shared-element/container transitions for the listed pairs, predictive back,
  off-screen fallback = fade.
- **FR-D07**: Fasting lock-screen notification: P1 fallback on API ≤ 35; ProgressStyle
  promoted Live Update on API 36+ when `canPostPromotedNotifications()`; update cadence
  bounded (phase edges + ≤ every 15 min).
- **FR-D08**: Widgets on canonical Glance layouts (toolbar, checklist, text), interactive,
  theme-aware.
- **FR-D09**: **Life modes** (`LifeModeRules` in `:core`, test-first):
  | Mode | Reminders | Targets shown | Streaks | Adaptive TDEE | Fasting/workouts |
  |---|---|---|---|---|---|
  | Normal | all | yes | count | days count if complete | as planned |
  | Sick | water only | hidden (hero shows calm status) | paused | days excluded | paused |
  | Travel | gentler (no meal-window nags) | yes | paused | days excluded | optional |
  | Break | water only | hidden | paused | days excluded | paused |
  Logical day always follows the device time zone (already in 001). Mode, start, planned end
  exported in `profile.json`; Claude adapts tone. Neutral colors (no data colors).
- **FR-D10**: Weekly Story built by `WeeklyStoryBuilder` (`:core`, deterministic) Mon–Sun,
  shown Monday; no auto-advance; rough-week variant; stored for later viewing.
- **FR-D11**: Accessibility: AA text contrast, ≥ 3:1 for meaningful graphics against their
  background, touch targets ≥ 48 dp (`minimumInteractiveComponentSize`), TalkBack labels and
  live announcements for value changes, unchecked switches outlined, selection = radio
  semantics + check, color never the only signal.
- **FR-D12**: Performance: jank < 1% frames on Today and Review (Macrobenchmark), Baseline
  Profiles shipped, animations via `graphicsLayer`.
- **FR-D13**: Layout safety: automated screenshot checks assert no text is occluded by the
  FAB, bottom bar, floating toolbar or chart elements (en/he, 100/200% font).

### Key Entities (additions — via `kalil-migration`)
- **AppearanceSettings** (DataStore, backed up): theme (KALIL|FOREST|OCEAN|SUNSET|MONO),
  mode (SYSTEM|LIGHT|DARK), contrast override (SYSTEM|STANDARD|MEDIUM|HIGH),
  reduceMotion (bool).
- **LifeMode** (table `life_mode`): mode, startDay, plannedEndDay?, endedDay?, note? (logical days;
  `plannedEndDay` is inclusive — `data/entity/LifeEntities.kt`).
- **WeeklyStory** (table `weekly_story`): weekStart, cardsJson (deterministic), narrative?,
  viewedAt?.

## Success Criteria *(mandatory)*
- **SC-D1**: Owner rates the new look ≥ 9/10 and prefers it over v0.7.x side by side.
- **SC-D2**: App open → water logged ≤ 1.5 s; photo meal ≤ 15 s (excluding AI time).
  *D-52 (1.3.0): "photo meal" is measured from Claude's reply shared into Kalil → Confirm (the photo and
  recognition happen in the Claude app).*
- **SC-D3**: Jank < 1% on Today and Review.
- **SC-D4**: All screens pass contrast and distinctness tests in every theme and contrast level.
- **SC-D5**: Logging consistency does not drop in the 2 weeks after the refresh.
- **SC-D6**: Zero occluded-text findings in the screenshot matrix.

## Assumptions
- No change to calorie/target math beyond the documented Life-mode exclusions (FR-D09).
- Backup format gains optional arrays `lifeModes`, `weeklyStories` and an `appearance`
  object (old backups restore unchanged).
- Rubik stays the font; hero numbers use displayMedium (45) inside the bento hero.

## Release mapping
| Version | Scope |
|---|---|
| v0.8.0 | US-D1 foundation + US-D2 themes |
| v0.9.0 | US-D3 bento Today + US-D4 capture + US-D5 continuity |
| v0.10.0 | US-D6 lock screen (P1 fallback + bonus) & widgets + US-D7 charts |
| v1.0.0 | US-D8 Life modes, Weekly Story, celebrations + full QA → **Kalil 1.0** |
