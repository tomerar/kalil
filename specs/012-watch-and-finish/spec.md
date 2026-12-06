# Spec: the watch fills in, plus the 1.9 leftovers (012) → v1.9.2

**Status:** Approved scope (owner 2026-12-05). Gates before code: 1.9.1 merged to `main`, then STEP 0 (Goldfish
review + Health Connect data check, tasks T620). Feature branch `012-watch-and-finish`.
**Inputs:** owner brainstorm 2026-12-05 (artifact „קליל 1.9.2: לפני ואחרי“), `ops/questions.md` (D11-06, D11-10,
[T593] A-25, the 1.9.1 "moved to 1.9.2" note), 011 ux-flows §13.5 + approved mockup 4, Health Connect docs.
**Version:** 1.9.2 · schema stays **6** · backup format stays **4** · no new table, no new column.

## Why
1. **The watch already knows.** The owner wears a Samsung watch. His runs, gym sessions and nights are recorded there,
   and he retypes the workouts by hand or not at all. Kalil reads steps and weight from Health Connect today
   (`HealthConnectSteps`, `HealthConnectWeights`), but not exercise sessions or sleep.
2. **Short nights drive snacking.** After a short night, hunger hormones rise and evening cravings grow. A single kind
   heads-up in the morning helps him plan a good snack instead of fighting the craving at 16:00.
3. **Three items were promised and moved twice** (1.9.0 → 1.9.1 → 1.9.2): item rows in Food (D11-06), four add-flow
   details (D11-10), and the corrupt-database protection (A-25, data safety).

## Principle P15 — the watch fills in, never decides (adds to P1–P14)
Data from a watch or another app only **fills in facts** the user would otherwise type (a workout happened, he slept
5 h). It never changes a target, a calorie number, a streak rule or a reminder rule by itself; it is never required
(everything works with it off — P13); it is marked where it came from („מהשעון“); and the user can edit or delete
anything it brought, for good (a deleted import never comes back).

## Scope
**In (5 items):**
- **W — Workouts from the watch** (Health Connect `ExerciseSessionRecord` + `DistanceRecord`), optional.
- **S — Last night's sleep** (`SleepSessionRecord`), optional; a gentle home line after a short night; nothing stored.
- **R — Item rows in Food** (D11-06; ux §13.5; mockup 4 of 011, already approved at T600).
- **A — Add-flow details** (D11-10): edit an item inside the tray, the barcode icon inside the search field,
  „סרוק עוד“ after a scan, a 2 s highlight of the new rows on „סיום“.
- **C — Corrupt-database protection** (A-25 remainder).

**Out — deliberately (ponytail review 2026-12-05):**
| Item | Why it is out |
|---|---|
| Calories burned (active or total) | Watches overestimate them by 20–90 %; „I earned it“ eating undoes the deficit; the adaptive TDEE (from the weight trend) already counts all movement, so adding them would count it twice. Never imported, never shown (D-97). |
| Heart rate, SpO2, blood pressure, stress | No decision in Kalil uses them. Medical-looking numbers with no action = noise and risk (P13). |
| Resting heart rate | Maybe later, only if a clear use appears (a trend in Progress). Not in 1.9.2. |
| A sleep chart, sleep score, sleep goal | Kalil is not a sleep app. One line on the morning that matters is enough (P1 calm). |
| Sleep to Claude or the data repo | Personal health data with no use there yet. Device-only (FR-W33). |
| Journaling the fast's hand actions (R10) and „אל תציע“ in the bar (R18) | The owner already answered **(a) keep as built** for both (2026-12-04). The 1.9.1 note that moved them to 1.9.2 is withdrawn. |
| The 1.8 day list under the calendar | Already opens from Food's 📅 since 1.9.0. Nothing to build. |
| A background sync worker for workouts/sleep | Reads happen when Kalil opens (like weight since 1.0) and once before a workout reminder (FR-W14). No new worker. |
| New exercise types in Kalil | The watch's ~80 types map onto Kalil's five (RUN, GYM, HOME, WALK, OTHER). No enum change, no schema change. |

## User stories
- **US-W1** As the owner, when I finish a run with my watch, Kalil shows it in Movement and counts it toward my week,
  without typing.
- **US-W2** As the owner, if I already typed the workout, the watch's copy does not double it.
- **US-W3** As the owner, if I delete a workout the watch brought, it stays deleted.
- **US-W4** As the owner, I don't get "time to work out" after the watch already recorded my workout.
- **US-S1** As the owner, after a short night Kalil tells me once, kindly, that cravings may be stronger today.
- **US-R1** As the owner, I see each food of a Claude meal as its own row and can fix one without opening the whole meal.
- **US-A1** As the owner, I fix an item's amount right in the tray, scan from the search field, scan several items in a
  row, and see what I just added.
- **US-C1** As any user, if the database file is ever damaged, Kalil never wipes it and offers a restore.

## Functional requirements

### W — Workouts from the watch
- **FR-W01** Settings › Health („בריאות ושעון“, the existing `HealthSettings` screen) gets a switch „אימונים מהשעון“
  under the weight switch. Off by default. Turning it on opens the Health Connect permission dialog for
  `READ_EXERCISE` + `READ_DISTANCE` (+ `READ_HEALTH_DATA_IN_BACKGROUND`, optional in the same dialog, FR-W14). Denied →
  the switch stays off with the existing "open Health Connect" path. Health Connect missing or outdated → the same
  update link as the weight switch (003 U-O-19).
- **FR-W02** Second way (P8): while the switch is off and Health Connect is available, Movement's workout section shows
  one text link „לחבר את השעון“ → the same permission flow. Hidden for good after it is turned on or dismissed (✕).
- **FR-W03** Import runs (a) when Kalil comes to the foreground (next to `healthWeights.importIfEnabled()`), (b) when
  the switch is turned on, (c) when the Movement area opens, (d) before a workout reminder fires (FR-W14). Window:
  the last 7 days. Every run is idempotent. *(A-7: (a) is built in `MainActivity.onStart`, at most one run per 10 min,
  not next to the weight import; A-22: (d) runs in `MovementAlarms.post()`.)*
- **FR-W04** One Kalil workout per Health Connect session: `id = "hc-" + metadata.id` (deterministic). The import is
  **insert-if-absent**: a row with that id that exists — live, edited or deleted (tombstone) — is never overwritten or
  revived. So an edit by the user wins, and a delete is final (US-W3). Tombstones are kept (D-42).
- **FR-W05** Fields: `logicalDay` from the session's **start** with the 04:00 day rule (same as every entry);
  `durationMin` = (end − start) rounded down to minutes, minus pauses when the record has them (segments of type
  pause/rest are subtracted; otherwise the full span); `type` from the mapping (FR-W06); `distanceM` = the
  `DistanceRecord` total inside the session window, only for RUN and WALK, else null; `source = HEALTH_CONNECT`;
  `note` = the session title when the watch gave one, else null.
- **FR-W06** Type mapping in `:core` (`WatchWorkouts.typeOf(exerciseType: Int)`), a table test-first:
  running, treadmill → RUN · walking, hiking → WALK · strength, weightlifting, calisthenics with weights,
  CrossFit-like (`EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING`) → GYM · yoga, pilates, stretching,
  calisthenics → HOME · everything else (cycling, swimming, tennis, other…) → OTHER. Unknown future constants → OTHER.
  *(A-17: built as explicit HC constants — "calisthenics with weights" and "CrossFit-like" dropped; `CALISTHENICS` →
  HOME, HIIT → GYM.)*
- **FR-W07** Too short to be a workout: sessions under **10 min** are skipped. **Walks under 30 min** are skipped too —
  they already count in walking minutes and steps (D-83), and an auto-detected 12-minute walk should not tick a planned
  workout. (Assumed thresholds, to confirm with the owner at the end — `ops/questions.md`.)
- **FR-W08** Duplicate of a typed workout (US-W2): a session is **not imported** when a live MANUAL workout exists on
  the same logical day with the same mapped type — the typed one wins (same rule as typed weight vs scale). Different
  type on the same day → imported (he may run and lift on one day). Rule in `:core` (`WatchWorkouts.plan(sessions,
  existing)`), test-first. *(A-24: typed wins only when the typed row is there first — a run typed after an import keeps
  both rows, and a deleted typed run lets the watch's copy in on the next import; F66 M3/R3, risks R68 residual.)*
- **FR-W09** Two sources writing the same session (e.g. Samsung Health and another app both export it): sessions that
  overlap ≥ 50 % of the shorter one and map to the same type are one workout — keep the longer, skip the rest. `:core`,
  test-first.
- **FR-W10** Every imported workout is written through `ChangeWriter` with `Source.HEALTH_CONNECT`, one journal group
  per import run, and appears in „שינויים“ as „מ-Health Connect“ (FR-H47, Round 5 Q1: not in the change bar).
- **FR-W11** An imported workout counts like a typed one everywhere it already counts: the weekly „X מתוך Y“, the move
  ring (`WorkoutStats.moveRing` workoutDone), the Movement area, Progress, Claude's `workoutsThisWeek`, the data repo
  export and backups (the row is an ordinary `workout_log` row; `source` is already in the entity and backup). No new
  calculation (P15).
- **FR-W12** UI: an imported workout row shows a small watch mark and „מהשעון“ after its duration (Movement, Progress,
  TalkBack: „ריצה, 32 דקות, 5.1 ק״מ, מהשעון“). Its editor is the ordinary workout editor (type, minutes, distance,
  delete). Editing keeps `source = HEALTH_CONNECT` (it is still from the watch) — the id keeps it from being re-imported.
- **FR-W13** Nothing about calories burned is read, stored or shown (D-97). Kalil never asks for
  `READ_ACTIVE_CALORIES_BURNED` / `READ_TOTAL_CALORIES_BURNED`.
- **FR-W14** Workout reminder without nagging (US-W4): before the planned-workout reminder and the 19:00 „עוד אפשר“
  nudge are posted, `MovementAlarms` runs the import once (FR-W03 d). If the read fails (no background permission,
  Health Connect busy), it posts as today — never blocks, never crashes. The read has a 5 s timeout.
- **FR-W15** Turning the switch off stops future imports; workouts already imported stay (they are his data). The
  Settings row says so under the switch: „מה שכבר נכנס נשאר“.
- **FR-W16** Closed day (D-94): workouts are not food — an import into a closed day is allowed and does not ask.

### S — Last night's sleep
- **FR-W30** Settings › Health gets a switch „שינה“. Off by default. Turning it on asks `READ_SLEEP` (one dialog).
  Under the switch, a status line shows the last night read: „אתמול בלילה: ‎6:40‎“ or „עוד אין לילה מהשעון“ — so he can
  see it works even after good nights.
- **FR-W31** The night of logical day D = the union of every `SleepSessionRecord` that **ends** between D−1 18:00 and
  D 14:00 (local), overlapping sessions merged (no double count from two apps), minus stages of type awake /
  awake-in-bed / out-of-bed when stages exist. Result in minutes, or "unknown" when there is no session or the total
  is under 60 min (a nap, or a watch taken off). Pure `:core` `SleepNight.of(...)`, test-first (DST night included).
- **FR-W32** Read on foreground only, at most once per logical day after 05:00 until a night is found (then not again
  that day). No background permission for sleep. *(A-16: at most once per 30 min after 05:00 until a night is found;
  A-33 (T634 R-2): a known night under 6 h is read again, every 30 min, until 14:00.)*
- **FR-W33** Sleep is **never stored in Room**, never in the backup file, the data repo, crash reports or Claude's
  context. `DeviceLocalStore` keeps only `{logicalDay, minutes}` of the last read night and `{logicalDay}` of the last
  dismissed line (device-only, like D-63 loop stats). A test asserts the backup JSON and the coach context carry no
  sleep field.
- **FR-W34** The home line (US-S1): when the night is known and **under 6 h 00 min** (assumed threshold, to confirm),
  home shows one quiet line under the header (below the backup banner when it shows — data safety first), from the
  read until 14:00:
  „ישנת ‎5:10‎ שעות. אחרי לילה קצר החשקים עלולים להיות חזקים יותר. כדאי להכין נשנוש טוב לאחר הצהריים.“ with ✕.
  ✕ hides it for that day. It never comes as a notification, never repeats the same day, never shows on a past day, and
  never says "only", "not enough" or a grade (Constitution IV). No question without a button (UX: a question needs an
  answer path), so the line is a statement + ✕.
- **FR-W35** The line changes nothing: no target, no calorie, no reminder time, no Claude message (P15).
- **FR-W36** Turning the sleep switch off clears the two `DeviceLocalStore` values.

### R — Item rows in Food (D11-06)
- **FR-W50** Food shows one row per **item** (ux §13.5; 011 mockup 4, approved at T600). A multi-item entry shows its
  items under one light group label („מ-Claude · 13:06“, „כמו אתמול · 08:10“); a single-item entry has no label.
- **FR-W51** *(Built: Food's one edit sheet, `EditEntrySheet` in item mode (`focusIndex`), not a separate
  `ItemEditor`; A-32 splits one-item and many-item meals.)* Tap an item → the shared `ItemEditor` for that item (units, ×½ ×1 ×2 kept), with the link
  „כל הארוחה (‎4‎ פריטים)“ → the entry-level editor (time, meal, delete all). Saving an item edit is one journal group.
- **FR-W52** Selection mode selects **items**; delete / move / copy of selected items. Moving one item of a
  multi-item entry splits it into a new entry in the target meal (same time); the journal records it as one MOVE group
  and its revert re-joins it. Deleting the last item of an entry deletes the entry. All through `ChangeWriter`.
- **FR-W53** The change bar's sentences name items („נמחק: חומוס“, „הועברו 2 פריטים לערב“) — copy in copy.md.
- **FR-W54** TalkBack order: group label, then each item („חומוס, 180 קלוריות, מ-Claude“). 48 dp rows, 200 % font,
  RTL. Closed day (D-94): rows open read-only exactly as entry rows do today.
- **FR-W55** No change to how entries are stored (an entry with its items stays as in schema 6). Rows are a view.

### A — Add-flow details (D11-10)
- **FR-W60** *(Built per A-32: a one-item entry opens the item editor of the one edit sheet, a multi-item entry the
  meal editor.)* Tap an item in the meal tray → the same `ItemEditor` as a sheet; save returns to the tray (P11: one
  editor). Tray ✕ stays.
- **FR-W61** A barcode icon at the search field's trailing end (right in English, left in Hebrew), 48 dp, label „סריקת ברקוד“. The „ברקוד“ button under the list goes away **only if** another door
  to the scanner stays (007 "barcode three ways"; STEP 0 lists them) — P8 two ways, P11 one tool.
- **FR-W62** After a successful scan adds an item, the tray shows „סרוק עוד“ as its first action for 10 s → the
  scanner again. Multi-scan of a shopping bag without walking back.
- **FR-W63** „סיום“ returns to Food and highlights the rows just added for 2 s (the 011 highlight token; reduced
  motion → no animation, a static tint for 2 s).

### C — Corrupt-database protection (A-25)
- **FR-W70** Kalil's Room open helper never deletes a corrupt database. `onCorruption` (the framework default deletes
  the file) is replaced: the file and its `-wal`/`-shm` are **moved** to `files/corrupt/<timestamp>/` first; every such
  folder is kept, none is pruned (Amendment A-1, owner 2026-12-06).
- **FR-W71** *(A-3: the trigger is the marker `files/corrupt/PENDING` only — no "last good open" time. T634 R-1: the
  share shows only when the kept copy holds no medication data, and asks first; R-4: restore's reason says "no folder"
  or "no backup from before".)* On the next start, if `files/corrupt/` has a folder newer than the last good open, Kalil shows a recovery
  screen before anything else (reusing NewerDataScreen's layout and its D-93 FileProvider share):
  „לא הצלחנו לפתוח את הנתונים“ · „שחזר מהגיבוי האחרון“ (the existing restore flow, latest backup preselected) ·
  „שתף עותק לבדיקה“ · „התחל מחדש“ (with a second confirmation; the corrupt copy stays). Never onboarding silently.
- **FR-W72** `restore-safety/` is excluded from Android Auto Backup (`backup_rules.xml` and
  `data_extraction_rules.xml`), and so is `corrupt/` (A-27); every copy in both is kept, none is pruned (Amendment A-1).
- **FR-W73** `FolderBackupWriter.preserveExisting` reads `source` once (no check-then-read race).

## Tap budgets (P10)
| Action | Budget |
|---|---|
| Turn on watch workouts (Settings) | 2 taps + the system dialog |
| See a watch workout | 0 taps after opening Kalil (Movement shows it) |
| Delete a wrong watch workout | 2 (row → „מחק“), with Undo |
| Dismiss the sleep line | 1 |
| Fix one item of a Claude meal | 2 (row → editor field) — was 3 via the whole entry |
| Edit an item in the tray | 1 to open |
| Scan 3 items in a row | 1 + 1 + 1 („סרוק עוד“ each time) |

## Success criteria
- **SC-W1** A watch run appears in Movement within one app open, counts once, and never comes back after delete.
- **SC-W2** With every switch off, 1.9.2 behaves exactly as 1.9.1 (regression pins).
- **SC-W3** No sleep value exists in Room, the backup file, the repo export or the coach context (tests).
- **SC-W4** A corrupt-database fixture is never deleted, and the recovery screen restores the latest backup.
- **SC-W5** Fixing one item of a 4-item Claude meal takes 2 taps. Measured (A-19, T629): 1.9.1 = 4 taps (meal row → the
  item's amount field → type → „שמור“; `Pin191.SC_W5`); 1.9.2 = 3 taps including save (item row → type → „שמור“), the
  field focused on open — ≤ 3 and 1.9.1 − 1 (`T629FoodItemRowsTest`).

## Risks (to add to docs/risks.md)
| ID | Risk | Likelihood · Impact | Prevention |
|---|---|---|---|
| R67 | Samsung Health does not share exercise or sleep to Health Connect on the owner's phone → the switches do nothing | Medium · Minor | STEP 0 data check; honest status lines (FR-W30) and „עוד לא הגיעו אימונים מהשעון“; nothing else depends on it |
| R68 | A watch workout is counted twice (typed + watch, or two apps) | Medium · Major | FR-W08, FR-W09 in `:core`, test-first; F66 B/M cases |
| R69 | A deleted watch workout comes back on the next open | Medium · Major | Deterministic id + insert-if-absent over tombstones (FR-W04); F66 R1 |
| R70 | Sleep data leaks into backups, the repo or Claude | Low · Major | FR-W33 device-only + SC-W3 tests |
| R71 | The corruption handler itself loses the file (move fails half-way) | Low · Critical | Copy, fsync, then delete the original only after the copy's size matches; fixture test; never on the main thread |

## Decisions (to add to docs/decisions.md)
- **D-95** Workouts from the watch: Health Connect sessions become ordinary `workout_log` rows (`id = hc-<id>`,
  `source = HEALTH_CONNECT`), insert-if-absent, typed wins, under-10-min and under-30-min walks skipped, journaled,
  optional. No schema change.
- **D-96** Sleep is a one-line morning heads-up, never stored beyond the device-local last night, never a number in any
  calculation, never sent anywhere.
- **D-97** Calories burned from any watch are never imported or shown (rationale in the Out table).
- **D-98** P15 "the watch fills in, never decides".

## Clarifications
### 2026-12-05 (owner, brainstorm → approval)
- Workouts and sleep from the watch: **yes, in 1.9.2**. Calories burned: **no** (owner agreed with the reasons above).
  Spot heart rate, SpO2, blood pressure: no. Resting heart rate: maybe later.
- Scope 1.9.2 = the three leftovers (D11-06, D11-10, A-25) + workouts + sleep. "Professional, with ponytail and the UI/UX
  skills" — the Out table is the ponytail result.
- Builders never wait (CLAUDE.md): open points are taken as the recommended option and asked once at the end.
### Assumed, to confirm at the end (builder logs in `ops/questions.md`)
1. Minimum workout 10 min; walks under 30 min skipped (FR-W07).
2. Short night = under 6 h (FR-W34).
3. Typed wins on the same day + type (FR-W08).
4. Ask for background read with workouts (FR-W14) — optional in the dialog.
