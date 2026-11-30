# 007 — One way to add (logging flow simplified)

**Status**: Draft, waiting for owner answers (Q-1…Q-4), then the EGM Goldfish review, then tasks · **Created**: 2026-11-30 ·
**Release**: v1.6.0 (UI only)

## Why
The owner, after a day on 1.5.0: "still not user friendly… reduce buttons, ideally to one". gaps.md counts:
- 4 visible doors to "log lunch" on Today;
- a 9-row "+" sheet;
- 5 repeated pills and an always-on quick-calories field in Add food;
- the meal chooser (5 chips) on 3 screens.

Research (research.md) shows the best apps use one "+" that opens a single search screen, with the other methods
attached to it and the meal taken from context.

## Principle (adds to P8–P10, never weakens them)
**P11 One door, smart inside.**
- One "+" leads to one Add screen.
- How to log (search, Claude, barcode, manual, quick calories) is chosen inside that screen, from the search bar.
- What to log comes first: usual foods, then his foods, then the bank.
- The meal is decided by the clock or by the meal's own "+", and is shown as one label that can be changed.

P8 still holds: every route keeps a visible way. Fast paths stay: FAB long-press → Claude, Today chips, „כמו אתמול",
Share → Kalil.

## The new flow (proposal; Q-n = owner decision)

### A. Today
- **A1, the FAB "+":** opens Add food directly, with no sheet (Q-1). Long-press → Claude, as today.
- **A2, water, weight and workout:** leave the "+". Each keeps its Today card button (+250, „רשום"); they are already
  there (G-09).
- **A3, the meal "+":** opens Add food for that meal. That stays as it is.
- **A4, the empty current meal:** shows only the chips row (usual / „כמו אתמול" / craving). The duplicate „צלם
  ב-Claude" line goes, because the hero card already offers it for the current meal (G-11). Past and upcoming empty
  meals keep a one-line hint with no button; their "+" is the door.

### B. Add food (one screen)
- **B1, top bar:** `← הוספה ל: ארוחת צהריים ▾`. The meal label is set by the clock, or by the meal "+". Tapping it
  opens a 4-item menu (breakfast, lunch, dinner, snack). The 5 chips are gone from Add food, the amount step and
  manual entry (Q-2). The ⋮ menu holds „הדבק מ-Claude", „המאכלים שלי" and „הזנה ידנית" (P8 visible way).
- **B2, the search bar:** magnifier at the start. At the end, two icon buttons: 📷 „צלם ב-Claude" and barcode (48 dp,
  labelled, never mirrored). The screen opens with the usual foods in view and the keyboard down; tapping the field
  brings the keyboard up.
- **B3, before typing:**
  1. „עכשיו בדרך כלל": row 1 is „כמו אתמול", then up to 4 usual foods.
  2. „שלך": favorites (★) first, then recent foods, each food shown once (G-05).
  3. Every row looks the same: name, the usual amount · kcal, and one "+". „אל תציע" moves to a long-press and to
     the row's TalkBack action. The ⋮ goes from the rows (G-06; P8: the long-press has its visible way in the amount
     sheet's ⋮).
- **B4, while typing:** „שלך", then „בסיסי" (from 006). The quick-calories field and the 5 pills are not shown (G-02).
  - Typing only a number („350") makes the first row **„הוסף 350 קק״ל (מהיר)"**. This replaces the quick-calories
    field (G-03).
  - The last row is always **„לא מצאת? הוסף „<text>" ידנית"**, which opens manual entry with the name filled in
    (G-10).
- **B5, paste:** when Add food opens and the clipboard holds text (checked by description only, so the system shows
  no toast), one banner appears at the top: „יש תשובה מ-Claude? הדבק". The text is read only on tap. The ⋮ menu keeps
  „הדבק מ-Claude" (G-08).
- **B6, the amount step:** becomes a bottom sheet over the list (Q-3). It shows:
  - name and source line;
  - unit chips and the amount field;
  - ½ / 1 / 2;
  - the button „רשום · 150 קק״ל". There are no meal chips; the meal label sits in the sheet title
    („לחם מלא · לארוחת צהריים").

### C. Craving „בא לי לנשנש" (Q-4)
Not a way to log, so it leaves the "+" (research §3). It stays:
- as the chip under the current meal (as today);
- as one quiet row at the bottom of Add food's empty state.

## Tap budgets (P10): before → after (counted from Today; typing not counted)
| Action | 1.5.0 | 007 |
|---|---|---|
| Claude for the current meal | 1 (hero card) / 1 (long-press) / 2 (sheet) | 1 / 1 / 2 (+ › 📷) |
| A usual food | 1 (Today chip) / 3 (+ › recents › +) | 1 / **2** (+ › +) |
| A bank food never logged | 4 (+ › search row › type › row › add) | **3** (+ › row › add) |
| Quick calories | 4 (+ › recents › field › add) | **2** (+ › type number › row) |
| Barcode | 2 | 2 (+ › barcode icon) |
| Manual entry | 2 | 2 (+ › ⋮ or "not found" row) |
| Water | 1 (card) / 2 (sheet) | 1 (card) |

## Requirements (draft)
- **FR-A01:** the FAB "+" opens Add food (no sheet). Long-press → Claude. The TalkBack custom action is kept.
- **FR-A02:** Add food has one meal label in the top bar. The meal chips are removed from Add food, the amount step and
  manual entry. The default meal is resolved as today (the `slot_auto` logic) and the label always names a meal,
  never „לפי השעה".
- **FR-A03:** the search bar has a trailing Claude icon and a barcode icon, each ≥ 48 dp with a contentDescription,
  laid out start/end for RTL.
- **FR-A04:** the empty state shows „עכשיו בדרך כלל" (with „כמו אתמול" first), then „שלך" (★ first), without
  duplicates. Each row has one "+". „אל תציע" is on long-press and in the accessibility actions.
- **FR-A05:** a number-only query offers a quick-calories row first. It is logged as today's "Quick calories" and never
  saved as a food (US-L4 unchanged).
- **FR-A06:** a non-empty query always ends with the "not found → manual" row, which carries the text into manual
  entry.
- **FR-A07:** the paste banner is shown only when `ClipDescription` says text. Nothing is read without a tap. The ⋮
  menu always has „הדבק מ-Claude".
- **FR-A08:** the amount step is a modal bottom sheet with the meal in its title, and Back closes it.
- **FR-A09:** water, weight and workout are removed from the "+"; their Today cards are unchanged.
- **FR-A10:** Today's current empty meal drops the duplicate Claude line (the hero card keeps it).
- **FR-A11:** the craving entry is the meal chip plus one row in Add food's empty state.
- **FR-A12:** no schema, backup or `:core` logic change. The tap budgets above are checked by UI tests at 100 % and
  200 %, in he and en.

## Success criteria
- **SC-A1:** Add food shows no repeated method buttons, and at most 1 control before the search bar.
- **SC-A2:** every action in the tap-budget table meets its 007 count in a UI test.
- **SC-A3:** a fresh first-time audit (the D-48 shape) finds 0 S1/S2.
- **SC-A4:** the owner says it feels simpler after a day of use.

## Risks
- **R38:** the owner can't find water, weight or workout without the "+". Mitigation: the Today cards are visible, and
  a one-time hint on the first FAB tap after the update says „שתייה, משקל ואימון — בכרטיסים במסך הבית".
- **R39:** a removed ⋮ hides „אל תציע". Mitigation: long-press, a one-time hint, the accessibility action, and the
  amount sheet's ⋮.

## Clarifications
(Owner answers go here with a date.)
