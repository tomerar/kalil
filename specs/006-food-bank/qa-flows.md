# QA flows for 006 (v1.5.0) — F34–F36

Method: `docs/qa-strategy.md` and skill `kalil-qa`. Every flow covers the **seven shapes** (good, bad, mixed, edge,
interruption, recovery, first-time) plus the i18n/a11y/theme passes (he/en, light/dark, 100/200 %).
- IDs continue from 005's F30–F33.
- [A] = automated (test name carries the id). [D] = device step in `ops/manual-tests.md`.
- **Tap budgets:** count taps from the meal header "+"; typing is not counted (A-19).

## F34 — Bank and search (T500, T501, T504, T507)
- **G1** [A] "תפ" → "תפוח" is in the top 3 with "1 תפוח בינוני · N קק״ל", on a fresh install with no history.
- **G2** [A] "apple" (English) → finds "תפוח".
- **G3** [A] his "תפוח" (promoted) shows under "שלך"; the bank's "תפוח" is hidden (no duplicate).
- **G4** [A] the fixed list of 40 queries (SC-B1) → the right food in the top 3 every time.
- **B1** [A] a query that matches nothing → a calm empty line, plus the routes (Claude, barcode, manual).
- **B2** [A] typing "bank" or ":" never matches the `bank:` link token (A-5).
- **M1** [A] his foods and bank foods match the same query → his first; the bank shows at most 8 + "עוד".
- **E1** [A] spelling variants: final letters, niqqud, ASCII ' and " ("קוטג'"), defective/full spelling (A-7).
- **E2** [A] 1,000 library rows + the bank → median under 100 ms after warm-up (A-25).
- **E3** [A] an archived food never shows in results, and its bank twin stays hidden (A-4).
- **I1** [A] rotate or recreate during a search → query and results kept.
- **R1** [A] the generator rejects a bad row: density, macro tolerance, missing he/en, a reused id, a brand.
- **U1** [A] fresh install, first Add food → bank results work offline; no network call is made.

## F35 — Usual now, repeat, dismiss, Today (T502, T504, T505, T506)
- **G1** [A] fixture with 3 weeks of history, at 08:00 → breakfast foods; at 13:00 → lunch foods (SC-B2).
- **G2** [A] Add food usual-now "+" → logs the usual amount in 2 taps from the meal header; Undo works.
- **G3** [A] Today chip "+" → 1 tap, into the current meal; Undo works.
- **G4** [A] yesterday's breakfast row → repeats all items at once; it is idempotent (no double on a second tap).
- **B1** [A] Sick or Break day, a fast or cut-off, selection mode, a past or ahead day → no Today chips (A-11).
- **B2** [A] SNACK while the craving chip shows → no usual snack chips on Today (R36).
- **M1** [A] copies count at their source's hour; planned and back-filled entries count for frequency only (A-8).
- **E1** [A] a single log 59 days ago → below 0.25, so not shown (A-9).
- **E2** [A] a saved meal of 4 items counts as one food (A-3).
- **E3** [A] at 200 % the usual-now section is visible without scrolling (A-12).
- **I1** [A] the app is resumed at a new hour → suggestions recompute; they never re-layout while visible.
- **R1** [A] "אל תציע" → hidden; Undo → back; logging the food doesn't bring it back; "הצע שוב" does (A-10).
- **U1** [A] fresh install (fewer than 7 logging days) → bank basics for the meal fill the slots (Q-2).
- **U2** [D] on the phone: a meal day of real use; the owner says whether the suggestions feel right.

## F36 — Promotion, learning, backup (T503, T507, T508)
- **G1** [A] first log of a bank food → one `library_food` row: per 100 g, portions, `bank:` link, last amount.
- **G2** [A] a second log → `markUsed` only; the values are unchanged.
- **B1** [A] promote "תפוח", then a Claude import "תפוח" 150 g → the per-100 g row is unchanged (A-1, red on 1.4.4).
- **B2** [A] quick calories never create a library food (A-14).
- **M1** [A] manual entry + "save as favorite" → one row, counted once (A-14).
- **E1** [A] two backups that both promoted "תפוח" merge into one row (A-4).
- **E2** [A] language switched after promotion → the name stays; the other language matches as an alias (A-16).
- **E3** [A] edit a promoted food in My foods → becomes OWNER, keeps the link, shows "הערכים שלך" (A-15, A-24).
- **I1** [A] process death between the amount step and Log → nothing promoted; no half row.
- **R1** [A] Undo of a first log → the promoted row is tombstoned; logging again revives it (A-4).
- **R2** [A] archived, then picked from the bank → unarchived, not duplicated.
- **U1** [A] backup → REPLACE restore → his promoted foods are back; the bank still works (no bank rows in the backup).
