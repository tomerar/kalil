# QA report — v1.4.2 (005 Phase 24, T470–T481), 2026-11-12

**Recommendation: ship** (beta 1.4.2), with the photo handoff **OFF by default** (D-64). Open S1/S2: 0. The handoff may
default to ON only after the owner runs M-HANDOFF and M-LOOP on the OnePlus 10T. Final word after the fresh-context
review (T482, see the end).

## Scope
- F30 Snap with photo handoff (T470–T473), F31 copy and header words (T475, T478), F32 Progress "עוד" and the Add-food
  hub empty state (T477, T479), F33 loop stats & Diagnostics (T473).
- Touched screens: the Snap source sheet and handoff preview, Settings › זיהוי אוכל (experiment switch), Settings ›
  מתקדם › About › אבחון, the Today header (streak chip, freeze explanation, rings hint), Progress (cards, "עוד"), the Add food hub
  (empty favorites), the Claude one-time setup note.
- T474 (direct-share target): skipped (A-22). It is a new dependency that changes the share sheet even when OFF, and
  "קליל first" is ranked by the launcher, so no test can show it.

## Coverage
`qa_coverage.py --check`: **408 / 408 (100 %)**, 0 missing (F30–F33: 59 cases).

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| F30 | G1–G5 (device part of G1/G4/G5: owner) | B1–B3 | M1 | E1–E7 (device part of E2: owner) | I1–I2 | R1–R2 | U1–U2 |
| F31 | G1–G2 | B1 | M1 | E1 | I1 | R1 | U1 |
| F32 | G1–G2 | B1 | M1 | E1 | I1 | R1 | U1 |
| F33 | G1–G3 | B1 | M1 | E1–E4 | I1 | R1 | U1 |

Cross-cutting checks:
- he/en × light/dark × 100/200 % screenshots verified.
- StringParityTest and CopyLintTest green.
- TalkBack roles asserted: the streak chip is a Button; the "עוד" rows are Buttons ≥ 48 dp; the fasting chip is not
  clickable.

## Kalil-side loop numbers (T472/T473 UI tests)
| Route | Kalil taps | Kalil events |
|---|---|---|
| Handoff ON | 4 (Snap, צלם, שלח ל-Claude, אשר) | 5 |
| Handoff OFF (1.4.1) | 2 (Snap, אשר) | 3 |

ON moves "open a chat, attach, paste" from Claude into Kalil. Whether the whole loop gets shorter is for M-LOOP to count
(A-4 target: ON ≤ 9 actions and fewer than OFF).

## Bugs
| Source | S1 | S2 | S3 | S4 | Status |
|---|---|---|---|---|---|
| STEP 0 Goldfish (spec, before code) | 2 blockers | 14 major | — | 8 nit | applied as A-1…A-24 |
| Build: Diagnostics showed "נפתח 0 פעמים" | — | — | — | 1 | fixed |
| BUG-032: the streak explanation closed after process death | — | — | — | 1 | fixed + verified (F31_R1 red → green) |
| Merge: T460SetupScreenTest still expected the 1.4.1 setup note | — | — | — | — | test updated (T475) |
| Flakes F26_E1 and F24_U1 (a tap landed before the screen caught up with storage) | — | — | — | — | fixed by waiting on the screen; no assertion weakened |

## Merged gate
- core 559/559
- app 1221 (0 failed, 1 skipped generator)
- buildSrc 5/5
- lint 0 errors; ktlint and detekt clean
- Roborazzi verify green; assembleDebug OK
- Schema 3 hash and backup goldens unchanged

## Risks
- **R32** (the handoff doesn't work with Claude's receiver): prevention is in place (OFF by default, "לא עבד? העתק
  הוראות" always visible, the "זה עבד?" answer stored). Open until M-HANDOFF.
- **R33** (a photo sent by mistake or left on the phone): closed on Kalil's side. A photo is sent only on an explicit tap,
  lives in cache only, and is swept after 24 h and on "לא עכשיו". The JPEG is re-encoded (no GPS EXIF, ≤ 300 KB) and never
  enters `food_entry`, backups or the log.
- **R01:** no schema or backup change.

## Not verified on a real phone (owner)
- M-HANDOFF Q1–Q6:
  - Q1: do the photo and the text arrive?
  - Q2: does the text arrive whole?
  - Q3: is the photo readable as an image?
  - Q4: direct share — skipped.
  - Q5: which chat does the share land in?
  - Q6: does Claude need its own Send tap?
- M-LOOP: 3 meals OFF and 3 ON counted; the Diagnostics report shared.
- The system camera, the picker and the 24 h sweep on OxygenOS (Robolectric fakes them).

## Known issues for the changelog
- The photo handoff is an experiment, OFF by default (Settings › זיהוי אוכל); Claude's side is unverified.
- Kalil is not a direct-share target (T474 skipped). The answer still comes back through Share → קליל.
