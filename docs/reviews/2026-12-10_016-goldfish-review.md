# 016 medication area: STEP 0 Goldfish review (T720)

**Date:** 2026-12-10. **Reviewer:** fresh context (EGM Goldfish), no prior discussion seen.
**Scope:** `specs/016-medication-area/` (spec, plan, gaps, screen-map, ux-flows, copy, tasks, qa-flows, code-facts), `docs/medication-method.md`, D-78…D-85, D-119…D-127, and the 1.9.6 code those docs cite.

## Verdict
**Not ready to build as written. It is ready once the High findings below are added as Amendments.**
- Six findings can ship the wrong thing on medication safety or privacy:
  - the change bar shows the medication name on every tab;
  - Today and Water still show module content;
  - the hero rules overlap and leave night doses undefined;
  - a schedule change can ring a dose that was already taken;
  - reverting a medication from the journal skips the slot rule, so a reminder can be lost;
  - the red-flag card drops 1.8 safety items.
- The rest are wrong code assumptions, data touch points the builder would miss, copy that fails its own banned-word test, and QA gaps.

---

## Findings

### G0-01 — High — Privacy: the change bar and „שינויים“ show the medication, by name, on Today and every tab
- **Doc:** spec P19, FR-MA01, FR-MA14, FR-MA45, FR-MA122, SC-MA1; plan §4.1.
- **Problem:**
  - The change bar is activity-scoped and journal-driven: one bar sits above every tab, and switching tabs never hides it. With the module on, a MED group is the bar's subject everywhere.
  - Its sentence carries the medication name: `change_med_taken` = „נרשם: %1$s“, filled from `ChangeHint(namesOf = medNames(...))`.
  - So after a mark in the area, or a mark from the notification, Today shows „נרשם: מונג׳רו · בטל“. Today's „שינויים“ also lists MED groups.
  - FR-MA122 says "Journal labels for MED stay masked (`ChangeWriter.kt:328`)". That line does not mask anything. The journal stores the name.
  - SC-MA1 tests only "a dose DUE", so it would not catch this.
- **Evidence:**
  - `ui/changes/ChangeBarViewModel.kt:15-17` ("one bar above every tab"), :63 `ChangeGroups.bar(metas, day, medOn)`;
  - `core/journal/ChangeGroups.kt:61-63` (MED is shown whenever `medOn`);
  - `ui/changes/ChangeSentence.kt:136`;
  - `med/MedicationRepository.kt:199-200` (`medNames` = the real name);
  - `ChangeWriter.kt:327-329`.
- **Fix (Amendment):**
  > A-x (FR-MA01, FR-MA14, FR-MA122): MED change groups show in the change bar only while `MedDest`, `MedToolsDest` or one of their sheets is on screen. Everywhere else, `ChangeGroups.bar`/`barCount` skip `Area.MED` as if the module were off. The „שינויים“ sheet opened from any other place excludes MED; only the area's 🕒 lists them. The MED sentence never contains a name outside the area. SC-MA1 adds a case: mark from the area, go back to Today, and Today's tree has no change bar and no medication text. Delete the "stay masked (`ChangeWriter.kt:328`)" sentence from FR-MA122. Names in the journal are device-only, and `deleteAll` purges them (`deleteMedGroups`).

### G0-02 — High — Today and Water still show module content that the plan never removes
- **Doc:** FR-MA01, FR-MA89, SC-MA1, SC-MA2; plan §4.4; screen-map rows 4 and 16.
- **Problem:**
  - **Fluids line.** `ModuleEntry.FLUIDS_LINE` puts `med_fluids_line` in Today's water sheet and in the Water area's drinks card, through `LocalFluidsLine` and a `MedCardViewModel`. It is not in §4.4 and has no screen-map row. Row 16 says "same place", but the 1.9.6 place is the water sheet.
  - **First-meal hint.** The hero's „חלבון X גרם — כדאי להתחיל בחלבון“ (`med_protein_first`, `h.firstMeal`) is removed with `LocalMedHero`, but it gets no new home and no screen-map row. SC-MA2 says nothing is lost.
  - **What's new.** The dialog still adds `whats_new_items_med` over Today for module users.
- **Evidence:**
  - `ui/today/TodayScreen.kt:466-470`;
  - `ui/areas/AreaScreens.kt:185-199`;
  - `ui/today/WaterCard.kt:116, 133, 207`;
  - `ui/today/TodayHero.kt:131-139`;
  - `ui/settings/WhatsNew.kt:116-120`.
- **Fix (Amendment):**
  > A-x (FR-MA01, FR-MA85): The fluids line leaves Today's water sheet and the Water area. It shows only in the feel sheet (FR-MA85). Remove `LocalFluidsLine` and the `MedCardViewModel` use from `AreaScreens.WaterRoute` and `TodayScreen`. The first-meal protein hint moves into the feel sheet's „קשה לי היום“ help as the line above the protein-gap chips (same rule: nothing logged yet today, targets shown). Add screen-map rows 38 (fluids line, Today/Water → feel sheet) and 39 (first-meal hint, Today hero → feel sheet). The What's new medication line stays: it is the app's own changelog, shown only with the module on. Log it as a named exception to P19. SC-MA1 adds the water sheet and the Water area with a vomiting symptom logged today.

### G0-03 — High — Hero state machine: TAKEN hides EARLY, "next open due" is ambiguous, and some hero states are missing
- **Doc:** FR-MA20, FR-MA34, FR-MA35, FR-MA40; plan §3.1; ux-flows §3; F91 E1.
- **Problem:**
  1. **TAKEN beats EARLY.** TAKEN (#4) is "n TAKEN, takenAt in today's logical day" and outranks EARLY (#5). An early mark made on Tuesday, or on Wednesday evening via EVE „כבר לקחתי“, shows TAKEN „נלקח היום“ for the rest of that day, not EARLY. Plan §3.1, ux-flows §3 and F91 E1 all expect "EARLY until the end of Thursday", so the tests will contradict the table.
  2. **"Open" includes old doses.** `open(n)` = "no row and not in an off range". An unmarked dose from three weeks ago stays open forever (FR-MA22 writes nothing). So "n = the next open due" (BETWEEN) and "otherwise the next open due" (FR-MA40) can resolve to that old dose, and an early mark could answer it.
  3. **Missing heroes.** Nothing defines the hero when the only medications are as-needed (`NONE`, which has no state), or when every medication is ended. `HeroKind.NONE` exists in the plan but is not in the spec.
  4. **The ring counts from the mark, not the schedule.** k = "days since the last TAKEN mark + 1", but EVE shows a fixed „יום 7 מתוך 7“. After a Saturday late mark, the ring reads 5 on Wednesday and then jumps to 7. After an early Tuesday mark, it sits at 7 for three days. A ring tied to the last injection, not the schedule, also suggests "the next one is 7 days after the late one", which reads as timing advice (D-80).
- **Fix (Amendment):**
  > A-x (FR-MA20): The order is LATE > DUE > EVE > EARLY > TAKEN > SKIPPED > BETWEEN. EARLY(n) = n TAKEN, takenAt < start of dueDay(n), now < end of dueDay(n). TAKEN(n) = n TAKEN, takenAt ≥ start of dueDay(n) and takenAt in today's logical day. A due "can ask" when it is open, not in an off range, and now < eveAt(next(it)). Older open dues are UNMARKED (History only) and are never a hero or mark target. BETWEEN n and the FR-MA40 early target = the first due with due(n) > now that is open. k = the days since the previous scheduled due's date + 1, clamped to 1…7 (schedule-based). It is not shown before the first scheduled due on or after `startDay`. With only NONE medications, the hero is the as-needed row in hero size („רשום מנה“ + the last time). With every medication ended, FR-MA35 applies with the line „הטיפולים הסתיימו“ and „הוסף תרופה“. `MedWeek` tests add: an early mark at Wed 21:00 → EARLY through Thursday; a three-week-old unmarked due is never the target.

### G0-04 — High — Night doses and `dayStartHour` are undefined for weekly plans, and the DUE kicker can say the wrong day
- **Doc:** FR-MA20 terms (dueDay, eveAt); plan §3.1 ("T584 cases reused"); F91 G1, E3.
- **Problem:**
  - Weekly dues use the calendar date (`calendarAt`; 010 FR-L40: Thursday 01:30 = the night between Wednesday and Thursday). The spec defines dueDay(n) as the **logical** day, and with the default `dayStartHour = 4` a 01:30 Thursday due falls on logical Wednesday. Then:
    - eveAt = "the day before dueDay" lands on **Tuesday** 20:00;
    - DUE runs from Wednesday 04:00 with the kicker „היום, יום חמישי“ (on Wednesday);
    - the evening notice says „מחר … 01:30“ more than a day early.
  - If dueDay means the calendar date instead, eveAt (Wednesday 20:00) falls after the start of the logical dueDay (Wednesday 04:00), and the EVE interval is negative.
  - F91 G1 says "Thu 00:00 (day start) DUE", but the default day start is 04:00.
- **Evidence:**
  - `core/med/DoseSchedule.kt:59-63, 89-99` (weekly = calendar date);
  - `core/logicalday/LogicalDay.kt:16` (`DEFAULT_DAY_START_HOUR = 4`).
- **Fix (Amendment):**
  > A-x (FR-MA20 terms): dueDate(n) = the due's calendar date (`DueDose.date`). eveAt(n) = dueDate(n) − 1 day at eveMin, in the zone (DST-safe like `calendarAt`); if that is ≥ due(n) − 60 min, eveAt = due(n) − 60 min. DUE(n) starts at min(start of the logical day containing due(n), due(n) − 60 min), but never before eveAt(n). The DUE/EVE kicker names the weekday of dueDate. When due(n) is before 04:00 local, „היום“/„מחר“ become „הלילה“ („הלילה, 01:30“). F91 G1 states `dayStartHour = 4` and DUE from Thu 04:00. Add F91 E5: weekly Thursday 01:30 with dayStartHour 4 → EVE Wed 20:00–00:30, DUE from 00:30, with the expected kicker.

### G0-05 — High — A schedule change after this week's mark creates a second open due the same week, which then rings
- **Doc:** FR-MA40, FR-MA58, FR-MA106; D-122; plan §2.3.
- **Problem:**
  - Early marks can now answer a due up to 6 days ahead, and the id is `dose-<med>-<dueDate>`.
  - If he marks early on Tuesday for Thursday and then moves the weekday to Wednesday, the Thursday row answers a due that no longer exists. Wednesday's due is open: the area shows DUE with the one-tap „סימנתי שלקחתי“, and the DOSE notification rings for a dose he already took. That is a second-dose prompt.
  - 1.9.6 only kept *today's* answered due under the old plan (`keepToday`). Its 12-hour window made this rare. 016 makes it common.
- **Evidence:** `med/MedicationRepository.kt:322-336` (`ScheduleTimeline.append(…, keepToday = …)`).
- **Fix (Amendment):**
  > A-x (FR-MA58, FR-MA106): A weekday, time or schedule change starts the new plan from the first due strictly after the latest answered due (TAKEN or SKIPPED) and after now. Any new-plan due on or before the latest answered due's date + 6 days is not created. The form shows the line „המנה של השבוע כבר סומנה. היום החדש מתחיל מ{day} {date}.“ before saving. Tests: an early mark on Tuesday, then the weekday → Wednesday: no DUE and no DOSE this week, and the first new due is next Wednesday. The same applies to an answered due today (the existing F55 E1).

### G0-06 — High — Journaling `medication` lets a „שינויים“ revert bypass the slot and 5-active rules, and revert old schedules
- **Doc:** FR-MA97, FR-MA122; plan §2.3; tasks T723.
- **Problem:**
  - Today the slot check after an undo (A-20) lives in `MedicationRepository.undo` → `reactivatedSlots`. A generic journal revert of `endMedication`, which becomes possible once `medication` is journaled, writes the old row back as-is.
  - Two active medications can then share `notifSlot`. Their DOSE notifications use the same id and replace each other, so a reminder is lost. A sixth active medication is also possible.
  - A revert of a three-week-old weekday edit puts back the old `doseChangesJson` and schedule after doses were marked under the new one. The marks become orphan ids and the dues reopen.
- **Evidence:** `med/MedicationRepository.kt:697-718` (A-20 only in the repository path); `core/journal/JournalTables.kt:49` (no medication yet).
- **Fix (Amendment):**
  > A-x (FR-MA122): The journal revert of a `medication` row goes through `MedicationRepository.reactivatedSlots` (the same A-20 rules: lowest free slot; with 5 active it is refused with „כבר יש 5 תרופות פעילות“). A revert of a change to `schedule`, `weekday` or `timeMin` is refused, with the change bar's "changed since" sentence, once any dose row of that medication was written after the change. Tests: a revert of „סיום“ with the slot taken → a new slot; with 5 active → refused; a weekday revert after a mark → refused.

### G0-07 — High — The red-flag card drops 1.8 safety content
- **Doc:** FR-MA88, copy §H, spec §6 (low-blood-sugar out of scope), SC-MA2.
- **Problem:** Compared with 1.8's „מתי לפנות לעזרה“, copy §H drops:
  - „סימנים של סוכר נמוך, אם אתה לוקח גם תרופה לסוכרת“;
  - the catch-all „כל תסמין שמדאיג אותך“;
  - the „מיד“ / „בהקדם“ urgency tiers;
  - fast heartbeat in the allergy line;
  - the footer „המידע מבוסס על עלוני התרופות. הוא לא אבחנה…“ and the sources line.
  
  Spec §6 calls low-sugar content "a later decision", but 1.8 already shows it, worded conditionally. Removing safety text is a regression that no owner answer records.
- **Evidence:** `res/values-iw/strings.xml:2005-2018` (`med_help_*`).
- **Fix (Amendment):**
  > A-x (FR-MA88, copy §H): The card keeps every 1.8 item and its two tiers („מיד — חירום“, „בהקדם — לרופא“), including the conditional low-sugar line, „כל תסמין שמדאיג אותך“, the footer and the sources. Copy §H's new wording may replace the text of an item, never remove one. Reuse the `med_help_*` keys. Remove "Low-blood-sugar content" from spec §6, because the conditional 1.8 line stays. Add a test that every 1.8 `med_help_*` key is still reachable from ⋮ „מתי לפנות לעזרה“.

### G0-08 — Medium — Journal plumbing the plan does not name: the triggers, `deleteMedGroups` and the bar sentence
- **Doc:** plan §1 ("`JournalTables.MED` += MEDICATION, MED_HUNGER"), §2.3; FR-MA45, FR-MA47; copy `medx_bar_*`.
- **Problem:**
  - The recorder installs TEMP triggers on `JournalTables.ALL`, not `MED`. Adding only to `MED` means nothing is recorded.
  - `deleteMedGroups` hardcodes `('med_dose','med_side_effect','med_task')`.
  - `MedPart` and `SummaryOf.medPart` know only DOSE, SIDE_EFFECT and TASK.
  - The bar text is built by `ChangeSentence` from the `ChangeSummary`. „נרשם 10:03 · ירך ימין“, „נוספו 4 מנות · עכשיו 5“ and „נשמר: רעב 4“ need new summary fields or `MedPart` values. They cannot be shown as plain `medx_bar_*` strings.
  - `MedUndo.Rows` has no hunger map, yet plan T723 says "Undo tests (`MedUndo.Rows` exact)".
- **Evidence:**
  - `data/journal/JournalRecorder.kt:16, 33, 84, 94`;
  - `data/dao/ChangeJournalDao.kt:67-72`;
  - `core/journal/SummaryOf.kt:55-70`;
  - `ui/changes/ChangeSentence.kt:112-127`.
- **Fix (Amendment):**
  > A-x (plan §1, §2.3): Add `MEDICATION` and `MED_HUNGER` to `JournalTables.ALL` and to `MED`. Extend `deleteMedGroups` to all five tables. Add `MedPart.MEDICATION`, `HUNGER` and `SUPPLY`, plus summary fields `takenAt` and `site` for DOSE, so `ChangeSentence` renders copy §C/§F/§H's bar lines. The area's one undo path is the journal revert (the change bar, 🕒). `MedUndo.Rows` stays only for the notification fallback of pre-1.9 answers. T723's undo tests assert the journal revert.

### G0-09 — Medium — Data touch points for `med_hunger` and the new columns are incomplete, including the delete-all scrub
- **Doc:** FR-MA120, FR-MA121, FR-MA123; plan §2.1–2.3; tasks T721–T723.
- **Problem:** The plan names `MODULE_KEYS`, the converter and the `carriesModule` rule only. Also needed:
  - **`MedTables.ALL`**: the privacy and scope list, which also feeds `BackupScheduler.TABLES`. Without it, a hunger save never triggers a backup.
  - **`BackupData.forScope(REPO)`**: an explicit field-by-field copy. Without it, a hunger write moves `maxStamp` and makes a repo snapshot due, so the repo's commit timing leaks module activity.
  - **`liveModuleRows`, `records()`, `sorted()`, `readAll()`.**
  - **The restore `tables` list**, with `module = true`.
  - **`BACKUP_SCHEMA`.** It is still 5. Its rule says it moves when a backup-visible column changes, and schema 7 adds backup-visible columns.
  - **`deleteAll`.** It scrubs names and texts but would leave `doseMg`, `ingredient`, `supply*` and every `med_hunger` value in tombstones that later backups carry.
- **Evidence:**
  - `data/entity/MedEntities.kt:23-26`;
  - `work/BackupScheduler.kt:105`;
  - `backup/BackupData.kt:73-81, 84-89, 156`;
  - `backup/BackupSerializer.kt:420-432`;
  - `med/MedicationRepository.kt:656-694`;
  - `sync/DataRepoExporter.kt:281-283`.
- **Fix (Amendment):**
  > A-x (T721–T723): `med_hunger` joins `MedTables.ALL`, `BackupData.forScope(REPO)` (`medHunger = emptyList()`), `liveModuleRows`, `records()`, `sorted()`, `readAll()` and the restore `tables` list (`module = true`). `BACKUP_SCHEMA` becomes 7. `deleteAll` tombstones `med_hunger` rows with `value = 0` and nulls `doseMg`, `ingredient`, `supplyPerPack`, `supplyCount`, `supplySetAt` and `med_dose.doseMg`. `F46PrivacyTest` asserts each of these. The REPO maxStamp test: a hunger save makes no repo snapshot due.

### G0-10 — Medium — The 22:00 follow-up cap does not cover follow-ups after midnight
- **Doc:** FR-MA56, plan §5.1 ("the instant < 22:00 local"), D-123.
- **Problem:** A follow-up at 01:00 (due 23:00) or 02:30 (a night due at 00:30) has a local time below 22:00, so the cap allows it. Only quiet hours would stop it, and quiet hours are user-set.
- **Fix (Amendment):**
  > A-x (FR-MA56): No follow-up when its local time is ≥ 22:00 or < the quiet-hours end (07:00 when quiet hours are off). Plan §5.6 adds: due 23:00 → no FOLLOW; due 00:30 → no FOLLOW, with quiet hours on and off.

### G0-11 — Medium — The reminder rework uses the wrong mechanism: the snooze ledger, the evening alarm channel and posted notifications
- **Doc:** plan §1, §5.1, §5.5; R89; FR-MA57.
- **Problem:**
  - **The 1.9.6 „אחר כך“ is a ledger snooze**, `coordinator.snooze(MED_DOSE, "<med>:<n>")`. It survives reboots, is caught up when missed (`missedSnooze`), and is read back in `inputs()` and `fireDose(snoozeExtra)`. Cancelling notification ids (§5.5) does not remove it.
  - **The evening notice needs its own alarm channel.** `MedAlarmPlanner` arms one alarm per `AlarmChannel` (the earliest of each). §1 adds only `NotificationKind.MEDICATION_EVE`, with no `AlarmChannel.MED_EVE` (ttl) and no `channels` entry.
  - **Nothing names who cancels a notification already on screen** when he marks in the area (FR-MA57). The DB observer only re-arms alarms.
  - **A stale 1.9.6 task notification** carries `SettingsLinks(MEDICATION) + EXTRA_MED_SUMMARY`. After routing to `MedDest` it must still open Tools › summary.
- **Evidence:**
  - `notify/MedActionReceiver.kt:179-184`;
  - `notify/MedAlarmPlanner.kt:66, 87-92, 154-165`;
  - `core/notify/AlarmPlan.kt:56-62, 222`;
  - `med/ModuleState.kt:53-62`;
  - `MainActivity.kt:95-104`.
- **Fix (Amendment):**
  > A-x (plan §5): Add `AlarmChannel.MED_EVE(NotificationKind.MEDICATION_EVE, ttl 120)` to `MedAlarmPlanner.channels`. MEDICATION_EVE is not in `RESTING_DROPS`, `TRAVEL_DROPS` or the intensity scaling, as D-82. Upgrade and restore (§5.5): clear every `AlarmChannel.MED_DOSE` snooze from the alarm ledger. `inputs()` stops passing a MED_DOSE snooze. `fireDose` ignores `snoozeExtra`. Then cancel the notification ids and re-plan. `ModuleState`'s dose observer also cancels any posted DOSE, FOLLOW or EVE notification whose due now has a row (FR-MA57), whatever wrote it. `ACTION_OPEN_SETTINGS` with `MEDICATION` + a trusted `EXTRA_MED_SUMMARY` → `openArea(TOOLS_SUMMARY)`. F92 R1 seeds the ledger snooze, not an id.

### G0-12 — Medium — `openArea(target)` PendingIntents will overwrite each other's target
- **Doc:** plan §5.4.
- **Problem:** 1.9.6 uses one request code (`REQUEST_OPEN` 8300) with `FLAG_UPDATE_CURRENT`, and PendingIntent identity ignores extras. If a dose notification (target none) and a task notification (target `TOOLS_TASKS`) share 8300, posting the second rewrites the first's extra: a dose tap opens Tools › tasks, or a task tap opens the area.
- **Evidence:** `notify/MedAlarmPlanner.kt:309-316, 360-361`.
- **Fix (Amendment):**
  > A-x (plan §5.4): One request code per target: 8300 area, 8301 Tools › summary, 8302 Tools › tasks. Alternatively, put the target in the intent's data URI. `NotificationIdsTest` asserts that the three are distinct and that posting a task notification leaves the dose notification's target unchanged.

### G0-13 — Medium — The level readout can exceed one dose and sits next to the dose text: likely to be read as "too much"
- **Doc:** FR-MA72, FR-MA74, copy §G; `docs/medication-method.md` §2, §4.
- **Problem:** A(t) is an amount (mg) and doses accumulate.
  - With the FR-MA71 constants, weekly tirzepatide 2.5 mg gives a single-dose peak of ≈ 1.7 mg and a steady-state peak of ≈ 2.7 mg (accumulation ≈ 1/(1−e^(−ke·168)) ≈ 1.6).
  - Semaglutide accumulates about 2×.
  - So near the peak the readout says „רמה משוערת עכשיו 2.7 מ״ג“ under a header subtitle saying „2.5 מ״ג“. For semaglutide the gap is larger. Nothing explains this, and an alarmed user may skip a dose. That is the opposite of FR-MA73's intent.
- **Fix (Amendment):**
  > A-x (FR-MA74, method §2): The How sheet adds „למה המספר יכול להיות גדול מהמנה: כל זריקה עוד לא התפרקה כשמגיעה הבאה, אז הכמויות מצטברות. זה צפוי, ולא אומר כלום על מינון.“ (en: "Why it can be above your dose: each injection hasn't cleared when the next arrives, so amounts add up. That's expected and says nothing about dosing."). `medication-method.md` §2 documents the accumulation factor. `DoseLevel` golden tests include 8 weekly doses (steady state). The readout never sits in the same row as the dose text.

### G0-14 — Medium — The banned-word list fails on the copy itself and on kept strings
- **Doc:** plan §7, copy §L, copy rules, FR-MA114.
- **Problem:**
  - **en "missed"** appears in `medx_instr_none`, `medx_instructions` and the HowSheet „מה זה לא אומר“.
  - **he „שכחת“** appears in the HowSheet („ומה לעשות אם שכחת“), against copy's own rule and FR-MA114.
  - **he „חובה“** appears in kept `med_*` strings „(לא חובה)“: `med_form_instructions`, `med_form_leaflet`, `med_dose_edit_note`, `med_task_title_hint`, and `sum_*` hints. The test scope "every `medx_*` and kept `med_*`" will fail on them.
  - **The en emergency line** says "emergency 101", while the note under §H says en shows no number. `medx_help_dial` "Dial 101" contradicts it too.
- **Evidence:** `res/values-iw/strings.xml:1886, 1887, 1914, 2037`.
- **Fix (Amendment):**
  > A-x (copy): en: "after a missed dose" → "if a dose was not taken" in all three places. he HowSheet: „ומה לעשות אם מנה לא נלקחה“. The banned he word „חובה“ is matched as a whole word not preceded by „לא “. Alternatively, the kept „(לא חובה)“ strings become „(אפשר לדלג)“. The en red-flag line ends "get help right away · call your local emergency number". The dial chip shows only in the he locale.

### G0-15 — Medium — Copy and rules assume weekly = injection and daily = pill; a daily injection (Saxenda is in the suggestions) is wrong everywhere
- **Doc:** FR-MA31, FR-MA33, FR-MA52, FR-MA92; copy §B, §C, §D, §E, §F, §I.
- **Problem:**
  - **A daily injection** gets „הגיע הזמן לכדור“ and „סימון הכדור“. FR-MA31's row sheet is "time only, no site", which contradicts FR-MA33 (sites for every INJECTION).
  - **A weekly non-injection** hero says „הזריקה הבאה“.
  - **The OTHER form** has no supply words.
  - **LearnPick** picks the site card („מחליפים מקום כל שבוע“) on every DUE or EVE, including a daily pill every day.
  - **The GLP-1 study cards** (nausea, "no nausea") and „מה עוזר“ show for any medication, including orlistat from `MedNameSuggestions`.
- **Evidence:** `core/med/MedNameSuggestions.kt:10-28` (Saxenda, Liraglutide, Orlistat).
- **Fix (Amendment):**
  > A-x: Text is chosen by form, never by schedule. INJECTION: „הזריקה“, „סימון הזריקה“, the site grid, „עט“. PILL: „הכדור“, „כדורים“, „חבילה“. OTHER: „המנה“, „מנות“, no site. Add `medx_*_dose` variants for OTHER, and „הגיע הזמן לזריקה“ for a daily injection. FR-MA31: the row sheet has the site grid when the form is INJECTION. FR-MA92: the site card only for INJECTION. Cards 3 and 4 and „זה בדרך כלל עובר“ only when the ingredient is tirzepatide or semaglutide; otherwise the sheet skips them.

### G0-16 — Medium — "Reuse" claims that do not match the code
- **Doc:** plan §1, §3.1, §2.3, §6.1; spec FR-MA10, FR-MA20, FR-MA41, FR-MA77.
- **Problem:**
  - **`DoseMark`** has no `takenAt`, `doseMg` or `site`. `MedWeek` (EARLY, TAKEN, k), `DoseLevel.eligible` and `DosePeriods` need them.
  - **`DoseWrite.AlreadyAnswered`** does not exist. The type is `AlreadyMarked(row)`.
  - **`DoseSchedule.calendarAt`** and **`FirstDose.WEEK_BACK_DAYS`** are `private`.
  - **`AreaHeader`** has no ⋮ slot (FR-MA10, FR-MA12).
  - **`KalilChart`** takes a `ChartRange` enum (WEEK/MONTH/QUARTER/YEAR) and draws its own weight readout. FR-MA77's "from `startDay` or 28 days" range and FR-MA78's „מאז שהתחלת“ readout have no parameter.
  - **`Ingredient`** is declared both in `MedEnums.kt` (§1) and in the `DoseLevel` sketch (§3.2).
- **Evidence:**
  - `core/med/DoseSchedule.kt:31-36, 101`;
  - `med/MedicationRepository.kt:151-155`;
  - `core/med/FirstDose.kt:13`;
  - `ui/areas/AreaScreens.kt:131-161`;
  - `ui/components/KalilChart.kt:187-212`;
  - `core/chart/ChartSeries.kt:18`.
- **Fix (Amendment):**
  > A-x (plan): `DoseMark` gains `takenAt: Long?`, `doseMg: Double?` and `site`, with defaults so the 1.8 callers compile. `answerDue` returns `DoseWrite.AlreadyMarked`. Make `calendarAt` and `WEEK_BACK_DAYS` `internal` (`:core`) or public. `AreaHeader` gains `menu: (@Composable () -> Unit)?`. `KalilChart` gains `customFrom: LocalDate?` (null = the range chips) and `readout: (@Composable () -> Unit)?` (null = the topic readout). The 015 goldens stay byte-identical. `Ingredient` lives only in `MedEnums.kt`.

### G0-17 — Medium — Late answers take today's dose amount, and the picker allows a time before the previous dose
- **Doc:** FR-MA41, FR-MA95, FR-MA106; plan §2.3.
- **Problem:**
  - `answer` snapshots the medication's **current** `doseText` (and, in 016, `doseMg`). Answering a „לא סומן“ week from before a 2.5 → 5 mg change, from History or LATE, records 5 mg. That corrupts the dose periods and the level curve.
  - The picker's floor, "6 days before the target due", allows an early mark's `takenAt` before the previous dose's own `takenAt`.
- **Evidence:** `med/MedicationRepository.kt:418-432` (`doseText = med?.doseText`).
- **Fix (Amendment):**
  > A-x (FR-MA106, FR-MA41): A mark snapshots the `DoseChanges` entry in effect on the due's date (`fromDay ≤ dueDate`), not the current values. FR-MA106's "from the next mark" means marks for dues on or after the change day. The picker's earliest time is the later of (target due − 6 days) and (the previous due's `takenAt`, or its due when unanswered) + 1 min.

### G0-18 — Medium — QA holes and cases that will not pass as written
- **Doc:** qa-flows, plan §5.6, §8, §9; tasks T736; SC-MA3, SC-MA5, SC-MA8.
- **Problem:**
  1. **The re-run list.** "F46–F53 re-run" misses **F54** (night doses), **F55** (a schedule change keeps history) and **F56** (notifications denied). These are the 010 medication flows that G0-04 and G0-05 touch.
  2. **The DST date.** Plan §3.1 says "29.3"; Israel's 2026 spring change is 27.3 (25.10 is right).
  3. **SC-MA5** names a time-zone change, but no case covers it.
  4. **SC-MA3** says "another site **and** time ≤ 3", while ux-flows counts 3 for the site alone. Open + time chip + site + „סיום“ = 4.
  5. **Notification goldens** (plan §8) cannot be Roborazzi screenshots. They are content assertions on the posted `Notification`.
  6. **F95 B1** ("close without „שמור“ → nothing written") is false: symptom chips save on the severity tap (1.8 `SideEffectChips` → `onLog`).
  7. **Test names.** `F91NotificationActionsTest` covers F92 cases. `qa_coverage.py` matches `F92_G2` in names, so this is a naming trap.
  8. **The Macrobenchmark** (T720 baseline, T736 `MedAreaOpen`) needs a device. 015 F90 E1 already ended as "the phone".
- **Fix (Amendment):**
  > A-x (qa): Re-run F46–F56. Add F91 E5 (the G0-04 night dose), F91 E6 (the G0-05 schedule change after an early mark) and F92 E5 (a zone change Israel → London between EVE and DOSE: one DOSE at 10:00 London time and no double post). Plan §3.1 uses `ZoneRules` transitions, not literal dates. SC-MA3: "another site: 3; another time and site: 4". Plan §8 notifications = Robolectric content assertions. F95 B1 is limited to hunger. The notification tests are named `F92ActionsTest` and `F92TapTest`. The Macrobenchmark cases are [D] on the owner's phone.

### G0-19 — Medium — Berry is almost indistinguishable from Movement in containers
- **Doc:** FR-MA110, D-124, D-108; design-system §T.
- **Problem:**
  - Light containers: berry `#F7DCE8` vs Movement `#FBDDE1`, a contrast of 1.01:1.
  - Dark containers: `#3A1A2D` vs `#3E1A20`.
  - Accents: `#A23670` vs `#D9475A`, 1.52:1.
  
  On More, the two tiles sit side by side and read as the same area (P17 "one colour per area").
  - The spec says "T721 measures every pair". T721 is the schema task. Design-system §T says T730.
- **Evidence:** `ui/theme/KalilAreaColors.kt:66-80`.
- **Fix (Amendment):**
  > A-x (FR-MA110): T730, not T721, measures contrast and also the distance to the other five areas. Container hue ≥ 20° from Movement's, or a visible difference, checked on the More tile row in light and dark. If the check fails, the berry container moves toward violet (e.g. `#F1DDF0` / dark `#33193A`) and is logged in design-system §T. The accent stays `#A23670`.

### G0-20 — Low — The unlocked notification with the medication name reaches a paired watch
- **Doc:** FR-MA06, FR-MA52; D-79, D-123.
- **Problem:** `VISIBILITY_PRIVATE` covers the lock screen only. Bridged notifications show their full content on a watch, and the owner has one (012). Round 6 asked about the lock screen only.
- **Fix:**
  > A-x: Module notifications use `setLocalOnly(true)`, so a watch gets none. Log it as "assumed, to confirm" (#7 in spec §8): the alternative is to bridge only the public version.

### G0-21 — Low — Smaller contradictions and missing copy keys
- **References and thresholds:**
  - FR-MA02 cites "FR-MA22" for tile states; it should be FR-MA20 and FR-MA30.
  - Copy §A has no tile line for EVE, EARLY or BETWEEN, and „לא נלקח השבוע“ is wrong for a daily medication. Add `medx_tile_eve` „מחר · {time}“ and `medx_tile_daily_skipped` „היום לא נלקח“; EARLY and TAKEN use „נלקח ✓“.
  - FR-MA53 says the notification updates "in place", but plan §5.2 and 1.9.6 use a separate `ANSWER_BASE` id. Choose one: cancel DOSE and post ANSWER (as built). The spec text becomes "replaced by".
  - FR-MA90 says "under the hero", but FR-MA11 puts the low-intake line in position 5. Position 5 wins.
  - Plan §4.2 stacks the ring at ≥ 150 % font; FR-MA112 says 200 %. Use 150 %.
- **Hunger line:** FR-MA83's "first 7 answered days had ≥ 3" is trivially true. The label „בשבוע הראשון“ does not match "first 7 answers", and D-126 says "first answered week". Use: "the first Sun–Sat week with ≥ 3 answers", and the line shows from the second such week.
- **Missing copy keys:**
  - the ⋮ items („ערוך את {name}“, „מנה נוספת“, „כבה את הליווי“, „מחק את כל נתוני התרופות“, or the existing keys named);
  - the level TalkBack summary (plan §6.2);
  - the backfill „כן“ / „לא“;
  - Tools › Reminders field labels;
  - the hint row's dismiss;
  - the History schedule-change line „מ-{date}: {day} {time}“ (G-20, which also has no FR).
- **Other:**
  - `KalilMotion.staggerDelay` caps at 6 items, so the ring's 7th segment shares a delay. Pass index 0–6 with a local 40 ms step.
  - The gaps doc says "main @ 1b2624e" and code-facts says "HEAD 61a527f". Same code; name one.
  - Tools › Reminders edits the time, and so does the form. Under P11 the time lives in the form only; Reminders shows it with „שנה“ → the form.

### G0-22 — Low — Task size and order
- **Problem:**
  - T730 (colour, tile, hero, ring, rows, pill, bar, morph, goldens) and T734 (8 Tools screens, the 3-step form, the removals) are each several days of work. That makes "one task = one commit" unreviewable.
  - T729 says "Settings keeps only the switch" before T734 rebuilds the form and the summary access. In between, adding a medication or opening the summary has no path on the branch.
  - No task covers the `ChangeSentence`/`MedPart` work (G0-08) or the What's new 1.9.7 lines.
- **Fix:**
  > Split T730 into T730a (`AreaRoles.med` + tile), T730b (`MedHero` + `WeekRing` + rows + pill) and T730c (morph + bar sentences: G0-08). Split T734 into T734a (Tools + History/Sites/Symptoms/Hunger), T734b (Tasks/Summary/My medications/Reminders) and T734c (the form), with T734d last (removals). Move "Settings keeps only the switch" from T729 to T734d.

---

## Code references verified
All checked against the working tree (1.9.6 code; `61a527f` and `1b2624e` do not differ in these files).

| Reference (doc) | Matched? |
|---|---|
| `MedEntities.kt` `MedTables.ALL` :25, `MedicationEntity` :58-80, `MedDoseEntity` :87-102 (code-facts A) | Yes |
| `KalilDatabase.VERSION = 6` :132; `MIGRATION_5_6` :133; `ALL_MIGRATIONS` :153 (plan §2.1) | Yes |
| `MigrationTest` `FROZEN_V3…V6_SHA256` :620-629 | Yes |
| `MedicationRepository` limits :814-817; `take()` cuts :359, :366, :539; `logExtra` :474; `saveMedication` :297; `endMedication` :374 | Yes (`answer` at :387; `deleteAll` :656 also matches) |
| `MedicationForm.kt:111`, `MedTasksSection.kt:208`, `SideEffects.kt:126` silent cuts (G-11) | Yes |
| `SideEffects.kt:160` `SymptomDots` (G-8) | Yes |
| `MedicationScreen.kt` :99, :141 `DoseHistory`, :143 `WALKING_IN_MODULE`, :524 `HISTORY` | Yes |
| `DoseSchedule` constants :66-70, `state` :147, `unmarkedUntil` :198 | Yes |
| `MedCard.takenChoices` :97 (G-3) | Yes |
| `MedEnums` `DoseChanges` :67, `DoseIds` :109 | Yes |
| `MedCare` `ProteinGap` :43, `LowIntake` :79, `SideEffects` :135 | Yes |
| `MedAlarmPlanner` `openToday` :309-316, `openSummary` :318-330, constants :348-362, `postDose` :234 | Yes |
| `MedActionReceiver` actions :68-74, LATER snooze :179-184 | Yes (the snooze is a ledger entry, see G0-11) |
| `NotificationGate` MEDICATION in quiet :153; `AlarmPlan` MED channels :56-62 | Yes |
| `ModuleState.CHANNEL` :110, `syncChannel` :93 | Yes |
| `AlarmCoordinator.arm` :266 | Yes |
| `BackupSerializer` `carriesModule` :42/:225-226, `keepModule` :269, `MODULE_FORMAT` :432, `CURRENT` :474 | Yes (`BACKUP_SCHEMA = 5` at :429 is not cited, see G0-09) |
| `BackupData` `forScope` :73-81, `MODULE_KEYS` :156 | Yes (`forScope` is an explicit copy, not key-driven) |
| `DataRepoExporter.kt:281/287` (REPO) | Yes |
| `JournalTables` MED :49 | Yes (the recorder uses `ALL`, see G0-08) |
| `ChangeWriter.kt:328` "names masked for MED" | **No.** The line only normalises an empty list; names are stored (G0-01) |
| `TodayScreen.kt` :258-262, :285, :411, :657, :806-808; `TodayHero.kt:128-140` | Yes (plus the unlisted :466-470 fluids line, see G0-02) |
| `AreaScreens.kt` :740 `MedAreaRoute`, :751 scaffold, :761 `onMessage` drop | Yes |
| `KalilApp.kt` :781-787 `MedDest`, :1068 More → `MedDest`; `openProgressRequest` :67/:91 | Yes |
| `MainActivity` `ACTION_OPEN_PROGRESS` :107/:310; `EXTRA_MED_SUMMARY` :100-104 | Yes |
| `MoreScreen.kt` `MoreItem.MED` :116, neutral colours :212-237 | Yes |
| `KalilAreaColors` `AreaRoles` :16, 5 areas :28-34, light/dark :66-80 | Yes |
| `SharedTransitions.kt:45` `AREA_MED`; `Routes.kt:34` `MedDest`, :61 `MEDICATION` | Yes |
| `Format.kt:132` `signedRun`; `isolate` :74 | Yes |
| `FirstDose.WEEK_BACK_DAYS` | Exists but `private` (G0-16) |
| `SiteRotation.next` :14, `ModuleGate` :59 | Yes |
| `DoseWrite.AlreadyAnswered` (plan §2.3) | **No.** It is `AlreadyMarked` |
| `DoseMark` as `MedWeek` input | **Shape mismatch.** No `takenAt` or `doseMg` (G0-16) |
| `KalilChart` params; `ChartRange` | Exist; no custom range or readout slot (G0-16) |
| `KalilMotion` check 160 ms, reveal 400 ms, stagger 40 ms; `SaveMoments`, `KalilSheet`, `WeightTrend`, `ScheduleTimeline`, `VisitSummaryScreen`, `WalkingBar`, `UNDO_ANSWER_TIMEOUT_MS` | Yes |
| `qa_coverage.py` `FLOWS` / header / case regex | Yes (scans `src/test` only) |
| Israel DST dates in plan §3.1 | 25.10 yes; **29.3 no** (2026: 27.3) |
