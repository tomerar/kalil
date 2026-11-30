# QA report — v1.6.0 (007 merge overlapping logging tools)

Date 2026-11-30 · builder run · branch `ccr-a6cc6426-ttqle1` · method `docs/qa-strategy.md`, skill `kalil-qa`.

## Scope
007 T520–T530 (M1–M8, the O-3 fix, names): flows F37 (manual entry that searches, quick calories), F38 (save to My
foods, ★ pins, O-3), F39 (Claude split row, one suggestion source, one meal picker), F40 (barcode, item editor, names);
cross-cutting he/en, light/dark, 100/200 %, TalkBack; every earlier flow re-run by the full suite.

## Coverage (`python3 android/scripts/qa_coverage.py --check`: 494/494, 0 missing)
| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| F37 | G1 G2 G3 ✅ | B1 B2 ✅ | M1 M2 ✅ | E1 E2 ✅ | I1 ✅ | R1 ✅ | U1 ✅ |
| F38 | G1 G2 ✅ | B1 B2 ✅ | M1 ✅ | E1 E2 ✅ | I1 ✅ | R1 ✅ | U1 ✅ |
| F39 | G1–G4 ✅ | B1 ✅ | M1 M2 ✅ | E1 E2 ✅ | I1 ✅ | R1 ✅ | U1 ✅ |
| F40 | G1 G2 ✅ | B1 B2 ✅ | M1 M2 ✅ | E1 ✅ | I1 ✅ | R1 ✅ | U1 ✅ · U2 [D] |

All [A] cases are automated (test names carry the id; `ops/qa/coverage.md` lists each). F40 U2 [D] (a real day on the
phone) is in `ops/manual-tests.md` › QA pass 1.6.0 — for the owner. Catalog notes: F37 B1 says 1–5000, A-4 binds
1–2500 (tested 0 / 2501 / 99999 / -5 / 3.5.1); F39 E1's 16:30 is inside the default snack window — tested at 15:30;
F40 B2's "no longer promises a form" follows A-3 (the form stays, the copy names it).

## Regressions (red on 1.5.0 → green)
- O-3 `F38SaveToMyFoodsTest › F38_B1` (a manual save named like a promoted bank food rewrote it: 52 → 300 kcal,
  per100g → perServing, LEARNED → OWNER).
- `F39CravingUsualTest › F39_M1 the usual snack…` (Chocolate bar → Lentil soup).
- `F39NotificationUsualTest › F39_M2 his usual lunch food…` (Greek salad → Toast).
- `CopyLintTest › F40_U1 … banned name variants` (5 old names).

## Tap budgets (SC-M2, A-15; counted from Today like `T407RelogTest`, typing not counted)
Measured by `F37AddFoodBudgetTest` at en 100 % / en 200 % / he 100 % / he 200 % — every one met in all four:

| Action | Budget | Measured |
|---|---|---|
| Quick calories (meal "+" › type › „רשום N קק״ל“) | 2 | 2 ×4 |
| Not found → manual form open with the name | 2 | 2 ×4 |
| Recipe from Add food | 2 (filter 3) | 2 (en 100, he 200), 3 with the filter (en 200, he 100) |
| Manual item from a known food, values filled | 4 | 4 ×4 |
| Barcode not found → manual | 1 after the scan | 1 (`F40BarcodeTest › F40_B1`) |

## Bugs
- Found and fixed during the run (no open bugs): the clash answer could be dropped while the first save was still
  marked "saving" (`F38_R1` timed out once) → fixed in T523; suggestion indexes of hand-built view models kept reading a
  closed test database (uncaught in a later test) → the index is lazy and ends quietly (T524); the test-only teardown
  race in `F39MealPickerTest` is tolerated in its `@After`.
- S1/S2 open: none. Known load flakes seen and green alone (as listed for this gate): `T404 F23_U1 F24_U1`, `T414
  F26_U1`, `T473 F33_G1`, plus `ClaudeMealViewModelTest F05_G2`, `F23_U1 Hebrew 200 %` once each.

## SC-M1 — no function lost
`specs/007-one-add/spec.md` › `## Function table` (A-20): 39 rows, every 1.5.0 logging function → its 1.6.0 place → a
test name (or `[D] F40 U2`). New test classes of 007: `NameKeyTest`, `MealPreselectTest`, `FoodSuggestTest`,
`PasteHintTest`, `QuickQueryTest`, `SuggestRulesTest` (:core); `F37ManualSearchTest`, `F37AddFoodBudgetTest`,
`F37ClaudeManualRouteTest`, `F37QuickSaveTest`, `F38SaveToMyFoodsTest`, `F39MealPickerTest`, `F39ClaudeSplitRowTest`,
`F39AddFoodListsTest`, `F39CravingUsualTest`, `F39NotificationUsualTest`, `F40RecipePartEditorTest`, `F40BarcodeTest`,
`F40ReviewSwapTest`, `F40ReviewRotateTest`, `F40EditSwapTest`.

## Cross-cutting
he/en strings in parity (`lint` 0 errors; `CopyLintTest` green incl. FR-M28), „…“ quotes, 48 dp targets asserted on the
split row, snackbar actions and chips; 200 % Hebrew: MealPicker ≤ 2 rows (`F39_E2`) and all budgets; TalkBack:
„צלם ב-Claude“ / „הדבק מ-Claude“ (`F39_U1`), „רשום כמו אתמול“. Screenshots: 88 goldens re-recorded, only for screens
whose UI changed on purpose (Add food ×3, manual entry, barcode, review, edit sheet ×2, habits/craving chip, selection
bar, My foods list / forms / amount step); the Hebrew PNGs were read: RTL, nothing clipped.

## Data safety
Schema 3 frozen (no Migration/column/table/index; `FROZEN_V3_SHA256` green), backup goldens unchanged, the only new
key is device-only (`addFoodKcalHintSeen` in `noBackupFilesDir`). Claude's numbers are written only on Confirm.

## Gate (local, daemons stopped, `--max-workers=2`, Xmx4g)
1. `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks`: green on the re-run (first run:
   one load flake `T414 F26_U1`, green alone) — core 625/625, app 1397 (1 skipped, 0 failed), lint 0 errors / 72
   warnings, ktlint + detekt clean.
2. `-p buildSrc test`: 18/18.
3. `:app:verifyRoborazziDebug :app:assembleDebug`: green after re-recording the changed goldens (runs in between:
   `F39_E1` teardown race fixed; `T473 F33_G1` + `T404` load flakes, green alone, then the whole step green).

## Recommendation
**Ship** v1.6.0 to beta after T532 (architect: fresh-context review, EGM drift, version, release) and the owner's F40 U2
day — no open S1/S2.
