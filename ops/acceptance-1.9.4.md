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

## B. The owner's phone check (about 15 minutes)
**Before installing:** Settings › גיבוי › „גבה עכשיו“, and see „היום ב-…“. Install the beta over the current app —
never uninstall (Android cannot go back a version without deleting the data; the backup can be restored into 1.9.3,
because the data format did not change).

1. **הנתונים שלך:** אתמול והיום באוכל, השקילות, המים — הכול כמו לפני ההתקנה.
2. **מסך הבית:** מה שנשאר בטבעת שווה למה שכתוב ב„אוכל“. אריח המים מוסיף שוב את המשקה האחרון; „בטל“ בפס למטה מחזיר.
3. **„+“:** בכל ארבע הלשוניות נפתח אותו תפריט; לחיצה ארוכה פותחת את Claude. ביום של אתמול (‹) שסגרת — שואל אם לפתוח.
4. **הוספה:** חפש, „+“ על שני פריטים, „סיום“. שניהם ב„אוכל“, וכל אחד אפשר לבטל.
5. **אוכל:** הארוחות לפי שעה, „עכשיו“ במקום הנכון; יום סגור נעול.
6. **התקדמות:** ארבעה נושאים; נגיעה ביום בגרף מראה את המספרים שלו; גרירה עוברת יום־יום; „⤢“ פותח טבלה, ושורה בה
   פותחת את אותו יום. במשקל: ירידה נראית כקו שיורד ימינה.
7. **שקילה:** הקלדה, שמירה, הנקודה החדשה בגרף. הבועה מגיבה אותו דבר גם אם המשקל עלה.
8. **צום** (אם מופעל): התחלה וסיום מהאריח; „צומות קודמים“.
9. **מצב כהה + טקסט גדול** (הגדרות הטלפון): מבט על הבית וההתקדמות — שום דבר לא חתוך.
10. **„הראה לי“:** שלושה צעדים; אחר כך ב„שינויים“ אין שום רשומה חדשה.
11. **תרופות** (אם המודול פעיל): אין בועה ליד מידע על התרופה.

**משהו מוזר?** צילום מסך + אם הייתה קריסה, הקובץ ב־`Download/Kalil`. שלח לי, ואני אקבע אם זה חוסם.
