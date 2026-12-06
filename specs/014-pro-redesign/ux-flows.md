# UX flows: screen by screen (014) → v1.9.4

**Binding visual reference:** [mockups.html](./mockups.html). Open it in a browser: every phone is live, and the spec sits beside it. The images below are stills of the same file.
**Units:** dp. **Numbers in the pictures are sample data.** **Direction:** RTL first. In English, mirror everything except the chart's time axis, where today stays on the reading end (left in he, right in en).

Every screen section has:
- what the screen is for;
- its parts, top to bottom;
- its states;
- its motion;
- its accessibility;
- the rules it must keep.

The FR numbers refer to [spec.md](./spec.md).

---

## 1. Today (FR-V20)
<img src="screens/01-home.png" width="300" alt="Today"> <img src="screens/20-home-save-moment.png" width="300" alt="Today after a save"> <img src="screens/30-home-dark.png" width="300" alt="Today, dark">

**What it's for:** in two seconds it answers how much is left today and what to do now. It summarizes only (P14): no lists and no delete.

| Part (top → bottom) | Spec |
|---|---|
| Header | `ScreenHeader`: bubble 56 (time of day), „צהריים טובים“ 26/800, date 13, chip „השבוע 3 מתוך 3“ at the end |
| Hero card | corner 28, padding 16. `RingCluster`: calorie ring 150/15 with „820“ 40/800 and „קק״ל נשארו“ 13; three macro rings 42/6 with name 14/700 and „85/140 ג׳“ 13. Footer row: „אכלת 1,130 מתוך 1,950“ and „3 ארוחות נשארו“ |
| Next step | corner 28, ink (dark: mint). Time line 13 at 85 %, question 20/700, two buttons 48: „צלם“ filled with mint, „כרגיל · 560“ with a 2 dp outline |
| Area tiles | 2×2, 120 high, corner 28, gap 12. Water (wave + „+250“ button 40), Movement, Weight (sparkline), Fasting |
| Other items | backup banner, sleep line, what-moved, medication card, day footer: same order and keys as 1.9.3 |
| Nav | `KalilScaffold`: pill 64 + FAB 64, 16 from the bottom |

**States**

| State | What shows |
|---|---|
| Over target | „120 קק״ל מעבר ליעד“, ring full + a thin second lap in the same accent. No minus, no red, same bubble |
| No open meal | next step offers water, weigh-in, or „לסגור את היום“ (from the close-day time) |
| Closed day | next step: „היום סגור ✓ · פתח מחדש“ |
| Sick day / break (life modes) | rings replaced by the mode's card (bubble SICK_DAY/BREAK in the card, header bubble hidden: one per screen) |
| Viewing another day (`dayOffset ≠ 0`) | header subtitle shows the date; next step hidden; tiles show that day |
| 200 % font | macro rings in one row above their names; hero number ≤ 56 |

**Motion**

| What | When | How |
|---|---|---|
| Cards enter | first open of the session | rise 14 + fade, stagger 60, spatial default |
| Rings | open, and after a save | fill from 0 (open) or from the old value (save), 1,100 ms spring; numbers count up together |
| Bubble | always | float ±3 % over 3.2 s, blink every 2.6–5 s (140 ms) |
| Save moment | any save | FR-V40: FAB „+“ → ✓ (350 spring), bubble hop + NICE_JOB 1.8 s, count-ups, the change bar |
| Water wave | „+250“ | level rises (1 s spring), number counts, haptic CONFIRM |
| Tile → area | tap | shared element (FR-V50) |

**Accessibility**
- **TalkBack order:** greeting, hero (one sentence, copy.md §Today), next step, tiles, items, nav.
- **The bubble:** decorative.
- **„+250“:** has its own label, „הוסף 250 מ״ל מים“.

**Rules:** P14 (summarize only), D-73 (consistency chip), D-86 (one quick action per tile), D-104 (bubble never reacts to values), SC-B3 (≥ 48 dp from numbers: the header bubble sits above the hero's top padding).

---

## 2. Food (FR-V21)
<img src="screens/02-food.png" width="300" alt="Food"> <img src="screens/33-food-dark.png" width="300" alt="Food dark">

**What it's for:** the only place to edit food. The day is a timeline: what was eaten, what is now, and what comes later.

| Part | Spec |
|---|---|
| Header | bubble FOOD, „אוכל“, date; actions: „שינויים“ (history) and 📅 (day list), 44 each |
| Day summary | „1,130“ 20/800 in the calorie accent + „מתוך 1,950 קק״ל“; ‹ היום › on the end; macro bar 8 high, three parts by grams, 2 dp gaps |
| Rail | 40 wide: time 12, dot (logged 14 solid accent; now 16 brand + pulse; later 12 outline), line 2 |
| Logged meal | card corner 28, padding 12/14: name 16/700 + total in the accent; rows: initial square 36 (calorie container), name 14/700, „2 ביצים · 300“ 13, macro dots 7 |
| Now meal | 2 dp brand outline, chip „עכשיו“ (mint), buttons 44: „צלם“ (brand), „כרגיל · 560“ (track), „+ הוסף“ (outline) |
| Later meal | dashed outline 2, „בהמשך“ |

**States:** empty day → §11; closed day → „היום סגור ✓ · פתח מחדש“ and ⋮ limited to „פתח מחדש“ and „העתק להיום“ (D-94); a photo waiting for Claude → thumbnail + „Claude קורא…“ + a small THINKING bubble *inside the card*, with the header bubble hidden while it shows; more than 4 items → „עוד 3“.

**Motion:**
- **Opening:** the meals stagger in.
- **The pulse:** a mint ring expands from the "now" dot every 2 s.
- **„כרגיל“:** the buttons fade, the card shrinks to an item row (spatial default), the dot turns to the accent, and the sum and bar count up.
- **Changing the day:** the content slides 24 toward the swipe and comes in from the other side (300 ms).

**Accessibility:** each meal is a heading; ‹ › buttons change the day as well as the swipe (P5); item rows announce „שקשוקה, 2 ביצים, 300 קלוריות“.

**Rules:** D-89 (no swipe delete), D-94 (closed day locks food), 012 D11-06 (item rows), P8 (two ways).

---

## 3. Add (FR-V31)
<img src="screens/03-add.png" width="300" alt="Add"> <img src="screens/21-add-tray.png" width="300" alt="Add with tray">

**What it's for:** one sheet for every way to add (P11). It opens from „+“ anywhere and from „+ הוסף“ in a meal, and the meal is chosen by the time of day.

| Part | Spec |
|---|---|
| Sheet | top corner 32, handle 40×5, scrim 45 %, top at 70 from the status bar |
| Header | „מה אכלת?“ 26/800 + chip „צהריים ▾“ (opens MealPicker) |
| Search | 56 pill, 2 dp brand outline, search icon, keyboard opens at once; typed part underlined 2 dp in the calorie accent |
| Three ways | 3 tiles 64, corner 22: צלם (ink, primary), ברקוד, Claude |
| List | „בדרך כלל בצהריים“ before typing (UsualNow), „תוצאות“ after; row: initial 36, name 14/700, „גביע · 240 · שלך“ 13, a 44 round „+“ |
| Tray | floating 64 pill (ink): „2 פריטים במגש“ 14/700, „450 קק״ל · צהריים“ 13 mint, „שמור“ mint button |

**States:**
- **No results:** „לא מצאנו את ‚X‘“, with „הוסף ידנית“ and „רק קלוריות“ (007).
- **An item in the tray:** its row shows ✓ in the accent, and tapping again removes it.
- **A closed day:** „שבת סגור. לפתוח אותו ולהוסיף?“ before the save (D-94).

**Motion:**
- **The sheet:** a spatial default spring.
- **The results:** a 150 ms cross-fade with a 50 ms stagger.
- **„+“ → ✓:** rotates (350 spring); the tray springs up; the tray count pulses.
- **„שמור“:** the sheet leaves, then the save moment plays on the screen it came from.

**Accessibility:** the search field is labelled „חפש אוכל“, and each row's „+“ reads „הוסף יוגורט 3% עם גרנולה“.

---

## 4. Progress (FR-V22)
<img src="screens/04-progress.png" width="300" alt="Progress"> <img src="screens/22-progress-day-selected.png" width="300" alt="A day selected"> <img src="screens/23-progress-weight.png" width="300" alt="Weight topic">

**What it's for:** trends, not single days. Four topics, each with one real chart.

| Part | Spec |
|---|---|
| Header | bubble PROGRESS, „התקדמות“, „השבוע · 1–7 בנובמבר“ |
| Topic selector | 48 segmented pill, the ink indicator slides (spatial default): קלוריות · משקל · צעדים · חלבון |
| Chart card | `KalilChart` (§5) in a surface card, padding 14/14/8 |
| Two tiles | „ימים מלאים 6/7“ and „חלבון בממוצע 128 ג׳“ (value in the protein accent; label in text colour) |
| Insight | weight container, „תובנה“ + one sentence |

**States:** first week → „אחרי שבוע אראה ממוצע“ in the readout; unlogged days as grey dots.
**Rules:** D-107 (topics; Target → Calories full view; workouts in Movement).

---

## 5. Charts (FR-G01…G08)
<img src="screens/05-charts.png" width="300" alt="Full chart view"> <img src="screens/31-charts-dark.png" width="300" alt="Full chart view dark">

**One component everywhere.** Anatomy, top → bottom:

```
┌──────────────────────────────────────────┐
│ [⤢]                 ממוצע יומי · השבוע   │  ← readout label 13
│                          1,880 קק״ל      │  ← value 30/800 + unit 13
│               1.11–7.11 · יעד 1,950      │  ← detail 13
│ ┌ שנה ─ 3 חודשים ─ חודש ─ [שבוע] ┐       │  ← range, 36 inside 48
│                                    3,000 │  ← axis (right), hairline grid
│  ▇▇   ▇▇   ▇▇   ▇▇   ▇▇   ▇▇   ▇▇  יעד  │
│ ─────────────────────────────── 1,950 ── │  ← goal line 1.5, ink 55 %
│  ░░   ▇▇   ▇▇   ▇▇   ▇▇   ▇▇   ▇▇  1,000 │  ← today at 45 % (left)
│ ───────────────────────────────────── 0  │
│ היום  ו׳   ה׳   ד׳   ג׳   ב׳   א׳          │  ← time runs right → left
└──────────────────────────────────────────┘
```

| Interaction | Result |
|---|---|
| Tap a bar or point | it is selected, others dim to 30 %, the readout shows that day (a 1 dp crosshair on lines) |
| Drag sideways | selection follows day by day, `SEGMENT_TICK` per day; vertical drag scrolls the page |
| Tap the same day again | back to the summary |
| Change the range | bars re-grow; selection clears |
| „⤢“ | full view enters from the left (spatial default); predictive back returns |
| A table row (full view) | opens that day in Food |
| Keyboard | ←/→ day, Home/End, Escape |

**Full view:**
- **The chart:** 220 tall.
- **Four summary tiles:** in a 2×2 grid, corner 20.
- **Calories only:** „חלוקה ממוצעת“, a 28 segmented bar with % inside (white, or near-black on fat in light; near-black in dark) and a legend with grams. Then „איך נקבע היעד“.
- **„כל הנתונים“:** a table (date 13.5, value bold, detail muted), newest first, 31 rows, then „עוד N ימים“.

**Never:**
- a floating tooltip under the finger;
- a 0 bar for an unlogged day;
- a different colour for over-target;
- a dashed grid;
- a second y-axis;
- two areas in one chart.

---

## 6. Water (FR-V23)
<img src="screens/06-water.png" width="300" alt="Water"> <img src="screens/32-water-dark.png" width="300" alt="Water dark">

- **Screen:** the whole screen sits on the water container.
- **Header:** back 48, „שתייה“, „יעד 2.5 ליטר“, and a WATER bubble at the end.
- **Glass:** 270 high, corner 40, surface background; the wave sits at the day's %, with „1.3“ 60/800 and „ליטר מתוך 2.5“ in the middle.
- **Amounts:** three buttons, 56 high, in the water accent with white text: +150, +250, +500. Long-press opens another amount, or a drink with calories (007 DrinkCatalog).
- **Today:** a list of icon 40, name, time and amount. A row opens the editor.
- **Chart:** a 7-day `KalilChart(WATER)` with a 2.5 L goal line, below the list.
- **Motion:**
  - **opening:** tile → screen (shared, 500 ms), with the content fading in at 250 ms;
  - **wave:** drifts over 4 s (off under reduce-motion);
  - **adding:** the level rises (1 s spring), the number counts, and a new row slides in at the top;
  - **back:** shrinks to the tile.
- **Reaching the goal:** the glass is full and the bubble shows the cup once (the trigger is the save).

## 7. Weight (FR-V23)
<img src="screens/07-weight.png" width="300" alt="Weight">

- **The chart is the hero:** `KalilChart(WEIGHT)` in the weight container:
  - readout „מגמה היום · 92.6 ק״ג · ‎−1.4 ק״ג בחודש“;
  - 30-day default range;
  - trend line and weigh-in dots.
- **„הדרך ליעד“:** a 10 bar, „עברת 42% מהדרך, בקצב בטוח“, no date, no forecast.
- **Recent weigh-ins:** date and value; a row opens the editor.
- **„שקילה“:** a 60 pill opens the sheet: the last value, ± 56 buttons with 0.1 steps (long-press repeats), and „שמור“.
- **States:**
  - no weigh-ins → a large WEIGHT bubble and „השקילה הראשונה פותחת את הגרף“;
  - a weigh-in ±2 kg from the trend → saved and marked „מחוץ למגמה“, without moving the line;
  - trend up → a neutral „+0.3“, no red, same bubble.
- **Saving:** a new dot appears at today, the line updates, and the readout counts. The bubble hops the same whether the weight went up or down (SC-V5).

## 8. Movement (FR-V23)
<img src="screens/08-move.png" width="300" alt="Movement">

- **Hero:** a steps ring 136/14 with „6,240“ and „צעדים“, beside „עוד 1,760 ליעד“ 17/700 and one suggestion.
- **`KalilChart(STEPS)`:** axis 0 · 4K · 8K · 12K, goal 8,000.
- **Workouts:** name, time, length and „מהשעון“ (D-95). Never calories burned (D-97).
- **„+ אימון“:** opens the workout dialog.
- **Watch not connected:** the card „חבר את השעון (דקה)“.

## 9. Fasting (FR-V23)
<img src="screens/09-fast.png" width="300" alt="Fasting">

- **Hero (fasting container):**
  - a 210/18 ring clock;
  - the state („חלון האכילה פתוח“ or „בצום“) and a live „7:18:42“ 44/800 (tabular);
  - „עד שהוא נסגר“;
  - open and close times.
- **The week:** 7 pills, 36 high, corner 12: full, shorter at 35 %, and today dashed. The line under them reads „5 צומות מלאים, אחד קצר יותר. זה בסדר.“
- **Lock-screen row:** the Live Update explanation and switch.
- **One primary button:** „התחל צום עכשיו“ or „סיים צום“, by state.
- **Motion:**
  - the seconds tick without motion;
  - the ring advances each minute (600 ms);
  - a state change empties the ring and refills it.

## 10. More (FR-V24)
<img src="screens/10-more.png" width="300" alt="More">

- **Tiles:** 3×2, corner 28, gap 10, icon 22 and name 16/700, in area colours. „התרופה שלי“ appears only with the module on, as a neutral tile without a bubble.
- **List:** שינויים, נמחקו לאחרונה, הגדרות, גיבוי („גובה היום ב-03:10“), and על קליל (mint icon).
- **No backup for 48 h:** the backup row becomes an orange card with „גבה עכשיו“.

## 11. Close the day (FR-V32)
<img src="screens/11-close.png" width="300" alt="Close day">

- **Sheet:**
  - the CLOSED bubble 104, only when all meals are logged;
  - „הכול רשום“ 24/800 and one sentence;
  - meals with a mint ✓ 30, or the three chips for an open meal;
  - „לסגור את היום“ 56 and „עוד לא“ as a text button.
- **Motion:**
  - the ticks draw one by one (120 ms apart);
  - the bubble pops in;
  - on close, the button turns into „היום נסגר ✓“ and the sheet leaves at 900 ms.
- **No calorie total here** (the bubble is on this sheet).

## 12. An empty day (FR-V41)
<img src="screens/12-empty.png" width="300" alt="Empty day">

| Time | Bubble (170) | Text | Actions |
|---|---|---|---|
| until 11:00 | MORNING | „יום חדש, דף נקי“ | „צלם ארוחה“ · „כמו אתמול בבוקר“ (if yesterday had a breakfast) |
| 11:00–17:00 | FOOD | „מה אכלת היום?“ | „צלם ארוחה“ · „+ הוסף“ |
| from 17:00 | a calm evening kind | „עוד לא רשמת היום. אפשר בקירוב“ | „הערכה גסה“ (P12) · „+ הוסף“ |

**Motion:** the bubble pops in (350 spring) and then floats; the text and buttons stagger in.

## 13. Claude (FR-V42)
<img src="screens/13-claude.png" width="300" alt="Claude">

- **Header:** a THINKING bubble, „Claude“, and „מחובר · עודכן ב-21:30“.
- **Chips:** הכל · סיכומים · תיקונים · תובנות.
- **Summary card:** a title, one sentence, and up to 3 data chips in area containers.
- **Correction card:** „עדכן“ and „השאר“. Nothing is saved without „עדכן“.
- **A new message:** three typing dots, then the card springs in.
- **States:**
  - not connected → a large THINKING bubble and „חבר את Claude (2 דקות)“;
  - stale → „מבוסס על נתונים מ-…“ (D-40 `basedOn`).

---

## 14. Transitions map
| From → to | Transition |
|---|---|
| Tab ↔ tab | fade through 300 ms |
| Area tile → area screen | shared container 500 ms, content fades in at 250 ms; predictive back shrinks it to the tile |
| Chart card → full view | enters from the left (RTL start), spatial default; predictive back |
| Any → Add | sheet spring; leave by swipe-down or back |
| Save | FR-V40 save moment on the origin screen |
