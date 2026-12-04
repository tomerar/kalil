# QA flows: launch readiness (010), F53–F57

Method: `docs/qa-strategy.md`, seven shapes, input realism (D-48).

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| **F53 First dose already taken** | Add a med at 14:00 whose dose was at 09:00 → "Already took?" → yes at 09:00 → history shows it as the scheduled dose; the summary counts 1/1 | "Not yet" → the Due line works; "another time" in the future is rejected kindly | Weekly med added on a non-due day: the question is about this week's due day | Added before the due time: no question; start day in the past: the question is about the latest due | Kill the process on the question sheet: nothing half-written | Undo the answer | A stranger logs the first dose without help |
| **F54 Night dose times** | Weekly Thu 01:30 rings Thursday 01:30, card says Thursday | Morning „נלקח“ never answers tonight's dose | Daily 02:00 + a Later at 03:40 → rings after 04:00 | DST nights (IL and NY), day start ≠ 04:00 | Reboot at 01:00 | Time zone change | — |
| **F55 Schedule change keeps history** | Mon → Thu after 4 Mondays: the summary still shows 4/4 Mondays, Thursdays from the change on | Change twice in a day | Dose text change + weekday change | Change on the due day after taking it | Restore an older backup (1.8.0 format) | Undo the change | The visit summary reads correctly in en and he |
| **F56 Notifications denied** | Deny on Android 13+: no alarm storm (≤ 1/h per planner), Today says reminders are off and how to fix | Deny the medication channel only → the med screen says so | Grant later → reminders re-arm | Exact alarms revoked | Doze overnight | Time set forward/back | A stranger denies twice and still understands |
| **F57 Stranger first run** | Fresh install, no Claude, no GitHub, English: setup → Today usable; the bundled instructions show no owner text; update link → the public APK | Goal BMI < 18.5 → warning + confirm; a small older woman's target ≤ TDEE | Hebrew + female profile | 360 dp, 200 % font | Rotate mid-setup | Restore from a 1.7 backup | The whole run, as written |

## Case catalog (T595 QA, coverage-checked)

Every cell above as a numbered case. [A] = an automated test whose name carries the id (`F53_G1`); [D] = a device
step in `ops/manual-tests.md` › "QA pass 1.8.1". `python3 android/scripts/qa_coverage.py --check` reads this list.
Invented names only; Kalil asks *when*, never how much (D-80).

## F53 — First dose already taken (T585)
- **G1** [A] A daily 09:00 (or weekly, due today) medication saved at 14:00 asks once „כבר לקחת את המנה של היום?“;
  „כן, ב-09:00“ answers today's scheduled due (its id, never an extra), and the question is gone.
- **B1** [A] „עדיין לא“ writes nothing and the question doesn't come back; „בשעה אחרת“ offers only 12 h before the due
  up to now — never a time in the future.
- **B2** [A] „בשעה אחרת“ starts at the clock time nearest the due, never later than now.
- **M1** [A] A weekly Monday medication added on Wednesday asks about this Monday — before the start day (A-11); the
  start day moves to that due so it counts as scheduled, not extra.
- **E1** [A] Added before today's due time → no question; a start day in the past → the latest due; a start day ahead
  or no schedule → no question.
- **E2** [A] FR-L43: an extra dose („מנה נוספת“) logs „עכשיו“ by default.
- **R1** [A] „רשום מנה שלקחתי“ with an empty history answers the latest due of the last week; Undo removes the dose and
  restores the start day.
- **I1** [D] Kill the process while the question sheet is open → reopen: no half-written dose, the medication saved.
- **U1** [D] A stranger adds a first medication whose dose was this morning and logs it without help.

## F54 — Night dose times (T584)
- **G1** [A] Weekly Thursday 01:30 rings Thursday 01:30 (not Friday); at Wednesday 23:00 the card asks about it, after
  it the dose is unmarked; the card shows the night dose and its answered line.
- **B1** [A] A morning „נלקח“ answers last night's dose, never tonight's; never a future due more than 12 h away.
- **M1** [A] Daily 02:00 with a „אחר כך“ at 03:40 rings at 04:10, after the day start, and answers that night's due
  (A-13, FR-L41).
- **E1** [A] DST nights in Asia/Jerusalem and America/New_York (gap forward, overlap once), and a day start other than
  04:00.
- **E2** [A] A-10: daily plans keep their 1.8.0 instants and ids; a morning dose is unchanged.
- **R1** [A] A-2: a dose answered before a time-zone change gets no reminder for that due afterwards.
- **I1** [D] Reboot the phone at 01:00 with a 01:30 weekly dose due → it still rings at 01:30.
- **U1** [D] A stranger sets a 01:30 dose and reads the card in English and in Hebrew (A-22 wording).

## F55 — A schedule change keeps the history (T586)
- **G1** [A] Thursdays before the change, Mondays after: past dues use the plan in force each day; the visit summary
  counts a Thursday answered before the change as n of n, no extra.
- **B1** [A] The first change keeps the old plan from the start day; a second change the same day replaces it.
- **M1** [A] A weekday change, then a dose-text change → the old plan from its start, the new one from today.
- **E1** [A] Changed on the due day after taking it → today stays under the old plan, the new one from tomorrow; the
  dose taken today counts under the old plan.
- **I1** [A] A-12: 1.8.0's parser reads the new JSON; a text-only history is byte-identical to 1.8.0's (backup goldens
  unchanged), so an older backup restores as before.
- **R1** [D] Change the weekday, tap „בטל“ in the snackbar → the medication and its history are as before.
- **U1** [D] The visit summary after a change reads correctly in English and in Hebrew (text and PDF).

## F56 — Notifications denied (T583, T592)
- **G1** [A] POST_NOTIFICATIONS denied (API 33+) or notifications off for Kalil (API 29–32 check): 24 h on a fake clock,
  no alarm storm (≤ 1 per channel per hour, ≤ 24 a day); water is never armed.
- **B1** [A] Only the water channel off → water is not armed; meals still are.
- **B2** [A] The medication channel off → the medication screen says reminders are off and offers the fix; channel on
  → no card (screenshot in en/he, light/dark).
- **M1** [A] Denied → no water alarm; granted and back in the app → water is armed again (one recompute).
- **E1** [A] A life-mode „Drop“ window (Sick) with notifications on → at most one per channel per hour.
- **E2** [A] A water alarm armed before notifications went off records its attempt; the next one is spaced.
- **E3** [D] Exact alarms revoked (Android 12–12L, API 31–32 settings; 13+ uses USE_EXACT_ALARM) → reminders still come, inexact, no storm.
- **R1** [A] A-28: clock +2 h, water fires, clock back 2 h → no stamp in the future, the next water rings.
- **R2** [A] A-28: a medication stamp and a „אחר כך“ made while the clock was ahead are cleared; past ones stay.
- **I1** [D] Doze overnight with notifications denied → battery stats show no wake-up storm in the morning.
- **U1** [D] A stranger denies notifications twice and still understands from Today and Settings how to turn them on.

## F57 — A stranger's first run (T580–T582, T588, T589, T591)
- **G1** [A] The bundled Claude instructions are generic: no owner name, city or account.
- **G2** [A] The update link is the Latest release page of the public repository.
- **G3** [A] A-16: a fresh install has photo sharing off.
- **B1** [A] A goal under BMI 18.5 → the dialog; „change it“ writes nothing, „keep it“ saves; under 18 → the kind note.
- **B2** [A] SC-L5: a woman of 60, 150 cm, 50 kg, sedentary → floor 1,200, target = TDEE 1,172, the kind line.
- **R1** [A] A-17: a folder holding only the beta's latest backup file is found and restored by the public app.
- **M1** [D] Setup in Hebrew with a female profile: wording, „…“ quotes, RTL and numbers read correctly.
- **E1** [D] Setup at 360 dp width and 200 % font: every button reachable, nothing cut.
- **I1** [D] Rotate the phone mid-setup → the entered values stay.
- **U1** [D] The whole first run as written, fresh install, no Claude, no GitHub, English: setup → Today usable.
