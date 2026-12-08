# Copy: 014 → v1.9.4 (Hebrew first, English default)

## Rules
- **Process:** reuse existing strings where they exist (`values/strings.xml`, `values-iw/strings.xml`), and add a key only for text that is new. CopyLintTest applies.
- **Formatting:**
  - „…“ quotes in Hebrew;
  - numbers are bidi-isolated (`⁨…⁩`, the existing `Format.kt` helper);
  - no exclamation marks;
  - no judgement words: never „חריגה“, „כישלון“ or „מצוין“ about a number.
- **Ranges and signed numbers:** a range like „1.11–7.11“ is one isolated run, and a minus is written `−` (U+2212) inside the isolate.
- **Plurals:** every string with a count is a `<plurals>` resource (one / two / many in Hebrew; one / other in English). They are marked *(plural)* below.
- **Spelling:** the app writes „הכל“ (10 strings against 6 „הכול“ in 1.9.3); new strings use „הכל“ too, and the 6 old „הכול“ are aligned in T682 (copy only).
- **Reused, not added (real 1.9.3 keys, checked 2026-12-07):**
  - `close_day_all_logged` („הכל רשום“, 008);
  - `greeting_morning` / `greeting_afternoon` / `greeting_evening` / `greeting_night` (Today's greeting, `Greeting.forHour`, unchanged);
  - `consistency_this_week` („השבוע: %1$d מתוך %2$d“) and `consistency_this_week_cd` for the week chip;
  - `nav_today` / `nav_food` / `nav_progress` / `nav_more`, `nav_more_unread_cd` (the Claude dot);
  - `capture_*` (the „+“ sheet entries) and `capture_sheet_title`;
  - `day_prev` / `day_next`;
  - `badge_pending` („ממתין לפרטים“) for a pending meal;
  - `tray_done` („סיום“), `tray_scan_more` („סרוק עוד“);
  - `backup_now`, `backup_banner`, `progress_more`;
  - `coach_1…3` (the „מה זז“ tips) and `coach_ring` / `coach_next` (CoachMarks 0–1);
  - the D-89 change-bar sentences (011), which replace the dropped `saved_toast`;
  - the D-94 closed-day question (011);
  - the existing Settings, fasting and Claude connection strings wherever they already say the same thing.

## Navigation and headers
| Key | he | en |
|---|---|---|
| `nav_*`, `nav_more_unread_cd`, `greeting_*`, `consistency_this_week` | reused (above) | reused |
| `fab_add_cd` (a11y, new) | הוסף · לחיצה ארוכה מצלמת ב-Claude | Add · long-press snaps in Claude |
| `header_menu_cd` (a11y, new: Today's ⋮) | עוד אפשרויות | More options |

## Today
| Key | he | en |
|---|---|---|
| `hero_left` | קק״ל נשארו | kcal left |
| `hero_over` | קק״ל מעבר ליעד | kcal over the target |
| `hero_eaten` | אכלת %1$s מתוך %2$s | %1$s of %2$s eaten |
| `hero_meals_left` *(plural; dropped at build — A-35, question #23)* | ארוחה אחת נשארה / %d ארוחות נשארו | 1 meal left / %d meals left |
| `hero_add` *(as built: the existing `area_quick_add`, cd `area_quick_add_cd` „Add food“, SC-H3)* | + הוסף | + Add |
| `hero_reopen` *(as built: the existing `day_locked_pill`, T612a F-D94)* | היום סגור ✓ · פתח מחדש | Day closed ✓ · Reopen |
| `macro_amount` | %1$d/%2$d ג׳ | %1$d/%2$d g |
| `hero_a11y` *(as built, T666, A-3)* | one TalkBack node reads two sentences in order: the calorie ring's existing `today_ring_cd` (and its `_past` / `_planned` forms, FT2-09) — „נשארו 820 קילוקלוריות מתוך 1,950“ — then `hero_protein_a11y` „חלבון %1$d מתוך %2$d גרם“. **Without a protein target** (the second form, A-3) the protein sentence is left out. No carbs or fat. | the same: `today_ring_cd` („820 kilocalories left of 1,950“), then `hero_protein_a11y` „Protein %1$d of %2$d grams“; without a protein target only the first |
| `hero_over_a11y` *(as built)* | the existing `today_ring_cd_over` („%1$s קילוקלוריות מעל היעד של %2$s“) | the existing `today_ring_cd_over` („%1$s kilocalories over the target of %2$s“) |
| `hero_eaten_only` (new, A-2: Sick / Break) | אכלת %s | %s eaten |
| `hero_rings_explain` (new, A-4: the hero's 48 dp control; click label stays `rings_legend_open`) | מה הטבעות אומרות | What the rings say |
| `rings_legend_title` (reworded, A-4) | הטבעות של היום | Today’s rings |
| `rings_legend_calories` (new; replaces `rings_legend_log`) | הטבעת הגדולה: מה שאכלת מתוך היעד של היום, %d%% | The big ring: food eaten of today’s target, %d%% |
| `rings_legend_over` (new) | אחרי היעד היא ממשיכה בסיבוב שני, בהיר יותר, באותו צבע. | Past the target it goes on in a second, lighter lap of the same colour. |
| `rings_legend_protein` (new; replaces `rings_legend_water` / `_move`) | הטבעת הקטנה: חלבון מתוך היעד שלך, %d%% | The small ring: protein of your target, %d%% |
| `usual_button` | כרגיל · %s | Usual · %s |
| `tile_water_again` | +%s | +%s |
| `tile_water_again_a11y` | שוב %1$s, %2$s מ״ל | %1$s again, %2$s ml |
| `tile_weight_action` | שקילה | Weigh in |
| `tile_weight_action_a11y` | שקילה חדשה | New weigh-in |
| `tile_move_action` | + אימון | + Workout |
| `tile_fast_start` / `tile_fast_end` | התחל / סיים | Start / End |
| `tile_water_of` | מתוך %s | of %s |
| `tile_weight_trend` | מגמה %s | Trend %s |
| `tile_fast_until` | עד %s | Until %s |
| `tile_fast_open` | חלון האכילה פתוח | Eating window open |
| `coach_fab` (new key for CoachMark 2; `coach_1…3` stay) | הכפתור „+“ למטה מוסיף הכל. לחיצה ארוכה מצלמת ישר ב-Claude. | The „+“ button below adds anything. Long-press snaps straight in Claude. |

## Food
| Key | he | en |
|---|---|---|
| `food_day_of` | מתוך %s קק״ל | of %s kcal |
| `meal_now` | עכשיו | Now |
| `meal_later` | בהמשך | Later |
| `meal_more_items` *(plural; dropped at build — no fold, question #23)* | עוד אחד / עוד %d | 1 more / %d more |
| `day_closed_row` | היום סגור ✓ · פתח מחדש | Day closed ✓ · Reopen |

## Add
| Key | he | en |
|---|---|---|
| `add_title` | מה אכלת? | What did you eat? |
| `add_way_snap` / `add_way_claude` | צלם / Claude | Snap / Claude |
| `add_usual_head` | בדרך כלל ב%s | Usually at %s |
| `add_results` | תוצאות | Results |
| `tray_count` *(plural)* | פריט אחד / %d פריטים | 1 item / %d items |
| `tray_sum` | %1$s קק״ל · %2$s | %1$s kcal · %2$s |
| `add_row_a11y` | הוסף %s | Add %s |
| `add_row_added_a11y` | נוסף | Added |

## Progress
| Key | he | en |
|---|---|---|
| `progress_title` | התקדמות | Progress |
| `progress_sub_range` | %s | %s |
| `consistency_title` | ימים עם רישום | Days with a log |
| `protein_avg` | חלבון בממוצע | Average protein |
| `insight_title` | תובנה | Insight |
| `all_weighins` | כל השקילות | All weigh-ins |
| `past_fasts` | צומות קודמים | Past fasts |
| `to_workouts` | אימונים | Workouts |

## Charts
| Key | he | en |
|---|---|---|
| `range_week` / `range_month` / `range_quarter` / `range_year` | שבוע / חודש / 3 חודשים / שנה | Week / Month / 3 months / Year |
| `topic_calories` / `topic_weight` / `topic_steps` / `topic_protein` | קלוריות / משקל / צעדים / חלבון | Calories / Weight / Steps / Protein |
| `readout_avg` | ממוצע יומי · %s | Daily average · %s |
| `readout_range_week` / `_month` / `_quarter` / `_year` | 7 הימים האחרונים / 30 הימים האחרונים / 13 השבועות האחרונים / 12 החודשים האחרונים | the last 7 days / the last 30 days / the last 13 weeks / the last 12 months |
| `readout_detail` | %1$s · יעד %2$s | %1$s · target %2$s |
| `readout_trend` | מגמה היום | Trend today |
| `readout_trend_change` | %1$s ק״ג %2$s | %1$s kg %2$s |
| `readout_last_weighin` | שקילה אחרונה %s | Last weigh-in %s |
| `readout_trend_last` (BUG-181: no trend in the range) | מגמה אחרונה | Last trend |
| `readout_trend_ago` *(plural)* | לפני יום אחד / לפני יומיים / לפני %d ימים | %d day ago / %d days ago |
| `in_week` / `in_month` / `in_quarter` / `in_year` | ב-7 ימים / ב-30 יום / ב-13 שבועות / ב-12 חודשים | in 7 days / in 30 days / in 13 weeks / in 12 months |
| `readout_day` | יום %1$s · %2$s | %1$s · %2$s |
| `readout_today_partial` | היום, עד עכשיו | Today, so far |
| `readout_not_logged` | לא נרשם · הממוצע מתעלם מהיום הזה | Not logged · the average skips this day |
| `readout_fasted` | צום | Fast |
| `readout_partial_day` | יום חלקי · לא נכנס לממוצע | Partial day · not in the average |
| `readout_pending` | ממתין לפרטים · לא נכנס לממוצע | Needs details · not in the average |
| `readout_protein_partial` | חלק מהפריטים בלי חלבון | Some items have no protein |
| `readout_weighin` | שקילה %s · מגמה ביום הזה | Weigh-in %s · that day's trend |
| `readout_no_weighin` | לא נשקלת ביום הזה · זו המגמה | No weigh-in that day · this is the trend |
| `readout_bucket` *(plural on M — BUG-188)* | ממוצע ליום · %1$d מתוך יום אחד רשום / … מתוך יומיים רשומים / … מתוך %2$d ימים רשומים | Daily average · %1$d of %2$d day logged / … days logged |
| `readout_first_week` | אחרי שבוע אראה ממוצע | After a week I'll show an average |
| `axis_goal` | יעד | Target |
| `chart_full_open` (a11y) | פתח את הגרף במסך מלא | Open the chart full screen |
| `chart_a11y` | %1$s, %2$s. %3$s %4$s. יעד %5$s. הנתונים המלאים במסך המלא. | %1$s, %2$s. %3$s %4$s. Target %5$s. All the numbers are in the full view. |
| `full_avg` / `full_min` / `full_max` | ממוצע ליום / הכי נמוך / הכי גבוה | Daily average / Lowest / Highest |
| `full_ok_cal` / `full_ok_steps` / `full_ok_protein` | ימים קרובים ליעד / ימים שהגיעו ליעד / ימים ביעד החלבון | Days near the target / Days at the goal / Days at the protein goal |
| `full_ok_value` | %1$d מתוך %2$d | %1$d of %2$d |
| `full_trend_now` / `full_change` / `full_weighins` / `full_lowest` | מגמה עכשיו / שינוי בתקופה / שקילות / השקילה הנמוכה | Trend now / Change in period / Weigh-ins / Lowest weigh-in |
| `full_split` | חלוקה ממוצעת | Average split |
| `full_split_of` | מתוך הקלוריות | of calories |
| `full_how_target` | איך נקבע היעד | How the target is set |
| `full_table` | כל הנתונים | All the data |
| `full_col_day` / `full_col_period` / `full_col_logged` | יום / תקופה / ימים רשומים | Day / Period / Days logged |
| `full_more_days` *(plural)* | ועוד יום אחד / ועוד יומיים / ועוד %d ימים | 1 more day / %d more days |
| `full_more_weeks` *(plural)* | ועוד שבוע אחד / ועוד שבועיים / ועוד %d שבועות | 1 more week / %d more weeks |
| `full_more_months` *(plural)* | ועוד חודש אחד / ועוד חודשיים / ועוד %d חודשים | 1 more month / %d more months |

## Areas
| Key | he | en |
|---|---|---|
| `water_goal_sub` | יעד %s ליטר | Goal %s L |
| `water_of` | ליטר מתוך %s | L of %s |
| `water_more` | עוד | More |
| `water_edit_cups` | ערוך כוסות | Edit cups |
| `water_more_a11y` | כמות אחרת או משקה אחר | Another amount or drink |
| `weight_sub` | מגמה, לא שקילה בודדת | The trend, not one weigh-in |
| `weight_road` | הדרך ליעד | The way to the goal |
| `weight_road_done` | עברת %d%% מהדרך | %d%% of the way |
| `weight_maintain` | שמירה על משקל | Maintaining weight |
| `weight_first` | השקילה הראשונה פותחת את הגרף | Your first weigh-in starts the chart |
| `weight_button` | שקילה | Weigh in |
| `move_left` | עוד %s ליעד | %s to the goal |
| `move_suggest` *(plural)* | הליכה של דקה אחת / הליכה של שתי דקות / הליכה של %d דקות | Walk for 1 minute / Walk for %d minutes |
| `move_from_watch` | מהשעון | From the watch |
| `move_connect_watch` | חבר את השעון (דקה) | Connect the watch (1 minute) |
| `fast_open` / `fast_in` | חלון האכילה פתוח / בצום | Eating window open / Fasting |
| `fast_until_close` / `fast_until_open` | עד שהוא נסגר / עד שהוא נפתח | until it closes / until it opens |
| `fast_week_line` *(plural ×2)* | %1$s, %2$s. זה בסדר. — with `fast_full_count` (צום מלא אחד / שני צומות מלאים / %d צומות מלאים) and `fast_short_count` (אחד קצר יותר / שניים קצרים יותר / %d קצרים יותר) | %1$s, %2$s. That's fine. — with `fast_full_count` (1 full fast / %d full fasts) and `fast_short_count` (1 shorter / %d shorter) |
| `fast_lock` | במסך הנעילה | On the lock screen |
| `fast_settings` | הגדרות צום (→ Settings › היום שלי) | Fasting settings (→ Settings › My day) |
| `fast_start` / `fast_end` | התחל צום עכשיו / סיים צום | Start a fast now / End the fast |

## More, close day, empty days, Claude
| Key | he | en |
|---|---|---|
| `backup_row_title` | גיבוי אחרון | Last backup |
| `backup_last` | היום ב-%s | Today at %s |
| `backup_row_age` *(plural; shown when `backupBroken`)* | הגיבוי האחרון לפני יום / לפני יומיים / לפני %d ימים | Last backup 1 day ago / %d days ago |
| `backup_row_never` | עוד לא היה גיבוי | No backup yet |
| `backup_now` | reused | reused |
| `close_button` / `close_done` | לסגור את היום / היום נסגר ✓ | Close the day / Day closed ✓ |
| `empty_morning` | יום חדש, דף נקי | A new day, a clean page |
| `empty_morning_sub` | מה אכלת בבוקר? אפשר לצלם, לחפש, או לחזור על אתמול. | What did you have this morning? Snap, search, or repeat yesterday. |
| `empty_noon` | מה אכלת היום? | What did you eat today? |
| `empty_noon_sub` | צילום אחד מספיק. את השאר נשלים אחר כך. | One photo is enough. The rest can wait. |
| `empty_evening` | עוד לא רשמת היום. אפשר בקירוב | Nothing logged yet today. Rough is fine |
| `empty_evening_sub` | הערכה גסה עדיפה על יום ריק. | A rough guess beats an empty day. |
| `empty_rough` | הערכה גסה | Rough guess |
| `empty_snap` / `empty_like_yesterday` | צלם ארוחה / כמו אתמול בבוקר | Snap a meal / Like yesterday morning |
| `claude_filter_all` / `_summaries` / `_fixes` / `_insights` | הכל / סיכומים / תיקונים / תובנות | All / Summaries / Fixes / Insights |
| `claude_connected` | מחובר · עודכן ב-%s | Connected · updated at %s |
| `claude_connect` | חבר את Claude (2 דקות) | Connect Claude (2 minutes) |
| `claude_writing` (a11y) | Claude כותב | Claude is writing |
| `claude_update` / `claude_keep` | עדכן / השאר | Update / Keep |

## What's new (T686, ≤ 3 lines)
`whats_new_version` → `1.9.4`; the three lines replace the items of the `whats_new_items` string-array (he and en). `whats_new_items_med` stays empty.

| Item | he | en |
|---|---|---|
| 1 | מראה חדש: צבע לכל תחום, וקליל בכל מסך. | A new look: one colour per area, and Kalil on every screen. |
| 2 | גרפים שאפשר לפתוח, לגעת בכל יום ולראות את כל הנתונים. | Charts you can open, touch any day, and see every number. |
| 3 | כל שמירה מקבלת רגע קטן. ביטול תמיד בפס למטה. | Every save gets a small moment. Undo is always in the bar below. |
| `whats_new_walk` (button, new) | להראות לך איפה הכל? | Show you where everything is? |

## The „הראה לי“ walk (FR-V51, T692)
| Key | he | en |
|---|---|---|
| `walk_step_add` | כאן מוסיפים אוכל להיום | This is where you add today's food |
| `walk_step_food` | כאן עורכים, מוחקים ומזיזים | Edit, delete and move things here |
| `walk_step_undo` | כל שינוי אפשר לבטל מכאן | Every change can be undone from here |
| `walk_demo_bar` | לדוגמה: נוסף יוגורט · בטל | For example: Yogurt added · Undo |
| `walk_next` / `walk_done` | הבא / סיום | Next / Done |
| `walk_step_cd` (a11y) | שלב %1$d מתוך 3: %2$s | Step %1$d of 3: %2$s |

## Reused or dropped at build (T688, drift D14-02)
Keys above that are not in `res/values*/strings.xml`. **Reused** = the text shows under an existing key; **dropped** = the
place was not built (an Amendment or a logged answer). Nothing here is shown with new text.

| copy.md key | As built |
|---|---|
| `day_closed_row` | reused `day_locked_pill` |
| `water_edit_cups` | reused `drinks_edit_cups` |
| `past_fasts` | reused `progress_past_fasts` |
| `to_workouts` | reused `progress_tab_workouts` |
| `claude_filter_*` | reused `feed_filter_*` (`all`, `corrections` = „תיקונים“, `summaries`, `insights`) |
| `tile_weight_action`, `weight_button` | reused `area_quick_weigh` |
| `tile_move_action` | reused `area_quick_workout` |
| `tile_water_again` | reused the 1.9.3 `waterPill` text (J16) |
| `tray_count`, `tray_sum` | one line `tray_line` (with „שני פריטים“, question #31) |
| `fast_start` | reused `fast_start_now` |
| `fast_open`, `fast_in` | reused `fast_kitchen_open` and the 1.9.3 fasting keys |
| `close_button` | reused `close_day_close` (008) |
| `move_connect_watch` | the 1.9.3 watch link's words (question #43) |
| `hero_meals_left`, `meal_more_items` | dropped (A-35, question #23) |
| `add_usual_head`, `add_results`, `add_row_a11y` | not built — Add's list keeps its 1.9.3 words (T674 restyle, no logic change) |
| `progress_title`, `progress_sub_range` | not built — Progress's header keeps its existing words |
| `protein_avg` | dropped (question #34) |
| `insight_title` | not built |
| `weight_first` | not built |
| `full_col_day`, `full_col_period`, `full_col_logged` | dropped (the table has no header row; each row reads its own date) |
| `tile_weight_trend`, `tile_weight_action_a11y` | not built — the tile's own sentence speaks; the action is `area_quick_weigh` |
| `walk_step_*`, `walk_next`, `walk_done`, `walk_step_cd` | dropped — A-11 binds `coach_1…3`, `coach_next_tip`, `coach_done`, `coach_step` |

## Dropped from v4
- „בקצב בטוח“ (a pace claim without a check).
- `saved_toast` (the D-89 change-bar sentences say it).
- `tray_save` „שמור“ → `tray_done` „סיום“.
- `claude_reading` „Claude קורא…“ in Food → the existing `badge_pending` „ממתין לפרטים“ (D-75 wording).
- `close_rest` and `close_goodnight` (v4 close-day prose; the 008 sheet keeps its own strings).
- `greet_*`, `week_chip`, `nav_claude_unread`, `pending_details`, `water_add_250_a11y` and `coach_tip_2`: the first copy invented keys that 1.9.3 already has under other names (above).
