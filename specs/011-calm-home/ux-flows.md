# UX flows: calm home, safe changes (011) → v1.9.0

Binding for every 011 screen, together with [spec.md](./spec.md) (FR-H…), [mockups.html](./mockups.html) (the look,
approved in T600), [copy.md](./copy.md) (every string), [data-model.md](./data-model.md) (the journal) and
design-system §P. It replaces `specs/001-mvp-core/ux-flows.md` §1 (information architecture), §2 (Today) and §4
(Diary). The other sections of that file stay.

Conventions:
- Tap counts start on the named screen and leave out typing.
- "Area" = Food, Water, Weight, Movement, Medication.
- Every screen is RTL in Hebrew (mirrored) and LTR in English.

---

## 1. Information architecture

```text
Bottom bar (always 4) ───────────────────────────────────────────────────────────────
  היום   Today      ← start destination; summary only (§2)
  אוכל   Food       ← the day's full food diary; editing lives here (§3)
  התקדמות Progress  ← unchanged from 1.8
  עוד    More       ← list screen (§8)
FAB "+": on Food only (owner decision, round 3). Tap = the add sheet (unchanged, D-68); long-press = Claude
(unchanged). On Today the Food card's „+ הוסף“ opens **Add food directly** (§13, owner round 4); the "+" sheet
stays on the Food FAB.
Change bar: a slim bar docked above the bottom bar on all 4 tabs and on area screens (§6).
Area screens (pushed, predictive back): Water (§4) · Weight (§5) · Movement · Medication (P13 gate).
Sheets: Today's changes (§7) · Status („דברים לראות“, §2.4) · Past days calendar (from Food).
Unchanged full-screen flows: Onboarding · Claude meal import · Review proposal · Barcode · Fasting · Settings.
```

Navigation rules:
- Tabs keep their own back stack (`saveState`/`restoreState`, as today).
- Back on an area screen returns to the screen it came from (Today or More). Back on a tab root returns to Today. Back
  on Today leaves the app.
- Predictive back (Android 14+) on every pushed screen and sheet; `android:enableOnBackInvokedCallback="true"`.
- The Claude tab is gone. Claude lives in More › „Claude“ (with the unread badge) and in the Food FAB long-press. The
  unread badge also shows on the More tab icon.
- The Diary tab is gone; its calendar opens from Food's 📅 (§3.2).

---

## 2. Today (home), a summary

### 2.1 Layout, top to bottom (first viewport on a 6.1" phone: items 1–4)
1. **Top bar:** „היום · יום ד׳“ (logical day) with ‹ › day switch; ⚙ Settings at the end.
2. **Hero card:** the calorie ring (calories in the outer ring, water in the inner ring, as in 1.8) + "1,070 kcal
   left of 2,100" + the protein line. A fasting split hero keeps its 1.8 behaviour. The pending-photos line stays
   under the hero (1.8).
3. **Next step card:** the 1.8 `NextActionHero`, unchanged rules (`TodayRules.nextAction`), one tonal button. The
   owner values these prompts; don't weaken them. When a meal is due: „כרגיל: <name> · kcal“ (1 tap) + „משהו אחר“
   (→ Add food). From 14:00 with no meal due: „בא לי לנשנש“ (the 1.8 craving flow). On a closed day see §14 (1.9.1).
4. **Area cards**, equal weight, fixed order: Food · Water · Weight · Movement · Medication (only when the module is
   on). See §2.2.
5. **Status line** (only when there is something): „2 דברים לראות ›“ → Status sheet (§2.4).
6. **Backup-broken banner** inline (data safety, P6), only when broken. Built as (drift D11-19): it is the first item
   on home, above the hero (owner question open in `ops/questions.md`).
7. **Day footer:** close the day / reopen (D-74, unchanged).
8. Bottom padding = the bottom stack height + 16 dp, so the change bar never covers the footer. No FAB on home.

### 2.2 Area card (one composable `AreaCard`)
`[icon tile] Title / one-line summary ............ [quick action pill]`

| Card | Summary (examples) | Quick action | Tap on the card |
|---|---|---|---|
| Food | „בוקר 410 · נשנוש 150 · צהריים —“ (logged meals only; "—" for a meal whose time has passed) | Always „+ הוסף“ → Add food (§13) for the current meal, search focused (the usual lives on the next-step card) | Food (§3), scrolled to the current meal |
| Water | „1.2 מתוך 2.5 ל׳“ | „+<last drink>“ like 1.8 (e.g. „+330“; round 5 Q2), one tap, journaled | Water (§4) |
| Weight | „מגמה 84.6 · ‎−0.4 השבוע“ / „עוד לא נשקלת היום“ | „שקילה“ → the weight dialog (as 1.8) | Weight (§5) |
| Movement | „32 דק׳ הליכה השבוע“ / today's workout | „+ אימון“ → the workout dialog | Movement area |
| Medication | „המנה של היום: עוד לא סומנה“ / „נלקחה 09:00“ | „נלקח“ when a dose is due (the 1.8 med card's due action) | Medication screen |
| | *Built (D11-04, 2026-12-04):* one `AreaCard` „התרופה שלי“; a tablet's „נלקח“ answers in 1 tap, an injection's opens the site sheet (1 → 2), an unmarked dose's „לקחתי“ opens the when-sheet with „לא לקחתי“ and the leaflet line. No ⋮, no inline chips, no own „בטל“ (the bar). Under the card stay the fluids line, the low-intake line and A-11's „איך אתה מרגיש?“; the week-4 summary offer and „מתי לפנות לעזרה“ are in the Medication area. | | |

Rules:
- A card never holds a list, never deletes, never has a ⋮.
- Hebrew numbers and units are bidi-isolated (P7).
- The quick-action pill is a real button (48 dp touch target), separate from the card's tap.
- In TalkBack the card reads as one node: "Food, 1,030 kilocalories, breakfast 410, snack 150. Button." The pill is a
  second node.

### 2.3 Past days on Today
‹ › switches the day. Past days show the same summary in read-only form: the quick actions are hidden and the
cards open their area on that day. The Food card's „+ הוסף“ stays and adds to the shown day, as the 1.8 FAB did.
The 1.8 past-day card „הוסף ארוחה ליום הזה“ / "Add a meal to this day" (`past_day_add`, 008 E-10) stays as the
second way (P8); since F1-27 (1.9.1) it goes through the same capture as Add food and asks first on a closed day
(§14; drift D191-15).

### 2.4 Status sheet
It collects the 1.8 banners that are not data-safety: reminders blocked or limited, sync token rejected, keys prompt,
restore held, meal-move suggestion, weekly story, spotlight. Each row = one sentence + one action, the same copy and
action as the 1.8 banner. The status line counts the rows. Dismissing a row works the way the 1.8 banner's dismiss
did.

### 2.5 Removed from Today (moved, not deleted; the function table in spec.md)
Meal sections and rows, the drinks timeline, the gesture hint (deleted: it taught swipe-delete), the coach marks
about swiping, the per-entry ⋮, selection mode.

---

## 3. Food (the diary of one day)

### 3.1 Layout
- **Top bar:** „אוכל“ · 🕒 (Today's changes for this day) · 📅 (history calendar).
- **Day header:** „‹ אתמול   היום · 1,030 קק״ל   ›“. A horizontal swipe **on this header only** changes the day.
  Rows never react to horizontal swipes.
- **Meal sections** in time order (breakfast, snack(s), lunch, dinner, per the user's meal plan):
  - Header: meal name + total kcal (calorie colour) + „+ הוסף ל<meal>“.
  - Compact rows: name (one line, ellipsis) · amount (secondary) · kcal (end, tabular). A photo thumbnail (32 dp) at
    the start when the entry has a photo.
  - Inside the section, everything that 1.8 showed on Today's meal: usual chips, „צלם לאחר כך“, „כמו אתמול“, the
    skipped line + „לא אכלתי“, the waiting-photo badge, estimate rows. Same behaviour, same copy.
- **Day footer:** totals (kcal, protein, carbs, fat) + close the day.
- FAB (bottom-end, the only one in the app): tap = the add sheet for the current meal; long-press = Snap in Claude.

### 3.2 Interactions
| Gesture | Result |
|---|---|
| Tap a row | ItemEditor sheet (007): amount, meal, time, edit, „העתק ליום אחר“, **„מחק“** (text button in error colour, no dialog) |
| ⋮ on a row (kept, drift D11-20) | „ערוך“, „העבר“, „העתק“, „מחק“ (the 1.8 per-entry menu; `onDelete` is its „מחק“; on a closed day only „פתח מחדש כדי לערוך“ and „העתק להיום“, §14) |
| Long-press a row | Selection mode (004): a top bar with count, „העבר“, „העתק“, „מחק“ |
| Tap „+ הוסף ל<meal>“ | The add flow for that meal (§9) |
| Header swipe or ‹ › | Previous or next day |
| 📅 | History calendar sheet (the 1.8 Diary content). Tapping a day shows it in Food |
| 🕒 | Today's changes sheet, filtered to Food on this day (§7) |
| Vertical scroll, fling, diagonal fling | Scroll only; **never** deletes or reveals actions |

After „מחק“ (editor or selection): the editor closes, the row animates out (200 ms, "remove animations" respected),
and the change bar shows „נמחק: <name> · <kcal>“ (§6).

### 3.3 States
- **Empty day:** each meal section shows „עוד לא נרשם“ + its „+ הוסף“. No illustration wall.
- **Past day:** the same, fully editable (as Diary editing was in 1.8).
- **Loading:** skeleton rows for under 300 ms. Room is local, so there's no spinner.
- **Error:** none expected (local). ~~A write failure shows the change bar in error form: „לא נשמר — נסה שוב“ with
  „נסה שוב“.~~ Not built (drift D11-11, 2026-12-04): a local Room write that fails is a crash, reported by the 1.0.1
  crash report, not a state the bar can recover; `change_save_failed` / `change_try_again` dropped from copy.md.

---

## 4. Water area
- Top bar „שתייה“ · 🕒.
- Header: the day's total vs goal (bar), with ‹ › day switch.
- A quick row of the user's cups (the 1.8 cups, `settings.cups()`), each one tap = one drink, journaled.
- The drinks timeline (the 1.8 `WaterCard` rows) **without swipe**: tap → the drink editor (amount, drink type, time,
  „מחק“).
- „ערוך כוסות“ (the 1.8 cups editor) at the bottom.

## 5. Weight area
- The 1.8 weight content (trend chart, last weigh-ins).
- A row tap → edit, with „מחק“ (journaled).
- The „שקילה“ button.
- Health Connect weights show „מ-Health Connect“ and are journaled (§6 source).

## 6. The change bar (`ChangeBar`, design-system §P)

### 6.1 When it shows
After **any** journaled change made in the app (A-12: a change made in the background — a notification action, a
widget, a Health Connect sync — goes to „שינויים“ with its source and never replaces the bar). A Claude import is
made in the app, so it is an in-app change (source APP, drift D11-14). It sits above the bottom bar on all tabs and
area screens, under any open sheet.

### 6.2 Content (a docked bar, not a snackbar: design-system §P, design-research C1/C2)
`[icon] <sentence>` on one or two lines, then the actions row `[בטל] [שינויים (n)]  ✕`.
- The sentence comes from `summaryJson` + copy.md, e.g. „נמחק: יוגורט 3% · 150 קק״ל · מנשנוש“.
- In „שינויים“ an outside source adds a second line: „מהתראה“ / „מהווידג׳ט“ / „מ-Health Connect“. The sources
  `CLAUDE` and `SHORTCUT` exist in the enum (stored by name) but nothing produces them in 1.9 (D11-14).
- `n` = the number of change groups made on the shown logical day, not counting REVERT groups — so an undo never
  raises it (it leaves it unchanged; `ChangeGroups.count`, drift D11-22).

### 6.3 State machine
```text
HIDDEN ──change──▶ SHOWN(group g)
SHOWN(g) ──"בטל" ok──▶ SHOWN_REVERTED(r, reverts g)   [row scrolls into view + 2 s highlight]
SHOWN(g) ──"בטל", rows changed since──▶ SHOWN(g) as „<name> נערך אחרי זה, אז אי אפשר לבטל מכאן“ + „פתח“
SHOWN_REVERTED(r) ──effect verb („מחק שוב“ / „הוסף שוב“ / „החזר את השינוי“)──▶ SHOWN(g') (g' = revert of r)
any SHOWN* ──new change──▶ SHOWN(new)
any SHOWN* ──✕ / new logical day──▶ HIDDEN (dismissedAt written)   [a tab switch does NOT hide it]
any SHOWN* ──process death──▶ restored from the journal (latest undismissed group of today)
```
- **No timeout.** It never disappears on its own.
- A scroll doesn't hide it. The list gets bottom padding so the bar never covers the last row.
- TalkBack: a polite live region announces the sentence once. „בטל“ and the effect verb are buttons. While the bar shows, every Food row, meal header and area card has
  the TalkBack custom action „בטל: <sentence>“, and the bar has a `paneTitle`, and ✕ is labelled
  „סגור הודעה“.
- At 200 % font the sentence wraps to two lines (never truncated) and the actions wrap below.

## 7. Today's changes (sheet)
- Opens from: the bar's „שינויים (n)“; 🕒 in Food, Water, Weight, Movement and Medication (pre-filtered to that area);
  More › „שינויים“.
- Header: „שינויים היום“ + day chips („היום“, „אתמול“, „‹ עוד ימים“ → a 30-day list).
- Filters: „הכל“ · „רק מחיקות“ (this links to Recently deleted, §8). The area filter is the 🕒 entry point only
  (pre-filtered from each area); the sheet has no area chips (drift D11-12, 2026-12-04).
- Rows, newest first: `time · sentence (+ source line) · [בטל]` or, for a reverted group, „בוטל ב-12:42“ in secondary
  text on the original and the effect verb on the revert row (§13.7).
- „בטל“ on a row = `revert(group)`. On success the row updates in place, and the bar shows the revert. On
  `Changed` the row shows „<name> נערך אחרי זה, אז אי אפשר לבטל מכאן“ with „פתח“ (`change_changed_since`, D11-21).
- Empty: „אין שינויים ביום הזה“.
- After a restore: one info row at the top, „השחזור החליף את הנתונים — שינויים מלפני כן לא זמינים כאן“.
- Medication rows show only when the module is on (P13).

## 8. More
A plain list with icons, in this order:
1. Claude (unread badge; only once Claude is set up, 003 FR-E10)
2. Water
3. Weight
4. Movement
5. Medication (only when on)
6. „צום“ (the fasting screen; the hero keeps its fasting split)
7. „שינויים“ (the changes sheet)
8. „נמחקו לאחרונה“ (the 1.8 Recently deleted screen, kept: deletes made before 1.9 are only there; the sheet's
   „רק מחיקות“ filter links to it)
9. My foods (built label: „האוכל שלי“, owner question open — copy.md `more_my_foods`)
10. Settings
11. About

## 9. Add flow without bouncing (meal tray)
Entry points: the Food card's „+ הוסף“, a meal's „+ הוסף ל<meal>“, the next-step „משהו אחר“ and the "+" sheet's
„הוספת מזון“. All open **Add food** (007, laid out in §13), **scoped to a meal and day**, search focused. The table below
is superseded where §13 is more precise.

| Step | What the user sees |
|---|---|
| Open | Full screen with **no bottom navigation**: the tray takes that slot and shows the flow's last change with „בטל“ (design-research C3). Search field autofocused from every entry point (§13.1); tabs „הרגילים · אחרונים · המזונות שלי“; empty tray hidden |
| Tap "+" on a row | The item is logged immediately with its default portion (journaled). The "+" turns into ✓ for 1 s. The tray appears: „<meal>: 1 פריט · 200 קק״ל — סיום“ |
| Tap a row | The amount step (as 1.8). Saving returns **to this add screen**, the search clears and the tray updates |
| Search → result → save | Same: back to this screen |
| Quick calories, manual entry, barcode | Their 1.8 screens. Save returns here; the tray updates |
| Tray tap | It expands to the list of items added in this flow, each with ✕ (= a journaled delete with Undo in the bar) |
| „סיום“ / Back | Returns to where the flow started (Today or Food, scrolled to the meal, with a 2 s highlight on the new rows). Nothing is lost: every item was saved when added |
| Claude import, „כמו אתמול“ | Unchanged one-step flows (they already log a whole meal) |

Tap budget: a known food from Today = 1 (the next-step „כרגיל: <name>“), or 2 via the Food card („+ הוסף“ → "+"; the
item is saved at tap 2; „סיום“ only leaves). A 4-item meal with one amount change ≤ 7.

## 10. Notifications and deep links
| Source | 1.8 target | 1.9 target |
|---|---|---|
| Meal reminder (`ACTION_SNAP`) | Camera / Snap in Claude | unchanged |
| Meal reminder in-notification `LOG_FAVORITE` / `SAME_AS_YESTERDAY` | (in-notification write) | Same write, journaled with source NOTIFICATION (history only, Q1) |
| Review › „הזן ידנית“ (`editRequest`) | Today + editor | `FoodRoute(day)` + editor |
| Quick drink action | (in-app write) | Same write, journaled with source NOTIFICATION; shown in „שינויים“ with its source (Q1: never replaces the bar) |
| Weigh-in reply (`ACTION_WEIGHT`, inline RemoteInput) | (no app) | unchanged write, journaled NOTIFICATION |
| `OPEN_FEED` | Claude tab | More › Claude |
| `ACTION_SEND` (share into Kalil) | Claude import | unchanged |
| `OPEN_PROGRESS` | Progress | unchanged |
| `CloseDayPlanner.ACTION_OPEN` | Today + close-day sheet | unchanged |
| Close the day | Today footer | Today footer (unchanged) |
| Dose „נלקח“ | (write) | Journaled, source NOTIFICATION |
| Launcher shortcut „צלם ארוחה“ | Today + snap | unchanged |
| Widgets | Today | Today, or the tile's area |

## 11. First run after the update (H7)
A one-time card at the top of Today (above the hero):
„מסך „היום“ התחדש“ — „היומן המלא עבר ללשונית „אוכל“, ו-Claude עבר ל„עוד“. כבר שום דבר לא נמחק בגלילה, וכל מה
שתרשום אפשר לבטל 30 יום.“
Buttons: „הראה לי“ (a 3-step coach mark: Food card → Food tab → a demo change bar; built as three tips shown in place
of the card, naming each place in words — drift D11-19) and „הבנתי“. It is shown once
(a `DeviceLocalStore` flag) whenever the data is from before 1.9 (an in-place update or a restore, round 5 Q6) and is
never shown to an empty fresh install (a stranger has nothing to relearn).

## 12. Accessibility and RTL checklist (every screen above)
- 48 dp targets; 200 % font with nothing truncated in sentences or numbers; landscape scrolls.
- TalkBack order follows the visual order; area cards are one node plus the pill; custom actions on rows: „ערוך“,
  „מחק“.
- RTL: the ‹ › arrows mirror; numbers stay LTR inside isolates; the change bar's ✕ sits at the end side.
- Contrast AA in light and dark (data colours per design-system Part A §B).
- "Remove animations": no row slide or highlight pulse (a static tint instead).


## 13. Food entry in detail (binding; flow review 2026-12-03)
### 13.1 Add food (007 FR-M20 layout, kept)
- **Top bar:** ✕ is labelled „סיום“ (one exit name) · title „הוספת מזון · לצהריים ▾“ (the MealPicker, FR-M22/M23; changing
  it re-scopes the flow).
- **Search field:** placeholder „חפש מזון או הקלד קלוריות“ (FR-M10), a barcode icon at its end (opens the scanner; the
  result returns here). Autofocused from every entry point; the keyboard opens with the screen.
- **Before typing:** the Claude split row „צלם ב-Claude | הדבק“ (FR-M16) with the chip „צלם לאחר כך“ beside it; the section
  „עכשיו בדרך כלל“ (row 1 „כמו אתמול“ when yesterday had this meal, then the usual-now foods with their usual amount);
  the section „שלך“ (★ pinned, then recent). Every row: name · amount · kcal · "+" (48 dp).
- **While typing:** filter chips „הכל · שלך · ארוחות ומתכונים · בסיסי“; grouped results; a number-only query shows
  „רשום 350 קק״ל“ first (FR-M07); the last row is always „לא מצאת? הוסף „<text>“ ידנית“ (FR-M05).
- **The tray rides above the keyboard** (`imePadding`) once something was added.

### 13.2 Row actions and focus
- **"+"** logs the usual amount at once (journaled, own group). The "+" becomes ✓ and stays ✓ for this flow; a second
  "+" on the same row adds another portion and shows „×2“. Focus returns to the search, which clears; the keyboard
  stays up.
- **Tap the row** → the amount step (§13.3). „רשום“ returns here, same focus rule.
- **Barcode, manual entry, quick calories:** their 007 screens; „רשום“ returns **to Add food** (a scan started from the
  "+" sheet opens Add food underneath first, so it lands in the tray). After a scan the tray line offers „סרוק עוד“.

1.9.2 (owner brief 2026-12-05, drift D11-10): the barcode icon inside the search field (1.9.0 keeps „ברקוד“ as a list
method) and „סרוק עוד“ after a scan are not built yet. **Built in 1.9.2 (012 T630).**

### 13.3 Amount step (the 1.8 step, kept)
A sheet over Add food: the food name and source line; a large number field (focused, numeric keypad); unit chips
„ג׳ · מנות · יחידות“ (only those the food has); quick multipliers „×½ ×1 ×2“; live kcal + protein/carbs/fat;
„לארוחת צהריים ▾“; one filled button „רשום“. The tray stays visible under the sheet's edge.

### 13.4 The tray
- **Collapsed:** „צהריים: נוספו 2 · 450 קק״ל“ + „סיום“; line 2 = the last change of the flow with „בטל“ (or, after a
  quick-calories log, „נרשם 350 קק״ל · בטל · שמור לאוכל שלי“, FR-M15; the tray is not the change bar, so C2 doesn't
  apply). The meal's full total shows in the expanded tray („בצהריים עכשיו 650“).
- **Expanded (tap):** the items added in this flow, each with ✕ (a journaled delete; line 2 becomes „הוסר: <name> ·
  בטל“) and tap-to-edit (opens the ItemEditor). A polite live region announces „נוסף: <name>. צהריים: 2 פריטים“.
- **„סיום“ / Back:** returns to the origin: Today, Food (scrolled to the meal, new rows highlighted 2 s), or the
  close-the-day sheet when the flow started from its "+". Claude import returns to the screen it started from, with the
  bar there.

1.9.2 (owner brief 2026-12-05, drift D11-10): tap-to-edit inside the tray (1.9.0: ✕ only; items edit from Food) and the
2 s highlight of new rows on return to Food are not built yet. **Built in 1.9.2 (012 T630).**

### 13.5 Items and entries in Food
A Food row is an **item**. A multi-item entry (a Claude meal, a „כמו אתמול“ copy) shows its items as rows under one
light group label („מ-Claude · 13:06“). Tapping an item opens the ItemEditor for that item, with units and ×½ ×1 ×2
kept and a link „כל הארוחה (3 פריטים)“ for the entry-level edit (time, meal, delete all).
Deferred (drift D11-06, 2026-12-04): 1.9.0 shows one row per **entry** (a multi-item meal is one row, „· 4 פריטים“;
its tap opens the whole entry). Item rows wait for the owner's answer in `ops/questions.md` (safer option: 1.9.2,
with new screenshots); `entry_group_label` and `editor_whole_entry` come with them. **Built in 1.9.2 (012 T629).**

### 13.6 Past days and copying
On a past day each meal header in Food shows the text action „העתק להיום“ (one tap; it copies into the same meal today,
journaled as COPY; the bar says „הועתקו 2 פריטים להיום · לצהריים“). Selection mode stays for partial copies.

### 13.7 Changes sheet verbs and sentences
- Row actions name the effect: an added group „הסר“, a deleted group „החזר“, an edit „החזר ל-<old>“, a revert row the
  opposite verb („מחק שוב“, „הוסף שוב“). A reverted original shows „בוטל ב-HH:MM“ and no button.
- An original whose undo was itself undone (redone) shows neither a verb nor „בוטל ב-“: a group that was ever reverted
  has no action (F1-16, 1.9.1); the revert rows carry the actions.
- Edits show old and new: „עודכן: לחם מלא · 230 קק״ל (היה 180)“. Restores name the meal: „הוחזר לנשנוש: יוגורט 3%“.
- The count in „שינויים (n)“ counts the groups that are not REVERT groups, so an undo never raises it (it stays the
  same; drift D11-22, as built in `ChangeGroups.count`).
- Names: the 🕒 button is „שינויים“; the 📅 button is „ימים קודמים“. „נמחקו לאחרונה“ in More opens the 1.8 screen (pre-1.9 deletes); the sheet's „רק מחיקות“ filter links to it.

### 13.8 Focus after delete (TalkBack)
After a row disappears, focus moves to the next row, or to the meal header if the meal is now empty. When the editor
sheet closes, focus returns to the row's place. The day arrows are labelled „יום קודם“ / „יום הבא“; a disabled future
arrow is announced as disabled.

## 14. A closed day locks food (D-94, owner 2026-12-04)
- A day with a state (complete, partial, fasted) is closed for food. In the Food area each meal header shows no
  „+ הוסף“; the day shows one line „היום סגור ✓“ with the text button „פתח מחדש“ (one tap; journaled; „בטל“ in the bar).
  Rows open read-only: the editor has no „מחק“, no move/copy into the day, selection mode offers no delete/move.
- A closed day's meal ⋮ shows only „פתח מחדש כדי לערוך“ (reopens, journaled) and „העתק להיום“ (hidden when the closed
  day is today). There is no delete, edit or move on its rows until it is reopened (owner 2026-12-04, D11-08).
- Undo, redo („הוסף שוב“) and a restore from „נמחקו לאחרונה“ ask the same question when the day stays closed at the
  end of the revert; the undo of the close itself never asks (owner 2026-12-04, D11-03).
- The home Food card on a closed today shows the pill „היום סגור ✓ · פתח מחדש“ in place of „+ הוסף“ (one tap
  reopens, journaled, „בטל“ in the bar; `day_locked_pill`, drift D11-15). The next-step usual and „משהו אחר“ ask
  first: „‹יום› סגור. לפתוח אותו ולהוסיף?“ (F1-37, 1.9.1: the question always names its day, e.g. „יום שבת · 7.11
  סגור. לפתוח אותו ולהוסיף?“) → „פתח והוסף“ (reopen, journaled, then the add flow) · „ביטול“ (nothing changes).
- The same question for food from outside: a Claude import (the block stays importable on „ביטול“), „צלם לאחר כך“ and
  the launcher shortcut (no photo taken on „ביטול“), the widget and notification food actions, „העתק להיום“ and a
  move/copy into the closed day. A notification or widget action writes nothing in the background; its question
  shows the next time Kalil opens **while the phone still keeps it in memory**, else he taps the action again
  (owner (a) 2026-12-04, drift D11-16).
- Plain water, weight and movement are never locked; a drink with calories locks like food (owner 2026-12-04). A
  widget or tile cup with calories on a closed day writes nothing and posts „היום סגור, אז המשקה לא נשמר…“
  (`drink_not_saved_day_closed`); its tap opens Kalil (1.9.1, F1-61, drift D191-03).
- The next-step card on a closed day (`TodayRules`, 1.9.1 F1-62, drift D191-10): no meal ask („כרגיל“, „רשום
  <ארוחה>“, „בא לי לנשנש“) and no fasting heads-up (both invite eating); the life-mode suggestion stays. Questions
  2026-12-05 #11 (option (b) would keep the fasting-window heads-up).
- Reopen, then add, then close again works as in 008; undoing the close or the reopen goes through the bar.
