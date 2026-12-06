# Spec: Kalil as a professional tool with a face (014) → v1.9.4

**Status:** Approved by the owner on 2026-12-06. He approved the v4 mockups („ואו מצויין“), including the professional charts. The architect then ran a fresh-context review and folded its 25 findings into this text (`docs/reviews/2026-12-06_014-architect-review.md`). Build after 1.9.3 ships.
**Decisions:** D-103…D-110. **Risks:** R77…R82. **Principle:** P17. **QA flows:** F77…F84. **Tasks:** T660…T691.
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
- **The roles:** every area colour is four roles, in light and dark:
  - `accent`: marks, rings, bars and buttons;
  - `container`: the tile and area-screen background;
  - `onContainer`: text on the container;
  - `track`: the empty part of a ring or bar.
- **Text tone:** a fifth role, `text`, is the §P text tone that carries numbers and labels in the area's colour (for example, the meal total). The accent is never used for text below 18/700.
- **One source of truth:** `KalilAreaColors` **replaces** the per-area entries of `KalilDataColors`, and the old fields delegate to it. Notifications and the fasting Live Update read the same accents.
- **Same in every theme.** A user who learned "water is blue" keeps that.
- **Contrast (SC-V2):**
  - text: ≥ 4.5:1;
  - accent marks against the surface, the track and the container: ≥ 3:1;
  - white text on an accent button: ≥ 4.5:1.
  The values in plan §1.1 already pass. The food accent was darkened to `#B5631C` because `#C8742A` was below 3:1 on its own track and container.
- **Out of scope:** widgets keep their colours until their own task (Out).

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
  - body 15/400, small body 14/400, label 13/500, **minimum 12, axis labels included**;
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
  - **Data never bounces:** rings, bars, lines and counting numbers use damping 1.0 (no overshoot), so a mark never shows a wrong value or crosses the goal line on its way.
- **Tokens:**
  - **existing, kept:** `ringFill`, which is no-bounce, and `stagger`, which is 40 ms with a cap of 6;
  - **one new:** `countUp`, 600–900 ms with `EaseOutCubic`, for numbers.
- **Reduce motion** (the system "remove animations" or Kalil's own setting):
  - every spatial motion becomes a 150 ms fade or nothing;
  - rings and numbers jump to their final value;
  - the bubble stands still.
- **Nothing animates off-screen or in the background** (SC-B2).

### FR-V04 Haptics
The design-system §D vocabulary stays. This feature adds three uses:
- **chart scrub:** `SEGMENT_TICK` per day crossed;
- **save moment:** `CONFIRM`;
- **close day:** `CONFIRM` once.

---

## B. The frame

### FR-V10 Floating navigation (D-105)
- **Replaces:** `ShortNavigationBar` (`KalilApp.kt`). The four destinations and their routes stay the same: היום · אוכל · התקדמות · עוד.
- **The pill:**
  - 64 dp high, 16 dp above the gesture inset, with the FAB beside it;
  - **colours from the theme:** container `primary`, selected item a pill in `primaryContainer`, labels `onPrimary`. In the default „קליל“ theme that is ink and mint, as in the mockups.
- **Font scale ≥ 1.5:** unselected items show their icon only, and their labels stay in semantics; the selected item shows icon and label. **No label is ever ellipsized** (§P).
- **The Claude unread dot** sits on „עוד“, because Claude lives in More (D-87).
- **It never hides on scroll** (§P: the bar and the change bar never hide). The 1.9.4 mockup's hide-on-scroll is dropped.
- **The change bar** floats directly above the pill, full width minus the gutters, and the stack caps at 120 dp (§P). Every scrolling screen's bottom padding is the measured height of the stack (pill + change bar when shown + 16), including the change bar's two-line form at 200 %.

### FR-V11 The „+“ button (D-109, amends 011 FR-H05 and design-system §P C5)
- **Owner choice:** he chose "a floating bar and a fixed „+“" in the 2026-12-06 grill. So the FAB is part of the frame on the **four tabs, Today included**. It is not on area screens (they have their own bottom pill), the full chart view, Settings, sheets or medication routes.
- **Tap:** opens **the same „+“ sheet as 1.9.3** (`KalilFabMenu`: the Claude/paste row, barcode, manual, My foods, water, weight, workout, craving), restyled.
  - Every entry keeps its place and tap count, so the SC-H4 rows keep their home.
  - Add food is the first entry.
- **Long-press:** the direct Claude camera (`CaptureFab` `onLongClick`), unchanged. The same action is also visible in the sheet (P8, two ways).
- **Today's "one primary action":** the FAB belongs to the frame, not to the screen. Today's own primary action stays the next-step card.

### FR-V12 Screen header with the bubble (D-104)
- **Where:** one shared header on Today, Food, Progress and More, and on every area screen.
- **Layout:**
  - **tabs:** the bubble at the start side, 56 dp (new `BubbleSize.HEADER`), then title 26/800 and subtitle 13, with up to two actions or one chip at the end;
  - **area screens:** back (48), title and subtitle, and the bubble at the end.
- **Distance (SC-B3):** the header bubble's bounds must be ≥ 48 dp from any calorie, weight, protein or BMI text. If a screen's layout can't keep that, it drops the header bubble. On Food the day summary sits below a 24 dp header gap to keep it (plan §4).
- **When there is no bubble:**
  - on medication routes;
  - on any sheet or card showing the medication low-intake line (009 FR-RX23), including close-day;
  - when an empty state or an in-card bubble (Claude reading, life mode) is on screen, because there is one bubble per screen.

### FR-V13 The bubble reacts to actions and time, never to values (D-104, amends D-100)
- **Time bands** (the logical day starts at 04:00):

| Time | Bubble (header) | Greeting (Today) |
|---|---|---|
| 04:00–10:59 | MORNING | בוקר טוב |
| 11:00 – the close-day time (default 21:00) | the screen's companion (Today: FOOD) | 11:00–16:59 צהריים טובים, 17:00–20:59 ערב טוב |
| close-day time – 03:59 | SLEEPY | לילה טוב (from 21:00) |

- **Events (one-shot):**
  - a logging save (food, water, weigh-in, workout): NICE_JOB hop for 1.8 s;
  - a closed day: CLOSED;
  - Claude reading: THINKING.
- **Never an input:** any value, target, trend, streak, weight change, over-target day, goal reached or missed meal. The same save gives the same frames whatever the numbers (SC-V5).
  - The v4 idea "the bubble raises a cup at the water goal" is dropped, because it is a reaction to a value.
- **Final sizes:** SMALL 40, **HEADER 56 (new)**, MEDIUM 72, LARGE 160. The empty day uses LARGE 160, and close-day uses MEDIUM 72 (as in 013).

---

## C. Screens (full per-screen spec in [ux-flows.md](./ux-flows.md))

### FR-V20 Today
**Order of items.** This is the 1.9.3 keys, in the 1.9.3 order, nothing removed:

| # | Key | 1.9.4 |
|---|---|---|
| 1 | `backup` | the existing banner (data safety stays first) |
| 2 | `sleep_line`, `what_moved` | restyled |
| 3 | header | `ScreenHeader` |
| 4 | `hero` | `RingCluster`. **While a fast is active** (`TodayLayoutPolicy` `Hero.FASTING`), the hero is the fasting hero in the fasting container, with its fast actions unchanged. Medication module on: the protein-first line (009 FR-RX20) and the protein-gap chips (FR-RX21) sit inside the hero card under the macro rings, with no bubble on screen while they show. |
| 5 | `past`, `ahead`, `next` | restyled `NextActionCard` (ink; dark: mint) |
| 6 | `spotlight`, `coach_cards` | restyled. Coach tip 2's copy is updated, because home now has a FAB (copy.md) |
| 7 | `areas` | the area tiles (below) |
| 8 | `med`, `status`, `footer` | restyled, with no bubble near `med` |

**The hero card (`RingCluster`):**
- **Rings:**
  - a calorie ring of 150 dp (stroke 15) with „N“ 40/800 and „קק״ל נשארו“;
  - three macro rings of 42 dp (stroke 6), each with a name and „85/140 ג׳“.
- **Footer:**
  - „אכלת 1,130 מתוך 1,950“;
  - the **Food card's action from 011:** „+ הוסף“, or „פתח מחדש“ on a closed day;
  - a tap anywhere else on the card opens Food.
- **Over target:** „120 קק״ל מעבר ליעד“. No minus, no red; the ring is full, and the over-lap is drawn in the same accent at 40 %.

**Area tiles:**
- **Layout:** 2×2, 120 dp, corner 28, in area colours.
- **Each tile keeps its one quick action (D-86):**
  - water: „+250“;
  - weight: „שקילה“;
  - movement: „+ אימון“;
  - fasting: „התחל“ or „סיים“ by state.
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
| Target tab | the Calories full view › „איך נקבע היעד“ |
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
- **Amounts:** four buttons: +150, +250, +500, and a visible **„עוד“**, which opens the amount and drink sheet. Long-press stays a shortcut; TalkBack gets custom actions (P8, 003 FR-E09).
- **Then:** today's drinks, and the water chart with the user's own goal.

**Weight:**
- **The chart card is the hero:** the weight container, with the readout „מגמה היום 92.6 ק״ג“ and the change over the range.
- **„הדרך ליעד“:** a bar and „עברת 42% מהדרך“. The percentage comes from `:core` `GoalProgress` (test-first): `(start − trend) / (start − goal)`, clamped to 0–100, LOSS mode only. In maintenance or gain the card reads „שמירה על משקל“ with no %. There is no date, no forecast and no "safe pace" claim.
- **Lists:** recent weigh-ins, and „כל השקילות“ (the full history).
- **„שקילה“:** opens the weigh-in sheet. **Typed entry stays the default.** The ± 0.1 steppers are the second way (P8). The 1.9.3 outlier confirmation (`WeightTrend` `OUTLIER_KG`) is unchanged; a confirmed weigh-in enters the trend as it does today.
- **No red, no praise for a loss, no sad bubble.**

**Movement:**
- **Hero:** a steps ring of 136 dp, „עוד 1,760 ליעד“, and one suggestion: „הליכה של N דקות“, where N = ⌈remaining ÷ 100⌉ by D-83's cadence, computed in `:core`.
- **Then:** the steps chart, workouts („מהשעון“, D-95) and „+ אימון“. **Calories burned never appear** (D-97).

**Fasting (new area route `FastingDest`, D-110):**
- **What it is:** fasting has no area screen today (More › צום opens a Settings section). 1.9.4 adds `FastingDest`, built from existing parts:
  - `FastingHero`/`FastingTimer` as the hero (a 210 dp ring clock with a live `H:MM:SS`, and opens/closes times);
  - the week as 7 pills, from `FastHistory`;
  - „צומות קודמים“;
  - the lock-screen Live Update row;
  - „הגדרות צום“, which links to the existing Settings section;
  - one button that changes with the state: „התחל צום עכשיו“ or „סיים צום“.
- **Edits:** start, end and edit keep their 1.9.3 behaviour (D-88's fasting exception).
- **Fasting off:** no tile; More › צום opens the Settings section, as today.

### FR-V24 More
- **Six tiles (3×2, corner 28):**
  - שתייה, משקל, תנועה, צום (when fasting is on);
  - האוכל שלי, in the food roles;
  - Claude, in brand mint, with the unread dot.
- **With the module on:** „התרופה שלי“ is added as a neutral tile, with no bubble (P13).
- **Then the list:** שינויים, נמחקו לאחרונה, הגדרות, גיבוי, על קליל, and „צומות קודמים“ (the T463 route).
- **The backup row:** it shows when the last backup ran. A backup older than 48 h uses **the existing `BackupBanner` warning style** with „גבה עכשיו“. The 48 h rule lives in `:core`.

### FR-V30 Sheets
- **Shape:** corner 32 at the top, a grab handle, and a 45 % scrim.
- **Motion:** they enter with the spatial default spec and leave with predictive back.

### FR-V31 Add (one sheet, P11; D-90 behaviour unchanged)
- **Header:** „מה אכלת?“ and the meal chip, chosen by the time of day.
- **Search:** a 56 dp pill. The typed part of each result is underlined in the food text tone.
- **Three ways:** צלם (primary), ברקוד, Claude.
- **The list:** „בדרך כלל ב…“ before typing, results after. Each row has a „+“ (48 target).
- **Each „+“ saves that item at once, as today (D-90).** The row turns to ✓ and its change is journaled on its own.
- **The tray** is a floating 64 dp pill (amends §P MealTray, which was 56 dp and docked): „2 פריטים · 450 קק״ל · צהריים“ with **„סיום“**. „סיום“ only closes the sheet. Nothing waits in the tray unsaved, so process death loses nothing.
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
| Fast start / end | — | — | ring transition | yes |
| Edit, move, delete | — | — | yes | yes |
| Undo / redo | — | — | count back | the bar updates |
| Medication writes | — | — (P13) | — | per 009 |
- **Inside Add:** the row ✓ and a pulse of the tray count replace the FAB morph. The hop plays once, when „סיום“ returns to the screen that opened Add.
- **Under reduce-motion:** only the change bar. **Haptic:** CONFIRM on logging writes.

### FR-V41 Empty and first-time states
- **No screen is ever blank.** An empty day shows the LARGE bubble (160) for the time band, one sentence and two actions.
- **Food:**
  - until 11:00: „יום חדש, דף נקי“, with „צלם ארוחה“ and „כמו אתמול בבוקר“ (shown only if yesterday had a breakfast);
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
- **Area tile → area screen:** a shared element (`kalilShared`): the container grows in 500 ms, then the content fades in. Predictive back shrinks it to the tile.
- **Tabs:** fade through.
- **Full chart view:** it enters from the **end side** (left in RTL, right in LTR), with predictive back.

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
  - **it shows today's target.** Each point carries its own day target, and the readout shows the target of the selected day.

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
- **Drag sideways:** the selection follows the finger, with a `SEGMENT_TICK` per day. Vertical drags still scroll the screen.
- **Tap the same day again, or change the range:** the selection clears.
- **No floating tooltip under the finger.**

### FR-G06 Accessibility
- **TalkBack:** the chart node reads a summary (copy `chart_a11y`).
- **Keyboard and switch access:** ←/→ move a day (left = older in both languages), Home/End jump to the ends, Escape clears.
- **The full view's table holds every value.**
- **Colour is never the only channel.**

### FR-G07 The full view (`ChartFullDest`)
- **The chart at 220 dp**, with the same range and selection.
- **Four summary tiles:**
  - bars: ממוצע ליום, הכי נמוך, הכי גבוה, and days at the goal. For calories that is within ±10 % of the day's target; for steps, at or above the goal; for protein, ≥ 90 % of the goal;
  - weight: מגמה עכשיו, שינוי בתקופה, שקילות, השקילה הנמוכה.
- **Calories only:**
  - „חלוקה ממוצעת“: a 28 dp bar of protein, carbs and fat as % of calories, with a legend in grams;
  - „איך נקבע היעד“, which is the old Target tab.
- **„כל הנתונים“:** a table, newest first, 31 rows, then „עוד N“. A row:
  - **day rows:** calories, protein and water open that day in Food or Water; weight opens that weigh-in's editor; steps rows don't open anything;
  - **week and month rows:** expand to their days.

### FR-G08 Chart motion
- **Data never bounces** (FR-V03).
- **Entering, or changing range or topic:** bars grow from the base (default spatial, damping 1.0, staggered left → right, 300 ms total); the line draws in 1,000 ms; then dots fade in.
- **The readout number:** `countUp`.
- **Reduce motion:** everything appears at once.

---

## E. Where the mockups are superseded
The v4 mockup is binding for look and feel. In these points this text wins, and the mockup was corrected where marked ✓:
1. ✓ Charts: today on the right, time left → right (FR-G02).
2. ✓ Food accent `#B5631C`, and numbers in the text tone (FR-V01).
3. ✓ The Add tray says „סיום“, and items save on „+“ (FR-V31).
4. ✓ Today tiles show their quick actions, and the hero has „+ הוסף“ (FR-V20).
5. ✓ Water has a visible „עוד“ (FR-V23).
6. ✓ The nav never hides on scroll (FR-V10).
7. ✓ The water goal is not a bubble trigger (FR-V13).
8. ✓ Close-day bubble MEDIUM 72, empty-day LARGE 160 (FR-V13).
9. ✓ The Progress tile „ימים מלאים“ becomes D-73's „ימים עם רישום“ (FR-V22). The mockup shows the tile; the build uses the existing 8-week `ConsistencyCard`.
10. ✓ „בקצב בטוח“ is removed from the weight road (FR-V23).
11. The weigh-in sheet is typed-first, with ± as the second way (FR-V23). The mockup shows only the steppers.
12. Progress shows every 1.9.3 card per D-110 (FR-V22). The mockup shows only the first two cards under the chart.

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
  - text and onContainer on the container: ≥ 4.5:1;
  - the accent against the surface, the track and the container: ≥ 3:1;
  - white on accent buttons: ≥ 4.5:1;
  - the text tone on the surface: ≥ 4.5:1.
- **SC-V3:** with reduce-motion on, a frame-clock test records no spatial animation on Today, Food, Add, a chart and the save moment.
- **SC-V4:** performance stays inside `docs/stack.md` §4. Today renders in < 300 ms and log → UI in < 100 ms. A Macrobenchmark of the Today and Food scrolls shows no frozen frames and < 5 % janky frames, against the T660 baseline.
- **SC-V5:** a structural test: `BubbleMood` has no value input, and the same save with opposite values gives identical bubble frames.
- **SC-V6:** the SC-B3 walk (013) is green on every header, tile and sheet:
  - every area container has a text label;
  - no bubble shows while the medication line shows.
- **SC-V7:** schema 6 and backup format 4 are untouched, as proved by kalil-migration's check.
- **SC-V8:** nothing is lost. Every 1.9.3 feature on Today, Progress and More has a 1.9.4 place, reachable in the same tap count (the T660 function table, checked at T687).
- **SC-G1:** the `ChartSeries` tests cover:
  - the four ranges;
  - every day kind in the FR-G03 table;
  - per-day targets;
  - the rolling week against the D-73 week;
  - the 04:00 logical day, DST and a year boundary;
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

### Assumed, to confirm (T660 logs these in `ops/questions.md`; the builder asks at the end)
1. **Chart direction:** today on the right, as in 1.9.3 (R-02). The other option is today on the left, as in the v4 mockup, which would need an owner amendment of R-02.
2. **„+“ on Today:** a tap opens the full „+“ sheet, as on the other tabs. The other option is that it opens Add food directly, which loses the sheet's other entries from one tap.
3. **Progress topics:** קלוריות · משקל · צעדים · חלבון (D-107).
4. **The "near target" band** for calories is ±10 % of the day's target.
5. **The year range** is the last 12 months. Older days live in the full view's table, Food's 📅 list and „כל השקילות“.
