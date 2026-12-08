# UX flows: 015 → v1.9.6

The pictures are in [`screens/after/`](./screens/after/), next to the 1.9.4 ones in [`screens/before/`](./screens/before/). [mockups.html](./mockups.html) shows every screen live, with sample data, a scrub and zoom. **Where a mockup and the spec differ, the spec wins.**

The flows below are written in Hebrew, as the owner sees them. English mirrors them, with the plot still LTR.

## 1. Progress › Calories (the card)
**Picture:** `after/01-progress-calories.png` (before: `before/progress_light_he_100pct.png`).
1. **Header and topics:** as 1.9.4.
2. **The card:**
   - the readout „ממוצע יומי · 30 הימים האחרונים“ / „1,780 קק״ל“ / „8.11–7.12 · יעד 1,900 · טווח היעד ±10%“;
   - the range chips;
   - the plot, now 220 dp:
     - a light amber band from 1,710 to 2,090;
     - the goal line „יעד 1,900“;
     - the guidelines at half strength, and none drawn through the goal;
     - „קק״ל“ above the right axis.
3. **Tap a bar:**
   - the crosshair appears;
   - the other bars dim;
   - the readout becomes that day;
   - a tick haptic.
   - **Drag sideways:** one tick per day.
4. **The „⤢“ button** opens the full view (§3). TalkBack also offers „פתח את הטבלה“.

## 2. Progress › Weight
**Picture:** `after/02-progress-weight.png`.
1. **The card:** the readout „מגמה היום 81.0“, the range chips, then the plot at 220 dp with „ק״ג“ over the axis.
2. **Under the time-axis labels, inside the card (A-30):** one line in the weight text tone:
   - „בקצב הזה תגיע ל-78 ק״ג בערך ב-14 במרץ“;
   - and „איך חישבתי“, a 48 dp text button (A-30).
3. **Tiles 2×2:** „מגמה“ · „7 ימים“ · „30 ימים“ · „קצב ‎−0.5‎ ק״ג בשבוע (0.6% מהמשקל)“.
4. **The rest as 1.9.4:** the weigh-in button, maintenance, regain and outlier notes, consistency, patterns.
5. **„איך חישבתי“** opens the sheet (`after/06-how-sheet.png`): the three sentences of FR-D24 with his numbers, then „איך קליל מחשב ←“.
6. **The other states** (`after/07-date-states.png`):
   - two weeks in: „תאריך משוער יופיע אחרי עוד 3 שקילות“;
   - flat: „המגמה לא יורדת כרגע, אז עוד אין תאריך משוער“;
   - reached: „הגעת ליעד“;
   - maintenance: no line.
   - **Too fast:** the date, then „אתה יורד יותר מ-1% בשבוע. מותר לאכול קצת יותר, וזה עוזר לשמור על התוצאה.“

## 3. The Calories full view
**Picture:** `after/03-full-calories.png` (before: `before/chart_full_calories_light_he_100pct.png`).
1. **The top:** the app bar „קלוריות ←“, the readout and the range chips, as 1.9.4.
2. **The plot (300 dp):**
   - the band (behind the bars) and the goal line;
   - under the plot, the legend row: goal · „טווח היעד ±10%“ · „הוצאה משוערת“ (A-28);
   - **the dashed line „הוצאה משוערת 2,350“**, a step per learned week;
   - its label at the start (left) of the plot, the goal's label at the end (right).
3. **Six tiles:**
   - „ממוצע ליום 1,780“;
   - „לעומת 30 הימים שלפני ‎−50‎ קק״ל ליום · לפני: 1,830“;
   - „הכי נמוך 1,120“ (a real day; no longer 0);
   - „הכי גבוה 2,351“;
   - „ימים קרובים ליעד 11 מתוך 23“;
   - „מאזן משוער ‎−570‎ ליום · אכלת 1,780 · הוצאה 2,350“ (it opens the energy sheet).
4. **Below:** the split bar (1.9.4), then **„קלוריות ומשקל יחד“** (§5), then „איך נקבע היעד“, then the table.
5. **Pinch on the plot:**
   - it zooms around the fingers;
   - the „הכל“ chip appears in the range row;
   - the axis numbers refit to the visible days.
   - **While zoomed:** one finger pans day by day with a tick per day (A-22), a long-press then drag reads days, and a double-tap returns.

## 4. The Weight full view
**Picture:** `after/04-full-weight.png`.
1. **The plot** at 300 dp; zoom and pan as §3.
2. **Six tiles:**
   - „מגמה עכשיו“;
   - „שינוי בתקופה“;
   - „קצב“;
   - „תאריך משוער 14 במרץ“ (detail „בקצב הזה · איך חישבתי“);
   - „שקילות“;
   - „השקילה הנמוכה“.
3. **Then** „קלוריות ומשקל יחד“, then the table.

## 5. Calories and weight together
**Picture:** `after/05-pair.png`.
1. **The readout** „30 הימים האחרונים“ / „ממוצע 1,780 קק״ל · שינוי במגמה ‎−1.4‎ ק״ג“ (`pair_readout_range`). No range chips of its own: the full view's chips drive it (A-31).
2. **The calories plot** (200 dp, bars, goal line, „קק״ל“ on its right axis).
3. **Directly below, the weight plot** (160 dp, trend line and dots, „ק״ג“ on its right axis). The dates are only under this one.
4. **Tap a day in either plot:**
   - one vertical line crosses both;
   - the readout becomes „יום ג׳ · 3.12 · 1,840 קק״ל · מגמה 81.2 ק״ג“;
   - one tick.
5. **On 3 months / year:** the calorie bars are weeks or months, and the weight is the trend at each bucket's end.

## 6. Landscape
**Picture:** `after/08-landscape.png`.
- Turning the phone in a full view gives:
  - the app bar;
  - one row with the readout (start) and the range chips (end);
  - the plot filling the rest.
- Scroll down for the tiles and the table.
- Turning back keeps the topic, range, the day and the zoom.

## 7. Movement
**Picture:** `after/09-movement.png` (before: `before/area_movement_light_he_100pct.png`).
1. **Kept:** the steps hero and the steps `KalilChart`, now 220 dp with „צעדים“ over the axis.
2. **„אימונים“ card:** the same text lines. The old second steps chart is gone, and **„תרגילים קצרים“** is a `KalilChart(MICRO)` with the same chips, readout and „⤢“.

## 8. Water and the sparklines
- **Water area:** the chart gets the new height, grid and unit. The full view gets „לעומת 7 הימים שלפני“.
- **The water card and the steps sheet sparklines:** the newest point is on the right (`after/10-sparkline.png`).

## 9. TalkBack
| Where | What it hears |
|---|---|
| Card (bars) | „קלוריות, 30 הימים האחרונים. ממוצע 1,780, הכי נמוך 1,120, הכי גבוה 2,351, אחרון 1,640. יעד 1,900.“ Actions: יום קודם, יום הבא, פתח את הטבלה |
| Card (weight) | „משקל, 30 הימים האחרונים. מגמה 81.0, שינוי ‎−1.4‎. קצב ‎−0.5‎ ק״ג בשבוע. בקצב הזה תגיע ל-78 ק״ג בערך ב-14 במרץ.“ |
| Pair | One node with both values per day |
| Zoomed | `stateDescription` adds „בתצוגה מוגדלת“; the custom action „הכל“ returns to the whole range (A-8: never tell a TalkBack user to double-tap) |
