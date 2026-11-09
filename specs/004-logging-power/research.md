# Research: logging like the best apps (004)

**Date** 2026-11-09 · **Trigger** owner: food entry isn't cohesive; editing should be easy; delete should
work several ways (swipe, in edit, multi-select); water has too few options; custom foods/amounts are
lacking; "more than one way to do everything".

**Method** (1) web research of 53 sources — help centers of MacroFactor, MyFitnessPal, Cronometer, Yazio,
Lose It!, FatSecret, Lifesum, water apps (WaterMinder, Waterllama, Hydro Coach, Drink Water!), NN/g,
Android docs, published UX-audit/gesture skills; (2) read-only audit of Kalil at `origin/builder` 2bf0dee
(v1.3.0 WIP) → `gaps.md`. Vendor claims are marked; MacroFactor authored its own speed benchmark.

## 1. Pattern catalog (what the best apps do → our default)

| Area | Pattern | Seen in | Kalil default |
|---|---|---|---|
| Add | Add screen opens on recent/favorite/go-to foods; search on top | MacroFactor [1][5], MFP [21] | Recent + favorites **for this meal** first |
| Add | "+" on a result adds the usual amount without leaving the list | MacroFactor [1] | "+" = last-used amount; tap row = amount step |
| Add | Quick calories (± macros), not saved as a food | MacroFactor [1][5], MFP [21] | "קלוריות מהירות" chip |
| Add | Barcode miss → create from label, pre-filled | MacroFactor [10], Cronometer [17], Lose It [24] | Barcode miss → custom-food form |
| Edit | Tap row → one editor: amount (keypad pre-selected), unit, meal, time/date, note, delete; live totals | MacroFactor [1][3][7][8], Cronometer [14], Yazio [25] | One **edit sheet** for every entry |
| Edit | Switch units g / serving / named portions | MacroFactor [5], Yazio [27] | Unit dropdown; grams always available |
| Delete | Full swipe deletes (one action less), red background | Cronometer [14], MacroFactor [6] | Keep swipe + Undo |
| Delete | Delete inside the editor; long-press menu | MFP Android [21], Numify [31]; NN/g: swipe must not be the only way [43] | Delete in the sheet + long-press |
| Bulk | Long-press → selection mode; meal header selects the whole meal; Select day; bottom bar Copy / Move / Delete | MacroFactor [2][3][6][7], Cronometer [14], MFP [20][22] | Same; **Delete always present** (users complain when missing [53]) |
| Repeat | Copy meal/day to now / a date / **several dates** | MacroFactor [2][3], FatSecret [29], Numify [31] | "כמו אתמול" chip + "העתק ל…" multi-date |
| Repeat | Save selected entries as a meal; meals expand into editable rows | MFP [20], MacroFactor [4], Cronometer [17] | "שמור כארוחה" in selection mode |
| Custom | Per 100 g / per serving / per 100 ml; values in label order; several named portions | MacroFactor [9], Cronometer [15], Yazio [27] | Per 100 g default (Israeli labels), optional portions |
| Custom | Duplicate & edit; **archive (retire) instead of delete** so history survives | MacroFactor [9][11], Cronometer [15] | Same (fits Constitution I) |
| Custom | Recipes with total/cooked weight; log by grams | Cronometer [15][16], MFP [23] | Recipe = ingredients + total weight |
| Custom | One "My foods" place with filters | Yazio [26], Lose It [24], MFP [22] | "המאכלים שלי": מועדפים / שלי / ארוחות / מתכונים |
| Water | 4–6 editable cups (size, name), reorder/hide | WaterMinder [33][34], Hydro Coach [38], Waterllama [36] | Editable cups |
| Water | "Other…" amount; "+ last"; "−" removes the last | Cronometer [18], Drink Water! [39] | All three |
| Water | Drink types (water, coffee, tea, sparkling…) | WaterMinder [34], Waterllama [35][36] | Types; caloric drinks go to food |
| Water | Day timeline: edit type/amount/time, swipe delete, past days | Waterllama [35], WaterMinder [33], Drink Water! [39] | Same |
| Water | Widget + notification quick-log of the usual amount | Drink Water! [39], WaterMinder/Waterllama [34][35] | Usual cups in notification + widget, with undo |
| Safety | Undo instead of "are you sure?"; confirm only rare/irreversible with specific labels | NN/g [42][44] | Undo everywhere; confirm only "delete whole day" |
| Speed | Count actions per task (FLSI) | MacroFactor [12][13] | **Action budgets** in QA (spec §Budgets) |
| Gestures | Every gesture has a visible alternative; one-time hint; long-press ≈ 500 ms; don't fight system gestures | NN/g [43], gesture-patterns skill [52] | Rule P8 in spec |

## 2. "Multiple ways" matrix (entry points per action)

| Action | Ways |
|---|---|
| Add food | Meal "+" · main sheet · "+" on a recent row · Claude share/paste · barcode · quick calories · widget/app shortcut |
| Edit amount | Tap row → sheet (keypad) · ×½ / ×2 chips in the sheet · amount step when re-logging |
| Change meal/time/day | Edit sheet selectors · selection mode → Move |
| Delete one | Full swipe + Undo · Delete in sheet · long-press → Delete · TalkBack action |
| Delete many | Long-press → select → Delete · meal-header checkbox (whole meal) · Select all (day) |
| Repeat a meal | "כמו אתמול" chip · Copy to… (dates) · saved meal · selection → Copy |
| Add water | Cup buttons · "+ last" · "Other…" · notification action · widget/tile |
| Edit water | Tap a drink in the timeline · swipe delete + Undo · "−" removes the last |
| Create custom food | My foods → New · barcode miss → from label · Duplicate & edit · selection → Save as meal |

## 3. UX-audit skills reviewed (for our QA checklist)

- **ux-audit / ux-heuristics** skills [50][51]: Nielsen's 10 heuristics + Krug; mobile checks (reach,
  touch targets, input burden); severity rating; report = issue → heuristic → why → fix. *Adopted:* the
  report shape (already used in `specs/003-easy-mode/audit.md`) and a mobile ergonomics pass.
- **gesture-patterns** skill [52]: every gesture has a visible cue and a non-gesture alternative; lock
  scroll vs. swipe direction; long-press ~500 ms; system gestures win; undo for destructive gestures.
  *Adopted:* rule P8 and the gesture checklist in the kalil-qa first-time pass.

## Unverified
Current M3 selection-mode page (m3.material.io unreachable; legacy Android guide used [45]); exact
hydration factors of drink apps; Compose `SwipeToDismissBox` direction in RTL must be tested on device [47].

## Sources
1 macrofactor.com/new-food-logger · 2 help.macrofactorapp.com/en/articles/95-copy-and-paste ·
3 macrofactor.com/timeline-based-food-logger · 4 macrofactor.com/10-macrofactor-features ·
5 help.macrofactorapp.com/en/articles/215-how-to-log-food-in-macrofactor ·
6 help.macrofactorapp.com/en/articles/96-delete-foods-from-your-timeline ·
7 help.macrofactorapp.com/en/articles/97-move-foods-to-a-different-time-on-the-timeline ·
8 help.macrofactorapp.com/en/articles/98-edit-quantities-of-foods-youve-already-logged-and-view-nutritional-values-for-foods-on-your-timeline ·
9 macrofactor.com/mm-november-2023 · 10 macrofactor.com/label-scanner-announcement ·
11 macrofactor.com/mm-january-2022 · 12 macrofactor.com/fastest-food-logger (vendor) ·
13 macrofactor.com/fastest-food-logger-2025 (vendor) · 14 support.cronometer.com/hc/en-us/articles/360019003171 ·
15 support.cronometer.com/hc/en-us/articles/360018510311 · 16 support.cronometer.com/hc/en-us/articles/4407646573588 ·
17 cronometer.com/blog/tips-tricks-level-up · 18 support.cronometer.com/hc/en-us/articles/18020279636628 ·
19 forums.cronometer.com/discussion/5741 · 20 blog.myfitnesspal.com/copy-and-remember-meals ·
21 support.myfitnesspal.com/hc/en-us/articles/39985611667341 · 22 support.myfitnesspal.com/hc/en-us/articles/360032623811 ·
23 support.myfitnesspal.com/hc/en-us/articles/360032271372 · 24 loseit.zendesk.com/hc/en-us/articles/49209748140052-Custom-Foods ·
25 help.yazio.com/hc/en-us/articles/208555189 · 26 help.yazio.com/hc/en-us/articles/360000629817 ·
27 help.yazio.com/hc/en-us/articles/360000539077 · 28 help.yazio.com/hc/en-us/articles/360000614997 ·
29 fatsecret.com/fatsecret-app-help/copy-food/copy-food-entries-to-another-date ·
30 help.lifesum.com/en/article/edit-or-remove-items-from-your-diary-mghpcc ·
31 intercom.help/municorn-limited-9e71b379f21d/en/articles/12582073 · 32 pipedot.org/6XQ7T ·
33 blog.waterminder.com/tips/20-features-that-will-make-you-fall-in-love-with-the-waterminder-app ·
34 apps.apple.com/us/app/id653031147 · 35 apps.apple.com/za/app/id1454778585 ·
36 techradar.com/computing/websites-apps/waterllama · 37 digitalcitizen.life/review-hydro-coach ·
38 apps.appfollow.io/android/hydro-coach-water-tracker/com.codium.hydrocoach · 39 f-droid.org/en/packages/com.jjrapps.bebeagua ·
40 apps.apple.com/gb/app/plant-nanny/id1424178757 · 41 eu.community.samsung.com/t5/question/ability-to-change-water-cup-size/m-p/8288591 ·
42 nngroup.com/articles/confirmation-dialog · 43 nngroup.com/articles/contextual-swipe ·
44 nngroup.com/videos/bulk-actions-design-guidelines · 45 stuff.mit.edu/afs/sipb.mit.edu/project/android/docs/design/patterns/selection.html ·
46 developer.android.com/jetpack/compose/semantics · 47 composables.com/jetpack-compose/androidx.compose.material3/material3/components/SwipeToDismissBox.md ·
48 proandroiddev.com/implementing-snackbar-to-undo-actions-in-jetpack-compose-7b8ec92cf8a7 ·
49 blog.logrocket.com/ux-design/accessible-swipe-contextual-action-triggers ·
50 tessl.io/registry/skills/github/popey/claude-code-skills/ux-audit · 51 tessl.io/registry/skills/github/wondelai/skills/ux-heuristics/review ·
52 skillselion.com/skills/owl-listener/designer-skills/gesture-patterns · 53 forums.cronometer.com/discussion/3852
