# R-logging research: delete gesture + multi-item add (web only, 2026-12-03)

Scope: how leading trackers (1) delete a logged food and (2) where the user lands after adding a food.
Kalil's problem: full swipe on a Today row = immediate delete (M3 SwipeToDismissBox) with a 6 s Undo snackbar that
does not say what was removed; add flow returns to Today after every item.

Legend: **[official]** = vendor help page/blog; **[3rd]** = forum, review, third-party guide; **[unverified]** = could not
open the primary page or sources conflict. Several help centers (Yazio, Cronometer, MyFitnessPal, Lose It!, FatSecret
Zendesk) returned HTTP 403 to my fetcher; for those I only saw search-engine excerpts of the official page.

## Comparison table

| App | (a) Delete a logged food | Confirm / undo / trash | (b) After adding one food | (c) Home vs diary |
|---|---|---|---|---|
| **Noom** | Not on the list: open the meal → review screen → tap **X** on the item → Update/Done [official, Android+iOS guides, Oct 2025] | No confirm or undo mentioned; the removal is staged until you tap Update/Done (effectively a built-in cancel) | Meal review screen with **"+ Add More"** or **Done** — you stay in the meal until Done [official, Oct 2025]. Photo/voice/text logging also lands on a Meal Review page with several items [official] | Home shows "Log your meals" entry; logging happens in a separate meal flow [official] |
| **MyFitnessPal** | Mobile: swipe or long-press reveals a Delete option; web: red minus. Bulk: ⋯ → "Edit diary" checkboxes [3rd, community, older]. A competitor blog says the Oct 2025 update **removed bulk delete** [3rd, Rekkon, 2026-05/10] | Not documented [unverified] | Official help: add one food, tap ✓ → added to diary [official excerpt]. Multi-add with checkboxes on Recents/Favorites ("Add Checked") [3rd, ntro.it, unverified]. Saved "Meals" log a group at once [official] | **April 2026 redesign**: Diary tab replaced by a "Today" home; full log behind "View All", per-meal macros harder to find, "gigantic, space-consuming cards", more taps to log; MFP says no revert [official help excerpt + piunikaweb 2026-04-24 + Rekkon 2026-05-06]. Strong user backlash |
| **Lose It!** | iOS: swipe left reveals **Delete**; Android: **long-press → Delete** menu; meal header ⋯ → "Clear Meal Entries" [3rd mirror of official article "How to Delete a Food Log", loseit.zendesk.com; unverified, page 403] | Not documented [unverified] | Not found [unverified]. Recipes built from a logged meal; AI voice "2 eggs, toast…" logs several items [official listing] | Not verified |
| **MacroFactor** | Swipe left **reveals a trash icon**, tap it; or tap one/several foods → **Remove** in bottom menu (multi-select) [official help, undated] | No confirm/undo documented | **Plate (basket)**: small **+** on each search result adds the default serving to a mini-Plate; search field resets for the next food; open Plate → edit amounts → **Log Foods** [official help + blog updated 2024-09-25]. "Speed mode" returns to Search after confirming a food [official blog] | Timeline (by hour) is the log; logger is a separate sheet |
| **Cronometer** | Short swipe left → red **Delete** button; **full swipe deletes immediately** "to reduce the task by one action"; ⋯ → multi-select → delete [official excerpt + staff replies] | Undo banner added ~2023 but users said it vanished in ~1 s; staff (Nov 2023) floated a **"recently deleted" trash** — not confirmed shipped [3rd, forum 2022-23]. **Dec 2024 feature request: "turn off swipe-to-delete" — user deleted entries by accident while scrolling and first thought the app lost data** (no staff reply) [3rd, forum] | **Multi-Add**: toggle in search; check several foods, add together; setting "Always multi-add" keeps you on the search page after each serving instead of returning to the diary [official blog 2024-05-16 + staff forum answer] | Diary is its own screen; dashboard separate |
| **Yazio** | **Swipe left deletes right away**; multiple: meal → Edit icon → mark entries → trash [official help excerpt] | Not documented [unverified] | Not verified. Saved "meals" add a food combination in one step [official]. Users complain of ads/animations after each added food [3rd, Play/Trustpilot reviews] | Diary tab |
| **FatSecret** | Tap the food → red **Delete**, or swipe left "to remove it quickly" [official help excerpt] | Not documented | Not verified | Not verified |
| *MyNetDiary (bonus)* | Android: swipe left/right removes; iOS: short swipe reveals buttons; or Delete inside the entry; ⋯ Copy/Move/Delete for many [official] | No undo mentioned | Has a "Multi-Entry Food Logging" setting [official title] | — |

Pattern: every app offers deletion **inside the item/meal screen**; swipe is a shortcut. Those whose swipe deletes
immediately (Cronometer full swipe, Yazio, MyNetDiary Android) are exactly where accidental-delete complaints show up
(Cronometer 2022, 2023, 2024 threads). MacroFactor, Lose It! iOS, MFP and Cronometer's short swipe **reveal a button**.
For multi-item meals, the strongest designs keep the user in search (Cronometer "always multi-add", MacroFactor Plate,
Noom "Add More").

## Platform and UX guidance

- **Android Compose docs, Swipe to dismiss or update** — the sample deletes on swipe end-to-start, uses `confirmValueChange`
  and calls the colored variant "a longer threshold before the action registers"; no guidance about accidental triggers.
  The `rememberSwipeToDismissBoxState` reference marks `confirmValueChange` deprecated; default positional threshold
  56 dp (search excerpt of the API reference, not read in full).
  https://developer.android.com/develop/ui/compose/touch-input/user-interactions/swipe-to-dismiss
- **Wear OS, Swipe to reveal (Android design guide)** — the only Google spec with explicit thresholds: <50 % width snaps
  back, 50–75 % **reveals actions**, >75 % commits the primary action; "For destructive actions, add an undo".
  https://developer.android.com/design/ui/wear/guides/components/swipe-to-reveal
- **Material snackbar** — "To allow users to amend choices, display an 'Undo' action"; snackbars are low-urgency and
  transient (m2 confirmation & acknowledgement). https://m3.material.io/components/snackbar ,
  https://m2.material.io/design/communication/confirmation-acknowledgement.html (pages did not render for me; quotes from
  search excerpts). M3 gestures page (swipe) also did not render: https://m3.material.io/foundations/interaction/gestures
- **NN/g, Angie Li, "Using Swipe to Trigger Contextual Actions" (2017-02-12)** — swipe actions lack signifiers; keep the
  content visible while swiping; confirm destructive actions **or**, when repetitive, "support easy undo" and make it
  highly visible; don't let contextual swipe conflict with other swipes. https://www.nngroup.com/articles/contextual-swipe/
- **NN/g, Jakob Nielsen, "Confirmation Dialogs Can Prevent User Errors (If Not Overused)" (2018-02-18, reviewed
  2026-08-07)** — confirm only serious/irreversible actions; routine confirmations get clicked through; "go to great
  lengths to provide undo". https://www.nngroup.com/articles/confirmation-dialog/
- Secondary: LogRocket notes Google Drive skips confirmation because deleted files go to Trash (undo + recoverable
  history). https://blog.logrocket.com/ux-design/double-check-user-actions-confirmation-dialog

## Recommendations for Kalil (fit P8 two ways, P9 undo-don't-ask, P10 tap budgets, P11 one tool)

1. **Stop deleting on swipe.** Turn the row swipe into *swipe-to-reveal* (partial swipe shows a Remove button that needs a
   tap), or drop the row swipe entirely. Removal stays two ways: (i) tap row → ItemEditor → "Remove", (ii) long-press →
   menu → Remove. Basis: MacroFactor/Lose It!/Cronometer short swipe; NN/g contextual swipe; Cronometer accidental-delete
   threads. Keeps P9 (no dialog) while removing the zero-intent path.
2. **If any swipe stays, make it hard to trigger while scrolling:** start the horizontal drag only when horizontal motion
   clearly dominates (e.g. |dx| > 2·|dy| after touch slop), use a large positional threshold (Wear spec: >75 % width to
   commit, 50–75 % only reveals) and ignore flings started during a vertical scroll. Add a QA "diagonal scroll" case in the
   interruption/edge shapes (Lesson from 1.0.1: tests must use realistic input).
3. **Undo that says what it undoes:** snackbar text names the food, amount and kcal ("Removed hummus · 150 g · 250 kcal")
   in Hebrew/English; longer duration (Long, or keep until the next action / leaving the screen) — Cronometer users found a
   ~1 s banner useless. TalkBack must announce it.
4. **Recently removed / trash:** soft delete is already in the data model (tombstones, D-42). Show "Removed today (n)" at the
   bottom of the day or in the day menu with one-tap Restore, kept at least until the day closes. This answers "I can't tell
   what was deleted" even after the snackbar is gone (Cronometer staff proposed the same; Drive's Trash pattern).
5. **Stay in Add after saving one food.** After Save, keep the add screen open on the same meal, clear the search box,
   and show a compact "Breakfast: 2 added · 410 kcal — Done" bar (MacroFactor Plate / Cronometer "always multi-add" /
   Noom "Add More"). Done (or back) returns to Today. Single-food users pay one extra tap at most; the meal case saves
   re-entering the flow for every item.
6. **Check-to-add from usual/recent lists:** checkboxes (or a "+" per row that adds the default portion without opening the
   editor) on the usual-now/recent lists, then one save — MFP "Add Checked", Cronometer Multi-Add, MacroFactor quick "+".
   Fold into the one save writer (P11), not a second add path.
7. **Keep viewing and editing calm on Today.** MFP's 2026 move of the log behind "View All" with big cards drew heavy
   backlash, so keep the meal list visible on Today, but make rows inert to accidental gestures (rec. 1) and route all
   edits through tap → ItemEditor.

## Could not verify
- Yazio, FatSecret, Lose It!: where the user lands after adding one food; Lose It! delete steps (official page 403, seen
  only via a third-party mirror). MyFitnessPal's current (post-April-2026) delete gesture and multi-add on Android.
  Whether any app's undo banner duration is documented. Exact text of Material 3 swipe/gesture guidance (page did not
  render). These need a hands-on check on a device.

## Sources (accessed 2026-12-03)
- Noom Android: https://www.noom.com/support/faqs/using-the-app/logging-and-tracking/food-and-water/2025/10/how-to-log-and-edit-meals-on-android/ (Oct 2025)
- Noom iOS: https://www.noom.com/support/faqs/using-the-app/logging-and-tracking/food-and-water/2025/10/how-to-log-edit-meals-on-ios/ (Oct 2025)
- Noom photo/voice/text: https://www.noom.com/support/faqs/using-the-app/logging-and-tracking/food-and-water/2025/10/how-to-log-meals-using-photo-voice-or-text/
- MFP community delete threads: https://community.myfitnesspal.com/en/discussion/10915862/how-do-i-delete-a-food-entry (undated/older)
- MFP add food help: https://support.myfitnesspal.com/hc/en-us/articles/360032274592-How-do-I-add-a-food-to-my-food-diary (403; excerpt)
- MFP Today tab help: https://support.myfitnesspal.com/hc/en-us/articles/39985611667341 (403; excerpt, 2026)
- MFP redesign coverage: https://piunikaweb.com/2026/04/24/myfitnesspal-new-update-complaints/ (2026-04-24); https://rekkon.pages.dev/blog/myfitnesspal-redesign-2026 (competitor, 2026-05-06 upd. 2026-10-31)
- MFP multi-add (3rd party): https://ntro.it.com/how-do-i-add-multiple-items-to-a-meal-on-myfitnesspal
- Lose It! delete: https://loseit.zendesk.com/hc/en-us/articles/53007221459348-How-to-Delete-a-Food-Log (403); mirror https://easyhealthyfoods.com/how-to-delete-food-from-lose-it-app/
- Lose It! recipes: https://loseit.zendesk.com/hc/en-us/articles/47345201948052-Using-Recipes-in-Lose-It
- MacroFactor delete: https://help.macrofactorapp.com/en/articles/96-delete-foods-from-your-timeline
- MacroFactor multi-add: https://help.macrofactorapp.com/en/articles/40-multi-add-foods ; https://help.macrofactorapp.com/en/articles/215-how-to-log-food-in-macrofactor
- MacroFactor logger blog: https://macrofactor.com/new-food-logger/ (updated 2024-09-25)
- Cronometer delete: https://support.cronometer.com/hc/en-us/articles/360019003171 (403; excerpt)
- Cronometer swipe/undo thread: https://forums.cronometer.com/discussion/comment/18330 (2022-09 … 2023-11)
- Cronometer "No sliding deletes": https://forums.cronometer.com/discussion/6539/no-sliding-deletes (2024-12)
- Cronometer multi-add: https://cronometer.com/blog/food-search-updated (2024-05-16); https://forums.cronometer.com/discussion/4746/searching-and-adding-multiple-foods
- Yazio delete: https://help.yazio.com/hc/en-us/articles/360002407038-How-do-I-delete-Diary-entries (403; excerpt)
- Yazio meals: https://help.yazio.com/hc/en-us/articles/360000620798-What-are-meals
- FatSecret: https://www.fatsecret.com/fatsecret-app-help/getting-started/how-to-find-and-log-food (403; excerpt)
- MyNetDiary: https://www.mynetdiary.com/help/logging-food/how-do-i-delete-food-entries-in-my-meal-breakfast
- Android/Material/NN/g: see "Platform and UX guidance" above.
