# 012 watch-and-finish — ponytail review (v1.9.2)

- Date: 2026-12-06
- Scope: `git diff 6ade5b0..HEAD` on `012-watch-and-finish` (HEAD 8997bc7): watch workouts, sleep line, Food item rows,
  add-flow details, corrupt-database protection, QA. Main code read in full; tests read only where a finding touches them.
- Method: ponytail `ponytail-review` skill (cloned from github.com/DietrichGebert/ponytail and followed by hand), lean
  section only: delete / reuse / yagni / merge. Read-only: no Gradle run, no code edited.
- Hard limits honoured: the constitution, tests, migrations, backups, validation, accessibility and i18n stay;
  ChangeWriter stays the one writer; schema 6 stays frozen. No finding removes a test or a safety check.
- Load assumed: one owner, one phone (README / product brief).

**What this change does:** 1.9.2 reads workouts and last night's sleep from the watch through Health Connect (one new
seam `HealthReader`, pure `:core` planners `WatchWorkouts`, `SleepNight`, `SleepLine`), shows a multi-item meal as item
rows in Food with an item editor, adds tray edit / scan-again / highlight to Add food, and moves a damaged database
aside (never deletes it) behind a recovery screen that blocks every writer.

No must-fix findings. The new code is mostly lean. The waste is in near-copies made while building two similar features
side by side (workouts and sleep; whole meals and item parts).

## Should fix

### PT-1 — Health Connect boilerplate copied into both watch readers (merge)
- Where: `android/app/src/main/kotlin/app/kalil/health/HealthConnectWorkouts.kt:48-66` and `:101-108`;
  `android/app/src/main/kotlin/app/kalil/health/HealthConnectSleep.kt:60-69` and `:153-163`.
- What: `available()`, `needsUpdate()`, `status()` are the same three lines in both classes; `grantedNow()` and the
  "catch everything except CancellationException, log the class, return a fallback" block appear three times
  (Sleep has it as `guarded`, Workouts writes it out twice).
- Fix: put `HealthReader.available()`, `HealthReader.needsUpdate()` and one `internal suspend fun <T> guarded(tag, msg,
  fallback, block)` next to the interface in `health/HealthReader.kt`; both classes call them.
- Why safe: identical behaviour; each caller keeps its own log text (Sleep's class-only log, A-15, stays class-only).
  `T623*`/`T627*` tests cover both paths.
- Effort: S. About −20 lines.

### PT-2 — Settings' workouts and sleep switches are twins (merge)
- Where: `android/app/src/main/kotlin/app/kalil/ui/settings/HealthSettings.kt:40` `WatchWorkoutsUi` and `:56`
  `WatchSleepUi` (same four fields `available, needsUpdate, on, denied`); the two `combine` blocks `:80-96` and
  `:98-113` (same grant check `flag && runCatching { granted() }`, same `denied || (flag && !granted)`);
  `WatchWorkoutsRows` `:290` and `WatchSleepRows` `:322` (same `LabeledSwitch` call, same denied `NoticeBanner`).
- Fix: one `HealthSwitchUi(available, needsUpdate, on, denied)` held inside each screen state (plus `last` /
  `lastMinutes`), one `healthSwitch(flag, denied, granted)` helper for the two flows, and one `HealthSwitchRows(title,
  sub, deniedText, ui, status, …)` composable; each feature passes only its own status line.
- Why safe: pure UI reshaping, same strings and tags; `T624WatchSettingsTest` and `WatchScreenshotTest` catch a drift.
- Effort: M. About −35 lines.

### PT-3 — `sleepTime()` re-writes FastingHero's `hm()` (reuse)
- Where: `android/app/src/main/kotlin/app/kalil/ui/settings/HealthSettings.kt:350` is the same
  `"%d:%02d".format(Locale.ROOT, m / 60, m % 60)` as `android/app/src/main/kotlin/app/kalil/ui/today/FastingHero.kt:180`
  `hm()`. `ui/today/SleepLineCard.kt` imports it from the settings package.
- Fix: one `hoursMinutes(minutes)` in `android/app/src/main/kotlin/app/kalil/ui/components/Format.kt` (beside `ltr` /
  `isolate`); FastingHero, Settings and the sleep line use it.
- Why safe: byte-identical output; also removes a today→settings import.
- Effort: S. About −6 lines.

### PT-4 — Two write paths for "whole meals" vs "parts" in Today's selection actions (merge)
- Where: `android/app/src/main/kotlin/app/kalil/ui/today/TodayViewModel.kt:638-639` (`deleteSelected`) and
  `:469-478` (`moveOrCopy`).
- What: `deleteParts` already treats a whole part (`itemIds == null`) as a meal delete and returns the same
  `UndoEvent.DeletedMany` as `softDeleteMany` (`data/repo/FoodRepository.kt:1141`). So in `deleteSelected` the
  `whole ? softDeleteMany : deleteParts` branch is dead weight → always `food.deleteParts(parts)`.
- For move/copy the branch is *not* yet removable: `moveParts` / `copyParts` skip a part whose `chosen` is empty, so an
  itemless meal (a selected photo waiting for review) moves with `move()` (`FoodRepository.kt:956`) but would be skipped
  by `moveParts`. Fix there first: treat `part.itemIds == null` as the whole meal in `moveParts` (as `deleteParts`
  already does), then drop the VM branch and let `move(ids, target)` delegate to `moveParts(ids.map(::EntryPart),
  target)` exactly as `moveItem` already does. Add one test: select a waiting photo + an item row → Move → both move.
- Why safe: one journaled writer path instead of two for the same intent; Undo event types unchanged.
- Effort: S (delete) / M (move, copy). About −10 lines in the VM, −10 in the repository.

### PT-5 — Selection computed twice before `takeSelection()` (delete)
- Where: `TodayViewModel.kt:635-636` and `:648-649`: `partsOf(picked.value.ids intersect dayIds())` then
  `takeSelection()`, which returns exactly `picked.value.ids intersect dayIds()` (`:630`).
- Fix: `val parts = partsOf(takeSelection().ifEmpty { return@launch })`.
- Why safe: same set, same clear; one less read of `state.value` between the two.
- Effort: S. −2 lines.

### PT-6 — "every id a row can be selected by" written three times (reuse)
- Where: private `EntryUi.knownIds()` at `TodayViewModel.kt:628`; re-implemented inline in `partsOf`'s `known` set
  and in `android/app/src/main/kotlin/app/kalil/ui/food/FoodSelection.kt:106`
  (`e.id in selection || e.items.any { it.id in selection }`).
- Fix: make it a property `val knownIds` on `EntryUi` next to `rowIds` (`TodayViewModel.kt:95`) and use it in all three.
- Why safe: same set; keeps the A-9 "rows keyed by id" rule in one place.
- Effort: S. About −4 lines.

### PT-7 — Item scale math copied from the meal scale (merge)
- Where: `android/app/src/main/kotlin/app/kalil/ui/edit/EditEntryViewModel.kt:392-399` (`scale`) and `:412-423`
  (`scaleItem`) repeat `multiply → amountOf → rebased(...).copy(amount, values.withNumbers)`. The item chips in
  `ui/edit/EditEntrySheet.kt` `ItemFields` (`:250-265`) rebuild the `AssistChip` of `ScaleChips` (`:355-378`).
- Fix: `private fun EditItem.scaledFrom(base: EditItem, factor: Double): EditItem` used by both; one private
  `ScaleChip(label, cd, onClick)` used by both chip rows.
- Why safe: the only difference (scale from the logged item vs the current one) stays in the caller.
- Effort: S. About −10 lines.

### PT-8 — "hide Movement's watch link after connecting" in two view models (merge + delete)
- Where: `android/app/src/main/kotlin/app/kalil/ui/movement/MovementViewModel.kt:82-84` and
  `ui/settings/HealthSettings.kt:124-126`, the latter through a one-use wrapper `watchLinkHidden()` at `:135` whose
  name reads like a query but writes.
- Fix: at least inline the wrapper. Better: `HealthConnectWorkouts.onPermissionResult` hides the link itself when it
  turns on (inject `DeviceLocalStore` there), and both view models just call it.
- Why safe: same effect, one owner of the rule (FR-W02); covered by `T624WatchSettingsTest`.
- Effort: S. About −5 lines.

### PT-9 — Workout start time and the today/yesterday label formatted in three places (reuse)
- Where: `android/app/src/main/kotlin/app/kalil/ui/movement/WorkoutsCard.kt:109-111` and
  `ui/settings/HealthSettings.kt:364-383` (`whenText`) both format `createdAt` with `ofLocalizedTime(SHORT)` in a zone
  and wrap it in `ltr`; `whenText`'s today / yesterday / MEDIUM-date switch is the same as
  `ui/food/FoodDayScreen.kt:468` `dayLabel`.
- Fix: `startTimeText(createdAt, zone)` and `dayLabel(day, today)` in `ui/components/`; the three callers use them.
- Why safe: same strings and formatters; `WatchScreenshotTest` / `FoodScreenshotTest` catch a drift.
- Effort: M. About −15 lines.

## Nice to have

### PT-10 — `"kalil.db"` literal twice in the corrupt package (reuse)
- Where: `android/app/src/main/kotlin/app/kalil/data/corrupt/CorruptRecovery.kt:102` (`DB`) and
  `data/corrupt/CorruptionState.kt:86` (`DB_NAME`).
- Fix: use `KalilDatabase.NAME` (`data/KalilDatabase.kt:133`). A rename of the database would otherwise silently break
  `newestCopy` and the share file.
- Effort: S. −2 lines.

### PT-11 — Sleep window and line-end hours duplicated outside `:core` (reuse)
- Where: `health/HealthConnectSleep.kt:168-169` (`18`, `14`) copy `core/.../health/SleepNight.kt:19-20`;
  `ui/today/SleepLineCard.kt:88` `SLEEP_LINE_END_HOUR = 14` copies `core/.../health/SleepLine.kt:14` `UNTIL_MINUTE`.
- Fix: make the `:core` constants public and read them (the read window keeps its own `minusDays(2)` widening).
- Why safe: the values are equal today; one place keeps the read window and the line's end from drifting apart.
- Effort: S.

### PT-12 — Redundant guard around `itemAmountText` (delete)
- Where: `android/app/src/main/kotlin/app/kalil/ui/food/FoodMeals.kt:265-271`.
- What: `if (item.qty != null || item.grams != null) itemAmountText(...) else null` — `itemAmountText`
  (`ui/components/ItemAmountText.kt:16`) already returns null when neither is known.
- Fix: `amount = itemAmountText(item.qty, item.unit, item.grams)`.
- Effort: S. −5 lines.

### PT-13 — `WorkoutEdit` fun interface with one implementation (yagni)
- Where: `ui/movement/MovementViewModel.kt:55-58` (`fun interface WorkoutEdit`), `:156-160` (`editWorkout` plus a
  `workoutEdit` val that only forwards to it).
- Fix: a plain function type (or a `typealias`) and pass `viewModel::editWorkout` (Kotlin coerces the returned `Job`
  to `Unit` for callable references). Drop the forwarding val.
- Effort: S. About −6 lines.

### PT-14 — `startAfterRecovery()` is only an alias (delete)
- Where: `android/app/src/main/kotlin/app/kalil/KalilApplication.kt:93-96`.
- Fix: make `start()` itself the internal entry point (it is already idempotent via `started`).
- Effort: S. −2 lines.

### PT-15 — Two read-only opens of the database file at cold start (merge)
- Where: `data/DatabaseVersionGuard.kt:14` `versionOnDisk` and `:29` `isDamaged` each open the file read-only
  (Application calls `isDamaged`, MainActivity then `isNewerThanApp`).
- Fix: one `probe()` returning the version or "damaged"; both callers read it.
- Effort: S. Small gain only; take it if the file is touched anyway.

## Checked and kept (not findings)
- `CorruptMover.Disk` interface: one real implementation, but it exists so tests can inject each failure of a
  data-safety sequence (`CorruptMoverTest`). Kept — safety check.
- `HealthConnectWeights.WeightSource` (`health/HealthConnectWeights.kt:56-67`) is a second test seam beside
  `HealthReader`; A-30 deliberately keeps weights out of `HealthReader`, so this is a recorded decision. Worth folding
  into `HealthReader` the next time weights change.
- `CorruptionState` guards in backup, sync, export and every importer; `SafeCallback`'s delegation; the
  `MovementAlarms` nullable `watch` default (keeps the older test constructors); `HealthRationale`; `TodaySamples` and
  all new tests — all needed.

Verdict: Ship. Lean: about −135 lines possible (PT-1…PT-15).
Not checked: no build or test run (read-only review); PT-4's move/copy part needs the extra test before the branch goes.

## Resolution (T634, 2026-12-06)
All applied in the code commit `117ee22` ("T634: review fixes — code"); behaviour unchanged except where noted.

| Id | Outcome |
|---|---|
| PT-1 | **fixed** — `HealthReader.available()/needsUpdate()` extensions + one `guarded(fallback, onError, block)` in `health/HealthReader.kt`; each reader keeps its own log line (sleep: class only, A-15). |
| PT-2 | **fixed** — `HealthSwitchUi` (interface both UIs implement, so test constructors stay), `switchState(...)` for the two flows, one `HealthSwitchRows` composable. |
| PT-3 | **fixed** — `hoursMinutes()` in `ui/components/Format.kt`; FastingHero, Settings and the sleep line use it (no today→settings import). |
| PT-4 | **fixed** — first `moveParts` takes an itemless part (a waiting photo) whole like `move()` (BUG-108, test first, red → green), then `move()` delegates to `moveParts`, and Today's delete/move/copy always use the parts path. |
| PT-5 | **fixed** — `partsOf(takeSelection()…)`. |
| PT-6 | **fixed** — `EntryUi.knownIds` property used by `dayIds`, `partsOf`, the selected-ids flow and `FoodSelection`. |
| PT-7 | **fixed** — `EditItem.scaledFrom(from, factor)` and one `ScaleChip`. |
| PT-8 | **fixed** — `HealthConnectWorkouts.onPermissionResult` hides Movement's link on a yes (DeviceLocalStore injected); both view models just call it; the wrapper is gone. Test T624 `FR-W02 PT-8…`. |
| PT-9 | **fixed** — `startTimeText`, `relativeDayLabel`, `mediumDate` in `ui/components/Format.kt` (Movement row, Settings, FoodDayScreen). |
| PT-10 | **fixed** — `KalilDatabase.NAME` in `CorruptRecovery` and `CorruptionState`. |
| PT-11 | **fixed** — `SleepNight.WINDOW_*_HOUR` and `SleepLine.UNTIL_MINUTE` public; the reader and the home tick read them. |
| PT-12 | **fixed** — the redundant guard around `itemAmountText` removed. |
| PT-13 | **fixed** — `WorkoutEdit` is a typealias; callers pass `viewModel::editWorkout`; the forwarding val is gone. |
| PT-14 | **fixed** — `start()` is the internal entry point; `startAfterRecovery` removed. |
| PT-15 | **fixed** — `DatabaseVersionGuard.probe()` (one open answers newer + damaged; `isDamaged` kept as its view). |
| Kept | `CorruptMover.Disk`, `WeightSource`, the guards, `SafeCallback`, `MovementAlarms`' nullable `watch`, `HealthRationale`, the tests — as the review said. |
