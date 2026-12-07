# 013 design review: Kalil 1.9.3 screenshots (bubble brand, About, safer calculations)

**Date:** 2026-12-07 · **Branch:** `013-bubble-brand` @ 2647c67 · **Scope:** Roborazzi goldens added or changed in
`0ab3219..2647c67` (`android/app/src/test/screenshots/`). Read only: no code edits, no Gradle run.
**Method:** the Design plugin skills **design-critique** (DC), **accessibility-review** (A11Y, WCAG 2.1 AA) and
**ux-copy** (UX), applied to he + en, light + dark, 100 % + 200 %. The skills are input, not authority: anything that
conflicts with the constitution, P1–P16, or design-system §P/§Q is listed at the end as "not proposed".
**Context read:** `docs/brand/bubble/README.md`, `specs/013-bubble-brand/{spec,copy,placement-map}.md`, design-system §P/§Q/§11.

**Severity:** S2 = binding project rule broken · S3 = UX issue · S4 = polish.
**Summary:** 1 × S2, 8 × S3, 18 × S4. No bubble was found next to a calorie, weight, protein or BMI number. None of the
forbidden words („אופס/טעות/בטעות/שים לב“) appear. No dietitian claim was found. No screen is ellipsized at 200 %.

## What works
- **P16 holds.** Ink, cream and mint stay in the brand. Data keeps its own colours (water blue, movement coral, protein violet). Mint is never used as text on cream.
- **Bubble placements follow placement-map.md.**
  - Header bubbles appear only on Water and Movement.
  - Weight and Progress use an empty-state bubble instead.
  - Today's home cards have none.
  - The Food empty-day bubble is about 85 dp from the `DayTotals` kcal line, which is more than the 48 dp the rule requires.
  - The corrupt-data and newer-data screens use SAFE.
- **RTL is mirrored correctly:**
  - back arrows
  - the ‹ › day arrows
  - the pace slider's fill, which starts on the right
  - the 7-day water sparkline, with today on the left
  - the „לפני ← אחרי“ arrows on the safety summary
  - the minimum-kcal stepper
- **Copy tone is calm.**
  - The safety texts recommend without blocking, and the ED card says „אפשר להמשיך — ובכל רגע לעצור“.
  - The calc disclaimer says "talk to a doctor or dietitian" and makes no approval claim.
- **Touch targets:** every control reviewed looks like it meets 48 dp. The „למה?“ button has `heightIn(min = 48.dp)` in the code.
- **Contrast:** ink on cream measures 10.8:1, ink on mint 8.4:1 and mint on the dark surface 12.4:1.

## Findings

| # | Sev | Screenshot | What's wrong | Suggested fix | Skill |
|---|---|---|---|---|---|
| DS-1 | **S2** | `claude_feed_empty_synced_*_he_100pct`, `onboarding_setup_profile_*_he_*` | **Number ranges are not bidi-isolated in Hebrew.** `feed_empty_body` „כל שעה, 07:00–23:00“ renders as **„23:00–07:00“**. That reads as the night hours, the opposite of the meaning. `act_moderate` „אימון 3–5 פעמים“ (new in 013, copy.md §3) renders as „5–3“. This breaks design-system §11 ("numbers, times and units stay LTR inside RTL text"), §P RTL and the copy.md rule "bidi-isolated numbers". | Wrap each range in LRI…PDI in `values-iw` (`⁦07:00–23:00⁩`, `⁦3–5⁩`), or pass it through `ltrRun`. Add a CopyLintTest rule that flags `\d[–-]\d` in `values-iw` when it is not inside an isolate. | A11Y (1.3.2 meaningful sequence), UX (localization) |
| DS-2 | S3 | `onboarding_restore_light_*`, `about_*_light_*`, `components_bubble_light_*`, `area_water_light_*` | **The cream bubble disappears on cream.** The bubble edge (#EBE2D5) against the surface (#F4EFE3) measures 1.12:1. The brand README rule "on light surfaces the bubble has a 1 dp ink outline at 12 %" is not implemented: `KalilBubble` draws the WebP as it is. In light theme only the face and the shadow are visible. It is S2 if the README rule still binds. The rule predates the ChatGPT art, and §Q does not repeat it. | Either draw the outline in `KalilBubble` when the surface is light (a `drawWithContent` circle stroke, 1 dp, ink α 0.12, matching the art's circle), or bake it into `export_bubble.py`. If the rule was dropped on purpose, delete it from the README. | DC (hierarchy), A11Y (1.4.11, advisory: the art is decorative) |
| DS-3 | S3 | `food_empty_day_*` (all 4) | **The FAB covers the end of the outlined „לסגור את היום“ / "Close the day" button**, at bottom-left in he and bottom-right in en. On an empty day the new FOOD bubble item adds height and pushes the button into the FAB lane. Part of a target is hidden, and two actions compete in one corner. | Give the Food list bottom content padding = FAB height + 16 dp, so the last row scrolls clear of the FAB. Alternatively, place the close-day row so it never shares the FAB lane. | DC (usability), A11Y (2.5.5) |
| DS-4 | S3 | `claude_feed_empty_*` (not connected) | **The not-connected empty feed is blank.** It shows only the one-line banner „Claude עוד לא מחובר · איך מחברים“, with nothing below it. The THINKING bubble (placement E1) shows only in the synced-empty state. | Under the banner, show the same `EmptyState(THINKING)` with a short body ("Connect Claude and its messages land here"). Keep the banner's link as the only action. | UX (empty state: what, why, how), DC |
| DS-5 | S3 | `area_weight_empty_*` | **The Weight area with no weigh-ins has only a bubble and the „שקילה“ button, with no words.** The user isn't told what the area will show. The Progress weight tab and the `components_empty_bubble` sample do have a title and body. | Use the same `EmptyState(bubble = WEIGHT, "עדיין אין שקילות", "מגמת המשקל תופיע כאן אחרי השקילה הראשונה.", action „שקילה“)` as Progress. | UX, DC (consistency) |
| DS-6 | S3 | `safety_question_*_he_*` | **„האם משהו מאלה נכון לגבייך?“ is spelled feminine-only (לגבייך).** The owner is a man, and the rest of 013 uses slash forms (בחר/י, היוועצ/י). | Use genderless wording, „האם אחד מאלה נוגע לך?“, or „לגביך“, and update copy.md §4 `safety_q`. | UX (consistent, human) |
| DS-7 | S3 | `home_safety_card_*` | **The home card's copy and affordance.** For an existing user on home, „בדיקה קצרה לפני שממשיכים (30 שניות)“ / "A quick check before we go on" makes no sense: nothing is "going on". The card also looks like the sleep line (text + ✕) and has no visible way in. | Use the copy „בדיקת בטיחות קצרה ליעד שלך · 30 שניות“ / "A 30-second safety check for your target". Add a `FilledTonalButton` „להתחיל“ / "Start" (C5: Today has no filled primary), or at least an end chevron. | UX (CTA), DC (usability) |
| DS-8 | S3 | `about_brand_*` | **The eight moods are drawn at SMALL (40 dp).** The art fills about half the box, so each face is about 20 dp: illegible in dark and close to invisible in light. The page exists to show them. | Keep A-22's "one static row" but use MEDIUM (72 dp) in a horizontally scrolling `LazyRow`. If the owner allows it, use two rows of four. | DC (hierarchy) |
| DS-9 | S3 | `food_empty_day_light_*` | **„בהמשך היום“ / "Later today" under each meal is at most about 3.8:1** against cream: the darkest pixel #7C796D on #F4EFE3. That is below 4.5:1 for small text. | Use `onSurfaceVariant` at full opacity, with no alpha. Check the token reaches 4.5:1 on the cream `surface`. | A11Y (1.4.3) |
| DS-10 | S4 | `area_water_*`, `area_movement_*`, `today_sick_*`, `today_break_*`, `close_day_all_logged_*` | **The SMALL and MEDIUM bubbles look much smaller than their size.** The exported art has wide padding, so a 40 dp header bubble reads as about 16 dp and the 72 dp CALM-hero bubble as about 24 dp: a smudge next to the title. At 200 % the text grows and the bubble doesn't. | In `export_bubble.py`, crop to the bubble and prop bounds, as was done for `ic-stat` (about 6 % safe zone only). Re-check the 48 dp number rule after the crop. | DC (hierarchy) |
| DS-11 | S4 | `components_bubble_dark_*`, all dark placements | **The floor shadow is light grey on dark surfaces and reads as a glow.** The README already fixed this for the launcher icon by re-tinting the shadow to ink. | Export a dark variant with an ink-tinted shadow, or tint the shadow at draw time in dark theme. | DC (consistency) |
| DS-12 | S4 | `brand_splash`, `brand_icon_48dp` (column 2) | **The splash golden shows the debug/alpha slate background** (`debug/res/mipmap-xxhdpi/ic_launcher_background.webp`), drawn as a grey disc on ink. The public `app.kalil` splash (ink gradient) has no golden, so the shipped look isn't verified. | Render the splash golden with the `main` background explicitly. Decide whether the slate disc on ink is acceptable for alpha builds. | DC (consistency) |
| DS-13 | S4 | `safety_applied_*` | **The title „נשמר ✓“ / "Saved ✓" comes right after „התשובות לא נשמרות בשום מקום“ and mixes the two ideas.** The rows also use three formats: „קצב: a ← b“; „מינימום קלוריות ביום“ as a bold line with the value under it; and „חלבון a ← b“ without a colon. | Title: „היעד עודכן ✓“ / "Target updated ✓". Use one row format, "label: before → after", with each value kept on one line. | UX (consistent, clear) |
| DS-14 | S4 | `safety_question_*` | The privacy reassurance „התשובות לא נשמרות בשום מקום“ comes after the sensitive options. | Move it directly under the question, before the options. | UX (reduce anxiety) |
| DS-15 | S4 | `onboarding_setup_profile_*` | **The activity hint sits under the four options, where it is read after choosing.** „יושבני/ת“ is an uncommon word. | Put the hint between the label and the options. Consider „בעיקר בישיבה — עבודה מול מחשב…“. | UX (clear) |
| DS-16 | S4 | `about_calc_*` vs `onboarding_setup_profile_*` | **The same activity level has two names:** "Light" / „קל“ in onboarding and "Lightly active" / „פעיל קלות“ in „איך קליל מחשב“. | Use one label per level everywhere: the onboarding label, without the examples. | UX (consistent) |
| DS-17 | S4 | `about_calc_*`, `about_calc_weekly_*` | (a) The intro "Here are yours." is directly followed by "Example — after setup…", which contradicts it. (b) Values have no units: "about 2,551 a day", "Your target today: 2,001.". (c) Bodies repeat their heading: "Protein" → "Protein: 130 g…", "The trend line" → "The trend line smooths…". (d) In he at 200 %, „Mifflin-St Jeor“ breaks across lines. | (a) In example mode, drop "Here are yours". (b) Add „קלוריות“ / "kcal". (c) Drop the repeated lead word. (d) Keep the formula name as one isolated run with NBSPs. | UX (concise, clear) |
| DS-18 | S4 | `about_calc_light_*` | **The section cards in light theme are about the same tone as the background** (#F3EEE0 on #F4EFE3, 1.01:1), so the sections don't read as cards. The safety-offer cards on the same theme do. | Use the same container role as the safety cards and AreaCard (`surfaceContainer`). | DC (consistency) |
| DS-19 | S4 | `onboarding_restore_*` (welcome) | The wordmark, the tagline and then the heading „ברוך הבא לקליל“ name the app twice. The block is centered, then the heading and body switch to start-aligned. | Drop the welcome heading, since the wordmark is the heading. Otherwise center the heading and body under the wordmark. | DC (hierarchy) |
| DS-20 | S4 | `onboarding_day_dark_en_200pct`, `onboarding_photo_*_200pct` | At 200 % the LARGE (160 dp) bubble pushes the primary „המשך“ below the fold. | From `STACK_FONT_SCALE` (≥ 1.5), show MEDIUM. | DC, A11Y (zoom) |
| DS-21 | S4 | `onboarding_photo_*` | **The last step has three buttons plus a link.** „העתק הוראות ופתח את Claude“ can't work while „Claude עוד לא מותקן בטלפון“ is showing. The steps use masculine-only imperatives (לחץ, בחר, פתח), unlike 013's slash forms. | Hide or disable the copy-and-open button until Claude is installed. Align the gender form with copy.md. | DC (usability), UX |
| DS-22 | S4 | `about_*_en_*`, `safety_*_en_*` | **New 013 English strings use straight ' and "** ("aren't", "doesn't", "Kalil's", "Israel's", "Kalil"). Older strings use the typographic ’ ("isn’t"). | Use ’ and “ ” in `values/strings.xml`, and add a CopyLint check. | UX (consistent) |
| DS-23 | S4 | `close_day_all_logged_*` | **The CLOSED mood (eyes shut; its copy.md §5 label is „היום נסגר“) shows before the user has closed the day.** | Owner or architect call, because placement-map row 43 approves CLOSED here. Either show NICE_JOB until the tap, or keep CLOSED and treat it as "ready to close". | DC |
| DS-24 | S4 | `components_empty_bubble_*_he_*` | **The Hebrew goldens use hard-coded English strings**, so the RTL capture shows ".first weigh-in" and tests nothing about Hebrew. | Build the sample from string resources (`weight_empty_*`). | A11Y / i18n (test quality) |
| DS-25 | S4 | `settings_goal_safety_en_*` | "Pace: 0.5 kg per week" and "Up to 0.92 kg/week" appear on the same screen. | Pick one unit style. | UX (consistent) |
| DS-26 | S4 | `corrupt_dark_en_200pct` | At 200 %, "Share a copy for checking" wraps and is start-aligned inside its outlined pill, while the other buttons center. | Center the button label (`textAlign = Center`). | DC (consistency) |
| DS-27 | S4 | `safety_question_*`, `safety_offers_*` | Pregnancy and breastfeeding are offered to a profile set to "Male". The spec lists them unconditionally (FR-C03). | Optional, owner call: order them last for a male profile, rather than hiding them. Do not filter silently, because the answers are not stored anyway. | UX (useful) |

## Raised by the skills but not proposed (conflicts with project rules)
- **DC "add delight": put the bubble on Today's cards, or let it cheer a logged meal or a new low.** Conflicts with P16 / §Q ("never on Today's home cards", "never reacts to a number"), A-13. Not proposed.
- **A11Y 1.1.1: give every bubble alt text.** Conflicts with spec FR-B04: the bubble is decorative unless it carries a state no nearby text says. Not proposed. Note: the copy.md §5 strings (`bubble_safe`, `bubble_closed`…) are currently unused. That is correct while every bubble sits next to text that says the state.
- **UX "confirmation dialogs" for the safety offers ("Are you sure?").** Conflicts with P9 "undo, don't ask": offers go through ChangeWriter, are journaled and can be reversed with „בטל“. Not proposed. „התחל מחדש“ keeps its confirm, because data loss is the exception.
- **DC: make the safety check a blocking, warning-coloured step.** Conflicts with D-102 (never enforced) and P16's calm tone. Not proposed.
- **UX: soften „רוב האנשים בוחרים רמה אחת גבוה מדי“** in case it reads as judging. The text is fixed by FR-C02, and it is about people in general, not the user. Not proposed.
- **A11Y 2.5.5: 44 px targets.** The project's 48 dp is stricter and was met everywhere reviewed. Nothing to propose.

## Not covered
- Motion: the float, the GLOW pulse and the splash blink. Goldens show only the rest pose.
- TalkBack order on a device.
- The launcher icon on real launchers.
- The full-screen About footer (`AboutSection`), which the golden doesn't include.
- Contrast is measured from rendered pixels, so the values are upper bounds for anti-aliased text.

## Resolution (T651 part B, 2026-12-07; release-owner rulings)
- DS-1 — **fixed** in `6c9668d` (BUG-127): `feed_empty_body` and `act_moderate` ranges in LRI…PDI (copy.md §3 first);
  CopyLintTest „BUG-127 …“ fails on any digit–digit range in values-iw outside an isolate.
- DS-2 — **fixed** in `6c9668d` (BUG-131): `KalilBubble` draws a 1 dp ink outline at 12 % on light surfaces (the picture's
  silhouette, composited once; the art is untouched). Question #35.
- DS-3 — **fixed** in `6c9668d` (BUG-128): Food's close-day footer keeps out of the FAB's lane (`DayFooter(fabLane)`).
  Question #37.
- DS-4 — **fixed** in `6c9668d`: under the not-connected banner, `EmptyState(THINKING)` „עדיין אין הודעות“ +
  `feed_not_connected_body` (copy.md §6); the banner's link stays the only action.
- DS-5 — **fixed** in `6c9668d`: the empty Weight area shows „עדיין אין שקילות“ + `weight_empty_body` (copy.md §6).
- DS-6 — **fixed** in `6c9668d`: `safety_q` „האם משהו מאלה נכון לגביך/ייך?“ (copy.md §4). Question #34.
- DS-7 — **fixed** in `6c9668d`: `safety_card` „בדיקת בטיחות קצרה ליעד שלך · 30 שניות“ / "A 30-second safety check for your
  target" and a tonal „להתחיל“ / "Start" (`safety_card_start`).
- DS-8 — **fixed** in `6c9668d`: the eight moods at MEDIUM (72 dp) in one row that scrolls sideways. Question #36.
- DS-9 — **fixed** in `6c9668d` (BUG-129): „בהמשך היום“ at full onSurfaceVariant (8.2:1 on cream).
- DS-10 — **question #14** (art margins), left as is.
- DS-11 — **later**: a dark-surface shadow needs a re-exported dark variant or a draw-time re-tint of part of the art
  — not trivial in `KalilBubble`.
- DS-12 — **fixed** in `6c9668d`: `brand_splash_public.png` renders the overlay with the committed main background
  (`ColdStartBlinkOverlay(background = …)`, a test seam). The alpha's slate disc on ink stays (internal builds only).
- DS-13 — **fixed** in `6c9668d`: the saved title is „היעד עודכן ✓“ / "Target updated ✓" (`safety_applied_title`); every row is
  "label: before → after" (`safety_row_pace/floor/protein`) with the change as one unbreakable run.
- DS-14, DS-15, DS-18, DS-19, DS-20, DS-21, DS-25, DS-26, DS-27 — **later** (S4, outside the rulings' list for 1.9.3).
- DS-16 — **fixed** in `6c9668d`: `activity_*` = the onboarding labels without examples („יושבני/ת“, „קל“, „בינוני“,
  „פעיל/ה“ / Sedentary, Light, Moderate, Active); CopyLintTest checks they match.
- DS-17 — **fixed** in `6c9668d`: (a) example mode drops "Here are yours" (`calc_intro_example`); (b) „קלוריות“ / "calories"
  after every energy number (question #38); (c) `calc_protein`, `calc_protein_set`, `calc_trend` no longer repeat their
  heading; (d) „Mifflin-St Jeor“ is one run (word joiner + no-break space, isolated in Hebrew).
- DS-22 — **fixed** in `6c9668d`: every 013 English string uses ’ and “…”; CopyLintTest „DS-22 …“ checks copy.md and values/.
- DS-23 — **kept** (placement-map row 43 approves CLOSED before closing).
- DS-24 — **fixed** in `6c9668d`: `components_empty_bubble` is built from string resources (Hebrew goldens show Hebrew).

