# Spec: the Kalil bubble, plus what Kalil tells you about itself (013) → v1.9.3

**Status:** Approved by the owner 2026-12-05 (four multiple-choice answers below). Build after 1.9.2 ships.
**Decisions:** D-99…D-102. **Risks:** R72…R76. **Principle:** P16. **QA flows:** F71…F76.
**No schema change, no backup change** (schema 6 and backup format 4 stay). Calculation changes are small and live in
`:core`, test-first.
**Assets (approved, final):** `docs/brand/bubble/chatgpt/`. All art comes from ChatGPT Image, as the owner chose. The
vector files in `docs/brand/bubble/*.svg` are a fallback only.

## Why
- **The owner:** the name and the picture bother him most. Since the start, the app has come to look less professional than it works.
- **Research (2026-12-05):** every app in the category uses apples, leaves, flames, green/orange and a cute AI name. The new non-judgmental brands are moving to characters.
- **The name and the tagline:** Kalil keeps its name, because the name *is* the goal. It gains a tagline, „קליל. ושבע.“ ("Light. And full.").
- **The bubble:** the owner's ChatGPT concept B1. A cream bubble with a face, floating above a soft shadow and glowing at night. It is calm, kind and never judges.
- **The missing information (also the owner):** the app never explains itself, never says where its numbers come from, and never says what the brand stands for. He asked that the calories and every calculation really follow professional, dietitian-grade guidance.

## Principle P16 — calm brand, colourful data
- **Two kinds of colour:** the brand uses only ink green `#0F3B30`, cream `#F4EFE3` and mint `#9BE3C3`. Every other colour belongs to data (calories, protein, carbs, fat, water, fasting, movement) and stays exactly as it is (design-system Part A).
- **The bubble's role:** it is a companion, never a judge. It never sits next to a calorie or weight number, never appears on medication screens (P13), never appears twice on one screen, and is never sad or angry.

## A. The look (owner answers 1–3)

### FR-B01 Launcher icon
- **Layers:**
  - foreground: `chatgpt/icon-foreground.png`, already scaled into the safe zone;
  - background: `chatgpt/icon-background.png`;
  - monochrome (Android 13+ themed icons): `chatgpt/icon-monochrome.png`.
- **Format:** exported to WebP at every mipmap density: foreground and background at 108 dp, which is 432 px at xxxhdpi.
- **Alpha builds:** keep a distinct background, the slate of D-65 made from the same gradient at lower saturation. Their label stays „קליל (אלפא)“.
- **Retiring the old mark:** the aperture mark (D-65) is retired; its files move to `docs/brand/archive/`.

### FR-B02 Notification glyph
- `chatgpt/ic-stat.png` (white, alpha only) replaces `ic_stat_kalil` in every notification, the quick-settings tile and the widget glyph.
- It is exported at 24 dp for every density. A test renders it at 24 px and checks that it has only white and alpha.
- **Medication notifications** use `ic_stat_plain` instead: the same silhouette with the face holes filled, so no face appears there (P13).

### FR-B03 Splash (Android 12+ SplashScreen API)
- **Look:** ink `#0F3B30` background; the icon is the composed foreground; no branding image; on screen for the platform minimum.
- **The blink:** happens in the first Compose frame after the splash, not in the splash. Frame #1 shows, then 120 ms of `icon-foreground-blink.png`, then #1 again, once. *(As built, A-14 / R-7 / BUG-124: `ui/ColdStartBlink.kt`, wired in `MainActivity`, runs on API ≥ 31 only — no ink overlay on API 29–30 — on a launcher cold start, never in onboarding.)*
- **Reduce motion:** with reduce-motion on, no blink.
- **No animation library and no AVD.** This is the ponytail choice: the platform splash stays static, so no AVD has to be rebuilt from bitmaps.

### FR-B04 `KalilBubble(kind, size)` component
- **What it is:** one Compose component showing one PNG/WebP asset from a closed enum `BubbleKind`. It covers the moods (`WELCOME, MORNING, NICE_JOB, NUDGE, OOPS, THINKING, CLOSED, GLOW, SAFE, SLEEPY`) and the companions (`FOOD, WATER, WEIGHT, MOVEMENT, PROGRESS, FASTING, PHOTO, REMINDERS, BACKUP, WATCH, CRAVING, SICK_DAY, BREAK, SETTINGS`). *(As built, A-29 / A-21: no `REMINDERS` kind — it is not exported; 23 kinds; BREAK reuses the sleepy art.)* The asset map is in plan.md §2.
- **Sizes:** `SMALL` 40 dp (area headers), `MEDIUM` 72 dp (cards, sheets) and `LARGE` 160 dp (empty states, onboarding, recovery).
- **Motion:**
  - a slow idle float of ±2 % of its size over 3 s;
  - for `GLOW` only, a soft alpha pulse;
  - no motion under reduce-motion;
  - no animation while the bubble is off-screen or the app is in the background.
- **Accessibility:** it is decorative (`contentDescription = null`) unless it carries a state no text near it says. In that case its description comes from copy.md.

### FR-B05 Where the bubble appears (owner answer 1: calm places)
Each placement **replaces** an existing icon or illustration, or fills a place that is empty today. It never adds a screen, a message or a step. One bubble per screen.

*As built (the amendments win; the table below is the original plan — see [placement-map.md](./placement-map.md)):* onboarding has WELCOME (Welcome), MORNING (Your day) and NICE_JOB (the Claude step) only (A-4); area-header bubbles are on Water, Movement, „גיבוי“, „היום שלי“ FASTING and „אימונים“ WATCH — not on Food, Weight or Progress, and there is no „בריאות ושעון“ header bubble (A-3, A-20); food search with no result has no bubble (A-19); the Claude import has no THINKING while it reads — THINKING is on the empty Claude feed (synced or not connected, DS-4) and OOPS on the Claude problem screen (A-18); „יפה מאוד“ moments have no bubble (A-13, placement-map rows 13/39); the empty Food day uses FOOD **MEDIUM** (A-3); SICK_DAY / BREAK sit MEDIUM in Today's calm hero, not in the sheet (A-21).

| Place | Kind | Size |
|---|---|---|
| Splash and the first-run welcome | WELCOME (blink, FR-B03) | LARGE |
| Onboarding steps (first run) | WELCOME → MORNING → NICE_JOB on the last step | LARGE |
| Empty states: Food day, Weight history, Movement, Progress first week, „שינויים“, food search with no result | FOOD / WEIGHT / MOVEMENT / PROGRESS / SETTINGS / THINKING | LARGE |
| Area screen header (Food, Water, Weight, Movement, Progress, Fasting, Settings › גיבוי, Settings › בריאות ושעון) | the area's companion | SMALL, on the title row, at the title's start side |
| Close-day confirmation sheet | CLOSED | MEDIUM |
| Existing „יפה מאוד“ moments (milestones, week done) | NICE_JOB | MEDIUM |
| Claude import while it reads | THINKING | MEDIUM |
| „צלם לאחר כך“ / photo handoff sheet | PHOTO | MEDIUM |
| Craving flow („בא לי לנשנש“) | CRAVING | MEDIUM |
| Life modes: sick day / break | SICK_DAY / BREAK | MEDIUM, in the mode's card |
| Corrupt-data and restore screens (012 A-25, NewerDataScreen) | SAFE, or OOPS for an error | LARGE |
| Notifications | `ic-stat` only (FR-B02); the large icon stays the app icon | — |

- **Never:** Today's home cards (they summarize numbers), next to any calorie, weight, protein or BMI number (SC-B3: at least 48 dp away and never in the same row), any medication screen or medication notification (P13), PDF visit summaries, or crash reports.
- **Special moments:** the art for 32–40 is not drawn yet. Where a moment would use it (milestone, goal reached, first week, what's new), use NICE_JOB. If the owner delivers the art before T647, add it as extra `BubbleKind` values (plan.md §2). Not having it never blocks the release.

### FR-B06 Colour tokens (owner answer 2)
- **The default „קליל“ theme takes the brand:**
  - primary is ink `#0F3B30`, with `onPrimary` cream;
  - surface is cream `#F4EFE3`;
  - mint `#9BE3C3` is used for containers and accents only, **never as text on cream**, because its contrast is too low;
  - dark: surface `#0B1714`, primary mint, `onPrimary` ink.
- **Checks:** WCAG AA must hold for every role pair, checked by a test in light and dark.
- **What does not change:** the data colours (calories `#C8742A`, protein `#7A5AF8`, carbs `#2B86B3`, fat `#A87E00`, water `#2E86DE`, fasting `#4C5FD5`, movement `#E35D6A`) and their separation test, and the other four themes (Forest, Ocean, Sunset, Mono).

### FR-B07 Wordmark and tagline (owner answer 3)
- **Wordmark:** „קליל“ / "Kalil" set in Rubik ExtraBold, which is already bundled. No new font.
- **Where the tagline appears:** under the wordmark on the first-run welcome, on the „מה זה קליל“ screen (FR-I01), and in the About header. Nowhere else: not on the splash (the platform splash has no text), and not on home.

### FR-B08 Consistency pass
- **The audit:** one pass over every screen against the tokens and design-system §P/§Q: buttons, cards, icons, spacing and corner radii.
- **Fixes:** only where a screen differs from the system. No redesign.
- **Screenshot goldens:** regenerated once, after the pass.

### FR-B09 What's new
One line in the update card:
- he: „לקליל יש פנים חדשות, ועכשיו הוא גם מסביר איך הוא מחשב.“
- en: "Kalil has a new face, and now explains how it calculates."

## B. What Kalil tells you about itself (owner answer 4: everything in 1.9.3)

### FR-I01 „על קליל“ in More (one entry, three pages)
1. **„מה זה קליל“:** what the app does in five short lines, what it never does (no ads, no account, your data stays on your phone), the tagline, and the bubble WELCOME.
2. **„איך קליל מחשב“:** each number the app shows, in plain words, each with a „למה?“ expander and its source.
   - **The numbers covered:** daily calories (BMR → activity → deficit → safe floor → never above maintenance), the weekly learning (adaptive), protein, the trend line, water, steps, and the BMI note.
   - **Where the text comes from:** copy.md §2, which is generated from `docs/nutrition-method.md`.
   - **Live numbers:** each section shows **the user's own current numbers** (read-only), using the same `:core` functions as the app. The page never computes anything on its own.
   - **The closing line:** „מבוסס על הנחיות מקצועיות מפורסמות. זו לא המלצה רפואית; במצב רפואי — היוועצ/י ברופא/ה או בדיאטנ/ית.“
   - **What the app may claim:** it never says „מאושר ע״י דיאטנים“ until a licensed clinical dietitian has signed the review in `docs/nutrition-method.md` › Review (owner item; R74).
3. **„על המותג“:** why the name, why the bubble, and the colours. Four short lines and the bubble's moods in a row (decorative).

### FR-I02 Links into „איך קליל מחשב“
Each target number (Today's calorie line, Progress › target change explanation, Settings › target) gets a small „איך זה מחושב?“ link that opens page 2 at its section.
- These are existing places only.
- The link is a text button, 48 dp tall, not an icon.

## C. Calculations: safer, still simple (owner answer 4)

### FR-C01 The first two weeks don't teach the weekly learning
- **Why:** early loss is mostly water and glycogen (Hall et al. 2011). Learning from it would make expenditure look higher and lower the target too fast.
- **The rule:** `AdaptiveTdee.weekly` ignores every day before `planStart + 14 days`. Here `planStart` is the logical day of the profile's `createdAt`, passed in a new `AdaptiveInput.planStart: LocalDate?`. When it is null, nothing is ignored, so existing users are unchanged. *(As built — A-1, R-1 / BUG-112, question #17 / R-5: `planStart` = the earliest of the profile's day, the day the first live weigh-in was **written** (its `createdAt`) and the first live target week; when that day is before `AdaptiveTdee.EARLY_WEEKS_FROM` = 2026-12-07 the plan is an existing one and `planStart` is null.)*
- **The effect:** a new user's first update comes no earlier than day 28.
- **What the user sees:** while it applies, `NotEnoughData` carries `reason = EARLY_WEEKS`, and the UI says „בשבועיים הראשונים רוב הירידה היא מים. קליל מתחיל ללמוד ממך מהשבוע השלישי.“
- **Existing users:** the owner's profile is older than 14 days, so for him nothing changes (SC-C1).

### FR-C02 Activity level: honest by default
- **The default:** onboarding preselects **SEDENTARY**, not LIGHT. Each level shows two concrete examples (copy.md §3).
- **One line under the choice:** „רוב האנשים בוחרים רמה אחת גבוה מדי. אם אינך בטוח/ה — בחר/י את הנמוכה; קליל יתקן לבד אחרי כמה שבועות.“
- **Existing profiles:** never changed.

### FR-C03 A short safety check (no answers stored)
- **When it is asked:** once, in onboarding before the target screen. It is also in Settings › יעדים › „בדיקת בטיחות“. Existing users see a one-time home card „בדיקה קצרה לפני שממשיכים (30 שניות)“; it can be dismissed with ✕ and never returns. The card's dismissal lives in DeviceLocalStore. *(As built: in onboarding right after the profile save, A-5; in Settings › „היעד שלי“ (editing), A-15; the card text is `safety_card` „בדיקת בטיחות קצרה ליעד שלך · 30 שניות“ with a tonal „להתחיל“, DS-7; no bubble, A-36.)*
- **The question:** „האם משהו מאלה נכון לגבייך?“ Multiple select, with the default none:
  - pregnant or trying;
  - breastfeeding;
  - an eating disorder now or in the past;
  - insulin or a medicine that can cause low sugar;
  - kidney disease;
  - none of these.
- **The answers are never stored.** Not in Room, DataStore, backups, the repo, Claude or crash reports. Each answer leads only to a screen of explanation and an **offer** the user confirms. The offer goes through ChangeWriter and is journaled and revertible. *(Superseded by A-2: offers are applied with the existing writers after a before → after view, with an in-screen „בטל“; nothing is journaled.)* All the wording is in copy.md §4:
  - **Pregnant:** offer to switch to Maintenance mode („שמירה“). No deficit during pregnancy. *(As built, R-2 / BUG-113: `ToMaintenance` also turns a manual target off.)*
  - **Breastfeeding:** offer pace 0.5 kg/week at most, with a floor of at least 1800 kcal. Shown only when the current values are stricter. *(As built, question #2: offered only when the current values are **not** already as strict — `SafetyCheck.kt` — the sentence above says the opposite.)*
  - **Eating disorder:** a warm screen that recommends support from a professional before tracking calories. It offers to continue and does not block. No offer to change numbers.
  - **Insulin or low-sugar medicine:** „לפני גרעון קלורי — כדאי לדבר עם הרופא/ה; ייתכן שצריך להתאים מינונים.“ Continue.
  - **Kidney disease:** offer protein 0.8 g/kg of the current weight instead of 1.6 of the goal weight (KDIGO). Explained, with „היוועצ/י ברופא/ה“.
- **Nothing is enforced.** Every offer can be declined, and nothing is remembered (P13 spirit: optional by default).
- **Under 18:** the existing GoalCheck note stays as is.

### FR-C04 The method document
- **The file:** `docs/nutrition-method.md` is the single source for every formula, constant and reference (written by the architect with this spec).
- **The test:** a test reads its "Constants" table and compares each value with the `:core` constant (SC-C3). If the code and the document drift apart, the build fails.

## Out (ponytail)
- Play Store graphics: Kalil ships on GitHub (D-92).
- Lottie, an animation library or AVD frames.
- A name for the mascot.
- Moments art that hasn't been drawn (fallback FR-B05).
- Renaming the app, package or repo.
- Storing health screening answers.
- A diet plan or meal advice.
- Changing the BMR formula or the activity factors (both are standard; only the default level changes).
- Claiming dietitian approval before the review is signed.

## Success criteria
- **SC-B1:** the icon is readable at 48 dp and the glyph at 24 px. The themed icon works on Android 13+. The alpha icon is visibly different.
- **SC-B2:** with reduce-motion on, nothing moves. Off-screen and background mean no frames.
- **SC-B3:** no bubble is in the same row as, or within 48 dp of, a calorie, weight, protein or BMI number, and none is on a medication screen. A screenshot checklist plus a semantics test walks every placement.
- **SC-B4:** contrast tests are green in light and dark for all five themes; the data-colour separation test is unchanged; goldens are regenerated.
- **SC-B5:** the APK grows by ≤ 1.5 MB (WebP, sized per placement).
- **SC-C1:** the owner's existing profile gets exactly the 1.9.2 targets. A golden test replays a 60-day fixture with `planStart` = null and with an old `planStart`, and both give identical output.
- **SC-C2:** a new profile's first adaptive update comes on or after day 28, and the reason before it is `EARLY_WEEKS`.
- **SC-C3:** the constants in `docs/nutrition-method.md` equal the `:core` constants (test).
- **SC-C4:** no screening answer exists anywhere after the check. A test greps Room, DataStore, the backup JSON and the crash log after each path.

## Clarifications
### 2026-12-05 (owner)
- **Name and art:** keep the name Kalil; tagline „קליל. ושבע.“; the bubble B1; all art from ChatGPT (approved files in `docs/brand/bubble/chatgpt/`).
- **Q1, where the bubble appears:** calm places (FR-B05), never next to numbers or on medication screens.
- **Q2, colours:** the Kalil theme takes the brand colours; data colours and the other themes stay.
- **Q3, the tagline:** on the welcome, the onboarding and About.
- **Q4, scope:** everything in 1.9.3, which means brand, info screens and the calculation changes. The calculation changes are deliberately the **safer** ones only: learn later, default lower, offer and never enforce. The claim stays "based on professional guidelines" until a dietitian signs the review.
### Assumed, to confirm (builder asks at the end)
1. The bubble has no name of its own.
2. Breastfeeding offer numbers: pace ≤ 0.5 kg/week, floor ≥ 1800 kcal.
3. The existing-user safety card appears once after the update.
