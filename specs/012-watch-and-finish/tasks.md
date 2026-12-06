# Tasks: the watch fills in, plus the 1.9 leftovers (012) → v1.9.2

**Inputs:** [spec.md](./spec.md) (P15, FR-W01…W73, SC-W1…W5) · [plan.md](./plan.md) · [copy.md](./copy.md) ·
[qa-flows.md](./qa-flows.md) (F66–F70) · [mockups.html](./mockups.html) (3 new screens) · 011 ux-flows §13.5 +
`specs/011-calm-home/mockups.html` screen 4 (item rows, approved T600).

**Status:** Ready after: (1) 1.9.1 merged to `main`; (2) STEP 0 (T620). Builders never wait (CLAUDE.md): an open point
takes the recommended option, is logged in `ops/questions.md` ("assumed, to confirm"), and is asked once at the end.

**Rules**
- **No schema change.** Schema 6 and backup format 4 stay. If any task seems to need one → stop that task, log it as a
  question, take the no-schema route (ponytail), continue.
- Pure logic in `:core`, test-first (red → green logged in `ops/build-log.md` under "## v1.9.2 (012)").
- Every write through `ChangeWriter`; the architecture test (R61) stays green.
- **Regression-first:** before T629/T630 touch Food or the tray, pin today's behaviour and tap counts (SC-W2, SC-W5).
- UI per P1–P15, design-system §P, `kalil-screen`: he/en, 200 %, TalkBack, 48 dp, RTL, „…“ quotes, light/dark,
  per-keystroke typing in UI tests.
- Health Connect is faked in tests (an interface over the client; no real HC in unit tests). Never the owner's real data.
- One task = one commit with its id; `[skip ci]`; local gate (D-50).

## Phase 0 — STEP 0
- [x] **T620 STEP 0** EGM Goldfish review of spec + plan + tasks + qa-flows + copy (`/egm:egm-review`, artifacts in
  `docs/reviews/`); accepted findings → `## Amendments` (binding). Re-check the file:line references against `main`.
  **Health Connect data check:** the owner's Samsung → Health Connect data list is an owner item (screenshot of Health
  Connect › Data and access, or Samsung Health › Settings › Health Connect). Do not wait for it: build everything;
  R67 status lines cover a phone that shares nothing. Also list the existing doors to the barcode scanner (FR-W61).

## Phase 1 — `:core` (test-first)
- [x] **T621** `WatchWorkouts`: `typeOf` table (FR-W06, unknown → OTHER), filters (FR-W07), typed-wins (FR-W08),
  overlap merge (FR-W09), deterministic ids, insert-if-absent over live/edited/tombstoned (FR-W04), day rule 04:00 and
  DST. ≥ 30 cases.
- [x] **T622** `SleepNight` (FR-W31: window, union, awake stages, < 60 min = unknown, DST nights, two sources) +
  `SleepLine` (FR-W34: < 6 h, until 14:00, once a day, never on a past day, dismissed day).

## Phase 2 — Workouts from the watch
- [x] **T623** Manifest permissions + rationale text (plan §2); `HealthConnectWorkouts` reader + import through
  `ChangeWriter` (`Source.HEALTH_CONNECT`, one group per run); `SettingsStore.healthConnectWorkouts`; foreground call in
  `KalilApplication` *(A-7: built in `MainActivity.onStart`)*. Tests with a fake client: import, re-import (no change), edit then re-import (edit kept), delete
  then re-import (stays deleted), typed same day/type (skipped), closed day (imported, FR-W16).
- [x] **T624** Settings › Health switch „אימונים מהשעון“ + status line + „מה שכבר נכנס נשאר“ (FR-W01, W15);
  Movement link „לחבר את השעון“ with ✕ (FR-W02); Movement-area open triggers import (FR-W03 c). Mockups 1 and 3.
- [x] **T625** Imported rows: watch mark + „מהשעון“ in Movement and Progress; TalkBack; editor unchanged (FR-W12) *(A-6: „ערוך“ added — one editor for typed and watch rows)*.
  Counts in week / ring / Claude / repo unchanged in code — add one test per consumer proving an imported row counts
  (FR-W11).
- [x] **T626** `MovementAlarms`: import before the workout reminder and the 19:00 nudge, 5 s timeout, failure = old
  behaviour (FR-W14). Tests: imported workout today → no reminder; read throws → reminder as today.

## Phase 3 — Sleep
- [x] **T627** `HealthConnectSleep` + `SettingsStore.healthConnectSleep` + `DeviceLocalStore` values; Settings switch
  „שינה“ + status line (FR-W30, W32, W36). SC-W3 tests: backup JSON, repo export and coach context contain no sleep.
- [x] **T628** Home sleep line (FR-W34, W35) under the header, below the backup banner; ✕; once per day; until 14:00.
  Mockup 2. Screenshot he/en, light/dark, 200 %.

## Phase 4 — Food item rows (D11-06)
- [x] **T629** Regression pins first (entry rows' tap counts). Then item rows + group label + item editor with
  „כל הארוחה (N פריטים)“ + item selection (delete/move/copy, split on move, re-join on revert) + bar sentences +
  TalkBack (FR-W50…W55). Per 011 mockup 4. New Food goldens; SC-W5 tap test.

## Phase 5 — Add-flow details (D11-10)
- [x] **T630** Tray item edit (FR-W60), barcode icon in the field (FR-W61, keep the button if it is the only other door),
  „סרוק עוד“ (FR-W62), 2 s highlight on return with reduced-motion fallback (FR-W63). F63 cases re-run.

## Phase 6 — Corrupt-database protection (A-25)
- [x] **T631** `SafeOpenHelperFactory` (move aside, never delete; newest 3 *(A-1: every copy kept)*; marker) + `CorruptDataScreen` (reuse
  NewerDataScreen) + restore latest backup (FR-W70, W71). Fixture: a truncated/garbled `kalil.db` → the file is in
  `files/corrupt/`, the screen shows, restore brings the data back, „התחל מחדש“ asks twice.
- [x] **T632** Auto Backup exclusions for `restore-safety/` and `corrupt/` + prune to 3 *(A-1: no pruning)* (FR-W72);
  `preserveExisting` reads `source` once (FR-W73). Tests.

## Phase 7 — QA, review, release
- [x] **T633** QA F66–F70 in seven shapes (`kalil-qa`), registered in `android/scripts/qa_coverage.py` (add
  `specs/012-watch-and-finish/qa-flows.md` to FLOWS); full suite incl. F01–F65 green; SC-W2 regression pins with every
  switch off.
- [x] **T634** Fresh-context review (`/ponytail-review` + an independent reviewer subagent) and `/egm:egm-drift-report`;
  fix accepted findings; record in `docs/reviews/`.
- [x] **T635** ✅ Release 1.9.2 (`kalil-checkpoint`, `kalil-release`): version, CHANGELOG (he/en: watch workouts,
  sleep line, item rows, add-flow, safety), README status, `docs/decisions.md` D-95…D-98, `docs/risks.md` R67…R71,
  CLAUDE.md state; local beta (next run number per `ops/local-release.md`); then ONE AskUserQuestion round with the
  "assumed, to confirm" list and the new screenshots (Food item rows, Settings › Health, home sleep line).

## Amendments
(STEP 0 adds here; binding.) From the Goldfish review `docs/reviews/2026-12-06_012-goldfish-review.md` (T620, 2026-12-06).
Where an amendment and the spec/plan disagree, the amendment wins.

- **A-1** (T631, T632, FR-W70, FR-W72, plan §6, F70 E1/R2; G12-01, S1) No automatic pruning of `files/restore-safety/`,
  `<folder>/restore-safety/` or `files/corrupt/`: every copy is kept (owner 2026-12-06, 1.9.1 #4). F70 E1 = "4th corruption → 4
  folders kept"; F70 R2 = "every copy kept".
- **A-2** (T631; G12-02, S1) `CorruptionState` (marker `files/corrupt/PENDING` + in-memory flag): `KalilApplication.onCreate`
  returns early on the marker, as for newer data; `MainActivity` observes it and switches to `CorruptDataScreen` mid-session;
  backup writes, sync push, repo export and HC imports refuse while it is set (tests); restore preselects the newest backup with
  `exportedAt` ≤ the corruption time; the marker clears only after a successful restore or a confirmed „התחל מחדש“.
- **A-3** (T631, FR-W71; G12-03, S2) The recovery screen's trigger is the marker only (no "last good open" timestamp).
- **A-4** (T631; G12-04, S2) „שתף עותק לבדיקה“ shares `files/corrupt/<ts>/kalil.db` (+ `-wal` as a zip when non-empty) through
  `CrashLog.shareIntent`; add `<files-path name="corrupt" path="corrupt/"/>` to `file_paths.xml`; never `exportCopy` here.
- **A-5** (T631, F70 G1/I1; G12-05, S2) A pure `CorruptMover` (copy db/-wal/-shm/-journal, fsync, size check, marker, then delete)
  is unit-tested with fault injection between steps (= F70 I1). The callback is tested by calling `onCorruption` directly. If a
  Robolectric garbled-file fixture does not trigger it, add a [D] step in `ops/manual-tests.md`.
- **A-6** (T625, T623, FR-W12, F66 R2; G12-06, S2) A workout editor does not exist yet: add „ערוך“ to the row dialog
  (`WorkoutsCard.kt`). It reuses `WorkoutDialog` prefilled + `MovementRepository.updateWorkout` through `ChangeWriter`, keeping
  `id`, `source` and `createdAt`. One editor for typed and imported workouts.
- **A-7** (T623, T627, FR-W03 a, FR-W32, plan §2; G12-07, S2) The foreground trigger is `MainActivity.onStart` (skipped on newer
  data / corruption; workouts throttled to one run per 10 min). `KalilApplication`'s weight import is unchanged.
- **A-8** (T621, T623, FR-W04/W09; G12-08, S2) Imported rows get `createdAt` = session start. `WatchWorkouts.Existing` gains
  `startMs` + `source`. A cluster with any member already in `workout_log` (any state) imports nothing more. A session is skipped
  when a HEALTH_CONNECT row (live or tombstoned) has the same day and type and `|createdAt − start| ≤ 5 min`. Tests: a late
  second app, a re-issued id after a delete, a re-issued id of a live row.
- **A-9** (T629, FR-W52, plan §4; G12-09, S2) Item rows and selection are keyed by `FoodItemEntity.id`, never an index. Item move
  reuses `FoodRepository.moveItem`, extended to a list of item ids (same entry + same target → one new entry). Item delete uses
  the existing item-remove path; deleting the last item deletes the entry. Linked drinks follow (the T420b test is re-run).
- **A-10** (T623; G12-10, S3) One `Mutex` per import; each id is re-checked inside the `ChangeWriter` transaction (explicit
  exists-check, not `@Insert(IGNORE)`); an empty run writes no group.
- **A-11** (T630, FR-W63, plan §5; G12-11, S3) Highlight = `highlightIds: Set<String>` from the flow's `MealTray.Add` entry ids
  (all their items), 2 s; reduce motion = a static tint, no fade.
- **A-12** (T623, T624, T627, FR-W01/W30; G12-12, S3) Required permission = `READ_EXERCISE` (sleep: `READ_SLEEP`); `READ_DISTANCE`
  and background reads are optional (checked with `FEATURE_READ_HEALTH_DATA_IN_BACKGROUND`). The status line follows `granted()`
  (a flag on without a grant shows the denied line). A manifest test bans `*_CALORIES_BURNED` and `READ_EXERCISE_ROUTES`.
- **A-13** (T623, plan §2; G12-13, S3) `MainActivity.handle` routes `ACTION_SHOW_PERMISSIONS_RATIONALE` and
  `VIEW_PERMISSION_USAGE` to Settings › HEALTH, which ends with `hc_rationale_extra`; routing test. Add the 4 manifest permissions.
- **A-14** (T623, T627, plan §2; G12-14, S3) `healthConnectWorkouts` / `healthConnectSleep` stay out of `PortableSettings`:
  backup format 4 and its fixtures are unchanged.
- **A-15** (T627, FR-W33, SC-W3; G12-15, S3) Sleep is never logged (exception class only). Tests add: a crash report carries no
  sleep key/value; repo day files have no "sleep"; `FROZEN_V6_SHA256` unchanged; Diagnostics and widgets never read sleep keys.
- **A-16** (T627, FR-W32; G12-16, S3) Sleep read: each foreground after 05:00, at most once per 30 min, until a night is found for
  the day; then stop for that day.
- **A-17** (T621, FR-W06; G12-17, S3) Explicit HC constants per G12-17 ("calisthenics with weights"/"CrossFit-like" dropped;
  `CALISTHENICS` → HOME). An app test checks the `:core` ints against `ExerciseSessionRecord.EXERCISE_TYPE_*`.
- **A-18** (T621, FR-W05; G12-18, S3) Sessions over 600 min are skipped. The Movement row shows the start time from `createdAt`.
- **A-19** (T629, T630, SC-W5, F69 G1; G12-19, S3) SC-W5 = the 1.9.1 path measured in the T629 pin minus at least one tap,
  ≤ 3 including save (numbers written into SC-W5). The tray edit = 1 tap from the expanded tray.
- **A-20** (T629, FR-W50; G12-20, S3) Group label: Claude → „מ-Claude“; `copiedFromId` → „הועתק“ (or „כמו אתמול“ only if it can
  be told apart without new data); a My-foods meal → its name; otherwise the time only.
- **A-21** (copy.md, T624–T631; G12-21, S3) Add he+en strings: workouts/sleep denied; generic HC unavailable / needs update; ✕ „הסתר“
  on the watch link; TalkBack without distance + minutes `<plurals>`; „ערוך“; start-over confirm/cancel; group-label names.
  Reuse instead of adding: `settings_health` retitled „בריאות ושעון“ / "Health & watch" (no `health_title`); `change_deleted` /
  `change_moved(_many)` (no `bar_item_deleted` / `bar_items_moved`); `editor_whole_entry` as `<plurals>`.
- **A-22** (T626, FR-W14; G12-22, S3) The reminder-time import runs in `MovementAlarms.post()` for WORKOUT, WORKOUT_LATER and
  NUDGE (`withTimeoutOrNull(5_000)` + `runCatching`), never in `inputs()`.
- **A-23** (T631, FR-W71, F70 R1; G12-23, S3) „התחל מחדש“ continues to the normal first-run restore offer (Constitution I) and never
  confirms the `DataIntegrity` guard by itself; F70 R1 checks both.
- **A-24** (T633, F66; G12-24, S3) Pin F66 M3 (a watch run imported, then the same run typed → both count) and F66 R3 (a typed
  run deleted → the skipped watch session imports next run); log both in `ops/questions.md` 012 as assumed.
- **A-25** (T635; G12-25, S4) D-95…D-98 and R67…R71 already exist: change their status to shipped; add no new rows.
- **A-26** (qa-flows header; G12-26, S4) [D] test data comes from Health Connect Toolbox or a second app on a test account.
- **A-27** (T632, FR-W72; G12-27, S4) `restore-safety/` is already excluded (1.9.1). T632 adds `corrupt/` to both XML files +
  an XML test for both.
- **A-28** (T632, FR-W73; G12-28, S4) `preserveExisting` reads the bytes once, inspects them and writes those same bytes; the test
  makes a second read return null.
- **A-29** (F66; G12-29, S4) Add F66 R4: after a Replace restore, deleted watch sessions of the last 7 days may come back (the
  backup is the truth). No code.
- **A-30** (T623, T627; G12-30, S4) A small `HealthReader` interface for the two new readers, faked in tests;
  `HealthConnectWeights` is untouched — except the A-2 (d) refusal and an internal `WeightSource` test seam added in
  T633 (behaviour unchanged; questions #20, drift D12-10).
- **A-31** (T630, FR-W61; G12-31, S4) The door check is done (review › FR-W61): Food's "+" sheet keeps „ברקוד“, so Add food's
  „ברקוד“ method button is removed once the field icon exists.
- **A-32** (T630, FR-W60; G12-32, S4) A tray row of a single-item entry opens `ItemEditor`; one of a multi-item entry opens the
  entry editor; both return to the tray.

From the T634 reviews (`docs/reviews/2026-12-06_012-fresh-review.md`, `…_012-ponytail-review.md`,
`…_012-drift-report.md`), release-owner rulings 2026-12-06; binding:
- **A-33** (T634; fresh review R-2, R-8) Sleep: a known night under 6 h is read again (A-16's 30-min cadence) until
  14:00 — a partial night never locks in a false short-night line (`:core` `SleepLine.readAgain`). Workouts: the A-8 (d)
  re-issued-id match no longer compares the type (an imported run he edited to GYM still matches).
- **A-34** (T634; fresh review R-1, R-4, R-7, R-9, R-10, R-11) The recovery screen offers „שתף עותק לבדיקה“ only when
  the newest kept copy can be read and holds no medication data (module off, no live module row; questions #22), and
  asks `corrupt_share_confirm` first; a disabled restore says `corrupt_no_folder` or `corrupt_no_backup`. Settings'
  „אתמול בלילה“ names only today's night. „סרוק עוד“ never times out while TalkBack is on. Tray item rows are buttons.
  Day + time join through `day_and_time`.
