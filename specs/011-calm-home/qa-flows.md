# QA flows: calm home, safe changes (011), F60–F65

Method: `docs/qa-strategy.md`. Each flow runs in the seven shapes (good, bad, mixed, edge, interruption, recovery,
first-time). Input realism (D-48): real touches and gestures, per-keystroke typing, Hebrew and English, 200 % font,
TalkBack. Register every case in `qa_coverage.py` (planned → passed).

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| **F60 Scroll never deletes** | Scroll a day of 20 entries up and down | Fast diagonal flings at 30°, 45° and 60° over rows (Compose `swipe` with x+y) | Scroll while the change bar is visible | 360 dp, 200 %, RTL; a TalkBack scroll gesture | A call arrives mid-scroll | n/a | A stranger scrolls the Food area: no "delete" affordance appears on a gesture |
| **F61 Delete → see → undo → redo** | Editor „מחק“ → the bar names the item → „בטל“ → the row is back and highlighted → the effect verb „מחק שוב“ → gone again | „בטל“ after the row was edited elsewhere → „השתנה מאז“ path | Delete 3 in selection mode = 1 group, 1 sentence, one undo restores all 3 | Delete the last item of a meal with a pending photo; delete on a past day | Kill the process between delete and undo; rotate; switch tabs (the bar stays on every tab; history has it too) | Reopen the app → the history shows the delete → undo works | A stranger who deleted by mistake finds it again without help (SC-H6) |
| **F62 Undo an older change** | 5 changes, undo the 2nd from the sheet | Undo a group whose row was changed since | Undo an edit, then redo, then undo the earlier add | Undo across the 04:00 day start; undo a change from 29 days ago; a 31-day-old change is gone | Revert during a backup run (DataMutex) | After a restore the history starts empty with its line | — |
| **F63 Meal tray** | Search → add 4 items → „סיום“ → back where started; totals right | Back halfway: items stay saved; the tray ✕ removes one with Undo | Mix search, a usual "+" and quick calories in one tray | 20 items; 0 kcal items; a Claude import mid-flow | Process death inside the add graph: the tray rebuilds from the DB | Restart the flow → the tray shows today's items for that meal | A stranger logs a 3-item lunch in ≤ 9 taps |
| **F64 Outside sources are journaled** | Notification „נלקח“, quick drink, weigh-in reply, Claude outbox, Health Connect weight each appear with their source | A duplicate notification tap → one group (idempotent) | A drink from a notification + one in-app, undo each separately | Module off: med changes are hidden from the sheet but still revertible after on | The receiver runs while the app is closed | Undo a notification change from the app | — |
| **F65 New home + navigation** | Home: hero + cards; each card opens its area; quick actions within their tap budgets | Deep link "log lunch" → Food › lunch | Med module on/off: the card appears/disappears (P13) | Past day on home = read-only summary | Predictive back from each area; process death in an area | The "what moved" card shows once, never again | A stranger finds yesterday's lunch and the water history |

## Regression pins (before anything moves, SC-H4)
For each row of the spec's function table: one UI test on 1.8 that records the path and tap count. The same test is
then edited only in its navigation steps for 1.9, and asserts tap count ≤ old + 1.
