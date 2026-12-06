# 014 architect review (fresh context) — 2026-12-06

**What was reviewed:**
- `specs/014-pro-redesign/` (spec, plan, ux-flows, copy, tasks, qa-flows, mockups v4);
- D-103…D-108 and R77…R82;
- design-system §Q/§R;
- `ops/redesign-prompt.md`.

**Who:** a Goldfish reviewer with no history of the design grill. It read the 1.9.3 code on `origin/013-bubble-brand`.
**Result:** 25 findings: 7 High, 13 Medium, 5 Low. **All of them are accepted and fixed in the docs** before any build. Two of the fixes are assumptions the builder asks the owner about at the end (spec › Clarifications › Assumed #1 and #2).

**New decisions:** D-109 (the „+“ FAB on the four tabs) and D-110 (nothing is lost; Progress places; `FastingDest`).
**Amended decisions:**
- D-105: the nav never hides, and data never bounces;
- D-106: today on the right, keeping R-02; per-day targets; day kinds;
- D-108: food accent `#B5631C`.

**New tasks:** T690 (`:core` small rules) and T691 (the Fasting area).

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | High | The Add tray had „שמור“, with items waiting until save. That contradicts D-90 (each item saves as added), adds a tap, and risks a lost tray on process death. The D-94 question was asked at save time, not at capture | FR-V31: each „+“ saves at once; the tray says „סיום“ and only closes. F80 G1 = one journal entry per item; F80 I1 = process death. The D-94 question comes at capture, naming the day. §P MealTray amended (floating 64). Mockup fixed |
| 2 | High | The global FAB on Today contradicts FR-H05 / §P C5. Its tap opened food-only Add, so the „+“ sheet's other entries lost their home. The long-press was described as "a menu", which is wrong | **D-109**: the FAB is on the four tabs; tap = the same 1.9.3 `KalilFabMenu` sheet; long-press = the Claude camera. §P C5 amended. Assumption #2 |
| 3 | High | Home lost the Food card's „+ הוסף“ / „פתח מחדש“ and the tile quick actions. SC-V1 said the tap tests are "unchanged" | FR-V20: the hero footer carries the Food action; every tile names its action. SC-V1 = tap **counts**, and selectors may move (T660 screen map). Mockup fixed |
| 4 | High | Progress dropped the D-73 consistency card, the weekly summary + Story, patterns, maintenance/regain/outlier notes, the weigh-ins history and past fasts. „ימים מלאים“ was a new, undefined metric | **D-110** + FR-V22 table + plan §4.1: every card has a named place. „ימים מלאים“ is replaced by D-73's „ימים עם רישום“ |
| 5 | High | „Today on the left“ reverses the 003 re-audit fix R-02 (a falling weight drew as a rising line). The plan cited a `scaleX` that does not exist | FR-G02 / D-106: LTR in both languages, today on the right, as `ProgressScreen.kt:460` does today. The R-02 test is kept (F81 B2). Mockup fixed. Assumption #1 |
| 6 | High | Fasting had no area route (More › צום opens Settings), and the Today `Hero.FASTING` state was missing | **D-110**, FR-V23, **T691** `FastingDest` from existing parts. FR-V20 hero while fasting; fasting off → wide weight tile, no route |
| 7 | High | Food accent `#C8742A` was below 3:1 on its track, its container and cream, and accents were used for small text | Accent `#B5631C` (track 3.61, container 3.67, cream 3.84, white 4.41 at 18/700); text tone `#A85B17` for numbers; SC-V2 covers accent/track, accent/container and text pairs |
| 8 | Med-High | On Food, the header bubble sat about 40 dp from „1,130“. The medication line could share the close-day sheet with the bubble | A 24 dp header gap on Food; no bubble while the low-intake line shows (FR-V12, FR-V32); F77 E4 |
| 9 | Med-High | The water-goal cup reacts to a value. "Evening kind" and Today's "companion" were undefined | The cup is dropped. Time bands MORNING / COMPANION (Today: FOOD) / SLEEPY with greetings (FR-V13, plan §5) |
| 10 | Medium | `ChartSeries` left undefined: the logged-day rule, FASTED, PARTIAL, pending photos, missing protein, changing targets, the rolling week vs D-73, water | FR-G03 day-kind table, per-day `target` on `ChartPoint`, `DayKind`, a protein note, water against the user's goal, rolling week ≠ D-73 week (FR-G04, plan §3.1) |
| 11 | Medium | Off-trend weigh-ins changed `WeightTrend` behaviour; ± replaced typed entry; the road % was uncomputed; „בקצב בטוח“ was an unchecked claim | 1.9.3 outlier flow unchanged; typed entry stays the default and ± is the second way; `GoalProgress` in `:core` (LOSS only, else „שמירה על משקל“); „בקצב בטוח“ removed |
| 12 | Medium | The nav hid on scroll (§P: never); padding ignored the change bar; labels were ellipsized at 200 %; theme colours and the Claude dot were undefined | The nav never hides; padding = the measured stack; icon-only unselected items at ≥ 1.5; theme roles; the dot on „עוד“ (FR-V10) |
| 13 | Medium | §P/§Q lines overridden by 014 were not marked amended; bubble sizes were inconsistent (104, 170) | Amended notes on §P (motion, MealTray, bottom bar, C5) and §Q (HEADER 56). Final `BubbleSize` = 40/56/72/160 |
| 14 | Medium | Data animations overshoot (damping 0.75); "three new tokens" was wrong; stagger and easing values were inconsistent | Data never bounces (damping 1.0, `dataSpatial`); `ringFill` and `stagger` 40/6 kept; one new `countUp` with EaseOutCubic; F84 G2 overshoot test |
| 15 | Medium | The save moment was undefined for screens without a FAB, for edits, undo, medication, close day and fasts | FR-V40 table by write kind |
| 16 | Medium | Close day listed only three options and auto-left, dropping „בטל“ | FR-V32: restyle only; every 008 option and „בטל“ kept |
| 17 | Medium | Today's key order contradicted 1.9.3 (backup at the top), and items were missing (status, spotlight, coach, past/ahead, medication line and chips) | FR-V20 full key table in the 1.9.3 order; medication line and chips inside the hero; coach tip 2 new copy |
| 18 | Medium | Two sources of truth for area colours (`KalilDataColors`); the orange warning reused food's colour; tile colours for Claude and „האוכל שלי“ were undefined | `KalilAreaColors` replaces the per-area fields (they delegate); a stale backup uses `BackupBanner`; Claude mint, „האוכל שלי“ in the food roles |
| 19 | Medium | „Another amount“ in Water and Claude on the FAB were only behind a long-press (P8, FR-E09) | A visible „עוד“ in Water plus TalkBack custom actions; Claude is also in the „+“ sheet |
| 20 | Medium | The 10.5 axis is under the 12 minimum; 44 dp targets | Axis at 12; "a 44 visual inside a 48 target" (FR-V02) |
| 21 | Low-Med | copy.md had missing keys, missing plurals and duplicates (`close_all_done`, `saved_toast`) | copy.md rewritten: all keys added; plurals marked; reuse `close_day_all_logged` and the D-89 sentences |
| 22 | Low | The full view entered "from the left" in one doc and "from the start side" in another | "From the end side (left in RTL, right in LTR)" everywhere |
| 23 | Low | Plan refs: `ThemeContrastTest` → `ThemeQualityTest`; `Routes.ChartFull` → `@Serializable ChartFullDest`; risk ids | Fixed (plan §1.1, §3.4, §8) |
| 24 | Low | tasks.md: the assumptions were not logged; SC-V7 had no task; new calculations had no `:core` task | T660 logs the assumptions and builds the function table; T687 proves SC-V7; **T690** for GoalProgress, WalkSuggestion, BackupFreshness and FastWeek |
| 25 | Low | Claude cards lost actions, quick replies and feedback; table row behaviour was undefined; old weigh-ins were unreachable without "ALL" | FR-V42 keeps them, with chips from `cardJson`; FR-G07 row behaviour by topic; Weight › „כל השקילות“ |

**What the owner still decides** (asked once, at the end of the build):
1. **Chart direction:** today on the right (kept, R-02), or on the left (the v4 look; needs an R-02 amendment).
2. **The „+“ tap:** the full sheet (kept), or Add food directly.
3. **The other three assumptions** in spec › Clarifications: the topics, ±10 % and the year range.
