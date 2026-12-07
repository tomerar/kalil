# QA report — v1.9.3 (013 the Kalil bubble, about, safer calculations)

Date 2026-12-07 · task T650 · branch `013-bubble-brand` · method `docs/qa-strategy.md`, skill `kalil-qa` (seven
shapes). T651 (ponytail, fresh-context review, EGM drift) and T652 (release) follow.

## Scope
013 T641–T649 under Amendments A-1…A-36: F71 icon, splash and notification glyphs; F72 bubble placements; F73 the
KALIL brand theme; F74 early weeks + the SEDENTARY default; F75 the safety check; F76 „על קליל“ and the „איך זה
מחושב?“ links. `specs/013-bubble-brand/qa-flows.md` is now in `android/scripts/qa_coverage.py` › FLOWS, so the full
suite re-checks every flow F01–F76. No real data: personas, fixtures and the SC-C1 60-day fixture only.

## Catalog changes (new ids, nothing renumbered)
The 013 catalog's table had cells without a bullet, and three ids the coverage script cannot read. T650 (assumed,
`ops/questions.md` › v1.9.3 #30):
- First-time is **U** in the script: F74 F1 → **U1**, F76 F1 → **U1**. F75 "G1–G5" → G1…G5, one line each. F75 S1
  (SC-C4) → **E3**.
- New ids for table cells: F71 G3 G4 B1 M1 E3 I2 R1 U1 · F72 M1 E3 I1 U1 · F73 M1 E2 I1 U1 · F74 B1 M1 E2 E3 E4 I1 R1 ·
  F75 B1 E2 I1 U1 · F76 B1 M1 E2 I1 R1 R2.
- F72 B1 reworded: a kind is a closed enum with a compile-time drawable, so "unknown kind / missing picture logs a
  masked warning" has no runtime path; the case checks "no kind → nothing drawn" and "every kind loads at every
  density" (#29).
- F75's table cells "journaled" / "from „שינויים“" read per A-2 (nothing journaled; „בטל“ restores).

## Coverage (`python3 android/scripts/qa_coverage.py --check`: 964/964, 0 missing, 0 planned)
61 cases in F71–F76: 53 [A] with a test whose name carries the id, 8 [D] in `ops/manual-tests.md` › "QA pass 1.9.3 —
icon, colours, about" (F71 G1 G2 I2 R1 U1, F73 U1, F76 R2 U1). The SC-B3 device walk stays in "QA pass 1.9.3 — bubble
placements".

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| F71 Icon, splash, glyph | 2/2 A + 2 D | 1/1 A | 1/1 A | 3/3 A | 1/1 A + 1 D | 1 D | 1 D |
| F72 Placements | 1/1 A | 1/1 A | 1/1 A | 3/3 A | 1/1 A | — | 1/1 A |
| F73 Colours | 1/1 A | — | 1/1 A | 2/2 A | 1/1 A | — | 1 D |
| F74 Early weeks + activity | 2/2 A | 1/1 A | 1/1 A | 4/4 A | 1/1 A | 1/1 A | 1/1 A |
| F75 Safety check | 5/5 A | 1/1 A | 1/1 A | 3/3 A | 1/1 A | 1/1 A | 1/1 A |
| F76 About + links | 2/2 A | 1/1 A | 1/1 A | 2/2 A | 1/1 A | 1/1 A + 1 D | 1 D |

**Tests added in T650 (18, ids in the names):**
- `F72BubbleQaTest` (5): F72_B1 (no kind → no bubble; every kind loads at mdpi…xxxhdpi), F72_M1 (Water and Movement with
  nothing logged → only the header bubble), F72_E3 (dark: one FOOD bubble, 48 dp clear of every number), F72_I1 (state
  save/restore while the float runs → one bubble that floats again), F72_U1 (empty Food day at 100 % and 200 %: the
  bubble is silent for TalkBack, every meal has a named 48 dp "Add to …").
- `F71WelcomeLargeTextTest` F71_E3 (Hebrew, 200 %: RTL, WELCOME bubble, „קליל“, „קליל. ושבע.“, every button reachable
  and 48 dp).
- `F73ThemeSwitchTest` F73_M1 (KALIL → Forest → KALIL by day and night: the roles return exactly, data colours never
  change), F73_I1 (a switch back to KALIL is saved before the reveal; process death keeps it).
- `:core` `F74EarlyWeeksQaTest` F74_B1 (weigh-ins only in days 0–13 → day 27 `EARLY_WEEKS`, days 28–40 the honest
  "no weigh-ins" `DATA` reason, never `EARLY_WEEKS`), F74_E1 (extra intake on day 12/13 changes nothing, on 14/15/27 it
  does).
- `F74EarlyWeeksAppTest` F74_E2 (created 02:30 → logical day 0 → first update on day 28; control: 04:30 → day 35), F74_E3
  (Asia/Jerusalem, DST on day 19 → runs on 0/7/14/21 early, first update on day 28), F74_I1 (day 28's run dies before its
  one write → day 29 writes the week's single `Updated` row; another start that week writes nothing), F74_R1 (an old
  backup merged into a new install: fresh `createdAt`, 2026 data → `Updated`, no `EARLY_WEEKS`).
- `F74SetupActivityTest` F74_U1 ×2 (en, he: SEDENTARY selected, the other three not, `act_hint` on screen).
- `F76AboutStateTest` F76_I1 (BMI „למה?“ open at the end of the page survives a state restore; the scroll stays),
  F76_R1 (a link landed on BMI, he scrolled to the top, restore → still the top; no second jump).

Existing tests got their case ids in the name (bodies unchanged; Roborazzi capture names are explicit, so no golden
moved): T644ColdStartBlink/App (F71 G3, G4, I1), T641 + T492 (F71 B1, M1, E1), BrandIconScreenshotTest (F71 E1),
T645BubblePlacementTest (F72 G1 on 33 rows; F72 E1 on the walker and the medication row), F72BubbleFramesTest (F72 E2
×3), ThemeQualityTest (F73 G1, E1, E2), ScC1Golden / EarlyWeeks / ScC1TargetHistoryGolden / EarlyWeeksWeeklyTarget /
SetupViewModel (F74 G1, G2, M1, E4, U1), T647SafetyCheck / Privacy / App / Ui + CopyLint (F75 B1, E2, E3, U1),
T648AboutTest + MethodConstantsTest (F76 G2, E1, E2).

## Success criteria → tests
- **SC-B1** `BrandIconScreenshotTest` „SC-B1 launcher icon at 48 dp - daily, alpha and themed, on light and dark“ and
  „SC-B1 FR-B02 notification glyphs at 24 dp and 24 px“; `T492AppLabelTest` F71_B1 (the themed icon has its own
  monochrome layer) and F71_M1 ×2 (alpha label + slate background differ).
- **SC-B2** `F72BubbleFramesTest` F72_E2 ×3 (reduce-motion, off-screen, background = 0 frames) + 5 (frames while seen,
  GLOW, resume, `animate = false`, screenshot rest pose); `T644ColdStartBlinkTest` F71_I1 (no blink under reduce-motion);
  `F72BubbleQaTest` F72_I1.
- **SC-B3** `T645BubblePlacementTest` (74 = 37 placements × 100 %/200 %; F72_G1 rows, F72_E1 „SC-B3 the walker catches a
  bubble next to a calorie number“ and „rows 18 30 31 E16 medication screens, card, tasks and intro - none“, A-36 safety
  screens); `F72BubbleQaTest` F72_E3; medication notifications: `F71MedicationGlyphTest` F71_E2 ×2 and
  `T644NotificationIconsTest` A-27 ×2 (`ic_stat_plain`, never the bubble glyph); goldens `BubblePlacementScreenshotTest`.
- **SC-B4** `ThemeQualityTest` „F14_G3 F73_G1 30 schemes - text pairs reach AA“, „F14_G2 F73_E1 data colors stay
  distinct…“ (body unchanged), F73_E1 data graphics / data distinctness, F73_E2 mint never text on cream + contrast
  levels; goldens re-recorded in T642–T649 and verified by `:app:verifyRoborazziDebug` in the gate.
- **SC-B5** `T641BubbleAssetsTest` F71_B1 F71_E1 (the export ≤ 1,500,000 bytes: 395,848 after T644) and the APK
  measurement below.
- **SC-C1** `:core` `ScC1GoldenTest` F74_G1 ×2 (60-day fixture byte for byte; null / 400 days ago / Merge case) + 2;
  `EarlyWeeksTest` F74_G1 (null = old planStart every day), F74_M1 (a plan before 1.9.3 is an existing plan); app
  `ScC1TargetHistoryGoldenTest` F74_M1 (`target_history` rows incl. reason text and `algorithmVersion` 1).
- **SC-C2** `EarlyWeeksTest` F74_G2 (day 27 `EARLY_WEEKS`, day 28 `Updated`) and „every day before day 28 is
  EARLY_WEEKS“; `EarlyWeeksWeeklyTargetTest` F74_G2 (first update = the run on day 28); `F74EarlyWeeksAppTest` F74_E2,
  F74_E3, F74_I1; `F74EarlyWeeksQaTest` F74_B1.
- **SC-C3** `:core` `MethodConstantsTest` F76_E1 ×2 (every constant in `docs/nutrition-method.md` = the `:core` value;
  the parser catches drift).
- **SC-C4** `T647SafetyPrivacyTest` F75_E3 ×6 (onboarding accept, decline, settings + undo, the card, process death, the
  search finds a planted answer) over Room incl. `change_journal`, DataStore, the device-local dir, backup JSON, repo
  export, coach context and crash log; `T647SafetyAppTest` F75_E3 SCC4_bundle (saved-instance Bundle);
  `T647SafetyUiTest` F75_E3 „SC-C4 A-12 no code path can save, log or send an answer“; `T647SafetyCheckTest` „A-12 the
  state and the undo snapshot print no answer“; `:core` `SafetyCheckTest` „A-12 toString never names an answer“.

## Owner's definition of done
- **Targets identical to 1.9.2:** the SC-C1 goldens above (core + app), green.
- **A new profile's first adaptive update falls on day ≥ 28:** the SC-C2 tests above; also across the 04:00 logical day
  (F74_E2), a DST change (F74_E3) and a killed Sunday run (F74_I1: the next start, day 29).
- **No safety answer stored anywhere:** the SC-C4 tests above (every path incl. process death).
- **No bubble next to a number or on a medication screen:** the SC-B3 tests above; medication notifications use
  `ic_stat_plain`.
- **APK growth ≤ 1.5 MB:** beta-channel release build (`KALIL_CHANNEL=beta :app:assembleRelease`, R8, at
  T650's tree) = 21,736,720 bytes vs 1.9.2-beta.116 21,236,196 → **+500,524 bytes (+489 KB) of 1,500,000** (after T645 it
  was +397,412; T646–T649 added about 103 KB of code and strings). T652 measures the final beta again (A-31).
- **Never „מאושר ע״י דיאטנים“:** `CopyLintTest` „T648 A-25 no dietitian approval claim in any string or in copy_md“
  (the A-25 list, case-insensitive). A grep of `res/values*/` finds none; the only hit in the repo is the rule itself in
  `docs/nutrition-method.md` (header).

## Bugs
No product bug found by the T650 cases (BUG-112 stays free). Exploratory note, not a 1.9.3 case and not reproduced:
after a real process death on „איך קליל מחשב“ the page draws before its numbers load (`calc == null` → only the intro),
so the lazy list may restore to the top instead of his scroll; a rotation keeps the view model, so F76 I1 is green.
For T651 to weigh.

## Gate
`ops/build-log.md` › v1.9.3 › T650 (two consecutive full gates, counts there).

## Recommendation
**Ship** to T651/T652 with both gates green; the owner confirms `ops/questions.md` › v1.9.3 #1–#30 in the T652 question
round (none blocks: each is the as-built or safer option).
