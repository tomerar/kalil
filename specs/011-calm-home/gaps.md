# Gaps: calm home, safe changes (011)

Evidence comes from `main` @ b54662e (1.8.0). Paths are under `android/app/src/main/kotlin/app/kalil/`.

| ID | Gap | Evidence | FR |
|---|---|---|---|
| G-1 | A swipe on a food row or drink row **deletes immediately**, using Material's default threshold. A slightly diagonal scroll triggers it. | `ui/components/EntryRow.kt:115-127` (`rememberSwipeToDismissBoxState()` with no threshold, `onDismiss → onDelete()`); `ui/today/WaterCard.kt:257-263` (same) | FR-H50, H51 |
| G-2 | Undo lives in a snackbar for **6 s**, then it is gone. A scrolling user doesn't see it, and it doesn't name the change clearly. | `ui/today/TodayEntries.kt:253-262`, `:346` (`UNDO_SNACKBAR_MILLIS = 6_000L`) | FR-H42 |
| G-3 | Undo is **in-memory and last-only**: `MutableSharedFlow<UndoEvent>(replay = 1)`. Killing the app loses it, and there is no way to undo an older change. | `food/UndoEvents.kt:147-148` | FR-H40, H41, H46 |
| G-4 | The 30-day trash exists but is **hidden**: Today header ⋮ and Settings. Nothing links to it after a delete, it covers deletes only (not edits or moves), and it has no redo. | `ui/today/TodayScreen.kt:845` (Header ⋮), `ui/settings/SettingsScreen.kt:418`, `ui/deleted/RecentlyDeletedViewModel.kt:48` | FR-H43, H44 |
| G-5 | Writes reach Room through many repositories and receivers. Undo data (`SideEffects`) exists only for food/water events that Today shows. Notification actions, Claude outbox imports and Health Connect weights are not undoable from the UI. | `food/UndoEvents.kt:1-60` (13 event kinds, used in 9 files); `notify/*Receiver.kt`; `sync/OutboxImporter.kt`; `health/HealthConnectWeights.kt` | FR-H40, H47 |
| G-6 | After saving one item, **10 routes pop back to Today**, so a multi-item meal bounces home between items. | `ui/KalilApp.kt` (10 × `popBackStack(TodayRoute, …)`, e.g. `:496-515`) | FR-H30…H32 |
| G-7 | Home is both the summary and the editor: meals with rows, chips, a gesture hint, coach marks, a spotlight, meal-move and story cards, a footer, plus 6 conditional banners. | `ui/today/TodayScreen.kt:837-1028` | FR-H01…H06 |
| G-8 | "Diary" is only a calendar that sends you **back to Today** to see a day. There is no separate place to edit a day. | `ui/diary/DiaryScreen.kt:47-53` | FR-H10, H21 |
| G-9 | There is a gesture hint teaching swipe-to-delete, so the risky gesture is actively encouraged. | `ui/today/TodayScreen.kt:971` (`GestureHint`) | FR-H50 |
| G-10 | The bottom bar is Today · Diary · Progress · Claude. Claude takes a top-level slot even for users without the Claude app (pre-launch review K-11). | `ui/navigation/Routes.kt:123-137`, `ui/KalilApp.kt:346-360` | FR-H10 |
| G-11 | Copy on the deleted screen promises "always restorable for 30 days", which is true, but the user can't find the screen when they need it. | `res/values-iw/strings.xml:454-461` | FR-H44 |
| G-12 | There is no record of **who** changed something: a notification, Claude, Health Connect or the user. The owner's "what happened?" can't be answered. | — (no journal) | FR-H47 |
