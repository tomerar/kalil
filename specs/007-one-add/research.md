# 007 — Research: how the best apps start a food log (2026-11-30)

Question: how do leading apps structure the step from "I want to log" to "logged", and what does the evidence say
about menus with many choices? Web research. Sources are numbered S1–S20. **Unverified** marks anything that was not
confirmed from a primary page.

## 1. Per app

- **MacroFactor** [S1–S3]:
  - Entry: a big "+" opens quick actions. A small "+" next to each hour of the timeline opens search for that hour.
  - The logger: one row with 5 modes (Scan, Search, Quick Add, Library, Describe/AI).
  - Meals: no breakfast/lunch/dinner groups. A food takes the current time and a calendar icon changes it; they say
    this was "to reduce decision fatigue".
  - Suggestions: it learns time-of-day "go-tos".
- **MyFitnessPal, April 2026 redesign** [S4–S6]:
  - Entry: a "+" on Today, plus "log" next to each meal.
  - Quick Add and Meal Scan sit under the search bar.
  - The redesign drew complaints about more taps and a hidden diary. A rating drop is reported
    (**unverified**, from one third-party source).
- **Cronometer** [S7, S8]:
  - The "+" shows the 4 food methods first (search, barcode, photo, voice); notes, biometrics and exercise come below.
  - Inside search, the barcode is an icon at the end of the field.
  - A "+" on each meal group.
- **Yazio** [S9]: pick the meal, then "search or scan". It opens on the method you use most, and you switch methods
  at the bottom of the screen.
- **FatSecret** [S10]: a "+" per meal opens search, with barcode and photo icons on that screen.
- **Noom** [S11, S12]: pick the meal type, then Scan / Describe; search shows Saved, Recent and a barcode.
- **Lose It!, Cal AI**: Lose It! has photo-first "Snap It". Cal AI is camera-first. Exact layouts are **unverified**.

## 2. Patterns across apps, strongest first

1. **One search screen, with the other methods attached to it** (icons in the search bar, or a single mode row).
   Five of the apps do this. **None repeats the launcher's options as big buttons inside the add screen.**
2. **The meal comes from context:** the "+" belongs to a meal or hour, or the time picks it. A separate meal choice
   up front is the older pattern.
3. **Quick calories is one mode or button**, not a field that is always on screen.
4. **The global "+" is food first.** Other kinds of log come second, or live on their own cards.
5. **Usual foods are shown before typing**, picked by time of day.
6. **Speed is measured in actions.** MacroFactor counts about 26 actions against MFP's 40 over four tasks
   (their own test, so biased) [S13].

## 3. Guidelines and evidence

- **Material 3 FAB menu:** 2–6 related actions [S14]. Kalil's sheet has 9.
- **Hick's law:** the time to choose grows with the number of choices, so group or cut options [S15].
- **NN/g on bottom sheets:** "reachability" is mostly a myth, and Back must close the sheet [S16].
- **Why people stop food journaling** (CHI 2015): effort, time and not knowing portions are the main reasons [S17].
  Habit also matters: low-effort photo tools are *forgotten* more [S18]. So reminders and Today chips stay; fewer
  doors does not mean fewer prompts.
- **Android 12+ clipboard:** reading the clip shows a system toast. `getPrimaryClipDescription()` (metadata only)
  does not. Google advises checking the description before offering a paste [S19].
- **RTL:**
  - Use start/end placement, so trailing icons (camera, barcode) sit on the **left** in Hebrew.
  - Do not mirror the magnifier.
  - Chips start on the right [S20].

## 4. What this means for Kalil (input to spec.md)

| Finding | Kalil today (gaps.md) | Direction |
|---|---|---|
| One search screen with the methods attached (§2.1) | 9-item sheet (G-01) plus 5 pills repeated on Add food (G-02) | "+" opens Add food. Claude and barcode are icons in the search bar. The pills go |
| Meal from context (§2.2) | 5 chips on 3 screens (G-04) | One label „ארוחת צהריים ▾" picked by the clock or by the meal's "+". It opens a short menu only when tapped |
| Quick calories as a mode (§2.3) | A field that is always on screen, with a disabled Add (G-03) | Typing a number ("350") makes the first row „הוסף 350 קק״ל". Manual entry becomes a text action plus a "not found" row |
| Food-first "+" (§2.4) | Water, weight and workout in the food sheet (G-09) | They stay on their Today cards. Long-press on "+" keeps the fast Claude path |
| Usual before typing (§2.5) | 3 lists, with duplicates (G-05) | „עכשיו בדרך כלל", then one „שלך" list (favorites first, ★), with no duplicates |
| Clipboard metadata (§3) | Paste is a permanent button (G-08) | A paste banner appears only when the clipboard holds text. A ⋮ menu keeps a visible "paste" (P8) |
| M3 FAB 2–6 actions (§3) | 9 | 1 (or ≤ 4 if the owner prefers a sheet) |

## Sources
- S1 https://help.macrofactorapp.com/en/articles/215-how-to-log-food-in-macrofactor
- S2 https://macrofactor.com/new-food-logger/
- S3 https://macrofactor.com/timeline-based-food-logger/
- S4 https://support.myfitnesspal.com/hc/en-us/articles/39985611667341 (search snippet only)
- S5 https://piunikaweb.com/2026/04/24/myfitnesspal-new-update-complaints/
- S6 https://mwm.ai/articles/myfitnesspal-v26-16-0-replaces-diary-with-new-ui-sparking-rating-drop-in-april-2026
- S7 https://cronometer.com/blog/log-food-fast
- S8 https://cronometer.com/blog/how-to-use-the-barcode-scanner/
- S9 https://help.yazio.com/hc/en-us/articles/39137901903889
- S10 https://www.fatsecret.com/fatsecret-app-help/getting-started/how-to-find-and-log-food (snippet)
- S11 https://www.noom.com/support/using-the-app/logging-and-tracking/food-and-water/2025/10/how-to-log-meals-using-photo-voice-or-text/
- S12 https://www.noom.com/support/faqs/using-the-app/logging-and-tracking/food-and-water/2025/10/how-to-search-for-foods-or-use-the-barcode-scanner/
- S13 https://macrofactor.com/fastest-food-logger/
- S14 https://developer.android.com/develop/ui/compose/components/fab-menu
- S15 https://www.nngroup.com/videos/hicks-law-long-menus/
- S16 https://www.nngroup.com/articles/bottom-sheet/
- S17 https://washington.edu/news/?p=36478 (Cordeiro et al., CHI 2015)
- S18 https://pmc.ncbi.nlm.nih.gov/articles/PMC7593856
- S19 https://developer.android.com/develop/ui/views/touch-and-input/copy-paste
- S20 https://m2.material.io/go/design-bidirectionality · https://firefox-source-docs.mozilla.org/code-quality/coding-style/rtl_guidelines.html

## 5. Round 2: how apps merge overlapping tools (2026-11-30)

**Manual entry from search.**
- FatSecret shows "Add New Food" at the end of the results [S21]. Noom shows "Can't find it? Let's add it!", where
  only a name is needed and kcal is optional; an unknown barcode gets the same form [S12].
- In Yazio, users complain that the create form opens empty and does not carry over the typed name [S22].
- MacroFactor and MFP create foods in the library, not from search [S1, S23]. No app documents a create-form name field
  that autocompletes from the database; search is the door and create is the fallback. Kalil's M1 adds the
  autocomplete because the owner asked for it.

**Quick add.**
- It is one form where only kcal is required: MacroFactor tab [S24], Yazio ⋮ [S25], MFP [S26].
- MacroFactor's "Copy to custom" turns a quick entry into a food [S24].

**Library vs logging.** You log library items from search through a filter chip or tab, and manage them in the
library: Cronometer chips [S27], MacroFactor ribbon [S1], MFP lists [S23].

**Before typing.** Apps show one list, with favorites as a filter or sort (MacroFactor, Cronometer, MFP). None stacks
recents, frequents and suggestions as separate sections.

**AI round trip.** No major tracker sends the user to an external AI app and back. The share sheet as the return path,
with a paste offer only when the clipboard holds a block, fits Android's guidance [S19].

**Principle.** NN/g: duplicated features "treat the symptom". Duplicate few high-priority paths, and never show two
copies in one view [S28, S29].

Sources:
- S21 https://www.fatsecret.com/fatsecret-app-help/add-new-or-custom-foods/add-new-food-when-missing
- S22 https://yazioen.featureupvote.com/?tag=Foods (snippet)
- S23 https://support.myfitnesspal.com/hc/en-us/articles/360032623471 (snippet)
- S24 https://help.macrofactorapp.com/en/articles/41-quick-add-calories-and-macros-to-your-food-log
- S25 https://help.yazio.com/hc/en-us/articles/360000530018 (snippet)
- S26 https://support.myfitnesspal.com/hc/en-us/articles/360032621971-What-is-Quick-Add (snippet)
- S27 https://cronometer.com/blog/food-search-updated
- S28 https://www.nngroup.com/articles/reduce-redundancydecrease-duplicated-design-decisions/
- S29 https://www.nngroup.com/articles/duplicate-links/
