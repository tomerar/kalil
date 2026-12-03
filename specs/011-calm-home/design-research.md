# 011 Calm home: platform and market design research

Status: research input for 1.9.0 (spec FR-H01…H73). Researched 2026-12-03. Language: English.
Tags: **[V]** checked against a source fetched today · **[S]** secondary source (press, third party, older Material) ·
**[U]** unverified (general knowledge, needs a check before it is relied on).
Project facts checked today: `compileSdk`/`targetSdk` = 37, Compose BOM `2026.09.00` (material3 **1.4.0**, inferred
from the BOM mapping page). material3 **1.5.0** went stable on 2026-11-18 (BOM `2026.11.01` / `2026.12.00`) [V].

---

## Verdict for Kalil 1.9

1. **Move to Compose BOM `2026.12.00` (material3 1.5.0) as the first 011 task, behind its own screenshot diff.**
   Why: `MaterialExpressiveTheme`, `ButtonGroup`, `FloatingToolbar`, `FlexibleBottomAppBar` and `SplitButton` are stable
   in 1.5.0, and the motion scheme moved to `MaterialTheme.motionScheme` (`LocalMotionScheme` was removed). On 1.4.0 most
   Expressive APIs are experimental or internal. [V release notes, MaterialExpressiveTheme ref]
2. **Wrap the app in `MaterialExpressiveTheme(colorScheme = kalilScheme, motionScheme = MotionScheme.standard(), …)`,
   not `expressive()`.** Why: in the expressive scheme, spatial springs overshoot (default spatial damping 0.8 / stiffness
   380, fast 0.6 / 800). The standard scheme is critically damped for effects and nearly so for space (0.9 / 700, fast
   0.9 / 1400). A "calm" home should not bounce. Google's own research found "a strong minority preferred calmer designs".
   Use expressive springs only for the FAB and its menu. [V AndroidX tokens, design.google]
3. **Keep the brand scheme (#23704F seed, 4 curated themes) as the default, with dynamic color off.** Why: the
   `MaterialExpressiveTheme` sample takes either a dynamic or a static scheme, so both are first-class. Kalil's data
   colors (kcal, water, protein) must stay stable across wallpapers to keep their meaning. [V MaterialExpressiveTheme ref]
4. **Bottom navigation = `ShortNavigationBar` with 4 `ShortNavigationBarItem`s, `EqualWeight`, labels always on.**
   Height 64 dp (the old tall bar is 80 dp). Use filled/outlined icon pairs. Why: the reference recommends 3–5 items with
   EqualWeight on phones. Material's guidance shows labels on every item (the View default hides labels at 4+ items, so
   set "labeled"). [V ShortNavigationBar ref, NavigationBarTokens, MDC BottomNavigation.md]
5. **Use badges sparingly:** at most a dot on *More* for an unread Claude message. No numeric badges on Today or Food.
   Why: P14 "home summarizes". Numeric badges create pressure, which goes against Constitution IV. [V MDC BottomNavigation.md for the API; tone rule is ours]
6. **"+" = a standard FAB (56 dp, `CornerLarge` 16 dp) at bottom-end, above whatever sits in Scaffold's
   `bottomBar` slot.** In RTL it sits bottom-left. On Today it may open a `FloatingActionButtonMenu` +
   `ToggleFloatingActionButton` (Food, Water, Weight, Snap later) with ≤ 6 items and a `BackHandler` that closes it. On
   Food it adds to the current meal directly. Hide it with `Modifier.animateFloatingActionButton` while a sheet is open.
   **Check the opt-in at compile time:** the 1.5.0 notes don't name FAB menu stability. [V FabBaselineTokens, FAB menu ref; stability U]
7. **Build the change bar as a custom docked surface inside the `bottomBar` slot, stacked
   `Column { ChangeBar(); ShortNavigationBar() }`.** Do not use `Snackbar`/`SnackbarHost`. Why: Scaffold then computes
   `innerPadding` and FAB placement correctly. A snackbar is defined as temporary (Short 4 s, Long 10 s, both stretched by
   `AccessibilityManager` recommended timeouts). Specs: 56 dp min height (64 dp when it wraps), full width,
   `surfaceContainerHigh`, `CornerLarge` top corners or none, no elevation shadow (tonal only), 16 dp side padding.
   [V Compose SnackbarHost.kt source, material-insets]
8. **The change bar shows at most two text actions plus ✕:** "Undo" + "Changes (n)", or after an undo, "Redo" +
   "Changes (n)". Never Undo and Redo together. Why: Material snackbars allow one action plus an optional close.
   Two labelled actions on a bar is the most the eye can parse in one glance. Redo lives in history too. [S Material snackbar guidance]
9. **TalkBack:** put `liveRegion = Polite` on the **sentence only** (not the count, not the buttons). Never `Assertive`.
   Don't move focus to the bar. Give every row of the history sheet `customActions` ("Undo", "Redo", "Open"). Why: Android
   says to use Polite in most cases, Assertive sparingly, and to avoid live regions on frequently changing content.
   [V Compose semantics]
10. **Delete without gestures:** keep the editor's "Delete" and long-press selection. Add a
    `CustomAccessibilityAction("Delete")` and "Edit" on every entry row, and `clearAndSetSemantics` on child buttons when
    they move into actions. Why: Android recommends custom actions instead of gestures, and Switch Access and Voice Access
    benefit too. [V Compose semantics]
11. **Food diary rows = `ListItem` (one line 56 dp, two line 72 dp, three line 88 dp).** Meal headers use `titleSmall`
    with `heading()` semantics. Kcal is trailing, in `labelLarge` with tabular numbers. Optional segmented (rounded)
    expressive list containers per meal (`CornerLarge`), stable in 1.5.0. [V ListTokens, release notes]
12. **Area cards = `Card` (filled, `surfaceContainerLow`), not `ElevatedCard`; equal height in a 1-column stack on
    phones** (2 columns ≥ 600 dp). One `FilledTonalButton`/`AssistChip` "quick-action pill" per card with its own 48 dp
    target. The card body is the second target. Merge card text with `semantics(mergeDescendants = true)` so it reads
    "Food, 1,030 kilocalories, 3 meals". [V 48 dp, semantics; card choice S/U]
13. **Hero ring: a custom `Canvas` ring with `progressBarRangeInfo` semantics.** Use `displaySmall`/`displayMedium` for
    the number (Rubik, tabular) and `labelLarge` for "kcal left". Do **not** use `WavyCircularProgressIndicator` or the
    experimental `LoadingIndicator`/`MaterialShapes` for data. Why: the wavy and morphing forms signal *loading* or play.
    `LoadingIndicator` and `MaterialShapes` are still experimental in 1.5.0. [V release notes, semantics]
14. **"Today's changes" = `ModalBottomSheet` with a drag handle (handle 32×4 dp, keep a 48 dp touch zone), top corners
    28 dp (`CornerExtraLargeTop`).** Two detents: partially expanded on open, then full. Set `paneTitle` (built in). Rely on
    its built-in predictive back and its bottom-inset handling. [V SheetBottomTokens, MDC BottomSheet.md, material-insets]
15. **Edge-to-edge and back are mandatory at targetSdk 37.** The opt-out attribute is disabled, `onBackPressed` is not
    called, and `KEYCODE_BACK` isn't dispatched. Use `BackHandler`/`PredictiveBackHandler` and consume Scaffold's
    `innerPadding` once (no extra `navigationBarsPadding()` = no double insets). [V Android 16 behavior changes, material-insets]
16. **Large text:** test every new screen at 200 % (nonlinear). Text and line height in sp, padding in dp. No fixed
    heights on the change bar, tray or area cards (`heightIn(min = …)`). Nav labels stay one word ("Today", "Food",
    "Progress", "More"). [V Android 14 features]
17. **Haptics:** use `HapticFeedbackConstants.CONFIRM` on add or save, `REJECT` only on a refused action, no haptic on
    undo or scroll, and at most a light tick on the tray "+". No `createOneShot` vibrations.
    Why: "less is more"; pick no haptics over buzzy ones; match strength to how important and how frequent the event is.
    [V haptics principles]
18. **RTL:** use `Icons.AutoMirrored` for back, forward, undo, redo and "send". Don't mirror the ring (it stays
    clockwise), the clock or time icons, checkmarks, search or the camera. Chart time axes flip (newest at the left in
    Hebrew) only if every other horizontal timeline in the app flips too. Wrap every inserted name or number in
    `BidiFormatter.unicodeWrap` (P7 already). [V Android languages guide, Google Fonts icons list; ring/clock S]
19. **Add-food meal tray:** a docked surface in the add screen's own bottom slot (the add flow is full screen, with no
    nav bar). One line: "Lunch · 3 items · 640 kcal" + a primary "Done" button (48 dp+). The per-row "+" is an
    `IconButton` with contentDescription "Add yogurt, 150 kcal to Lunch". The tray sentence is a polite live region
    ("Added yogurt"). Precedent: MacroFactor's multi-add "Plate". [V semantics; S MacroFactor]
20. **Color contrast:** text ≥ 4.5:1 (≥ 3:1 at ≥ 18 sp or bold ≥ 14 sp). Ring arcs, chart lines and the change-bar
    icon ≥ 3:1 against their container in **both** themes. Validate the dark-theme green and water blue on
    `surfaceContainerLow`. [V Android accessibility; 3:1 for non-text is WCAG 1.4.11 U]

---

## Where our spec conflicts with the platform

| # | Spec element | Platform position | Recommended fix |
|---|---|---|---|
| C1 | Change bar "replaces the 6 s snackbar" and never times out | A snackbar is a temporary message by definition: Compose maps Short→4 s, Long→10 s, Indefinite→until dismissed, and stretches times with `getRecommendedTimeoutMillis` ("controls should remain on the screen for at least this long"). [V] | **Compliant if it is not called or styled as a snackbar.** Treat it as a *docked contextual bar* (closer to M3's docked toolbar). Give it its own tonal style, full width, docked (not floating with 8 dp margins), and ✕ always visible. No timeout satisfies a11y timing. Keep `SnackbarHost` for truly transient system notes ("Saved offline"). |
| C2 | Undo / Redo / Changes (n) / close in one bar | Snackbar: one action + optional close; Material also says don't stack messages. [S] | Two text actions maximum (see Verdict 8). Redo only replaces Undo after an undo. |
| C3 | Two stacked bottom bars (change bar + nav bar), plus FAB | MDC says nothing on whether a docked toolbar can sit with a nav bar [V: "not covered"]. Fitbit removed a bottom floating toolbar in March 2026 because it hid content until scroll. [S] | Keep the stack ≤ 120 dp (56 + 64) + gesture inset. Put both in Scaffold `bottomBar` so content padding and FAB lift are automatic. Don't hide either on scroll (MDC disables hide-on-scroll under TalkBack anyway). On the add flow, no nav bar: the tray takes the slot and absorbs the change sentence. |
| C4 | Bar "stays until the screen is left for another tab" *and* "shows on home after a change made in an area" | Stale feedback reads as current state. [U] | Show on home only the *last* change from the last 10 minutes, as one line. Clear it on ✕, on the next change, on a day rollover and after process death if older than 10 minutes (the history still has it). |
| C5 | FAB on Today + quick-action pills on every card + "next step" card | Material: one primary action per screen is what a FAB is for. Expressive research warns that breaking patterns lowers usability. [S design.google] | On Today, either the FAB *or* the next-step card's button is primary (the FAB stays; next-step uses `FilledTonalButton`). Card pills are tonal or outlined, never filled primary. |
| C6 | Long-press selection as the main bulk delete | Long-press is undiscoverable. Android asks for gesture alternatives. [V custom actions] | Fine as a *second* route (P8). Also offer "Select" in the Food top-bar overflow, and custom actions on rows. |
| C7 | Ring/progress in RTL | Circular time is not mirrored, linear time is. [S M1/M2 bidi] | Ring clockwise from 12 o'clock in both locales. Linear meal bars fill from start (right in Hebrew). |
| C8 | Spec says "Snackbar" nowhere for the tray, but the tray "✕ = journaled delete with Undo" | A second Undo surface inside the add flow may conflict with the change bar. [U] | In the add flow the tray *is* the change surface: ✕ removes the item, and the tray line shows "Removed yogurt · Undo" until the next action. |
| C9 | Expressive 1.5.0 not yet in the build (BOM 2026.09 → material3 1.4.0) | Most Expressive APIs are experimental/internal before 1.5.0. [V/S] | Upgrade BOM first (Verdict 1), or build the change bar, tray and ring from stable primitives (`Surface`, `Row`, `ListItem`, `NavigationBar`) and treat Expressive as polish. |

---

## 1. Material 3 Expressive (2025+): what changed and what applies

- **What it is:** an evolution of M3 built on 46 studies and 18,000+ participants. Its levers are color, shape, size,
  motion and containment. Users spotted key elements up to 4× faster. It also cautions: don't break familiar patterns,
  and a strong minority prefer calmer designs. [V design.google]
- **Stability in material3 1.5.0 (stable 2026-11-18)** [V release notes]:
  - Stable: `MaterialExpressiveTheme` (added 1.5.0), expressive color schemes, `ButtonGroup` (stable since alpha22),
    `FloatingToolbar`/`HorizontalFloatingToolbar`, `FlexibleBottomAppBar`, `BottomAppBar`, `ToggleButton` family,
    `SplitButton`, wavy progress indicators, expressive/segmented `ListItem`, expressive chips, text fields, menus,
    `Scrim`, `MaterialTheme.motionScheme`.
  - Still experimental: `LoadingIndicator`, `ContainedLoadingIndicator`, `MaterialShapes` (`toShape`/`toPath`),
    `AppBarWithSearch`, carousel parallax, standalone static `BottomSheet`/`Sheet`.
  - Not named in the 1.5.0 notes: `ShortNavigationBar` (added 1.4.0, no experimental annotation on today's reference
    [V]; was `@ExperimentalMaterial3ExpressiveApi` in 1.4.0 [S]), `FloatingActionButtonMenu`/`ToggleFloatingActionButton`
    (reference shows no annotation [V]; stability [U]). Rely on the compiler: no `@OptIn` = stable.
- **Motion physics:** springs replace easing+duration. Spatial (position/size) and effects (color/alpha) have fast,
  default and slow variants. Expressive spatial has overshoot (damping 0.8/0.6), standard does not (0.9). Effects are
  always critically damped (1.0). [V AndroidX tokens] Androidify sample: `MotionScheme.expressive()` is the default with
  `MaterialExpressiveTheme`, and `defaultSpatialSpec()` handles move/scale. [S Android Developers Blog]
- **Shapes:** 35 `MaterialShapes` (experimental) and shape-morphing toggles and chips. Kalil: morph only the FAB→menu
  and selected chips. No decorative cookie/burst shapes on data. [V]
- **Toolbars:** floating toolbar 64 dp tall, fully rounded, 16 dp external margin. Docked toolbar is "shorter" and
  replaces the deprecated bottom app bar, "for actions related to the current page". [V tokens, MDC docs]
- **Navigation:** the short bar is 64 dp (vs 80 dp), the active indicator is 56 dp wide in Expressive, and it goes
  horizontal (icon at start) at ≥ 600 dp. [V MDC BottomNavigation.md, tokens]
- **Button groups:** the connected button group is a good fit for Progress (Week · Month · 3 M · Year), as Fitbit did in
  2026. [V ButtonGroup stable; S Fitbit]

## 2. Official component guidance

- **Navigation bar:** 3–5 destinations; EqualWeight on compact screens; Centered with 3–6 on medium. Badges via API
  (dot unless text is set). [V]
- **FAB + bottom bar:** Scaffold places the FAB above `bottomBar` content. Baseline FAB is 56 dp with a 16 dp corner. A
  FAB menu needs a tooltip, a `stateDescription` and a "Close menu" custom action on the last item (official sample). [V]
- **Snackbar:** bottom, brief, readable by TalkBack. Compose Short 4,000 ms, Long 10,000 ms, Indefinite = until
  dismissed, each passed through the accessibility recommended timeout. Container 48 dp (one line) or 68 dp (two lines),
  4 dp corners. Older Material: 4–10 s, one action, never "Dismiss/Cancel" as the action, one at a time. [V source; S material.io]
- **Bottom sheets:** modal = scrim + blocks content; standard = no scrim. Drag handle answers TalkBack (tap cycles
  states) and needs 48 dp. Max width 640 dp. Modal sheets get predictive back for free. Half-expanded state exists for
  tall content. 1.5.0: `ModalBottomSheet` no longer removes `PartiallyExpanded` by height heuristics. [V]
- **Lists:** item heights 56/72/88 dp; list container `CornerLarge`; 1.5.0 adds interactive/segmented variants and
  `verticalAlignment`. [V]
- **Cards:** filled for quiet grouping, elevated where separation from a busy background is needed, outlined for
  low-emphasis or selectable sets. [U: m3.material.io didn't render for fetching]
- **Edge-to-edge:** enforced from target 35 and cannot be opted out at 36+. M3 components consume their own insets;
  Scaffold passes `PaddingValues` and you apply them once. [V]
- **Predictive back:** target 36+ on Android 16+: system animations on by default, `onBackPressed` not called. Material
  sheets, search and side sheets have built-in predictive-back motion. [V]
- **Large text:** nonlinear up to 200%. sp for text and lineHeight; never sp for padding; don't compute with
  `fontScale`. [V]
- **Touch targets:** ≥ 48×48 dp; Material components enforce it, custom elements must use `sizeIn(48.dp)`. [V]
- **Haptics:** prefer `HapticFeedbackConstants`; avoid buzzy one-shots; tie strength to how important and how frequent
  the event is; keep haptics in sync with motion. [V]
- **Dynamic vs brand color:** both are supported by the theme API. Brand-first is legitimate when color carries meaning. [V API; U guidance text]

## 3. Home/dashboard patterns in health apps (2025–2026)

- **Google Health / Fitbit (redesign 2025→2026):** 4 tabs (Today · Fitness · Sleep · Health), shorter Expressive bottom
  bar, "sheet" motif feeds, shape around a checkmark for a completed goal, fluid stat→tab motion. Criticism: AI
  paragraphs take up ~¼ of Today; reviewers asked for one or two sentences. In March 2026 it replaced a bottom floating
  toolbar with a top connected button group to show more content, at some cost to one-handed reach. [S 9to5Google, PhoneArena]
- **Samsung Health (June 2026 overhaul):** five pillars (Activity, Sleep, Nutrition, Mindfulness, Vitals), larger
  rounded cards, resizable and movable widgets, top shortcut bar. Criticism: "garish" gradient, "tooth-achingly bright"
  cards, inconsistent per-metric colors, unsupported widgets shown by default, a removed widget that reappears. A later
  One UI 9.5 build softened colors. [S Android Authority, SamMobile]
- **Gentler Streak:** calm, softer redesign; cut 4 tabs to 3; one primary visual ("Activity Path") above everything;
  2024 Apple Design Award. [S]
- **MacroFactor:** dashboard as the "homepage" with analytics cards; food logger with multi-add to a "Plate", quick add of
  macros, timeline log. It replaced undo of recipe deletion with a confirmation dialog. [S MacroFactor posts]
- **Cronometer, Yazio, Lose It, Noom, Oura, Bevel, Apple Health:** common pattern of one hero ring or score, a few
  summary tiles, and a single "+"/log entry point. Apple Health uses pinned "Favorites" tiles with deep links into each
  category. [U: not checked today]
- **Lessons for Kalil:** one hero, one sentence of guidance at most, stable per-area colors, no uninstallable/reappearing
  cards (an area off in Settings = card gone for good), quick action limited to one pill per card.

## 4. Undo/history precedents

- **Gmail:** "Undo" snackbar after archive/delete; undo-send window configurable (5–30 s). [U]
- **Google Keep:** undo/redo arrows in the editor's bottom bar (since 2017); history is per editing session only and lost
  on close. [S]
- **Gboard (2025):** undo/redo buttons in the suggestion strip. [S]
- **Google Photos:** deleted items stay in Trash 30 days, then permanent; restore from Trash. [V]
- **Google Docs version history:** a right-side panel of versions grouped by time, expandable groups, *named* versions,
  "Restore this version" with confirm, "Make a copy" instead of restore; some changes are not shown and revisions may
  merge. [V]
- **Files by Google:** Trash with a 30-day retention line. [U]
- **Takeaway:** Kalil's "Today's changes" sits between Keep (session undo) and Docs (persistent, grouped, restorable).
  Copy Docs' grouping by time and per-row restore, and Photos' "kept 30 days" sentence. Keep one plain sentence per row.

## 5. RTL/Hebrew specifics

- Layout: start/end everywhere; nav bar order mirrors automatically (Today at the right in Hebrew). FAB at bottom-end =
  bottom-left. [V languages guide]
- Icons: Google's mirror list includes **undo and redo**. Mirror only when the direction matches the UI direction. Compose
  `Icons.AutoMirrored` flips them automatically. [V] Circular time (clocks, rings) is not mirrored. [S M1/M2]
  Media/progress icons are not in the mirror list. [V]
- Text: wrap every inserted name or number with `BidiFormatter.unicodeWrap` (e.g. „נמחק: ⁨yogurt⁩ · 150 קק״ל“). Format
  numbers with locale-aware format strings, and use `Locale.US` only for machine strings. [V]
- Android 16 deprecates `elegantTextHeight` (not relevant to Hebrew, but check Rubik line heights). [V]
- Test with "Force RTL layout direction" plus Hebrew at 200 % font. [V]

## 6. Accessibility

- **Live regions:** Polite for the change bar and tray sentence; Assertive only for time-critical content; never on
  frequently updating values (the remaining-kcal number, counters). [V]
- **Persistent bar focus:** don't steal focus. TalkBack reaches the bar in normal traversal after content. Give the bar
  `isTraversalGroup = true` so its actions read together. [V semantics API; placement U]
- **Custom actions:** replace hidden gestures (swipe, long-press) and collapse per-row buttons into an actions menu
  using `clearAndSetSemantics`. [V]
- **Window-like surfaces:** `paneTitle` on sheets (M3 `ModalBottomSheet` does this). [V]
- **Timeouts:** controls must stay at least as long as `getRecommendedTimeoutMillis`; a no-timeout bar exceeds this. [V]
- **Contrast:** text 4.5:1 / 3:1 (large). Data marks need ≥ 3:1 against their surface in light **and** dark. Don't
  encode meaning in color alone (add labels such as "kcal", "ml"). [V Android a11y; non-text 3:1 U]
- **Lists:** `collectionInfo`/`collectionItemInfo` on custom lists; `ListItem` merges descendants. [V]

---

## Sources

- Compose Material3 release notes (1.5.0 stable, 1.6.0-alpha02): https://developer.android.com/jetpack/androidx/releases/compose-material3 [V]
- Compose BOM mapping: https://developer.android.com/develop/ui/compose/bom/bom-mapping [V]
- MaterialExpressiveTheme: https://developer.android.com/reference/kotlin/androidx/compose/material3/MaterialExpressiveTheme.composable [V]
- ShortNavigationBar: https://developer.android.com/reference/kotlin/androidx/compose/material3/ShortNavigationBar.composable [V]
- FloatingActionButtonMenu: https://developer.android.com/reference/kotlin/androidx/compose/material3/FloatingActionButtonMenu.composable [V]
- material3 package summary: https://developer.android.com/reference/kotlin/androidx/compose/material3/package-summary [V]
- SnackbarDuration: https://developer.android.com/reference/kotlin/androidx/compose/material3/SnackbarDuration [V]
- SnackbarHost.kt source (4 s/10 s + a11y timeout): https://github.com/androidx/androidx/blob/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/SnackbarHost.kt [V]
- M3 tokens (motion, nav bar, snackbar, sheet, list, FAB, floating toolbar): https://github.com/androidx/androidx/tree/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/tokens [V]
- Compose snackbar guide: https://developer.android.com/develop/ui/compose/components/snackbar [V]
- MDC Android docs (Snackbar, BottomNavigation, BottomSheet, FloatingToolbar, DockedToolbar): https://github.com/material-components/material-components-android/tree/master/docs/components [V]
- Material snackbar guidance (older, 4–10 s): https://material.io/components/snackbars [S]
- Material 3 Expressive research: https://design.google/library/expressive-material-design-google-research [V]
- Androidify, M3 Expressive in Compose: https://android-developers.googleblog.com/2025/05/androidify-building-delightful-ui-with-compose.html [S]
- Android 16 behavior changes (edge-to-edge, predictive back): https://developer.android.com/about/versions/16/behavior-changes-16 [V]
- Android 14 features (nonlinear font scaling, predictive back): https://developer.android.com/about/versions/14/features [V]
- Material insets in Compose: https://developer.android.com/develop/ui/compose/system/material-insets [V]
- Compose semantics (live regions, custom actions, paneTitle): https://developer.android.com/develop/ui/compose/accessibility/semantics [V]
- AccessibilityManager.getRecommendedTimeoutMillis: https://developer.android.com/reference/android/view/accessibility/AccessibilityManager [V]
- Make apps more accessible (48 dp, contrast): https://developer.android.com/guide/topics/ui/accessibility/apps [V]
- Haptics principles: https://developer.android.com/develop/ui/views/haptics/haptics-principles [V]
- Supporting languages and RTL: https://developer.android.com/training/basics/supporting-devices/languages [V]
- Icons.AutoMirrored: https://developer.android.com/reference/kotlin/androidx/compose/material/icons/Icons.AutoMirrored [V]
- Material icons, mirroring for RTL: https://developers.google.com/fonts/docs/material_icons [V]
- Material bidirectionality (M1): https://m1.material.io/usability/bidirectionality.html [S]
- Fitbit redesign impressions: https://9to5google.com/2025/08/24/fitbit-app-redesign-impressions/ [S]
- Fitbit toolbar change, Mar 2026: https://9to5google.com/2026/03/12/fitbit-material-3-expressive-toolbar/ [S]
- Fitbit M3 Expressive: https://9to5google.com/2025/11/09/fitbit-material-3-expressive/ [S]
- Samsung Health 2026 hands-on: https://www.androidauthority.com/samsung-health-app-2026-update-hands-on-3679261/ [S]
- Samsung Health One UI 9.5 tiles: https://www.sammobile.com/news/samsung-health-one-ui-9-5-mindful-note-feature-updated-ui/ [S]
- Gentler Streak redesign: https://bgr.com/tech/gentler-streak-gets-a-major-redesign-focused-on-your-wellbeing/ [S]
- MacroFactor food logger / dashboard: https://macrofactor.com/new-food-logger/ · https://macrofactor.com/dashboard-revamp/ [S]
- Google Keep undo/redo: https://9to5google.com/2017/07/13/google-keep-android-undo-redo-controls-update/ [S]
- Google Photos trash: https://support.google.com/photos/answer/6128858 [V]
- Google Docs version history: https://support.google.com/docs/answer/190843 [V]
