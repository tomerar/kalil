# B — Medication module (1.8.0) pre-launch review

Read-only review. No gradle run. Every finding below comes from reading the code. Paths are relative to
`/home/user/kalil/android/` unless they start with `specs/`.

Severity scale: Critical = data loss, security, a crash on the main flow or wrong medication behaviour; High = the main
flow is broken or confusing for many users; Medium; Low.

---

## B-1 — High — A dose taken before the medication was added cannot be logged properly (the reported issue)
**Status:** PROVEN. The report is mostly right. One detail needs correcting: Today *does* offer „נלקח“ before the 4 h
mark, but it always records **now**. It never asks when he took it.

**Evidence**
- The module screen has no way to log a scheduled dose. The only write on the screen is ⋮ › „רשום מנה נוספת“
  (`ui/med/MedicationScreen.kt:200-219`), and its dialog says „רק אם הרופא הורה כך“ (`:236`). It has no time field:
  `MedicationViewModel.logExtra` writes `repo.logExtra(id, clock.nowMillis(), site)` (`ui/med/MedicationViewModel.kt:198-201`).
  The row gets a random UUID (`MedicationRepository.kt:376`), so it never answers the due. Today keeps asking
  about the same dose, and the visit summary lists it as „מנה נוספת“ while the due shows „לא סומנה“
  (`core/.../VisitSummary.kt:211-213`).
- When history is empty the screen shows only `med_history_none` „עוד לא נרשמו מנות.“
  (`MedicationScreen.kt:299`).
- Today, Due window (from the logical day start until due + 4 h): `DoseSchedule.state` returns `Due`
  (`core/.../DoseSchedule.kt:141-149`). `DueLine` calls `actions.onAnswer(dose, TAKEN, null, …)`
  (`ui/today/MedicationCard.kt:233-236`). `null` becomes `takenAt ?: now` in `MedicationRepository.answer` (`:354`).
  The result: he took it at 07:00, adds the medication at 10:00 and taps „נלקח“, and the log says 10:00.
- The „מתי לקחת?“ question with its time choices (`UnmarkedLine`, `MedicationCard.kt:264-325`) appears only when
  `now >= due.at + 4h` (`DoseSchedule.kt:143, 169`).
- If the dose was taken on an **earlier day** (for example, a weekly injection taken yesterday, with the weekday set to
  yesterday's), nothing on Today asks about it. The start day defaults to today (`MedicationForm.kt:80`,
  `MedicationRepository.kt:281`), and `isDueDate` drops any date before `startDay` (`DoseSchedule.kt:73`). The only way
  left is the "extra dose" path: wrong time, misleading copy, and it is counted as an extra.
- The planner can also post a follow-up „עוד לא סומן — לקחת את …?“ about a dose he already took. This happens when he
  adds the medication less than 2 h after its due time (`notify/MedAlarmPlanner.kt:102-121` uses `previous()`).

**User impact:** The first record is wrong: the wrong time, or an "extra dose" with a "doctor ordered" warning. It
breaks the site rotation, the 4-week summary („נלקחו 0 מתוך 1“ plus a „מנה נוספת“) and his trust on day 1.

**Suggested fix (smallest good fix)**
1. When a **new** medication is saved (`MedicationViewModel.save`, `isNew`), check
   `DoseSchedule.previous(plan(startDay = min(startDay, last due date)), now)`. If a due is at or before now within the
   last 7 days, show one sheet: „כבר לקחת את המנה של <יום>?“ with [כן, ב-<due time>] · [שעה אחרת] · [עוד לא]. „כן“
   calls `repo.answer(med, due.date, due.at, TAKEN, takenAt)`, which answers the due through the normal one-row-per-due
   id. For a weekly dose on an earlier weekday, allow the due date before `startDay` for this one answer, or set
   `startDay` to that due date.
2. In the module screen, when the medication has no dose rows, show „רשום מנה שלקחתי“ with day and time. It writes
   `answer()` for the matching due, or `logExtra(takenAt = chosen)` when no due matches. It must not carry the "only if
   the doctor ordered" line.
3. (P8, "two ways") Give Today's Due line the same „מתי?“ choice as the Unmarked line, or make „נלקח“ open the time
   chips with "now" as the first chip.

**Effort:** S–M. **Tests to add:** the `MedCard`/`DoseSchedule` case "medication created after its due today", and an
F47 UI case for the sheet.

---

## B-2 — High — A dose time between 00:00 and the day start (04:00) misbehaves
**Status:** PROVEN from code. No test covers the weekly case or the Today card at night.

`DoseSchedule.atClock` (`core/.../DoseSchedule.kt:91-95`) moves a time before `dayStartHour` to the **next** calendar
day. This is intentional and tested for daily doses (`MedModelTest.kt:91-98`). Two things follow:

a) **Weekly:** the form's day chip „ה׳“ plus time 01:30 is due on **Friday 01:30**, 24 h after what he chose. The
   module screen still says „כל חמישי ב-01:30“ (`MedicationScreen.kt:280-284`) and the summary says „פעם בשבוע, חמישי
   01:30“. The reminder rings a day late.

b) **Daily at 02:00:** the due for logical day D is at D+1 02:00. The daily Unmarked window runs from
   `due + 4h = D+1 06:00` until `unmarkedUntil = end of logical D = D+1 04:00` (`DoseSchedule.kt:169, 175-176`). That
   window is **empty**, so last night's dose is never asked about. From 04:00 on, `state()` takes `todayDue =
   dueOn(D+1)` (due D+2 02:00) and shows it as `Due` (`:141-149`). In the morning he sees „היום · 02:00 · <name>“ and
   taps „נלקח“ for the dose he took last night. The row is written for **tonight's** due date (`dose-<id>-D+1`). The
   planner then skips that due as answered (`MedAlarmPlanner.kt:82-88`), so **tonight's reminder never rings**. The
   summary shows D as „לא סומנה“ and D+1 as taken before its due time.

**Impact:** This is wrong medication-reminder behaviour (a skipped or late reminder). The configuration is rare (a dose
time after midnight), which is why this is High and not Critical. It becomes Critical if the owner, or any user, takes
a dose after midnight.

**Fix:** Pick one rule and apply it everywhere: "the clock time on the weekday he picked" for WEEKLY (use the calendar
date, not the logical date), and for DAILY show the line as „הלילה 02:00“. Make `unmarkedUntil` for DAILY at least
`due + 4h + N`, or use the next due. In the form, add a hint when the time is before the day start („02:00 נחשב ללילה
שאחרי <יום>“). Add tests for a weekly dose at 01:30, and for a daily dose at 02:00 checked at 07:00 on the next morning.
**Effort:** M.

---

## B-3 — High — Changing the weekday or schedule rewrites dose history in the visit summary
**Status:** PROVEN (code path). There is no test for it: `VisitSummaryTest` has no edited-schedule case.

`VisitSummary.doses` computes past dues from the **current** plan only (`core/.../VisitSummary.kt:197`). The plan comes
from the live medication row (`med/SummarySource.kt:84-88`, `med/MedPlans.kt:15-22`). The ids are keyed by due date
(`MedEnums.kt:82`), so rows answered under the old weekday no longer match any due:
- TAKEN rows become `EXTRA` („מנה נוספת“) (`VisitSummary.kt:211-213`).
- SKIPPED rows under the old schedule **disappear** (the filter keeps only TAKEN).
- Every new-weekday date since `startDay` shows as `UNMARKED` („לא סומנה“).

Example: a weekly injection on Monday since 1.11, taken 4 times. On 1.12 he moves it to Thursday. The 4-week summary
then shows „נלקחו 0 מתוך 4“, four „לא סומנה“ lines and four „מנה נוספת“ lines. The document is meant to go to his
doctor.

`saveMedication` keeps a timeline for the dose **text** (FR-RX11) but not for weekday, time or schedule
(`MedicationRepository.kt:267-324`). The Today card avoids the problem through the "latest answered" rule
(`DoseSchedule.kt:163-167`), but the summary does not use that rule. Changing `startDay` on an existing medication has
the same effect (dues before the new start vanish, so their answers count as extras).

**Fix:** Store a schedule timeline the same way the dose text is stored (`scheduleChangesJson`:
`{fromDay, schedule, weekday, timeMin}`) and compute dues per segment. A cheaper option is to count every scheduled-id
row (the `dose-<med>-<date>` prefix) as answering its own date: drop it from EXTRA, and skip UNMARKED dues that come
before the date of the schedule change. **Effort:** M (the schema already has the free-text JSON pattern, but a new
column needs a migration, so the cheap option comes first).

---

## B-4 — Medium — A repeating medical task can be duplicated (notification „בוצע“ has no guard)
**Status:** PROVEN.

- `MedActions.taskDone` (`notify/MedActionReceiver.kt:220-232`) reads the task, calls `repo.nextRepeat(task)`, which
  creates a **new UUID** every call (`MedicationRepository.kt:487-495`), then `repo.setDone(id, true, next)`. It never
  checks `task.doneAt != null`. `setDone` has no guard either (`:501-508`).
- Marking the task done **in the app** (`MedicationViewModel.setTaskDone`, `:220-227`) does not cancel the reminder
  notification. The only `taskTag` cancels are in the receiver (`MedActionReceiver.kt:185,194`).

**Repro:** A task „בדיקת דם“ repeats every 3 months and has a reminder. The reminder appears. He opens Kalil and taps
„בוצע“, which creates next #1. Later he taps „בוצע“ on the notification still in the shade, which creates next #2. A
fast double tap on the notification button has the same effect before the notification is replaced.

**Impact:** Two identical future tasks and two reminders. Undo removes only one of them.

**Fix:** In `taskDone` (and in `setDone(done = true)`), return early when `doneAt != null`. Cancel `taskTag(id)` in
`setTaskDone`. **Effort:** S.

---

## B-5 — Medium — The start-day button „שנה“ reads as "year"; a few more ambiguous Hebrew labels
**Status:** PROVEN (strings).

- `values-iw/strings.xml:1783` `med_form_change_day` = „שנה“. It sits next to „התחלה: 3.12.2026“ (`:1782`,
  `MedicationForm.kt:217-224`), and next to a date „שנה“ reads first as "year". → „שינוי תאריך“ / „בחר תאריך“.
- `:1796` `med_end` = „הסתיים“, and in English "Ended" (`values/strings.xml:1764`). This is a past-tense **status**
  word used as a button, and one tap ends the medication. → „סיום טיפול“ / „סמן כהסתיים“ ("Mark as ended").
- `:1825` `med_card_unmarked` = „%1$s מ%2$s עוד לא סומן“ with the day word „היום“ / „אתמול“ / „חמישי“ produces
  „<name> מהיום עוד לא סומן“. „מהיום“ normally means "from today on", and „מאתמול“ reads "since yesterday". A daily dose
  always produces the „מהיום“ form. → „המנה של <name> (<day>) עוד לא סומנה“ or „<name> · <day> · עוד לא סומן“.
- Low: `med_action_tomorrow` „מחר“ (`:1742`) is a notification button that means "remind me tomorrow" → „תזכיר מחר“.
  `med_task_repeat` „חוזר“ (`:1929`) with the answer „לא“ → „חזרה“. `med_extra_save` / `med_protein_chip_log` „רשום“ can
  be read as רָשׁוּם ("written"), but the whole app uses it as an action (`action_log`), so it is consistent and only
  noted here.

**Effort:** S.

---

## B-6 — Medium — The extra-dose dialog always logs "now"
**Status:** PROVEN. `ExtraDoseDialog` (`MedicationScreen.kt:221-260`) has no day or time choice, and `logExtra` passes
`clock.nowMillis()` (`MedicationViewModel.kt:199`). Today the edit sheet is the only way to correct it afterwards:
tap the history row and change the day or time (`MedicationScreen.kt:322-406`). That is two flows for one fact.
**Fix:** Add the same „היום · אתמול · שעה אחרת“ chips. This also fixes part of B-1. **Effort:** S.

---

## B-7 — Medium (needs an owner decision) — After a weekday change, the new day is asked right away even if a dose was taken days earlier
**Status:** PROVEN, and the behaviour is intended by test: `MedModelTest.kt:195-204` checks that a dose taken Tuesday,
moved to Thursday, is **due** on Thursday. The reminder posts as well. For weekly GLP-1-type injections, the leaflet
sets a minimum gap when the injection day changes. Kalil must not compute that gap (red line). It does, however,
actively prompt „הגיע הזמן לתרופה“ two days after the last dose.
**Suggestion:** When the weekday changes and a dose was answered in the last 7 days, ask one neutral question, „מאיזה
שבוע היום החדש מתחיל?“ ([השבוע] · [מהשבוע הבא]), and add the leaflet line. This is a new rule, so it needs an owner
decision. **Effort:** S–M.

---

## B-8 — Low — Undo gaps (most Undo paths are exact)
Checked: answer (snackbar and the Today „בטל“), extra dose, dose edit, symptom (the old row is restored with its
severity and note), medication save and edit (the whole row, including `doseChangesJson`), end, module on and off (the
off ranges are restored exactly, and `get()` filters tombstones, so undoing a first switch-on is really off), task done
with its next repeat (`MedicationRepository.kt:557-607`). All of these put the rows back exactly. Gaps:
- `setTaskDone` clears a pending „מחר“ snooze (`local.snoozeMedTask(id, null)`, `MedicationViewModel.kt:224`), and
  Undo does not restore it. The reminder time falls back to the original, which may already have passed, so that
  reminder is lost.
- The "care card shown" flag set by a symptom (`SideEffectWrites.kt:33-34`) is not undone. After Undo, the card does
  not open again for the next real symptom of that kind.
- Undoing „הסתיים“ after a new medication has taken the freed `notifSlot` (`MedicationRepository.kt:283`) leaves two
  live medications in one slot. They then share the notification id and the PendingIntent request code
  (`MedActionReceiver.kt:96, 106-112`, `FLAG_UPDATE_CURRENT`), so one medication's „נלקח“ button can answer the other
  one. A merge of two devices' medications can produce the same state. SUSPECTED (it needs a quick sequence or a
  merge). A test that saves → ends → saves a new one → undoes the end would confirm it.
**Effort:** S each.

---

## B-9 — Low — Smaller schedule and summary edges (PROVEN, rare)
- `endMedication` sets `endedDay = today` and `isDueDate` drops dates `>= endedDay` (`DoseSchedule.kt:74`). A dose
  taken today and then ended today counts as „מנה נוספת“ in the summary. → Use `endedDay = today + 1` for the due
  check, or `isAfter`.
- A dose answered early (the Due line appears at the day start) whose due time then falls inside an off range is
  dropped from dues and listed as EXTRA (`VisitSummary.kt:197-199`).
- `answeredOn` is taken from `updatedAt` (`MedCardViewModel.kt:132`). Editing a past dose's note makes its answered
  line show up again on Today that day.
- A SKIPPED answer cannot be changed after the day ends: the edit sheet changes time only for TAKEN rows
  (`MedicationScreen.kt:358`), and there is no delete. A mis-tap on „לא לקחתי“ stays in the doctor's summary.
- Task repeat: `plusMonths` from the previous due day drifts on month ends (31.1 → 28.2 → 28.3)
  (`MedTasks.kt:121`). A task marked done late creates the next one in the past, so its reminder never fires
  (`taskTimes` keeps only times `> now - DAY`, and the alarm needs `> now`).
- DST in Asia/Jerusalem: a time in the spring gap moves forward and a time in the autumn overlap takes the earlier
  offset (`atClock`, `ZonedDateTime.ofLocal`). Weekly is tested across DST (`MedModelTest.kt:74`) and the summary
  daily case is tested (`VisitSummaryTest.kt:162`). **Not tested:** a dose time inside the gap itself (02:30 on the
  March change day) and the overlap hour, and none with dayStart 04:00 combined with a time before it (see B-2).

---

## B-10 — Low / informational — The privacy promise vs Auto Backup and the folder backup
**Status:** PROVEN, and it matches the owner decision (NC-3 (a), FR-RX53, `spec.md:308-310`).
`AndroidManifest.xml:37-39` has `allowBackup="true"`. `res/xml/backup_rules.xml` and `data_extraction_rules.xml`
exclude only secrets, photos, the alarm ledger, `crash/` and `restore-pending/`. The Room DB, including the five med
tables, goes to the Google account's cloud backup and to device transfer. The FULL folder backup also carries them, and
it can live in a cloud-synced folder. CLAUDE.md's "Medication data never leaves the phone" therefore holds only for
**Kalil-initiated** channels: the GitHub repo, Claude, crash reports and widgets. No in-app string makes the stronger
promise. `med_delete_body` already says that earlier backups still contain the data.
**Suggestion:** Reword internal docs to "never sent by Kalil to the data repo, Claude or reports; travels with your own
backups". Optionally add one line to the intro. **Effort:** S.

---

## Verified as correct (no finding)
- **Red line (Q6):** All `med_*` and `sum_*` strings in both languages were read. None recommends, computes, compares
  or changes a dose. The only dose-related logic is `takenChoices` and `otherTime` (times of past events). The dose
  text is never parsed (`MedPlan` has no dose field, `MedPlans.kt:14`). The follow-up „לקחת את …?“ is a question, not
  advice.
- **The data repo:** the exporter builds the snapshot with `forScope(REPO)` (`sync/DataRepoExporter.kt:274-282`), which
  empties the five lists (`backup/BackupData.kt:73-81`). `BackupSerializer.export` also removes the five JSON keys
  before the checksum (`BackupSerializer.kt:128`). There are no other med reads in `sync/`, `claude/`, `coach/` or
  `widget/`. The protein chips log ordinary food entries.
- **Crash reports:** `CrashLog.report` redacts both the trace and the log with `MedNames.forCrash()` (memory, or a
  `noBackupFilesDir` file before the first Room read) (`diagnostics/CrashLog.kt:72-80`). Matching is whole-word and
  ignores case (`Redaction`). Tests F46_E3/R7 cover it.
- **Notifications:** every module post uses `VISIBILITY_PRIVATE` with a neutral public version „תזכורת מקליל“
  (`MedAlarmPlanner.kt:289-304`, `MedActionReceiver.kt:247-256`). The channel `lockscreenVisibility = PRIVATE` and has a
  neutral name. The receiver has `exported="false"` (`AndroidManifest.xml:113-115`), explicit-class intents and
  `FLAG_IMMUTABLE` (`MedActionReceiver.kt:89-94`). (Wearables mirror the full content, which is the OS default and is
  noted only.)
- **„נלקח“ from the notification is idempotent:** `repo.answer` uses the date id, runs inside a transaction and
  returns `AlreadyMarked`, which posts „כבר סומן ב-…“ (`MedicationRepository.kt:340-369`,
  `MedActionReceiver.kt:198-218`). The fire re-checks `unanswered()` before posting (`MedAlarmPlanner.kt:193-196`). The
  dose rings in quiet hours and the follow-up does not (`ringsInQuiet = !followUp`, `:236`), as FR-RX15/17 require.
  The follow-up is posted at most once per due.
- **The PDF (Q5):** the text is drawn per line with `StaticLayout`, with RTL text direction and the Rubik font. Lines
  never split. Questions are capped at 1000 characters and the name at 60 (`VisitSummaryScreen.kt:170-171`), so no
  single line can be taller than a page. Each share gets a fresh file in `cache/summary/` (not in Auto Backup). The
  folder is swept after 24 h at app start (`KalilApplication.kt:104`) and cleared when the module goes off or is
  deleted (`ModuleState.kt:84-87`). Site rotation follows FR-RX19 exactly (`SiteRotation.kt:14-19`).

## What works well
1. Deterministic one-row-per-due ids (`dose-<med>-<date>`) plus `AlreadyMarked`. A double tap, the card after the
   notification, or a merge can never become a double-logged dose (R52).
2. Two layers keep the module out of the data repo (`forScope` and JSON key removal), and a test exports a full module
   database and greps every repo file.
3. Crash masking works even before the first DB read (the noBackup names file), and delete-all scrubs the text in
   tombstones.
4. Off ranges are never back-filled as "not marked" (A-10), in Today, in the planner and in the summary alike.
5. Notification hygiene: private plus a public version, a neutral channel name, immutable non-exported intents, a
   re-check at fire, and per-task tags and data URIs (R3).

## Tests missing from core and app (Q3)
- A medication created after today's due, or after a dose taken earlier (B-1).
- A weekly dose before the day start, and a daily dose at 02:00 checked at 07:00 the next morning (B-2).
- A visit summary after a weekday, time, schedule or startDay edit with existing answers (B-3).
- Notification „בוצע“ on an already-done repeating task, and a double tap (B-4).
- A dose time inside the DST gap or overlap itself.
- End and answer on the same day; an early answer followed by module off before the due time.
- Undo of end after the freed slot is reused.
