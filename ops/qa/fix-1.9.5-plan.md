# 1.9.5 fix plan: the acceptance findings

**Source:** `docs/reviews/2026-12-08_194-acceptance.md` (findings #1–#28) and `ops/questions.md` #66.
**Owner decision (2026-12-08):** fix all of them in 1.9.5, a fixes-only pass with no new features. The public release
waits for this pass and the owner's phone check.
**Branch:** `fix-1.9.5`. **Task:** T693 in `specs/014-pro-redesign/tasks.md`.
**Details:** each row has its BUG entry in `ops/qa/bugs.md` with a regression test.

| Order | Finding | Sev | BUG | Fix (smallest) | Regression test |
|---|---|---|---|---|---|
| 1 | #1 frame „+“ uses the shown day | S2 | BUG-175 | the frame FAB reads today, never `SelectedDay` | FAB from Progress with yesterday shown: today's kcal; closed today asks (D-94) |
| 2 | #2 firstWeek from the range | S2 | BUG-176 | firstWeek from the first day with data in the stored history | `:core`: gap at today−6 with a month of history; 3 days on YEAR |
| 3 | #3 start over keeps GitHub | S3 | BUG-177 | `startOver()` unadopts the data repo | no push after start over |
| 4 | #4 recovery restores another app's file | S3 | BUG-178 | preselect prefers this app's files | two files, the other newer → ours |
| 5 | #5 tray „בטל“ after a tray edit | S3 | BUG-179 | handle the revert result | add → edit → undo |
| 6 | #6 Recently deleted Claude meal twice | S3 | BUG-180 | the fingerprint clash check on restore | one live copy |
| 7 | #7 weight chart blank, old weigh-in | S3 | BUG-181 | a readout from the last trend | weigh-in at today−10 on WEEK |
| 8 | #8 crafted CLOSE_DAY crash | S3 | BUG-182 | validate the day extra | `day=x` → no crash |
| 9 | #9 meal reminder next day | S3 | BUG-183 | the reminder times out at the day end | timeout set |
| 10 | #10 day start: consistency + Movement | S3 | BUG-184 | `clock.todays()` | the fake clock crosses the day start |
| 11 | #11 walk step 1 | S3 | BUG-185 | bring the anchor into view, insets, one card | anchor inside the viewport |
| 12 | #12 „ימים עם רישום“ | S3 | BUG-186 | today on the right, from the first logged week, one-line labels | RTL order, 200 % labels |
| 13 | #13 SC-V6 / SC-V4 tests | S3 | BUG-187 | the area-name assert; SC-V4 as a device item | SC-V6 test |
| 14 | #14 „1 ימים“ | S4 | BUG-188 | plurals | 1 / 2 / 5 |
| 15 | #15 bucket M counts today | S4 | BUG-189 | M leaves today out like N | `:core` |
| 16 | #16 Water full view stacks Water | S4 | BUG-190 | `launchSingleTop` | back stack |
| 17 | #17 rotation ends the walk | S4 | BUG-191 | `rememberSaveable` | rotation |
| 18 | #18 HC weigh-in zone | S4 | BUG-192 | the record's zone offset | an offset weigh-in |
| 19 | #19 SC-V8 tap counts partial | S4 | BUG-193 | assert the screen-map rows | — |
| 20 | #20 T666 empty action | S4 | BUG-194 | a real action | — |
| 21 | #21 „1500 מ״ל“ vs „+1,500“ | S4 | BUG-195 | grouped number | change label |
| 22 | #22 bar label after a config change | S4 | BUG-196 | keep the label across recreation | recreation |
| 23 | #23 two first-run cards stacked | S4 | BUG-197 | one first-run card at a time | after restore |
| 24 | #24 Today header three rows | S4 | BUG-198 | gear in the date row | golden |
| 25 | #25 hero min height 244 dp | S4 | BUG-199 | smaller minimum | golden |
| 26 | #26 O-2 golden „היום“ touches 117 | S4 | BUG-200 | label padding | golden |
| 27 | #27 Windows test portability | S4 | BUG-201 | the six causes, never loosening an assertion | the local Windows run is green |
| 28 | #28 "on purpose" lines | S4 | BUG-202 | every rewritten test's commit says why | process |
| 29 | Q #66 the 200 % weight readout wraps | S4 | BUG-203 | a no-break space between number and unit | golden |
