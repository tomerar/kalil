# Spec: Kalil as a professional tool with a face (014) → v1.9.4

**Status:** Approved by the owner on 2026-12-06. He approved the v4 mockups („ואו מצויין“), including the professional charts. Build after 1.9.3 ships.
**Decisions:** D-103…D-108. **Risks:** R77…R82. **Principle:** P17. **QA flows:** F77…F84. **Tasks:** T660…T689.
**No schema change, no backup change.** Schema 6 and backup format 4 stay. Every number on screen comes from data Kalil already stores. New aggregations (the chart series) live in `:core` and are written test-first.

**Mockups (approved, binding):**
- [mockups.html](./mockups.html): the v4 file, 13 screens, live animations, with the per-screen spec beside each phone.
- Published copy: https://claude.ai/artifact/3bY6kCUrW8eTsWjTquU8hE
- Still images: [`screens/`](./screens/).

**Inputs:**
- `docs/reviews/2026-12-06_194-design-grill.md`: the owner's answers from four rounds.
- v1, v2 and v3 of the mockups (linked there).
- The design-critique and accessibility review of v1.
- The dataviz method for the charts.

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
  - Every flow keeps its tap budget.
  - 1.9.4 changes how Kalil looks and moves, and how its data is read. It does not change what Kalil does.

## Principle P17 — one colour per area, data you can read
- **Colour as a map:** every area owns one strong colour and uses it everywhere it appears: its home tile, its screen, its chart and its icon. Food/calories `#C8742A`, water `#1D6FC2`, weight `#1E7A5A`, movement `#D9475A`, fasting `#4C5FD5`. The macros keep protein `#7A5AF8`, carbs `#2B86B3` and fat `#A87E00`.
- **Data you can read:** every chart has:
  - a value axis;
  - a goal line where there is a goal;
  - ranges;
  - tap and drag to read any day;
  - a full view with every number in a table.
  A chart that cannot be read is a decoration, and decorations are not allowed.
- **Calm stays calm:**
  - no red for "too much";
  - no score;
  - no face that reacts to a number.
  Colour shows *where* you are, never *how well* you did.

---

## A. Foundations

### FR-V01 Area colour roles
- **The roles:** every area colour is defined as four roles, in light and in dark. The exact values are in plan.md §1.
  - `accent`: marks, rings, bars and buttons;
  - `container`: the tile and area-screen background;
  - `onContainer`: text on the container;
  - `track`: the empty part of a ring or bar.
- **Contrast:**
  - text on a container must reach ≥ 4.5:1;
  - accent marks on the surface must reach ≥ 3:1;
  - white text on an accent button must reach ≥ 4.5:1. This is why water's button is `#1D6FC2`, not `#2E86DE`.
  - A test checks every pair (SC-V2).
- **Scope:** the roles extend design-system Part A §B (data colours) and do not replace it. Brand colours (P16: ink, cream, mint) stay the brand. Area colours are data.
- **The other four themes:** they keep their own primary, but **area colours are the same in every theme**. A user who learned "water is blue" keeps that.

### FR-V02 Shape, type and spacing
- **Corners:**
  - 12: small controls;
  - 16: inputs;
  - 22: the FAB (rounded square) and small tiles;
  - **28: cards and tiles**;
  - 32: sheets;
  - 40: hero media (the water glass);
  - full: pills, chips, the nav bar.
- **Type (Rubik):**
  - display 56/800, hero number 40/800, screen title 26/800, card title 20/700, small title 16/700;
  - body 15/400, small body 14/400, label 13/500, minimum 12;
  - **numbers in rows and axes use tabular figures. Hero numbers use proportional figures.**
- **Spacing:**
  - 16: screen gutter;
  - 12: between cards;
  - 16: inside cards;
  - 8: between items;
  - the floating bar sits 16 dp from the bottom edge, above the gesture inset.
- **Elevation:** none, except the floating nav, the FAB, the sheets and the change bar. Cards separate by colour, not by shadow.

### FR-V03 Motion system
- **The scheme:** `KalilTheme` moves to `MotionScheme.expressive()`. Today it is `standard()`, while `KalilMotion` already holds the expressive values (the swap was planned in D-31).
- **Tokens:**

| Token | Use | Value |
|---|---|---|
| spatial fast | FAB morph, chip select, bubble hop | 350 ms spring, damping 0.6 |
| spatial default | sheets, cards entering, tile→screen | 500 ms spring, damping 0.8 |
| spatial slow | rings filling, the full-chart open | 650 ms (rings 1,100 ms) |
| effects | colour, alpha, dimming | 150–300 ms, no overshoot |
| stagger | lists and cards entering | 60 ms per item, max 6 items (then all at once) |
| count-up | numbers that change | 600–900 ms, ease-out cubic |

- **Reduce motion** (system "remove animations" or Kalil's own setting):
  - every spatial motion becomes a 150 ms fade or nothing;
  - rings and numbers jump to their final value;
  - the bubble stands still.
- **Nothing animates off-screen or in the background.** This is the same rule as SC-B2.

### FR-V04 Haptics
The design-system §D vocabulary stays. This feature adds:
- **chart scrub:** one `SEGMENT_TICK` per day crossed;
- **the save moment:** `CONFIRM`;
- **close day:** `CONFIRM` once;
- **nothing else:** no haptic on scroll or on entry animations.

---

## B. The frame

### FR-V10 Floating navigation + „+“
- **Replaces:** `ShortNavigationBar` in `KalilApp.kt`.
- **The pill bar:** 64 dp high, 16 dp from the bottom, full width minus 16 + 16 + the FAB. Ink background in light, `#1B332B` in dark.
- **Four destinations:** היום · אוכל · התקדמות · עוד.
  - The selected one is a mint pill with ink text, bold.
  - The others are cream text.
- **The „+“ FAB:**
  - 64 dp, corner 22, mint, with an ink „+“;
  - tap opens Add (FR-V31);
  - long-press keeps today's menu (D-87, the Claude entry).
- **Hiding:**
  - while scrolling down, the bar slides 96 dp down (spatial fast);
  - scrolling up or reaching the end brings it back;
  - it never hides while the change bar is showing.
- **Content padding:** every scrolling screen adds bottom padding of 64 + 16 + 16 dp, so the last item is never under the bar.
- **Tap budgets:** unchanged. The bar and the FAB keep the same routes.

### FR-V11 Screen header with the bubble
- **Where:** one shared header on every main screen (Today, Food, Progress, More) and every area screen (Water, Weight, Movement, Fasting).
- **Layout:**
  - the bubble at the start side, 56 dp (new `BubbleSize.HEADER`);
  - title 26/800, subtitle 13 below it;
  - up to two 44 dp icon actions, or one chip, at the end.
- **Kind:** the bubble's kind is the area's companion (013 plan §2). On Today it follows the time of day (FR-V12).
- **Area screens:** the back arrow comes first, then the title, and the bubble sits at the end.
- **On medication routes:** the header has no bubble (P13).

### FR-V12 The bubble reacts to actions and time, never to values (amends D-100, see D-104)
- **Allowed triggers:**
  - time of day: MORNING until 11:00, then the area companion, then a calm evening kind from the close-day time;
  - a save (FAB, „כרגיל“, a water button, a weigh-in): a NICE_JOB hop for 1.8 s, then back;
  - a closed day: CLOSED;
  - Claude reading: THINKING;
  - an empty day: the large empty-state bubble (FR-V41).
- **Never a trigger:**
  - any value, target, trend, streak, weight change, over-target day or missed meal;
  - the same save hop plays whether the weight went up or down.
- **Distance:** the bubble is never in the same row as a calorie, weight, protein or BMI number, and never within 48 dp of one. The header sits above the hero, and SC-B3's semantics walk still applies.
- **One per screen:** an empty state replaces the header bubble; it does not add a second one.

---

## C. Screens (the full spec per screen is in [ux-flows.md](./ux-flows.md); the visual reference is mockups.html)

### FR-V20 Today
- **Header:** the bubble (time of day), a greeting by time, the date, and the „השבוע X מתוך Y“ chip (D-73).
- **Hero card:**
  - a calorie ring of 150 dp (stroke 15, calorie accent) with „N“ (40/800) and „קק״ל נשארו“;
  - three macro rings of 42 dp (stroke 6) for protein, carbs and fat, each with a name and „85/140 ג׳“;
  - a footer: „אכלת 1,130 מתוך 1,950“ and „3 ארוחות נשארו“.
  - **Over target:** „120 קק״ל מעבר ליעד“, with no minus and no red. The ring is full and a thin second lap shows the rest.
- **Next step:** the existing `NextActionCard` logic, restyled. A 28-corner card, ink in light and mint in dark, with one question (20/700) and up to two 48 dp buttons: „צלם“ (filled) and „כרגיל · N“ (outlined). With no usual yet, the second button is „+ הוסף“.
- **Four area tiles (2×2, 120 dp, corner 28), each in its area colour:**
  - water: a live wave fill and its „+250“;
  - movement: steps and goal;
  - weight: a trend sparkline and „מגמה 92.6“;
  - fasting: window state and end time.
  - Tap opens the area with a shared-element transition (FR-V50). Each tile keeps its one quick action (D-86).
- **Kept from 011–013:** backup banner, sleep line, what-moved card, medication card (no bubble), day footer, and the change bar. They keep their order and their rules. Only their shape and colour follow FR-V02.
- **200 % font:** the macro rings move into one row above their names; the hero number grows to 56 at most.

### FR-V21 Food (timeline)
- **Header:** the bubble (FOOD), and the „שינויים“ and 📅 actions (D-87).
- **Day summary:** „1,130 מתוך 1,950 קק״ל“ (20/800, calorie accent) and a thin 8 dp macro bar split by grams. Swiping on this row, or tapping ‹ ›, changes the day (P5: two ways).
- **The timeline:** a 40 dp rail with time, dot and line, beside one card per meal slot.
  - **Logged meal:** solid calorie dot; the card shows the items (initial square 36, name, amount, kcal, macro dots).
  - **The meal now:** a 2 dp brand outline, an „עכשיו“ chip, a dot pulsing every 2 s, and three 44 dp buttons: „צלם“, „כרגיל · N“ and „+ הוסף“.
  - **Later meal:** a dashed outline and „בהמשך“; tapping it opens Add for that meal.
  - **More than 4 items:** „עוד N“ expands them in place.
- **Item rows stay as in 012 D11-06.** Tap opens the editor; ⋮ gives „העבר“ and „העתק להיום“. **No swipe delete** (D-89).
- **A closed day (D-94):** „היום סגור ✓ · פתח מחדש“ replaces the buttons.

### FR-V22 Progress
- **Header:** the bubble (PROGRESS) and the week dates.
- **Topic selector** (48 dp segmented, the indicator slides with a spring): **קלוריות · משקל · צעדים · חלבון** (D-107).
- **One chart card** per topic (FR-G01…G08). Below it:
  - two stat tiles: „ימים מלאים 6/7“ and „חלבון בממוצע“;
  - the insight card. The existing insights logic is restyled in the weight container.
- **Where the old tabs go** (D-107):
  - **Target:** its content moves into the Calories full view, section „איך נקבע היעד“, with the „איך זה מחושב?“ link from 013;
  - **Workouts:** the list stays in Movement (it is already there);
  - **Insights:** they become the insight card.

### FR-V23 Area screens — one family
- **Water, Weight, Movement and Fasting share one layout:**
  - header (back, title, subtitle, bubble);
  - a **hero in the area colour**;
  - the area's chart (FR-G);
  - its list;
  - one primary action (60 dp pill, ink) floating at the bottom.
- **Water:**
  - a 270 dp glass (corner 40) with a live wave at the day's percentage and „1.3“ (60/800);
  - three 56 dp amounts, +150, +250 and +500 (long-press for another amount or a drink with calories);
  - today's drinks list.
  - Reaching the goal: the glass is full and the bubble raises a cup once. The trigger is the save, not the amount.
- **Weight:**
  - the chart card *is* the hero: weight container, readout „מגמה היום 92.6 ק״ג“, the change in the range;
  - then „הדרך ליעד“ (a 10 dp bar, „עברת 42% מהדרך“, with no date and no forecast);
  - recent weigh-ins;
  - „שקילה“, which opens the weigh-in sheet (± 0.1, long-press repeats).
  - **No red, no praise for a loss, no sad bubble.**
- **Movement:**
  - a steps ring of 136 dp with „עוד 1,760 ליעד“ and one simple suggestion;
  - the steps chart;
  - workouts (watch ones marked „מהשעון“, D-95);
  - „+ אימון“.
  - **Calories burned never appear** (D-97).
- **Fasting:**
  - a 210 dp ring as a clock (state, a live `H:MM:SS`, opens and closes);
  - the week as 7 pills (full, shorter, today);
  - the lock-screen Live Update row;
  - one button that changes with the state: „התחל צום עכשיו“ or „סיים צום“.

### FR-V24 More
- **Six area tiles** (3×2, corner 28, in area colours): שתייה, משקל, תנועה, צום, האוכל שלי, Claude. When the module is on, „התרופה שלי“ is added as a neutral tile without a bubble (P13).
- **Then one list:** שינויים, נמחקו לאחרונה, הגדרות, גיבוי, and על קליל (mint icon).
- **The backup row:** it shows when the last backup ran. If no backup has run for 48 h, the row becomes an orange card with „גבה עכשיו“.

### FR-V30 Sheets
- **Shape:** corner 32 at the top, a grab handle, and a 45 % scrim.
- **Motion:** they enter with the spatial default spring and leave with predictive back.

### FR-V31 Add (one sheet, P11)
- **Header:** „מה אכלת?“ (26/800) and the meal chip „צהריים ▾“, chosen by the time of day.
- **Search:** 56 dp pill with a 2 dp brand outline. The keyboard opens at once, and the typed part of each result is underlined in the calorie accent.
- **Three ways:** צלם (ink, primary), ברקוד, Claude (64 dp tiles).
- **The list:**
  - before typing: „בדרך כלל ב…“ (UsualNow);
  - after typing: results, the user's own first, then the bank;
  - each row ends in a 44 dp „+“ that turns into a calorie-accent ✓.
- **The tray (D-90):** a floating 64 dp pill appears after the first item: „2 פריטים במגש · 450 קק״ל · צהריים“ with „שמור“.
- **Saving:** the sheet closes, then the save moment (FR-V40) plays where it started.

### FR-V32 Close the day (P12)
- **Content:**
  - the CLOSED bubble (104 dp), shown only when everything is logged;
  - „הכול רשום“ and one sentence;
  - the meals with ✓, drawn one by one;
  - open meals show the three chips: כרגיל, קלה, לא אכלתי.
- **„לסגור את היום“:** it becomes „היום נסגר ✓“, and the sheet leaves after 900 ms.
- **No calorie total on this sheet.** The bubble is here, so no number may be near it.

### FR-V40 The save moment (every save, everywhere)
1. The FAB's „+“ rotates into ✓ and the FAB becomes a circle, ink with a mint check (spatial fast).
2. The header bubble hops and shows NICE_JOB for 1.8 s.
3. Every number the save changed counts up to its new value, and rings re-fill.
4. The change bar appears, named by the change, with „בטל“ (D-89: persistent, no timeout).
- **Under reduce-motion:** step 4 only. **Haptic:** CONFIRM.

### FR-V41 Empty and first-time states
- **No screen is ever blank.** An empty day shows the large bubble (170 dp) for the time of day, one sentence and two actions.
- **Food:**
  - until 11:00: „יום חדש, דף נקי“ with „צלם ארוחה“ and „כמו אתמול בבוקר“ (shown only if yesterday had a breakfast);
  - 11:00–17:00: „מה אכלת היום?“;
  - from 17:00: „עוד לא רשמת היום. אפשר בקירוב“ with „הערכה גסה“ (P12).
- **Charts in the first week:** they show the days that exist, with „אחרי שבוע אראה ממוצע“.

### FR-V42 Claude
- **The screen:** the THINKING bubble in the header, connection status, and filter chips (הכל · סיכומים · תיקונים · תובנות).
- **Message cards:**
  - title, one sentence, up to three data chips in area colours, and at most one action;
  - **a correction never saves without „עדכן“** (constitution).
- **A new message:** three "typing" dots, then the card springs in. Existing cards never move.

### FR-V50 Transitions
- **Area tile → area screen:** shared element (`kalilShared` in `SharedTransitions.kt`). The tile's container grows into the screen's background in 500 ms, and the content fades in after 250 ms.
- **Back:** with predictive back, the screen shrinks toward the tile while the gesture runs.
- **Tabs:** fade through, 300 ms. No slide between tabs.
- **Full chart view (FR-G07):** it enters from the start side, which is the left in RTL, with the spatial default spring. It leaves with predictive back.

---

## D. Charts (owner v4 feedback, D-106)

**One component, `KalilChart`, for every chart in the app.** That covers Progress (4 topics), Weight, Movement, Water's week and Fasting's week.

### FR-G01 Anatomy
- **Readout (72 dp, above the plot):**
  - label 13, value 30/800, detail 13;
  - nothing selected: the range summary („ממוצע יומי · השבוע“, „1,880 קק״ל“, „1.11–7.11 · יעד 1,950“);
  - a day selected: its date, its value and its detail (calories → „יעד 1,950 · חלבון 128 ג׳“; weight → „שקילה 92.4 · מגמה ביום הזה“).
- **Range selector:** שבוע · חודש · 3 חודשים · שנה. It is 36 dp high inside a 48 dp touch target.
- **Plot:** 170 dp in a card, 220 dp in the full view, plus a 22 dp band for the x labels.
- **The full-view button:** „⤢“, 44 dp, at the readout's end.

### FR-G02 Axes and grid
- **The value axis:**
  - on the right (the start side in RTL), 3–4 round ticks: 0 · 1,000 · 2,000 for kcal, 0 · 4K · 8K · 12K for steps, one-decimal kg for weight;
  - hairline grid lines (1 dp, solid, the line colour), never dashed;
  - bars always start at 0. The weight line uses a padded min–max domain.
- **The time axis:**
  - today is always at the left, and time runs right to left;
  - labels: day letters for a week; a date every 7 days for a month; every 3rd week for 3 months; every 2nd month for a year;
  - today's label is bold „היום“.

### FR-G03 Marks
- **Bars:**
  - at most 24 dp wide (about 62 % of the slot);
  - 4 dp rounded at the top, square at the base;
  - one colour per series (the area accent);
  - today is drawn at 45 % because the day isn't over;
  - **a day over the goal is the same colour as every other day.**
- **A day not logged:** a 5 dp grey dot at the base, never a 0 bar. Averages skip it.
- **The weight line:**
  - the trend line is 2.5 dp; weigh-ins are 35 % dots, hidden in the year range;
  - today's point has a 2 dp ring in the card colour.
- **The goal line:** solid, 1.5 dp, ink at 55 %. Its value is bold on the axis, with „יעד“ above it.

### FR-G04 Ranges and aggregation (in `:core`, D-106)
| Range | Points | Value |
|---|---|---|
| שבוע | 7 days | day value |
| חודש | 30 days | day value |
| 3 חודשים | 13 weeks | the average of the week's logged days, with „N מתוך 7 ימים רשומים“ |
| שנה | 12 months | the average of the month's logged days, with „N ימים רשומים“ |
- **Weight** always plots daily points (trend + weigh-ins), whatever the range.
- **What averages skip:** today's partial day and unlogged days. Weekly and monthly points use only logged days.
- **Logical day:** the D-73 logical day (04:00) decides which day a value belongs to.

### FR-G05 Reading a day
- **Tap a bar or point:** it is selected, the others dim to 30 % (150 ms), and the readout shows that day. On a line, a 1 dp vertical crosshair is drawn.
- **Drag sideways:** the selection follows the finger, day by day, with a `SEGMENT_TICK` per day. Vertical drags still scroll the screen.
- **Tap the selected day again,** or change the range: the selection clears and the summary returns.
- **The readout, not a floating tooltip,** carries the value, because the finger hides what is under it.

### FR-G06 Accessibility
- **TalkBack:** the chart node reads a summary: „קלוריות, שבוע. ממוצע יומי 1,880 קק״ל. יעד 1,950. הנתונים המלאים במסך המלא.“
- **Keyboard and switch access:** arrow keys move by day, Home/End jump to the ends, Escape clears.
- **The full view's table holds every value,** so nothing depends on seeing the chart.
- **Colour is never the only channel:** the goal line has a text label, and today has a text label.

### FR-G07 The full view
- **The same chart, larger** (220 dp), with the same range and selection.
- **Four summary tiles for the range:**
  - bars: ממוצע ליום, הכי נמוך, הכי גבוה, ימים ביעד (calories: within ±10 % of the target; steps: at or above the goal; protein: ≥ 90 % of the goal);
  - weight: מגמה עכשיו, שינוי בתקופה, שקילות, השקילה הנמוכה.
- **Calories only:** „חלוקה ממוצעת“, a 28 dp segmented bar of protein, carbs and fat as % of calories, with labels inside and a legend with the grams.
- **Calories only:** „איך נקבע היעד“, which is the old Target tab (D-107).
- **„כל הנתונים“:** a table, newest first. Rows are days, or weeks and months for the long ranges. A row opens that day in Food. Long ranges show 31 rows, then „עוד N ימים“ expands the rest.

### FR-G08 Chart motion
- **Entering, or changing range or topic:** bars grow from the base (550 ms spring, staggered right → left, 300 ms total); the line draws in 1,000 ms; then dots fade in.
- **The readout number** counts from its old value (600 ms).
- **Reduce motion:** all of it appears at once.

---

## Out (ponytail)
- **A new chart library.** Vico 3.3.1 is already in the project.
- **New data:**
  - no burned calories (D-97);
  - no sleep chart (D-96);
  - no new table, column or backup field.
- **Zoom, pan or pinch inside a chart:** the range replaces them.
- **Landscape layouts:** Kalil stays portrait-first, and charts simply stretch.
- **A tablet or two-pane layout.**
- **Per-user colour choice for areas.**
- **Lottie or any animation library.** All motion is Compose and the bubble is a frame swap (013).
- **New moments art (32–40):** NICE_JOB stands in, as in 013.
- **A Glance widget redesign:** that is a separate small task, later.

## Success criteria
- **SC-V1:** every flow keeps its tap budget, checked by the existing SC-H3/SC-H4 tap tests, unchanged.
- **SC-V2:** `ThemeContrastTest` is extended to the area roles. Text on a container is ≥ 4.5:1 and marks on the surface are ≥ 3:1, in light and dark, in all five themes.
- **SC-V3:** with reduce-motion on, a frame-clock test records no spatial animation on Today, Food, Add, a chart and the save moment.
- **SC-V4:** performance stays inside `docs/stack.md` §4. Today renders in < 300 ms, log → UI update in < 100 ms, and the Macrobenchmark shows no frozen frames when scrolling Today and Food, with < 5 % janky frames.
- **SC-V5:** the bubble never reacts to a value. A test feeds the same save with the weight up and with the weight down, and with calories under and over the target, and asserts the same bubble kinds and frames.
- **SC-V6:** the SC-B3 walk (013) is green on every new header, tile and sheet.
- **SC-G1:** the `:core` `ChartSeries` tests cover:
  - week, month, 3-month and year aggregation;
  - unlogged days skipped;
  - today's partial day excluded from averages;
  - the logical day at 04:00, DST and a year boundary;
  - weight daily points in every range.
- **SC-G2:** every chart has a TalkBack summary, keyboard day-stepping and a full view whose table matches the plotted values (a test compares them).
- **SC-G3:** no chart draws a 0 bar for an unlogged day, and none draws an over-target day in a different colour (screenshot plus semantics test).
- **SC-V7:** schema 6 and backup format 4 are untouched, as proved by kalil-migration's check.

## Clarifications
### 2026-12-06 (owner, design grill: four rounds, all multiple choice)
- Personality: a precise, professional tool. References: Google apps and Yazio / MyFitnessPal.
- Colour: a lot, a strong colour per area. Background: follows the phone. Shapes: very rounded.
- Home: a calorie ring plus three macro rings, with dense, organised information.
- The bubble: "the face of the app", on every screen, reacting to what he did and never to numbers.
- Motion: elegant and alive (rings, a living bubble, transitions, the save moment), "a bit alive but elegant".
- Navigation: a floating bar and a „+“.
- v4 approval: „ואו מצויין“. Charts: professional, with breakdowns, the option to open them, and all the data visible.

### Assumed, to confirm (builder asks at the end)
1. **Progress topics:** they are קלוריות · משקל · צעדים · חלבון. The Target tab moves into the Calories full view, and workouts stay in Movement (D-107).
2. **The nav bar hides on scroll down.** The other option is that it always stays.
3. **The "within target" band** for calories is ±10 %.
4. **The year range** is the last 12 months. Data older than a year is reachable through Food's 📅 day list.
