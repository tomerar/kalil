# QA report — v1.7.0 (008 no day stays empty)

Date 2026-12-02 · builder run + architect T555 · branch `ccr-a6cc6426-ttqle1` · method `docs/qa-strategy.md`, skill
`kalil-qa`.

## Scope
008 T540–T553 under Amendments A-1…A-14 and the owner's answers NC-1…NC-4: flows F41 (close the day), F42 (snap now,
detail later), F43 (rough sizes / estimates), F44 (yesterday is open, consistency), F45 (day states, schema 4, backup
format 3); cross-cutting he/en, light/dark, 100/200 %, TalkBack; every earlier flow re-run by the full suite.

## Coverage (`python3 android/scripts/qa_coverage.py --check`: 596/596, 0 missing)
Every flow F41–F45 in all seven shapes (good, bad, mixed, edge, interruption, recovery, first-time). All [A] cases are
automated (test names carry the id; `ops/qa/coverage.md` lists each). The [D] cases F41 U2, F42 U2, F44 U2, F45 U2 and
M-ROUND are in `ops/manual-tests.md` › QA pass 1.7.0 — for the owner.

## Regressions (red on 1.6.0 → green)
- PARTIAL days fed the adaptive target (`AdaptiveTdeeTest › F45_B1`).
- The startup / restore sweep turned PENDING photos into FAILED (`RecognitionRetiredTest › F42_R1`,
  `RestoreServiceTest › F42_R2`).
- Backup retention deleted photos of pending entries (`BackupServiceTest › F42_E2`).
- Two food notifications in one evening (`F41CloseDayNotificationTest › F41_M2`).
- The weekly notice could collide with close-day (`F41CloseDayNotificationTest › F41_E2`).
- FASTED and skip-only days counted as not logged (`DayHistoryTest › F45_M2`, `F44ConsistencyTest › F44_M1`).

## Tap budgets (SC-E2) — all met
| Action | Taps |
|---|---|
| Snap now | 1 |
| A meal from the notification | 1 |
| „לא אכלתי יותר“ | 1 |
| A row in the sheet | 2 (each further row 1) |
| A pending photo „בערך“ | 2 |
| The Claude round | 1 per photo (1 total with multi-share) |
| Close the day | 1 more (FASTED 3) |
| Yesterday's dinner | 2 |
| The consistency sheet | 1 |

## SC-E8 function table
All 24 test classes named in the spec exist; nine planned names were mapped to the real classes (spec corrected, rows
unchanged — see `ops/build-log.md` › T554).

## First-time audit (D-48, SC-E7)
Sheet, morning cards, consistency chip and bars, meal chip, notification strings (he/en, 100/200 %, Hebrew PNGs read).
One S2 fixed: a photo of yesterday in the close-day sheet did nothing when tapped. 0 S1/S2 open. S3 kept as assumed in
`ops/questions.md`: the label „סגור כחלקי“, the ⋮ placement on the yesterday card at he 100 %, the chip wrapping to two
lines at he 200 % (F31 G2 allows it).

## Data safety (R01–R07, R41–R48)
Schema 4 by `MIGRATION_3_4` (two additive `day_status` columns: `state` nullable, `skippedSlots` NOT NULL DEFAULT ''); `3.json` and `FROZEN_V3_SHA256` untouched.
`backup-v1.json` / `backup-v2.json` byte-identical since 1.6.0; `backup-v3.json` new; v1, v2, v3 restore and a v3 round
trip is byte-stable (`F45BackupFormat3Test › F45_G3`, `F45_R1`). App ids, signing and keystore untouched.

## Bugs
No open S1/S2. Fixed during the pass: the S2 above, two lint errors (`NonObservableLocale`, `BidiSpoofing`). Review
and drift findings of T555 are listed in `docs/reviews/` and `ops/build-log.md` › T555.

## Recommendation
**Ship** after T555 (fresh review + drift fixes, green gate) — the owner's manual passes F41 U2, F42 U2, F44 U2,
F45 U2 and M-ROUND follow on the phone.
