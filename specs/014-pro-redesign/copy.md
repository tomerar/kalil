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
- **Reused, not added:**
  - `close_day_all_logged` („הכול רשום“, 008);
  - the D-89 change-bar sentences (011), which replace the dropped `saved_toast`;
  - the D-94 closed-day question (011);
  - the existing Settings, fasting and Claude connection strings wherever they already say the same thing.

## Navigation and headers
| Key | he | en |
|---|---|---|
| `nav_today` / `nav_food` / `nav_progress` / `nav_more` | היום / אוכל / התקדמות / עוד | Today / Food / Progress / More |
| `fab_add` (a11y) | הוסף · לחיצה ארוכה מצלמת ל-Claude | Add · long-press snaps for Claude |
| `greet_morning` / `greet_noon` / `greet_evening` / `greet_night` | בוקר טוב / צהריים טובים / ערב טוב / לילה טוב | Good morning / Good afternoon / Good evening / Good night |
| `week_chip` | השבוע %1$d מתוך %2$d | This week %1$d of %2$d |
| `nav_claude_unread` (a11y) | עוד, יש הודעה חדשה מ-Claude | More, a new message from Claude |

## Today
| Key | he | en |
|---|---|---|
| `hero_left` | קק״ל נשארו | kcal left |
| `hero_over` | קק״ל מעבר ליעד | kcal over the target |
| `hero_eaten` | אכלת %1$s מתוך %2$s | %1$s of %2$s eaten |
| `hero_meals_left` *(plural)* | ארוחה אחת נשארה / %d ארוחות נשארו | 1 meal left / %d meals left |
| `hero_add` | + הוסף | + Add |
| `hero_reopen` | פתח מחדש | Reopen |
| `macro_amount` | %1$d/%2$d ג׳ | %1$d/%2$d g |
| `hero_a11y` | נשארו %1$s קלוריות מתוך %2$s. חלבון %3$d מתוך %4$d גרם, פחמימות %5$d מתוך %6$d, שומן %7$d מתוך %8$d. | %1$s calories left of %2$s. Protein %3$d of %4$d grams, carbs %5$d of %6$d, fat %7$d of %8$d. |
| `hero_over_a11y` | %1$s קלוריות מעבר ליעד של %2$s. | %1$s calories over the %2$s target. |
| `usual_button` | כרגיל · %s | Usual · %s |
| `tile_water_add` | +250 | +250 |
| `water_add_250_a11y` | הוסף 250 מ״ל מים | Add 250 ml of water |
| `tile_weight_action` | שקילה | Weigh in |
| `tile_weight_action_a11y` | שקילה חדשה | New weigh-in |
| `tile_move_action` | + אימון | + Workout |
| `tile_fast_start` / `tile_fast_end` | התחל / סיים | Start / End |
| `tile_water_of` | מתוך %s | of %s |
| `tile_weight_trend` | מגמה %s | Trend %s |
| `tile_fast_until` | עד %s | Until %s |
| `tile_fast_open` | חלון האכילה פתוח | Eating window open |
| `coach_tip_2` (replaces the 1.9.3 text) | הכפתור „+“ למטה מוסיף הכול. לחיצה ארוכה מצלמת ישר ל-Claude. | The „+“ button below adds anything. Long-press snaps straight for Claude. |

## Food
| Key | he | en |
|---|---|---|
| `food_day_of` | מתוך %s קק״ל | of %s kcal |
| `day_prev` / `day_next` (a11y) | היום הקודם / היום הבא | Previous day / Next day |
| `meal_now` | עכשיו | Now |
| `meal_later` | בהמשך | Later |
| `meal_more_items` *(plural)* | עוד פריט אחד / עוד %d פריטים | 1 more item / %d more items |
| `day_closed_row` | היום סגור ✓ · פתח מחדש | Day closed ✓ · Reopen |
| `pending_details` | ממתין לפרטים | Waiting for details |

## Add
| Key | he | en |
|---|---|---|
| `add_title` | מה אכלת? | What did you eat? |
| `add_usual_head` | בדרך כלל ב%s | Usually at %s |
| `add_results` | תוצאות | Results |
| `tray_count` *(plural)* | פריט אחד / %d פריטים | 1 item / %d items |
| `tray_sum` | %1$s קק״ל · %2$s | %1$s kcal · %2$s |
| `tray_done` | סיום | Done |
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
| `readout_range_week` / `_month` / `_quarter` / `_year` | השבוע / 30 יום / 3 חודשים / השנה | this week / 30 days / 3 months / this year |
| `readout_detail` | %1$s · יעד %2$s | %1$s · target %2$s |
| `readout_trend` | מגמה היום | Trend today |
| `readout_trend_change` | %1$s ק״ג %2$s | %1$s kg %2$s |
| `in_week` / `in_month` / `in_quarter` / `in_year` | בשבוע / בחודש / ב-3 חודשים / בשנה | this week / this month / in 3 months / this year |
| `readout_day` | יום %1$s · %2$s | %1$s · %2$s |
| `readout_today_partial` | היום, עד עכשיו | Today, so far |
| `readout_not_logged` | לא נרשם · הממוצע מתעלם מהיום הזה | Not logged · the average skips this day |
| `readout_fasted` | צום | Fast |
| `readout_partial_day` | יום חלקי · לא נכנס לממוצע | Partial day · not in the average |
| `readout_pending` | ממתין לפרטים · לא נכנס לממוצע | Waiting for details · not in the average |
| `readout_protein_partial` | חלק מהפריטים בלי חלבון | Some items have no protein |
| `readout_weighin` | שקילה %s · מגמה ביום הזה | Weigh-in %s · that day's trend |
| `readout_no_weighin` | לא נשקלת ביום הזה · זו המגמה | No weigh-in that day · this is the trend |
| `readout_bucket` | ממוצע ליום · %1$d מתוך %2$d ימים רשומים | Daily average · %1$d of %2$d days logged |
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
| `full_more_days` *(plural)* | ועוד יום אחד / ועוד %d ימים | 1 more day / %d more days |
| `full_more_weeks` *(plural)* | ועוד שבוע אחד / ועוד %d שבועות | 1 more week / %d more weeks |
| `full_more_months` *(plural)* | ועוד חודש אחד / ועוד %d חודשים | 1 more month / %d more months |

## Areas
| Key | he | en |
|---|---|---|
| `water_goal_sub` | יעד %s ליטר | Goal %s L |
| `water_of` | ליטר מתוך %s | L of %s |
| `water_more` | עוד | More |
| `water_more_a11y` | כמות אחרת או משקה אחר | Another amount or drink |
| `weight_sub` | מגמה, לא שקילה בודדת | The trend, not one weigh-in |
| `weight_road` | הדרך ליעד | The way to the goal |
| `weight_road_done` | עברת %d%% מהדרך | %d%% of the way |
| `weight_maintain` | שמירה על משקל | Maintaining weight |
| `weight_first` | השקילה הראשונה פותחת את הגרף | Your first weigh-in starts the chart |
| `weight_button` | שקילה | Weigh in |
| `move_left` | עוד %s ליעד | %s to the goal |
| `move_suggest` *(plural)* | הליכה של דקה אחת / הליכה של %d דקות | A 1-minute walk / A %d-minute walk |
| `move_from_watch` | מהשעון | From the watch |
| `move_connect_watch` | חבר את השעון (דקה) | Connect the watch (1 minute) |
| `fast_open` / `fast_in` | חלון האכילה פתוח / בצום | Eating window open / Fasting |
| `fast_until_close` / `fast_until_open` | עד שהוא נסגר / עד שהוא נפתח | until it closes / until it opens |
| `fast_week_line` *(plural ×2)* | %1$s, %2$s. זה בסדר. — with `fast_full_count` (צום מלא אחד / %d צומות מלאים) and `fast_short_count` (אחד קצר יותר / %d קצרים יותר) | %1$s, %2$s. That's fine. — with `fast_full_count` (1 full fast / %d full fasts) and `fast_short_count` (1 shorter / %d shorter) |
| `fast_lock` | במסך הנעילה | On the lock screen |
| `fast_settings` | הגדרות צום | Fasting settings |
| `fast_start` / `fast_end` | התחל צום עכשיו / סיים צום | Start a fast now / End the fast |

## More, close day, empty days, Claude
| Key | he | en |
|---|---|---|
| `backup_row_title` | גיבוי אחרון | Last backup |
| `backup_last` | היום ב-%s | Today at %s |
| `backup_stale_card` *(plural)* | הגיבוי האחרון לפני יומיים / לפני %d ימים | Last backup 2 days ago / %d days ago |
| `backup_never` | עוד לא היה גיבוי | No backup yet |
| `backup_now` | גבה עכשיו | Back up now |
| `close_rest` | אפשר לסגור את %s ולנוח. | You can close %s and rest. |
| `close_button` / `close_done` | לסגור את היום / היום נסגר ✓ | Close the day / Day closed ✓ |
| `close_goodnight` | לילה טוב. נתראה מחר בבוקר. | Good night. See you in the morning. |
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
| Key | he | en |
|---|---|---|
| `whats_new_194_1` | מראה חדש: צבע לכל תחום, וקליל בכל מסך. | A new look: one colour per area, and Kalil on every screen. |
| `whats_new_194_2` | גרפים שאפשר לפתוח, לגעת בכל יום ולראות את כל הנתונים. | Charts you can open, touch any day, and see every number. |
| `whats_new_194_3` | כל שמירה מקבלת רגע קטן. ביטול תמיד בפס למטה. | Every save gets a small moment. Undo is always in the bar below. |

## Dropped from v4
- „בקצב בטוח“ (a pace claim without a check).
- `saved_toast` (the D-89 change-bar sentences say it).
- `tray_save` „שמור“ → `tray_done` „סיום“.
- `claude_reading` „Claude קורא…“ in Food → `pending_details` „ממתין לפרטים“ (D-75 wording).
