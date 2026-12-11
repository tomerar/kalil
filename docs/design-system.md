# Kalil Design System (v2)

The look and feel of Kalil. Binding for all UI work (referenced by the constitution's
Principle V and by `plan.md`). Screen-by-screen behavior lives in
[`specs/001-mvp-core/ux-flows.md`](../specs/001-mvp-core/ux-flows.md) and, for the refresh,
[`specs/002-design-refresh/spec.md`](../specs/002-design-refresh/spec.md).
Visual reference (approved 2026-11-08): https://claude.ai/artifact/B85XBbDGqU3ub3ef6En9dw —
this document wins where a mockup differs.

**How to read**: Part A (v2, design refresh 002) overrides Part B (v1 base) wherever they
differ; everything in Part B that Part A doesn't change stays binding.

## Part A — v2 (002 design refresh, merged by T201 on 2026-11-08)

### A. Themes (FR-D04)

| Theme | Seed / primary (light) | Light surface | Dark surface | Character |
|---|---|---|---|---|
| **Kalil** (default) | ink `#0F3B30` (dark: primary mint `#9BE3C3`; mint is a container only on light) | cream `#F4EFE3` | night `#0B1714` | brand (§Q, 013; was brand green `#2F8F6B` until 1.9.2) |
| **Forest** | `#4F6B2A` (moss) | `#F6F8F2` | `#12160E` | earthy, distinct from Kalil |
| **Ocean** | `#0E6E68` (teal; was #0F6E73, too close to dark carbs — T204) | `#F4F9F9` | `#0E1717` | cool, distinct from water blue |
| **Sunset** | `#8E3B6A` (plum dusk) | `#FBF6F9` | `#171015` | warm, distinct from calories/Claude |
| **Mono** | `#4A4F55` | `#F6F7F8` | `#121417` | neutral |

- Schemes generated per theme × light/dark × contrast (standard/medium/high) with
  material-color-utilities (script from P0-10); committed as code.
- Mode: System (default) / Light / Dark. Contrast: follow system (API 34+) or override.
- **Data colors are fixed, not harmonized.** Distinctness test (FR-D04): CIEDE2000 ΔE ≥ 12
  between every pair of data colors and between each data color and the theme primary, in
  every scheme. If a seed fails, adjust the seed, never the data colors.
  **Known exceptions** (architect, `ThemeQualityTest.KNOWN_CLOSE`): four pairs of v2 tones measure below 12
  and are held at **ΔE ≥ 7.5** so they can't drift closer: calories/claude, protein/fasting, carbs/water,
  water/fasting. Rule: such a pair never shares one chart. They may sit side by side in separate
  components (for example the carbs macro in the hero and the water anchor tile on Today), where label and
  icon carry the meaning.

### B. Data colors — v2 "strong" tones for light theme
Graphics must reach ≥ 3:1 against the card surface (WCAG 1.4.11).

| Metric | Light (v2) | Dark | Track (light) |
|---|---|---|---|
| Calories | `#C8742A` | `#F2A766` | `#F3E4D6` |
| Protein | `#7A5AF8` | `#A48BFF` | `#ECE6FE` |
| Carbs | `#2B86B3` | `#74C3E6` | `#DDEEF6` |
| Fat | `#A87E00` | `#F0C64A` | `#F6EDCF` |
| Water | `#2E86DE` (fill) / `#1F63A8` (buttons, text) | `#62A8F0` | `#E1EEFB` |
| Fasting | `#4C5FD5` | `#8291F0` | `#E3E6FA` |
| Movement | `#E35D6A` (shapes only) / `#A3303E` (icon/text) | `#F08A94` | `#FBE1E4` |
| Claude | `#C46A43` | `#E39470` | — |

- Text on data-colored buttons must be AA (e.g., white on `#1F63A8` = 6.2:1). White on
  `#2E86DE` (3.8:1) or `#E35D6A` (3.5:1) is **not allowed** for text.
- "Planned" or "pending" states never use red/coral text; coral is for the icon only.

### C. Motion tokens (FR-D02)

| Token | Spec | Use |
|---|---|---|
| `spatial.fast` | spring damping 0.6, stiffness 800 | press feedback |
| `spatial.default` | spring 0.8 / 380 | shape morphs, sheets, FAB menu, tile reflow |
| `spatial.slow` | spring 0.8 / 200 | container transforms, shared elements |
| `effects.fast` | spring 1.0 / 3800 | color/opacity on press, label fades |
| `effects.default` | spring 1.0 / 1600 | fades |
| `effects.slow` | spring 1.0 / 800 | theme reveal |
| **`value`** | spring 1.0 / 380 | **rings, bars, numbers — never overshoot** |
| `tween.check` | 160 ms, emphasized decelerate | check-mark draw |
| `tween.fade` | 150 ms, standard | reduce-motion replacement |
| `tween.reveal` | 400 ms, emphasized | theme circular reveal |
| `stagger` | 40 ms, max 6 items | first open of the day only |

- System animator scale 0 → everything instant (Compose snaps). In-app "Reduce motion" →
  spatial animations become `tween.fade`; numbers update without roll.
- Values equal to M3 Expressive's expressive scheme → swapping to `MotionScheme.expressive()`
  later causes no visual change.

### D. Haptic vocabulary (FR-D03)

| Kalil event | Constant | Min API | Fallback below |
|---|---|---|---|
| Saved / completed (on commit) | `CONFIRM` | 30 | `CONTEXT_CLICK` |
| Invalid / impossible | `REJECT` | 30 | `LONG_PRESS` |
| Stepper step | `SEGMENT_TICK` | 34 | `CLOCK_TICK` |
| Chart scrub per day | `SEGMENT_FREQUENT_TICK` | 34 | `TEXT_HANDLE_MOVE` |
| Time picker / fasting edit | `CLOCK_TICK` | 21 | — |
| Capture menu, ring timeline | `LONG_PRESS` | 3 | — |
| Sheet settle, swipe end | `GESTURE_END` | 30 | none |

- Always `View.performHapticFeedback` (Compose `HapticFeedbackType` lacks several).
- Rate limit per type (CONFIRM/REJECT 300 ms; ticks never debounced); respects the system
  setting. Owner's phone (Android 15) supports every primary constant.

### E. Bento layout (FR-D05)
- 2 columns, 16 dp margins, 12 dp gaps; radii from the shape scale (§F).
- **Fixed anchors**: header (with avatar), hero (kcal or fasting variant), NextActionCard,
  anchor row (water tile at the start side, weight + steps stacked at the end side),
  capture FAB (bottom end), bottom nav.
- **One spotlight slot** below the anchor row: workout due, micro-workout, open meal
  window, or latest Claude note — chosen by `TodayLayoutPolicy`.
- Re-layout only on resume (`ON_RESUME`), never while visible or scrolling; animate with
  `animateItem` / `LookaheadScope` using `spatial.default`.
- Bottom content padding = nav + FAB + 16 dp. **No text under floating elements** (FR-D13).
- Font scale ≥ 1.5 → one column, same order (policy input).
- One filled primary button per region (NextActionCard); tiles use tonal or outlined actions.

### F. Shape scale (replaces ad-hoc radii)
`extraSmall 8 · small 12 · medium 16 · large 24 · largeIncreased 28 · extraLarge 32 ·
full (pill)`. Tiles = large (24); hero & NextActionCard = largeIncreased (28); sheets top =
extraLarge (32); chips 12; FAB 24.
Expressive shapes only with meaning: confidence badges (circle / soft-burst / outline +
text), confirm morph (pill → circle). Built with `androidx.graphics:graphics-shapes`.

### G. RTL rules (additions to v1 §11)
- **Rings never mirror** (progress runs clockwise in both directions; matches Compose).
- Time-series charts follow reading direction; story tap zones mirror.
- Signs and numbers are bidi-isolated: `+250`, `−0.6`, `1,310/1,950`; compact numbers are
  localized ("8 אלף" in Hebrew, "8k" in English).
- Directional icons use `autoMirror`.

### H. Typography additions
Bento hero number = displayMedium (45/52); greeting = headlineSmall (24/32); tiles' values
= titleLarge (22/28) or headlineSmall for the anchor water value.

### I. New components
`BentoGrid`, `SpotlightTile`, `FastingHero`, `WaterAnchorTile`, `KalilFabMenu`,
`KalilFloatingToolbar`, `KalilLoadingIndicator`, `ConfirmMorphButton`, `ConfidenceBadge`,
`ThemeSwatch`, `LifeModeSheet`, `StoryPager` + `StoryCard`, `FastingOngoingNotification`
(+ `FastingLiveUpdate` on API 36+), `KalilHaptics`.

Real names in code (search for these):
- `SpotlightTile` → `ui/components/Bento.kt`. `BentoGrid` and `WaterAnchorTile` left with the 1.8 tiles (011 T611;
  removed in 1.9.1, F1-40d).
- `KalilFloatingToolbar`, `ConfidenceBadge` → `ui/components/ReviewV2.kt`. `KalilLoadingIndicator` was never used
  (removed in 1.9.1, F1-40d).
- `ThemeSwatch` → the private `Swatch` in `ui/settings/AppearanceScreen.kt`.
- `StoryPager` + `StoryCard` → `StoryScreen` / `StoryPage` in `ui/story/StoryScreen.kt`.
- `FastingOngoingNotification` + `FastingLiveUpdate` → one class, `FastingOngoing`, in `habits/FastingOngoing.kt`.
- `FastingHero` is not built yet (DR-33); Today reuses `FastingCard`.

### J. Copy additions
Time-of-day greeting; Life-mode copy states exactly what pauses; Weekly Story headline in
plain language first, numbers second; rough-week story is kind and forward-looking.

### K. Celebrations & hidden delights (US-D8 #3–#4, T236–T237)
- **Earned celebrations only** (`Milestones` in `:core`): the first ring closed today, a fast completed as
  planned, the week's workout plan met, a new trend low. Each plays once (stored key), at most one at a
  time (the rest are marked, never queued): ≤ 0.9 s particle burst in theme colors + CONFIRM haptic + a
  short kind line (polite live region). Reduce motion → line + haptic only. Never blocks touches.
- **Hidden delights** (≤ 5, never needed for any function). Current list:
  1. Long-press the kcal ring → "Your day so far": meals and water in time order.

### L. Easy Mode principles (003, binding for every UI change — `specs/003-easy-mode/spec.md`)
- **P1 No guessing.** Every screen answers what is this, what do I do now, what happens next.
- **P2 The app fixes what it can compute** (meal times from wake/sleep, quiet hours, folder) — one-tap fixes.
- **P3 Errors are help:** what happened, where (the field is marked: red outline + icon), the next step as a button;
  no jargon or file paths; numbers carry units and ranges.
- **P4 Never strand him in Settings:** `SystemHandoff` (explain → most specific screen → detect on return →
  confirm); every in-app "go to Settings" opens the exact section (`SettingsRoute(section)`).
- **P5 Visible, not hidden:** no primary function behind long-press or swipe only (the main button opens a
  labelled sheet; long-press **+** = "Snap in Claude" (opens the Claude app) is an extra).
- **P6 Nothing half-set-up is shown as working:** setup cards with the time it takes (Claude). The photo key is
  gone (D-52).
- **P7 One name, one language:** "קליל" everywhere; Hebrew quotes „…“; enforced by `CopyLintTest`.

### M. Logging power principles (004, binding for every UI change — `specs/004-logging-power/spec.md`)
- **P8 Two ways to everything.** Every core action has a visible way (button/menu) and a fast way
  (gesture, chip, notification). Every gesture has a visible alternative and a one-time hint. Each food row
  shows a ⋮ that opens its single-row menu; long-press on a row = selection mode only (G22).
- **P9 Undo, don't ask.** Deletes, moves and edits are undoable from a snackbar (6 s; no timeout while TalkBack
  is on; it names what happened, e.g. "נמחקה ארוחה · 3 פריטים · בטל"). Confirm dialogs only for "delete the
  whole day" / Select all → Delete, with specific labels ("מחק 7 פריטים" / "השאר"), and (007 A-29, the third allowed
  confirm, it guards stored values) the **save clash**: „כבר יש „X“ באוכל שלך — עדכן אותו / שמור כחדש / ביטול“
  („עדכן אותו“ only over his own food of the same shape, D-69).
- **P10 Tap budgets.** Core actions have tap budgets, counted from Today and checked in QA (first-time shape,
  the UI test counts performed actions) like performance budgets:

| Action | Budget |
|---|---|
| Add a recent/favorite food at its usual amount | ≤ 2 |
| Repeat yesterday's meal | ≤ 2 |
| Delete one item | 1 (+ undo) |
| Delete a whole meal | ≤ 3 |
| Change an item's amount (row → item → keypad) | ≤ 3 |
| Move an item to another meal | ≤ 3 |
| Add water (usual cup) | 1 |
| Edit a drink | ≤ 3 |
| Create a custom food from a label | ≤ 8 fields + save |
| Log a bank food never logged before (+ › search › row › add; typing not counted) | ≤ 3 (006) |
| Log a "usual now" food from Add food | ≤ 2 (006) |
| Log a usual chip on Today | 1 (006) |
| Repeat yesterday's meal from Add food | ≤ 2 (006) |
| Quick calories (meal "+" › type › „רשום N קק״ל“) | 2 (007) |
| Not found → manual form open with the name | 2; Log is the 3rd (007) |
| A recipe from Add food | 2; with the filter 3 (007) |
| A manual item from a known food (+ › הזנה ידנית › suggestion › רשום), values filled | 4 (007) |
| Barcode not found → manual entry | 1 after the scan (007) |
| Keep a photo of the meal now (meal chip „צלם לאחר כך“) | 1 + the camera (008) |
| One missing meal as usual / „בערך“ / „לא אכלתי“ from the close-day notification (one meal open) | 1 (008) |
| The rest of the day „לא אכלתי יותר“ from the notification | 1 (008) |
| A missing meal from the close-day sheet (known meal / a size / didn't eat) | 2 (008) |
| A pending photo „בערך“ | 2 (008) |
| Send every pending photo to Claude („שלח הכל ל-Claude“) | 2; one at a time +1 per photo (008) |
| Close the day when everything is answered | 1 more in the sheet (008) |
| Yesterday's missing meal in the morning (card › size) | 2 (008) |

**006 components (food bank, `specs/006-food-bank/`):** Add food lists **עכשיו בדרך כלל** (usual now; row 1 = „כמו
אתמול“), then search results grouped **שלך** → **בסיסי** (≤ 8 bank rows, then „עוד בסיסיים (n)“). Every suggestion row
has ⋮ → „אל תציע“ with a 6 s Undo (P9). Today: under the meal in state NOW, one row of ≤ 3 assist chips (name + kcal,
usual amount on tap, long-press / accessibility action „אל תציע“). A bank food's amount step and My foods form show a
source line („מקור: מאגר התזונה הלאומי…“ / „הערכים שלך“). Settings › מתקדם: „לא מוצעים“ and „נתוני מזון“ (credits).
Since 1.6.0 (007 FR-M20/M21): before typing, Add food shows „עכשיו בדרך כלל“ then one „שלך“ section (★ first, then
recents, ≤ 10, nothing twice); while typing, filter chips „הכל · שלך · ארוחות ומתכונים · בסיסי“ („בסיסי“ uncapped).

- **P11 One job, one tool (D-68, 007).** Map the job before adding or removing a control. Two tools that do the same
  job merge into the better one; a tool with its own job stays; the same job follows the same rules everywhere;
  merging never removes a function and never adds taps. In 1.6.0: one item editor (name autocomplete), one meal picker
  (4 chips + „אחר“ when it is the meal; later steps show „לארוחת X ▾“), one save writer („גם לשמור לאוכל שלי“; ★ only
  pins), one Claude row („צלם ב-Claude | הדבק“), one suggestion source (usual now → Add food, Today, the craving sheet,
  the notification), quick calories typed in the search.

**007 names (FR-M28):** „האוכל שלי“ (My foods) · „מזון“ (food) · „הזנה ידנית“ (Manual entry) · „הוספת מזון“ (Add
food) · „בא לי לנשנש“ (I want a snack) · „כמו אתמול“ (TalkBack „רשום כמו אתמול“) · logging is „רשום“; „שמור“ only for
My foods. `CopyLintTest` bans the old variants.

- **P12 Approximate beats empty (D-70, 008).** Every gap in a day has a one-tap honest answer: *as usual*, *about
  this much* („קלה · רגילה · כבדה“, the kcal always shown), *I didn't eat*, or *a photo for later*. An unknown is never
  counted as zero: an open meal, a pending photo or a partial day never feeds the target maths. Consistency (days with
  something logged) is the measure shown; nothing resets to 0. Never red, never streak-loss words, never compensation
  advice (FR-E72, `CopyLintTest`).

**008 components (`specs/008-no-empty-day/`):** one **close-day sheet** for any logical day (Today's footer row
„לסגור את היום“, the 21:00 notification, the yesterday card, History) — a row per open meal (known meal · three size
chips with kcal · „לא אכלתי“ · „+“), the pending photos with „שלח הכל ל-Claude“, a footer „סגור את היום“ / „סגור כחלקי“
/ „לא אכלתי היום בכלל“ (FASTED is a second, explicit step). The meal chip **„צלם לאחר כך“** (a camera-plus icon, never
the Claude camera) keeps a photo as „ממתין לפרטים“; the launcher's dynamic shortcut „צלם ארוחה“ does the same. The
Today hero **„אתמול חסרים: ערב“** („להשלים“, ⋮ „לא עכשיו“) shows until 12:00 with one kind line (FR-E71); the header's
**consistency chip** „השבוע: 3 מתוך 3“ (neutral, no flame) opens the sheet „ימים עם רישום“ with 8 weekly bars — the
same bars are Progress › Insights' first card (one neutral colour, the number on each bar, no thresholds, no red).

**008 names (FR-E80):** „לסגור את היום“ · „היום סגור“ · „סגור כחלקי“ · „לא אכלתי“ · „כמו בדרך כלל“ · „בערך“ with „קלה
/ רגילה / כבדה“ · „צלם“ (never „צלם ב-Claude“, which stays Claude's) · „ממתין לפרטים“ · „תמונות ממתינות“ · „שלח הכל
ל-Claude“ · „ימים עם רישום“. en: "Close the day" · "Day closed" · "Close as partial" · "I didn't eat" · "As usual" ·
"About" with "Light / Regular / Big" · "Snap" · "Needs details" · "Waiting photos" · "Send all to Claude" · "Days
logged". `CopyLintTest` bans the retired badges („ממתין לניתוח“, „להזנה ידנית“) and the streak copy.

### N. Brand mark (D-65) — superseded by §Q in 1.9.3 (D-99)
The aperture mark (six rounded cream/mint blades, coral centre, brand-green background) is the only brand symbol:
launcher icon, themed (monochrome) icon, every notification's small icon and the quick-settings tile. No text inside it,
no gradients or shadows. Alpha/benchmark builds use the same mark on slate `#3E4C47` and the label "קליל (אלפא)".
Spec, colours and the generator: `docs/brand/archive/README.md` (retired in 1.9.3, 013 T649).

### O. Optional modules and medication support (P13, 009)
- **P13 Optional by default (D-78).** A module is off on a fresh install and after an update, and **invisible while
  off**: no Today card, chip, line, notification channel, What's new item, widget field, Claude data or export field.
  It is found only in Settings › מתקדם › „מודולים נוספים“; turning it on shows one plain statement first. Turning it off
  hides everything and deletes nothing (Undo in the snackbar); „מחק את נתוני הליווי“ is the separate, explicit delete.
- **The red line (FR-RX70/71).** Kalil records what he wrote and never recommends, computes, compares, approves or
  changes a dose, time or frequency; never links a symptom to the medication; never clears exercise; never praises
  eating little. A dose is shown next to „כפי שנרשם“ / "as prescribed"; module screens carry „שאלות על התרופה — לרופא
  או לרוקח“ once. Never "missed" / „פספסת“ — „עוד לא סומן“. `CopyLintTest` holds the bans in both languages.
- **Today's card „התרופה שלי“.** On a dose day while open: the due line (name and time bidi-isolated) and „נלקח“
  (+ the site chips for an injection, the suggested one marked, sites as words); after the answer one line with
  „בטל“ for the rest of the day; 4 h after the due the neutral „עוד לא סומן“ with the leaflet pointer. Other days: the
  collapsed one-line door „התרופה שלי · הבא: חמישי“. Its foot: „איך אתה מרגיש?“, the fluids line after vomiting or
  diarrhea, the low-intake line, and once the week-4 line „4 שבועות עם הליווי — הסיכום לביקור מוכן“ („פתח את
  הסיכום“ · „לא עכשיו“). ⋮ › „מתי לפנות לעזרה“. TalkBack: „התרופה שלי: <name>, היום ב-18:00, לא סומן. כפתור: נלקח“.
- **Chips.** Side effects: one row of symptom chips → a severity step („קל · בינוני · חזק“), 2 taps; the 28-day dots
  use one colour (size = severity) with a text equivalent. Protein: up to 3 chips under Today's ring (his foods first,
  then bank basics marked „מהמאגר“), one tap logs at the usual amount with Undo. Every chip ≥ 48 dp.
- **Care card „מתי לפנות לעזרה“.** The emergency block first (call / go now), then the reasons to call the doctor,
  the sources and the leaflet link. Opens by itself at most once per trigger (severe stomach pain, vomiting).
- **Summary page „סיכום לביקור“.** On the medication screen: range chips (4 · 8 · 12 weeks · since the start), the
  language (the app's by default), optional name and questions, „שתף כ-PDF“ (primary) and „שתף כטקסט“, the line
  „קליל לא שולח כלום — אתה בוחר עם מי לשתף“, then the page itself. The PDF is A4, text (never a bitmap), Rubik,
  RTL in Hebrew with numbers as LTR runs, whole lines per page, the footer and „עמוד X מתוך Y“ on every page. Files
  live only in `cache/summary/` (swept after 24 h and on off).
- **Medical tasks „משימות רפואיות“.** Kind chips → optional title/date/reminder/repeat → „הוסף“ (2 taps undated); rows
  sorted dated → undated → done (last 10), „בוצע“ with Undo, „פתח שוב“.

| Action (module on) | Budget |
|---|---|
| Mark today's dose taken from Today (pill / injection with the suggested site) | 1 |
| A side effect from Today (feel › symptom › severity) | 3 |
| A medical task without a date | 2 |
| Mark a task done | 1 (+ undo) |
| From the medication screen to the PDF share sheet | ≤ 3 |
| Log a protein chip | 1 (+ undo) |

### P. Calm home and safe changes (P14, 011)
- **P14 Home summarizes, areas edit, every change can be reversed (D-86).** Home (Today) shows a hero, one
  `AreaCard` per area, the next-step card, one status line and the day footer. It never holds an entry list, a
  delete, a ⋮ or selection mode. Editing lives in the areas (Food, Water, Weight, Movement, Medication). Every
  user-visible write is journaled and can be reversed from the change bar or the changes sheet for 30 days.
- **No destructive gestures.** No `SwipeToDismissBox` (or any swipe) that deletes, anywhere in `ui/` (lint/test guard).
  Delete = the editor's „מחק“ (text button in `error` colour, no dialog) or selection mode, then Undo in the bar.
  Horizontal swipe changes the day only on the Food day header, never on rows.
- **A closed day locks food (D-94).** On a closed day Food shows „היום סגור ✓ · פתח מחדש“ (a tonal row, 48 dp, one
  tap, journaled) in place of „+ הוסף“; a row's ⋮ offers only „פתח מחדש כדי לערוך“ and „העתק להיום“ (no „העתק להיום“
  when the closed day is today). Food from outside asks „‹יום› סגור. לפתוח אותו ולהוסיף?“ (AlertDialog, confirm
  first; F1-37, 1.9.1: the question always names its day, e.g. „יום שבת · 7.11 סגור. לפתוח אותו ולהוסיף?“).
  Plain water stays open; a drink with calories locks like food.
- **Home order (as of 1.9.3):** the backup banner, the sleep line (012), the coach mark, „מה זז“, then the one-time
  safety card (013 FR-C03, A-32, DS-7 — shown only after „מה זז“ is done, today only, ✕ dismisses it for good), then
  the hero, the area cards, the next-step card, the status line and the day footer. One card at a time.
- **`AreaCard`** (`ui/components/AreaCard.kt`): `surfaceContainerLow`, shape `large` (Part A §F), 16 dp padding,
  min height 72 dp; a 40 dp icon tile tinted with the area's data colour (Part A §B: calories for Food, water,
  movement; weight = `primary`; medication = `tertiary`), then title (`titleSmall`) over a one-line summary
  (`bodyMedium`, `onSurfaceVariant`, numbers tabular), and at the end one quick-action pill (`FilledTonalButton`,
  height 40 dp inside a 48 dp target). All cards have equal visual weight; there is no "featured" card. The whole
  card opens the area (ripple); the pill is a separate target. TalkBack: card = one merged node + the pill as a
  second node. Shared-element transition card → area title (Part A §C `emphasized`, 300 ms), crossfade when
  animations are off. Built as (011 drift D11-13): `surfaceContainer` and a `titleMedium` title (one step stronger,
  so the card reads on the `surface` home in both themes); the shared-element transition is not built in 1.9.0 — the
  areas use the app's standard screen transition (deferred in 011 tasks T611, 1.9.2).
  *Amended in 1.9.4 (014 FR-V20/V50, drift D14-08): home's area cards became the 2×2 `AreaTile`s; tile → area is a
  shared container (`kalilShared(…, area = true)`, `AREA_CONTENT_MILLIS` 250 on the design-system token, question
  #50); reduce motion → the route's fade.*
- **`ChangeBar`** (`ui/changes/ChangeBar.kt`): a docked contextual bar, **not a Snackbar** (no `SnackbarHost`, no
  snackbar look; design-research C1). It lives in the Scaffold `bottomBar` slot together with the navigation bar
  (content padding and the FAB lift come for free), full width with no side margins, `surfaceContainerHighest` /
  `onSurface`, top corners `large`, a hairline `outlineVariant` top edge, min height 56 dp. The stack (bar + nav)
  stays ≤ 120 dp + the gesture inset, and neither hides on scroll. The leading icon is by
  kind (add ＋, delete 🗑 outline, edit ✎, move ⇄, revert ↺). The sentence (`bodyMedium`, max 2 lines, never
  ellipsized; the source as a second `labelMedium` line), then **at most two** text actions (C2):
  „בטל“ (or, after an undo, the effect verb „מחק שוב“ / „הוסף שוב“; never both) in `primary`, „שינויים (n)“, and an ✕ icon button (48 dp, label „סגור הודעה“). At 200 % font
  the actions wrap to a second row. It enters with a slide up + fade (`standard`, 200 ms) and leaves with a fade.
  It never times out. It is a polite live region. Lists get bottom padding = bar height + 8 dp.
  *Amended in 1.9.4 (014 FR-V10, drift D14-08): the bar floats with 16 dp gutters over the floating nav pill
  (`LocalChangeBarFloats` in `KalilScaffold`), not docked full width; same sentence, actions and rules.*
- **Restored-row highlight.** After a revert or a "+" in the tray, the affected rows scroll into view and get a
  `primaryContainer` tint at 40 % that fades over 2 s. With animations off it is a static tint for 2 s. Built as
  (D11-13): the 1.4 DR-35 "just logged" highlight is reused (`Modifier.highlighted`, `secondaryContainer`, the motion
  fade), so a restored row and a new row look the same.
- **`MealTray`** (`ui/add/MealTray.kt`): bottom-docked in the add flow in place of the navigation bar (C3),
  `secondaryContainer`, shape `large` top corners, 56 dp. It shows „<meal>: n פריטים · kcal“ and a filled „סיום“
  button; the last change of the flow shows as a second line with „בטל“ (the change bar is not stacked on it). Tap expands it to a list of the
  items added in this flow, each with an ✕ (a journaled delete). The row "+" (`IconButton`, 48 dp) turns into ✓
  for 1 s with `HapticFeedbackType.Confirm` (Part A §D).
  **Built in 1.9.2 (012 T630, FR-W60…W63, A-32):** a tap on an item edits it (one tap from the expanded tray, a
  `Role.Button` row with the click label „ערוך“): a one-item entry opens the item editor of Food's one edit sheet, a
  multi-item entry the meal editor; both close back onto the tray. The ✕ stays.
  *Amended in 1.9.4 (014 FR-V31): a floating 64 dp pill (corner full, ink) above the content instead of docked; logic
  unchanged — each „+“ saves at once and „סיום“ only closes the flow (§R).*
  **Built in 1.9.4 (014 T674):** the tray floats 16 dp from the sides and above the keyboard / navigation bar
  (`ime ∪ navigationBars` insets), at least 64 dp tall, corner 32, `primary` ink with `onPrimary` text and shadow 6;
  „סיום“ is a mint `primaryContainer` button; the meal line (`tray_line`, Hebrew „שני פריטים“ for two), the last
  change with „בטל“, „סרוק עוד“, the expand list and tap-to-edit are unchanged. Add itself is the `AddFoodDest` route
  drawn as a sheet (45 % scrim, top corners 32, 70 dp below the status bar, a 40×5 handle, „מה אכלת?“ heading and ✕
  = „סיום“; no navigation bar). Under the field: the two 64 dp way tiles (corner 22: „צלם ב-Claude“ ink, „הדבק“ lit
  after a Claude visit), then „הזן ידנית“, „האוכל שלי“ and „צלם לאחר כך“ (A-37, today's flow only). A row's „+“ is
  a 40 dp `food.track` circle that turns `food.button` with ✓ once added (TalkBack state „נוסף“); the typed part of
  a result's name is underlined in the food text tone.
- **„סרוק עוד“** (012 FR-W62, `MealTray.ScanMore`): after a barcode log of the flow, a `FilledTonalButton`
  (QrCodeScanner icon, 48 dp, full width) is the tray's first line, above the meal line, for 10 s — the timer only
  (another tray action leaves it); with TalkBack on it never times out (WCAG 2.2.1). It opens the scanner again.
- **Field scan icon** (012 FR-W61, A-31): Add food's search field ends with an `IconButton` (`QrCodeScanner`, label
  „סריקת ברקוד“, 40 dp icon in a 48 dp target; right in English, left in Hebrew). Add food's „ברקוד“ method button is
  gone; Food's "+" sheet keeps „ברקוד“ (P8 second way).
- **Food item rows** (012 FR-W50…W54, T629): a counted meal of 2+ items shows one row per item (keyed by item id, same
  row language as entry rows) under a group label: `labelMedium`, `onSurfaceVariant`, „מ-Claude · 13:06“ /
  „הועתק · …“ / a My-foods meal's name / the time only, each part bidi-isolated. TalkBack reads the label, then each
  item as one sentence („חומוס, 180 קלוריות, מ-Claude“). A one-item meal and a waiting photo keep the entry row.
- **Home sleep line** (012 FR-W34, `ui/today/SleepLineCard.kt`): one quiet line under the header, below the backup
  banner and above the hero — `surfaceContainerHigh`, shape `large`, a decorative `Rounded.Bedtime` 20 dp icon
  (`onSurfaceVariant`), `bodyMedium` text with the time as one LTR run, ✕ „הסתר להיום“ in a 48 dp target. Not the
  mockup's warm tint: the surface tone is calmer and works in both themes. Never a notification, never a number to fix.
- **Watch mark** (012 FR-W12, `ui/movement/WorkoutsCard.kt`): an imported workout row shows `Outlined.Watch` 16 dp
  (decorative) + „מהשעון“ after its duration and its start time after the date (`day_and_time`); TalkBack reads the
  row as one sentence („ריצה, 32 דקות, 5.1 ק״מ, מהשעון“). Typed rows look as before.
- **`CorruptDataScreen`** (012 FR-W71, `ui/corrupt/`): NewerDataScreen's layout — `headlineSmall` heading, body, a
  filled restore button (56 dp; disabled with its reason in `onSurfaceVariant`: no folder / no backup from before),
  an outlined „שתף עותק לבדיקה“ shown only when the kept copy holds no medication data, behind a confirm dialog
  (T634 R-1), and a text button „התחל מחדש“ with its own confirm. Result lines are polite live regions.
- **`ChangesSheet`** (`ui/changes/ChangesSheet.kt`): `ModalBottomSheet` (predictive back built in; drag handle
  32×4 dp in a 48 dp target; top corners 28 dp), day chips +
  filter chips (`FilterChip`), rows = time (`labelMedium`, tabular) · sentence · source line · `TextButton` „בטל“.
  Reverted originals show „בוטל ב-HH:MM“ in `onSurfaceVariant`; nothing is struck through (it reads as an error).
- **Bottom bar:** M3 `ShortNavigationBar` (64 dp, `EqualWeight`), 4 items: Today · Food · Progress · More, filled
  icons when selected, labels always shown. The Claude unread badge is a small dot on More (no number). It is hidden in
  the add flow, where the meal tray takes its slot.
  *Replaced in 1.9.4 by the floating pill nav (§R, D-105): same four items and routes, it never hides, and the
  Claude dot stays on More.*
- **One primary action per screen (C5).** Food has the FAB (56 dp, bottom-end = bottom-left in Hebrew) as its only
  filled primary. **Today has no FAB** (FR-H05): it would cover the end-side pill of the card behind it and duplicate the
  Food card's „+ הוסף“; there the next-step button and every card pill are `FilledTonalButton`.
  *Amended in 1.9.4 by D-109: the 64 dp „+“ FAB is part of the frame on all four tabs, Today included (tap = the
  „+“ sheet, long-press = the Claude camera). It belongs to the frame, not the screen; Today's own primary action stays
  the next-step card, and screen padding keeps every card pill clear of the FAB. As built (T664): `KalilScaffold`
  draws the „+“ beside the floating pill; each tab hands the frame its capture (`FrameFab`: Today and Food for the day on
  screen with the FT3-05 / F-D94 / selection hide rules, Progress and More for today through the day-lock ask, A-18);
  the bottom stack sits below the content (Scaffold measures it), so no screen keeps a FAB lane (Food's footer and
  snackbar lost theirs). At font scale ≥ 1.5 the „+“ sits above the pill at the end side and the pill takes the whole
  width, so the selected tab's name stays on one line (BUG-133).*
- **Motion and theme (material3 ≥ 1.5, design-research).** `MaterialExpressiveTheme` with the Kalil color scheme
  (dynamic color stays off by default) and `MotionScheme.standard()`, never `expressive()`: calm screens don't
  bounce. Shape morphing and wavy indicators are not used for data; the hero ring stays a custom Canvas with
  progress semantics, clockwise in both directions. Undo/redo icons use `Icons.AutoMirrored`.
  *Amended in 1.9.4 (D-105): `MotionScheme.expressive()` for controls (FAB, sheets, chips, the bubble, the tray);
  data marks — rings, bars, lines, counts — still never bounce (damping 1.0, §R).*
- **Contrast and text rules (011 design review, `docs/reviews/2026-12-03_011-design-review.md`).**
  - Data tones from Part A §B are for **graphics**. Numbers and words in a data colour use the text tone: calories
    light `#A85B17` (dark `#F2A766`), protein `#6346E0` (dark `#B4A0FF`), water `#1F63A8` (dark `#7DB8F5`).
  - The light-theme calorie ring track becomes `#F8EEE5`, so the arc reaches 3:1 against it.
  - Borders that are the only edge of an input, chip or tappable line use `outline` (light `#74827A`, dark
    `#8C9A92`); `outlineVariant` is for dividers only.
  - A "label value" pair („ביניים 150“, „מתוך 2,100“) never breaks across lines (NBSP or one `Text` span).
  - From font scale ≥ 1.5 the hero stacks: ring on top, figures below. Nothing is ellipsized at 200 %.
- **Lists:** Food rows, add-flow rows, More rows and the area cards share one segmented-list language (outer corners
  24 dp, or 20 dp inside a meal; inner corners 6 dp; 3 dp gaps; `surfaceContainerLow`).
- **RTL:** ‹ › day arrows and the bar's ✕ mirror; numbers and food names are bidi-isolated (P7); the tray's text
  starts at the start side and „סיום“ is at the end side.
- **Signed numbers (1.9.1, F1-52, drift D191-13):** in a right-to-left locale a signed value („-0.4“, „+1.2“) is one
  LTR run with an LRM before its sign, inside the isolate: LRI + LRM + text + PDI (`signedLtr` / `signedRun` in
  `ui/components/Format.kt`), so it never reads „0.4-“ even where a renderer ignores the isolate. Unsigned runs keep
  `ltrRun` (LRI…PDI). This refines §G "signs and numbers are bidi-isolated".
- **Large text stacks (1.9.1, F1-46…F1-54, drift D191-13):** at a font scale ≥ 1.5× (`STACK_FONT_SCALE`) the one-row
  layouts stack: the AreaCard pill goes under its text, the „שינויים“ row's button under its sentence, EntryRow's kcal
  under the name (no empty thumb), and home's header row; the hero caption wraps up to 3 lines. Nothing is cut at 200 %.
- **Tap budgets (P10, 011):**

| Job | Taps |
|---|---|
| Log the usual for the current meal from home | 1 |
| Log a known food from home via the Food card „+ הוסף“ | 2 |
| A 4-item meal | ≤ 9 |
| A cup of water from home | 1 |
| Weigh-in from home | ≤ 2 |
| See what I ate today | 1 (Food tab) |
| Undo the last change (any tab) | 1 |
| Undo an older change today | 2 |
| Find yesterday's lunch | ≤ 3 |
| Restore an item deleted yesterday | ≤ 4 |
| Delete one food (Food › row › „מחק“) | 2 |

### Q. The Kalil bubble (P16, 013, D-99/D-100)
- **P16 Calm brand, colourful data.** The brand colours are ink `#0F3B30`, cream `#F4EFE3` and mint `#9BE3C3`. Only the default „קליל“ theme takes them (dark: surface `#0B1714`, primary mint). Mint is never used for text on cream. Every other colour belongs to data and stays as in Part A.
- **Mark:** the bubble, from the ChatGPT files in `docs/brand/bubble/chatgpt/`. It serves as the launcher icon (adaptive: foreground, ink-gradient background and monochrome), the notification glyph `ic_stat_kalil` (medication notifications use the plain glyph `ic_stat_plain`, without a face), and the splash (ink background, one blink in the first frame).
- **Wordmark and tagline:** „קליל“ / "Kalil" in Rubik ExtraBold. The tagline „קליל. ושבע.“ appears only on the welcome, onboarding and About.
- **`KalilBubble(kind, size)`:** sizes are SMALL 40 dp (area header, at the title's start), MEDIUM 72 dp (sheets, cards) and LARGE 160 dp (empty states, onboarding, recovery). The idle float is ±2 % over 3 s, with a soft pulse for GLOW. Nothing moves under reduce-motion, off-screen or in the background. It is decorative unless it carries a state.
- **Outline (DS-2, BUG-131):** on light surfaces `KalilBubble` draws a 1 dp ink outline at 12 % alpha from the picture's own silhouette, so the cream bubble never melts into the cream surface. None in dark.
- **`BubbleTitle` (PT-10):** the one way to put a bubble beside a title — SMALL in area headers, MEDIUM in the close-day and photo sheets, 12 dp gap, the title keeps its own semantics.
- **Sizes as built:** LARGE for onboarding, recovery screens and most empty states; the empty Food day uses FOOD **MEDIUM** (A-3: a list item after the meals with 48 dp above and below, away from the day's kcal).
  *Amended in 1.9.4 (014 FR-V12/V41, D-104):* sizes are SMALL 40, **HEADER 56**, MEDIUM 72, LARGE 160. The empty Food day takes LARGE 160 and drops the header bubble while it shows. The headers of Food, Weight and Progress carry a bubble (013 #7 / A-3 superseded, with 24 dp gaps to the numbers); `T645BubblePlacementTest` rows change with D-104 named. As built (T665): `ScreenHeader` on Today, Food, Progress and More (bubble at the start; the band from `:core` `BubbleMoods`, companion Today/Food FOOD, Progress PROGRESS, More SETTINGS), `AreaScaffold` with the area's kind at the end; Food's gap is 36 dp, because at 24 the bubble sat 40 dp from the day's kcal (the 48 dp rule wins).
- **Never:** next to (same row, or within 48 dp of) a calorie, weight, protein or BMI number; on Today's home cards (one exception: SICK_DAY / BREAK MEDIUM replaces the icon of Today's CALM hero while that life mode is on — Travel keeps the normal hero, and with the medication module showing anything on Today there is none, A-21); on medication screens or notifications; on the safety check or its home card (A-36); twice on one screen; with a sad or angry face.
- **The one exception (A-22, as built DS-8):** About › „על המותג“ shows the eight moods (WELCOME, MORNING, NICE_JOB, NUDGE, OOPS, CLOSED, GLOW, SLEEPY) at MEDIUM 72 dp in one row that scrolls sideways — no float, no pulse, decorative, no number on that page.
- **The safety check (013 FR-C03):** no bubble (A-36); `SecureWindow` (`FLAG_SECURE`) while it shows, so Recents keeps no snapshot (R-9); the home card is a quiet card with a tonal „להתחיל“ and ✕ (DS-7); an accepted offer shows "label: before → after" rows and „היעד עודכן ✓“ with an in-screen „בטל“ (DS-13, A-2).
- **About (013 FR-I01):** „מה זה קליל“ carries WELCOME LARGE with the wordmark and tagline; „איך קליל מחשב“ has no bubble (his numbers). The „איך זה מחושב?“ links are 48 dp text buttons, never icons.
- **Header bubble (1.9.4, D-104, amends D-100):** one 56 dp bubble (`BubbleSize.HEADER`) in the shared header of Today, Food, Progress, More and the area screens. It reacts to actions and time only, never to values (§R).

### R. A professional tool with a face (P17, 014, D-103…D-110)
- **P17 one colour per area, data you can read.** Spec: `specs/014-pro-redesign/` (spec, plan, ux-flows, copy, mockups.html, screens/).
- **Area roles:** `KalilAreaColors` (accent, container, onContainer, track, **text, button, onButton**) in light and dark, the same in every theme. Values are in plan §1.1. It replaces the per-area fields of `KalilDataColors`; the notification resources `colors.xml` `data_*` carry the same light accents (test).
  - Light accents: food `#B5631C`, water `#1D6FC2`, weight `#1E7A5A`, movement `#D9475A`, fasting `#4C5FD5`.
  - **Text tones** (numbers and words in an area colour; also the light button fill under white text): food `#9A5214`, water `#1A63AD`, weight `#1A6E51`, movement `#B8323F`, fasting `#4354C4`. In dark the text tone is the dark accent and buttons carry ink `#0F3B30` text.
  - Contrast (measured 2026-12-07): text on cream and on its container ≥ 4.6:1; onButton on the button ≥ 5.8:1; accent marks ≥ 3:1 against the surface and the container.
  - Area colour is never the only channel: the name and icon are always shown, and no chart plots two areas.
  - Dark macros: protein `#A07CFF`, carbs `#2FA8C8`, fat `#BE9220`.
  - Warnings (a broken backup: `BackupAge.broken` — no folder, a failed run or stale — the same rule as Today) use the existing `BackupBanner` style, never an area colour.
- **Shapes:** small 12, input 16, FAB 22, **card and tile 28**, sheet 32, hero media 40, and pills full. No shadows except the floating nav, the FAB, the sheets and the change bar.
- **Type:** display 56/800, hero number 40/800 (proportional figures), screen title 26/800, card title 20/700, axis 12 (tabular). **Minimum 12 everywhere.**
- **Touch:** 48 dp targets everywhere; a 44 visual sits inside a 48 target.
- **Motion:** `MotionScheme.expressive()` for controls.
  - **Data never bounces:** rings, bars, lines and counting numbers use damping 1.0 (`KalilMotion.value()`; no `dataSpatial` token, A-30) or a tween.
  - Tokens: spatial fast 350 / default 500 / slow 650 ms; `ringFill` (no bounce); `stagger` 40 ms (cap 6); `countUp` 600–900 ms `EaseOutCubic`; effects 150–300 ms.
  - Reduce motion: fades or nothing.
  - Nothing animates off-screen or in the background.
- **The frame:**
  - a floating pill nav (64, 16 from the bottom; theme colours: `primary` container, `primaryContainer` selected pill, `onPrimary` labels). **It never hides.** At font scale ≥ 1.5, unselected items are icon-only. The Claude dot is on More;
  - a 64 „+“ FAB (`primaryContainer`: mint in „קליל“, corner 22) on the four tabs (D-109): tap = the „+“ sheet in the 1.9.3 order, long-press = snap in Claude; on Food and Today it captures for the day on screen and hides on a day ahead, a closed day and in selection mode; on Progress and More it captures for today. The nav is absent in the add flow;
  - the change bar floats directly above the nav, and the screen padding is the measured stack height.
- **Header:** `ScreenHeader` (built on `AreaScaffold` + `BubbleTitle`) with the 56 bubble at the start side (area screens: at the end). Today's header keeps ‹ ›, 📅 and ⋮ (avatar menu, settings, rings legend); the week chip moves into the hero. The bubble follows time bands from `dayStartHour` and the tab's companion; the greeting text stays `Greeting.forHour`. The bubble is dropped on medication routes, with the low-intake line, beside another bubble, or when it would come within 48 dp of a number.
- **The save moment** (per write kind, 014 FR-V40): FAB `+` → ✓, the bubble hops (NICE_JOB 1.8 s), the numbers count up, the change bar. One haptic CONFIRM per save (never a second one after `ConfirmMorphButton`). Inside Add: the row ✓ and the tray pulse.
- **Charts:** one `KalilChart`.
  - The readout above the plot (no floating tooltip); ranges week · month · 3 months · year.
  - **LTR in both languages: time left → right, today on the right** (keeps 003 R-02). The value axis is on the right with 3–4 round ticks at 12 sp; a hairline solid grid; a goal line 1.5 at ink 55 % with its value bold on the axis (today's target).
  - Bars ≤ 24 wide, 4 rounded top, from 0. Today, partial days and pending photos at 45 %; a FASTED day is a real 0; an unlogged day is a grey dot; over target in the same colour.
  - Tap or drag to read, with `SEGMENT_FREQUENT_TICK` per day; ←/→ older/newer; „⤢“ opens the full view (from the end side) with a table.
  - Never: a dashed grid, a second axis, two areas in one chart, a bouncing mark.
- **Today's order is 1.9.3's** (header, backup, sleep line, „מה זז“, safety card, hero, next step, spotlight, coach cards, areas, med, status, footer); the hero is RING, FASTING or CALM (`TodayLayoutPolicy.Hero`). „מה זז“ › „הראה לי“ starts a three-step walk that writes nothing (FR-V51).
- **Area screens:** one family. Header (back, title, bubble at the end) → hero in the area container → chart → list → one primary pill action (Water: none — his cups are the actions, question #37). Fasting has its own area (`FastingDest`, D-110).
- **As built in 1.9.4 (T688; `ops/questions.md` v1.9.4 answers "assumed, to confirm"):**
  - one bubble per screen also with sheets: a sheet that shows its own bubble (close day, the craving wait, the photo source) hides the screen's bubble while it is open, keeping its place (`LocalSheetBubbles`, BUG-164);
  - the water tile's „+N“ plays the light SEGMENT_TICK of the 1.9.3 pill, not CONFIRM (#18);
  - tile → area: the shared container on the design-system token (`AREA_CONTENT_MILLIS` 250), not 500 ms (#50);
  - Progress keeps one range per topic in memory; weight opens on a month (#35);
  - the weight chart shows its goal line only when the goal is within 5 kg of the plotted weights (#62);
  - chart draw-in: one value spring for the bars' stagger and the line (A-12's per-column `ExtraStore` and clip reveal left for later, #61); only entering or a new range/topic grows — a saved value moves its own bar (BUG-162);
  - full-view tiles on 3 months and a year count and average **days** (BUG-161); weight on those ranges is labelled at week / month starts (BUG-163); the goal line on bucketed ranges is today's target (BUG-170).

### S. Charts you can read, analysis you can trust (P18, 015, D-111…D-118)
- **P18 every number shows how it was made.** Spec: `specs/015-data-charts/` (spec, plan, gaps, ux-flows, copy, mockups.html, screens/before + after).
- **Charts (amends §R where named):** card plot 220 dp, full view 300 dp (landscape: the rest of the height); guidelines `outlineVariant` at 50 % with the base line at 100 %, never a guideline within 8 dp of the goal line; the unit (12 sp, muted) over the value axis; up to 5 ticks in the full view; a ±10 % band on calories only (food container at 60 %); a crosshair on every topic; lowest/highest from logged days.
- **Dashed lines:** §R's "never a dashed grid" stands. The only dashed mark is data: the estimated burn (food text tone, 1.5 dp, 4/4) in the Calories full view.
- **Two measures:** stacked charts with one time axis and one crosshair (D-114), never a second axis.
- **Zoom:** full view only (D-115); fit = 1.9.4 gestures; zoomed = drag pans, long-press scrubs, „הכל“ (or its TalkBack action, or a range change) returns. As built there is no double-tap: a tap always selects at once (A-56, questions v1.9.6 #7).
- **The pair (1.9.6):** „קלוריות ומשקל יחד“ — calories (200 dp, goal line, no band) over weight (160 dp), the same value-axis width so the days line up, one selection, one readout, one `ChartWindow`. In the Weight full view after the tiles; in the Calories full view after the split.
- **Every chart, everywhere (1.9.6):** quick exercises are `KalilChart(MICRO)` (no goal, counts) in the workouts card; `WeekSparkline` draws today on the right in both languages (R-02); every card chart speaks its summary (topic, range, average, lowest, highest, latest, target — MICRO and goal-less charts without the target) and offers „פתח את הטבלה“ as a TalkBack action. The full list of what moved: `specs/015-data-charts/function-table.md`.
- **Derived numbers** (pace, date, comparison, gap): signed with U+2212, no colour for direction, „איך חישבתי“ beside them, a kind line instead of a number when data is thin.

### T. The medication area (P19, 016, D-119…D-127)
- **P19 one weekly job on top; Kalil counts and reminds, the leaflet decides.** Spec: `specs/016-medication-area/` (spec, plan, gaps, screen-map, ux-flows, copy, screens/, prototype.html).
- **Area colour berry** (`AreaRoles.med`, D-124): light accent `#A23670`, container `#F7DCEC` (was `#F7DCE8`: 18.7° from Movement's container; A-19 moved it toward violet to 27.6°, T730a), onContainer `#5E1A40`, track `#EEC3D7`, text `#8A1E58`, button `#A23670`/onButton `#FFFFFF`; dark accent `#F29BC9`, container `#3A1A2D`, onContainer `#FFD9EC`, track `#5A2645`, text `#F29BC9`, button `#F29BC9`/onButton `#3A0E26` (measured at T730; a failing tone moves and is logged here). Same in every theme; never on notifications.
- **No bubble** anywhere in the module (013 placement map stands; D-104 excludes medication).
- **The area:** header (back, „טיפול תרופתי“, subtitle name · dose · day time, 🕒, ⋮) → hero in the med container (two columns: text | week ring; an `ext` row for the site chip and secondary buttons; the ring drops under the text at ≥ 150 % font) → other medications as rows → supply / low-intake lines only when due → one chart card (tabs „רמה משוערת“ · „משקל לפי מינון“) → three rows (feel, knowledge, tools) → one bottom pill whose label follows the state.
- **The week ring (as built):** 7 arcs with a 16° gap, 118 dp (hero) / 64 dp (More tile), stroke 10/6 dp, the track drawn under every arc and the accent only on a filled one (an empty arc has no accent pixel, no cap — `F91RingTest`), a 40 ms stagger, no overshoot; the centre is one centred block („יום“ small, the number large, „מתוך 7“ small), inside the stroke's inner edge in he/en at 100–200 %.
- **`MedColors { }` (design review DS-1/DS-2, T736):** every module surface outside the area's own composables (summary, level hint, help and care cards, tasks, reminders, Tools) runs inside `MedColors`, which maps `primary` / `primaryContainer` / `secondaryContainer` to the berry roles — so a Material default (a switch, a filled chip, a text button) is berry, never the theme's primary.
- **Chips with a choice** (form, summary): the selected chip shows a ✓ (`chosenMark`) and a 1.5 dp accent border, not only a fill (DS-4; never colour alone, D-108).
- **Daily dots:** TAKEN filled, SKIPPED a ring, a day not marked a track-coloured dot — never an empty gap (DS-10).
- **Dose bands on the weight chart:** the band container fill plus a 1 dp accent hairline at each dose change; the band's label draws only when it fits its band (DS-6). Without bands the chart is the 1.9.6 chart, pixel for pixel (F94 E2).
- **The help card (Hebrew):** „חייג 101“ is a filled button inside the „מיד“ block, under its lines (DS-5); English has no dial (A-14).
- **The site grid replaces any body drawing:** rows בטן / ירך (+ זרוע when on), columns ימין / שמאל, ≥ 60 dp, „מוצע“ preselected, „בשבוע שעבר“ shown.
- **Signed numbers** (change since start, per dose period) go through `signedRun`: the minus sits on the left in Hebrew.
- **Notifications:** `medication` (High) for the dose and the follow-up, `medication_quiet` (Low) for the evening notice; `ic_stat_plain`, `VISIBILITY_PRIVATE`, public text „תזכורת מקליל“.

## Part B — v1 base (001; still binding unless Part A overrides it)

### 1. Design principles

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

### 2. Inspiration — only the good parts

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

### 3. Color

Brand color is fixed (no Material You dynamic color by default — the data colors must be
stable to be learnable). Themes are Kalil + 4 curated themes (002, Part A §A); there is no
wallpaper (dynamic) color option.

#### 3.1 Brand & scheme seeds
*Superseded for the Kalil theme by Part A §A / §Q (013, 1.9.3: ink / cream / mint / night, generated by
`android/tools/gen-colors.mjs`). The table below is the 001 history; the tertiary and error rules still hold.*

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

#### 3.2 Data-viz colors (semantic, identical meaning everywhere)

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

#### 3.3 Theme
Light and dark, default **follow system**. Dark theme uses M3 dark surfaces (not pure
black) for comfortable night use; OLED "true black" is an optional toggle.

### 4. Typography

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

### 5. Shape, spacing, elevation

- 8 dp spacing grid (4 dp for tight internal gaps). Screen side margin 16 dp.
- Corner radius: cards 24 dp, buttons full-pill, chips 12 dp, bottom sheets 28 dp top.
- Elevation: flat tonal surfaces (M3 surface containers) — no heavy shadows.
- Touch targets ≥ 48 dp.

### 6. Iconography & imagery

- Material Symbols **Rounded**, weight 400, filled for selected nav items.
- Directional icons mirror in RTL (back, next, progress arrows); clocks, play/pause,
  checkmarks, and the camera never mirror.
- Meal photos shown as rounded 16 dp thumbnails; no stock imagery, no mascots in MVP.

### 7. Motion & haptics

- M3 Expressive spring motion for rings, progress, FAB menu and sheet transitions.
- Ring fills animate 600 ms spring after any log; counters roll to the new number.
- Celebrations (subtle confetti burst ≤ 1 s + success haptic) only at real milestones:
  a ring closes for the first time that day, fast completed, weekly workout plan met,
  new trend low. Never more than once per milestone.
- Haptics: light tick on log, success pattern on milestones, none on errors.
- Respect "Remove animations" system setting (reduce to fades).

### 8. Components (build once in `ui/components/`)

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
| `TrendChart` | Weight daily points + trend line (Vico), range chips 2W/1M/3M/All. In code: `WeightChart` inside `ui/progress/ProgressScreen.kt` |
| `StreakChip` | Flame + count + freeze indicator |
| `CaptureFab` | Expressive FAB: tap = the labelled logging sheet, 8 rows since 1.6.0 (Snap in Claude \| Paste as one split row `ClaudeSplitRow`, Add food, Barcode, Manual entry, I want a snack, Water, Weight, Workout); long-press = Snap in Claude (D-52) |
| `EmptyState` | Friendly empty states with one clear action; since 1.9.3 an optional LARGE bubble (`bubble: BubbleKind?`, §Q, A-35) |

### 9. Voice & copy (English default, Hebrew)

- Examples in this document are in Hebrew for the owner; every string ships in
  **English (default) and Hebrew**. English: second person, warm, short, sentence case.
  Hebrew: second person, masculine forms (the owner). Numbers with units.
- Tell what to do next: "נשארו 820 קק״ל — ארוחת ערב טובה תהיה ~600".
- Over target: "היום יצא מעל היעד ב-150. מחר ממשיכים 💪" — no guilt.
- Notifications: title ≤ 40 chars, body ≤ 90 chars, one verb-led action.
- Emojis: max one, at the start of notification titles only; none in data screens.
- Detailed rules: `docs/copy-guidelines.md`.

### 10. Notifications design

The ids below are the real ones in the code (DR-B09, 2026-11-09). An id is fixed once created on a device —
renaming one would reset the owner's settings for it — so new needs get a new id.

| Channel (id) | Name (EN) | Importance | Actions | Style |
|---|---|---|---|---|
| `water` | Water | Default | +250 · +500 | Standard; progress text "1,250/2,500" |
| `meals` | Meals | Default | 📷 Snap · Later; 008 close-day (21:00, one per evening): the known meal or „רגילה“ (one meal open), „לא אכלתי יותר“, „אחר כך“ — or the sheet on tap; an answer shows Undo for 10 min | Standard |
| `weigh` | Weigh-in | Low | Log weight (inline reply number) | Standard |
| `fasting` | Fasting | High at window open/close | — (tap opens Kalil) | Standard |
| `fasting_live` | Fast in progress | Low (ongoing) | End fast · +water | Chronometer (live countdown) / Live Update |
| `craving` | Snack timer | High | — (tap opens Kalil) | Standard (the 10-minute craving timer) |
| `movement` | Workouts and walks | Default | Done · Later | Standard — planned workout, 19:00 nudge, walk reminder (only when behind the step pace, DR-06) |
| `micro` | Quick exercises | Default (a first-time `micro` copies the owner's `movement` setting) | Done · Later · Skip | Standard |
| `claude` | Claude messages | Default | Per message (Accept, quick replies) | BigText / meal BigPicture |
| `summary` | Claude daily summary | Default | Open | Inbox style (rows per metric) |
| `weekly` | Weekly review | Default | — (tap opens Kalil) | Standard (Sunday review / Weekly Story) |
| `target` | Weekly target | Default | — (tap opens Kalil) | Standard (the new weekly calorie target) |
| `checks` | App health | Default | — (tap opens Kalil) | Backup/sync and reminder problems (Part B called this `system`) |
| `medication` | Personal reminders | High; lock screen **private** (public version „תזכורת מקליל“, no name, no dose) | Dose: Taken · Later (≤ 3×30 min), one follow-up 2 h later: Taken · Not now; task: Done · Tomorrow (+ „הכן סיכום“ before a follow-up or dietitian visit) | Standard. Exists only while the module is on (P13, deleted on off); a dose rings at its time even in quiet hours (its follow-up does not), task reminders move to quiet end |

- Grouped per channel; Claude messages due within 5 min are bundled.
- Every notification is actionable without opening the app when possible.
- Tapping opens the exact relevant screen (deep link), not just Today.

### 11. Internationalization & bidirectional layout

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

### 12. Research sources

- Calorie tracker UI patterns (screensdesign showcases: Lean, Calyra, CalScan, Cal AI) —
  https://screensdesign.com/articles/calorie-tracker-app-design/
- Zero fasting UX (contextual coach-marks, celebrations) — https://screensdesign.com/showcase/zero-fasting-health-tracker
- Streak psychology & protection mechanics — https://smashingmagazine.com/2026/02/designing-streak-system-ux-psychology/
- Friction as the main reason people quit tracking — https://fitia.app/learn/article/what-makes-calorie-counter-simple-easy-app-2026/
- Hebrew fonts on Google Fonts (Rubik/Heebo/Assistant) — https://github.com/danielrosehill/Awesome-Hebrew-Fonts
- Android notifications (channels, actions, templates) — https://developer.android.com/distribute/best-practices/engage/rich-notifications.html
- Material 3 / Expressive references — https://m3.material.io

### 13. Accessibility checklist (per screen)

TalkBack labels for every ring/tile ("נשארו 820 קילוקלוריות מתוך 1,950"), focus order,
contrast AA, 200% font scale, no information by color only, reduce-motion support.

## History
- **v1** (2026-11-07): 001 MVP design system — Part B, unchanged text.
- **v2** (2026-11-08): 002 design refresh delta (`specs/002-design-refresh/design-system-v2.md`,
  approved) merged as Part A by T201. Themes, strong data tones, motion/haptic tokens, bento
  layout, shape scale, RTL/typography/component/copy additions.
- **v2.1** (2026-11-09): §L Easy Mode P1–P7 (003); §M P8–P10 (004, D-53); §L P5/P6 updated for D-52 (DD-23).
- **v2.2** (2026-11-30): §M 006 tap budgets and food-bank components (D-66/D-67).
- **v2.3** (2026-12-03): §O P13 optional modules and the medication support components (009, D-78…D-85); §10 the
  `medication` channel.
- **v2.4** (2026-12-03): §P P14 calm home and safe changes: AreaCard, ChangeBar, MealTray, ChangesSheet, no
  destructive gestures, 4-item bottom bar, 011 tap budgets (011, D-86…D-90).
- **v2.5** (2026-12-05): §Q the Kalil bubble, P16 calm brand and colourful data, brand tokens for the „קליל“ theme; §N superseded (013, D-99/D-100).
- **v2.6** (2026-12-06): §P 1.9.2 components as built (012, drift D12-05): MealTray tap-to-edit, „סרוק עוד“, the field
  scan icon, Food item rows + group label, the home sleep line, the watch mark, `CorruptDataScreen`.
- **v2.7** (2026-12-06): §R P17 a professional tool with a face (014, D-103…D-110); amended notes on §P (MealTray, the bottom bar, C5, motion) and §Q (HEADER 56).
- **v2.8** (2026-12-07): §R checked against the 1.9.3 code (014 pre-build check): button/onButton roles and darker text tones with measured contrast, the FAB's day context and hide rules, the real Today order, the backup rule reused, the walk (FR-V51); §Q sizes for 1.9.4.
- **v2.9** (2026-12-07): §P MealTray and Add food as built in 1.9.4 (014 T674): the floating tray, Add as a sheet, the way tiles, the „+“/✓ rows.
- **v2.10** (2026-12-08): §S charts you can read, analysis you can trust (015, P18, D-111…D-118).
- **v2.11** (2026-12-09): §S as built in 1.9.6 (015 T716): no double-tap reset, the calories-and-weight pair, MICRO, the sparkline direction, the TalkBack summary and table action, the function table.
