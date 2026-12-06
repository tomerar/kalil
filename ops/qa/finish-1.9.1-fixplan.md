# v1.9.1 finish — fix plan (Phase 2 findings, verified red → green)

Source: six fresh-context hunters (journal H1, closed day H2, food entry H3, home/nav H4, background H5, privacy H6),
2026-12-05. Each item is verified with a failing test first; "not reproduced" items are logged with the reason.
Commit id = `F1-xx`. Bug entries go to `ops/qa/bugs.md` (BUG-035 onward).

## Batch A — data and security (S1/S2)
| F1 | Hunt | What | Sev |
|---|---|---|---|
| 01 | H6-1 | `photoPath` from a restored backup/GitHub snapshot is not validated → path traversal (read+upload any app file; write anywhere under app data). Reject on restore, ignore at use: `^photos/\d{4}/\d{2}/[A-Za-z0-9-]+\.jpg$` + canonical path under `files/photos`. Also `GitHubRestore` `day.substring` crash on a malformed `logicalDay`. | S1 |
| 02 | H2-1 | „שמור לאחר כך“ / snap-now on a closed day: the photo is moved before the write; cancel orphans it. Keep the photo reachable (move after the write, or keep it pending). | S1 |
| 03 | H1-3 | `FoodRepository.undo`: a refused revert (`Changed`) falls back to `legacyUndo` and overwrites newer data / revives a fingerprint clash. Fall back only on `Missing`. | S2 |
| 04 | H1-1 | `ChangeJournalDao.latestGroupOf` picks a TOUCH group → „נמחקו לאחרונה“ restore reverts the wrong group. Only ROW-role groups. | S2 |
| 05 | H1-2 | Undo of a meal add is not refused after a later item was added to that meal (parent TOUCH not compared). | S2 |
| 06 | H2-2 | `ReviewProposalViewModel.confirm` stuck `saving=true` on a closed day (no finally). | S2 |
| 07 | H2-5b | `DayLockViewModel` re-run: an exception other than `DayClosedException` from the re-run crashes the app. | S2 |
| 08 | H1-5 | Revert racing a restore; pending day-lock asks and Undo events survive a restore. Read the group inside the transaction; drop asks/events on restore. | S3 |

## Batch B — broken flows (S2)
| F1 | Hunt | What |
|---|---|---|
| 09 | H4-1 | `MainActivity` request counters reset on recreate → the next weight / snap-shortcut / close-day intent is ignored. |
| 10 | H4-2 | Change bar `today` stale across 04:00 → shows and reverts yesterday's change. |
| 11 | H4-3 | After onboarding the graph start is the onboarding route → tab `popUpTo` ignored → tabs stack, old requests re-fire. |
| 12 | H3-1 | My foods / create-from-label in Add food opened on a past day log onto today (no `day` in the route). |
| 13 | H3-2 | Items saved on a step (manual, barcode, My foods, label, review) never reach the tray. |
| 14 | H5-1 | `SyncWorker` STATE run re-arms with REPLACE on its own unique name → cancels itself. |

## Batch C — wrong but usable (S3)
| F1 | Hunt | What |
|---|---|---|
| 15 | H1-4 | DELTA (library) groups never refused; a no-op revert is journaled as done. |
| 16 | H1-7 | Changes sheet offers a dead action after undo → redo → undo. |
| 17 | H1-9 | Medication snackbar Undo has no precondition (erases a later edit). |
| 18 | H2-3 | Claude round blocked on a PARTIAL day by a bookkeeping (`claudeRef`) stamp. |
| 19 | H2-4 | Rotation drops a pending in-app day-lock ask. |
| 20 | H2-5 | Screens without `instead` never learn the re-run result (edit sheet conflict, manual form, MyFoodEdit, moveCopy). |
| 21 | H2-6 | Claude accept from the notification / widget caloric cup on a closed day: the ask lives only in memory. |
| 22 | H2-7, H5-4 | Close-day notification actions use the tap-time day; `repeatYesterday` uses the load-time day. |
| 23 | H3-3 | Changing the meal mid-flow does not re-scope the tray. |
| 24 | H3-5 | Amount step / barcode allow kcal far above the per-item cap; manual macros not checked (FR-L53). |
| 25 | H3-9 | Closed day in create-from-label: product saved, log asks, a second Save gives a name clash „(2)“. |
| 26 | H4-4 | Two quick taps on an area card / ⚙ push the screen twice. |
| 27 | H4-6 | A past day on home has a second add button that opens Manual entry and skips the closed-day pre-ask (ux §2.3). |
| 28 | H5-2 | Micro-workout Done/Skip from the notification is not once per firing. |
| 29 | H5-3 | Undoing a Health Connect weight *update* is re-imported on the next sync. |
| 30 | H6-2 | `scripts/publish_release.py` (retired by D-92) still works and would steal Latest. |
| 31 | H6-4 | `files/restore-safety/` not excluded from Auto Backup; keep the newest 3 (010 A-25). |
| 32 | H3-7, H3-8 | AlreadySaved after a process death drops the next tap; a double „סיום“ lands on Today. |

## Batch D — polish (S4) and lean
| F1 | Hunt | What |
|---|---|---|
| 33 | H1-6 | Revert of a created `day_status` writes TEXT 'false' into `markedComplete`. |
| 34 | H1-8 | A no-op undo returns `Reverted`. |
| 35 | H3-4, H3-6, H3-10 | Search field vs results after process death; „שמור לאוכל שלי“ clears line 2 before the dialog; en "1,200" → 1.2; double „מחק“ emits twice. |
| 36 | H4-9, H4-10, H4-13 | Dialogs lost on rotation; `coach_next` copy; History `today` stale. |
| 37 | H2-8, H2-9 | Ask consumed with no write; tray „בטל“ line; dialog names the day; stale queued asks; DayLock KDoc. |
| 38 | H5-5, H1-11 | Prune and journal `at` on the wall clock (clock far ahead wipes the journal). |
| 39 | H6-3 | Gradle refuses the debug cert for a non-beta release (defense in depth). |
| 40 | ponytail | Dead 1.8 code with proof (DiaryRoute, …) — from the ponytail review. |

## Not bugs (by design, logged)
- H1-13 Auto Backup carries the DB incl. the journal — D-88, NC-3 (a).
- H5 notes: inexact alarms when exact denied (DR-07); meal ask in memory with the notification kept (documented);
  `Source.CLAUDE/SHORTCUT` unused (FR-H47); steps not journaled (data-model); 60 s gap per channel.
- H4-12 quick calories snackbar + bar — A-16 exception.
- H6-5 raw-DB export on the newer-data screen and crash logs in the backup folder — user-initiated / A-24.

## Assumed, to confirm (ops/questions.md)
- H4-5 the selected day is shared by home, Food and the areas (FR-H20); areas show the day in their header — kept.
- H4-7 the avatar menu stays on home (life mode has no other entry) and home's 📅 keeps the calendar (P8) — kept.

## F1-40 ponytail (Phase 1) — removal list, each with proof (grep in src/main → declaration only)
Verdict: ship; no Must fix. Do in this order:
- 40a **F03_B1 checks a dead banner rule**: repoint `F03BackupFlowTest` F03_B1 to `TodayUiState.backupBroken`
  (the real banner, counts a stale backup R06), then delete `ui/today/BackupStatusViewModel.kt`. Test kept.
- 40b Undo flows nobody collects: `MovementUndo`, `MovementViewModel.undo/undo()`, `TodayViewModel.mealMoveUndo/
  undoMealMove/mealMoveUndos` + strings `snack_workout_logged`, `snack_micro_logged`, `snack_meal_time_moved`
  (the bar undoes both through the journal; R3 "one Undo surface"). Trim `TodayT419FixesTest` 384–421 accordingly.
- 40c `TileDetailSheet`, `TileSheetActions`, the WEIGHT/WORKOUTS/MICRO branches of `DetailSheets.kt` (only STEPS is
  used, from `AreaScreens.kt`) + strings `weight_open_chart`, `weight_week_cd`, `workouts_week_cd`, `micro_week_cd`,
  `tile_workouts`; trim `T461DetailSheetsTest`, `ShellScreenshotTest` to steps.
- 40d `BentoGrid`, `WaterAnchorTile`, `cd_open_water`; `KalilLoadingIndicator` (ReviewV2.kt).
- 40e `DiaryRoute`; `DiaryScreen` title defaults to `food_calendar`; delete `nav_diary` (re-record its screenshots).
- 40f Repository helpers without callers: `FoodRepository.possibleDuplicateDrink`, `restoreWithDraft` (bypasses the
  journal), `WaterRepository.addOnce`, `WeightRepository.restoreWeight`, `LibraryRepository.revertSave`,
  `AlarmLedger.clearSnooze`, `BackupScheduler.runNow`+`NOW`, `SettingsStore.setTheme` (switch tests to the appearance
  setter); drop only the tests that test these helpers directly.
- 40g 29 unreferenced strings (both languages together): add_food_favorites, add_food_recents, add_food_search_all,
  add_row_added, close_day_round_failed, coming_soon, day_complete, day_complete_hint, drinks_add_last_short,
  drinks_more, edit_entry_title, med_card_due_cd, med_card_due_day_cd, med_form_suggestions, my_recipe_pick,
  my_recipe_search, quick_kcal, ring_water, snack_meal_time_moved, snack_micro_logged, snack_water_added,
  snack_water_removed, snack_workout_logged, sum_no_doses, tile_open_week, water_custom, water_empty, water_remove,
  water_sheet_title.
- 40h `EntryEvents` per-kind texts: first assert in `R3OneUndoSurfaceTest` that every emitted event has a groupId,
  then shrink to the quick-calories text.
- 40i (nice) one `formatDay`/`formatKg` in `ui/components/Format.kt`; `whats_new_items` "steps details on Today" →
  the Movement area. `TodayLayout.slots/columns` (core) left as is (test-first core change, low value).
Scan scripts: scratchpad tools/strings.py, members.py, unused.py.
