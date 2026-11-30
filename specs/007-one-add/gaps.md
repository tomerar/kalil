# 007 — Gaps: why logging still feels busy in 1.5.0 (audit, 2026-11-30)

Owner, 2026-11-30, with two phone screenshots (the "+" sheet and Add food searching „בננה", dark theme):
"נראה טוב עדיין ה-user friendly… תעשה מחשבה שנייה, מקצה שיפורים, איך לעשות את זה יותר טוב, גם אם אפשר לצמצם
לאחד כפתורים". The code works and passed QA. This audit covers what the owner sees: how many places, choices and
buttons it takes to log food. Every item has evidence (file:line, or a repo screenshot test).

## Inventory: every way to start logging food (1.5.0)

| # | Where | What it does | Evidence |
|---|---|---|---|
| E1 | Today hero card "ארוחת צהריים — צלם ב-Claude עכשיו" + button | Claude for the current meal | `TodayScreen.kt:1322-1338` (NextAction) |
| E2 | The meal header "+" | Add food with this meal chosen | `TodayScreen.kt:1751` (FAVORITE) |
| E3 | An empty meal row: „לא נרשם — צלם ב-Claude או הוסף" + a "צלם ב-Claude" link | Claude (manual on a past day) | `TodayScreen.kt:1741` |
| E4 | Under the current meal: „כמו אתמול", ≤ 3 usual chips (each with ⋮), „בא לי לנשנש" | One-tap logs, craving | `TodayScreen.kt:1799-1830`, screenshot `today_usual_chips` |
| E5 | The FAB "+" → sheet „מה לרשום?" with **9 rows** | 5 food routes + craving + water + weight + workout | `TodayScreen.kt:941-971`, owner screenshot 1 |
| E6 | Long-press on the FAB | Claude | `CaptureFab.kt` |
| E7 | Clipboard offer | Paste from Claude | `ClaudeClipboard.kt` |

So **the same action ("log lunch") has 4 visible doors on one screen** (E1, E2, E3, E5), and Claude alone has 4 (E1, E3,
E5, E6).

## Gaps

| ID | Gap | Evidence | Cost to the owner |
|---|---|---|---|
| G-01 | **The "+" sheet has 9 rows, 5 of them food**: „צלם ב-Claude", „הדבק מ-Claude", „מהאחרונים / חיפוש", „ברקוד", „הזנה ידנית". He has to choose *how* before *what*. | owner screenshot 1; `TodayScreen.kt:941` | Choice before every log (Hick's law); the label „מהאחרונים / חיפוש" undersells the new bank and usual-now |
| G-02 | **Add food repeats the sheet**: 5 large pills at the bottom (Claude, paste, barcode, manual, My foods), wrapped over 3 rows. They stay visible while he searches. | `AddFoodScreen.kt:223-243`; owner screenshot 2 | The result he wants („בננה") sits between a quick-calories field and 5 pills = the eye can't find it |
| G-03 | **Quick calories is a permanent field + a disabled „הוסף"** in the middle of the list | `AddFoodScreen.kt:222, 460-491` | Looks like a second search box; a disabled button reads as "something is wrong" |
| G-04 | **The meal chooser = 5 chips on 2 rows**, and it is repeated on Add food, on the amount step and on manual entry. „לפי השעה" doesn't say which meal it resolves to. | `AddFoodScreen.kt:497-512`; screenshots `add_food_usual`, `my_foods_amount`, `manual_entry` | 2 rows of chrome above the content on 3 screens; one more decision that is almost never needed (the time picks the meal) |
| G-05 | **Three lists on the empty screen**: „עכשיו בדרך כלל", „מועדפים", „אחרונים" — the same food can appear in two | screenshot `add_food_usual` | Long scroll; duplicates; "favorites vs usual vs recent" is our model, not his |
| G-06 | **Each usual row has two controls** (⋮ and +) while favorites/recents have one (+) | screenshot `add_food_usual` | Inconsistent rows; ⋮ only holds „אל תציע" |
| G-07 | **The amount step is a full screen** for a one-number decision; it repeats the meal chips; the title is the food name only | screenshot `my_foods_amount` | A screen change for a small edit; context (the list) disappears |
| G-08 | **Paste from Claude has two visible buttons** (sheet + Add food) although Kalil already detects a copied block (E7) | `ClaudeClipboard.kt`, `AddFoodScreen.kt:229` | A button that does nothing useful 95 % of the time |
| G-09 | **Water, weight and workout sit in the food sheet** though each already has its own Today card with a button (+250, „רשום") | owner screenshot 1; Today bento | Longer sheet; two doors for each |
| G-10 | **Manual entry** is a separate screen reached from 3 places, with the meal chips again and a favorites switch | screenshot `manual_entry` | When search finds nothing, he has to leave and retype the name |
| G-11 | Empty meal row says „לא נרשם — צלם ב-Claude או הוסף" + a Claude link, *and* the hero card says the same for the current meal | screenshot `today_usual_chips` | The same message twice on one screen |

## Checked and fine (keep)
- Search quality and speed (F34_E2 4.6 ms), bank grouping „שלך" → „בסיסי", the 006 suggestion logic, undo everywhere.
- Long-press FAB → Claude (fast path, P8), TalkBack action on the FAB.
- Today chips under the current meal (1 tap), „כמו אתמול".
- No schema/backup involvement: everything in 007 is UI.

## Out of scope
- Recognition itself (Claude app, D-52), the bank's content, the reminders.
