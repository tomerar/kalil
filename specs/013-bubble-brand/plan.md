# Plan: the Kalil bubble + about + safer calculations (013) → v1.9.3

**Spec:** [spec.md](./spec.md). **No schema or backup change:** `FROZEN_V6_SHA256` and the backup goldens stay untouched (prove it with kalil-migration's check). File references were checked against `main` on 2026-12-05 and **re-checked T640** against `main` 0ab3219 (1.9.2); paths are under `android/app/src/main/kotlin/app/kalil/` unless said. Amendments A-1…A-36 in tasks.md win.

## 1. Asset pipeline (T641)
- **Source:** `docs/brand/bubble/chatgpt/`, PNG with real alpha: icons and companions 1024², moods 1254² (re-checked T640). Never edit these. Re-export from them only.
- **The script:** one export script, `android/scripts/export_bubble.py`, using Pillow and run once by hand. Its output is committed and its inputs are listed in its header. It:
  - **Launcher:** writes `ic_launcher_foreground.webp` and `ic_launcher_background.webp` at 108 dp per density (mdpi 108 px … xxxhdpi 432 px) into `res/mipmap-*`. It writes `ic_launcher_monochrome.webp` from `icon-monochrome.png`, recoloured to white and alpha, as the platform expects.
  - **Alpha builds:** writes `src/debug/res/mipmap-*/ic_launcher_background.webp`, a slate version of the background: the same gradient, desaturated to `#3E4C47`→`#56645F`. It replaces today's debug `kalil_launcher_background` colour.
  - **Notification glyph:** writes `ic_stat_kalil.webp` at 24 dp per density (24…96 px) from `ic-stat.png`. It also writes `ic_stat_plain.webp`, the same silhouette with the face holes filled, for medication notifications (P13: no face there). This adds to spec FR-B02.
  - **Bubble art:** writes the `BubbleKind` assets to `res/drawable-nodpi/bubble_<kind>.webp` at 480 px (LARGE 160 dp × 3). The SMALL and MEDIUM sizes downscale at runtime from the same file (one file per kind keeps the APK small).
  - **Moods:** mood drafts are scaled by 0.94 around the centre on export (they sit 6 % over the safe radius). The companions are used as they are.
  - **Format:** WebP lossless for the icons; for the bubbles, WebP quality 90 with alpha.
  - **Budget:** it prints the total size and fails if it is over 1.5 MB (SC-B5).
- **Adaptive icon:** `res/mipmap-anydpi/ic_launcher.xml` keeps its structure and points to the new mipmaps. Today's `res/drawable/ic_launcher_foreground.xml` and `res/drawable/ic_launcher_monochrome.xml` vector drawables are deleted, and so is `res/drawable/ic_stat_kalil.xml` (A-31). `@color/kalil_launcher_background` goes away in main (`res/values/colors.xml:9`) and in debug (`src/debug/res/values/colors.xml:5`) (re-checked T640).

## 2. `BubbleKind` asset map

| BubbleKind | Source file |
|---|---|
| WELCOME | `moods/draft_02.png` |
| MORNING | `moods/draft_03.png` |
| NICE_JOB | `moods/draft_01.png` |
| NUDGE | `moods/draft_08.png` |
| OOPS | `moods/draft_06.png` |
| CLOSED | `moods/draft_09.png` |
| GLOW | `moods/draft_10.png` |
| SLEEPY | `moods/draft_12.png` |
| THINKING | `companions/14.png` |
| SAFE | `companions/16.png` |
| FOOD | `companions/18.png` |
| WATER | `companions/19.png` |
| WEIGHT | `companions/20.png` |
| MOVEMENT | `companions/21.png` |
| PROGRESS | `companions/22.png` |
| FASTING | `companions/23.png` |
| PHOTO | `companions/24.png` |
| REMINDERS | `companions/25.png` |
| BACKUP | `companions/26.png` |
| WATCH | `companions/27.png` |
| CRAVING | `companions/28.png` |
| SICK_DAY | `companions/29.png` |
| BREAK | `companions/30.png` |
| SETTINGS | `companions/31.png` |

- **Not used:** `moods/draft_05.png` (clipboard) and `moods/draft_07.png` (an older notebook). FOOD and WEIGHT cover them.
- **Moments 32–40:** if they arrive before T647, they become `MILESTONE, FIRST_WEEK, GOAL, WHATS_NEW` and the onboarding variants. Until then, NICE_JOB is the fallback.

## 3. Code touch points
- **Theme:**
  - the `KALIL` schemes in `ui/theme/KalilSchemes.kt:14-19` — **six** (STANDARD/MEDIUM/HIGH × light/dark), per FR-B06;
  - `ui/theme/Color.kt` gets `BrandInk`, `BrandCream`, `BrandMint` and `BrandNight`;
  - both files are **generated** by `android/tools/gen-colors.mjs` ("do not edit by hand"): change the generator and regenerate (A-9);
  - `KalilDataColors.kt` is unchanged.
  - The AA test already exists: `app/src/test/kotlin/app/kalil/ui/theme/ThemeQualityTest.kt` (F14_G3, 30 schemes; data colours :46/:57/:74). Extend it; no new `ThemeContrastTest` (re-checked T640).
- **Component:** `ui/components/KalilBubble.kt` (new), with `BubbleKind` and `BubbleSize`. It reads `rememberReduceMotion()` (`ui/theme/KalilMotion.kt:93`, over `LocalReduceMotion` :89; re-checked T640), and uses `LocalLifecycleOwner` and visibility to pause.
- **Splash:** there is **no** SplashScreen setup today: `res/values/themes.xml:4` is `Theme.Kalil` (AppCompat, `windowBackground` only), no `core-splashscreen` dependency, `minSdk = 29` (`app/build.gradle.kts:79`). Add `res/values-v31/themes.xml` with `android:windowSplashScreenBackground` `#0F3B30`; the icon is the adaptive icon (A-14). The blink lives in `ui/KalilApp.kt` as a first-frame overlay of WELCOME, shown only on a launcher cold start (A-14) (re-checked T640). *(As built, R-7 / BUG-124: `ui/ColdStartBlink.kt`, wired in `MainActivity.kt`, API ≥ 31 only.)*
- **Notifications:** 21 `setSmallIcon` calls in 11 files (`notify/`, `movement/`, `health/`, `habits/`) plus the tile icon `AndroidManifest.xml:183` keep `R.drawable.ic_stat_kalil`; the four medication calls `notify/MedActionReceiver.kt:277,281` and `notify/MedAlarmPlanner.kt:291,295` (two are public versions) use `R.drawable.ic_stat_plain`. Full list: [placement-map.md](./placement-map.md) §3 (re-checked T640).
- **About:**
  - `MoreItem.ABOUT` **already exists** (`ui/more/MoreScreen.kt:71`; today an `AlertDialog` with `AboutSection()` at :150-160, `KalilApp.kt:891` `ABOUT -> Unit`). Reuse the row; open `AboutDest(section)` instead of the dialog; page 1 keeps the `AboutSection()` content (`ui/settings/WhatsNew.kt:115`) (A-6, re-checked T640).
  - New `ui/about/AboutScreen.kt` with three pages: `WhatIsKalil`, `HowKalilCalculates(section?)` and `AboutBrand`.
  - `HowKalilCalculates` reads a `CalcExplainUi` built in a ViewModel from the **existing** profile, target and adaptive state: `domain/CurrentTarget.kt` (`initial` :34 for BMR/formula maintenance/deficit, `kcal` :18 for today's target) and the latest live `target_history.estimatedTdee`. It computes nothing new (A-10, re-checked T640).
- **Links (FR-I02):** Today's calorie line (hero, `ui/today/TodayScreen.kt:1012`), Progress's target-change explanation (targets tab, `ui/progress/ProgressScreen.kt:286`, `reasonText` :622) and Settings › „היעד שלי“ (`SettingsPlace.GOAL`, `SetupRoute` editing, `ui/settings/SettingsScreen.kt:382-395`; there is no „יעדים“ place, A-15) each get one text button that navigates to `AboutDest(section)` (re-checked T640).

## 4. `:core` changes (test-first)
- **The early-weeks rule (FR-C01):**
  - `AdaptiveInput.planStart: LocalDate? = null` (`core/target/AdaptiveTdee.kt:22`; default null, so every existing call is unchanged).
  - `AdaptiveTdee.EARLY_SKIP_DAYS = 14` (next to `MIN_HISTORY_DAYS`, `AdaptiveTdee.kt:73`). In `weekly` (:111), when `planStart != null`, intake and weights before `planStart + 14` are dropped before every count.
  - `NotEnoughData(..., reason = NotEnoughReason.EARLY_WEEKS)` per A-8 (condition, precedence, stored code). A new in-memory enum, defaulting to `DATA`. Readers: `Reason.notEnough` (`target/WeeklyTarget.kt:209`), `target/WeeklyTargetWorker.kt:70-77`, `ui/progress/ProgressScreen.kt:622-644` (re-checked T640).
  - The app (`target/WeeklyTarget.kt:55-56`, the `AdaptiveTdee.weekly(AdaptiveInput(` call) passes `planStart` per **A-1**: the earliest of the logical day of `profile.createdAt` (`data/entity/ProfileEntities.kt:19`), the earliest live weight and the earliest live `target_history.weekStart`. *(As built: R-1, BUG-112: the weigh-in's `createdAt`, `PlanStart.of`; question #17 / R-5: `AdaptiveTdee.EARLY_WEEKS_FROM` = 2026-12-07, an earlier plan → `planStart` null.)*
  - **Careful with restores:** Replace restores the whole profile (`backup/BackupSerializer.kt:329`), but a Merge after a fresh onboarding keeps the new `createdAt` (newer `updatedAt` wins) — hence A-1 (re-checked T640).
- **Activity default (FR-C02):** `ui/onboarding/SetupViewModel.kt:45` changes `ActivityLevel.LIGHT` → `SEDENTARY` (re-checked T640; editing loads the stored level at :205/:234). A `:core` constant `Onboarding.DEFAULT_ACTIVITY` holds it so a test can pin it. *(As built, PT-11: `TargetCalculator.DEFAULT_ACTIVITY`; `Onboarding.kt` was deleted.)*
- **Safety check (FR-C03):** pure `:core` `SafetyCheck.offers(answers: Set<SafetyAnswer>, profile: ProfileSnapshot, currentWeightKg: Double): List<SafetyOffer>`.
  - The offers are `ToMaintenance`, `CapPace(0.5, floor 1800)` (only when the current values are not already stricter), `ProteinPerKg(0.8 × current weight, rounded to 5 g)`, `TalkToDoctor`, `ProfessionalSupport` and `BackToLoss` (A-11). `ProfileSnapshot` does not exist yet: a small `:core` data class (mode, pace, floor, protein, goal) (re-checked T640).
  - The UI holds the answers in a ViewModel's in-memory state only, never in `SavedStateHandle`, so they don't survive process death. That is intentional, and the check restarts.
  - ~~An accepted offer is applied as one `ChangeWriter` group, `Source.USER`, label „בדיקת בטיחות“, revertible from „שינויים“.~~ **Superseded by A-2** (re-checked T640): the profile is not journaled (`core/journal/JournalTables.kt:32`), `Source.USER` does not exist (`core/journal/Journal.kt:18`: `APP`…); apply via `ProfileRepository.save` / the Progress maintenance path (`ui/progress/ProgressViewModel.kt:115-116`) with an in-screen „בטל“.
- **Method constants (FR-C04):** `docs/nutrition-method.md` › Constants is a markdown table `| name | value | where |`. A `:core` test parses it (path via a system property + `inputs.file`, as `kalil.bankCsv` in `core/build.gradle.kts:25-31`) and compares each value with the constant named in `where` (the Mifflin factors are `Bmr.*`, `core/target/TargetCalculator.kt:20-25`; A-23, re-checked T640).

## 5. Copy
- All text is in [copy.md](./copy.md), he and en. CopyLintTest covers the new keys.
- The source lines on page 2 are links rendered as plain text with the citation. No network fetch, nothing opens a browser automatically; a tap on a DOI copies it. *(As built: short citations with no DOI; nothing copies — `ui/about/AboutScreen.kt`.)*

## 6. Order
T640 STEP 0 → T641 assets → T642 theme → T643 component → T644 icon, splash and notifications → T645 placements → T646 `:core` calculations → T647 safety check → T648 about pages + links → T649 what's new + consistency pass → T650 QA → T651 reviews → T652 release.

## 7. Risks touched
- R72: bubble near numbers.
- R73: the safety check reads as medical advice.
- R74: claiming dietitian approval.
- R75: the early-weeks rule changes existing users.
- R76: APK size and blurry art.
