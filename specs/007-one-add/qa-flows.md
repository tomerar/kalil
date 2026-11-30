# QA flows for 007 (v1.6.0) — F37–F40

Method: `docs/qa-strategy.md`, skill `kalil-qa`.
- Every flow covers the **seven shapes** (good, bad, mixed, edge, interruption, recovery, first-time).
- Every flow also gets the passes: he/en, light/dark, 100/200 %, TalkBack.
- IDs continue from 006's F34–F36. [A] = automated (the test name carries the id). [D] = a device step in
  `ops/manual-tests.md`.
- **Tap budgets:** counted from Today; typing is not counted.

## F37 — Manual entry that searches, and quick calories (T522, T523, T524, T525)
- **G1** [A] Manual entry: type "תפ" one character at a time → "תפוח" is among ≤ 5 suggestions, his food first. Pick →
  name, 1 medium and 76 kcal are filled; Log → the entry is saved with those values.
- **G2** [A] Add food: type "350" → first row „רשום 350 קק״ל“; tap → quick calories logged. Budget: 2 taps from the meal
  "+".
- **G3** [A] Add food: "מרק של אמא" finds nothing → „לא מצאת? הוסף „מרק של אמא“ ידנית“ → manual entry with the name and
  meal kept. Budget: 2.
- **B1** [A] "0", "2501", "99999", "-5", "3.5.1" → no quick row (bounds 1…2500, A-4); the normal search and the
  „לא מצאת…“ row still run.
- **B2** [A] Manual entry with only a name and no kcal → Log stays enabled; tapping it marks the kcal field (shake,
  P3) and writes nothing (A-25). Only kcal → valid, name „קלוריות מהירות“, never learned (A-5).
- **B3** [A] (D7-04) "3000" (above one item's 2500) → no quick row; the last row is „לא מצאת? הזנה ידנית“, which opens
  manual entry with neither the number as a name nor the kcal (manual entry still refuses > 2500 with the marked field).
- **M1** [A] Pick "תפוח", then change kcal to 90 → the entry has 90. The library row still has 76 (FR-M03).
- **M2** [A] Pick, then clear the name and type "תפוח ירוק" → no link; a plain manual item.
- **E1** [A] "350 קק״ל" and " 350 " → quick row 350; "350g" and "350 גרם" → no quick row (a weight, not calories).
- **E2** [A] Pick a bank food in manual entry → saved as a promoted row on log (006 rules); no duplicate on a second log.
- **I1** [A] Rotate while the suggestions are open → the query and selection are kept.
- **I2** [A] (review R12) A rotation while „נשמר לאוכל שלי · בטל“ shows → the same Undo offer is shown again (it is
  view-model state until the snackbar finished); the selection's clash question lives in the view model too.
- **R1** [A] Quick log → snackbar „שמור לאוכל שלי“ → name "עוגה בעבודה" → an OWNER kcal-only food is saved; Undo of the
  log does not delete the saved food.
- **R2** [A] (review R13) A picked bank food whose bank can't be read at Log → Log ends at once with a kind line
  („לא הצלחנו לרשום — שום דבר לא נשמר…“), nothing is written, the form stays; never a stuck „רשום“.
- **U1** [A] First Add food after the update → the one-time hint for "type calories" appears once only.

## F38 — Save to My foods, ★ pins, and the O-3 fix (T520, T523)
- **G1** [A] Manual entry with „גם לשמור לאוכל שלי“ → a new OWNER row; ★ not set; it shows in „שלך“.
- **G2** [A] The selection bar „שמור לאוכל שלי“ → the same writer; the meal row is starred (1.5.0 behaviour kept).
- **B1** [A] **O-3 regression:** save a manual item named "תפוח" when "תפוח" is a promoted bank row → the dialog offers
  only „שמור כחדש“ and „ביטול“. The bank row is unchanged (values, basis, origin, aliases). Red on 1.5.0.
- **B2** [A] The same for a LEARNED row and for a barcode product row.
- **B3** [A] (review R1) His food picked (2 servings) with „גם לשמור לאוכל שלי“ and left as it was → no dialog, no
  second row, his row keeps its per-serving values. Picked and then edited → the dialog offers only „שמור כחדש“ /
  „ביטול“ (never „עדכן אותו“ with 2 servings' values as one).
- **B4** [A] (review R7) The row to update is gone before the answer → nothing is logged or saved, a kind line says so,
  the form is intact.
- **M1** [A] Clash with an OWNER row → „עדכן אותו“ overwrites its values; „שמור כחדש“ → "תפוח (2)", and a second time →
  "תפוח (3)".
- **M2** [A] (FR-M11/M12, review R5) My foods „חדש“ with a taken name → the clash dialog („שמור כחדש“ / „ביטול“; the
  form is a whole definition, so it never updates another food); „ביטול“ writes nothing; „שמור כחדש“ → "rice (2)".
- **E1** [A] An archived row with the same name → no clash; a new row.
- **E3** [A] (A-33, review R5) Restoring an archived food whose name a live food now has → the dialog „שחזר בכל זאת“ /
  „ביטול“; nothing changes while it shows; „שחזר בכל זאת“ brings it back as "Toast (2)"; Undo archives it again under
  its own name. With no live food of that name it restores at once.
- **E2** [A] Names that differ only in niqqud, final letters, quotes, spacing or hyphens → treated as a clash
  (`NameKey`, A-10); "גבינה" and "גבנה" do **not** clash.
- **I1** [A] Process death while the clash dialog is open → no row is written; on return the form is intact.
- **R1** [A] Undo after a save → the prior row state is restored exactly.
- **U1** [A] ★ on a food → it moves to the top of „שלך“, and only ★ foods are offered in the notification fallback.
- **U2** [A] (review R6, D7-08) A name he typed, shown inside a sentence (the clash dialog's title, Add food's
  „לא מצאת? הוסף „…“ ידנית“, My foods' archive/restore snackbar), is one bidi-isolated run (`isolate()`); the stored
  " (n)" stays plain ASCII.

## F39 — Claude split row, one suggestion rule, one meal picker (T521, T524, T526, T527)
- **G1** [A] The "+" sheet has one row: camera icon + „צלם ב-Claude | הדבק“ (A-27: no emoji in the string; 8 rows in
  total, down from 9). Each part opens its route.
- **G2** [A] Claude opened 10 min ago and the clipboard description has text copied after that → „הדבק“ is
  highlighted. 40 min → not highlighted. A clip copied *before* the open → not highlighted (A-22). No clip read happens
  (the fake clipboard counts reads = 0).
- **G3** [A] Add food before typing: „עכשיו בדרך כלל“ then „שלך“ (★ first). A food in usual-now does not appear again
  in „שלך“.
- **G4** [A] Filters while typing: „ארוחות ומתכונים“ shows only meals and recipes; „בסיסי“ shows only the bank.
- **B1** [A] Paste with a non-Kalil clip → the 1.3 "no block" screen (unchanged).
- **M1** [A] The craving sheet: a fixture where usual-now snack ≠ top favorite → the sheet shows the usual-now snack
  that fits kcal left.
- **M2** [A] The meal notification "log X" → the top usual-now food for the slot; with no usual data → the 1.5.0
  favorite.
- **E1** [A] MealPicker at 13:00 preselects lunch; the dinner "+" preselects dinner; the amount step shows
  „לארוחת ערב ▾“, and changing it there logs to the new meal. Between windows (15:30 with the default windows; 16:30
  is inside the default snack window) → „אחר“; a back-filled day from the FAB → „אחר“ (A-11).
- **E2** [A] MealPicker at 200 % in Hebrew → at most 2 rows, nothing clipped; the edit sheet shows „אחר“ when needed.
- **E3** [A] (review R9) The picker opened on „אחר“ (between windows): after he picks lunch, „אחר“ stays so he can go
  back to it.
- **I1** [A] Return from Claude with the app killed → the highlight still works (the persisted Snap-loop events,
  A-22).
- **R1** [A] Change the meal in the compact form, then Undo the log → nothing is left in either meal.
- **U1** [A] TalkBack reads „צלם ב-Claude“ and „הדבק מ-Claude“ as two buttons; the order is correct in RTL.

## F40 — Barcode, item editor, names (T522, T528, T529, T530)
- **G1** [A] A barcode found in OFF → the amount step with „מקור: Open Food Facts“; Log → entry and product row as in
  1.5.0.
- **G2** [A] A barcode that is already his library food → the amount step with his row and usual amount; logs as that
  row.
- **B1** [A] Not found → three actions. „הזנה ידנית“ → manual entry with „גם לשמור לאוכל שלי“ on and grams required
  (A-2); no grams → the grams field marked, nothing written; with grams the barcode is attached to a per-100 g row; a
  rescan finds it. „צלם את התווית ב-Claude“ carries no barcode.
- **B2** [A] Offline → the message, „נסה שוב“, the three actions, and the 1.5.0 per-100 g form below them (A-3); the
  message names that form; logging from the form saves the product with its barcode, as in 1.5.0.
- **B3** [A] (review R2) Scanning an archived product of his → it logs and is restored from the archive in the same
  transaction (1.5.0 behaviour); one Undo removes the entry and archives it again.
- **M1** [A] Claude review: tap item "עוף" → ItemEditor → pick „חזה עוף צלוי“ (his) → values swap; Undo in the editor
  restores Claude's values; confirm saves the swapped values.
- **M2** [A] Edit sheet: the same swap on a logged item; the library row is not rewritten.
- **M3** [A] (review R8) Edit sheet: swap a 150 g item for his food that has no weight → the old 150 g doesn't stay;
  the grams follow the new food (none), and the saved item has the new food's amount and values.
- **M4** [A] (review R11) Edit sheet: suggestions that come back for a name no longer in the field are dropped.
- **E1** [A] A recipe part uses the same ItemEditor; suggestions match Add food's.
- **I1** [A] Rotate while editing in review → the item edits are kept.
- **R1** [A] Process death during review after a swap → the restored proposal keeps the swapped item (saved state).
- **I2** [A] (review R4) Rotate after picking a bank food in the review's item editor → it is still a swap (not a
  plain edit), and the source line is the bank food's own (USDA or MoH, from `FoodSuggest.sourceOf`).
- **R2** [A] (review R3) Undo of a swap in the review → the whole item as Claude gave it (amount, English name,
  confidence flag, match) comes back — also after a process death between the swap and the Undo.
- **U1** [A] `CopyLintTest`: none of the banned variants (FR-M28) appear in he or en strings.
- **U2** [D] A real day on the phone: log breakfast by manual search, a quick 350, a barcode not found, and a Claude
  round trip with paste highlighted. Note anything confusing.
