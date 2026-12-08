# UX flows: screen by screen (014) → v1.9.4

**Binding visual reference:** [mockups.html](./mockups.html). Open it in a browser: every phone is live, and the spec sits beside it. The images below are stills of the same file. Where the spec and the mockup differ, the spec wins (spec §E).
**Units:** dp. **Numbers in the pictures are sample data.**
**Direction:** RTL first. In English, mirror everything **except the charts**: they are LTR in both languages, with time running left → right and today on the right (R-02, D-106).

Every screen section has:
- what the screen is for;
- its parts, top to bottom;
- its states;
- its motion;
- its accessibility;
- the rules it must keep.

The FR numbers refer to [spec.md](./spec.md).

---

## 0. The frame (FR-V10, V11, V12)
- **Nav:**
  - a floating pill, 64 high, 16 above the gesture inset, in theme colours;
  - **it never hides** on a tab; it is absent in the add flow;
  - at font scale ≥ 1.5, unselected items are icon-only;
  - the Claude dot sits on „עוד“.
- **FAB:**
  - 64, corner 22, `primaryContainer` (mint in „קליל“), on the four tabs only (D-109; in 1.9.3 it was on Food only);
  - **tap** → the „+“ sheet in the 1.9.3 order: Snap in Claude (or Paste), Add food, Barcode, Manual, Craving, Drinks, Weight, Workout;
  - **long-press** → snap in Claude (`CaptureMethod.CLAUDE`);
  - **the day:** on Food and Today, the day on screen (a past closed day asks the D-94 question); on Progress and More, today;
  - **hidden** on a day ahead, a closed day and in Food's selection mode, as in 1.9.3.
- **Change bar:** directly above the pill; the stack caps at 120. Screen bottom padding = the measured stack height + 16.
- **Header:** the bubble 56 at the start side, the title 26/800, the subtitle 13, and ≤ 2 actions or one chip at the end. No bubble on medication routes, with the low-intake line, or with another bubble on screen.
- **The bubble by time** (on tabs): from the day start (`dayStartHour`, default 04:00) to 10:59 MORNING; 11:00 to the close-day time the tab's companion (Today FOOD, Food FOOD, Progress PROGRESS, More SETTINGS); after the close-day time SLEEPY. Area screens always show their own kind.

## 1. Today (FR-V20)
<img src="screens/01-home.png" width="300" alt="Today"> <img src="screens/20-home-save-moment.png" width="300" alt="Today after a save"> <img src="screens/30-home-dark.png" width="300" alt="Today, dark">

**What it's for:** in two seconds it answers how much is left today and what to do now. It summarizes only (P14): no lists and no delete.

**Order:** the 1.9.3 keys in the 1.9.3 order (spec FR-V20 table): header, `backup`, `sleep_line`, CoachMark 0, `what_moved`, `safety_card`, `hero`, CoachMark 1, `past`/`ahead`/`next`, `spotlight`, `coach_cards`, `areas`, `med`, `status`, `footer`. The main parts:

| Part (top → bottom) | Spec |
|---|---|
| Header | `ScreenHeader`: bubble 56 (time band), the greeting 26/800 (`Greeting.forHour`, unchanged), the subtitle row ‹ date › (48 each; a swipe on the header changes the day too), then 📅 (the day list) and ⋮ (the 1.9.3 avatar menu items, „הגדרות“, „מה הטבעות אומרות“) |
| `backup`, `sleep_line`, `what_moved`, `safety_card` | as in 1.9.3, restyled; „מה זז“ › „הראה לי“ starts the walk (§15) |
| Hero card | corner 28, padding 16. `RingCluster`: calorie ring 150/15 with „820“ 40/800 and „קק״ל נשארו“ 13; three macro rings 42/6 with the name 14/700 and „85/140 ג׳“ 13 *(superseded by A-3: a protein ring only, when a protein target exists)*. Top row: the week chip „השבוע: 3 מתוך 3“ (D-73, moved from the header). Footer (the Food part): „אכלת 1,130 מתוך 1,950“, the per-meal line, **„+ הוסף“** (48; „פתח מחדש“ on a closed day); the Food part opens Food. **Ring tap** → the Calories full view at „איך נקבע היעד“; **long-press** → the day timeline. `CalcLink` under the card. |
| Hero while fasting | `Hero.FASTING`: the restyled `FastingSplitHero` / `FastingCard` in the fasting container, with its actions unchanged |
| Hero in a life mode | `Hero.CALM`: the 1.9.3 life-mode card, restyled |
| `past`, `ahead`, `next` | `NextActionCard`: corner 28, ink (dark: mint). The time line 13 at 85 %, the question 20/700, and two 48 buttons: „צלם“ filled with mint, and „כרגיל · 560“ with a 2 dp outline |
| `spotlight`, `coach_cards` | restyled; CoachMark 2 gets the new `coach_fab` text (copy.md); `coach_1…3` stay |
| Area tiles | 2×2, 120 high, corner 28, gap 12. Each tile has its name, value and **one action**: water = the last drink again („+330“, his own cup), weight „שקילה“, movement „+ אימון“, fasting „התחל“/„סיים“. Fasting off → weight spans both columns |
| `med`, `status`, `footer` | as in 1.9.3, restyled; no bubble near `med` |

**States**

| State | What shows |
|---|---|
| Over target | „120 קק״ל מעבר ליעד“; the ring is full, plus a thin second lap in the same accent. No minus, no red, the same bubble |
| No open meal | the next step offers water, a weigh-in, or „לסגור את היום“ (from the close-day time) |
| Closed day | the next step: „היום סגור ✓ · פתח מחדש“; the hero footer says „פתח מחדש“ |
| Active fast | the fasting hero |
| Medication module on, low intake | the protein-first line and the chips inside the hero card; **no header bubble** |
| Sick day / break (life modes) | the rings are replaced by the mode's card, with its bubble in the card; the header bubble is hidden (one per screen) |
| Viewing another day (`dayOffset ≠ 0`) | the header subtitle shows the date; the next step is hidden; the tiles show that day |
| 200 % font | the macro rings in one row above their names; the hero number ≤ 56; tiles grow taller |

**Motion**

| What | When | How |
|---|---|---|
| Cards enter | first open of the session | rise 14 + fade, `stagger` 40 (cap 6), spatial default |
| Rings | open, and after a save | fill from 0 (open) or from the old value (save) with `ringFill` (no overshoot); the numbers use `countUp` |
| Bubble | always | float ±3 % over 3.2 s, blink every 2.6–5 s (140 ms) |
| Save moment | a logging save | FR-V40: FAB „+“ → ✓ (350 spring), bubble hop + NICE_JOB 1.8 s, count-ups, the change bar |
| Water tile | „+N“ | the level rises (`dataSpatial`), the number counts, haptic CONFIRM |
| Tile → area | tap | shared element (FR-V50) |

**Accessibility**
- **TalkBack order:** the greeting, the hero (one sentence, copy.md §Today), the next step, the tiles, the other items, the nav.
- **The bubble:** decorative.
- **Each tile action has its own label,** for example „שוב כוס מים, 330 מ״ל“ and „שקילה חדשה“.

**Rules:**
- P14: summarize only;
- D-73: the consistency chip (in the hero);
- SC-H3: the „Opens Food“, „Add food“, per-meal and „+N“ selectors stay;
- D-86: one quick action per tile;
- D-104: the bubble never reacts to values;
- SC-B3: ≥ 48 from numbers, so the header bubble sits above the hero's top padding.

---

## 2. Food (FR-V21)
<img src="screens/02-food.png" width="300" alt="Food"> <img src="screens/33-food-dark.png" width="300" alt="Food dark">

**What it's for:** the only place to edit food. The day is a timeline: what was eaten, what is now, and what comes later.

| Part | Spec |
|---|---|
| Header | bubble FOOD, „אוכל“, date; actions „שינויים“ and 📅 (the day list), 48 each |
| Gap | **24** between the header and the day summary (SC-B3 distance) |
| Day summary | „1,130“ 20/800 in the food text tone + „מתוך 1,950 קק״ל“; ‹ היום › at the end (48 each); macro bar 8 high, three parts by grams, 2 dp gaps |
| Rail | 40 wide: time 12, dot (logged 14 solid accent; now 16 brand + pulse; later 12 outline), line 2 |
| Logged meal | card corner 28, padding 12/14: name 16/700 + total in the text tone; the 012 item rows (D11-06): initial square 36 (food container), name 14/700, „2 ביצים · 300“ 13, macro dots 7 |
| Now meal | 2 dp brand outline, chip „עכשיו“ (mint), buttons in 48 targets: „צלם“ (brand), „כרגיל · 560“ (track), „+ הוסף“ (outline) |
| Later meal | dashed outline 2, „בהמשך“; a tap opens Add for that meal |

**States:**
- **Empty day:** §12.
- **Closed day:** „היום סגור ✓ · פתח מחדש“, and ⋮ is limited to „פתח מחדש“ and „העתק להיום“ (D-94).
- **A photo waiting for Claude:** a thumbnail, „ממתין לפרטים“, and a small THINKING bubble *inside the card*. The header bubble is hidden while it shows.
- **More than 4 items:** „עוד N“ expands them in place.

**Motion:**
- **Opening:** the meals stagger in.
- **The pulse:** a mint ring expands from the "now" dot every 2 s.
- **„כרגיל“:** the buttons fade, the card shrinks to an item row (spatial default), the dot turns to the accent, and the sum and bar count up.
- **Changing the day:** the content slides 24 toward the swipe and comes in from the other side (300 ms).

**Accessibility:**
- each meal is a heading;
- the ‹ › buttons change the day as well as the swipe (P5);
- item rows announce „שקשוקה, 2 ביצים, 300 קלוריות“.

**Rules:** D-89 (no swipe delete), D-94 (a closed day locks food), 012 D11-06 (item rows), P8 (two ways).

---

## 3. Add (FR-V31)
<img src="screens/03-add.png" width="300" alt="Add"> <img src="screens/21-add-tray.png" width="300" alt="Add with tray">

**What it's for:** one place for every way to add food (P11). It stays the `AddFoodDest` route, drawn like a sheet; the nav is absent.
- **It opens from:** the „+“ sheet's first entry, „+ הוסף“ in a meal, and the hero's „+ הוסף“.
- **The meal** is chosen by the time of day.

| Part | Spec |
|---|---|
| Sheet | top corner 32, handle 40×5, scrim 45 %, top at 70 from the status bar |
| Header | „מה אכלת?“ 26/800 + the chip „צהריים ▾“ (opens MealPicker) |
| Search | a 56 pill with a 2 dp brand outline and a search icon; the keyboard opens at once; the typed part is underlined 2 dp in the food text tone |
| Two ways + scan | 2 tiles 64, corner 22: צלם (ink, primary) and Claude; the barcode is the scan icon inside the search field (012 FR-W61) *(superseded by A-9/A-37: „צלם ב-Claude“ + „הדבק“, then „הזן ידנית“, „האוכל שלי“, „צלם לאחר כך“)* |
| List | „בדרך כלל בצהריים“ before typing (UsualNow), „תוצאות“ after. A row: initial 36, name 14/700, „גביע · 240 · שלך“ 13, a round „+“ in a 48 target |
| Tray | a floating 64 pill (ink): „2 פריטים · 450 קק״ל · צהריים“ and a mint **„סיום“** button; its second line keeps the last change with „בטל“ and „סרוק עוד“ (012) |

**Saving (D-90, unchanged):**
- **Each „+“ saves that item at once.** The row turns to ✓, the item gets its own journal entry, and the change bar names it.
- **„סיום“ only closes the sheet.** Nothing waits in the tray unsaved.

**States:**
- **No results:** „לא מצאנו את ‚X‘“, with „הוסף ידנית“ and „רק קלוריות“ (007).
- **An item already added:** its row shows ✓ in the accent. Removing it is an undo in the change bar, as in 1.9.3.
- **A closed day:** the D-94 question comes **when the capture starts**: „יום שבת · 7.11 סגור. לפתוח אותו ולהוסיף?“.

**Motion:**
- **The sheet:** a spatial default spring.
- **The results:** a 150 ms cross-fade with a 50 ms stagger.
- **„+“ → ✓:** rotates (350 spring); the tray springs up on the first item; the tray count pulses.
- **„סיום“:** the sheet leaves, then the bubble hop plays once on the screen it came from.

**Accessibility:**
- the search field is labelled „חפש אוכל“;
- each row's „+“ reads „הוסף יוגורט 3% עם גרנולה“;
- after a save, TalkBack announces „נוסף“.

---

## 4. Progress (FR-V22)
<img src="screens/04-progress.png" width="300" alt="Progress"> <img src="screens/22-progress-day-selected.png" width="300" alt="A day selected"> <img src="screens/23-progress-weight.png" width="300" alt="Weight topic">

**What it's for:** trends, not single days. Four topics, each with one real chart, and every 1.9.3 Progress card in its place.

| Part | Spec |
|---|---|
| Header | bubble PROGRESS, „התקדמות“, and the range's dates („1.11–7.11“) |
| Topic selector | a 48 segmented pill; the ink indicator slides (spatial default): קלוריות · משקל · צעדים · חלבון |
| Chart card | `KalilChart` (§5) in a surface card, padding 14/14/8 |
| Cards under the chart | per topic (D-110, plan §4.1): `ConsistencyCard` „ימים עם רישום“ (D-73, 8 weekly bars); `WeeklySummaryCard` + „הסיפור של השבוע“ (calories); `MaintenanceCard` / `RegainNote` / the unconfirmed-weigh-in note and „כל השקילות“ (weight); „אימונים ←“ (steps); `PatternsCard` „תובנה“ |
| „עוד“ menu | keeps „צומות קודמים“ (2 taps, T463) |

**States:**
- **The first week:** „אחרי שבוע אראה ממוצע“ in the readout.
- **Unlogged days:** grey dots.
- **Maintenance mode:** the Weight topic shows `MaintenanceCard` first.

**Rules:**
- D-107: the topics;
- D-110: every card keeps a place. The Target tab goes to the Calories full view; workouts are in Movement.

---

## 5. Charts (FR-G01…G08)
<img src="screens/05-charts.png" width="300" alt="Full chart view"> <img src="screens/31-charts-dark.png" width="300" alt="Full chart view dark">

**One component everywhere.** The chart is LTR in both languages. Anatomy, top → bottom:

```
┌──────────────────────────────────────────┐
│ [⤢]                 ממוצע יומי · השבוע   │  ← readout label 13
│                          1,880 קק״ל      │  ← value 30/800 + unit 13
│               1.11–7.11 · יעד 1,950      │  ← detail 13
│ ┌ שנה ─ 3 חודשים ─ חודש ─ [שבוע] ┐       │  ← range, 48 targets
│                                    3,000 │  ← axis (right), 12 sp, hairline grid
│  ▇▇   ▇▇   ▇▇   ▇▇   ▇▇   ▇▇   ░░  יעד  │
│ ─────────────────────────────── 1,950 ── │  ← goal line 1.5, ink 55 % (today's target)
│  ▇▇   ▇▇   ▇▇   ▇▇   ▇▇   ▇▇   ░░  1,000 │  ← today at 45 % (right)
│ ───────────────────────────────────── 0  │
│ א׳   ב׳   ג׳   ד׳   ה׳   ו׳   היום        │  ← time runs left → right
└──────────────────────────────────────────┘
```

**Marks by day kind** (spec FR-G03):
- logged: a solid bar;
- FASTED: a real 0 with a 2 dp cap; the readout says „צום“;
- PARTIAL, pending photos, today: 45 %, not in averages; pending reads „ממתין לפרטים“;
- nothing logged: a grey dot.

| Interaction | Result |
|---|---|
| Tap a bar or point | it is selected and the others dim to 30 %; the readout shows that day and its own target (a 1 dp crosshair on lines) |
| Drag sideways | the selection follows day by day, with a `SEGMENT_FREQUENT_TICK` per day; a vertical drag scrolls the page |
| Tap the same day again | back to the summary |
| Change the range | the bars re-grow (no overshoot) and the selection clears |
| „⤢“ | the full view enters from the end side (left in RTL), spatial default; predictive back returns |
| A table row (full view) | by topic: calories/protein → Food on that day; water → Water; weight → the weigh-in editor; steps → nothing; week/month rows expand |
| Keyboard | ← older, → newer (both languages), Home/End, Escape |

**Full view:**
- **The chart:** 220 tall.
- **Four summary tiles:** in a 2×2 grid, corner 20.
- **Calories only:**
  - „חלוקה ממוצעת“: a 28 segmented bar with the % inside (white, or near-black on fat in light; near-black in dark), and a legend with grams;
  - then „איך נקבע היעד“.
- **„כל הנתונים“:** a table (date 13.5, value bold, detail muted), newest first, 31 rows, then „עוד N“.

**Never:**
- a floating tooltip under the finger;
- a 0 bar for an unlogged day;
- a different colour for over-target;
- a dashed grid;
- a second y-axis;
- two areas in one chart;
- a bouncing bar or ring.

---

## 6. Water (FR-V23)
<img src="screens/06-water.png" width="300" alt="Water"> <img src="screens/32-water-dark.png" width="300" alt="Water dark">

- **Screen:** the whole screen sits on the water container.
- **Header:** back 48, „שתייה“, „יעד 2.5 ליטר“ (the user's goal), and a WATER bubble at the end.
- **Glass:** 270 high, corner 40, on the surface background. The wave sits at the day's %, with „1.3“ 60/800 and „ליטר מתוך 2.5“ in the middle.
- **Amounts:** his own cups (`DrinkCups.visible`, up to three, e.g. „כוס 250“, „בקבוק 500“), 56 high, in the water button tone with white text; then:
  - **„עוד“**, outlined, which opens the amount and drink sheet (007 DrinkCatalog);
  - **„ערוך כוסות“**, a text button, which opens `CupsEditor`;
  - „שוב“ and remove-last stay as in 1.9.3.

  Long-press on an amount stays a shortcut. TalkBack gets custom actions.
- **Today:** a list of icon 40, name, time and amount. A row opens the editor.
- **Chart:** a 7-day `KalilChart(WATER)` with the user's goal line, below the list.
- **Motion:**
  - **opening:** tile → screen (shared, 500 ms), with the content fading in at 250 ms;
  - **the wave:** drifts over 4 s (off under reduce-motion);
  - **adding:** the level rises (`dataSpatial`), the number counts, and a new row slides in at the top;
  - **back:** shrinks to the tile.
- **Reaching the goal:** the glass is full, and the bubble does the normal save hop. **No goal reaction:** the v4 cup is dropped (D-104).

## 7. Weight (FR-V23)
<img src="screens/07-weight.png" width="300" alt="Weight">

- **The chart is the hero:** `KalilChart(WEIGHT)` in the weight container:
  - the readout „מגמה היום · 92.6 ק״ג · ‎−1.4 ק״ג בחודש“;
  - the 30-day default range;
  - the trend line and weigh-in dots, with today on the right.
- **„הדרך ליעד“:**
  - LOSS mode: a 10 dp bar and „עברת 42% מהדרך“, from `GoalProgress`. No date, no forecast, no pace claim;
  - maintenance or gain: „שמירה על משקל“, with no bar.
- **Recent weigh-ins:** date and value; a row opens the editor. Then **„כל השקילות“** (the full history).
- **„שקילה“:** a 60 pill opens the weigh-in (the 1.9.3 `WeightDialog`, restyled):
  - **typed entry is the default, as in 1.9.3** (the keyboard opens on the field, pre-filled with the last value);
  - ± 56 buttons with 0.1 steps (long-press repeats) are the second way;
  - „שמור“.
- **States:**
  - no weigh-ins → a large WEIGHT bubble and „השקילה הראשונה פותחת את הגרף“;
  - a weigh-in more than `OUTLIER_KG` from the trend → **the 1.9.3 outlier confirmation, unchanged**;
  - trend up → a neutral „+0.3“, no red, the same bubble.
- **Saving:** a new dot appears at today (right), the line updates, and the readout counts. The bubble hops the same whether the weight went up or down (SC-V5).

## 8. Movement (FR-V23)
<img src="screens/08-move.png" width="300" alt="Movement">

- **Hero:** a steps ring 136/14 with „6,240“ and „צעדים“. Beside it: „עוד 1,760 ליעד“ 17/700 and one suggestion, „הליכה של 18 דקות“ (`WalkMinutes`, ⌈1,760 ÷ 100⌉).
- **`KalilChart(STEPS)`:** axis 0 · 4K · 8K · 12K, goal 8,000.
- **Workouts:** name, time, length and „מהשעון“ (D-95). **Never calories burned** (D-97).
- **„+ אימון“:** opens the workout dialog.
- **Watch not connected:** the card „חבר את השעון (דקה)“.

## 9. Fasting (FR-V23, D-110; new `FastingDest`)
<img src="screens/09-fast.png" width="300" alt="Fasting">

- **Hero (fasting container):** `FastingSplitHero` / `FastingCard` / `FastingTimer` *(as built: the area's own `FastingClock`; its corners use `FastingTimer`'s `TimeText` — drift D14-06)*:
  - a 210/18 ring clock;
  - the state („חלון האכילה פתוח“ or „בצום“) and a live „7:18:42“ 44/800 (tabular);
  - „עד שהוא נסגר“;
  - the open and close times.
- **The week:** 7 pills (`FastWeek`), 36 high, corner 12: FULL solid; SHORT at 35 %; ACTIVE (today, running) dashed; NONE empty. The line under them: „5 צומות מלאים, אחד קצר יותר. זה בסדר.“ (a plural).
- **„צומות קודמים“:** the T463 list.
- **Lock-screen row:** the Live Update explanation and switch.
- **„הגדרות צום“:** opens Settings › „היום שלי“ (`MY_DAY`), where the fasting settings live.
- **One primary button:** „התחל צום עכשיו“ or „סיים צום“, by state. Start, end and edit behave as in 1.9.3.
- **Motion:**
  - the seconds tick without motion;
  - the ring advances each minute (600 ms, no overshoot);
  - a state change empties the ring and refills it.
- **Fasting off:** no tile and no route. More › צום opens Settings › „היום שלי“, as today.

## 10. More (FR-V24)
<img src="screens/10-more.png" width="300" alt="More">

- **Tiles:** 3×2, corner 28, gap 10, icon 22 and name 16/700, in area colours.
  - האוכל שלי uses the food roles.
  - Claude is brand mint, with the unread dot.
  - „התרופה שלי“ appears only with the module on, as a neutral tile without a bubble.
- **List:**
  - שינויים;
  - נמחקו לאחרונה;
  - צומות קודמים;
  - הגדרות;
  - the backup row („גיבוי אחרון“ + „היום ב-03:10“);
  - על קליל (mint icon).
- **Backup broken** (Today's rule: `BackupAge.stale`, over 24 h, or the last backup failed): the backup row takes the **`BackupBanner` warning style**, with „גבה עכשיו“. Never backed up is not a warning (1.9.3 rule).

## 11. Close the day (FR-V32)
<img src="screens/11-close.png" width="300" alt="Close day">

- **Unchanged content (008/011):**
  - the meals with a mint ✓ 30, or the chips for an open meal: כרגיל / קלה / רגילה / כבדה with kcal;
  - „כמו אתמול“ and „כמו בדרך כלל“;
  - pending photos;
  - „סגור כחלקי“;
  - „לא אכלתי היום בכלל“;
  - „לסגור את היום“ 56;
  - „בטל“.
- **New:**
  - the CLOSED bubble (MEDIUM 72), only when every meal is logged and no medication line shows;
  - the title „הכל רשום“ 24/800 (`close_day_all_logged`).
- **Motion:**
  - the ticks draw one by one, 120 ms apart;
  - the bubble pops in;
  - on close, the button turns into „היום נסגר ✓“ and the sheet leaves at 900 ms.
- **No calorie total here.**

## 12. An empty day (FR-V41)
<img src="screens/12-empty.png" width="300" alt="Empty day">

| Time | Bubble (LARGE 160) | Text | Actions |
|---|---|---|---|
| the day start (04:00) – 10:59 | MORNING | „יום חדש, דף נקי“ | „צלם ארוחה“ · „כמו אתמול בבוקר“ (only if yesterday had a breakfast) |
| 11:00 – the close-day time | FOOD | „מה אכלת היום?“ | „צלם ארוחה“ · „+ הוסף“ |
| the close-day time – the day start | SLEEPY | „עוד לא רשמת היום. אפשר בקירוב“ | „הערכה גסה“ (P12) · „+ הוסף“ |

**On Food,** this LARGE bubble replaces the 1.9.3 MEDIUM `empty_bubble`, and the header bubble is dropped while it shows (one per screen; ≥ 48 from „0 מתוך 1,950 קק״ל“).

**Motion:** the bubble pops in (350 spring) and then floats; the text and buttons stagger in.

## 13. Claude (FR-V42)
<img src="screens/13-claude.png" width="300" alt="Claude">

- **Header:** a THINKING bubble, „Claude“, and „מחובר · עודכן ב-21:30“.
- **Chips:** הכל · סיכומים · תיקונים · תובנות.
- **Summary card:**
  - a title and one sentence;
  - up to 3 data chips in area containers (from `cardJson` only);
  - its actions, quick replies and feedback, as in 1.9.3.
- **Correction card:** „עדכן“ and „השאר“. Nothing is saved without „עדכן“.
- **A new message:** three typing dots, then the card springs in.
- **States:**
  - not connected → a large THINKING bubble and „חבר את Claude (2 דקות)“;
  - stale → „מבוסס על נתונים מ-…“ (D-40 `basedOn`).

---

## 14. Transitions map
| From → to | Transition |
|---|---|
| Tab ↔ tab | fade through, 300 ms |
| Area tile → area screen | shared container, 500 ms (new in 1.9.4: 1.9.3 has no card → area shared element); the content fades in at 250 ms; predictive back shrinks it to the tile |
| Hero's Food part → Food | fade through (the hero is not an area tile) |
| Chart card → full view | enters from the end side (left in RTL), spatial default — a new slide pair; 1.9.3's `KalilNavTransitions` is fade-through only; predictive back |
| FAB → „+“ sheet | sheet spring |
| Any → Add | sheet spring; leaves by swipe-down, back, or „סיום“ |
| Save | the FR-V40 save moment on the origin screen |

---

## 15. „הראה לי“ — the walk (FR-V51)
- **Starts from:** „מה זז“ › „הראה לי“, and once from What's new 1.9.4 („להראות לך איפה הכל?“).
- **Three steps,** each a small anchored card (corner 20, ink, mint „הבא“; „סיום“ on every step), the rest of the screen under a 45 % scrim with a cut-out around the anchor:
  1. the hero's „+ הוסף“ — „כאן מוסיפים אוכל להיום“;
  2. the „אוכל“ item in the nav — „כאן עורכים, מוחקים ומזיזים“;
  3. a demo change bar above the pill („לדוגמה: נוסף יוגורט · בטל“) — „כל שינוי אפשר לבטל מכאן“.
- **It writes nothing:** the demo bar is a picture; no journal row, no data.
- **Accessibility:** each card is announced („שלב 1 מתוך 3: …“) and focus moves to its anchor; back or „סיום“ ends the walk.
- **Motion:** the card springs in at its anchor; under reduce-motion the cards just appear.
