# Plan: the medication area, from zero (016) → v1.9.7

**Re-checked T720 (2026-12-10):** every file:line here holds on `main` @ 1b2624e. Where this plan and the Amendments differ (A-3 k, A-10 "≥ 22:00", A-16 `AlreadyMarked`, A-18 test names, A-23 the schedule timeline, A-37 168 h), the Amendments win (A-33).

**Inputs:**
- [spec.md](./spec.md) (FR-MA, SC-MA);
- [code-facts.md](./code-facts.md) (1.9.6 file:line; T720 re-checks every line against `main`);
- [gaps.md](./gaps.md);
- [screen-map.md](./screen-map.md).

**Paths:**
- `APP` = `android/app/src/main/kotlin/app/kalil`;
- `CORE` = `android/core/src/main/kotlin/app/kalil/core`.

**Shape of the change:**
- one schema step (6 → 7, additive);
- one backup step (4 → 5);
- new `:core` logic, test-first: `MedWeek`, `DoseLevel`, `Supply`, `MedHunger`, `LearnPick`, `DosePeriods`, `MedReminderPlan`;
- the area UI rebuilt;
- Today and Settings lose their medication parts;
- the alarm planner reworked.

There is no new dependency.

---

## 1. Module map

| Layer | New | Changed | Removed |
|---|---|---|---|
| `:core` `med/` | `MedWeek.kt`, `DoseLevel.kt`, `Supply.kt`, `MedHunger.kt`, `LearnPick.kt`, `DosePeriods.kt`, `MedReminderPlan.kt`, `Ingredient` (in `MedEnums.kt`) | `MedEnums.kt` (`DoseChanges` gains `mg`), `MedNameSuggestions.kt` (+ `ingredientOf(name)`), `DoseSchedule.kt` (the `ANSWER_AHEAD_MIN` rule is no longer used by the area; the constant stays only if a remaining caller needs it, logged) | `MedCard.kt` and its test, once nothing calls them (the Today card was the only caller; grep first) |
| `:app` `ui/components/ChartOverlays.kt` (as built; drift D16-08) | `ChartBand`, `ChartMark` | — | — |
| `:core` `journal/` | — | `JournalTables.MED` += `MEDICATION`, `MED_HUNGER` | — |
| `:core` `notify/` | `NotificationKind.MEDICATION_EVE` | `NotificationGate` (MEDICATION_EVE → `Post(silent = true)`; FR-MA51) | — |
| data | `MedHungerEntity`, `MedHungerDao`, `MIGRATION_6_7` | `MedicationEntity`, `MedDoseEntity`, `KalilDatabase` (VERSION 7), `MedicationRepository` | — |
| backup | v5 converter, `backup-v5.json` | `BackupData`, `BackupSerializer` (`CURRENT = 5`), `MODULE_KEYS`, `carriesModule` | — |
| notify | `ModuleState.CHANNEL_QUIET = "medication_quiet"` | `MedAlarmPlanner`, `MedActionReceiver` | the LATER snooze (`LATER_MIN`, `MAX_LATER`) |
| nav | `MedToolsDest`, `MainActivity.ACTION_OPEN_MED` (+ `EXTRA_MED_TARGET`: `TOOLS_TASKS`, `TOOLS_SUMMARY`) | `KalilApp` (the open-med request, like `openProgressRequest`), `SettingsLinks` (MEDICATION → the area) | `SettingsPlace.MEDICATION` content |
| UI | `ui/med/area/`: `MedAreaScreen`, `MedHero`, `WeekRing`, `MedRows`, `SupplyLine`, `MedChartCard`, `LevelChart`, `MarkSheet`, `SiteGrid`, `FeelSheet`, `LearnSheet`, `HowSheet`, `ToolsScreen` + the Tools sheets, `MedForm` (3 steps) | `AreaScreens.kt` `MedAreaRoute`, `MoreScreen.kt` (the tile), `KalilAreaColors` (+ `med`), `KalilChart` (+ `bands`, `marks`) | `ui/today/MedicationCard.kt`, `ui/today/MedProtein.kt` (moved: `ProteinGapChips` and `LowIntakeText` go to `ui/med/area/`), `MedicationScreen.kt`, `MedicationPlace.kt` (replaced; intro and the empty state are reused), the WalkingBar use in med, `week4Offer` |

**Reuse, don't rewrite (ponytail):**
- `DoseSchedule.dues/next/previous/isDueDate/calendarAt`;
- `SiteRotation.next`, `SitesOff`;
- `FirstDose`;
- `ScheduleTimeline`;
- `MedCare.ProteinGap/LowIntake/SideEffects`;
- `SideEffectChips`;
- `MedTasksSection`;
- `VisitSummaryScreen`;
- `MedNameSuggestions`;
- `ChangeWriter`;
- `KalilChart`;
- `KalilMotion`;
- `SaveMoments`;
- `AreaScaffold`;
- `KalilSheet`;
- `signedRun`;
- `InternalIntents.trusted`;
- `AlarmCoordinator`.

## 2. Schema 7 and backup 5 (use the kalil-migration skill)

### 2.1 `MIGRATION_6_7` (additive; `KalilDatabaseFactory.kt`, after `MIGRATION_5_6` :133; add to `ALL_MIGRATIONS` :153)
```sql
ALTER TABLE medication ADD COLUMN ingredient TEXT;                 -- 'TIRZEPATIDE' | 'SEMAGLUTIDE' | NULL
ALTER TABLE medication ADD COLUMN doseMg REAL;                     -- current amount, NULL = not given
ALTER TABLE medication ADD COLUMN eveOn INTEGER NOT NULL DEFAULT 1;
ALTER TABLE medication ADD COLUMN eveMin INTEGER NOT NULL DEFAULT 1200;
ALTER TABLE medication ADD COLUMN supplyPerPack INTEGER;           -- NULL = not counting
ALTER TABLE medication ADD COLUMN supplyCount INTEGER;
ALTER TABLE medication ADD COLUMN supplySetAt INTEGER;             -- epoch ms
ALTER TABLE med_dose ADD COLUMN doseMg REAL;                       -- snapshot at the mark
CREATE TABLE IF NOT EXISTS med_hunger (
  id TEXT NOT NULL PRIMARY KEY,                                    -- 'hunger-<yyyy-MM-dd>'
  logicalDay TEXT NOT NULL, value INTEGER NOT NULL,                -- 0..10
  createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deletedAt INTEGER);
CREATE INDEX IF NOT EXISTS index_med_hunger_logicalDay ON med_hunger(logicalDay);
```
- **Match Room exactly.** Column order, affinity and defaults must match the exported `7.json`. Follow the entity definitions: `Versioned` columns as in the other med tables. The `@ColumnInfo(defaultValue = …)` values for `eveOn` and `eveMin` must equal the SQL defaults.
- **Tests:**
  - `MigrationTest` 6 → 7 with a populated module (2 medications, 10 doses, symptoms, tasks): every row survives, and the new columns hold their defaults.
  - The 1 → 7 chain.
  - `FROZEN_V7_SHA256` set, and earlier hashes unchanged.
- **The `ingredient` column** is not filled by the migration (no parsing). The form offers it on the next edit (FR-MA102). T723 adds a one-time hint row in the area: „כדי לראות רמה משוערת, הוסף חומר פעיל ומינון במ״ג“, shown only for weekly injections without an ingredient, dismissible.

### 2.2 Backup format 5
- **`BackupData`:**
  - the new fields on `medication` and `medDose` (nullable, with defaults);
  - `medHunger: List<…>`.
- **`FormatConverters.CURRENT = 5`.** The 4 → 5 converter adds:
  - `eveOn = true`;
  - `eveMin = 1200`;
  - nulls for everything else;
  - `medHunger = []`.
  
  `MODULE_FORMAT` stays 4; the module arrays still exist from 4.
- **`MODULE_KEYS` += `medHunger`.** `forScope(REPO)` drops it; the `carriesModule` Replace rule (:225) replaces it together with the other module arrays; `keepModule` keeps it.
- **`EnumTolerance`:** an unknown `ingredient` becomes null.
- **Contract:** `specs/001-mvp-core/contracts/backup-format.md` gets a v5 row and the module rule text.
- **Fixtures:** `backup-v5.json`.
- **Tests:** `BackupFixtureTest` v1…v5, `BackupRoundTripTest`, and `F46BackupFormat4Test` extended to v5 (REPO has no module keys, including `medHunger`).

### 2.3 Repository (`MedicationRepository`)
- **`saveMedication(draft)`:**
  - takes the new fields;
  - is journaled (MEDICATION);
  - writes the `DoseChanges` entry `{fromDay, text, mg}` when the dose text or mg changes (FR-MA106);
  - **removes the silent cuts** (:359/364/366) in favour of `require` plus UI limits, keeping a final guard that cuts and logs. A test proves the UI never hits the guard.
  - `INSTRUCTIONS_MAX = 1000`.
- **`answer` and `answerFirst`** snapshot `doseMg` along with `doseText`.
- **New:**
  - `setSupply(medId, count, at)`, journaled;
  - `boughtPack(medId)`: count = max(left, 0) + perPack;
  - `backfillMg(medId, text, mg)`: one journaled change over the matching rows;
  - `saveHunger(day, value)`, journaled;
  - `endMedication` journaled.
- **`answerDue(medId, dueDate, status, takenAt, site)`:** the area's one entry for the FR-MA40 target. It refuses a target that is not open (returns `DoseWrite.AlreadyAnswered`; the UI then shows the sheet for History).

## 3. `:core` logic (test-first; red → green logged in `ops/build-log.md` under "## v1.9.7 (016)")

### 3.1 `MedWeek`
```kotlin
enum class HeroKind { LATE, DUE, EVE, TAKEN, EARLY, SKIPPED, BETWEEN, NONE }
data class HeroState(val kind: HeroKind, val target: DueDose?, val last: DoseMark?, val next: DueDose?,
                     val dayOfWeek: Int?, /* 1..7, weekly only */ val unmarkedUntil: Long?)
object MedWeek {
  fun state(plan: MedPlan, marks: List<DoseMark>, offRanges: List<OffRange>, eveMin: Int, now: Long,
            zone: ZoneId, dayStartHour: Int): HeroState
  fun markTarget(...): DueDose?                // FR-MA40: LATE/DUE/EVE target else next open due
  fun rank(states: List<Pair<String, HeroState>>): String?   // FR-MA34 hero choice
  fun eveAt(due: DueDose, eveMin: Int, zone: ZoneId): Long   // the day before dueDay at eveMin
}
```
**Rules:** exactly the spec FR-MA20/MA22/MA30 table. A DAILY plan uses its own branch, where LATE runs until the next due.

**Tests** (each with he/en irrelevant; times in `Asia/Jerusalem`):
- every state boundary at −1 ms, 0 and +1 ms;
- an early mark on Tuesday → EARLY until the end of Thursday, then BETWEEN;
- a late mark on Saturday → TAKEN on Saturday; k counts from Saturday;
- a SKIPPED dose → SKIPPED until the next evening;
- an open dose past eveAt(next) → the next state, with the old one listed by `history()` as UNMARKED;
- an off range swallowing a due;
- the DST week (29.3 and 25.10 in Israel);
- the dayStartHour = 4 night case (T584 cases reused);
- the first dose before any mark (FirstDose);
- 2 medications ranked;
- DAILY: DUE → LATE → the next day.

### 3.2 `DoseLevel` (D-120)
```kotlin
enum class Ingredient { TIRZEPATIDE, SEMAGLUTIDE }
data class PkParams(val halfLifeH: Double, val bioavailability: Double, val kaPerH: Double, val source: String)
object DoseLevel {
  val PARAMS: Map<Ingredient, PkParams>        // spec FR-MA71 table; mirrored in docs/medication-method.md
  fun eligible(form: MedForm, schedule: MedSchedule, ingredient: Ingredient?, marks: List<DoseMark>): Boolean
  fun at(t: Long, doses: List<Pair<Long, Double>>, p: PkParams): Double
  fun series(from: Long, to: Long, stepH: Int = 3, doses: List<Pair<Long, Double>>, p: PkParams): List<Pair<Long, Double>>
}
```
**Tests:**
- one dose: 0 at t₀; the peak time equals ln(ka/ke)/(ka−ke) ± 1 h; the decay after the peak has half-life h ± 1 %;
- superposition: two doses = the sum;
- no mg → excluded;
- the future is never sampled;
- the values for 4 weekly 2.5 mg tirzepatide doses (golden table);
- `MedicationMethodTest`: every constant equals `docs/medication-method.md` (like `MethodConstantsTest`).

### 3.3 `Supply`
- `left(count, setAt, takenTimes) = max(0, count − takenTimes.count { it ≥ setAt })`.
- `showLine(left, intervalDays) = left × intervalDays ≤ 14`.
- `afterPurchase(left, perPack) = max(left, 0) + perPack`.
- **Tests:** undo restores; extra doses count; a mark before `setAt` does not.

### 3.4 `MedHunger`
- `weekLine(answers, today, weekStart = SUNDAY): Pair<Int, Int>?`. It returns (this week's mean, the first-7-answered-days mean), rounded half-up, only when both sides have ≥ 3 answers.
- **Tests:** thin data → null; rounding; the week boundary.

### 3.5 `DosePeriods`
- `periods(marks)`: consecutive TAKEN marks grouped by `doseMg`, else by `doseText` → `ChartBand(start, end, label)`. The last period runs to today.
- `change(trend, period)` = trend(end) − trend(start), null under 14 days or < 2 trend points.
- **Tests:** a dose change mid-way; a SKIPPED week inside a period (no split); text-only history.

### 3.6 `LearnPick`
The spec FR-MA92 order. **Tests** for each branch.

### 3.7 `MedReminderPlan` (see §5)
A pure plan function the planner calls, so the whole reminder table is a `:core` test.

## 4. The area UI

### 4.1 `MedAreaRoute` → `MedAreaScreen` (`AreaScaffold(R.string.area_med, bubble = null)`)
- **One `MedAreaViewModel`:**
  - reads all active medications, marks (last 120 days), off ranges, supply, today's hunger, protein/water of today, LowIntake, and the module flags;
  - builds `MedAreaUi` with `MedWeek.state` per medication and the rank;
  - exposes intents: `markNow`, `mark(target, at, site)`, `skip`, `boughtPack`, `saveFeel`, `undo` (the area's change bar).
- **The change bar:** use the area change bar of the other areas (P14). Remove the undo-token drop at `AreaScreens.kt:761`.
- **The order of items** is fixed by spec FR-MA11. The list is a `LazyColumn` with stable keys.
- **Shared element:** the hero is the `AREA_MED` target.

### 4.2 Components
- **`MedHero`:**
  - a two-column grid (text | ring) with an `ext` row spanning both (site chip, secondary buttons, instructions);
  - at ≥ 150 % font the ring moves under the text;
  - the state swap animation per FR-MA45.
- **`WeekRing`:**
  - a Canvas with 7 arcs; the gap is 16° (as built); stroke 10 dp at 118 dp and 6 dp at 64 dp; round caps only on filled arcs;
  - the centre text is a `Column(horizontalAlignment = CenterHorizontally)` inside a `Box(contentAlignment = Center)`;
  - an `Animatable` per segment, with a 40 ms stagger;
  - a Compose screenshot test at both sizes, light and dark, with the ring centre measured (bounds of the centre block inside the inner radius − 4 dp).
- **`SiteGrid`:**
  - a 3-column `Row`/`Column` (label 52 dp | ימין | שמאל), mirrored by `LayoutDirection`;
  - `Modifier.selectable` with `Role.RadioButton` and a merged content description;
  - the arms row only when enabled.
- **`MarkSheet` (`KalilSheet`):**
  - the subtitle names the target (FR-MA40);
  - when chips + the date/time picker (Material3 `DatePicker` + `TimePicker` dialogs, limited per FR-MA41);
  - the `SiteGrid`;
  - „סיום“ with the confirm morph (the 014 save-moment animation; writes once).
- **`MedRows`:**
  - other medications;
  - a 48 dp check circle with the 160 ms stroke;
  - TalkBack „סמן ש{name} נלקח עכשיו“.
- **`SupplyLine`** and the low-intake line: one-line cards in surface, with a trailing tonal button.
- **`FeelSheet`:**
  - a `Slider` 0–10 with steps = 9 and a value label;
  - the chips „בסדר“ / „קשה לי היום“;
  - the help column revealed with `AnimatedVisibility` (stagger);
  - it reuses `SideEffectChips`, `ProteinGapChips`, `LowIntakeText` and the fluids line.
- **`LearnSheet`:** a `HorizontalPager` with page dots; it starts at `LearnPick`.
- **`HowSheet`:** two versions (level, weight), with his numbers filled in.
- **`ToolsScreen` (`MedToolsDest`):**
  - an `AreaScaffold` titled „כלים“ with 8 rows;
  - each opens a `KalilSheet` or, for history and tasks, a pushed list.

### 4.3 More tile (`MoreScreen.kt` :116)
- The berry roles; the title, the state line and the 64 dp `WeekRing`.
- **No name or dose** (FR-MA02).
- It reads `MedAreaViewModel`'s hero summary through a small `MedTileViewModel`, so More does not load the charts.

### 4.4 Removing the old pieces (grep each before deleting; list the deletions in the commit body)
- **Today:**
  - `medicationCardSlot` and its call (`TodayScreen.kt:258-262, 806-808`);
  - `LocalMedHero` and `rememberMedHero` (`:262, :285, :657`) plus `TodayHero.kt:128-140`;
  - `LowIntakeHeader` in the close-day sheet (`:411`).
- **Settings:** `SettingsPlace.MEDICATION` content. `SettingsSection.MEDICATION` stays as an enum value so old intents parse, and routes to `MedDest`.
- **Code:** `MedicationScreen.kt`, `MedicationCard.kt`, `MedProtein.kt` (after moving the two composables), `week4Offer`, the med WalkingBar call, and `ModuleEntry.WALKING_IN_MODULE` (and `TODAY_CARD` if unused).
- **Strings:** unused `med_*` strings (Android lint `UnusedResources` + grep).
- **Tests that change on purpose**, each listed with the reason:
  - F47DoseCardTest, D1104MedAreaCardTest, F47MedicationScreenTest, F52Week4CardTest, F49ProteinLowIntakeTest (moves to the area), F46ModuleOfferTest;
  - any Today golden that had the card.
  
  **Never delete a test without its replacement** (the same intent, the new place).

## 5. Reminders (`MedAlarmPlanner` + `:core` `MedReminderPlan`)

### 5.1 The plan, per active medication with `reminderOn`, over `LOOK_AHEAD` = 3 dues
| Kind | When | Condition | Channel / gate | Id |
|---|---|---|---|---|
| EVE | `eveAt(due)` | WEEKLY, `eveOn`, the due open, not in an off range, `eveAt > now` | `medication_quiet` / MEDICATION_EVE → `Post(silent = true)` | `EVE_BASE` 8120 + slot |
| DOSE | `due` | the due open, not in an off range | `medication` / MEDICATION, rings in quiet | `DOSE_BASE` 8100 + slot (kept) |
| FOLLOW | `due + 120 min` | still open; the instant < 22:00 local; not in quiet hours; not in an off range | `medication` / MEDICATION, `ringsInQuiet = false` (dropped in quiet) | same id as DOSE (replaces it) |

### 5.2 Actions (`MedActionReceiver`)
- **`ACTION_TAKEN`:** answer TAKEN at the tap time, with the site `SiteRotation.next` (injection); post the answer notification with „בטל“ (1.8 `ANSWER_BASE`, `UNDO_ANSWER_TIMEOUT_MS`); cancel DOSE and FOLLOW for that due.
- **`ACTION_SKIP` (new, „לא לקחתי“):** answer SKIPPED; post the answer notification „נרשם: לא נלקח“ with „בטל“; cancel FOLLOW.
- **`ACTION_LATER`:** cancel the DOSE notification only; FOLLOW stays planned. **The 30-minute snooze path is removed.**
- **`ACTION_UNDO`:** as 1.8 (journal undo). After undo, re-plan (a FOLLOW that is still ahead returns).
- **`ACTION_DISMISS` / „לא עכשיו“:** removed from the follow-up (it now has „נלקח“ · „לא לקחתי“). Keep the receiver branch, so an old pending intent from 1.9.6 is harmless.

### 5.3 Content
- The strings are in copy §E. Names and dose text go through the existing `isolate()`.
- The lock-screen public version is unchanged.
- The text „זו התזכורת היחידה היום.“ is added when the FOLLOW condition is false at planning time.

### 5.4 Taps
- `openArea(target)` replaces `openToday()` and `openSummary()`: an explicit `MainActivity` intent with `ACTION_OPEN_MED` and `EXTRA_MED_TARGET` (none | `TOOLS_TASKS` | `TOOLS_SUMMARY`), marked internal (`InternalIntents`).
- **`KalilApp`:**
  - `openMedRequest` (a counter, like `openProgressRequest`) navigates: pop to Today, then `navigate(MoreRoute)`, then `navigate(MedDest)` (then `MedToolsDest` + the sheet when a target is set). The back stack is Today › More › area.
  - In onboarding, or with the module off, it is ignored.
- **`MainActivity`:** a new `when` branch like `ACTION_OPEN_PROGRESS`.

### 5.5 Upgrade
On the first start of 1.9.7 (and after every restore), cancel all ids `DOSE_BASE…+4`, `EVE_BASE…+4` and `ANSWER_BASE…+4` and the old LATER alarms, then re-plan. This is idempotent (risk R89).

### 5.6 Tests (Robolectric + `:core`)
- **`MedReminderPlanTest`:** the whole §5.1 table, including:
  - 22:00 at −1 / 0 min;
  - quiet hours 22–07 with a 21:00 dose: DOSE rings, and there is no FOLLOW (23:00 is past the 22:00 cap);
  - quiet hours 22–07 with a 06:00 dose: DOSE rings inside quiet hours (D-82), and the FOLLOW comes at 08:00 (outside quiet hours, before 22:00);
  - quiet hours 22–09 with a 06:00 dose: DOSE rings, and there is no FOLLOW (08:00 is inside quiet hours);
  - an off range;
  - an early mark (EVE, DOSE and FOLLOW all gone);
  - two medications in different slots;
  - DST.
- **`F92NotificationsTest`** (as built; drift D16-07): taken / skip / later / undo, and the updated text in place.
- **`F92NotificationTapTest`:** the back stack.
- **`NotificationIdsTest`:** no id clash across 8100–8150.

## 6. Charts

### 6.1 Weight by dose
`KalilChart` gains two optional parameters (default empty, so the other topics are byte-identical):
- `bands: List<ChartBand>`;
- `marks: List<LocalDate>`.

They are drawn as an underlay `Decoration` (the same pattern as the 015 calorie band, A-24): vertical rectangles from x(start) to x(end+1) at the med container 45 %, a label at the top start, and ▲ 6 dp in the med accent on the x-axis baseline.
- **Tests:** a pixel test that WEIGHT without bands equals the 1.9.6 golden; a band behind the line keeps the line colour.

### 6.2 Estimated level
`LevelChart`: a Vico `CartesianChart` line layer with x in hours since `from`.
- The look and readout come from KalilChart's shared pieces: the readout row, the axis right, `rememberShowOnPress` for scrub, the haptic per day.
- A 12 % area fill and the ▲ marks.
- Today on the right (R-02).
- The TalkBack summary: „רמה משוערת לפי מודל, עכשיו 2.5 מיליגרם. הערכה, לא מדידה.“ plus „פתח את הטבלה“ (a table of the daily 12:00 values).
- **If** a shared piece of KalilChart cannot be reused without changing it, extract it (no copy-paste) and prove the 015 goldens are unchanged.
- **Several eligible medications:** a chip row above the tabs (spec Assumed #6).

## 7. Copy and strings
- **Keys:** all new keys `medx_*` (to avoid clashes with the 230 `med_*`); he + en.
- **Reuse:** existing keys where the text is identical (grep `values-iw/strings.xml`).
- **Plurals:** for days and doses.
- **The banned-words test (`MedCopyTest`):**
  - he: „חובה“, „אסור“, „דלג על“, „קח עוד“, „מנה כפולה“, „החמצת“, „פספסת“, „נמוך מדי“, „גבוה מדי“, „יעיל“, „לא יעיל“, „טיפולית“;
  - en: "must", "skip your", "double", "missed", "too low", "too high", "effective", "therapeutic".
  - The scope: every `medx_*` and kept `med_*` string.
  - Allowed exceptions: the red-flag card (it quotes the label: „פנה מיד“).

## 8. Goldens (Roborazzi; he + en, light + dark; 100 % and 200 % for the hero)
- Hero × 7 weekly states + 4 daily + none.
- Mark sheet (DUE, LATE, EVE), the site grid with arms off and on.
- Two medications.
- Supply 2/1/0.
- Feel sheet: closed, hard day open.
- Learn, both How sheets, Tools, and the eight Tools rows' screens.
- Level chart, weight chart with 2 periods.
- The More tile × 4 states.
- Notifications: EVE, DOSE, FOLLOW, the answer notification, public.

**Re-recorded on purpose:**
- Today with the module on (now equal to module off);
- More;
- the old med goldens (removed with replacements).

## 9. Performance
- The area's first frame ≤ the Weight area's on the same emulator (Macrobenchmark `MedAreaOpen`, added beside the 015 ones).
- `DoseLevel.series` for 28 days × 8 points per day < 2 ms (a unit benchmark).

## 10. Order of work
1. Schema and backup.
2. `:core`.
3. Repository.
4. Reminders.
5. Navigation.
6. The area pieces.
7. Tools.
8. Form.
9. Removal.
10. QA.

`tasks.md` follows this order.
