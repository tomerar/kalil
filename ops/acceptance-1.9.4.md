# Acceptance of 1.9.4 (014) before the public release

**Owner decision 2026-12-08:** all three layers. After the builder's T689 (merged to `main`, beta sent), and **before**
the owner presses Actions › release (D-92):
1. the architect's independent acceptance check (below, §A) → `docs/reviews/2026-12-XX_194-acceptance.md`;
2. the owner's 15-minute phone check (§B);
3. 2–3 days of daily use on the beta. Only then the public release.
A finding rated S1/S2 in §A or §B blocks the public release until it is fixed with a regression test.

## A. The architect's check (fresh context, not the builder)
Base: the merge commit of `014-pro-redesign` into `main`, against the 1.9.3 merge (`ab6ee287`).

1. **The tests are real.**
   - No test file deleted; no new `@Ignore`, `assumeTrue`, skipped case, loosened assertion or widened tolerance
     (diff of `android/*/src/test/**` and `androidTest/**`).
   - Only the agreed tests changed on purpose: `T612NavigationTest` D01 (D-109) and `T645BubblePlacementTest` header
     rows (D-104, owner #6). Any other edited assertion needs a reason in its commit body.
   - Every golden re-record is listed with a reason; spot-check 10 of them against the mockups.
2. **Data safety (SC-V7).** `FROZEN_V6_SHA256` and the exported schema unchanged; backup format 4 unchanged (contract,
   fixtures); no new DAO write path; every write goes through `ChangeWriter` (R61 architecture test still asserts it);
   no new DataStore key holds a value (only "seen" flags); the walk and the save moment write nothing.
3. **Every promise has a test that checks it.** SC-V1…V9 and SC-G1…G3: open each test named in the build log and
   confirm it asserts the criterion (not only its name). `qa_coverage.py --check` lists F77–F84 with no gaps.
4. **Run the `:core` tests here** (pure Kotlin; no Android SDK in the architect's container): `ChartSeries`,
   `BubbleMood`, `GoalProgress`, `WalkMinutes`, `FastWeek`, `MethodConstantsTest`. The `:app` suite is the builder's
   (two green full runs required by T687).
5. **Risk spots, read in the code:** the FAB's day (past/closed/ahead day, selection mode, D-94 ask from every tab);
   no bubble with medication (A-1) or within 48 dp of a number; the fast stays unjournaled (A-5); charts: unlogged =
   dot, FASTED = 0, averages, today on the right (R-02); tap counts (SC-H3/H4, SC-V8 function table); Hebrew plurals.
6. **The look:** screenshots (he/en, light/dark, 200 %) side by side with `mockups.html` and `screens/`; contrast.
7. **Drift:** read the builder's T688 drift report; spot-check five claims against the code.

## A+. The owner's screenshots, 2026-12-08 (seen on 1.9.3; checked against the 1.9.4 branch at `f340cb14`)
**O-1 (S2) Words squeezed beside a long button.** Today, an earlier closed day: the Food card's per-meal line wraps one
word per line („ארוחת / בוקר / • 550 …“) next to „היום סגור ✓ · פתח מחדש“, and the past-day card („שכחת ארוחה? …“)
wraps the same way next to „הוסף ארוחה ליום הזה“. Cause: a `Row` measures the button first (no weight, one line) and
the words get what is left. **Still in 1.9.4:** `TodayHero.kt` `HeroFoodPart` and `NextActionCard.kt` use the same
`Row(body.weight(1f), button)` and stack only at font scale ≥ 1.5.
- Fix (both, and any card with a long button): the button goes under the words, at the end, whenever the words would
  get less than 60 % of the card's inner width — or always, for these two cards.
- Test: Today on an earlier closed day with four meals, at 100 % font, 360 dp and 411 dp wide, he and en: the words'
  width ≥ 60 % of the card and no line holds a single word (layout assertion + golden).
- Builder: fixed in 23ca2cd0 (BUG-173), tests `O1WordsBesideButtonTest` (360/411 dp × en/he; red → green), goldens
  `today_past_closed{,_360}_*`; one `WordsAndAction` layout (60 % rule) also on the area cards, Food's meal header and
  not-logged line and the change rows (question #64).

**O-2 (S2) The weight chart can't be read.** 1.9.3 Weight area, two weeks, weigh-ins 117.0 (8.11), 120.0 (5.12) and
117.5 (8.12): one axis label („116“) and no other number; the 120.0 weigh-in is not drawn; a dashed grid; a fill from
an arbitrary 116; today's dot clipped at the edge; no way to read a day's value. 1.9.4's `KalilChart` replaces it
(ticks from the trend **and** the weigh-ins, weigh-ins as dots, solid hairlines, no fill, tap a day, full view +
table), so the check is that it works **with this data shape**: sparse weigh-ins and a 3 kg jump.
- Every weigh-in in the range is a clearly visible dot. The branch draws them at 35 % alpha and hides them in YEAR:
  raise them to the solid accent (6 dp, card-coloured ring) so they read as data; YEAR may stay without them.
- At least **3** labelled value ticks (`ChartSeries.ticks` may return 2: make the minimum 3), covering every trend
  point and every weigh-in; nothing clipped at either edge, today's point included.
- The readout on open: „מגמה היום 117.4 · שקילה אחרונה 117.5“; a tap on 5.12 shows the 120.0 weigh-in with that day's
  trend; the full view's table lists all three weigh-ins.
- Test: a screenshot + values test on this exact fixture (three weigh-ins, gaps of 27 and 3 days), he and en, light
  and dark.
- Why not "a professional Android chart": Kalil already uses Vico, the standard Compose chart library. 1.9.3 used it
  almost with its defaults; 1.9.4 configures it properly (D-106). If O-2 still fails on the phone, the chart is
  re-specced before the public release.
- Builder: fixed in 8b1f633d (BUG-174), tests `ChartTicksO2Test` (:core, ticks ≥ 3; red → green) and
  `O2WeightChartTest` (values, readout + tap on 5.12 in week and month, the table; en + he; 5/5 red → green), goldens
  `chart_weight_o2_{week,month}_{light,dark}_{en,he}_100pct`. On this fixture the 120.0 is imported and 3 kg off the
  trend, so the trend leaves it out until confirmed: today's trend is 117.36 → „117.4“ (asserted); the chart still draws
  it (question #63). „חודש“ = 30 days (9.11–8.12), so 117.0 shows on „3 חודשים“ and in the table (question #65).

## B. The owner's phone check (about 15 minutes)
**Before installing:** Settings › גיבוי › „גבה עכשיו“, and see „היום ב-…“. Install the beta over the current app —
never uninstall (Android cannot go back a version without deleting the data; the backup can be restored into 1.9.3,
because the data format did not change).

1. **הנתונים שלך:** אתמול והיום באוכל, השקילות, המים — הכול כמו לפני ההתקנה.
2. **מסך הבית:** מה שנשאר בטבעת שווה למה שכתוב ב„אוכל“. אריח המים מוסיף שוב את המשקה האחרון; „בטל“ בפס למטה מחזיר.
3. **„+“:** בכל ארבע הלשוניות נפתח אותו תפריט; לחיצה ארוכה פותחת את Claude. ביום של אתמול (‹) שסגרת — שואל אם לפתוח.
4. **הוספה:** חפש, „+“ על שני פריטים, „סיום“. שניהם ב„אוכל“, וכל אחד אפשר לבטל.
5. **אוכל:** הארוחות לפי שעה, „עכשיו“ במקום הנכון; יום סגור נעול.
5a. **מסך הבית ביום קודם וסגור** (‹ פעם אחת): הטקסט ליד הכפתורים קריא — לא מילה בכל שורה.
6. **התקדמות:** ארבעה נושאים; נגיעה ביום בגרף מראה את המספרים שלו; גרירה עוברת יום־יום; „⤢“ פותח טבלה, ושורה בה
   פותחת את אותו יום. במשקל: ירידה נראית כקו שיורד ימינה.
7. **שקילה:** הקלדה, שמירה, הנקודה החדשה בגרף. הבועה מגיבה אותו דבר גם אם המשקל עלה. בגרף המשקל: כל שקילה היא נקודה
   שרואים (גם ה־120.0), יש לפחות שלושה מספרים בציר, ונגיעה ביום מראה את המספר שלו.
8. **צום** (אם מופעל): התחלה וסיום מהאריח; „צומות קודמים“.
9. **מצב כהה + טקסט גדול** (הגדרות הטלפון): מבט על הבית וההתקדמות — שום דבר לא חתוך.
10. **„הראה לי“:** שלושה צעדים; אחר כך ב„שינויים“ אין שום רשומה חדשה.
11. **תרופות** (אם המודול פעיל): אין בועה ליד מידע על התרופה.

**משהו מוזר?** צילום מסך + אם הייתה קריסה, הקובץ ב־`Download/Kalil`. שלח לי, ואני אקבע אם זה חוסם.
