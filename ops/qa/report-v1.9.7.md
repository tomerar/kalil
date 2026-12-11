# QA report — v1.9.7 (016 the medication area, from zero)

Date 2026-12-11 · builder run T720–T736 · branch `016-medication-area` · method `docs/qa-strategy.md`, skill
`kalil-qa`.

## Scope
016 T720–T736 under Amendments A-1…A-37: F91 (the week and the hero), F92 (reminders and their actions), F93 (the mark
sheet), F94 (the estimated level and weight by dose), F95 (feeling, hunger, the hard day), F96 (the form, supply,
reminders, ending a treatment), F97 (privacy and nothing lost). The 1.8 module flows F46–F56 re-run in the full suite;
where their screens moved into the area, their tests moved with them (cases listed in the build log, T734d/T735/T736).
Every earlier flow F01–F90 is re-run by the full suite. Cross-cutting: he/en, light/dark, 100/200 %, TalkBack, RTL,
60 dp site buttons, per-keystroke typing in the form.

## Coverage (`qa_coverage.py`: 1227/1228)
`specs/016-medication-area/qa-flows.md` is in `FLOWS`. F91–F97: 81 cases, all covered (the [D] U1 cases in
`ops/manual-tests.md` › "QA pass 1.9.7"). The one missing case overall is **F90 E1** (the 1.9.6 chart Macrobenchmark,
phone only). The new `MedAreaOpen` Macrobenchmark compiles and runs on the phone (same section).
`MedScreenMapLedgerTest` (F97_R1) checks that all 40 rows of `screen-map.md` cite a test that exists, or a manual case.

## Findings in the pass (all fixed, each with its test)
- **R-1 (High)** `ScheduleTimeline` called `LocalDate.ofInstant` (API 34): a crash on Android 10–13. Fixed; the new
  `:core` `AndroidApiGuardTest` keeps API ≥ 31 calls out of `:core`.
- **R-2** the change bar's "added doses" after buying a pack was wrong once a dose had been taken (red first).
- **R-3** the 5-active refusal had no words; the change list could not open a medication change.
- **R-4** a follow-up delivered late after 22:00 still posted (red first, at 22:10).
- **R-5** posted notices stayed after the medication ended, its evening notice was turned off, or its day moved.
- **R-6 / D16-02** three different week-back floors → `MarkTime.floor`.
- **R-7** a dose journaled with its medication row could read as a medication edit (red first).
- **D16-01** an early mark (≥ 2 days) now says its reminder won't ring (A-26); **D16-03** the About footer; **D16-04**
  the task title counter; **D16-05** a daily injection's dose line and pill supply words.
- Design/a11y S2 DS-1…DS-6 (area colour leaks, chips without ✓, the 101 dial inside „מיד“, dose-band labels at 200 %).
Details: `docs/reviews/2026-12-11_016-reviews.md`.

## Reviews
Goldfish (T720), fresh (R-1…R-7), EGM drift (D16-01…08), ponytail (PT-01…12), design critique + accessibility
(DS-1…16). Kept for the owner: questions #38–#43 (`ops/questions.md`).

## Data safety
Schema 7 (`MIGRATION_6_7`, additive; `FROZEN_V7_SHA256` set), backup format 5 (T721/T722 tests: 4 → 5 import, round
trip, `BackupScope.REPO` keeps every medication table out of the data repo). Every write through `ChangeWriter`; every
change revertible from „שינויים“. No medication outside the area, its More tile and its notifications (SC-MA1:
`T733TodayWithoutMedTest`, pixel for pixel), `setLocalOnly` on module notifications. Copy §L banned words: `MedCopyTest`.

## Release gate (`docs/qa-strategy.md` §6)
0 open S1/S2. Full suite: `:core` 1261, `:app` 3320 (1 skipped as before), ktlint, detekt, lint, Roborazzi (48
`med_*` goldens re-recorded and reviewed; no other golden changed). `BUG191WalkRotationAppTest` timed out once under
full-run load and passed alone and on three reruns. Open: the owner's phone check and one real week (SC-MA9,
`ops/manual-tests.md` › "QA pass 1.9.7"), `MedAreaOpen` and F90 E1 on the phone.
