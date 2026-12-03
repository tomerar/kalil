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
(unchanged). On Today the Food card's „+ הוסף“ opens the same sheet.
Change bar: a slim bar docked above the bottom bar on all 4 tabs and on area screens (§6).
Area screens (pushed, predictive back): Water (§4) · Weight (§5) · Movement · Medication (P13 gate).
Sheets: Today's changes (§7) · Status ("things that need you", §2.4) · History calendar (from Food).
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
3. **Next step card:** the 1.8 `NextActionHero`, unchanged rules (`TodayRules.nextAction`), one button. The owner
   values these prompts; don't weaken them.
4. **Area cards**, equal weight, fixed order: Food · Water · Weight · Movement · Medication (only when the module is
   on). See §2.2.
5. **Status line** (only when there is something): „2 דברים מחכים לך ›“ → Status sheet (§2.4).
6. **Backup-broken banner** inline (data safety, P6), only when broken.
7. **Day footer:** close the day / reopen (D-74, unchanged).
8. Bottom padding = the bottom stack height + 16 dp, so the change bar never covers the footer. No FAB on home.

### 2.2 Area card (one composable `AreaCard`)
`[icon tile] Title / one-line summary ............ [quick action pill]`

| Card | Summary (examples) | Quick action | Tap on the card |
|---|---|---|---|
| Food | „בוקר 410 · ביניים 150 · צהריים —“ (logged meals only; "—" for a meal whose time has passed) | The usual-now chip for the current meal: „כרגיל · 540“ (one tap logs it, journaled); if none: „+ הוסף“ → the add sheet with the current meal | Food (§3), scrolled to the current meal |
| Water | „1.2 מתוך 2.5 ל׳“ | „+ כוס“ (default cup, one tap, journaled) | Water (§4) |
| Weight | „מגמה 84.6 · ‎−0.4 השבוע“ / „עוד לא נשקלת היום“ | „שקילה“ → the weight dialog (as 1.8) | Weight (§5) |
| Movement | „32 דק׳ הליכה השבוע“ / today's workout | „+ אימון“ → the workout dialog | Movement area |
| Medication | „המנה של היום: עוד לא סומנה“ / „נלקחה 09:00“ | „נלקח“ when a dose is due (the 1.8 med card's due action) | Medication screen |

Rules:
- A card never holds a list, never deletes, never has a ⋮.
- Hebrew numbers and units are bidi-isolated (P7).
- The quick-action pill is a real button (48 dp touch target), separate from the card's tap.
- In TalkBack the card reads as one node: "Food, 1,030 kilocalories, breakfast 410, snack 150. Button." The pill is a
  second node.

### 2.3 Past days on Today
‹ › switches the day. Past days show the same summary in read-only form: the quick actions are hidden and the
cards open their area on that day. The Food card's „+ הוסף“ stays and adds to the shown day, as the 1.8 FAB did.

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
- **Error:** none expected (local). A write failure shows the change bar in error form: „לא נשמר — נסה שוב“ with
  „נסה שוב“.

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
After **any** journaled change by the user or by an outside source while the app is open (notification action,
Claude import, Health Connect). It sits above the bottom bar on all tabs and area screens, under any open sheet.

### 6.2 Content (a docked bar, not a snackbar: design-system §P, design-research C1/C2)
`[icon] <sentence>` on one or two lines, then the actions row `[בטל] [שינויים (n)]  ✕`.
- The sentence comes from `summaryJson` + copy.md, e.g. „נמחק: יוגורט 3% · 150 קק״ל · מביניים“.
- An outside source adds a second line: „מהתראה“ / „מ-Claude“ / „מ-Health Connect“.
- `n` = the number of change groups on the shown logical day.

### 6.3 State machine
```text
HIDDEN ──change──▶ SHOWN(group g)
SHOWN(g) ──"בטל" ok──▶ SHOWN_REVERTED(r, reverts g)   [row scrolls into view + 2 s highlight]
SHOWN(g) ──"בטל", rows changed since──▶ SHOWN(g) + inline „השתנה מאז — פתח לעריכה“ (tap → editor)
SHOWN_REVERTED(r) ──"בצע שוב"──▶ SHOWN(g') (g' = revert of r)
any SHOWN* ──new change──▶ SHOWN(new)
any SHOWN* ──✕ / tab switch / new logical day──▶ HIDDEN (dismissedAt written)
any SHOWN* ──process death──▶ restored from the journal (latest undismissed group of today)
```
- **No timeout.** It never disappears on its own.
- A scroll doesn't hide it. The list gets bottom padding so the bar never covers the last row.
- TalkBack: a polite live region announces the sentence once. „בטל“ and „בצע שוב“ are buttons, and ✕ is labelled
  „סגור הודעה“.
- At 200 % font the sentence wraps to two lines (never truncated) and the actions wrap below.

## 7. Today's changes (sheet)
- Opens from: the bar's „שינויים (n)“; 🕒 in Food, Water, Weight, Movement and Medication (pre-filtered to that area);
  More › „שינויים אחרונים“.
- Header: „שינויים היום“ + day chips („היום“, „אתמול“, „‹ עוד ימים“ → a 30-day list).
- Filters: „הכל“ · „רק מחיקות“ (this replaces Recently deleted) · area (when not pre-filtered).
- Rows, newest first: `time · sentence (+ source line) · [בטל]` or, for a reverted group, „בוטל ב-12:42“ in secondary
  text on the original and „[בצע שוב]“ on the revert row.
- „בטל“ on a row = `revert(group)`. On success the row updates in place, and the bar shows the revert. On
  `Changed` the row shows „השתנה מאז — פתח לעריכה“.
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
6. „שינויים אחרונים“
7. „נמחקו לאחרונה“ (opens the changes sheet with „רק מחיקות“)
8. My foods
9. Settings
10. About

## 9. Add flow without bouncing (meal tray)
Entry points: the Food FAB, the Food card's „+ הוסף“, and a meal's „+ הוסף ל<meal>“. All open the existing add screen
(search + tabs: usual, recent, My foods), **scoped to a meal and day**.

| Step | What the user sees |
|---|---|
| Open | Full screen with **no bottom navigation**: the tray takes that slot and shows the flow's last change with „בטל“ (design-research C3). Search field focused only when opened by the FAB; tabs „הרגילים · אחרונים · המזונות שלי“; empty tray hidden |
| Tap "+" on a row | The item is logged immediately with its default portion (journaled). The "+" turns into ✓ for 1 s. The tray appears: „<meal>: 1 פריט · 200 קק״ל — סיום“ |
| Tap a row | The amount step (as 1.8). Saving returns **to this add screen**, the search clears and the tray updates |
| Search → result → save | Same: back to this screen |
| Quick calories, manual entry, barcode | Their 1.8 screens. Save returns here; the tray updates |
| Tray tap | It expands to the list of items added in this flow, each with ✕ (= a journaled delete with Undo in the bar) |
| „סיום“ / Back | Returns to where the flow started (Today or Food, scrolled to the meal, with a 2 s highlight on the new rows). Nothing is lost: every item was saved when added |
| Claude import, „כמו אתמול“ | Unchanged one-step flows (they already log a whole meal) |

Tap budget: a known food from Today = 1 (the next-step „כרגיל“ chip), or 3 via the Food card („+ הוסף“ → "+" on a usual row → „סיום“; the
item is saved at tap 2). A 4-item meal ≤ 9.

## 10. Notifications and deep links
| Source | 1.8 target | 1.9 target |
|---|---|---|
| Meal reminder "log lunch" | Today (+ edit request) | Food › lunch section, with the add flow open when the action was „הוסף“ |
| Quick drink action | (in-app write) | Same write, journaled with source NOTIFICATION; the bar shows it when the app opens that day |
| Weigh-in reply | Today | Weight area |
| Close the day | Today footer | Today footer (unchanged) |
| Dose „נלקח“ | (write) | Journaled, source NOTIFICATION |
| Launcher shortcut „צלם ארוחה“ | Today + snap | unchanged |
| Widgets | Today | Today, or the tile's area |

## 11. First run after the update (H7)
A one-time card at the top of Today (above the hero):
„המסך הראשי התחדש: הרישום עבר ללשונית „אוכל“, ושום דבר לא נמחק בגלילה. כל שינוי אפשר לבטל.“
Buttons: „הראה לי“ (a 3-step coach mark: Food card → Food tab → a demo change bar) and „הבנתי“. It is shown once
(a `DeviceLocalStore` flag) and is never shown to a fresh install (a stranger has nothing to relearn).

## 12. Accessibility and RTL checklist (every screen above)
- 48 dp targets; 200 % font with nothing truncated in sentences or numbers; landscape scrolls.
- TalkBack order follows the visual order; area cards are one node plus the pill; custom actions on rows: „ערוך“,
  „מחק“.
- RTL: the ‹ › arrows mirror; numbers stay LTR inside isolates; the change bar's ✕ sits at the end side.
- Contrast AA in light and dark (data colours per design-system Part A §B).
- "Remove animations": no row slide or highlight pulse (a static tint instead).
