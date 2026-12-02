# QA flows for 008 (v1.7.0) — F41–F45

Method: `docs/qa-strategy.md`, skill `kalil-qa`.
- Every flow covers the **seven shapes** (good, bad, mixed, edge, interruption, recovery, first-time).
- Every flow also gets the passes: he/en, light/dark, 100/200 %, TalkBack.
- IDs continue from 007's F37–F40. [A] = automated (the test name carries the id). [D] = a device step in
  `ops/manual-tests.md`. [A+D] = both.
- **Tap budgets:** counted from Today or the notification; typing and the system camera's own taps are not counted.
- Fixtures: default meal windows (08:00–09:30, 12:30–14:00, 16:30–17:30, 19:00–20:30), quiet hours 22:30–07:00, day
  start 04:00, target 2,000 kcal, unless the case says otherwise. Time is a fake clock.

## F41 — Close the day: sheet and notification (T545, T548, T549)
- **G1** [A] 21:00, lunch and dinner open, breakfast logged → the notification „לסגור את היום?“ / „חסר: צהריים, ערב“
  with „לסגור את היום · לא אכלתי יותר · אחר כך“; tap → the sheet with two rows; lunch „רגילה · 700“ (2 taps), dinner
  „כמו אתמול · 520“ (2 taps) → „סגור את היום“ → state COMPLETE, the Today footer reads „היום סגור ✓“, the
  notification is gone.
- **G2** [A] Only dinner open, no photos → the notification's actions are [known meal] · „בערך: רגילה“ · „לא אכלתי“;
  „לא אכלתי“ (1 tap) → dinner skipped, the answer „סומן · בטל“ for 10 min; Today's dinner shows „לא אכלת · בטל“.
- **B1** [A] Nothing open and no photos at 21:00 → no notification (condition re-checked at fire).
- **B2** [A] The day already has a state (closed at 20:40) → no notification at 21:00.
- **B3** [A] Sick mode → no close-day notification; Travel → one is posted.
- **B4** [A] (A-5) A day with no entries → „לא אכלתי היום בכלל“ opens the inline confirm „היום ייספר כ-0 קלוריות בחישוב
  היעד“ (nothing written yet); „כן, לא אכלתי“ → FASTED with every window meal skipped (two taps); Undo → the row as it was.
- **M1** [A] Close-day on (default) → the dinner reminder (21:15) is not armed; breakfast/lunch/snack reminders are;
  close-day off → the dinner reminder is armed again (SC-E5).
- **M2** [A] Fake-clock evening 19:00 → quiet hours with defaults: exactly one food notification (close-day); with
  close-day off: exactly the 1.6.0 set.
- **M3** [A] „לא אכלתי יותר“ with lunch and dinner open and one pending photo → both skipped, the photo stays pending,
  the state stays empty (the photo is still open), Undo restores both rows exactly.
- **E1** [A] Close-day time 23:00 with quiet hours from 22:30 → it rings 22:00 (30 min before quiet hours).
- **E2** [A] Sunday: close-day 21:00 posts; the weekly summary notice due 21:05 is held to 21:30.
- **E3** [A] NC-3 (a): no snack on ≥ 3 of the last 7 days → snack is not listed; with snacks on 3 days → it is.
- **E4** [A] A meal window that hasn't started (a late dinner window 21:30) → not listed at 21:00.
- **E5** [A] Logging into a skipped slot later (a snack after „לא אכלתי“) → the skip is cleared in the same
  transaction; Undo of that log brings the skip back.
- **I1** [A] Rotate and process death with the sheet open after two answers → the answers are saved, the sheet
  reopens on the same day with the remaining rows.
- **I2** [A] Reboot at 20:50 → the 21:00 alarm is re-armed; the phone off 20:30–21:40 → one catch-up post (TTL 120),
  never two.
- **R1** [A] „סגור את היום“ → Undo → state back to none; „פתח מחדש“ → none, the skips kept; Undo of „פתח מחדש“ →
  COMPLETE again.
- **R2** [A] „אחר כך“ → back at 21:30 on the same logical day; at 04:00 the snooze is dropped (SM-T-03).
- **U1** [A] First-time: TalkBack reads each row „ארוחת צהריים, לא נרשם“ and each chip with its kcal; the sheet's
  first line says what is missing; 200 % wraps chips, nothing clipped, budget unchanged.
- **U2** [D] A real evening on the phone: answer the notification, close the day, reopen it, check Today and History.
  Note anything that reads as a nag.

- **G3** [A] (T555 D8-02, A-2) „כמו אתמול“ in the sheet at 13:00 for a breakfast logged yesterday at 21:30 → the copy sits at 08:45 (the window's middle).
- **G4** [A] (T555 D8-02, A-2) „כמו אתמול“ from the notification at 21:00 for a lunch logged yesterday at 21:30 → the copy sits at 13:15, before a 20:00 cut-off.
- **B5** [A] (T555 R3) A day with no entries (every started meal skipped) → „סגור את היום“ asks the A-5 question; no COMPLETE row is written.
- **B6** [A] (T555 R5) Only photos waiting, nothing open → the notification has no „לא אכלתי יותר“ (the sheet and „אחר כך“ stay).
- **E6** [A] (T555 R1) A 1.6 upgrade with quiet hours 20:30–06:30 and no CLOSE_DAY row → close-day rings at 20:00 and posts.
- **E7** [A] (T555 R10) A window after midnight (00:30–01:30) is not open at 10:00 and sorts last; the day start is one constant (04:00).

## F42 — Snap now, pending photos, the Claude round (T543, T547, T550)
- **G1** [A] 13:05, lunch NOW → the chip „צלם“ (1 tap) → the fake camera returns a photo → a lunch entry PENDING with
  the photo, badge „ממתין לפרטים“, kcal „—“, „+ תמונה אחת ממתינה“ under the total; totals and rings unchanged.
- **G2** [A] The launcher shortcut „צלם ארוחה“ at 19:30 → the camera → a dinner pending entry (MealPreselect); at 15:30
  → „אחר“ (OTHER).
- **G3** [A] Tap the pending row → the "needs details" review: photo, „שלח ל-Claude“, sizes, „הזנה ידנית“, delete; no
  spinner.
- **G4** [A] Three pending photos → „שלח הכל ל-Claude (3)“: the clipboard holds the round text with three `photo-`
  refs; sequential mode sends photo 1 with its line; a pasted answer with three blocks → a review queue
  „תמונה 1 מתוך 3“; Confirm each → the three entries become CONFIRMED / CLAUDE with their photos; no new entries.
- **B1** [A] Camera cancelled → nothing written, no snackbar error; a file that can't be decoded → a kind line, nothing
  written, the temp file removed.
- **B2** [A] A block whose ref matches an entry that was already finished → a normal review (add as new / replace by
  the 1.6 rules), never a silent overwrite; a ref of a deleted pending entry → imported as a new meal.
- **B3** [A] Claude answers one merged block with no refs for three photos → the 1.6 rule (one meal), and the review
  offers no completion (three pending in that meal, not exactly one); the photos stay pending.
- **M1** [A] A share with blocks refs A, B, A' (a correction of A) → two reviews: A' and B.
- **M2** [A] Handoff experiment on: Kalil's camera → preview → „שמור לאחר כך“ → a pending entry (the same writer); „שלח
  ל-Claude“ unchanged.
- **M3** [A] A non-ref import into lunch while lunch has exactly one pending photo → the review's „זו התמונה מ-13:05 —
  השלם אותה“ is checked; Confirm completes that entry; unchecked → a second meal is added.
- **B4** [A] (A-3) A photo snapped yesterday 20:10 with a round ref, answered the next evening → completed (no 24 h
  window); update-by-ref never offers "Replace" for a pending entry.
- **E1** [A] „שליחה מרובה“ on, 3 photos → one `ACTION_SEND_MULTIPLE` intent with 3 streams, ClipData of 3 URIs, the
  read grant and `EXTRA_TEXT`; Claude not installed → the 1.4.1 route (store / share sheet), the refs are written.
- **E2** [A] Retention keep-days 1 → a 3-day-old pending photo's file is kept; once finished, the next retention run
  may remove it (its copy exists in the folder).
- **E3** [A] A pending photo on a past day (yesterday 20:10) → counted in yesterday's sheet and card, not today's.
- **E4** [A] (A-1) Snap at 21:30 after the eating window closed at 20:00 → the fast ends at 21:30 (a photo waiting for
  details is food, kcal unknown); Undo → it runs again; finished as ≤ the threshold → it runs again.
- **I1** [A] Process death while the camera is open → on return the photo is kept and logged once (the entry id from
  saved state).
- **I2** [A] Process death in the middle of the review queue (after 1 of 3) → the confirmed one stays CONFIRMED; the
  queue resumes at 2 from the pasted text kept in saved state, or the two stay pending.
- **R1** [A] **Regression (red on 1.6.0):** a PENDING entry is still PENDING after `RecognitionRetired.run()`.
- **R2** [A] **Regression (red on 1.6.0):** after a Merge restore of a backup with a PENDING entry, it is still PENDING.
- **R3** [A] Undo after a snap → the entry is deleted (tombstone), the file kept (D-40).
- **R4** [A] Undo of a completed round photo → the entry is PENDING again with its photo, no items, no fingerprint, no
  `importedAt`.
- **U1** [A] First-time: the badge reads „ממתין לפרטים“ (he) / "Needs details" (en) for PENDING and FAILED alike;
  TalkBack on the chip says „צלם את ארוחת הצהריים עכשיו, פרטים אחר כך“.
- **U2** [D] **M-ROUND** (owner, OnePlus 10T): three real photos, „שלח הכל ל-Claude“ in both modes; does Claude open
  one chat with all photos and the text; does it answer one block per ref; does the share back complete all three?
  The answer decides „שליחה מרובה“'s default (D-77).

- **G5** [A] (T555 R2) A snapped lunch counts as logged: the hero and the widget stop asking about lunch.
- **B5** [A] (T555 R4) A photo snapped > 24 h before a round completed it → a correction with its ref offers Replace; the same answer shared again is a duplicate.
- **M4** [A] (T555 R7) A round answer with its fences stripped (three bare blocks) → three photos completed.
- **I3** [A] (T555 R6) A half-sent round from yesterday never drives today's „שלח הכל ל-Claude“.

## F43 — Rough size (T544, T548)
- **G1** [A] 20 lunches in 28 days (p25 520, p50 640, p75 780) → chips „קלה · 520 · רגילה · 640 · כבדה · 780“.
- **G2** [A] 3 dinners logged → the defaults from the target: regular 600 (0.30 × 2,000), light 420, big 840.
- **B1** [A] Lunch history all 500 → light 450, regular 500, big 550 (≥ 10 % steps enforced).
- **B2** [A] An ESTIMATE entry never appears in usual-now (Add food, Today chips, notification "log X").
- **B3** [A] Yesterday's lunch was only an estimate → no „כמו אתמול“ chip for lunch.
- **M1** [A] A size on a pending photo → that entry becomes the estimate (CONFIRMED, ESTIMATE, photo kept); Undo →
  PENDING again with no items.
- **M2** [A] Edit an estimate: change its kcal → still an estimate („בערך“ badge); add a real item → MANUAL.
- **E1** [A] A history with a 2,400 kcal outlier → p75 not above 2,500; each size within 50…2,500; rounded to 10.
- **E2** [A] Estimates are excluded from the next day's percentiles (no self-reinforcing).
- **E3** [A] Sick/Break days are excluded from the history.
- **I1** [A] Rotate after tapping a size and before the snackbar ends → one entry, Undo still offered.
- **R1** [A] Undo a size → no entry, no library row created, usual-now unchanged.
- **U1** [A] First-time (no history at all): the defaults show with their numbers; TalkBack „ארוחה רגילה, 700
  קלוריות, רשום“; the entry name „ארוחת צהריים · רגילה (בערך)“ in he and "Lunch · regular (estimate)" in en.

## F44 — Yesterday, consistency and kind copy (T546, T551, T552)
- **G1** [A] Week Sun–Tue logged, Wednesday 08:00 before logging → the chip „השבוע: 3 מתוך 3“; after the first log
  today → „4 מתוך 4“.
- **G2** [A] Progress › Insights first card: 8 bars with their numbers (this week in progress); TalkBack lists them.
- **G3** [A] 08:30, yesterday's dinner open → the hero „אתמול חסרים: ערב“ (above meal actions, below a fast event);
  „להשלים“ → the sheet for yesterday; „רגילה“ → logged on yesterday; the card goes away; budget 2.
- **G4** [A] (A-12) Line A: yesterday not logged and not paused → „אתמול לא נרשם — זה בסדר…“ in the yesterday card;
  shown once — the next morning with yesterday still empty belongs to the life-mode card (FR-E52), not line A again.
- **G5** [A] (A-12) Line B: back after ≥ 2 missed days → „טוב שחזרת…“ on the first day something is logged; the day
  after says nothing.
- **B1** [A] 12:01 → no yesterday card; 11:59 → shown.
- **B2** [A] Yesterday closed as PARTIAL → no yesterday card.
- **B3** [A] Two days with nothing → `SuggestLifeMode` shows with line B's wording; no yesterday card on top of it.
- **M1** [A] One rule (FR-E60): a day with only a pending photo, a day with only „לא אכלתי“, a FASTED day → logged
  in the chip, the bars, the weekly summary's `daysLogged` and History's dot; a water-only day is not.
- **M2** [A] Back-filling Monday on Wednesday → Monday counts in this week's chip and bar at once.
- **E1** [A] Sunday 08:00, nothing yet → „שבוע שעבר: 6/7“; Sick days are left out of the denominator.
- **E2** [A] A week across the DST change → 7 days, no double or missing day.
- **E3** [A] Big day: yesterday 2,600 of 2,000 (130 %) → line C; 2,400 (120 %) → nothing; PARTIAL or pending → nothing.
- **I1** [A] „לא עכשיו“ on the yesterday card → stays hidden after a restart that day; shown again the next morning if
  the day before is open.
- **R1** [A] Undo of the log that finished yesterday → the card comes back (before 12:00).
- **U1** [A] First-time: the chip's sheet says what counts („גם „לא אכלתי“ ו„בערך“ נחשבים“); no „רצף“ loss words,
  no red (screenshot + `CopyLintTest`); fresh install with no history → no chip, no lapse line.
- **U2** [D] A real morning: open Today before 12:00 after an evening left open; finish it from the card; read the
  chip and Progress. Note how the copy feels.

- **G6** [A] (T555 R9) Back after a 40-day lapse (nothing in the 30-day look-back, older history) → line B shows.

## F45 — Day states: data, backup, target maths (T540–T543)
- **G1** [A] `DayStatusRepository`: setState COMPLETE/PARTIAL/FASTED, skip/unskip, reopen → `markedComplete` in sync
  (true ⇔ COMPLETE or FASTED); every write stamped by `WriteClock`.
- **G2** [A] `AdaptiveTdee`: FASTED with no entries counted at 0 kcal; COMPLETE counted; a v3 row with
  `markedComplete = true` reads as COMPLETE.
- **G3** [A] Fixtures `backup-v1.json`, `backup-v2.json`, `backup-v3.json` all restore; v2 → v3 fills `state: null`,
  `skippedSlots: ""`.
- **B1** [A] **Regression (red on 1.6.0):** a PARTIAL day with 2 meals and ≥ 60 % of target is excluded.
- **B2** [A] A day with a pending photo is excluded even when marked COMPLETE by an old row.
- **B3** [A] A backup with `formatVersion` 4 or `schemaVersion` 5 → refused („עדכן את קליל“); a restore row with an
  unknown `ReminderType` → dropped, no duplicate WATER row; an unknown `skippedSlots` name → dropped.
- **M1** [A] Merge: the same `logicalDay` under two ids, local newer → local kept (natural key); backup newer → its
  state and skips win together (one row).
- **M2** [A] History: COMPLETE filled, PARTIAL hollow (LOGGED), FASTED hollow with „צום“ in TalkBack.
- **E1** [A] **MigrationTest 3 → 4** with real-shaped v3 rows (PENDING/FAILED photo entries, tombstones, day_status
  true/false/deleted, reminder rows): every row and value equal; new columns at defaults; Room opens; `FROZEN_V3_SHA256`
  green.
- **E2** [A] A v4 database opened by the 1.6 code path → the downgrade guard (R27) refuses it with Export offered.
- **E3** [A] Export: a day file carries `state`, `skippedMeals`, `photosAwaitingDetails`; `complete` follows FR-E42.
- **I1** [A] Process death between the food write and the skip clear → neither or both (one transaction).
- **R1** [A] Replace restore of a v3 backup → the DB equals the original (round trip), including states and skips.
- **U1** [A] `CopyLintTest`: the retired badge strings („ממתין לניתוח“, „להזנה ידנית“) and streak copy are gone in he/en;
  the FR-E72 bans hold.
- **U2** [D] Owner's phone: install 1.7.0 over 1.6.0 with real data → nothing lost (counts vs the last backup
  manifest, R05); a day marked complete in 1.6 still shows „היום סגור ✓“.
- **M3** [A] (T555 D8-03) A ≤ 1.2 PROPOSED photo is not waiting: History's count, retention and the fast leave it out.
- **U3** [A] (T555 D8-07, D8-08) `CopyLintTest`: the FR-E80 en labels ("I didn't eat", "Close the day") and the FR-E71 partial ending in he/en.
