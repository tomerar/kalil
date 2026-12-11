# UX flows: the medication area (016) → v1.9.7

**Pictures:**
- [`screens/`](./screens/), as a board in [screens.html](./screens.html);
- live: [prototype.html](./prototype.html).

The numbers in brackets (e.g. `04`) are the screen files. Where a picture and the spec differ, the spec wins.

## 1. Getting in
- **Today (`01`)** has no medication, ever (FR-MA01).
- **More (`02`):** the berry tile „טיפול תרופתי“ with the live state („היום · 10:00“) and the small ring. A tap grows the tile into the area hero (shared element, spatial default).
- **From a notification:** the area opens directly, with More behind it.
- **First time:**
  1. Settings › Advanced › „ליווי טיפול תרופתי“ on;
  2. the intro (1.8);
  3. the 3-step form;
  4. the area in BETWEEN or DUE.

## 2. The week, as he lives it (weekly injection, Thursday 10:00)
| When | Screen | What he sees | His one action |
|---|---|---|---|
| Wednesday 20:00 | notification `18`, area `03` | Quiet notice „מחר: מונג׳רו 2.5 מ״ג · 10:00 · מקום מוצע: ירך ימין“. The area is in EVE: „מחר, יום חמישי · 10:00“, ring full 7/7 | Nothing. Or „כבר לקחתי“ if he injects tonight |
| Thursday morning | area `04` | DUE: „היום, יום חמישי · 10:00“, „בשבוע שעבר: בטן שמאל“, chip „מקום מוצע: ירך ימין“; pill „סימנתי שלקחתי“ | One tap on the pill |
| Thursday 10:00 | notification `19` | „מונג׳רו 2.5 מ״ג · 10:00“, „הזריקה השבועית · מקום מוצע: ירך ימין“; „נלקח“ · „אחר כך“ · „לא לקחתי“ | „נלקח“ → `20` „נרשם 10:03 · ירך ימין · בטל“ |
| Right after marking | area `06` | TAKEN: „נלקח היום 10:03“, ✓ in the ring, „הבאה: חמישי 17.12, 10:00“ | „איך אתה מרגיש?“ (optional) |
| Friday–Wednesday | area `07`, `08` | BETWEEN: „הזריקה הבאה · חמישי“, „17.12, 10:00 · עוד 5 ימים“, ring day k of 7, chip „האחרונה“; the chart; the three rows | Nothing needed |
| Thursday 12:00, not marked | follow-up | „מונג׳רו · עוד לא סומן היום · זו התזכורת האחרונה להיום.“ | „נלקח“ / „לא לקחתי“ |
| From 14:00 Thursday to Wednesday 20:00, not marked | area `11` | LATE: „המנה של חמישי 10.12 · עוד לא סומנה“, his instructions, „לא לקחתי“; pill „לקחתי…“ | „לקחתי…“ → sheet `12` with the real day and time |
| Wednesday 20:00, still open | — | It moves to History as „לא סומן“. EVE for the next dose starts | Can fix in Tools › History |

## 3. Marking
- **Dose day, one tap (`04` → `06`):**
  1. tap the pill;
  2. the pill morphs to a circle, draws ✓ and buzzes once (CONFIRM);
  3. the change bar appears;
  4. the hero slides to TAKEN and the ring refills.
- **Another time or site (`05`):** „שעה או מקום אחר“ → the sheet:
  - „מתי“ chips: now / on time / another;
  - „איפה“ grid: בטן / ירך × ימין / שמאל, with „מוצע“ preselected and „בשבוע שעבר“ shown;
  - „סיום“.
  - **Taps:** 1 to open + 1 site + 1 done = 3.
- **Early (Tuesday):** BETWEEN „לקחתי מוקדם“ → the sheet titled „זה יירשם למנה של חמישי 17.12“ → „סיום“. The hero shows EARLY until Thursday ends; Wednesday's and Thursday's reminders are cancelled.
- **Late (Saturday for Thursday):** LATE pill „לקחתי…“ → the sheet with chips „ביום המועד, 10:00“ / „היום, עכשיו“ / „יום ושעה אחרים“ (a date picker of 6 days back) → the site → „סיום“. The hero shows TAKEN, and k counts from Saturday.
- **Not taken:** LATE „לא לקחתי“ or the notification → SKIPPED, with the change bar „נרשם: לא נלקח · בטל“.
- **Undo:** the change bar, the notification „בטל“, or 🕒 „שינויים“.

## 4. Seeing it work (`07`, `09`, `10`)
- **Chart card tabs:** „רמה משוערת“ / „משקל לפי מינון“.
- **Level:**
  - the readout „רמה משוערת עכשיו 2.5 מ״ג“;
  - „הערכה לפי מודל ממוצע, לא מדידה“ + „איך חישבתי“ (`10`);
  - the sawtooth line over 28 days, ▲ at each dose, today on the right;
  - drag to read any point.
- **Weight by dose:**
  - „מאז שהתחלת −2.4 ק״ג“ (the minus on the left in Hebrew);
  - the trend + dots;
  - a berry band per dose period labelled „בזמן 2.5 מ״ג“;
  - ▲ doses;
  - one line per period under the chart.
- **No ingredient or mg:** only the weight tab, plus the one-time hint row.

## 5. Hard days and knowledge (`13`–`16`)
- **„איך אתה מרגיש היום?“ (`13`):**
  - the hunger slider 0–10 (optional);
  - „והגוף?“ בסדר / קשה לי היום;
  - „שמור“.
- **„קשה לי היום“ (`14`, `15`)** reveals, staggered:
  - the symptom chips;
  - today's protein and water;
  - protein-gap chips when due;
  - „מה עוזר“ with its source;
  - „זה בדרך כלל עובר“ with its source;
  - the red-flag card with „חייג 101“.
- **„ידע קצר“ (`16`):** 7 cards, opening on the one that fits the moment.

## 6. Tools (`17`)
Eight rows:
1. History;
2. Sites;
3. Symptoms;
4. Hunger;
5. Tasks;
6. Visit summary;
7. My medications;
8. Reminders.

Each opens its own sheet or list. Ending a treatment confirms and can be undone.

## 7. Notifications (`18`–`21`)
- **Evening:** quiet; no buttons.
- **Dose:** 3 buttons.
- **Follow-up:** 2 buttons, and it says it is the last one.
- **After an action:** the result with „בטל“.
- **Locked (`21`):** „תזכורת מקליל“ only.
- **Every tap:** the area, with More behind it.

## 8. Daily pill and several medications (`22`)
- **Daily as the hero:** „היום · 08:00“ and 7 dots, newest on the right; the pill marks.
- **Daily as a row:** a 48 dp circle; one tap marks now.
- **Two medications:** the hero is whichever needs action first; the other is a row.

## 9. Supply (`07`, `22`)
- **At 2 left:** the line „נשארו 2 מנות בעט“.
- **At 1 left:** the line plus the evening-notice line.
- **At 0:** „העט נגמר“.
- **„קניתי עט“:** adds a pen to what is left; the change bar shows „נוספו 4 מנות · עכשיו 5“.

## 10. Dark (`23`, `24`)
The same layout, with the dark berry roles. The ring and chart read at 3:1, and text at 4.5:1.

## 11. The owner's three faults (SC-MA8)
1. **Signed numbers:** „−2.4“, with the minus on the left (`09`).
2. **The ring centre:** one centred block; empty segments draw nothing (`07`).
3. **No body drawing:** the site grid only (`05`, `12`).
