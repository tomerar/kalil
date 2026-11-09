# Bugs

Template: docs/qa-strategy.md §5. Newest first.

### BUG-023 After the phone's clock is set back, workouts, life modes, Claude replies and setup edits never reach GitHub — S2 — status: verified
Flow: F28 (shape: good, G2)  ·  Build: 1.4.0-dev (Phase 20.5)
Steps: 1. Log something; sync. 2. Set the phone's clock back 2 h. 3. Log a workout (or change the life mode, answer a
Claude question, edit meal times in My day). 4. Sync.
Expected (B1): every edit gets a write stamp newer than anything stored, so "updatedAt > cursor" pushes it.
Actual: food, water and weight used the WriteClock, but MovementRepository, LifeModeRepository, ClaudeActions,
WeeklyStories, the pulled coach note, Day setup and the profile setup still stamped `clock.nowMillis()` (the
architecture test's "legacy" list). Their edits were 2 h "older" than the push cursor: the snapshot and the reply
files never carried them, so Claude didn't see the workout or the answer (the data stayed on the phone and in the
folder backup).
Evidence: F28DataRobustnessTest.F28_G2 … (snapshot without "Run after the jump").
Fix: every one of those writers stamps with the WriteClock (Hilt's singleton; by hand `WriteClock.forDatabase`, which
reads the database's high-water mark at each stamp); the architecture test's legacy list is now empty. Commit "T448c"
+ regression test F28_G2.

### BUG-022 Manual save retried after a process death counts the new favorite twice — S4 — status: verified
Flow: F28 (shape: interruption, I1)  ·  Build: 1.4.0-dev (Phase 20.5)
Steps: 1. Add › Manual, one item, "Save as favorite" on, Save. 2. The process dies before the screen shows "Saved".
3. The system brings the form back; Save again.
Expected: one meal, one favorite counted once.        Actual: one meal (the saved id is reused), but the favorite's
use count went to 2 — it ranks above foods he really eats more often.
Evidence: F28FoodRobustnessTest.F28_I1 Manual - killed after Save wrote the meal … (useCount expected 1, was 2).
Fix: a save whose log was AlreadySaved (a retry) saves the favorite only if the first save died before it did
(ManualEntryViewModel.persist). Commit "T448b" + regression test F28_I1 Manual.

### BUG-021 Review reopened after a process death confirms the meal again and learns every item twice — S3 — status: verified
Flow: F28 (shape: interruption, I1)  ·  Build: 1.4.0-dev (Phase 20.5)
Steps: 1. A meal waiting for review (≤ 1.2 photo proposal) → Review → אשר. 2. The process dies before the screen
leaves. 3. The back stack brings the review back on the confirmed meal → אשר again.
Expected: no second write — the meal is already confirmed.        Actual: the items were rewritten with new ids and
each one was learned again (library use counts +1 twice); its Undo would go back to the first confirmation.
Evidence: F28FoodRobustnessTest.F28_I1 Review - killed after Confirm wrote … (item ids replaced).
Fix: a review that opens on a CONFIRMED meal is done (ReviewProposalViewModel); the screen returns to Today.
Commit "T448b" + regression test F28_I1 Review.

### BUG-020 Restore during the first push after "Use this phone's data" – restored data never reaches GitHub — S2 — status: verified
Flow: F28 (shape: mixed, M1)  ·  Build: 1.4.0-dev (Phase 20.5)
Steps: 1. Settings › Claude sync › GitHub already has data → "Use this phone's data" (push cursors cleared).
2. While that first push uploads, restore a backup with Replace. 3. Let the next sync run.
Expected: the restore's cursor reset wins (G7); the next push sends every restored record.
Actual: the push's compare-and-set compared the cursor value only — null before, null after the restore's reset —
so it "won", moved the cursor past the pre-restore data, and the restored (older-stamped) rows and the snapshot were
never pushed: GitHub kept the old phone's data and a later GitHub restore would bring it back.
Evidence: F28DataRobustnessTest.F28_M1 restore during the first push after Use this phone's data …
(expected pushCursor null, was 1794031200001).
Fix: DeviceLocalStore counts cursor resets (`pushEpoch`); SyncService passes the count read with the export to
`advancePushCursor`, which refuses when either changed. Commit "T448a" + regression test F28_M1 (both variants).

### BUG-019 200% font: meal-window time split mid-number; workout name squeezed — S3 — status: verified
Flow: F04/F10 (a11y pass)  ·  Build: 0.7.0
Actual: "08:00–0 / 9:30" on Today (he, 200%); Hebrew workout name squeezed by the numbers.
Fix: name + time / name + numbers in a FlowRow (wrap as whole units) + re-recorded screenshots.

### BUG-018 Workout "Later" into quiet hours was dropped — S3 — status: verified
Flow: F10 (edge)  ·  Steps: Later at 22:15, quiet from 22:30.  Expected: moved to the end of quiet hours.
Fix: MovementAlarms.armIn follows ReminderRules.snoozeUntil + regression test F06QuietEdgesTest.F10_E2.

### BUG-017 Token reminder said the threshold, not the real days left — S3 — status: verified
Flow: F07 (bad)  ·  Fix: real days left in the text + regression test F06QuietEdgesTest.F07_B5.

### BUG-016 Daily self-checks notified inside quiet hours — S3 — status: verified
Flow: F06 (edge)  ·  Actual: the daily worker ran at install time (e.g. 23:45) and notified.
Fix: worker anchored to ≈ 10:00 and does nothing inside quiet hours (nothing marked sent) + regression
test F06QuietEdgesTest.F06_E2.

### BUG-015 GitHub token rejected — no Today banner — S2 — status: verified
Flow: F07 (bad, risk R02)  ·  Expected: Today says sync stopped and how to fix.  Actual: only Settings.
Fix: Today NoticeBanner "GitHub didn't accept the sync token…" + regression test
SettingsAndTodayRegressionTest.F07_B3.

### BUG-014 Language switch in Settings didn't update the profile — S2 — status: verified
Flow: F12 (good)  ·  Actual: UI switched, profile.language (backup, AI prompts) stayed old.
Fix: LanguageViewModel saves profile.language + regression test SettingsAndTodayRegressionTest.F12_G1.

### BUG-013 Stale Claude correction applied over the owner's newer edit — S2 — status: verified
Flow: F07 (mixed)  ·  Steps: Claude proposes a fix → owner edits the meal → taps Accept on the old
notification.  Expected: not applied silently.  Actual: overwritten / double counted.
Fix: Accept returns STALE when the meal changed after the message (feed asks the owner to review)
+ regression tests F07StaleCorrectionTest.F07_M1, F07ConcurrentEditTest.F07_M4.

### BUG-012 Edit form overwrote a correction accepted while it was open — S2 — status: verified
Flow: F07 (mixed)  ·  Steps: open Edit on lunch → accept Claude's "add oil" from the notification → Save.
Expected: oil kept.  Actual: oil silently removed.
Fix: the form remembers a content version; on Save after a change it reloads the latest meal and shows
"This meal changed meanwhile" + regression test F07ConcurrentEditTest.F07_M3.

### BUG-011 Restored fasting plan not armed until the next app start — S3 — status: verified
Flow: F02 (recovery)  ·  Fix: RestoreService emits restoredEvents; the app re-arms reminders, fasting,
movement and Claude alarms at once + regression test F02RestoreRearmTest.F02_R3.

### BUG-010 Lunch snapped offline (AI pending) still got "did you eat lunch?" — S3 — status: verified
Flow: F06 (mixed)  ·  Fix: pending entries count as logged in ReminderScheduler.facts + regression test
F06PendingMealReminderTest.F06_M3.

### BUG-009 After a restore the language isn't applied and keys aren't asked for — S2 — status: verified
Flow: F02 (shape: recovery)  ·  Build: 0.7.0
Steps: Restore a backup whose profile is Hebrew.        Expected: Hebrew at once; asked to re-enter keys.
Actual: stays English; only a passive "No Gemini key yet" in Settings.
Fix: RestoreService applies the profile language and sets a "add your keys again" notice on Today
+ regression test F02RestoreFlowTest.F02_R1 ….

### BUG-008 Onboarding accepts a weight-loss goal above today's weight — S3 — status: verified
Flow: F01 (shape: bad)  ·  Steps: weight 92, goal 95 → Start.  Expected: inline "Please check this number".
Actual: saved with no deficit. Fix: goal must be below today's weight + regression test F01_B2 ….

### BUG-007 System Back during onboarding loses the profile values — S3 — status: verified
Flow: F01 (shape: recovery)  ·  Steps: profile → system Back to the folder step / Welcome → forward.
Expected: values kept.  Actual: empty; Back on the goal step skipped the profile step.
Fix: Setup screen state scoped to the activity + BackHandler on the goal step + regression test F01_R1 ….

### BUG-006 Onboarding entries lost on process death — S2 — status: verified
Flow: F01 (shape: interruption)  ·  Steps: profile + goal → process killed → back.
Expected: goal step with the values.  Actual: profile step, all fields empty.
Fix: SetupViewModel mirrors the form into the SavedStateHandle + regression test F01_I1 ….

### BUG-005 Deleted rows are never purged after 30 days — S4 — status: open (deliberate)
Flow: F04 (shape: mixed)  ·  Build: 0.7.0
Steps: 1. Delete an entry. 2. Wait 30+ days.
Expected (data-model.md): tombstones purged after 30 days.        Actual: kept forever.
Decision: kept as is — a tombstone is what stops an older backup (merge restore) from bringing a
deleted meal back; purging it trades a little storage for a data-correctness risk. Logged in
`ops/questions.md` for the architect.

### BUG-004 AI item whose kcal and macros disagree is not highlighted on review — S3 — status: verified
Flow: F05 (shape: bad)  ·  Build: 0.7.0
Steps: Gemini returns "Dressing" 300 kcal with macros = 22 kcal, confidence 0.8 → review.
Expected (contracts/ai-food-analysis.md): kept, marked low confidence.        Actual: not highlighted.
Fix: AnalysisService stores a confidence just under the highlight threshold for MACRO_MISMATCH items
+ regression test F05PhotoAiFlowTest.F05_B5 … (BUG-004).

### BUG-003 Manual entry has no kcal/macro mismatch warning — S3 — status: verified
Flow: F04 (shape: bad)  ·  Build: 0.7.0
Steps: Manual entry → 500 kcal, P 10, C 10, F 0 → Save.        Expected: a warning, saving allowed.
Actual: saved silently.
Fix: NutritionValidator.macroMismatch (:core) + gentle warning under the item + regression tests
NutritionValidatorTest.F04_B2 …, F04LoggingFlowTest.F04_B2 … (BUG-003).

### BUG-002 Manual entry form lost on process death — S3 — status: verified
Flow: F04 (shape: interruption)  ·  Build: 0.7.0
Steps: Type an item in Manual entry → the system kills the app in the background → return.
Expected: the form is kept.        Actual: empty form.
Fix: the form is mirrored into the SavedStateHandle + regression test F04LoggingFlowTest.F04_I1 … (BUG-002).

### BUG-001 Weigh-in field has no accessible name — S3 — status: verified
Flow: F08 (shape: bad, a11y)  ·  Build: 0.4.0
Steps: 1. Today › Weight tile (or Progress › Log weight). 2. TalkBack on the number field.
Expected: "Weight, kg, edit box".        Actual: an unnamed edit box (only the dialog title said "Weight today").
Evidence: F08WeightFlowTest.F08_B2_typoJumpAsksBeforeSaving could not find the field by its name.
Fix: label "Weight" on the field + regression tests F08_B2_* (F08WeightFlowTest).
