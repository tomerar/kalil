# QA flows for 009 (v1.8.0) — F46–F52

Method: `docs/qa-strategy.md`, skill `kalil-qa`.
- Every flow covers the **seven shapes** (good, bad, mixed, edge, interruption, recovery, first-time).
- Every flow also gets the passes: he/en, light/dark, 100/200 %, TalkBack.
- IDs continue from 008's F41–F45. [A] = automated (the test name carries the id). [D] = a device step in
  `ops/manual-tests.md`. [A+D] = both.
- **Tap budgets:** counted from Today, the notification or the medication screen; typing is not counted.
- **Fixtures use invented data only:** medication „תרופה לדוגמה“ / "Example medication", dose „כפי שנרשם“, weekly
  Thursday 18:00 unless the case says otherwise; a pill „כדור לדוגמה“ daily 08:00. Default meal windows, quiet hours
  22:30–07:00, day start 04:00, target 2,000 kcal, floor 1,500, protein target 140 g. Time is a fake clock.

## F46 — The module switch, P13 and privacy (T561, T562)
- **G1** [A] Settings › מתקדם › „מודולים נוספים“ › switch on (3 taps) → the intro „קליל עוזר לך לעקוב…“ → „הבנתי“ →
  the form; the hub now has the module's place after „יעד“.
- **G2** [A] A database full of module rows (5 medications, 50 doses, 30 side effects, 10 tasks) → the repo export:
  no module key and no fixture name in any file (days, profile, state, summaries, weekly, `snapshot/latest.json`).
- **G3** [A] Module on with a dose due → the Today card shows; module off → no card, no hub place, no notification,
  no protein chips, no low-intake line, no fluids line; on again → all back as they were.
- **B1** [A] Fresh install and a 1.7 → 1.8 upgrade → the module is off; the hidden-entry-point test finds no 009 entry
  point visible (SC-RX1); the deep link `SettingsSection.MEDICATION` opens מתקדם with the switch highlighted.
- **B2** [A] „מחק את נתוני הליווי“ → the two-step confirm; cancel at step 2 → nothing deleted; confirm → tombstones
  for every module row, the module off.
- **B3** [A] GitHub restore with the module on → the line „שחזור מ-GitHub לא כולל נתוני ליווי תרופתי…“; a Replace
  from the REPO snapshot leaves every module row in place.
- **M1** [A] Module off: Today's protein row, the close-day header and the water card are identical to 1.7.0
  (screenshot and semantics tests); the Movement section is identical except the general walking bar and goal (A-15
  (c), NC-2 (a)), and the snapshot `data` differs only by `stepDays[].walkMinutes` and the WALK reminder's
  `walkGoal`/`walkGoalWeek` (A-15 (b)).
- **M2** [A] Merge-restore a format-4 file with module rows (module on in the file, off on the phone, the phone's row
  newer) → the data is restored and hidden; the result line „נמצאו נתוני ליווי תרופתי — הם שמורים ומוסתרים…“.
- **E1** [A] Replace-restore the same file into an off phone → the file's `med_settings` turns the module on.
- **E2** [A] With the module on and a dose due: `TodayRules.nextAction` and every widget's data are unchanged.
- **E3** [A] An exception whose message contains a fixture medication name → the crash log and the diagnostics report
  show it redacted; the report has no module field.
- **E4** [A] The weekly summary and the Weekly Story built with module data present contain no module line.
- **I1** [A] Process death right after turning the module on (before the intro) → it is on, the intro shows on the next
  open of the place.
- **R1** [A] Fixtures v1, v2, v3 restore into 1.8 with the module off and untouched; v4 restores every module row;
  a v4 export round trip is byte-stable.
- **R2** [A] `MigrationTest` 4 → 5 with real-shaped v4 rows keeps every row and value; `FROZEN_V4_SHA256` green; 1.7's
  guard refuses a format-4 file and a v5 database.
- **R3** [A] Off → snackbar „הליווי הוסתר — הנתונים נשמרו · בטל“ → Undo → on, alarms re-armed.
- **R4** [A] Reinstall (clear data) + the first-launch folder restore → the module is on with its data.
- **U1** [A] First-time: TalkBack reads the switch row with its one-line explanation; 200 % wraps; the intro has one
  button; nothing in What's new mentions the module while it's off.
- **U2** [D] The architect reads `ops/claude-review-prompt.md`'s medication rule and one hourly review run on a day
  with a note mentioning "medication" → Claude doesn't comment on it.

## F47 — Doses, reminders, sites and the unmarked dose (T560, T563, T567, T568)
- **G1** [A] Thursday 18:00 → the notification „הגיע הזמן לתרופה“ / „תרופה לדוגמה · כפי שנרשם“; „נלקח“ (1 tap) → a
  TAKEN row with the suggested site, „נרשם · בטל“ for 10 min; the Today card collapses to „נלקח 18:00 · הבא: חמישי“.
- **G2** [A] Daily pill 08:00 → the card at 08:00 without sites; „נלקח“ from Today (1 tap) → TAKEN; tomorrow the card is
  back.
- **G3** [A] Site rotation: history thigh R (3 weeks ago), abdomen R (1 week), abdomen L (2 weeks) with arms off →
  suggestion „ירך שמאל“ (never used); choosing „בטן שמאל“ saves that site.
- **B1** [A] A second „נלקח“ for the same due (card after notification, or two devices merged) → one row (the
  deterministic id); the card says „כבר סומן ב-18:00“.
- **B2** [A] No answer by 20:00 → one follow-up „עוד לא סומן — לקחת את תרופה לדוגמה?“; no third notification ever.
- **B3** [A] Thursday 22:30 (4 h after due) → the card „תרופה לדוגמה מחמישי עוד לא סומן“ with „לקחתי“ · „לא לקחתי“
  and the leaflet line; no hours, no "you can still take it"; the next due arrives → the card is gone and history says
  „לא סומן“.
- **M1** [A] The reminder fires at 18:00 in Normal, Sick, Travel and Break, and at 23:00 inside quiet hours (a dose set
  to 23:00; NC-7 (a)); intensity Calm doesn't change it.
- **M2** [A] Close-day at 21:00 and a daily dose at 21:00 → both notifications post; neither absorbs the other; the
  close-day rules (D-74) are unchanged.
- **M3** [A] Editing the dose text → a timeline entry „מ-<day>: <text>“ with Undo; earlier dose rows keep their old
  text.
- **E1** [A] DST weeks (spring and fall) → one due each Thursday at 18:00 local, never two, never none.
- **E2** [A] A dose answered at 01:30 after midnight → logged on the previous logical day; „לקחתי · אתמול“ from the
  unmarked card → `takenAt` the due time of the day before.
- **E3** [A] Five medications → notification ids 8100–8104 stable after ending and re-adding one (`notifSlot`);
  `NotificationIdsTest` finds no duplicate id constant in the app.
- **I1** [A] Reboot at 17:50 → the 18:00 alarm re-armed; the 1.7 → 1.8 update at 17:55 → re-armed; phone off
  17:30–21:30 → one catch-up post (TTL 180), never two.
- **I2** [A] Process death between „נלקח“ and the snackbar → one row; Undo still works from the notification answer.
- **R1** [A] Undo of „נלקח“ (snackbar or the notification's „בטל“) → no row, the reminder state back to due, the
  follow-up re-planned.
- **R2** [A] „אחר כך“ three times → three snoozes of 30 min; a fourth is not offered.
- **U1** [A] First-time: every module string passes `CopyLintTest` (FR-RX71: no dose advice, no "missed"); TalkBack
  reads the card „התרופה שלי: תרופה לדוגמה, היום ב-18:00, לא סומן. כפתור: נלקח“; the lock screen shows only
  „תזכורת מקליל“ (`VISIBILITY_PRIVATE`).
- **U2** [D] **M-DOSE** (owner, OnePlus 10T): a real dose day — the notification on the locked screen shows no name,
  „נלקח“ works from it, the card reads clearly; note anything that reads as an instruction.

## F48 — Side effects and when to get help (T565, T569)
- **G1** [A] Medication screen › „בחילה“ › „קל“ (2 taps) → saved with Undo; the chip shows „בחילה · קל“.
- **G2** [A] Today card › „איך אתה מרגיש?“ › „עצירות“ › „בינוני“ (3 taps) → saved; the 28-day row shows a dot today.
- **B1** [A] „אחר“ with an empty text → not saved, the field asks for a few words; with text → saved as OTHER.
- **B2** [A] Logging „כאב בטן · חזק“ → the care card opens once with the emergency block first; logging it again the
  same day doesn't reopen it.
- **M1** [A] „בחילה · קל“ then „בחילה · חזק“ the same day → one row, severity SEVERE (the writer keeps the higher
  one); a merge is last-writer-wins like every row, so an older MILD row from a backup keeps SEVERE (FR-RX30).
- **M2** [A] „הקאה“ logged → the water card shows the fluids line for that day only; the fluid goal is unchanged.
- **E1** [A] „שלשול“ on two days in a row → the care card opens once on the second day.
- **E2** [A] An unknown symptom name in a restored file → restored as OTHER with the original name in the note.
- **I1** [A] Rotation between the chip and the severity row → the row is still open; one tap saves once.
- **R1** [A] Undo of a logged symptom → no row; the dots updated.
- **U1** [A] First-time: the care card's strings contain no diagnosis words, no „הפסק“/"stop", no "skip"; its sources
  line is present; TalkBack reads each dot row as text („בחילה: 5 ימים…“).
- **U2** [D] The architect reads the care card (he + en) next to the leaflet sections it cites (USPI §5/§17, EU PIL)
  and confirms every line is there and nothing more.

## F49 — Protein first and low-intake days (T565, T570)
- **G1** [A] 15:30, protein 40 / 140 g with breakfast and lunch ended → „חסרים עוד 100 ג׳ חלבון היום“
  (target − eaten) and three chips
  from his own foods by protein per portion; a chip (1 tap) logs at its usual amount to the current meal with Undo.
- **G2** [A] 21:00, counted 700 kcal, no pending photos, not PARTIAL → the low-intake line on Today and in the
  close-day sheet header; no number comparison, no praise.
- **B1** [A] Counted kcal already above target at 16:00 → no protein chips.
- **B2** [A] A pending photo on the day → no low-intake line (unknown ≠ low).
- **M1** [A] He has one high-protein food of his own → one own chip + two bank chips marked „מהמאגר“; a dismissed
  („אל תציע“) food never appears; an ESTIMATE entry never appears.
- **M2** [A] Three low days in the last seven → the repeated line (doctor/dietitian) once; not again for 7 days.
- **E1** [A] A FASTED day (008) → no day line, but it counts toward the 3-of-7 line.
- **E2** [A] With the module on, the protein tile is first and the first-meal hint shows once per day before anything
  is logged; targets, floor and the adaptive target are identical to the module-off run.
- **I1** [A] Rotate after a chip tap → one entry; Undo still offered.
- **R1** [A] Undo of a chip log → no entry; the chips recompute.
- **U1** [A] First-time: TalkBack reads a chip „יוגורט חלבון, 20 גרם חלבון, רשום“; 200 % wraps the chips; the line
  strings pass CopyLint (no "great job eating less").

## F50 — Walking minutes and the gradual goal (T564)
- **G1** [A] Minute buckets with 25 minutes ≥ 100 steps → 25 walking minutes for the day, saved with the steps.
- **G2** [A] Last two weeks 80 and 100 minutes, target 150 → goal 90; a week at 95 → next goal 105; a week at 60 →
  105 stays; the bar „הליכה השבוע: 70 / 105 דק׳“.
- **B1** [A] Steps off or not granted → no number; the bar explains how to turn steps on.
- **B2** [A] Buckets at 99 steps → not counted; 100 → counted.
- **M1** [A] A logged 30-minute WALK and 25 cadence minutes the same day → 30 (max, never 55).
- **M2** [A] NC-2 (a): with the module off, the walking bar still shows in Movement (general feature); with (b) it
  shows nowhere while off.
- **E1** [A] A week across DST → 7 days, no double or missing day; Sunday–Saturday like the consistency chip.
- **E2** [A] The target set to 60 while the goal is 90 → the goal becomes 60 at once (he can lower it; Kalil never
  does).
- **I1** [A] Health Connect throws mid-refresh → the day's cached minutes stay; no crash; the next refresh fills it.
- **R1** [A] A refresh after a restore → yesterday's and today's minutes recomputed, older days kept.
- **U1** [A] First-time: the goal setting shows „יעד כללי לבריאות (ארגון הבריאות העולמי). מה מתאים לך — בדוק עם
  הרופא.“; no "cleared"/"safe for you" wording; TalkBack reads the bar with both numbers.
- **U2** [D] **M-WALK** (owner): a timed 20-minute brisk walk → the minutes shown vs 20; recorded in the build log.

## F51 — Medical tasks (T563, T571)
- **G1** [A] Medication screen › „בדיקת דם“ › save (2 taps) → an undated task at the top of the undated group.
- **G2** [A] A follow-up visit on the 15th with „יום לפני · 09:00“ → a notification on the 14th at 09:00 with
  „בוצע · מחר“ and „הכן סיכום“ (NC-6 (a)); the reminder „ביום עצמו“ or „3 ימים לפני“ has no „הכן סיכום“.
- **B1** [A] A done task's reminder time comes → nothing posts.
- **B2** [A] A reminder at 06:00 inside quiet hours → posted at quiet end (07:00); „מחר“ tapped at 23:00 → the next
  day at quiet end, not 23:00; a reminder delivered late inside quiet hours → held to quiet end, not lost.
- **M1** [A] A repeating „חידוש מרשם“ every 3 months marked done → the next one 3 months later; Undo removes both
  changes.
- **E1** [A] A task on the 31st repeating monthly → the next on the last day of a shorter month.
- **E2** [A] Sick mode → the task reminder still posts (not dropped by life modes).
- **I1** [A] Reboot before a task reminder → re-armed.
- **R1** [A] „בוצע“ from the notification → done, then „בטל“ → open again, the reminder not re-posted for a passed time.
- **U1** [A] First-time: the kinds read as words; TalkBack „בדיקת דם, 15 בדצמבר, תזכורת יום לפני“; 200 % wraps.

## F52 — The visit summary (T566, T572)
- **G1** [A] 4 weeks of invented data → the summary has all eleven sections in order; „שתף כ-PDF“ (3 taps) → a PDF in
  `cache/summary/` handed to the share sheet; „שתף כטקסט“ → the same content as text.
- **G2** [A] Week 4 after the start day → the Today card „4 שבועות עם הליווי — הסיכום לביקור מוכן“ once; „לא עכשיו“
  hides it for good (stored in `med_settings.summaryOffers`, so a restore keeps it hidden).
- **B1** [A] No weights in the range → „אין נתוני משקל בתקופה“ (never 0 kg); no doses → „לא נרשמו מנות בתקופה“.
- **B2** [A] Average weekly loss > 1 % over a trend span of at least 3 weeks → the neutral line „ירידה של יותר מאחוז
  אחד בשבוע — כדאי לציין בביקור“; a span of 2 weeks → no line.
- **M1** [A] A dose change mid-range → both texts with their dates; doses list each with its own text.
- **M2** [A] Two medications, one ended in the range → both listed, the ended one marked „הסתיים ב-<day>“.
- **E1** [A] The language toggle „English“ on a Hebrew app → the PDF and text in English, numbers and dates in en
  format; the screen stays Hebrew.
- **E2** [A] A 12-week range → the PDF paginates with „עמוד N מתוך M“; no section split mid-row.
- **I1** [A] Process death on the summary screen with typed „שאלות לביקור“ → the text is kept (saved state).
- **R1** [A] A summary file older than 24 h → removed at the next start; module off → removed at once; never in a
  backup file.
- **U1** [A] First-time: the footer „מסמך זה נוצר מרישום עצמי באפליקציה ואינו ייעוץ רפואי.“ is on every PDF page;
  the dose text is labelled „כפי שנרשם על ידי המשתמש“; no name unless typed.
- **U2** [D] **M-PDF** (owner): open the PDF in two viewers; Hebrew right to left, numbers intact, text selectable or
  not (recorded); share it to himself and read it as the doctor would.
