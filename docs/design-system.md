# Kalil Design System (v1)

The look and feel of Kalil. Binding for all UI work (referenced by the constitution's
Principle V and by `plan.md`). Screen-by-screen behavior lives in
[`specs/001-mvp-core/ux-flows.md`](../specs/001-mvp-core/ux-flows.md).

## 1. Design principles

1. **Remaining-centric, glanceable.** The first screen answers "what do I have left and
   what should I do now?" in < 2 seconds, with no scrolling.
2. **One tap to act.** The most common actions (photo meal, +water, done micro-workout)
   are one tap from Today, the notification, or the home-screen widget.
3. **Calm data, warm voice.** Numbers are neutral and precise; words are encouraging.
   No red "failure" states, no food judged as good/bad.
4. **Celebrate small wins, forgive misses.** Rings close, streaks have grace, a missed
   day is never shamed.
5. **The right thing at the right time.** Today and notifications surface the *next best
   action*, not everything at once.
6. **Native, not novel.** Material 3 (Expressive where it adds delight) on Android;
   English default, Hebrew RTL equally polished. Familiar patterns beat clever ones.

## 2. Inspiration — only the good parts

| From | Take | Leave |
|---|---|---|
| **Cal AI / Lean / Calyra** | Camera-first logging; one FAB that opens all logging methods; animated ring updating instantly after a log; saved meals in one tap | Paywalls, 20+ screen onboarding |
| **MacroFactor** | Neutral colors for "over target"; weight *trend* line; plain-language explanation of every target change | Dense expert-only screens |
| **Zero (fasting)** | Big circular fasting timer; contextual coach-marks instead of tutorials; small celebration after first completed fast | Long educational content |
| **Apple Fitness rings** | "Close your rings" — Kalil has 3 daily rings: **Log** (meals logged), **Water**, **Move** (workout or micro-workouts/steps) | — |
| **Duolingo** | Streaks + friendly reminders; *protection* (grace period and weekly freeze) | Guilt-trip copy, anxiety at 23:55 |
| **Noom** | Short psychological check-ins (why am I eating?) | Red/yellow/green food labels |
| **Strava** | Clean workout summary card (distance, pace, time) | Social feed |
| **Screens research** | After logging, return to Today **scrolled to the new item** (avoid the common "jump to top" friction) | — |

Anti-patterns banned in Kalil: scroll-heavy home screen, logging hidden in menus,
automatic entries without review, red error styling for eating more, modal walls of
permissions on first launch, more than one primary action per screen.

## 3. Color

Brand color is fixed (no Material You dynamic color by default — the data colors must be
stable to be learnable). Optional setting: "Use wallpaper colors" for surfaces only.

### 3.1 Brand & scheme seeds
Generate full light/dark M3 tonal schemes with **Material Theme Builder** from these seeds
and commit the generated `Color.kt`:

| Role | Seed | Meaning |
|---|---|---|
| Primary | `#2F8F6B` — *Kalil green* | Calm health, progress |
| Secondary | `#5B6B63` | Neutral support |
| Tertiary | `#E08A3C` — *warm amber* | Energy, attention (not danger) |
| Error | M3 default | **Only** for real errors (sync failed, invalid input) |

Filled buttons and green text use **`#23704F`** (the seed's darker tone, passes AA on
white); the seed `#2F8F6B` is for large shapes and the trend line.

Visual reference (owner's private canvas, 2026-11-07): Today EN/HE, photo review,
Claude feed, fasting (dark theme), progress, palette —
https://claude.ai/artifact/FaPWn9vjtPJmDL5MHP6Ute. When the canvas and this document
disagree, this document wins until the owner approves a change.

### 3.2 Data-viz colors (semantic, identical meaning everywhere)

| Metric | Light | Dark | Notes |
|---|---|---|---|
| Calories | `#E08A3C` | `#F2A766` | Ring + bars |
| Protein | `#7A5AF8` | `#A48BFF` | |
| Carbs | `#3FA7D6` | `#74C3E6` | |
| Fat | `#D9A400` | `#F0C64A` | |
| Water | `#2E86DE` | `#62A8F0` | |
| Fasting | `#4C5FD5` | `#8291F0` | Timer ring |
| Movement | `#E35D6A` | `#F08A94` | Coral, energetic — used for activity only |
| Weight trend | `#2F8F6B` | `#5FC29A` | Trend line; daily points in `onSurfaceVariant` |
| Claude | `#C46A43` | `#E39470` | Claude messages accent |

- **Over target** = calories ring continues in a *darker shade of the same amber* plus
  the text "+120 מעל היעד" — never red.
- All text on colored backgrounds must meet WCAG AA (4.5:1); data colors are used for
  shapes, with labels in `onSurface`. Validate both themes in CI screenshot tests.
- Never rely on color alone: every ring/bar has a number and a label.

### 3.3 Theme
Light and dark, default **follow system**. Dark theme uses M3 dark surfaces (not pure
black) for comfortable night use; OLED "true black" is an optional toggle.

## 4. Typography

- **Family: Rubik** (Hebrew + Latin in one design, rounded and friendly, 5 weights),
  **bundled in the APK** (not downloadable fonts — must work offline and render
  instantly). Fallback: system sans.
- Numbers: use tabular figures where the font supports them; otherwise give counters a
  fixed min-width so they don't jitter while animating.
- Scale (maps to M3 type roles):

| Role | Size/Line | Weight | Use |
|---|---|---|---|
| displayLarge | 57/64 | Medium | Hero number (kcal left) |
| displaySmall | 36/44 | Medium | Timer, big stats |
| headlineSmall | 24/32 | Medium | Screen titles |
| titleMedium | 16/24 | Medium | Card titles |
| bodyLarge | 16/24 | Regular | Main text |
| bodyMedium | 14/20 | Regular | Secondary text |
| labelLarge | 14/20 | Medium | Buttons, chips |
| labelSmall | 11/16 | Medium | Units ("קק״ל", "מ״ל") |

- Must stay usable at 200% font scale (cards grow, nothing truncates critical numbers).

## 5. Shape, spacing, elevation

- 8 dp spacing grid (4 dp for tight internal gaps). Screen side margin 16 dp.
- Corner radius: cards 24 dp, buttons full-pill, chips 12 dp, bottom sheets 28 dp top.
- Elevation: flat tonal surfaces (M3 surface containers) — no heavy shadows.
- Touch targets ≥ 48 dp.

## 6. Iconography & imagery

- Material Symbols **Rounded**, weight 400, filled for selected nav items.
- Directional icons mirror in RTL (back, next, progress arrows); clocks, play/pause,
  checkmarks, and the camera never mirror.
- Meal photos shown as rounded 16 dp thumbnails; no stock imagery, no mascots in MVP.

## 7. Motion & haptics

- M3 Expressive spring motion for rings, progress, FAB menu and sheet transitions.
- Ring fills animate 600 ms spring after any log; counters roll to the new number.
- Celebrations (subtle confetti burst ≤ 1 s + success haptic) only at real milestones:
  a ring closes for the first time that day, fast completed, weekly workout plan met,
  new trend low. Never more than once per milestone.
- Haptics: light tick on log, success pattern on milestones, none on errors.
- Respect "Remove animations" system setting (reduce to fades).

## 8. Components (build once in `ui/components/`)

| Component | Description |
|---|---|
| `KalilRing` | Circular progress with center value + unit + caption; supports overflow shade |
| `TripleRings` | Log / Water / Move daily rings (compact, header) |
| `MetricTile` | Icon + value + goal + one-tap action (e.g., +250 ml) |
| `NextActionCard` | The single most important suggestion now (from rules/Claude) with one button |
| `MealSlotSection` | Meal window header (time range, kcal) + entries + "צלם" empty state |
| `EntryRow` | Photo thumb, name, kcal, macro dots, AI/Claude badge, swipe to edit/delete |
| `ProposalCard` | Old → new diff, reason, Accept / Edit / Dismiss |
| `ClaudeCard` | Message with structured body (`diff`, `progress`, `table`, `checklist`) + quick replies + 👍/👎 |
| `FastingTimer` | Large ring timer with phase label, start/end times, actions |
| `TrendChart` | Weight daily points + trend line (Vico), range chips 2W/1M/3M/All |
| `StreakChip` | Flame + count + freeze indicator |
| `CaptureFab` | Expressive FAB: tap = camera; expand = Favorite, Barcode, Text, Water, Weight, Workout |
| `EmptyState` | Friendly illustration-free empty states with one clear action |

## 9. Voice & copy (English default, Hebrew)

- Examples in this document are in Hebrew for the owner; every string ships in
  **English (default) and Hebrew**. English: second person, warm, short, sentence case.
  Hebrew: second person, masculine forms (the owner). Numbers with units.
- Tell what to do next: "נשארו 820 קק״ל — ארוחת ערב טובה תהיה ~600".
- Over target: "היום יצא מעל היעד ב-150. מחר ממשיכים 💪" — no guilt.
- Notifications: title ≤ 40 chars, body ≤ 90 chars, one verb-led action.
- Emojis: max one, at the start of notification titles only; none in data screens.
- Detailed rules: `docs/copy-guidelines.md`.

## 10. Notifications design

| Channel (id) | Importance | Actions | Style |
|---|---|---|---|
| Water (`water`) | Default | +250 · +500 | Standard; progress text "1,250/2,500" |
| Meals (`meals`) | Default | 📷 Snap · Log favorite | Standard |
| Fasting (`fasting`) | High at window open/close | End fast · Snooze 30m | Chronometer (live countdown) |
| Workouts (`workouts`) | Default | Done · Later | Standard |
| Micro-workouts (`micro`) | Default | Done · Later · Skip | Standard |
| Weigh-in (`weigh`) | Low | Log weight (inline reply number) | Standard |
| Claude coach (`claude`) | Default | Per message (Accept, quick replies) | BigText / meal BigPicture |
| Claude summary (`summary`) | Default | Open | Inbox style (rows per metric) |
| System (`system`) | Low | Fix | Backup/sync problems |

- Grouped per channel; Claude messages due within 5 min are bundled.
- Every notification is actionable without opening the app when possible.
- Tapping opens the exact relevant screen (deep link), not just Today.

## 11. Internationalization & bidirectional layout

- Languages: `en` (default, `values/`) and `he` (`values-iw/` — Android's legacy Hebrew
  qualifier works on all API levels). `res/xml/locales_config.xml` lists both so Android
  13+ shows Kalil in system per-app language settings; in-app switcher uses
  `AppCompatDelegate.setApplicationLocales` (works back to minSdk via AppCompat).
- Layout follows the locale: LTR for English, RTL for Hebrew — automatic when code uses
  start/end (never left/right).
- Progress bars and rings fill from the start side.
- Time-series charts follow reading direction (mirrored in Hebrew) per Material
  bidirectionality guidance.
- Numbers, times and units stay LTR inside RTL text (bidi isolation via `BidiFormatter`).
- Plurals via `<plurals>`, never string concatenation; dates/numbers via locale
  formatters; units ("kcal"/"קק״ל", "ml"/"מ״ל") are string resources.
- Fonts: Rubik covers both scripts, so line heights and weights match across languages.
- Food names: stored as entered/returned; AI returns `name` in the UI language plus
  `nameEn` for matching.
- Debug builds enable pseudo-locales (`en-XA`, `ar-XB`) to catch clipping and mirroring bugs.

## 12. Research sources

- Calorie tracker UI patterns (screensdesign showcases: Lean, Calyra, CalScan, Cal AI) —
  https://screensdesign.com/articles/calorie-tracker-app-design/
- Zero fasting UX (contextual coach-marks, celebrations) — https://screensdesign.com/showcase/zero-fasting-health-tracker
- Streak psychology & protection mechanics — https://smashingmagazine.com/2026/02/designing-streak-system-ux-psychology/
- Friction as the main reason people quit tracking — https://fitia.app/learn/article/what-makes-calorie-counter-simple-easy-app-2026/
- Hebrew fonts on Google Fonts (Rubik/Heebo/Assistant) — https://github.com/danielrosehill/Awesome-Hebrew-Fonts
- Android notifications (channels, actions, templates) — https://developer.android.com/distribute/best-practices/engage/rich-notifications.html
- Material 3 / Expressive references — https://m3.material.io

## 13. Accessibility checklist (per screen)

TalkBack labels for every ring/tile ("נשארו 820 קילוקלוריות מתוך 1,950"), focus order,
contrast AA, 200% font scale, no information by color only, reduce-motion support.
