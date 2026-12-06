# Copy: 014 → v1.9.4 (Hebrew first, English default)

## Rules
- **Process:** reuse existing strings where they exist (`values/strings.xml`, `values-iw/strings.xml`), and add a key only for text that is new. CopyLintTest applies.
- **Formatting:**
  - „…“ quotes in Hebrew;
  - numbers are bidi-isolated (`⁨…⁩`, the existing `Format.kt` helper);
  - no exclamation marks;
  - no judgement words: never „חריגה“, „כישלון“ or „מצוין“ about a number.
- **Ranges and signed numbers:** a range like „1.11–7.11“ is one isolated run, and a minus is written `−` (U+2212) inside the isolate.

## Navigation and headers
| Key | he | en |
|---|---|---|
| `nav_today` | היום | Today |
| `nav_food` | אוכל | Food |
| `nav_progress` | התקדמות | Progress |
| `nav_more` | עוד | More |
| `fab_add` (a11y) | הוסף אוכל | Add food |
| `greet_morning` / `greet_noon` / `greet_evening` / `greet_night` | בוקר טוב / צהריים טובים / ערב טוב / לילה טוב | Good morning / Good afternoon / Good evening / Good night |
| `week_chip` | השבוע %1$d מתוך %2$d | This week %1$d of %2$d |

## Today
| Key | he | en |
|---|---|---|
| `hero_left` | קק״ל נשארו | kcal left |
| `hero_over` | קק״ל מעבר ליעד | kcal over the target |
| `hero_eaten` | אכלת %1$s מתוך %2$s | %1$s of %2$s eaten |
| `hero_meals_left` | %d ארוחות נשארו | %d meals left |
| `macro_amount` | %1$d/%2$d ג׳ | %1$d/%2$d g |
| `hero_a11y` | נשארו %1$s קלוריות מתוך %2$s. חלבון %3$d מתוך %4$d גרם, פחמימות %5$d מתוך %6$d, שומן %7$d מתוך %8$d. | %1$s calories left of %2$s. Protein %3$d of %4$d grams, carbs %5$d of %6$d, fat %7$d of %8$d. |
| `hero_over_a11y` | %1$s קלוריות מעבר ליעד של %2$s. | %1$s calories over the %2$s target. |
| `usual_button` | כרגיל · %s | Usual · %s |
| `water_add_250_a11y` | הוסף 250 מ״ל מים | Add 250 ml of water |
| `tile_water_of` | מתוך %s | of %s |
| `tile_weight_trend` | מגמה %s | Trend %s |
| `tile_fast_until` | עד %s | Until %s |
| `tile_fast_open` | חלון האכילה פתוח | Eating window open |
| `saved_toast` (change bar) | נשמר: %s | Saved: %s |

## Food
| Key | he | en |
|---|---|---|
| `meal_now` | עכשיו | Now |
| `meal_later` | בהמשך | Later |
| `meal_more_items` | עוד %d | %d more |
| `day_closed_row` | היום סגור ✓ · פתח מחדש | Day closed ✓ · Reopen |
| `claude_reading` | Claude קורא… | Claude is reading… |

## Add
| Key | he | en |
|---|---|---|
| `add_title` | מה אכלת? | What did you eat? |
| `add_usual_head` | בדרך כלל ב%s | Usually at %s |
| `add_results` | תוצאות | Results |
| `tray_count` | %d פריטים במגש | %d items in the tray |
| `tray_one` | פריט אחד במגש | 1 item in the tray |
| `tray_sum` | %1$s קק״ל · %2$s | %1$s kcal · %2$s |
| `tray_save` | שמור | Save |
| `add_row_a11y` | הוסף %s | Add %s |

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
| `readout_weighin` | שקילה %s · מגמה ביום הזה | Weigh-in %s · that day's trend |
| `readout_no_weighin` | לא נשקלת ביום הזה · זו המגמה | No weigh-in that day · this is the trend |
| `readout_bucket` | ממוצע ליום · %1$d מתוך %2$d ימים רשומים | Daily average · %1$d of %2$d days logged |
| `readout_first_week` | אחרי שבוע אראה ממוצע | After a week I'll show an average |
| `axis_goal` | יעד | Target |
| `chart_full_open` (a11y) | פתח את הגרף במסך מלא | Open the chart full screen |
| `chart_a11y` | %1$s, %2$s. %3$s %4$s. יעד %5$s. הנתונים המלאים במסך המלא. | %1$s, %2$s. %3$s %4$s. Target %5$s. All the numbers are in the full view. |
| `full_avg` / `full_min` / `full_max` | ממוצע ליום / הכי נמוך / הכי גבוה | Daily average / Lowest / Highest |
| `full_ok_cal` / `full_ok_steps` / `full_ok_protein` | ימים בטווח היעד / ימים מעל היעד / ימים ביעד | Days near the target / Days over the goal / Days at the goal |
| `full_ok_value` | %1$d מתוך %2$d | %1$d of %2$d |
| `full_trend_now` / `full_change` / `full_weighins` / `full_lowest` | מגמה עכשיו / שינוי בתקופה / שקילות / השקילה הנמוכה | Trend now / Change in period / Weigh-ins / Lowest weigh-in |
| `full_split` | חלוקה ממוצעת | Average split |
| `full_split_of` | מתוך הקלוריות | of calories |
| `full_how_target` | איך נקבע היעד | How the target is set |
| `full_table` | כל הנתונים | All the data |
| `full_col_day` / `full_col_period` / `full_col_logged` | יום / תקופה / ימים רשומים | Day / Period / Days logged |
| `full_more_rows` | ועוד %d ימים | %d more days |

## Areas
| Key | he | en |
|---|---|---|
| `water_goal_sub` | יעד %s ליטר | Goal %s L |
| `water_of` | ליטר מתוך %s | L of %s |
| `weight_road` | הדרך ליעד | The way to the goal |
| `weight_road_done` | עברת %d%% מהדרך, בקצב בטוח | %d%% of the way, at a safe pace |
| `weight_off_trend` | מחוץ למגמה | Outside the trend |
| `weight_first` | השקילה הראשונה פותחת את הגרף | Your first weigh-in starts the chart |
| `weight_button` | שקילה | Weigh-in |
| `move_left` | עוד %s ליעד | %s to the goal |
| `move_suggest` | הליכה של %d דקות תסגור את זה | A %d-minute walk closes it |
| `move_from_watch` | מהשעון | From the watch |
| `fast_open` / `fast_in` | חלון האכילה פתוח / בצום | Eating window open / Fasting |
| `fast_until_close` / `fast_until_open` | עד שהוא נסגר / עד שהוא נפתח | until it closes / until it opens |
| `fast_week_line` | %1$d צומות מלאים, %2$d קצרים יותר. זה בסדר. | %1$d full fasts, %2$d shorter. That's fine. |
| `fast_lock` | במסך הנעילה | On the lock screen |
| `fast_start` / `fast_end` | התחל צום עכשיו / סיים צום | Start a fast now / End the fast |

## More, close day, empty days, Claude
| Key | he | en |
|---|---|---|
| `backup_last` | גובה היום ב-%s | Backed up today at %s |
| `backup_stale_card` | הגיבוי האחרון לפני %d ימים | Last backup %d days ago |
| `backup_now` | גבה עכשיו | Back up now |
| `close_all_done` | הכול רשום | All logged |
| `close_rest` | אפשר לסגור את %s ולנוח. | You can close %s and rest. |
| `close_button` / `close_done` / `close_not_yet` | לסגור את היום / היום נסגר ✓ / עוד לא | Close the day / Day closed ✓ / Not yet |
| `close_goodnight` | לילה טוב. נתראה מחר בבוקר. | Good night. See you in the morning. |
| `empty_morning` | יום חדש, דף נקי | A new day, a clean page |
| `empty_morning_sub` | מה אכלת בבוקר? אפשר לצלם, לחפש, או לחזור על אתמול. | What did you have this morning? Snap, search, or repeat yesterday. |
| `empty_noon` | מה אכלת היום? | What did you eat today? |
| `empty_evening` | עוד לא רשמת היום. אפשר בקירוב | Nothing logged yet today. Rough is fine |
| `empty_snap` / `empty_like_yesterday` | צלם ארוחה / כמו אתמול בבוקר | Snap a meal / Like yesterday morning |
| `claude_filter_all` / `_summaries` / `_fixes` / `_insights` | הכל / סיכומים / תיקונים / תובנות | All / Summaries / Fixes / Insights |
| `claude_writing` (a11y) | Claude כותב | Claude is writing |
| `claude_update` / `claude_keep` | עדכן / השאר | Update / Keep |
