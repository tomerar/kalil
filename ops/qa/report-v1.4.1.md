# QA report — v1.4.1 (004 Phase 23, T459–T467), 2026-11-11

**Recommendation: ship** (beta 1.4.1-beta.105). Open S1/S2: 0. Device-only checks below stay with the owner.

## Scope
F29 Snap in Claude (first-time path, D-60) plus the touched screens: Today detail sheets (T461, DR-31), Settings ›
Restore from folder picker (T462, D-56), Progress › Past fasts (T463), named portions (T464).

## Coverage
`qa_coverage.py`: **358 / 358 cases (100 %)**, F29 all seven shapes (G1–4, B1–4, M1–2, E1–3, I1–2, R1–2, U1–4).

Touched screens, seven shapes (automated, Robolectric/Compose + :core):

| Screen | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| T461 sheets | tile body opens 7-day sheet ×4 | steps off → no sheet | action still logs/opens | micro target 0; gaps read as none; V1-11 earlier day | — (stateless sheet) | Today keeps last weigh-in per day | TalkBack hears what a tap does; he RTL; 200 % |
| T462 picker | list newest first, pre-selected | newer-format only → "update Kalil" | D-56 own vs other app's file | V1-06 newer safety copy | Cancel restores nothing | V1-05 / V2-06 unreadable file skipped | TalkBack radio rows; he RTL 200 % |
| T463 past fasts | row opens history | — (empty history shows Today's empty line) | same lines as Today | 200 % | — | — | he RTL |
| T464 portions | round trip save→edit→backup→restore→re-log | renamed portion → serving, grams kept | every path (My foods, re-log, barcode) | no linked food | V1-04 untouched edit keeps unit | V2-04 amount-only change keeps unit | Today label |

i18n/a11y: values ↔ values-iw parity test green; screenshots (light/dark × en/he × 100/200 %) verified by
`verifyRoborazziDebug`.

## Bugs (this release)
| Source | S1 | S2 | S3 | S4 | Status |
|---|---|---|---|---|---|
| Goldfish phase-23 review | 2 (blockers) | — | 9 (major) | 7 | all applied before build |
| Gate: T407 caret reset (AddFood lagging flow) | — | 1 | — | — | fixed, T407QuickKcalLagTest failed first |
| Fresh review #1 (V1-01…12) | 0 | 0 | 12 total | | fixed |
| Fresh review #2 (V2-01…06) | 0 | 0 | 4 | 2 | fixed (regression-first, `ops/build-log.md`) |
| Fresh review #3 (after the last round) | 0 | 0 | 2 | 7 | fixed (R3-01…09, P-01/02; P-03 declined), gate re-run green: core 543, app 1145, buildSrc 5 |

## Risks
R01 data loss: no Room change (schema 3 frozen, hash unchanged), backup format and fixtures byte-identical; T462 only
lists and reuses the existing confirm/restore path. R-Claude: the instructions header line is NoBlock (V1-02), so the
pasted instructions can never import as a meal.

## Not verified on a real phone (owner, `ops/manual-tests.md` › QA pass 1.4.1)
- Creating/editing a Claude Project on Android and pasting the ~6k instructions.
- Share-to-Claude prefill / clipboard + photo giving a kalil block.
- V1-01 / V2-02 window-focus clipboard behaviour on the OnePlus 10T.

## Known issues for the changelog
- Edit-sheet amount corrections don't update the food's last amount (owner question in `ops/questions.md`).
