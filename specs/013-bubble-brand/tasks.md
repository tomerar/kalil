# Tasks: the Kalil bubble + about + safer calculations (013) → v1.9.3

**Inputs:**
- [spec.md](./spec.md): P16, FR-B01…B09, FR-I01…I02, FR-C01…C04, SC-B1…B5, SC-C1…C4.
- [plan.md](./plan.md).
- [copy.md](./copy.md).
- [qa-flows.md](./qa-flows.md): F71–F76.
- `docs/nutrition-method.md`.
- The assets in `docs/brand/bubble/chatgpt/`.
- The visual preview the owner approved: https://claude.ai/artifact/7xE64HvVxZv4FCFKqn3Gnb.

**Status:** ready once 1.9.2 is merged to `main`. Builders never wait (CLAUDE.md). An open point:
- takes the recommended option;
- is logged in `ops/questions.md` ("assumed, to confirm");
- is asked once, at the end.

**Rules**
- **No schema or backup change.** If a task seems to need one: stop it, log it, take the no-schema route.
- **Pure logic in `:core`, test-first.** Log red → green in `ops/build-log.md` under "## v1.9.3 (013)".
- **Every write goes through `ChangeWriter`.** The architecture test (R61) stays green.
- **Regression-first:** before T646 changes `AdaptiveTdee`, add the SC-C1 golden (a 60-day fixture, today's output).
- **UI:** per P1–P16, design-system §P/§Q and kalil-screen. That means he/en, RTL, 200 % font, TalkBack, 48 dp, light/dark, „…“ quotes, bidi-isolated numbers, and per-keystroke typing in UI tests.
- **Commits:** one task = one commit with its id, `[skip ci]`; local gate (D-50).

## Phase 0
- [x] **T640 STEP 0**
  - EGM Goldfish review of spec, plan, tasks, qa-flows, copy and `docs/nutrition-method.md`; accepted findings go to `## Amendments` (binding).
    *Done: `docs/reviews/2026-12-06_013-goldfish-review.md`, G13-01…G13-36 → A-1…A-36.*
  - Re-check every file:line in plan.md. *Done (each fixed line says "re-checked T640").*
  - Build the **FR-B05 map**: every screen and empty state, with what it shows today and what it will show.
    *Done: [placement-map.md](./placement-map.md) §1–§2.*
  - List every `setSmallIcon` call, and mark the medication ones. *Done: [placement-map.md](./placement-map.md) §3.*

## Phase 1 — look
- [x] **T641 Assets.** Write `android/scripts/export_bubble.py` (plan §1) and run it. Commit the outputs and delete the old vector drawables and the launcher colour. Check the size budget (SC-B5).
  *Done: 52 WebP files, 372,594 bytes (APK entries +370,122 bytes); `export_bubble.lock.json` + `T641BubbleAssetsTest`.*
- [x] **T642 Theme.** *Done: gen-colors.mjs brand (A-9), ThemeQualityTest +3, 740 KALIL goldens re-recorded.*
  - Brand colours in `Color.kt`; the KALIL scheme in light and dark (FR-B06).
  - `ThemeContrastTest` covers all five themes at AA.
  - The data-colour separation test is unchanged and green.
- [x] **T643 `KalilBubble`.** *Done: `ui/components/KalilBubble.kt`, `EmptyState(bubble)` (A-35), T643KalilBubbleTest 4 + F72BubbleFramesTest 8, 16 goldens.*
  - The `BubbleKind` enum and the asset map (plan §2), with a test that every kind resolves to a drawable.
  - Sizes, idle float and GLOW pulse; reduce-motion, off-screen and background mean no frames (SC-B2, a test with a frame clock).
  - Previews he/en, light/dark.
- [x] **T644 Icon, splash and notifications.**
  *Done: `values-v31/themes.xml` ink splash, `ui/ColdStartBlink.kt` (blink frame via export_bubble.py), 4 medication calls → `ic_stat_plain`; F71MedicationGlyphTest 2 + T644NotificationIconsTest 2 + T644ColdStart* 6 + BrandIconScreenshotTest 4 (3 goldens).*
  - Adaptive icon, monochrome, and the alpha slate background.
  - Splash background, and the cold-start blink overlay (reduce-motion → none).
  - `ic_stat_kalil` everywhere, except medication notifications, which get `ic_stat_plain`.
  - Icon screenshot tests at 48 dp and 24 px (SC-B1).

## Phase 2 — placements
- [x] **T645 Placements per the T640 map** ([placement-map.md](./placement-map.md); FR-B05 as amended by A-3, A-4, A-13, A-16…A-22, A-36).
  *Done: 21 placements (15 screen rows + E1/E2/E3/E6/E7/E8; splash/blink in T644; About + safety check are T648/T647); `T645BubblePlacementTest` 74 (37 × 100/200 %); `BubblePlacementScreenshotTest` 14 (+ `changes_sheet_empty`), 10 goldens re-recorded; question #16.*
  - Each placement replaces or fills; nothing is added.
  - The SC-B3 semantics test walks every placement and asserts there is no calorie, weight, protein or BMI text node in the same row or within 48 dp, and no bubble on any medication route.
  - Screenshot checklist in `ops/manual-tests.md` › "QA pass 1.9.3".

## Phase 3 — calculations and safety
- [x] **T646 `:core` early weeks + activity default** (FR-C01, C02). *Done: golden T646a first (88e3088); `planStart`, `EARLY_WEEKS`, SEDENTARY default; questions #17–#18.*
  - Write the SC-C1 golden first.
  - Then the tests: `planStart` null, old `planStart`, a new profile on day 27 (`EARLY_WEEKS`) and on day 28 (first update), a restore that keeps `createdAt`, and the activity default.
  - Wire `WeeklyTarget.kt`; add the activity hint line and the per-level examples.
- [x] **T647 Safety check** (FR-C03).
  - `:core` `SafetyCheck` test-first: every answer and combination, plus "stricter already set → no offer".
  - The onboarding step (before the target), Settings › יעדים › „בדיקת בטיחות“, and the one-time existing-user card (dismissal in DeviceLocalStore).
  - Offers are applied as one ChangeWriter group and are revertible.
  - SC-C4: after every path, grep Room, DataStore, the backup JSON and the crash log for the answers. Nothing may be found.
  *Done: `:core` `SafetyCheck` (offers + apply, D-91 grid), `SafetyApplier` (existing writers, in-memory undo per A-2 — not a ChangeWriter group), onboarding step after the profile save (A-5), Settings › „היעד שלי“ button (A-15), home card after „מה זז“ (A-32); answers only in ViewModel memory; SC-C4 scans Room, DataStore, DeviceLocalStore, backup JSON, data-repo export, coach, logs, crash report and the saved-instance Bundle — nothing found; questions #19–#25.*

## Phase 4 — about
- [x] **T648 „על קליל“** (FR-I01, FR-I02).
  *Done: `ui/about/` (AboutDest, three pages, `CalcExplain` from `CurrentTarget`), links on Today / Progress / Settings › „היעד שלי“; copy.md + nutrition-method.md per A-7/A-10/A-24/A-26/A-30; `MethodConstantsTest` (SC-C3); A-25 ban; questions #26–#28.*
  - A More row, then three pages.
  - „איך קליל מחשב“ shows the user's own numbers through existing `:core` results, with a „למה?“ expander and a source per section.
  - Three „איך זה מחושב?“ links.
  - SC-C3: the constants test against `docs/nutrition-method.md`.
- [x] **T649 What's new + consistency pass** (FR-B09, B08). *Done: `whats_new_version` 1.9.3 with one line (`string-array whats_new_items`); token audit fixes (`AreaCard`, `StoryScreen`, About footer); D-65 files → `docs/brand/archive/`; goldens regenerated once, no diff after the token fixes.*
  - One line in `WhatsNew`.
  - Audit every screen against the tokens; fix only differences.
  - Retire the D-65 files to `docs/brand/archive/`.
  - Regenerate the goldens once.

## Phase 5 — release
- [x] **T650 QA.** F71–F76 in seven shapes, registered in `android/scripts/qa_coverage.py`. The whole suite F01–F76 must be green. *Done: `qa_coverage.py --check` 964/964 (61 new cases, 8 [D] in `ops/manual-tests.md`); `ops/qa/report-1.9.3.md`; double gate green twice at ee90719.*
- [x] **T651 Reviews.** `/ponytail-review`, an independent fresh-context reviewer, and `/egm:egm-drift-report`. Fix the accepted findings. *Done: `docs/reviews/2026-12-07_013-fresh-review.md` (R-1…R-14), `2026-12-07_013-ponytail-review.md` (PT-1…PT-11), `2026-12-07_013-design-review.md` (DS-1…DS-27), `2026-12-07_013-drift-report.md` (D13-01…D13-11, gate pass with conditions; Resolution filled at T652); BUG-112…BUG-131; double gate green twice at 66fc990.*
- [x] **T652 Release checkpoint 1.9.3.** *Done: drift fixes D13-01…D13-11 (80d8fc1), REL docs (6d305b7), gate after the bump green, local beta 1.9.3-beta.117 (+522,008 bytes vs 1.9.2-beta.116), migration proof in the build log; the AskUserQuestion round is the release owner's.*
  - Version, CHANGELOG he/en, README (new icon and tagline).
  - Mark decisions D-99…D-102 and risks R72…R76 as built; update CLAUDE.md state and design-system §Q.
  - Local beta, sent to the owner as a chat file.
  - Then ONE AskUserQuestion round (spec › Assumed, plus screenshots of: icon, welcome, Food header, empty state, About › calc page, safety check).

## Amendments
(T640 adds the accepted Goldfish findings here. They are binding.) From the Goldfish review
`docs/reviews/2026-12-06_013-goldfish-review.md` (T640, 2026-12-06). Where an amendment and the spec/plan disagree, the
amendment wins. Placements: [placement-map.md](./placement-map.md).

- **A-1** (T646, FR-C01, R75, SC-C1; G13-01, S1) `planStart` = the earliest of the logical day of `profile.createdAt`, the
  earliest live `weight_entry.logicalDay` and the earliest live `target_history.weekStart` (a reinstall + Merge restore
  keeps a fresh `createdAt`). Tests: new profile (SC-C2), fresh `createdAt` with 60 days of weights (= `planStart` null),
  Replace restore. *(As built: R-1, BUG-112: the weigh-in's `createdAt`, not its `logicalDay`; question #17 / R-5:
  `AdaptiveTdee.EARLY_WEEKS_FROM` = 2026-12-07, an earlier plan → `planStart` null.)*
- **A-2** (T647, FR-C03, F75; G13-02, S1) Offers are **not** journaled (the profile is not a journaled table; no new
  `Area`). Apply with the existing writers: `ProfileRepository.save` (pace, floor, protein) and the Progress maintenance
  path (`profiles.save(mode = MAINTENANCE)` + `WeeklyTarget.startMaintenance()`), after a before → after view. The result
  screen's „בטל“ restores the in-memory before-snapshot (profile; the `target_history` row restored or tombstoned). No
  label „בדיקת בטיחות“ anywhere; drop copy key `safety_journal`. F75 R1/M1 read "„בטל“ restores; one apply, one undo".
- **A-3** (T645, FR-B05, SC-B3; G13-03, S2) No header bubble on Food, Weight or Progress. Header SMALL on Water,
  Movement, Settings › „גיבוי“, „אימונים“ (WATCH), „היום שלי“ (FASTING). An empty-state bubble hides the header bubble.
  Empty: Weight no weigh-ins → WEIGHT LARGE; Progress weight tab / insights → PROGRESS LARGE; Food day with no entries →
  FOOD **MEDIUM** after the meals with 48 dp padding above and below.
- **A-4** (T645; G13-04, S2) Onboarding: Welcome → WELCOME LARGE (+ wordmark, tagline); Your day → MORNING LARGE;
  Photo (last) → NICE_JOB LARGE; Folder, Profile/Goal, Safety, Reminders → none.
- **A-5** (T647; G13-05, S2) The onboarding safety step runs right after the profile save (`OnboardingSetupRoute` →
  safety → `OnboardingDayRoute`), with its own ViewModel (no `SavedStateHandle`, no `rememberSaveable`, no nav argument);
  never in `SetupRoute` editing mode. Finishing it writes only `safetyCheckDone` to `DeviceLocalStore`, which also hides
  the existing-user card.
- **A-6** (T648, FR-I01; G13-06, S2) Reuse the existing `MoreItem.ABOUT` row (label `about_row`); replace its dialog with
  `AboutDest(section)`. Page 1 ends with the existing `AboutSection()` content unchanged (version, What's new, crash share,
  data credits, diagnostics). Settings' `AboutSection()` stays.
- **A-7** (T648, copy §1; G13-07, S2) `about_what_body` he: „קליל עוזר לך לרשום מה אכלת בכמה שניות, לראות את המגמה ולא את
  הקפיצות, ולהתקדם בקצב בטוח. בלי פרסומות, בלי חשבון — הנתונים שלך נשארים בטלפון ובגיבוי שלך, ויוצאים מהם רק אם חיברת את
  Claude בעצמך. קליל לא שופט, לא מתקן אותך ולא נותן דיאטה.“ en: "Kalil helps you log what you ate in seconds, see the trend
  instead of the jumps, and move at a safe pace. No ads, no account — your data stays on your phone and in your own
  backup, and leaves only if you connect Claude yourself. Kalil doesn't judge, scold, or give you a diet."
- **A-8** (T646; G13-08, S2) `EARLY_WEEKS` iff `NotEnoughData`, `planStart != null` and `today < planStart + 28`; it wins
  over `NO_WEIGH_INS`. Stored code `EARLY_WEEKS;weighins=…;complete=…;required=…;history=…`. `WeeklyTargetWorker.message`
  and Progress `reasonText` show new key `reason_early_weeks` (text = `calc_early`, he/en).
- **A-9** (T642, FR-B06, F73; G13-09, S2) `Color.kt` and `KalilSchemes.kt` are generated: put the brand in
  `android/tools/gen-colors.mjs` for all six KALIL schemes (3 contrast levels × light/dark) and regenerate. Extend
  `ThemeQualityTest` (F14_G3 and the data-colour tests) — no new `ThemeContrastTest`; add "mint never text on cream".
- **A-10** (T648, copy §2; G13-10, S2) New/changed keys: `calc_floor` + `calc_at_maintenance` ("Your floor is at or above
  what keeps your weight, so your target is maintenance: {maint}." / „הרצפה שלך גבוהה או שווה למה ששומר על המשקל, אז היעד
  הוא שמירה: {maint}.“), `calc_weekly` ("…usually at most 150 calories a week; faster only to keep the pace safe." /
  „…בדרך כלל עד 150 קלוריות בשבוע; מהר יותר רק כדי לשמור על קצב בטוח.“), `calc_protein_set` ("Your protein target: {protein} g
  a day. The starting rule is 1.6 g per kg of goal weight." / „יעד החלבון שלך: {protein} גרם ביום. כלל ההתחלה הוא 1.6 גרם לכל
  ק״ג ממשקל היעד.“) when the stored value ≠ the rule, `calc_learned` ("After learning from you: about {estimate} a day keeps
  your weight stable." / „אחרי שלמד ממך: כ-{estimate} ביום שומרים על המשקל.“), `calc_rest_days` ("Sick, travel and break days
  never change the target." / „ימי מחלה, נסיעה והפסקה לא משנים את היעד.“). Values: `CurrentTarget.initial` (BMR, formula
  maintenance), `TargetResult.deficitKcal`, `CurrentTarget.kcal`, latest live `estimatedTdee`.
- **A-11** (T647; G13-11, S2) „בדיקת בטיחות“ run again with "none of these" while the profile is in MAINTENANCE and the
  goal is below the trend offers `BackToLoss` („חזרה לירידה במשקל“ / "Back to losing weight"), same applier and undo.
- **A-12** (T647, SC-C4, F75 S1; G13-12, S2) The SC-C4 test runs every path incl. process death (`recreate()`) and
  searches answer enum names and labels (he/en) in all Room tables incl. `change_journal`, DataStore, the
  `DeviceLocalStore` dir, the saved-instance `Bundle`, the backup JSON, the repo export, the coach context and the crash
  log. `SafetyAnswer` and the UI state override `toString()` without answers.
- **A-13** (T645; G13-13, S2) No bubble on `Celebration` (over Today's kcal; NEW_LOW is a weight event).
- **A-14** (T644, FR-B03; G13-14, S3) Add `res/values-v31/themes.xml` (`android:windowSplashScreenBackground` ink); no
  splash library. The blink overlay: launcher cold start only (not notification, shortcut, tile, widget, deep link), not
  during onboarding, ≤ 500 ms, never consumes touches, none under reduce-motion. *(As built, R-7 / BUG-124: API ≥ 31 only,
  no ink overlay on API 29–30; `ui/ColdStartBlink.kt` via `MainActivity`.)*
- **A-15** (T647, T648; G13-15, S3) "Settings › יעדים" = Settings › „היעד שלי“ (`SetupRoute` editing): two text buttons under
  the target preview, editing mode only: „איך זה מחושב?“ and „בדיקת בטיחות“.
- **A-16** (T645; G13-16, S3) CLOSED MEDIUM on the close-day sheet only in the all-logged state (no open-meal rows, no
  pending photos).
- **A-17** (T645; G13-17, S3) CRAVING MEDIUM beside the countdown in the wait state only; hidden if kcal text is within 48 dp.
- **A-18** (T645; G13-18, S3) No "Claude reading" placement: THINKING LARGE on the Claude feed's empty state; OOPS MEDIUM on
  the Claude-meal problem screen.
- **A-19** (T645; G13-19, S3) Food search with no result: no bubble.
- **A-20** (T645; G13-20, S3) FASTING SMALL on Settings › „היום שלי“; WATCH SMALL on Settings › „אימונים“ (the Health
  section's place).
- **A-21** (T643, T645; G13-21, S3) SICK_DAY / BREAK MEDIUM replace the icon of Today's CALM hero (the only Today
  placement), hidden while the medication card shows or a number is within 48 dp; Travel none. BREAK = `moods/draft_12.png`
  (the suitcase `companions/30.png` is not exported).
- **A-22** (T648, T649; G13-22, S3) „על המותג“ is the one exception to one-per-screen: a static row of the 8 moods, no
  motion; §Q gets the line.
- **A-23** (T648, SC-C3; G13-23, S3) Constants `where`: `Bmr.KG/CM/AGE/MALE/FEMALE`; those, `PROTEIN_G_PER_KG`, `KEEP`, `NEW`
  become `internal`. Multi-value cells split on `–` or ` / ` in `where` order (`SafetyCheck.BF_MAX_PACE`,
  `SafetyCheck.BF_MIN_FLOOR`). The test reads the file via a system property + `inputs.file` (like `kalil.bankCsv`).
- **A-24** (T648; G13-24, S3) Fix `docs/nutrition-method.md` §1.4 (maintenance can sit below the floor; the floor default is
  for new profiles), §2 (PACE exception; rest days excluded), §4 (stored protein).
- **A-25** (T648, R74; G13-25, S3) CopyLintTest bans `מאושר ע״י`, `מאושר ע"י`, `מאושר ע'י`, `מאושר על ידי`, `באישור דיאטנ`,
  `approved by`, `dietitian-approved`, `dietitian approved`, `endorsed by` (case-insensitive), not the disclaimer.
- **A-26** (T648; G13-26, S3) `about_brand_body` ends he „…היא שמחה איתך, אף פעם לא כועסת, ולא יושבת ליד מספרים.“ en "…happy
  with you, never angry, and never sits next to a number."
- **A-27** (T644, F71 E2; G13-27, S3) Icons per placement-map §3: 4 medication calls → `ic_stat_plain` (incl. both public
  versions); the test asserts main and public icons and that nothing else uses `ic_stat_plain`. Widget glyph and large
  icon: no-ops.
- **A-28** (T646; G13-28, S3) Two goldens before code: `:core` (`AdaptiveResult` list) and app (`WeeklyTarget.runIfDue` →
  `target_history` rows incl. reason text and `algorithmVersion`); replay with `planStart` null, 400 days ago and the A-1
  Merge case. `ALGORITHM_VERSION` stays 1.
- **A-29** (T641; G13-29, S4) Export only placed kinds: not REMINDERS, not `companions/30.png`, not `draft_05`/`draft_07`.
- **A-30** (copy; G13-30, S4) Kalil is masculine: „איך קליל מחשב“ (title, key `calc_title`, About page name).
- **A-31** (T641, T652; G13-31, S4) Moods are 1254²; delete `res/drawable/ic_stat_kalil.xml`; `ic_stat_plain` = holes filled in
  the script; measure the beta APK vs 21,236,196 bytes as well as the script budget.
- **A-32** (T647; G13-32, S4) The existing-user card may show once more after a reinstall (device-only); accepted.
- **A-33** (T646; G13-33, S4) Test: editing a LIGHT profile keeps LIGHT.
- **A-34** (T646, SC-C2; G13-34, S4) Day 0 = `planStart`; `weekly(today = planStart + 27)` → `EARLY_WEEKS`, `+ 28` → `Updated`.
- **A-35** (T645, T649; G13-35, S4) `EmptyState(…, bubble: BubbleKind? = null)`; design-system Part B §8 points to §Q.
- **A-36** (T645, T647; G13-36, S4) No bubble on safety-check screens or the safety card.
