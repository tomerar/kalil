# Spec: Kalil as a professional tool with a face (014) → v1.9.4

**Status:** Approved by the owner on 2026-12-06. He approved the v4 mockups („ואו מצויין“), including the professional charts. The architect then ran a fresh-context review and folded its 25 findings into this text (`docs/reviews/2026-12-06_014-architect-review.md`). **2026-12-07, after 1.9.3 merged:** a second check against the 1.9.3 code on `main` (`docs/reviews/2026-12-07_014-pre-build-check.md`, 47 findings) is folded in too: real names, the real Today order, the FAB's day context, contrast, D12-01 (FR-V51). Ready to build.
**Decisions:** D-103…D-110. **Risks:** R77…R82. **Principle:** P17. **QA flows:** F77…F84. **Tasks:** T660…T692.
**No schema change, no backup change.** Schema 6 and backup format 4 stay. Every number on screen comes from data Kalil already stores. New calculations (the chart series, goal progress, small display rules) live in `:core` and are written test-first.

**Mockups (approved; this text wins where they differ, see §E):**
- [mockups.html](./mockups.html): 13 screens, live animations, with the per-screen spec beside each phone.
- Published copy: https://claude.ai/artifact/3bY6kCUrW8eTsWjTquU8hE
- Still images: [`screens/`](./screens/).

**Inputs:**
- `docs/reviews/2026-12-06_194-design-grill.md`: the owner's answers from four rounds.
- v1–v4 of the mockups.
- The design-critique and accessibility review.
- The dataviz method.
- The fresh-context review.

## Why
- **The owner (2026-12-06):** "The design is a bit sad and generic; it has no personality." Three things bother him most:
  - every screen looks the same;
  - nothing gives the app character;
  - the colours are dull.
- **What he wants instead:** a **precise, professional tool**, at the level of Google's apps (Material You) and Yazio / MyFitnessPal. That means:
  - a lot of colour, one strong colour per area;
  - dense, well-organised information;
  - very rounded shapes;
  - elegant motion that is alive but never busy;
  - the bubble as "the face of the app".
- **Charts (his v4 feedback):** "I can't understand the data. The charts don't look professional. I want to see the breakdown and be able to open the chart, it's really annoying not seeing all the data."
- **What does not change:**
  - The rules stay: Easy Mode P1–P7, P8–P10, P11, P12, P13, P14, P15, P16.
  - **Every flow keeps its tap count.**
  - **Nothing a screen does today is lost.** Each item moves to a named place (§E).
  - 1.9.4 changes how Kalil looks and moves, and how its data is read. It does not change what Kalil does.

## Principle P17 — one colour per area, data you can read
- **Colour as a map:** every area owns one strong colour and uses it everywhere it appears: its home tile, its screen, its chart and its icon. Food/calories, water, weight, movement and fasting each have one (plan §1.1). The macros keep their own three colours.
- **Data you can read:** every chart has:
  - a value axis;
  - a goal line where there is a goal;
  - ranges;
  - tap and drag to read any day;
  - a full view with every number in a table.
  A chart that cannot be read is a decoration, and decorations are not allowed.
- **Colour is never the only channel:** every area always shows its name and icon. No chart plots two areas against each other (D-108).
- **Calm stays calm:**
  - no red for "too much";
  - no score;
  - no face that reacts to a number.
  Colour shows *where* you are, never *how well* you did. Warnings (a stale backup) use the existing warning style, never an area colour.

---

## A. Foundations

### FR-V01 Area colour roles (D-103, D-108)
- **The roles:** every area colour is six roles, in light and dark (plan §1.1):
  - `accent`: marks, rings, bars, the over-lap, the search underline;
  - `container`: the tile and area-screen background;
  - `onContainer`: text on the container;
  - `track`: the empty part of a ring or bar;
  - `text`: numbers and labels in the area's colour (the meal total, „128 ג׳“). In light it is darker than the accent; in dark it equals the accent. The accent is never used for text;
  - `button` + `onButton`: a filled area button (water's amounts, the weight „שקילה“ pill). Light: the `text` tone with white; dark: the accent with ink `#0F3B30`.
- **One source of truth in Compose:** `KalilAreaColors` **replaces** the per-area fields of `KalilDataColors`; the old fields delegate to it.
- **Notifications, the fasting Live Update and widgets** read `res/values/colors.xml` (`data_fasting`, `data_water`, `data_claude`, …), not `KalilDataColors`. Resources can't delegate, so T661 updates the `data_*` colours to the new accents and adds a test that each equals its `KalilAreaColors` accent.
- **Same in every theme.** A user who learned "water is blue" keeps that.
- **Contrast (SC-V2), measured on the real surfaces** (cream `#F4EFE3`, white cards, the containers; dark `#0B1714`/`#12221D`):
  - `text` on the surface, the cards and its own container: ≥ 4.5:1;
  - `onContainer` on the container: ≥ 4.5:1;
  - `onButton` on `button`: ≥ 4.5:1;
  - `accent` against the surface, the track and the container: ≥ 3:1.
  The plan §1.1 values were measured on 2026-12-07 and pass. The first 014 text tones (food `#A85B17`, water `#1D6FC2`) did not pass on cream and on their containers, and white on the food and movement accents was 4.41 and 4.20, so the light text tones were darkened and filled buttons use them.
### FR-V02 Shape, type, spacing and touch
- **Corners:**
  - 12: small controls;
  - 16: inputs;
  - 22: the FAB;
  - **28: cards and tiles**;
  - 32: sheets;
  - 40: hero media;
  - full: pills, chips, the nav bar.
- **Type (Rubik):**
  - display 56/800, hero number 40/800 (proportional figures), screen title 26/800, card title 20/700, small title 16/700;
  - body 15/400, small body 14/400, label 13/500, **minimum 12, axis labels included** (so `labelSmall` moves from 11 to 12);
  - tabular figures in rows, tables, axes and the fasting clock.
- **Touch:** every control has a **48 dp target**. Where the picture shows 44 (meal buttons, header actions, „⤢“, row „+“), that is the visual size inside a 48 target.
- **Spacing:**
  - 16: screen gutter;
  - 12: between cards;
  - 16: inside cards;
  - 8: between items.
- **Elevation:** none, except the floating nav, the FAB, the sheets and the change bar.

### FR-V03 Motion system (D-105, amends design-system §P "standard, never expressive")
- **The scheme:** `KalilTheme` moves to `MotionScheme.expressive()`. Spatial motion uses the scheme's `fastSpatialSpec`, `defaultSpatialSpec` and `slowSpatialSpec`; effects use the effects specs.
- **Two kinds of motion:**
  - **Controls may bounce** (spatial specs with overshoot): the FAB, sheets, chips, the bubble, the tray.
  - **Data never bounces:** rings, bars, lines and counting numbers use damping 1.0 (no overshoot; the existing `KalilMotion.value()` spec), so a mark never shows a wrong value or crosses the goal line on its way.
- **Tokens:**
  - **existing, kept:** `ringFill`, which is no-bounce, and `stagger`, which is 40 ms with a cap of 6;
  - **one new:** `countUp`, 600–900 ms with `EaseOutCubic`, for numbers.
- **Reduce motion** (the system "remove animations" or Kalil's own setting; every animation reads the existing `rememberReduceMotion()`, which combines both):
  - every spatial motion becomes a 150 ms fade or nothing;
  - rings and numbers jump to their final value;
  - the bubble stands still.
- **Nothing animates off-screen or in the background** (SC-B2).

### FR-V04 Haptics
The design-system §D vocabulary stays. This feature adds three uses:
- **chart scrub:** the existing scrub tick (`SEGMENT_FREQUENT_TICK`) per day crossed;
- **save moment:** `CONFIRM`;
- **close day:** `CONFIRM` once.

---

## B. The frame

### FR-V10 Floating navigation (D-105)
- **Replaces:** `ShortNavigationBar` (`KalilApp.kt` ~:417). The four destinations and their routes stay the same: היום · אוכל · התקדמות · עוד.
- **The pill:**
  - 64 dp high, floating 16 dp above the gesture inset (or the 3-button bar), with the FAB beside it;
  - **colours from the theme:** container `primary`, selected item a pill in `primaryContainer`, labels `onPrimary`. In the default „קליל“ theme that is ink and mint, as in the mockups.
- **Font scale ≥ 1.5:** unselected items show their icon only, and their labels stay in semantics; the selected item shows icon and label. **No label is ever ellipsized** (§P).
- **The Claude unread dot** sits on „עוד“ (the existing `nav_more_unread_cd`), because Claude lives in More (D-87).
- **It never hides on scroll** (§P). **It is hidden in the add flow**, where the tray takes its place (§P C3), as today.
- **The change bar** floats directly above the pill, full width minus the gutters. **The ≤ 120 dp stack cap (§P) counts the pill + a one-line change bar**, not the 16 dp float margin or the system inset; the two-line change bar at 200 % may exceed it.
- **Bottom padding:** every scrolling screen's bottom padding is the measured height of the stack (pill + change bar when shown + 16 + the inset).

### FR-V11 The „+“ button (D-109, amends 011 FR-H05 and design-system §P C5)
- **Owner choice:** he chose "a floating bar and a fixed „+“" in the 2026-12-06 grill, and confirmed on 2026-12-06 that a tap opens the full sheet.
- **Where:** the FAB is part of the frame (`KalilScaffold`) on the **four tabs, Today included**. Today it is drawn only by Food (`FoodDayScreen.kt` → `FoodSelection.kt` `CaptureFab`); 1.9.4 moves it into the scaffold. It is not on area screens (they have their own bottom pill), the full chart view, Settings, the add flow, sheets or medication routes.
- **Tap:** opens **the same „+“ sheet as 1.9.3** (`TodayScreen.kt` `captureActions` → `KalilFabMenu`), restyled, in its 1.9.3 order:
  1. „צלם ל-Claude“ | „הדבק“ (the split row);
  2. „הוסף אוכל“ (Add food);
  3. ברקוד;
  4. ידני;
  5. „בא לי לנשנש“;
  6. שתייה;
  7. משקל;
  8. אימון.
  Every entry keeps its place and tap count, so the SC-H4 rows keep their home.
- **Long-press:** the direct Claude camera (`CaptureMethod.CLAUDE`), unchanged. Claude is also the sheet's first row (P8, two ways).
- **Which day it captures for (keeps D-94 and the 1.9.3 rules):**
  - **Food:** the day on screen, through `rememberDayCapture` (the closed-day question, D-94). Hidden on a day ahead, on a closed day and in selection mode, as today (FT3-05, F-D94).
  - **Today:** the day shown (`dayOffset`), through the same `rememberDayCapture`, with the same hide rules.
  - **Progress, More:** today.
- **The shared element:** the FAB keeps `kalilShared(SharedKeys.CAPTURE)` (the FAB → Review transform). The scaffold provides `LocalNavAnimatedScope` to it.
- **Tests that change (listed in the T660 screen map):** `T612NavigationTest` D01 "home has no Log something button" becomes "home has the frame FAB, which opens the „+“ sheet". `TodayRound3FixesTest` FT3-05 and `T612aDayLockUiTest` F-D94 keep their meaning: no FAB on a day ahead or a closed day.
- **Today's "one primary action":** the FAB belongs to the frame, not to the screen. Today's own primary action stays the next-step card.

### FR-V12 Screen header with the bubble (D-104)
- **Where:** one shared header on Today, Food, Progress and More, and on every area screen. Area screens build it on the 1.9.3 `AreaScaffold` + `BubbleTitle`.
- **Layout:**
  - **tabs:** the bubble at the start side, 56 dp (new `BubbleSize.HEADER`), then title 26/800 and subtitle 13, with up to two actions or one chip at the end;
  - **area screens:** back (48), title and subtitle, and the bubble at the end.
- **Today's header keeps every 1.9.3 control (D-110, SC-V8):**
  - the subtitle row is the date with ‹ › (48 each; a swipe on the header changes the day too, P5);
  - action 1: 📅 (the day list);
  - action 2: ⋮, which holds the 1.9.3 avatar menu (life mode, „שאל את Claude“, „נמחקו לאחרונה“, „האוכל שלי“), then „הגדרות“, then „מה הטבעות אומרות“ (the rings legend). Each keeps its tap count (avatar → ⋮).
  - the D-73 week chip moves into the hero card's top row.
- **Distance (SC-B3):** the header bubble's bounds must be ≥ 48 dp from any calorie, weight, protein or BMI text. If a screen's layout can't keep that, it drops the header bubble.
  - **Food:** a 24 dp gap between the header and the day summary. *(As built: 36 dp, question #11; design-system §Q.)*
  - **Weight:** a 24 dp gap between the header and the hero's readout („92.6“).
  - **An empty day:** the header bubble is dropped while the LARGE empty-state bubble shows (one per screen).
- **When there is no bubble:**
  - on medication routes;
  - on any sheet or card showing the medication low-intake line (009 FR-RX23), including close-day;
  - when an empty state or an in-card bubble (Claude reading, a life mode) is on screen, because there is one bubble per screen.
- **Supersedes 013 #7 / A-3 from 1.9.4** (no bubble on the Food, Weight and Progress headers; a MEDIUM empty Food day). D-104 is the owner's later, explicit choice for the redesign ("on every screen"). Confirmed by the owner 2026-12-07 (#6). T665 amends `T645BubblePlacementTest` rows 10, 14, 16 and 19 (and any other row a 1.9.4 header changes), with D-104 named in each.

### FR-V13 The bubble reacts to actions and time, never to values (D-104, amends D-100)
- **On the four tabs, the time band picks the bubble.** It uses the logical day start (`dayStartHour`, default 4) and the close-day time:

| Time | Bubble on a tab header |
|---|---|
| day start – 10:59 | MORNING |
| 11:00 – the close-day time (default 21:00) | the tab's companion: Today FOOD, Food FOOD, Progress PROGRESS, More SETTINGS |
| the close-day time – the day start | SLEEPY |

- **On an area screen, the bubble is always the area's own kind** (WATER, WEIGHT, MOVEMENT, FASTING), whatever the time.
- **The greeting on Today** stays the 1.9.3 `:core` `Greeting.forHour` (`TodayHeader.kt`, DR-32), unchanged: it is text, not the bubble.
- **Events (one-shot):**
  - a logging save (food, water, weigh-in, workout): NICE_JOB hop for 1.8 s;
  - a closed day: CLOSED;
  - Claude reading: THINKING. *(As built: no header event — the Claude screen shows its own THINKING bubble (FR-V42); the unused `BubbleEvent.ClaudeReading` was removed in T688, drift D14-04.)*
- **Never an input:** any value, target, trend, streak, weight change, over-target day, goal reached or missed meal. The same save gives the same frames whatever the numbers (SC-V5).
  - The v4 idea "the bubble raises a cup at the water goal" is dropped, because it is a reaction to a value.
- **Final sizes:** SMALL 40, **HEADER 56 (new)**, MEDIUM 72, LARGE 160. An empty day uses LARGE 160, and close-day uses MEDIUM 72 (as in 013).

---

## C. Screens (full per-screen spec in [ux-flows.md](./ux-flows.md))

### FR-V20 Today
**Order of items.** This is the 1.9.3 order in `TodayScreen.kt` (~:615–745), nothing removed:

| # | Item | 1.9.4 |
|---|---|---|
| 1 | header (unkeyed `item`; *as built keyed `header`, T685*) | `ScreenHeader` (FR-V12), with every 1.9.3 header control |
| 2 | `backup` | the existing banner (data safety stays at the top) |
| 3 | `sleep_line` | restyled |
| 4 | CoachMark 0 (unkeyed; *as built keyed `coach_0`, T685*) | restyled |
| 5 | `what_moved` | restyled; its „הראה לי“ starts the FR-V51 walk |
| 6 | `safety_card` | the 013 one-time safety card (FR-C03), restyled, unchanged in logic |
| 7 | `hero` | see below |
| 8 | CoachMark 1 (unkeyed; *as built keyed `coach_1`, T685*) | restyled |
| 9 | `past` / `ahead` / `next` | restyled `NextActionCard` (ink; dark: mint) |
| 10 | `spotlight`, `coach_cards` | restyled. CoachMark 2 gets a new key `coach_fab` (the home now has a FAB); `coach_1…3` stay as they are, because „מה זז“ shares them. *Superseded by A-19: the item keeps the key `coach_cards`; `coach_fab` is its new text.* |
| 11 | `areas` | the area tiles (below) |
| 12 | `med`, `status`, `footer` | restyled, with no bubble near `med` |

**The hero (`TodayLayoutPolicy.Hero`, three variants):**
- **RING → `RingCluster`:**
  - a calorie ring of 150 dp (stroke 15) with „N“ 40/800 and „קק״ל נשארו“;
  - three macro rings of 42 dp (stroke 6), each with a name and „85/140 ג׳“; *(superseded by A-3: a protein ring only, and only when `proteinTargetG` exists — `RingCluster`)*
  - a top row with the D-73 week chip („השבוע: 3 מתוך 3“);
  - while the fasting state is Eating or Open, the 1.9.3 `FastingCard` line stays under the rings.
- **FASTING →** the restyled `FastingSplitHero` (or `FastingCard` when the kitchen is closed), in the fasting container, with its actions unchanged.
- **CALM →** the life-mode card, unchanged in logic (its SICK_DAY/BREAK bubble is the screen's one bubble).

**What the RING hero keeps from 1.9.3 (it now carries the old Food card too):**
- **Tap on the rings:** opens the Calories full view at „איך נקבע היעד“. That is where Progress › target moves (D-107); it is still one tap. The `SharedKeys.RING` element is kept.
- **Long-press on the rings:** the day timeline (`DayTimelineSheet`, T237), as today.
- **The Food part** (the old Food area card, `HomeAreaCards`):
  - „אכלת 1,130 מתוך 1,950“ and the per-meal line („בוקר 520 · צהריים —“);
  - the action „+ הוסף“ (Add food for the shown day), or „היום סגור ✓ · פתח מחדש“ on a closed day;
  - a tap anywhere else on this part opens Food, keeping the node „Opens Food“ / „פותח את אוכל“.
- **„איך זה מחושב?“** (013 `CalcLink`) stays under the hero.
- **Medication module on:** the protein-first line (009 FR-RX20) and the protein-gap chips (FR-RX21) sit inside the hero card under the macro rings. No header bubble while they show.
- **Over target:** „120 קק״ל מעבר ליעד“. No minus, no red; the ring is full, and the over-lap is drawn in the same accent at 40 %.

**Area tiles (were four full-width cards: Food · Water · Weight · Movement; Food now lives in the hero):**
- **Layout:** 2×2, 120 dp, corner 28, in area colours: Water, Movement, Weight, Fasting.
- **Each tile keeps one quick action (D-86):**
  - water: **the last drink again, „+N“** (the 1.9.3 `waterPill`, e.g. „+330“; the SC-H3 J16 test drives it);
  - weight: „שקילה“;
  - movement: „+ אימון“;
  - fasting: „התחל“ or „סיים“ by state. **The fasting tile is new.** *(As built: a cut-off kitchen has no fast to start or end, so its tile has no action — `FastControls.button`, question #14; this also supersedes A-17's „KitchenClosed → סיים“.)*
- **The rest of the tile** opens its area.
- **Fasting off (the module is optional):** the weight tile spans both columns.
- **200 % font:** the macro rings move into one row above their names; the hero number grows to 56 at most; tiles grow in height and never cut text.

### FR-V21 Food (timeline)
- **Header:**
  - the bubble (FOOD), the „שינויים“ and 📅 actions;
  - a 24 dp gap before the day summary (FR-V12 distance).
- **Day summary:**
  - „1,130 מתוך 1,950 קק״ל“, with the number in the food text tone;
  - an 8 dp macro bar by grams;
  - ‹ › buttons, and a swipe on the row (P5).
- **The timeline:** a 40 dp rail with time, dot and line, beside one card per meal slot.
  - **Logged meal:** solid dot; the item rows are as in 012 D11-06; the meal total is in the food text tone.
  - **The meal now:** a 2 dp brand outline, an „עכשיו“ chip, the dot pulsing every 2 s, and three buttons: „צלם“, „כרגיל · N“ and „+ הוסף“.
  - **Later meal:** a dashed outline and „בהמשך“; a tap opens Add for that meal.
  - **More than 4 items:** „עוד N“ expands them in place.
- **Unchanged rules:** no swipe delete (D-89); a closed day locks food (D-94), and the row reads „היום סגור ✓ · פתח מחדש“; pending photos show „ממתין לפרטים“ (D-75).

### FR-V22 Progress (D-107, D-110)
- **Header and topic selector:**
  - the bubble (PROGRESS) and the dates of the range in view;
  - a topic selector (48 dp segmented): **קלוריות · משקל · צעדים · חלבון**.
- **Below it:** one `KalilChart` for the topic, then **every card Progress has today, in its place (D-110):**

| 1.9.3 item | 1.9.4 place |
|---|---|
| D-73 consistency, 8 weekly bars (`ConsistencyCard`), „ימים עם רישום“ | under every topic's chart, restyled. It replaces the mockup's "ימים מלאים 6/7" tile (no new metric) |
| `WeeklySummaryCard` + the Weekly Story button (002 FR-D10) | under the Calories topic |
| `PatternsCard` (insights) | the insight card, under every topic |
| `MaintenanceCard` (Constitution IV), `RegainNote`, the unconfirmed-weigh-in note | under the Weight topic |
| The log-weight button | the Weight topic's „שקילה“ pill |
| „עוד“: weigh-ins history | Weight area › „כל השקילות“ (also reachable from the Weight full view) |
| „עוד“: past fasts (T463, 2 taps) | Fasting area › „צומות קודמים“ (Progress › צום link kept in „עוד“, same 2 taps) |
| Target tab, with its „איך זה מחושב?“ link (013 `CalcLink`) | the Calories full view › „איך נקבע היעד“, with the same link |
| Workouts tab | Movement (already lists them). Progress › צעדים links there |

### FR-V23 Area screens — one family
**Water, Weight, Movement and Fasting share one layout:**
- header (back, title, subtitle, bubble);
- a hero in the area container;
- the area's chart;
- its list;
- one primary pill action (60 dp) at the bottom.

**Water:**
- **Hero:** a 270 dp glass with a live wave and „1.3“.
- **Amounts: his own cups, not fixed numbers.** *(As built: no bottom pill action — the cups are the actions, question #37.)* The buttons are the 1.9.3 `DrinkCups.visible` cups (for example 150 · 250 · 500), in the water `button` role, then a visible **„עוד“** that opens the existing drink sheet („אחר“, a drink with calories). Nothing from the 1.9.3 `DrinksCard` is lost (SC-V8):
  - „ערוך כוסות“ (`CupsEditor`) sits under the buttons;
  - the last drink again and „הסר את האחרון“ stay as the list's first actions.
  Long-press stays a shortcut; TalkBack gets custom actions (P8, 003 FR-E09).
- **Then:** today's drinks, and the water chart against `ProfileEntity.waterGoalMl`.

**Weight:**
- **The chart card is the hero:** the weight container, with the readout „מגמה היום 92.6 ק״ג“ and the change over the range.
- **„הדרך ליעד“:** a bar and „עברת 42% מהדרך“. The percentage comes from `:core` `GoalProgress` (test-first): `(start − trend) / (start − goal)`, clamped to 0–1 and shown as a whole %, only in `Mode.LOSS`. `start` is the first weigh-in on record (no start weight is stored). In maintenance the card reads „שמירה על משקל“ with no %. There is no "safe pace" claim. *(015 D-112, FR-D22 amends this: the projected date line now sits under the road, in LOSS only; it was "no date, no forecast".)*
- **Lists:** recent weigh-ins, and „כל השקילות“ (the full history).
- **„שקילה“:** opens the 1.9.3 `WeightDialog` (`ui/components/`), already typed entry, restyled; the ± 0.1 steppers are added as the second way (P8). The 1.9.3 outlier confirmation (`WeightTrend`, a change `> OUTLIER_KG` 2.0) is unchanged; a confirmed weigh-in enters the trend as it does today.
- **No red, no praise for a loss, no sad bubble.**

**Movement:**
- **Hero:** a steps ring of 136 dp, „עוד 1,760 ליעד“, and one suggestion: „הליכה של N דקות“, where N = ⌈remaining ÷ `WalkMinutes.BRISK_STEPS`⌉ (100, `core/habits/Walking.kt`, D-83), computed in `:core`.
- **Then:** the steps chart, workouts („מהשעון“, D-95) and „+ אימון“. **Calories burned never appear** (D-97).

**Fasting (new area route `FastingDest`, D-110):**
- **What it is:** fasting has no area screen today (More › צום opens `SettingsRoute(MY_DAY)`). 1.9.4 adds `FastingDest`, built from existing parts: *(as built: the area has its own `FastingClock` — the live `H:MM:SS` and the editable corners did not fit `FastingSplitHero`; the corners reuse `FastingTimer`'s `TimeText` since T688 PT-05; drift D14-06)*
  - the hero from `today/FastingHero.kt` (`FastingSplitHero` / `FastingCard`) and `components/FastingTimer.kt`: a 210 dp ring clock with a live `H:MM:SS`, and opens/closes times;
  - the week as 7 pills, from `FastHistory`: FULL (reached the plan's hours), SHORT, ACTIVE (today, running) or NONE;
  - „צומות קודמים“;
  - the lock-screen Live Update row;
  - „הגדרות צום“, which opens `SettingsRoute(MY_DAY)`, where the fasting settings live;
  - one button that changes with the state: „התחל צום עכשיו“ or „סיים צום“.
- **Edits:** start, end and edit keep their 1.9.3 behaviour (D-88's fasting exception).
- **Fasting off:** no tile and no route; More › צום opens `SettingsRoute(MY_DAY)`, as today.

### FR-V24 More
- **Six tiles (3×2, corner 28):**
  - שתייה, משקל, תנועה, צום (when fasting is on);
  - האוכל שלי, in the food roles;
  - Claude, in brand mint, with the unread dot.
- **With the module on:** „התרופה שלי“ is added as a neutral tile, with no bubble (P13).
- **Then the list:** שינויים, נמחקו לאחרונה, הגדרות, גיבוי, על קליל, and „צומות קודמים“ (the T463 route).
- **The backup row:** it shows when the last backup ran. When Today's backup banner would show (the 1.9.3 `:core` `BackupAge.stale`, 24 h, and `backupBroken`), the row uses **the existing `BackupBanner` warning style** with „גבה עכשיו“. One rule for both places; no new rule.

### FR-V30 Sheets
- **Shape:** corner 32 at the top, a grab handle, and a 45 % scrim.
- **Motion:** they enter with the spatial default spec and leave with predictive back.

### FR-V31 Add (one tool, P11; D-90 behaviour unchanged)
- **Shape:** `AddFoodDest` stays a route, styled as a sheet (corner 32, handle). The nav stays hidden in the add flow; the tray takes its place (§P C3).
- **Header:** „מה אכלת?“ and the meal chip, chosen by the time of day.
- **Search:** a 56 dp pill. It ends with the 1.9.2 scan icon (FR-W61, „סריקת ברקוד“). The typed part of each result is underlined in the food accent.
- **The ways:** two tiles, **צלם** (primary) and **Claude**, plus the field's scan icon. *(Superseded by A-9 and A-37: „צלם ב-Claude“ and „הדבק“, then „הזן ידנית“, „האוכל שלי“ and „צלם לאחר כך“; design-system §P.)* There is no „ברקוד“ tile (FR-W61 / A-31 removed it); „ברקוד“ stays in the „+“ sheet.
- **The list:** „בדרך כלל ב…“ before typing, results after. Each row has a „+“ (48 target).
- **Each „+“ saves that item at once, as today (D-90).** The row turns to ✓ and its change is journaled on its own.
- **The tray** (already says „סיום“ in 1.9.3) becomes a floating 64 dp pill (amends §P MealTray, which was 56 dp and docked): „2 פריטים · 450 קק״ל · צהריים“ with **„סיום“**. „סיום“ only closes the flow. Its second line keeps the last change with „בטל“, and the 1.9.2 „סרוק עוד“ line, as today (the change bar is not stacked on the tray). Nothing waits in the tray unsaved, so process death loses nothing.
- **A closed day:** the D-94 question comes **when the capture starts**, naming the day („יום שבת · 7.11 סגור…“), as today.

### FR-V32 Close the day (P12): restyle only
- **What stays exactly as 008/011:** every option, the sheet's „בטל“ and its dismissal. That covers:
  - כרגיל / קלה / רגילה / כבדה with kcal;
  - „כמו אתמול“ and „כמו בדרך כלל“;
  - pending photos;
  - „סגור כחלקי“;
  - „לא אכלתי היום בכלל“.
- **New:**
  - the 32 corner;
  - the ✓ ticks draw one by one (120 ms apart);
  - the CLOSED bubble (MEDIUM 72) appears only when everything is logged and no medication line shows;
  - the button turns into „היום נסגר ✓“.
- **No calorie total on the sheet.**

### FR-V40 The save moment (D-105)
| Write | FAB `+`→✓ (if a FAB is on screen) | Bubble hop (if a header bubble is on screen) | Count-up / ring refill | Change bar (D-89) |
|---|---|---|---|---|
| Logging: food (each item, „כרגיל“, quick calories, Claude import), water, weigh-in, workout | yes | NICE_JOB 1.8 s | yes | yes |
| Close day | — | CLOSED | — | yes |
| Fast start / end | — | — | ring transition | yes *(superseded by A-5: the hop only, no change bar — `SaveMoments` `FAST`)* |
| Edit, move, delete | — | — | yes | yes |
| Undo / redo | — | — | count back | the bar updates |
| Medication writes | — | — (P13) | — | per 009 |
- **Inside Add:** the row ✓ and a pulse of the tray count replace the FAB morph. The hop plays once, when „סיום“ returns to the screen that opened Add.
- **Under reduce-motion:** only the change bar. **Haptic:** CONFIRM on logging writes.

### FR-V41 Empty and first-time states
- **No screen is ever blank.** An empty day shows the LARGE bubble (160) for the time band, one sentence and two actions. On Food this replaces the 1.9.3 MEDIUM `empty_bubble` (`FoodDayScreen.kt`; supersedes 013 A-3), and the header bubble is dropped while it shows. The LARGE bubble keeps ≥ 48 dp from the day summary („0 מתוך 1,950 קק״ל“).
- **Food:**
  - from the day start to 10:59: „יום חדש, דף נקי“, with „צלם ארוחה“ and „כמו אתמול בבוקר“ (shown only if yesterday had a breakfast);
  - 11:00 to the close-day time: „מה אכלת היום?“;
  - after that: „עוד לא רשמת היום. אפשר בקירוב“, with „הערכה גסה“ (P12).
- **Charts in the first week:** they show the days that exist, with „אחרי שבוע אראה ממוצע“.

### FR-V42 Claude
- **The screen:** a header with the THINKING bubble, connection status, and filter chips (הכל · סיכומים · תיקונים · תובנות).
- **Cards keep everything they have today:** actions (`actionsJson`), quick replies and feedback.
- **Data chips in area colours:** shown only when the message's `cardJson` carries those numbers.
- **A correction never saves without „עדכן“** (constitution).
- **A new message:** typing dots, then the card. Existing cards never move.

### FR-V50 Transitions
- **Area tile → area screen:** a shared element (`kalilShared`): the container grows in 500 ms, then the content fades in. Predictive back shrinks it to the tile. This is the 011 promise FR-H73 / D11-13 (owner 2026-12-07: in 1.9.4). It applies to every Today and More area tile, and to the `med` card (→ its route). It replaces §P's "card → area title, 300 ms" text.
- **Hero → Food:** a tab switch, so it fades through like any tab.
- **Tabs:** fade through (the existing `KalilNavTransitions`).
- **Full chart view:** it enters from the **end side** (left in RTL, right in LTR), with predictive back. `KalilNavTransitions` has no slide today, so this needs one new transition for `ChartFullDest`.
- **The FAB → Review** transform (`SharedKeys.CAPTURE`) and the rings → target element (`SharedKeys.RING`) are kept.

### FR-V51 „הראה לי“ — the 011 §11 walk (FR-H73, D11-13, drift D12-01; owner 2026-12-07)
- **What:** 011 ux §11 promised a three-step walk behind „מה זז“ › „הראה לי“. 1.9.0 built only three tips in its place (`WhatMovedCard`, `coach_1…3`). The owner moved the walk to 1.9.4.
- **The three steps,** each a small anchored card with „הבא“ and „סיום“:
  1. the hero's „+ הוסף“: „כאן מוסיפים אוכל להיום“;
  2. the „אוכל“ item in the floating nav: „כאן עורכים, מוחקים ומזיזים“;
  3. a demo change bar above the pill: „כל שינוי אפשר לבטל מכאן“. **It writes nothing and adds no journal row.**
- **When:** „מה זז“ keeps its 1.9.0 visibility (A-16: data from before 1.9). The walk is also offered once from What's new 1.9.4 („להראות לך איפה הכל?“), confirmed by the owner 2026-12-07 (#8).
- **Accessibility:** TalkBack reads each step and moves focus to its anchor; reduce motion = no movement, the cards just appear; „סיום“ or back ends the walk at any step.

---

## D. Charts (owner v4 feedback, D-106)

**One component, `KalilChart`, for every chart in the app:** Progress (4 topics), Weight, Movement and Water.

### FR-G01 Anatomy
- **Readout (72 dp, above the plot):**
  - label 13, value 30/800, detail 13;
  - nothing selected: the range summary;
  - a day selected: its date, its value and its detail.
- **Range:** שבוע · חודש · 3 חודשים · שנה (48 dp targets).
- **Plot:** 170 dp in a card, 220 dp in the full view, plus a 24 dp band for labels. The „⤢“ button opens the full view.

### FR-G02 Axes and direction (D-106 keeps 003 R-02)
- **Time runs left → right in both languages, and today is on the right.** This keeps the 003 re-audit fix R-02: a falling weight must always draw as a falling line. The chart is laid out LTR inside RTL screens, exactly as `ProgressScreen` does today.
  - The v4 mockup drew today on the left; that is superseded and the mockup is corrected.
- **The value axis:**
  - on the right side, next to today, with 3–4 round ticks at 12 sp (tabular);
  - solid 1 dp hairline grid lines;
  - bars always start at 0; the weight line uses a padded min–max domain.
- **Time labels:**
  - week: day letters;
  - month: a date every 7 days;
  - 3 months: every 3rd week;
  - year: every 2nd month;
  - today: bold „היום“.

### FR-G03 Marks
- **Bars:**
  - ≤ 24 dp wide, 4 dp rounded at the top, square at the base;
  - in the area accent;
  - **a day over the goal is the same colour.**
- **The day's kind decides how it is drawn (D-73's logged-day rule):**

| Day | Mark | In averages |
|---|---|---|
| Logged (any live entry) | a bar | yes |
| FASTED day state | a real 0 (a 2 dp baseline cap, labelled in the readout „צום“) | yes, as 0 |
| PARTIAL day state | a bar at 45 % | no |
| Has pending photos | a bar of the counted kcal at 45 %; readout „ממתין לפרטים“ | no |
| Today (not over) | a bar at 45 % | no |
| Nothing logged | a 5 dp grey dot at the base, never a 0 bar | no |

- **Protein:**
  - the sum of known protein;
  - when some entries have none (quick calories), the readout adds „חלק מהפריטים בלי חלבון“.
- **The weight line:**
  - the trend line is 2.5 dp; weigh-ins are 35 % dots, hidden in the year range;
  - today's point has a ring.
- **The goal line:**
  - solid, 1.5 dp, ink at 55 %, with its value bold on the axis and „יעד“ above it;
  - **it shows today's target.** Each point carries its own day target, and the readout shows the target of the selected day. *(As built: on 3 months and a year the line is today's own target, not the last bucket's average — BUG-170. Weight shows its goal line only when the goal is within 5 kg of the plotted weights, question #62.)*

### FR-G04 Ranges and aggregation (`:core` `ChartSeries`)
| Range | Points | Value |
|---|---|---|
| שבוע | the last 7 days, ending today | day value |
| חודש | the last 30 days | day value |
| 3 חודשים | 13 rolling 7-day buckets, ending today | average of the counted days, with „N מתוך 7 ימים רשומים“ |
| שנה | 12 calendar months, ending this month | average of the counted days, with „N ימים רשומים“ |
- **Weight** always plots daily points.
- **Water** uses the day's drinks against the user's own water goal.
- **Two different weeks:** the chart's week is rolling. D-73's „השבוע X מתוך Y“ chip keeps its Sun–Sat week. The readout always shows its dates, so the two are never confused.

### FR-G05 Reading a day
- **Tap:** select the day; the others dim to 30 % and the readout shows that day. Lines also get a 1 dp crosshair.
- **Drag sideways:** the selection follows the finger, with the scrub tick (`SEGMENT_FREQUENT_TICK`) per day. Vertical drags still scroll the screen.
- **Tap the same day again, or change the range:** the selection clears.
- **No floating tooltip under the finger.**

### FR-G06 Accessibility
- **TalkBack:** the chart node reads a summary (copy `chart_a11y`).
- **Keyboard and switch access:** ←/→ move a day (left = older in both languages), Home/End jump to the ends, Escape clears.
- **The full view's table holds every value.**
- **Colour is never the only channel.**

### FR-G07 The full view (`ChartFullDest`)
- **The chart at 220 dp**, with the same range and selection. *(As built: the same range; the card's selection is not carried over — question #60.)*
- **Four summary tiles:**
  - bars: ממוצע ליום, הכי נמוך, הכי גבוה, and days at the goal — always over the logged **days**, also on 3 months and a year (BUG-161). For calories that is within ±10 % of the day's target; for steps, at or above the goal; for protein, ≥ 90 % of the goal;
  - weight: מגמה עכשיו, שינוי בתקופה, שקילות, השקילה הנמוכה.
- **Calories only:**
  - „חלוקה ממוצעת“: a 28 dp bar of protein, carbs and fat as % of calories, with a legend in grams;
  - „איך נקבע היעד“, which is the old Target tab.
- **„כל הנתונים“:** a table, newest first, 31 rows, then „עוד N“. A row:
  - **day rows:** calories, protein and water open that day in Food or Water; weight opens that weigh-in's editor; steps rows don't open anything;
  - **week and month rows:** expand to their days.

### FR-G08 Chart motion
- **Data never bounces** (FR-V03).
- **Entering, or changing range or topic:** bars grow from the base (default spatial, damping 1.0, staggered left → right, 300 ms total); the line draws in 1,000 ms; then dots fade in. *(As built: one `KalilMotion.value()` spring drives the bars' stagger and the line's points, and the chart model is rebuilt while it grows — A-12's `ExtraStore` / clip-reveal route is left for later, question #61; a saved value no longer re-grows the chart, BUG-162.)*
- **The readout number:** `countUp`.
- **Reduce motion:** everything appears at once.

---

## E. Where the mockups are superseded
The v4 mockup is binding for look and feel. In these points this text wins. The mockup's phones were corrected where marked ✓; the **prose beside the phones** is not binding where it differs from this spec (the 2026-12-07 check found stale lines about direction, bounce, timing and copy, listed in `docs/reviews/2026-12-07_014-pre-build-check.md` §C):
1. ✓ Charts: today on the right, time left → right (FR-G02). The prose "right to left" lines are stale.
2. ✓ Food accent `#B5631C`; numbers in the text tone (FR-V01, values in plan §1.1).
3. ✓ The Add tray says „סיום“, and items save on „+“ (FR-V31).
4. ✓ Today tiles show their quick actions, and the hero has „+ הוסף“ (FR-V20). The water tile's action is the last drink again („+N“), not a fixed „+250“.
5. ✓ Water has a visible „עוד“ (FR-V23). Its amounts are his own cups.
6. ✓ The nav never hides on scroll (FR-V10).
7. ✓ The water goal is not a bubble trigger (FR-V13).
8. ✓ Close-day bubble MEDIUM 72, empty-day LARGE 160 (FR-V13).
9. ✓ „ימים מלאים“ → D-73's „ימים עם רישום“ (FR-V22); the build uses the existing 8-week `ConsistencyCard`.
10. ✓ „בקצב בטוח“ is removed from the weight road (FR-V23).
11. The weigh-in sheet is typed-first, with ± as the second way (FR-V23). The mockup shows only the steppers.
12. Progress shows every 1.9.3 card per D-110 (FR-V22). The mockup shows only the first two cards under the chart.
13. Add has two way tiles (צלם, Claude) and the field's scan icon, not three tiles (FR-V31).
14. Data marks never bounce, and the stagger is 40 ms (FR-V03); any "bounce", "550 ms", "1,200 ms" or "60 ms" in the prose is stale.
15. Today's header keeps ‹ ›, 📅 and ⋮ (FR-V12); the mockup shows a chip only.

## Out (ponytail)
- **A new chart library.** Vico 3.3.1 is already in the project.
- **New data:**
  - no burned calories (D-97);
  - no sleep chart (D-96);
  - no new table, column or backup field.
- **Zoom, pan or pinch inside a chart.**
- **Landscape and tablet layouts.**
- **Per-user area colours.**
- **Lottie or any animation library.**
- **New moments art (32–40).**
- **Glance widget colours:** a later task. Widgets keep their 1.9.3 look in 1.9.4.

## Success criteria
- **SC-V1:** every flow keeps its tap **count**, checked by the SC-H3/SC-H4 tap tests. Test selectors may change where a control moved (listed in the T660 screen map). The counts may not.
- **SC-V2:** the theme contrast test (`ThemeQualityTest`, 013) covers every area role pair in light and dark, in all five themes:
  - `text` on the surface, on the cards and on its own container: ≥ 4.5:1;
  - `onContainer` on the container: ≥ 4.5:1;
  - `onButton` on `button`: ≥ 4.5:1;
  - the accent against the surface, the track and the container: ≥ 3:1;
  - and the `colors.xml` `data_*` values equal the `KalilAreaColors` accents.
- **SC-V3:** with reduce-motion on, a frame-clock test records no spatial animation on Today, Food, Add, a chart and the save moment.
- **SC-V4:** performance stays inside `docs/stack.md` §4. Today renders in < 300 ms and log → UI in < 100 ms. A Macrobenchmark of the Today and Food scrolls shows no frozen frames and < 5 % janky frames, against the T660 baseline.
- **SC-V5:** a structural test: `BubbleMood` has no value input, and the same save with opposite values gives identical bubble frames.
- **SC-V6:** the SC-B3 walk (013) is green on every header, tile and sheet:
  - every area container has a text label;
  - no bubble shows while the medication line shows.
- **SC-V7:** schema 6 and backup format 4 are untouched, as proved by kalil-migration's check.
- **SC-V8:** nothing is lost. Every 1.9.3 feature on Today (header controls, hero taps, the Food card, the tiles), Water (cups, „ערוך כוסות“), Progress and More has a 1.9.4 place, reachable in the same tap count (the T660 function table, checked at T687).
- **SC-V9:** the FR-V51 walk writes nothing (no row in any table, no journal entry), and every step is reachable by TalkBack.
- **SC-G1:** the `ChartSeries` tests cover:
  - the four ranges;
  - every day kind in the FR-G03 table;
  - per-day targets;
  - the rolling week against the D-73 week;
  - the logical day start (`dayStartHour`, default 4, and a non-default value), DST and a year boundary;
  - weight daily points;
  - the water goal;
  - clean ticks.
- **SC-G2:** every chart has a TalkBack summary, keyboard day-stepping, and a full-view table equal to the plotted values (test).
- **SC-G3:**
  - no 0 bar for an unlogged day;
  - a FASTED day is a 0;
  - over-target is the same colour;
  - a falling weight draws as a falling line (the R-02 regression test, kept).

## Clarifications
### 2026-12-06 (owner, design grill: four rounds, all multiple choice)
- Personality: a precise, professional tool. References: Google apps and Yazio / MyFitnessPal.
- Colour: a lot, a strong colour per area. Background: follows the phone. Shapes: very rounded.
- Home: a calorie ring plus three macro rings, with dense, organised information.
- The bubble: "the face of the app", on every screen, reacting to what he did and never to numbers.
- Motion: elegant and alive (rings, a living bubble, transitions, the save moment).
- Navigation: a floating bar and a „+“.
- v4 approval: „ואו מצויין“. Charts: professional, with breakdowns, the option to open them, and all the data visible.

### 2026-12-06 (owner, after the architect review)
- **Chart direction:** today on the right, as in 1.9.3 (R-02 kept). Confirmed.
- **The „+“ tap:** opens the full „+“ sheet; long-press = the Claude camera. Confirmed.

### 2026-12-07 (owner, after 1.9.3 merged)
- **D12-01 / FR-H73:** the card → area shared element and the 011 §11 walk go into 1.9.4 → FR-V50 and the new FR-V51 (T692).
- 013 #7 / A-3 were confirmed for 1.9.3 as built. For 1.9.4, D-104 (a bubble in every header) supersedes them; the owner confirmed that on 2026-12-07 (#6).

### 2026-12-07 (owner, after the pre-build check; multiple choice, all the recommended option)
- **#6 The header bubble:** on every header, Food, Weight and Progress included (D-104 over 013 #7 / A-3). Confirmed.
- **#7 Today's header controls:** ‹ ›, 📅 and ⋮ stay in the header. Confirmed.
- **#8 The walk:** offered once to everyone from What's new 1.9.4. Confirmed.

### Assumed, to confirm (T660 logs these in `ops/questions.md`; the builder asks at the end)
1. ~~Chart direction~~: confirmed 2026-12-06 (above).
2. ~~„+“ tap~~: confirmed 2026-12-06 (above).
3. **Progress topics:** קלוריות · משקל · צעדים · חלבון (D-107).
4. **The "near target" band** for calories is ±10 % of the day's target.
5. **The year range** is the last 12 months. Older days live in the full view's table, Food's 📅 list and „כל השקילות“.
6. ~~Header bubble~~: confirmed 2026-12-07 (above).
7. ~~Today's header controls~~: confirmed 2026-12-07 (above).
8. ~~The walk~~: confirmed 2026-12-07 (above).
