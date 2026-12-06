# Plan: the Kalil bubble + about + safer calculations (013) → v1.9.3

**Spec:** [spec.md](./spec.md). **No schema or backup change:** `FROZEN_V6_SHA256` and the backup goldens stay untouched (prove it with kalil-migration's check). File references were checked against `main` on 2026-12-05. Re-check them in STEP 0.

## 1. Asset pipeline (T641)
- **Source:** `docs/brand/bubble/chatgpt/`, 1024² PNG with real alpha. Never edit these. Re-export from them only.
- **The script:** one export script, `android/scripts/export_bubble.py`, using Pillow and run once by hand. Its output is committed and its inputs are listed in its header. It:
  - **Launcher:** writes `ic_launcher_foreground.webp` and `ic_launcher_background.webp` at 108 dp per density (mdpi 108 px … xxxhdpi 432 px) into `res/mipmap-*`. It writes `ic_launcher_monochrome.webp` from `icon-monochrome.png`, recoloured to white and alpha, as the platform expects.
  - **Alpha builds:** writes `src/debug/res/mipmap-*/ic_launcher_background.webp`, a slate version of the background: the same gradient, desaturated to `#3E4C47`→`#56645F`. It replaces today's debug `kalil_launcher_background` colour.
  - **Notification glyph:** writes `ic_stat_kalil.webp` at 24 dp per density (24…96 px) from `ic-stat.png`. It also writes `ic_stat_plain.webp`, the same silhouette with the face holes filled, for medication notifications (P13: no face there). This adds to spec FR-B02.
  - **Bubble art:** writes the `BubbleKind` assets to `res/drawable-nodpi/bubble_<kind>.webp` at 480 px (LARGE 160 dp × 3). The SMALL and MEDIUM sizes downscale at runtime from the same file (one file per kind keeps the APK small).
  - **Moods:** mood drafts are scaled by 0.94 around the centre on export (they sit 6 % over the safe radius). The companions are used as they are.
  - **Format:** WebP lossless for the icons; for the bubbles, WebP quality 90 with alpha.
  - **Budget:** it prints the total size and fails if it is over 1.5 MB (SC-B5).
- **Adaptive icon:** `res/mipmap-anydpi/ic_launcher.xml` keeps its structure and points to the new mipmaps. Today's `ic_launcher_foreground.xml` and `ic_launcher_monochrome.xml` vector drawables are deleted. `@color/kalil_launcher_background` goes away in main and in debug.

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
  - the `KALIL` theme scheme in `ui/theme/KalilSchemes.kt` (light and dark), per FR-B06;
  - `ui/theme/Color.kt` gets `BrandInk`, `BrandCream`, `BrandMint` and `BrandNight`;
  - `KalilDataColors.kt` is unchanged.
  - A new `ThemeContrastTest` checks every role pair of all five themes at AA. If one already exists, extend it.
- **Component:** `ui/components/KalilBubble.kt` (new), with `BubbleKind` and `BubbleSize`. It reads `LocalReduceMotion` (or whatever `KalilMotion.kt` already exposes), and uses `LocalLifecycleOwner` and visibility to pause.
- **Splash:** `themes.xml` keeps the `Theme.SplashScreen` setup. Change `windowSplashScreenBackground` to `#0F3B30`; the icon is the adaptive foreground. The blink lives in `KalilApp.kt` as a first-frame overlay of WELCOME, shown only on a cold start.
- **Notifications:** `notify/*.kt` use `R.drawable.ic_stat_kalil`; `MedActionReceiver` and the medication reminder builders use `R.drawable.ic_stat_plain`. Check every `setSmallIcon` (grep).
- **About:**
  - `ui/more/MoreScreen.kt` gets a new `MoreItem.ABOUT`. This reuses the existing item pattern: one more row, no new navigation pattern.
  - New `ui/about/AboutScreen.kt` with three pages: `WhatIsKalil`, `HowKalilCalculates(section?)` and `AboutBrand`.
  - `HowKalilCalculates` reads a `CalcExplainUi` built in a ViewModel from the **existing** profile, target and adaptive state, through the `:core` functions (`TargetCalculator`, `SafeTarget`, `AdaptiveTdee` results already stored). It computes nothing new.
- **Links (FR-I02):** Today's calorie line, Progress's target-change explanation and Settings › יעדים each get one text button that navigates to `about/calc#<section>`.

## 4. `:core` changes (test-first)
- **The early-weeks rule (FR-C01):**
  - `AdaptiveInput.planStart: LocalDate? = null` (default null, so every existing call is unchanged).
  - `AdaptiveTdee.EARLY_SKIP_DAYS = 14`. In `weekly`, when `planStart != null`, intake and weights before `planStart + 14` are dropped before every count.
  - When the remaining history is under `MIN_HISTORY_DAYS` because of the skip → `NotEnoughData(..., reason = NotEnoughReason.EARLY_WEEKS)`. A new enum, defaulting to `DATA`, so existing callers compile unchanged.
  - The app (`target/WeeklyTarget.kt:56`) passes the logical day of `profile.createdAt`.
  - **Careful with restores:** a restored profile keeps its original `createdAt`, so no early weeks after a restore. That is correct.
- **Activity default (FR-C02):** `ui/onboarding/SetupViewModel.kt:45` changes `ActivityLevel.LIGHT` → `SEDENTARY`. A `:core` constant `Onboarding.DEFAULT_ACTIVITY` holds it so a test can pin it.
- **Safety check (FR-C03):** pure `:core` `SafetyCheck.offers(answers: Set<SafetyAnswer>, profile: ProfileSnapshot, currentWeightKg: Double): List<SafetyOffer>`.
  - The offers are `ToMaintenance`, `CapPace(0.5, floor 1800)` (only when stricter is set), `ProteinPerKg(0.8 × current weight, rounded to 5 g)`, `TalkToDoctor` and `ProfessionalSupport`.
  - The UI holds the answers in a ViewModel's in-memory state only, never in `SavedStateHandle`, so they don't survive process death. That is intentional, and the check restarts.
  - An accepted offer is applied as one `ChangeWriter` group, `Source.USER`, label „בדיקת בטיחות“, revertible from „שינויים“.
- **Method constants (FR-C04):** `docs/nutrition-method.md` › Constants is a markdown table `| name | value | where |`. A `:core` test parses it (path via a Gradle test resource copy) and compares each value with the constant named in `where`.

## 5. Copy
- All text is in [copy.md](./copy.md), he and en. CopyLintTest covers the new keys.
- The source lines on page 2 are links rendered as plain text with the citation. No network fetch, nothing opens a browser automatically; a tap on a DOI copies it.

## 6. Order
T640 STEP 0 → T641 assets → T642 theme → T643 component → T644 icon, splash and notifications → T645 placements → T646 `:core` calculations → T647 safety check → T648 about pages + links → T649 what's new + consistency pass → T650 QA → T651 reviews → T652 release.

## 7. Risks touched
- R72: bubble near numbers.
- R73: the safety check reads as medical advice.
- R74: claiming dietitian approval.
- R75: the early-weeks rule changes existing users.
- R76: APK size and blurry art.
