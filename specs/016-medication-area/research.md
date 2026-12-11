# Research: a medication area you understand at a glance (016) → v1.9.7 (proposed)

**Date:** 2026-12-10. **Author:** the architect. **Status:** draft for the owner. The mockups come first ([mockups.html](./mockups.html)); no spec, plan or tasks until he approves them.

**Inputs:**
- the owner's words and screenshot (below);
- a read-only map of every medication flow on `main` @ 1b2624e (all file:line references below were checked against that commit; the ones marked ✔ were re-read by the architect);
- a web pass over weekly-injection trackers (Shotsy, Glapp, Pep, MeAgain, Lilly Health, Apple Health Medications, Medisafe, Samsung Health) and the Mounjaro medication guide. Sources are in §3.

## 1. The owner's problem (2026-12-10, his words, translated)
- "Something doesn't work for me with the medication: the once-a-week entry and the reminders."
- "The flow, user-friendliness and the look are really bad."
- "It's once a week. There's the daily one and that, but it's not clear where you add. It's not easy for the user to understand what he needs to do here. Everything looks like things thrown into one place."
- "It needs deep thinking: what a screen looks like, why it's good, when you get to it."
- "You tap a reminder and it takes you to the main screen, not to the specific area. Everything is complicated, it all looks half-working, and it's unclear why."

**His answers on the same day:**
- a reminder the evening before;
- a full area like Weight;
- Kalil's calm colours (no area colour; P13).

**His screenshot:** the area in dark mode.
- Mounjaro KwikPen, an injection every Thursday at 10:00, „2.5 מ״ג“.
- Doses on 3.12 at 10:00 and on 10.12 at 12:57.
- The instructions stop at „שכחתי? אפשר עד“.

## 2. Why it feels half-working (the map, by cause)

### 2.1 There is no place to do the one weekly job
The area has no control to mark this week's dose.
- „רשום מנה שלקחתי“ shows only while the dose history is empty, so it disappears after the first dose. ✔ `MedicationScreen.kt` `DoseHistory`, used at :141.
- The row's ⋮ „רשום מנה נוספת – רק אם הרופא הורה כך“ writes an unscheduled row with a random id. It never answers the week's dose. `MedicationRepository.kt` :486–509.
- The only real answers come from:
  - Today's card, from 12 h before the due until it is unmarked (✔ `DoseSchedule.ANSWER_AHEAD_MIN`);
  - the notification.

### 2.2 Two homes and three doors
- More › „התרופה שלי“ opens the area (`MedDest`).
- Today's card and its „הוסף תרופה“ open **Settings › ליווי טיפול תרופתי** (✔ `TodayScreen.kt` :259–261). The same is true of „הכן סיכום“ (`MedAlarmPlanner.kt` :318–330).
- Every dose, follow-up and task notification opens the app wherever it was (✔ `MedAlarmPlanner.openToday()`, a plain `MainActivity` intent with no destination).
- The two homes do not behave the same:
  - Settings has the ⋮ menu (about, when to get help, off, delete) and Undo.
  - The area has neither, and drops every Undo token (✔ `AreaScreens.kt` :761 `onMessage = { text, _ -> … }`).

### 2.3 Everything at one level
- In 1.9.4 (014) every area got a hero, one primary action and a family look, except medication. The area wraps the 1.8 Settings place in a single `LazyColumn` item (✔ `AreaScreens.kt` :753–765).
- The result is 14 sections at one level, in this order:
  1. reminders-off card;
  2. week-4 offer;
  3. medication cards;
  4. add;
  5. summary;
  6. „איך אתה מרגיש?“;
  7. 13 chips;
  8. dots;
  9. tasks;
  10. history;
  11. sites;
  12. walking;
  13. ended;
  14. footer.
- The most frequent question („did I take it this week, when is the next, where do I inject?“) has no answer at the top.
- A rare, heavy action („סיום טיפול“) is a primary button beside „ערוך“, with no confirmation.
- „אזורים אחרונים“ repeats the site already printed in each „מנות שנרשמו“ line.
- `SymptomDots` draws 28 dots per symptom with no dates, legend or axis. Its meaning is only in TalkBack (`SideEffects.kt` :160–211).
- The add/edit form replaces the whole screen inside the same list item.

### 2.4 The weekly rhythm is not modelled
- **An early dose (more than 12 h before the due)** cannot be answered. The due still rings, and later shows „עוד לא סומן“.
- **A late dose:** the when-sheet offers only the due time, yesterday and today (`MedCard.takenChoices`). A dose taken two days late on a day in between cannot be picked.
- **No reminder before the day.** After the due there is one ring, up to three 30-minute „אחר כך“, one follow-up at +2 h, then nothing (✔ `MedAlarmPlanner`).
- **The notification has no „לא לקחתי“.**
- **A weekday or time change** is recorded (`ScheduleTimeline`) but never shown.

### 2.5 Silent limits
- The instructions are cut at 120 characters while typing, with no counter or message (✔ `INSTRUCTIONS_MAX = 120`). His missed-dose sentence was cut mid-way.
- The same silent cut applies to the name (60), the dose text (40) and notes (200).
- **Safety:** this is the one finding with a health edge. The leaflet sentence he typed is exactly what Kalil points to when a dose is unmarked (D-80).

### 2.6 Smaller
- With several medications, Today's card answers only the first (`MedicationCard.kt` :87).
- A task notification prints the raw ISO date (`MedAlarmPlanner.kt` :276).
- Tasks cannot be edited or deleted.
- Side effects of past days cannot be edited.
- The first-dose „בשעה אחרת“ can fail silently.

## 3. What the best weekly-shot apps do (sources)
**The leaflet (Mounjaro Medication Guide, https://pi.lilly.com/us/mounjaro-us-mg.pdf):**
- once a week at any time of day;
- the day may change if doses are ≥ 3 days apart;
- a missed dose is taken within 4 days, else skipped;
- rotate abdomen / thigh; the arm only when someone else injects.

Kalil never repeats these as rules (D-80). It points to the leaflet and keeps his own words in full (§2.5).

| Pattern | Who | Use in Kalil |
|---|---|---|
| The top shows the next shot (day or countdown) and the suggested site | Shotsy, Glapp, Pep, MeAgain (store listings) | The hero: „השבוע“ — taken ✓ or the next day, time and site |
| One-tap log; the real time can be set (Now / On time / Set time) | Shotsy, Pep, Apple Health, Medisafe help centre | One primary „סמנתי שלקחתי“; „מתי?“ with the days of this week |
| A late or early shot is recorded at its real time, and the fixed weekday stays; changing the day is a separate edit | Medisafe ("does not automatically reschedule"); Shotsy 3.4 "review past scheduled shots" | The answer belongs to the nearest due; the weekday changes only in the form |
| A reminder up to 24 h early; Taken / Snooze from the notification | Glapp; Apple (Taken / Skipped); Medisafe (Take / Snooze / Skip) | The evening before (owner); „נלקח“ · „אחר כך“ · „לא לקחתי“ |
| A notification tap opens the relevant screen with Home behind it | Android guidance (developer.android.com/develop/ui/views/notifications/navigation) | Every module notification opens the area (`MedDest`) |
| Site rotation on a visual map with a suggestion; sites can be turned off | Shotsy ("simple visual map"), Glapp, Pep | A small body map in the hero, the suggestion marked |
| Side effects as chips + severity; shown next to doses | Pep, MeAgain, Glapp, Shotsy | One row „איך אתה מרגיש?“ → the existing sheet; a readable 4-week list |
| Complaints: reminders that don't arrive; rigid schedules; clutter and scrolling | Samsung community, Shotsy and Lilly Health reviews | One screen, one action, quiet by default |
| Praise: "simple", "doesn't annoy me with notifications", on-device data | Shotsy and MeAgain reviews | Fits P1, P13 and D-79 |

**Not verified:** which screen each app opens from a notification. Most claims come from the developers' own listings, not hands-on testing.

## 4. The direction (for the mockups)
**One home, one job on top.**
- The area (`MedDest`) is the only medication place. Today's card, every notification and the summary reminder open it.
- Settings keeps only the module switch.
- The area gains the ⋮ menu (about, when to get help, off, delete) and Undo through the change bar.

**The hero is „השבוע“**, the area's one primary action, in four states:
1. **Before the day:** „הבאה: חמישי 17.12 · 10:00 · בעוד 3 ימים“, with the suggested site and a quiet „כבר לקחתי“.
2. **The day:** a large „היום · 10:00“, the site and the primary „סמנתי שלקחתי“.
3. **Taken:** „✓ נלקח היום 12:57 · בטן שמאל“ and the next date.
4. **Unmarked:** „המנה של חמישי עוד לא סומנה“, with „לקחתי“ (the real day from this week's chips), „לא לקחתי“ and the leaflet link. Never „החמצת“.

**A dose answers the nearest due** (bookkeeping, not advice):
- a mark on Tuesday closes Thursday's dose, and Thursday's reminder stays silent;
- if that due is already answered, the mark is an extra dose and says so.
- This replaces the 12 h window on the area. *Assumed, to confirm with the mockups.*

**Below the hero, in this order:**
1. the weeks strip „8 השבועות האחרונים“, newest on the right (R-02). Each week shows ✓, — or ○ with its date; a tap opens that dose. It replaces „מנות שנרשמו“ and „אזורים אחרונים“.
2. the medication card: name, schedule, dose „כפי שנרשם“, the instructions in two lines with „עוד“, „פתח את העלון“. ⋮ holds edit, change day/time, extra dose and end treatment (with a confirmation);
3. „איך אתה מרגיש?“: one row, then the existing sheet, plus a plain 4-week list („עייפות · 3 ימים · הכי חזק: קל“);
4. medical tasks: open ones with dates in words, „+ משימה“ as a sheet, edit and delete on tap, done ones folded;
5. „לביקור אצל הרופא“: the summary;
6. walking, when gated in.

**Reminders:**
- the evening before (weekly, on by default, 20:00, editable);
- the due time with „נלקח“ · „אחר כך“ · „לא לקחתי“;
- the +2 h follow-up as today;
- every tap opens the area.

**The form:**
- A new medication is three short steps: (1) what, (2) when + the evening reminder, (3) the dose and instructions as written.
- Edit is the same fields on one page.
- Limits get a visible counter. Instructions go up to 1,000 characters.
- No schema change is expected for the text: the column is TEXT. To check in the plan: where the evening-reminder flag lives.

## 5. What stays (D-78…D-85, P13)
- Off by default, invisible when off.
- Data on the phone only.
- Lock-screen privacy.
- The dose is his free text, never parsed (D-80): no missed-dose rules, no titration, no "take/skip".
- The bubble is never shown with medication.
- Every write goes through `ChangeWriter`.
- Tap budgets never grow (P10): marking from the notification stays 1 tap, and from Today 1 (+1 for another site).
