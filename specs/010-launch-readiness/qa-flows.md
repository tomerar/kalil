# QA flows: launch readiness (010), F53–F57

Method: `docs/qa-strategy.md`, seven shapes, input realism (D-48).

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| **F53 First dose already taken** | Add a med at 14:00 whose dose was at 09:00 → "Already took?" → yes at 09:00 → history shows it as the scheduled dose; the summary counts 1/1 | "Not yet" → the Due line works; "another time" in the future is rejected kindly | Weekly med added on a non-due day: the question is about this week's due day | Added before the due time: no question; start day in the past: the question is about the latest due | Kill the process on the question sheet: nothing half-written | Undo the answer | A stranger logs the first dose without help |
| **F54 Night dose times** | Weekly Thu 01:30 rings Thursday 01:30, card says Thursday | Morning „נלקח“ never answers tonight's dose | Daily 02:00 + a Later at 03:40 → rings after 04:00 | DST nights (IL and NY), day start ≠ 04:00 | Reboot at 01:00 | Time zone change | — |
| **F55 Schedule change keeps history** | Mon → Thu after 4 Mondays: the summary still shows 4/4 Mondays, Thursdays from the change on | Change twice in a day | Dose text change + weekday change | Change on the due day after taking it | Restore an older backup (1.8.0 format) | Undo the change | The visit summary reads correctly in en and he |
| **F56 Notifications denied** | Deny on Android 13+: no alarm storm (≤ 1/h per planner), Today says reminders are off and how to fix | Deny the medication channel only → the med screen says so | Grant later → reminders re-arm | Exact alarms revoked | Doze overnight | Time set forward/back | A stranger denies twice and still understands |
| **F57 Stranger first run** | Fresh install, no Claude, no GitHub, English: setup → Today usable; the bundled instructions show no owner text; update link → the public APK | Goal BMI < 18.5 → warning + confirm; a small older woman's target ≤ TDEE | Hebrew + female profile | 360 dp, 200 % font | Rotate mid-setup | Restore from a 1.7 backup | The whole run, as written |
