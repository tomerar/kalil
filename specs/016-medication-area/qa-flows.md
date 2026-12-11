# QA flows: 016 → v1.9.7 (F91–F97)

The format follows `android/scripts/qa_coverage.py`:
- The seven shapes are **G** good, **B** bad, **M** mixed, **E** edge, **I** interruption, **R** recovery and **U** first-time.
- **[A]** means automated; **[D]** means done on the device by a person.

A case is covered when a test name contains its id, e.g. `F91_G1`.

The 1.8 and 010 module flows F46–F56 are re-run (spec A-18). A case whose place moved is re-pointed to its new test (listed in the T736 report).

## F91 — the week and the hero (FR-MA20…MA35, SC-MA3)
- **G1** [A] Weekly Thursday 10:00, dayStartHour 4: at Wed 19:59 BETWEEN, Wed 20:00 EVE, Thu 04:00 (day start) DUE, Thu 14:00 LATE, Wed 20:00 the next state, and the old dose in History as „לא סומן“.
- **G2** [A] DUE → one tap on „סימנתי שלקחתי“ → TAKEN with the suggested site; the change bar; undo → DUE again with the exact rows.
- **G3** [A] The ring centre block lies inside the inner radius at 118 dp and 64 dp, in he/en at 100 % and 200 %; empty segments draw no pixels (owner fault 2).
- **B1** [A] A mark in the future is refused by the picker; `answerDue` on an answered target returns AlreadyAnswered and writes nothing.
- **M1** [A] Two medications (weekly LATE + daily DUE) → the hero is the weekly LATE; the daily is a row whose circle marks it now.
- **E1** [A] Early mark on Tuesday → EARLY until the end of Thursday; Thursday's EVE, DOSE and FOLLOW are not planned.
- **E2** [A] A late mark on Saturday for Thursday keeps `takenAt` on Saturday; k = 1 on Saturday; the weekday stays Thursday.
- **E3** [A] The DST weeks (spring and autumn) and dayStartHour = 4: every boundary holds.
- **E4** [A] A due inside an off range: no state, no reminder, not „לא סומן“.
- **E5** [A] Weekly Thursday 01:30 with dayStartHour 4 → EVE Wed 20:00–00:30, DUE from 00:30, kicker „הלילה, 01:30“ (A-4).
- **E6** [A] An early mark on Tuesday, then the weekday changes to Wednesday → no DUE and no DOSE this week; the first new due is next Wednesday (A-5).
- **E7** [A] A three-week-old unmarked due is never the hero or the mark target; an early mark Wed 21:00 shows EARLY through Thursday (A-3).
- **I1** [A] The process dies mid-mark (after the write, before the UI) → on reopen the hero shows TAKEN and the bar is gone, with nothing doubled.
- **R1** [A] „לא לקחתי“ → SKIPPED until the next evening; undo from 🕒 „שינויים“ restores the open dose.
- **U1** [D] A first-time user, given only the phone, marks this week's dose from More in ≤ 2 taps and says what the ring means.

## F92 — reminders and notifications (FR-MA50…MA60, SC-MA4, SC-MA5)
- **G1** [A] The plan table (`MedReminderPlanTest`): EVE at 20:00 the day before; DOSE at due; FOLLOW at +2 h.
- **G2** [A] „נלקח“ from the notification → TAKEN with the site; the answer notification „נרשם 10:03 · ירך ימין“ with „בטל“; FOLLOW cancelled.
- **G3** [A] A tap on any module notification → the area; back → More; back → Today. A stale 1.9.6 summary intent opens Tools › summary (A-11); the targets never overwrite each other (A-12).
- **B1** [A] Notifications off at the system level → the area line „ההתראות כבויות…“ and Tools › Reminders link; nothing crashes.
- **M1** [A] „אחר כך“ → nothing written; FOLLOW still comes at +2 h with „נלקח“ · „לא לקחתי“ only.
- **E1** [A] A dose at 20:30 → no FOLLOW (22:30 ≥ 22:00), and the dose text ends with „זו התזכורת היחידה היום.“
- **E2** [A] Quiet hours 22–09 with a 06:00 dose → DOSE rings, no FOLLOW; quiet hours 22–07 → FOLLOW at 08:00.
- **E3** [A] The EVE notice inside quiet hours posts silently on `medication_quiet` (Assumed #1).
- **E4** [A] The task notification shows the date in words in he and en (G-12) and opens Tools › tasks.
- **E5** [A] A zone change Israel → London between EVE and DOSE → one DOSE at 10:00 London time, no double post (SC-MA5).
- **E6** [A] Due 23:00 and due 00:30 → no FOLLOW, with quiet hours on and off (A-10).
- **I1** [A] Marking in the area while the DOSE notification shows → the notification is cancelled and the FOLLOW is not posted.
- **R1** [A] The upgrade from 1.9.6 with a ledger snooze from „אחר כך“ (`AlarmChannel.MED_DOSE`) → after the first start no snooze fires; the new plan is in place (A-11).
- **R2** [A] Undo from the answer notification → the dose is open again and a FOLLOW still ahead is re-planned.
- **U1** [D] On the phone, a real Thursday: the evening notice, the dose notification, „נלקח“, and the lock screen shows „תזכורת מקליל“ only.

## F93 — marking details: time, site, early, late (FR-MA40…MA47)
- **G1** [A] Another time and site: the sheet shows „זה יירשם למנה של חמישי 17.12“ before „סיום“; the chosen site is saved.
- **G2** [A] The site grid: the suggested site is preselected with „מוצע“; last week's says „בשבוע שעבר“; TalkBack reads „ירך ימין, מוצע“.
- **B1** [A] The date picker offers only 6 days before the target due until now.
- **M1** [A] Arms turned on in Tools → the „זרוע“ row appears and enters the rotation; off → the one line shows.
- **E1** [A] RTL: „ימין“ is the right column in Hebrew and the left in English (a mirrored layout test).
- **E2** [A] A pill: the sheet has no „איפה“.
- **I1** [A] Rotate while the sheet is open → the choices are kept (saved state).
- **R1** [A] Extra dose from ⋮ → a row marked „נוספת“ in History; it never answers a due.
- **U1** [D] No body drawing anywhere (owner fault 3), checked on the device.

## F94 — seeing it work: level and weight by dose (FR-MA70…MA80, SC-MA6)
- **G1** [A] Tirzepatide weekly 2.5 mg × 4 marks → the curve equals the golden table within 0.01 mg; today on the right; ▲ at each mark.
- **G2** [A] Weight by dose: two dose periods → two bands with labels; „מאז שהתחלת“ = trend difference; per-period lines.
- **G3** [A] „−2.4“ renders with the minus at the left edge in Hebrew (owner fault 1), via `signedRun`.
- **B1** [A] Ingredient „אחר“, a pill, or no mg → no level tab, no mg number anywhere; the hint row shows once for a weekly injection without an ingredient.
- **M1** [A] A history of text-only doses + new mg marks → the backfill question; „כן“ sets mg on the exact-text rows only, as one journaled change; undo restores.
- **E1** [A] Fewer than 2 trend days since the start → „צריך עוד כמה שקילות…“ and no number.
- **E2** [A] `KalilChart(WEIGHT)` without bands is byte-identical to the 1.9.6 golden.
- **E3** [A] The grep test: nothing outside the chart, readout, TalkBack summary, table and How sheet reads `DoseLevel`; no threshold or band on the level chart.
- **I1** [A] A mark added while the chart is open → the curve updates once (model built once per change).
- **R1** [A] Undo a mark → the curve and the supply return to their previous values.
- **U1** [D] The owner reads „איך חישבתי“ and can say it is an estimate, not a measurement.

## F95 — feel, hunger, hard day, knowledge (FR-MA81…MA93)
- **G1** [A] Hunger 4 saved → one `med_hunger` row for today; the row subtitle „היום: רעב 4 · נרשם“; again → replaced (journaled).
- **G2** [A] „קשה לי היום“ reveals the symptom chips, today's protein and water, the protein-gap chips when the 1.8 rule holds, „מה עוזר“, „זה בדרך כלל עובר“ and the red flags.
- **G3** [A] „חייג 101“ starts `ACTION_DIAL`, never `ACTION_CALL`, and shows in the he locale only. Every 1.8 `med_help_*` key is reachable from ⋮ „מתי לפנות לעזרה“ (A-7).
- **B1** [A] Close the sheet without „שמור“ → no hunger written (symptom chips save on tap, as 1.8); no notification ever asks about hunger.
- **M1** [A] The hunger line shows only with ≥ 3 answers this week and ≥ 3 in the first 7 answered days.
- **E1** [A] `LearnPick`: DUE → the site card; a dose change within 28 days → nausea; the protein gap → protein; otherwise the week's card.
- **E2** [A] `MedCopyTest`: no banned word in he or en module strings.
- **I1** [A] Vomiting chosen → the fluids line appears (1.8 rule).
- **R1** [A] A symptom saved here is editable from Tools › Symptoms, with the same id `se-<day>-<SYMPTOM>`.
- **U1** [D] On a hard day, the owner finds the help in ≤ 2 taps from the area.

## F96 — Tools, form, supply, privacy (FR-MA63…MA66, MA94…MA106, MA120…MA123)
- **G1** [A] Tools shows 8 rows; each opens its sheet or list.
- **G2** [A] History: a „לא סומן“ week answered as TAKEN at a chosen time; the schedule never moves.
- **G3** [A] „קניתי עט“ at 1 left with 4 per pen → 5; the change bar; undo → 1.
- **B1** [A] The instructions field stops at 1,000 with the counter in the error colour; the name at 60; no silent cut (typed one character at a time).
- **M1** [A] A dose change 2.5 → 5 mg → the next mark snapshots 5 mg; older marks keep 2.5; the chart has two periods.
- **E1** [A] Supply at 0 → „העט נגמר“; never negative; the EVE line „העט נגמר“.
- **E2** [A] End treatment → the confirmation; undo → active again with its reminders re-planned.
- **I1** [A] Rotate in the middle of the 3-step form → the step and the fields are kept.
- **R1** [A] Module off → the area leaves; the channels are deleted; the data is kept; on again → everything is back.
- **U1** [D] Add a medication from zero in ≤ 3 screens.

## F97 — data safety, privacy and nothing lost (FR-MA01, MA120…MA123, SC-MA1, SC-MA2, SC-MA7)
- **G1** [A] Schema 6 → 7 with module data: every row survives; the new columns hold their defaults; `FROZEN_V7_SHA256`.
- **G2** [A] Backup v1…v4 fixtures restore into v5; a v5 round trip is byte-stable.
- **G3** [A] The REPO scope has no medication, `medHunger` or supply data (F46 privacy extended).
- **B1** [A] A v5 backup with an unknown `ingredient` value restores with null (EnumTolerance).
- **M1** [A] A restore over existing module data follows the `carriesModule` Replace rule, including `medHunger`.
- **E1** [A] Today, Food, Progress, the close-day sheet, Today's water sheet, the Water area, widgets and the Weekly Story with the module on, a dose DUE and vomiting logged today are byte-identical to module off (goldens + compose-tree search). After a mark in the area, Today has no change bar and „שינויים“ from Today lists no MED group (A-1, A-2).
- **E2** [A] The More tile shows no name or dose in any state.
- **I1** [A] Crash logs and diagnostics mask medication names (1.8 masking) for the new tables too; `deleteAll` scrubs mg, ingredient, supply and hunger (A-9).
- **I2** [A] A journal revert of „סיום“ with the slot taken → a new slot; with 5 active → refused; a weekday revert after a mark → refused (A-6).
- **R1** [A] Every [screen-map.md](./screen-map.md) row has a passing test or a manual case.
- **U1** [D] The owner's phone check: one real week (SC-MA9).
