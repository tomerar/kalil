# Feature Specification: Kalil Design Refresh ("Kalil 2.0 look")

**Feature Branch**: `002-design-refresh`
**Created**: 2026-11-08
**Status**: Draft — implement **after** `001-mvp-core` is complete (v0.7.0 + polish)
**Input**: Owner: "Improve the layout and design — more innovative, more beautiful,
user-friendly, with animation and themes. Research deeply and write a document we
implement after the current work."
**Research**: [research.md](./research.md) · **Base**: [`docs/design-system.md`](../../docs/design-system.md)

## Clarifications

### Session 2026-11-08
- Q: Adopt M3 Expressive (material3 1.5.0) while in beta? → A: **Wait for stable.** Build
  Kalil motion/shape tokens and components now so the switch is a swap (FR-D01).
- Q: Ambient companion character? → A: **No companion.** US-D8.5 removed; no Rive dependency.
- Q: Themes? → A: Owner picked the curated seeds **Forest · Ocean · Sunset · Mono**.
  Interpretation: these are offered alongside the existing **Kalil** brand theme (kept as
  default — already built); light/dark follow the system. **Material You (wallpaper)
  and True-black are out of scope** for now (can be added later on request).
- Q: Priorities? → A: All four are top priority: **bento Today**, **animation + haptics
  + transitions**, **fasting Live Update on the lock screen**, **Weekly Story + Life
  modes**. → US-D3, US-D1/US-D4/US-D5, US-D6, US-D8 (1–3) are all P1.

## Goal

Make Kalil feel *alive, premium and effortless* without adding cognitive load: the
right information at the right moment, motion that explains, themes that feel personal —
all on top of the existing deterministic core and data model (no product-logic changes).

## Design pillars

1. **Expressive, not decorative** — color, size, shape and motion point at the one thing
   to do now (research: key actions found up to 4× faster).
2. **Three depths** — glance → focus → explore on every metric (Oura pattern).
3. **Continuity** — elements travel between screens instead of screens swapping.
4. **Personal** — curated themes, opt-in, never noisy.
5. **Kind** — real-life modes (sick/travel/break), no guilt, celebrations that are earned.
6. **Fast** — 120 Hz-smooth on the OnePlus 10T; motion never delays an action.

---

## User Scenarios & Testing *(mandatory)*

### US-D1 — Expressive foundation: theme, motion, shape, haptics (P1)
The whole app moves and responds consistently: spring motion, morphing shapes on key
moments, and a small, consistent haptic vocabulary.

**Independent Test**: Toggle each theme and contrast level; log water, a meal and a
weight; every action shows the defined motion + haptic, and "Remove animations" reduces
everything to fades with the same haptics.

**Acceptance Scenarios**:
1. **Given** the app starts, **Then** it uses `MaterialExpressiveTheme` with
   `MotionScheme.expressive()` (or the Kalil spring tokens until 1.5.0 is stable — owner decision).
2. **Given** I confirm a meal, **Then** the Confirm button morphs into a check shape, a
   `CONFIRM` haptic plays, and the kcal ring springs to its new value while the number
   rolls (old digits slide out, new slide in).
3. **Given** I tap +250 ml, **Then** the water tile fills with a liquid-wave motion and a
   light tick haptic; a 4th tap within 2 s does not stack haptics (debounced).
4. **Given** an invalid input (e.g., 900 kg), **Then** the field shakes once with a
   `REJECT` haptic and an inline message — never a red full-screen error.
5. **Given** system "Remove animations" is on, **Then** springs/morphs become 150 ms fades.

### US-D2 — Themes that feel personal (P1)
**Acceptance Scenarios**:
1. Settings › Appearance offers: **Kalil** (default brand) and curated seeds
   **Forest · Ocean · Sunset · Mono**, each in Light / Dark (follows system by default).
2. In every theme the **data colors keep their meaning** (calories amber, water blue…) —
   they are *harmonized* to the active scheme, never replaced.
3. The app honors the system **contrast level** (standard / medium / high) and offers an
   in-app override; all text passes AA at every level.
4. Theme switching animates as a circular reveal from the tapped swatch (≤ 400 ms).
5. Optional: **auto dark at sunset / during fasting nights** toggle.

### US-D3 — Today as a living bento dashboard (P1)
**Acceptance Scenarios**:
1. Today is a **bento grid** (2 columns on phone): a 2×2 hero (kcal ring + protein),
   then tiles sized by importance *right now* — e.g., during a fast the Fasting tile is
   large; after 17:00 on a workout day the Workout tile grows; water grows when behind pace.
   Sizes come from a deterministic `:core` rule (`TodayLayoutPolicy`), never random.
2. A **Large Flexible top app bar** shows a time-aware greeting + date and collapses on
   scroll into a compact bar with the mini Triple Rings.
3. **NextActionCard** stays the single most prominent element below the hero, with an
   expressive primary button.
4. Every tile supports the **three depths**: tap → focused bottom sheet (today + 7-day
   sparkline) → "See trends" → full exploratory chart screen.
5. Meals timeline uses **horizontal photo strips** per meal window; empty windows show a
   dashed "snap" placeholder with a soft pulse only when the window is *open now*.
6. Entrance: tiles stagger in (≤ 40 ms apart) on first open of the day only.

### US-D4 — Capture that feels instant (P1)
**Acceptance Scenarios**:
1. The custom CaptureFab becomes an Expressive **`FloatingActionButtonMenu`**: tap =
   camera; expanding shows Favorite, Barcode, Text, Water, Weight, Workout with the
   shape-morphing toggle FAB.
2. After the photo, the thumbnail **shared-element-flies** into the Review screen header;
   while Gemini works, a **wavy/loading indicator** runs inside the photo with rotating
   "what's happening" micro-copy ("Finding the rice… estimating portions…").
3. Items appear one by one as they are parsed (staggered), each with a confidence shape
   badge (MaterialShapes: high = circle, medium = soft-burst, low = cookie with dot).
4. Review uses a **floating toolbar** (`HorizontalFloatingToolbar`) for Add item · Oil ·
   Slot · Confirm, always reachable by thumb.
5. On Confirm, the photo shrinks back along a shared-element path into its meal-strip slot
   on Today (continuity), then the ring animates.

### US-D5 — Continuity & navigation (P1)
**Acceptance Scenarios**:
1. Shared elements: ring → Progress › Target; weight tile → weight chart; meal thumb →
   entry detail; Claude card → its detail. Predictive back previews the destination and
   reverses the shared element with the gesture.
2. Bottom navigation uses the Expressive short navigation bar with an animated selected
   indicator; tab switches use fade-through, not slides.
3. Bottom sheets use spring-in with drag-to-dismiss and a scrim that blurs the content
   behind on Android 12+ (fallback: dim only).

### US-D6 — Lock screen, widgets & notifications (P1 for the fasting Live Update, P2 rest)
**Acceptance Scenarios**:
1. On **Android 16+**, an active fast/eating window shows as a **Live Update**
   (`ProgressStyle`): segments for fasting phases, tracker icon, end-time, actions
   (End fast · +250 ml). Older Android: the existing chronometer notification.
2. Widgets rebuilt on **canonical layouts**: *Expressive Toolbar* (water + camera +
   weight), *Checklist* (today's habits: meals logged, water, workout, micro-workouts —
   tappable), *Text* (kcal left + next action). All theme-aware, `SizeMode.Exact`.
3. Notifications get small branded touches: colored accent per channel, meal photo as
   large icon on Claude corrections, progress bar in water reminders.

### US-D7 — Data you want to explore (P2)
**Acceptance Scenarios**:
1. Charts support scrubbing with a vertical indicator, value bubble and **tick haptics**
   per day; pinch/segmented range 2W·1M·3M·All with animated rescale.
2. Weight chart shows trend band (±range) and a goal line; milestones (new trend low)
   are marked with a small shape badge.
3. Insights cards use plain-language headlines first, numbers second (Gentler pattern).

### US-D8 — Kindness & delight (P1: Life modes + Weekly Story; P3: hidden delights)
**Acceptance Scenarios**:
1. **Life modes**: Normal · Sick · Travel · Break (Gentler pattern). In a non-normal mode
   streaks pause (not break), reminders soften, Claude adapts tone; the hero shows a calm
   status instead of targets.
2. **Weekly Story** (Sunday): 5–7 swipeable full-screen cards (Spotify-Wrapped style) built
   from deterministic weekly stats + Claude's narrative: best day, water streak, workouts,
   trend change, one focus. Share-free (private), skippable.
3. **Earned celebrations only**: first ring closed today, fast completed, weekly plan met,
   new trend low — subtle particles ≤ 1 s + success haptic, once per milestone.
4. **Hidden delights** (≤ 5): e.g., long-press the ring shows the day as a mini timeline;
   shaking the water tile does a playful splash. Never required for any function.

---

## Requirements *(mandatory)*

### Functional Requirements
- **FR-D01**: Adopt `MaterialExpressiveTheme`, `MotionScheme.expressive()` and Expressive
  components when **material3 1.5.0 is stable** (owner decision 2026-11-08); until then, implement equivalent spring/motion tokens in
  `ui/theme/KalilMotion.kt` so migration is a swap.
- **FR-D02**: A single **motion spec** (`docs/design-system.md` §7 v2) defines durations,
  springs (damping/stiffness per role: spatial vs effects), stagger, and reduce-motion
  fallbacks; components must use tokens, never ad-hoc values.
- **FR-D03**: A **haptic vocabulary** used consistently: `CONFIRM` (successful log/confirm),
  `REJECT` (invalid), `SEGMENT_TICK` (steppers, chart scrub), `CLOCK_TICK` (time pickers),
  `LONG_PRESS`, `GESTURE_END` (sheet settle); debounced; respects system setting.
- **FR-D04**: Theme engine: Kalil brand + 4 curated seeds (Forest/Ocean/Sunset/Mono) × light/dark;
  data colors harmonized via material-color-utilities; system contrast levels honored +
  in-app override; persisted in DataStore and included in backups (not secrets).
- **FR-D05**: `TodayLayoutPolicy` in `:core` decides bento tile sizes/order from current
  state (time, fasting, workout plan, water pace), unit-tested; UI only renders.
- **FR-D06**: Shared-element transitions + predictive back across the listed pairs.
- **FR-D07**: Live Update for fasting/eating window on API 36+, graceful fallback below.
- **FR-D08**: Widgets on canonical Glance layouts (toolbar, checklist, text) with theme
  awareness and interactive actions.
- **FR-D09**: Life modes (Normal/Sick/Travel/Break) — affect streak rules, reminders and
  Claude tone (exported in `profile.json`); deterministic in `:core`.
- **FR-D10**: Weekly Story screen from deterministic stats + optional Claude narrative.
- **FR-D11**: Accessibility: every animated element has a static equivalent; contrast AA
  at all levels; TalkBack announces value changes ("820 kcal left, updated"); 200% font
  keeps bento readable (tiles reflow to 1 column).
- **FR-D12**: Performance: no dropped frames on Today/Review at 120 Hz in Macrobenchmark
  (jank < 1%); Baseline Profiles shipped; animations GPU-friendly (graphicsLayer).

### Key Entities (additions)
- **AppearanceSettings**: theme (KALIL|FOREST|OCEAN|SUNSET|MONO), mode
  (SYSTEM|LIGHT|DARK), contrast override, reduce-motion override.
- **LifeMode**: mode, startedAt, plannedEnd?, note.
- **WeeklyStory**: week, cards (deterministic JSON), narrative?.

## Success Criteria *(mandatory)*
- **SC-D1**: Owner rates the new look ≥ 9/10 and prefers it over v0.7 in a side-by-side.
- **SC-D2**: Time from app open to logging water ≤ 1.5 s; photo meal ≤ 15 s (excl. AI).
- **SC-D3**: Jank < 1% frames on Today and Review (Macrobenchmark, OnePlus 10T class).
- **SC-D4**: All screens pass contrast AA at standard/medium/high and in every theme.
- **SC-D5**: Daily open rate and logging consistency do not drop after the refresh
  (no "pretty but slower" regressions).

## Assumptions
- No changes to data math, backup safety, or Claude contracts beyond the listed additions
  (profile fields for appearance/life mode — via `kalil-migration`).
- Fonts stay Rubik (Hebrew + Latin); emphasized type styles map to Rubik weights.
- OnePlus 10T may not receive Android 16 → Live Updates are a bonus; fallback is required.
- No companion character and no Rive/Lottie dependency (owner decision); all motion is
  Compose-native.

## Proposed release mapping
| Version | Scope |
|---|---|
| v0.8.0 | US-D1 foundation (motion tokens, haptics, shape) + US-D2 themes |
| v0.9.0 | US-D3 bento Today + US-D4 capture + US-D5 continuity |
| v0.10.0 | US-D6 Live Updates & widgets + US-D7 charts |
| v1.0.0 | US-D8 kindness & delight + polish → **Kalil 1.0** |

## Next steps (Spec Kit)
1. ~~Owner answers the open questions~~ ✅ done 2026-11-08.
2. Update `docs/design-system.md` to v2 (motion spec, haptics, themes, bento, shapes).
3. New mockup canvas for Today-bento, Review, themes, Weekly Story → owner approval.
4. `plan.md` + `tasks.md` for 002 → builder.
