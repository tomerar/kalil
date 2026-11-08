# QA report — v1.2.0 (003 Easy Mode, Phase 18: daily comforts)

Date 2026-11-08 · Method `docs/qa-strategy.md` (seven shapes incl. **first-time**, input realism, D-48) ·
Skill `kalil-qa` · Builder session (night run).

## Scope
T313–T322: copy pass (errors name the field and range), Settings as a short list of places, one-card backup
status + "move your data", My day / Reminders, `appId` in backups, Today swipe-delete + ‹ day ›, craving chip +
10-minute timer notification, fasting Start/End on the card, weigh-in notification answers, Health Connect denial
feedback, onboarding "Step X of Y", GitHub restore under "More ways", tips after restore, S3 polish (rings legend,
steps copy, wrapping chips, number+unit isolation, photo-save snackbar, live barcode scanner).
T323: independent re-audits by fresh agents (first-time shape, all flows) until 0 S1/S2 — see below.

## Coverage (`android/scripts/qa_coverage.py --check`)
**252 / 252 cases (100 %)** — F01–F22. New UI tests use real touches, numeric fields typed one character at a
time, and run in Hebrew where copy matters (F04_M3, F04_U2, F04_B5, F08_G2, F09_U2, F15_U3, F20_U6 …).

## T323 — independent first-time re-audits (fresh agent each round, never shown the work)
| Round | S1 | S2 | S3 | S4 | Fixed in |
|---|---|---|---|---|---|
| 1 | 0 | 6 (past-day writes, chart mirrored in Hebrew, wrong-field error, Claude form, restore lost Claude, folder step without a restore button) | 11 | 3 | b6e0019 |
| 2 | 0 | 6 (weigh-in in quiet hours, refused key looked like "offline", steps tile, coach hidden, newer-backup dead end, past-day meal slot) | 8 | 2 | d7a6b9f |
| 3 | 0 | 4 (deep links dead right after onboarding, no way to edit goal, OnePlus Continue, silent "reminders off") | 5 | 4 | 54d27d7 |
| 4 | 0 | 2 (steps deep link landed far from the switch, steps denial dead end) | 6 | 5 | 3e71dc7 |
| 5 | **0** | **0** | 10 (2 suspected) | 3 | — (kept, listed in `ops/questions.md`) |

## Phase review (independent code reviewer, phase diff)
2 HIGH (End fast on an early fast didn't stick; past-day actions wrote to today), 3 MEDIUM (back-filled meal broke
tonight's fast; dead Start button after an early end; restore named the wrong app for old files), 7 LOW — all
HIGH/MEDIUM and L1/L3/L5/L7 fixed with regression tests (F09_R3, F09_R4, F09_M4, F04_M4, F02_U3).

## Bugs found during the build (fixed, regression tests kept)
- Settings › My day didn't re-arm reminders/Claude after a bedtime change (F22, T318).
- FileProvider static cache leaked between Robolectric tests (photo tests) — cleared around the test.

## Risks
R04 (OnePlus kills alarms): Continue now requires the OnePlus step; reminders-off banner on Today (F06_U1).
R03 (free AI tier): a refused key / retired model is now visible on Today (F05_B7). No new risk.

## Known issues
- F12_G1 (language switch) is load-sensitive in the full Robolectric suite; passes alone; 30 s wait.
- Kept S3s are listed in `ops/questions.md` (T323 rounds 1–4).
- Device-only checks marked **suspected** in `ops/manual-tests.md` › v1.2.0 (OnePlus timing, Health Connect
  screen, GitHub pre-fill, live scanner module).

## Checkpoint
Full local gate green (ktlint, detekt, lint, `:core:test`, `:app` unit + Robolectric + Roborazzi screenshots
light/dark × en/he × 100/200 %, assembleDebug); coverage 252/252; string parity and CopyLintTest green.
Ponytail plugin not installed — manual YAGNI pass: reused the onboarding steps for Settings › My goal and the
Day setup screen for My day, one `SystemIntents` catalogue, one `NoticeBanner`; no new tables, one optional
backup field (`settings.dataRepo`) and one optional envelope field (`appId`), both additive per the contract.

## Recommendation
**Ship v1.2.0** to owner testing; device script `ops/manual-tests.md` › v1.2.0 (Hebrew, OnePlus).
