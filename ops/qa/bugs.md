# Bugs

Template: docs/qa-strategy.md §5. Newest first.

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
