# R2 — Home/summary split, undo+redo, navigation, visual (web research, 2026-12-03)

Legend: [V] = verified from a primary or official source fetched today. [S] = secondary/press source. [U] = unverified / my inference / not found.

## 1. Dashboard vs diary: how the leaders split it

| App | Home ("summary") holds | Where the full log lives | Log a known food from home | Quick actions kept on home | What drew praise / complaints |
|---|---|---|---|---|---|
| **MacroFactor** | Today's progress vs targets, Nutrition & Targets widget (tap day / weekly summary, consumed vs remaining toggle), expenditure + weight-trend widgets [V, dashboard revamp, rolled out 2024-09-26] | Separate **Food Log** tab (timeline by hour) [V] | Configurable **Shortcuts Toolbar** on every primary page (Dashboard, Food Log, Strategy) launches search/scan/quick add in **1 tap**; favorites + "Latest" + hourly **go-tos** at top of search → tap "+" → "Log Foods" ≈ 3 taps total [V help art. 215; tap count is my count, U]. Also widgets, long-press app icon, "+" beside an hour [V] | Toolbar (3 styles, one shows top-4 favorites above the nav bar; fades on scroll; can be turned off); "Favorites & Shortcuts" sheet = 2 taps to any workflow [V] | Top-rated: 4.47 in MyNetDiary's June-2026 scorecard, praised for fast logging + clean UI [S, competitor-published]. No undo/history documented [V: not mentioned] |
| **MyFitnessPal (Apr 2026, v26.16.0)** | "Today" home replaced the Diary tab; "the path forward", no revert [S multiple] | Behind **"View All"** [S piunikaweb 2026-04-24] | More taps than before [S] (no published counts [U]) | — | Specific complaints: diary not visible at a glance, diary turned into "gigantic, space-consuming cards", per-meal macros harder to find, food lists jump while logging, **copy/paste of single items removed**, swipe-between-days removed, week-start preference lost, surprise switch (email came after update) [S: piunikaweb, MyNetDiary June-2026, rekkon (competitor)]. Rating 1.82 (May) → 2.23 (June 2026), lowest of 12 apps [S]. MFP opened a dedicated complaints webform [S] |
| **Cronometer** | Customizable Dashboard (widgets; Nutrition Report widget added 2025-07-04, v4.42.1) [S/V blog] | Separate Diary | Bottom-nav "+" and per-group "+" (food, exercise, biometric, note, scan; customizable per group) [V support] | "+" in bottom nav | Forum: "Add option to make Diary the landing page" (Jan 2023, no staff reply) — "Dashboard gives me nothing useful", "extra clicks… when I simply want to add" [V forum]. Dashboard "just splits off information that was already on the diary" [V forum] |
| **Lose It!** | "My Day" calorie-remaining dial (since v6.0, 2014) [S] | Log on same screen | App Store copy mentions "one-tap Quick Add" and a layout for previous meals [S, undated, U] | Quick Add | No 2025–26 redesign found [U] |
| **Yazio** | Diary is home: summary on top + meal cards with "+" each [V help] | Same screen | "+" on meal card → search; iOS widgets log food/water in 1 tap [V yazio.com] | Per-meal "+", water | Little review evidence [U] |
| **Noom** | Task cards (Meal Logging card, Body Scan, steps bar, lessons) + week selector [V support 2025] | Food log reached from the card | Card → log | Task cards | — |
| **Google Health (ex-Fitbit, renamed 2026-05-19)** | **Today** tab = hub; user-customizable metrics; coach insights [V Google support/blog] | Fitness / Sleep / Health tabs (4 tabs; 2 without device) [V] | [U] | Customizable tiles | Early reviews mixed on removed features (support lists changes) [S] |
| **Samsung Health** | Home of trackers (Food, Water…), "Edit home" / long-press to reorder [V Samsung support]; mid-2026 redesign adds quick add for workout, weight, food "without digging for cards" [S SamMobile 2026-06-30, page 403, from snippet] | Tracker detail screens | Water tracker "+" on tile [V older] | Tracker tiles with inline +/- | — |
| **Apple Health** | Summary = Pinned categories + Highlights + Trends [V Apple support] | Category detail pages | n/a (no food log) | — | Pattern: summary is read-only, detail pages hold data |
| **Oura (Oct 2025)** | **Today** = scores on top + "One Big Thing" + timeline; 5 tabs → 3 (Today, Vitals, My Health) [V Oura blog, S 9to5Google] | Vitals / My Health | n/a | — | Product lead: Today is like a news app's "Top Stories" [S] |
| **Streaks (habit)** | Grid of big habit buttons, tap-and-hold = done | Same | 1 long-press | All | Reviews: accidental completes and **no clear undo**; undo later added on Watch (v11.3.0) [S App Store reviews/notes] |

**Takeaways**
- Every well-rated split keeps a **1-tap path from home into logging** (MacroFactor toolbar, Cronometer "+", Yazio per-meal "+", Samsung tile "+"). MFP's backlash came from removing the *glanceable list* and *in-place micro-actions* (copy item, day swipe, per-meal macros), not from having a summary per se.
- Hubs that only "split off information already on the diary" are seen as an extra step (Cronometer forum). The summary must add something (trend, remaining, next action), not duplicate.

## 2. Undo / redo on mobile

- **Material / Android**: snackbar is the canonical place for "Undo" after delete (Android Compose docs use exactly that example) [V]. One action per snackbar; dismiss action not needed [V material.io snippet]. Compose `SnackbarDuration.Short`/`Long`/`Indefinite`; default Short [V]. Short = 4 s, Long = 10 s in Compose source, scaled by `AccessibilityManager.calculateRecommendedTimeoutMillis` [U: from memory of androidx source, not re-checked today]. M3 says action snackbars may run "slightly longer" [S draft].
- **NN/g**: undo > confirmation for routine actions; confirmations only for serious/irreversible; overuse → habituation ("if you warn people too much, they stop paying attention") [V Nielsen 2018, reviewed 2026-08-07]. "If users are likely to make many actions in short succession, support multiple Undo and Redo"; undoing only the last action is often not enough; **Google Drive's disappearing snackbar is easy to miss** — contextual undo needs good visibility [V Rosala 2020].
- **Apple HIG** (fetched today) [V]: help people *predict* the result ("Undo Name", "Redo Address Change"); **show** the result (scroll to/highlight restored item); allow multiple undo; consider batch revert; dedicated undo/redo buttons only when necessary, standard symbols, in a toolbar. Shake-to-undo is undiscoverable (NN/g; Gruber; informal poll: 35% ever used it) [V/S].
- **Consumer apps with explicit redo**: Google Keep (undo/redo arrows in note editor bar since 2017; session-only) [S]; Gboard undo (2025) [S]; Notion mobile (Undo/Redo in ⋯ menu) [S]; Procreate (2-/3-finger tap) [U, not re-checked]. → **Redo is common inside editors (text/canvas), rare in record-list apps.** In list apps the norm is per-action Undo snackbar + Trash (Gmail undo send 5–30 s [V Google blog]; Google Photos trash 30 days, cut from 60 in Sep 2026 [S]).
- **History/activity logs**: Todoist activity log is **read-only** (can't reverse from it; free = 7 days) [V]; Google Docs version history is desktop-centric, mobile support unclear [U]. No calorie app found with a "changes today" log + per-item revert [U: none found] → this would be a differentiator, but must stay simple.
- **Best pattern for a non-technical user** (synthesis): (1) instant snackbar "Deleted Omelette · Undo" (time-limited); (2) a persistent, per-area **"Recent changes"** list (today) where each row reads as a sentence ("12:40 Deleted: Omelette, 320 kcal") with a single "Restore"/"Undo" button per row; reversing a row is itself a new logged change (so "redo" = undo the undo, no hidden stack semantics); (3) Redo only as the snackbar after an Undo ("Restored · Redo") and in the changes list — not as a global toolbar button.

## 3. Navigation

- Navigation bar = **3–5 destinations** at the same hierarchy level; drawer is worse on phones (top reach) [V Android design guide]. One FAB-level primary action at a time [V].
- NN/g: pure "navigation hub" adds a step to every move; suits apps where people do one task per session [S summary of NN/g mobile-navigation-patterns]. Pattern guidance: when cross-section traffic is frequent, use persistent tabs; hybrid = hub home + direct links [S].
- Thumb zone: Hoober 2013 (1,333 obs.): 49% one-handed; bottom is easiest; later (2017–2020) he warns against treating the zone as a fixed rule [S]. Practical: primary actions bottom-half; RTL mirrors which side is easiest [U inference].
- **Predictive back**: system back-to-home/cross-activity animations on by default on Android 15+ (Android 13–14 via dev options); Navigation Compose ≥ 2.8.0 cross-fades on swipe-back; M3 ≥ 1.3.0 for SearchBar/ModalBottomSheet/drawers; intercepting back at the root disables back-to-home animation [V]. → spokes must be real nav destinations (not custom back handlers) so swipe-back previews Today.

## 4. Visual: what reads as "professional"

- Oura 2025: one hero scores row, "One Big Thing", colour encodes state, a timeline below [V/S]. MacroFactor: one hero widget (targets), secondary widgets (expenditure, trend), toolbar for actions [V]. Apple Health: pinned cards + highlights, summary read-only [V]. Gentler Streak: ADA 2024 Social Impact, rest-friendly tone [V Apple].
- Common traits [synthesis, U]: one hero metric (ring/bar for remaining calories), 2–4 compact secondary cards of equal weight, each card tappable as a whole into its area, one primary action (FAB or toolbar), restrained colour (state colour only), no content feeds. MFP's "gigantic cards" are the counter-example: cards too big for list data.

## Risks

1. **Tap inflation** (MFP lesson): moving logging off home adds 1+ taps per log; logs happen 5–15×/day. Mitigate: keep 1-tap repeat/usual chips and a quick "+" on home; the area is where you *review/edit*, not the only door to *add*.
2. **Loss of glanceability**: user can't see what he ate without leaving home. Keep a compact "today so far" line per meal on the summary.
3. **Lost micro-features**: MFP's anger was over small things removed (copy item, swipe days, per-meal macros). Inventory every existing gesture/action before the move; none disappears silently.
4. **Surprise switch**: MFP users hit the change after auto-update. Ship with a one-time "what moved" card.
5. **Undo invisibility**: snackbar times out / missed (NN/g on Drive). Need a persistent changes list.
6. **Undo-stack confusion**: global multi-step undo across areas is unpredictable (Apple HIG: people don't remember what undo targets). Scope per area + label every action.
7. **Redo semantics**: redo after a new change is normally lost in stack models — confusing. Model reversals as new events.
8. **Data safety**: undo windows must not race with backup/sync; soft-delete (tombstones) until window/history expires.
9. **Hub-only navigation** if areas reachable only via Today → back-and-forth for cross-area tasks.

## Recommendations (8–10)

1. **Today = summary + doors + 1-tap add.** Hero card (calories left/ring), then one card per area (Food, Water, Weight, Fasting…) — whole card opens the area; each card also has one inline quick action (water +1 glass, food usual/repeat chip, weigh-in). Target: logging a known food ≤ 2 taps from home, unchanged from today.
2. **Never remove a home action without a measured replacement**: audit current Today actions/tap budgets (P10) and keep or move each explicitly; publish a "what moved" card once.
3. **Areas own review/edit/delete.** Full day list, edit, delete, copy, swipe between days live in the area screen (Food diary), dense list rows, not big cards.
4. **Undo snackbar on every add/edit/delete** with a specific label ("Deleted Omelette · Undo"), one action, Long duration (Indefinite while a TalkBack user is focused); show the result (scroll/highlight restored row) per Apple HIG.
5. **Redo = undo of the undo**: after Undo, snackbar shows "Restored Omelette · Redo". No global redo button.
6. **Per-area "Today's changes" list** (history icon in the area's top bar): plain-language rows, each with its own Undo, so any single change — not just the last — can be reversed; reversing appends a new row. Keep 7 days [U: number to be decided].
7. **Soft-delete with tombstones** until the change history expires; undo restores the same id (fits existing tombstone decision D-42) — no confirmation dialogs for routine deletes; confirm only bulk/irreversible actions (NN/g).
8. **Nav: keep a 3–5 item bottom bar** (e.g. Today, Food, Progress, More) rather than pure hub-and-spoke; Water/Weight as spokes from Today cards + within Progress. Spokes as Navigation Compose destinations (≥ 2.8.0) so predictive back previews Today on Android 15+; M3 ≥ 1.3.0 sheets.
9. **Visual hierarchy**: one hero metric, equal-weight secondary cards, one primary action (FAB "+" opening the add sheet), state colour only, primary controls in the bottom half; mirrored correctly in RTL.
10. **Avoid swipe-to-delete as the only delete**; offer two ways (overflow/long-press + swipe with undo) per P8, and let undo make swipe safe.

## Sources
- MacroFactor dashboard revamp (2024-09): https://macrofactor.com/dashboard-revamp/
- MacroFactor new food logger: https://macrofactor.com/new-food-logger/
- MacroFactor help, how to log food: https://help.macrofactorapp.com/en/articles/215-how-to-log-food-in-macrofactor
- PiunikaWeb, MFP complaints (2026-04-24): https://piunikaweb.com/2026/04/24/myfitnesspal-new-update-complaints/
- MyNetDiary scorecard June 2026 (competitor-published): https://www.mynetdiary.com/diet-app-scorecard-june-2026.html
- Rekkon on MFP redesign (competitor): https://rekkon.pages.dev/blog/myfitnesspal-redesign-2026
- Cronometer forum, Diary as landing page: https://forums.cronometer.com/discussion/5526/add-option-to-make-diary-the-landing-page
- Cronometer support (+ button): https://support.cronometer.com/hc/en-us/articles/360019002571
- Yazio help / iOS page: https://help.yazio.com/hc/en-us/articles/360000620798-What-are-meals , https://www.yazio.com/en/start/ios-app
- Noom Android logging (2025-10): https://www.noom.com/support/faqs/using-the-app/logging-and-tracking/food-and-water/2025/10/how-to-log-and-edit-meals-on-android/
- Google Health app: https://blog.google/products-and-platforms/products/google-health/google-health-app/ , https://support.google.com/googlehealth/answer/17068213
- Samsung Health trackers: https://www.samsung.com/us/support/answer/ANS10001351 ; SamMobile (2026-06-30): https://www.sammobile.com/news/theres-an-all-new-samsung-health-and-heres-whats-changed/
- Oura new app (2025-10): https://ouraring.com/blog/new-oura-app-experience/ , https://9to5google.com/2025/10/20/oura-app-redesign/
- Apple Health summary: https://support.apple.com/104997
- Apple Design Awards 2024: https://developer.apple.com/design/awards/2024
- Streaks App Store: https://apps.apple.com/us/app/-/id963034692
- Android Compose snackbar: https://developer.android.com/develop/ui/compose/components/snackbar
- Material snackbars: https://material.io/components/snackbars
- NN/g confirmation dialogs: https://www.nngroup.com/articles/confirmation-dialog/
- NN/g user control and freedom: https://www.nngroup.com/articles/user-control-and-freedom/
- NN/g mobile navigation patterns: https://www.nngroup.com/articles/mobile-navigation-patterns/
- Apple HIG undo and redo: https://developer.apple.com/design/human-interface-guidelines/undo-and-redo
- Gruber on shake to undo: https://daringfireball.net/2018/08/shake_to_undo ; Tsai: https://mjtsai.com/blog/2018/08/24/on-shake-to-undo
- Google Keep undo/redo (2017): https://9to5google.com/2017/07/13/google-keep-android-undo-redo-controls-update/
- Notion undo (third party): https://androidauthority.com/how-to-undo-notion-3318525
- Todoist activity log: https://todoist.com/help/articles/209430045
- Gmail undo send: https://blog.google/products/gmail/how-to-unsend-email-gmail/
- Google Photos trash 30 days: https://androidauthority.com/google-photos-30-days-trash-3708519
- Android layout & nav patterns: https://developer.android.com/design/ui/mobile/guides/layout-and-content/layout-and-nav-patterns
- Predictive back setup: https://developer.android.com/develop/ui/compose/system/predictive-back-setup
- Hoober thumb zone summaries: https://smashingmagazine.com/2016/09/the-thumb-zone-designing-for-mobile-users
