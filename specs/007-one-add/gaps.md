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

## Round 2 (2026-11-30): overlaps, after the owner rejected "one door"
Code audit of every logging tool. Overlaps proven from the code:
- **O-1, manual entry has no search.** The name field is plain text (`ManualEntryScreen.kt:156`), while Add food
  (`AddFoodViewModel.kt:149`) and the ingredient picker (`MyFoodEditViewModel.kt:211`) do search.
- **O-2, quick calories duplicates a kcal-only manual entry.** One is in Add food only (`AddFoodScreen.kt:222`), the
  other is one tap from the FAB.
- **O-3, four ways to save, through two writers.**
  - Manual „שמור כמועדף“ goes through `LibraryWrites.favorite` (`LibraryRepository.kt:218`). It matches **any** live
    row by name and overwrites its values, basis and origin. That includes a bank-promoted or learned row. **Bug
    (S2, library values silently replaced); fix in 007 M3.**
  - Selection „שמור כארוחה“ and My foods „ארוחה“ go through `saveMeal` (`:493`, meals only).
  - The star (`MyFoodsViewModel.kt:173`) is a third, separate "favorite".
- **O-4, two searches over his library.** My foods covers his rows only (`MyFoodsViewModel.kt:248`); Add food covers his
  rows plus the bank.
- **O-5, Claude.**
  - Five doors into "meal from Claude": share, paste (FAB / Add food / Settings), the clipboard banner, and two dialogs.
  - "Snap" has 9 entry points.
  - Snap and Paste are shown together, as two buttons for one round trip.
- **O-6, the same job on different rules.**
  - Favorites, recents and usual now are separate lists.
  - The craving sheet uses favorites filtered by kcal left (`TodayViewModel.kt:246`).
  - The notification uses the most-logged favorite (`MealQuickLog.kt`).
- **O-7, the meal chooser.** It appears on 7 screens, built 3 ways, and is asked twice in Add food → amount.
- **O-8, barcode.**
  - A found product uses its own form, not the amount step, even when the product is already in his library
    (`BarcodeViewModel.kt:97`).
  - Not found offers only "create from label" or scan again.
- **O-9, item editing is built four times.** ManualItemCard, Review's ItemEditDialog, PartCard, and the barcode
  fields.
- **O-10, „הזנה ידנית“ leads to two different places.** On Review it keeps the items (`KalilApp.kt:482`); on the
  Claude problem screen it opens a blank form (`:503`).
- **O-11, five ways to repeat food.** Some share `copyOnce` under different keys.
- **O-12, the meal "+" and „מהאחרונים / חיפוש“ do the same thing.** The empty meal's main button goes to Claude
  instead.

**Names:** „האוכל שלי“ / „המאכלים שלך“ / „מאכל“ / „מזון“; „הזנה ידנית“ / „ידני“ / „הוספה ידנית“;
„בא לי לנשנש“ / „מתחשק לך לנשנש?“ / „בא לך לנשנש?“; „רשום“ / „שמור“ / „הוסף“ / „שמור ורשום“; and `barcode_offline`
promises a form below it that the not-found state does not have.

## G → FR map (A-30)
| Gap | Where 1.6.0 answers it |
|---|---|
| G-01 the "+" sheet's 9 rows | M4 (Snap \| Paste is one row: 8 rows) and FR-M28 („הוספת מזון“ replaces „מהאחרונים / חיפוש“) |
| G-02 Add food repeats the sheet | M4 / T524: one Claude split row, barcode, „הזנה ידנית“, „האוכל שלי“ |
| G-03 the permanent quick-calories field | M2: calories are typed in the search („רשום N קק״ל“) |
| G-04 the meal chooser | M6: one MealPicker, one row of 4, no „לפי השעה“ |
| G-05 three lists | FR-M20: „עכשיו בדרך כלל“ then „שלך“, nothing twice |
| G-06 ⋮ only on usual rows | kept: ⋮ holds „אל תציע“, which only means something for a suggestion (logged as an assumption) |
| G-07 the amount step repeats the meal | FR-M23: the amount step shows „לארוחת X ▾“ |
| G-08 two Paste buttons | M4: one trailing „הדבק“, highlighted after a Claude visit |
| G-09 water / weight / workout in the food sheet | kept by decision (owner: many buttons are fine when each has its job) |
| G-10 manual entry can't search | M1: the name field is the autocomplete; „לא מצאת?“ opens it with the name |
| G-11 the empty meal says the same as the hero card | deferred — logged in `ops/questions.md` |

