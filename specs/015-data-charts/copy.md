# Copy: 015 → v1.9.6 (Hebrew first, English default)

## Rules
The 014 copy rules apply:
- „…“ quotes;
- numbers are bidi-isolated (`⁨…⁩`, `Format.kt`);
- a minus is U+2212 inside the isolate;
- no exclamation marks;
- no judgement words;
- every count is a `<plurals>`;
- „הכל“.

015 adds three P18 rules:
- **An estimate says so:** „בערך“, „משוער/ת“, „בקצב הזה“.
- **A missing number says what's needed,** in his terms (weigh-ins, days, weeks).
- **No red, no "good/bad" about a pace, a gap or a comparison.** A higher or lower number is just signed.

Hebrew addresses the user in the masculine, as the existing strings do („נשקלת“, „אתה“).

**Reused, not added:**
- `unit_kcal`, `unit_kg`, `unit_g`, `unit_ml`;
- `readout_*`, `full_*`, `axis_goal`;
- `chart_full_open`, `day_prev`, `day_next`;
- `progress_trend`, `progress_change_7`, `progress_change_30`;
- `weight_road`;
- `calc_title` and `CalcLink` (`ui/components/CalcLink.kt`, routed by `onHowCalculated`) for the „איך קליל מחשב“ link (A-16).

## New keys
| Key | English | Hebrew | Where |
|---|---|---|---|
| `unit_steps` | steps | צעדים | axis unit (FR-D03) |
| `unit_times` | times | פעמים | MICRO axis unit |
| `topic_micro` | Short exercises | תרגילים קצרים | MICRO chart title / readout |
| `chart_band` | Target range ±10% | טווח היעד ±10% | calories readout detail (FR-D04) |
| `chart_all` | All | הכל | the „הכל“ chip when zoomed (FR-D10) |
| `chart_zoom_cd` | Zoomed in | בתצוגה מוגדלת | `stateDescription` while zoomed; the reset is the custom action `chart_all` (A-8) |
| `chart_open_table` | Open the table | פתח את הטבלה | TalkBack custom action (FR-D14) |
| `chart_a11y_full` | %1$s, %2$s. Average %3$s, lowest %4$s, highest %5$s, latest %6$s. Target %7$s. | %1$s, %2$s. ממוצע %3$s, הכי נמוך %4$s, הכי גבוה %5$s, אחרון %6$s. יעד %7$s. | chart summary (bars) |
| `chart_a11y_weight` | Weight, %1$s. Trend %2$s, change %3$s. %4$s %5$s | משקל, %1$s. מגמה %2$s, שינוי %3$s. %4$s %5$s | chart summary (weight); %4$s = pace sentence or empty, %5$s = date sentence |
| `pace_title` | Pace | קצב | tile label (FR-D21, D25) |
| `pace_value` | %1$s kg a week | %1$s ק״ג בשבוע | tile value (signed) |
| `pace_pct` | %1$s of your weight | %1$s מהמשקל | tile detail; %1$s = „0.5%“, the percent sign inside the number's bidi isolate (DS-1; `pace_fast` and `how_pace_capped` pass „1%“ the same way) |
| `pace_a11y` | Pace %1$s kg a week. | קצב %1$s ק״ג בשבוע. | inside `chart_a11y_weight` |
| `pace_needs_weighins` *(plural)* | %d more weigh-ins / one more weigh-in | עוד שקילה אחת / עוד שתי שקילות / עוד %d שקילות | tile detail when no pace |
| `pace_needs_days` *(plural)* | %d more days / one more day | עוד יום אחד / עוד יומיים / עוד %d ימים | tile detail when no pace |
| `goal_date_title` | Estimated date | תאריך משוער | tile label (FR-D25) |
| `goal_date_line` | At this pace you'll reach %1$s around %2$s | בקצב הזה תגיע ל-%1$s בערך ב-%2$s | line under the weight chart / road (FR-D22) |
| `goal_date_far` | At this pace it will take more than two years | בקצב הזה זה ייקח יותר משנתיים | `Far` |
| `goal_date_not_down` | The trend isn't going down right now, so there's no estimated date yet | המגמה לא יורדת כרגע, אז עוד אין תאריך משוער | `NotDown` |
| `goal_date_needs_weighins` *(plural)* | An estimated date will appear after %d more weigh-ins | תאריך משוער יופיע אחרי עוד שקילה אחת / אחרי עוד שתי שקילות / אחרי עוד %d שקילות | `NotEnough` (weigh-ins) |
| `goal_date_needs_days` *(plural)* | An estimated date will appear after %d more days of weigh-ins | תאריך משוער יופיע אחרי עוד יום אחד של שקילות / אחרי עוד יומיים של שקילות / אחרי עוד %d ימים של שקילות | `NotEnough` (days) |
| `goal_date_reached` | You're at your goal | הגעת ליעד | `Reached` |
| `goal_date_none_short` | Not yet | עוד אין | date tile detail for `NotDown` / `NotEnough` (A-51) |
| `pace_fast` | You're losing more than 1% a week. Eating a little more is fine, and it helps keep the result. | אתה יורד יותר מ-1% בשבוע. מותר לאכול קצת יותר, וזה עוזר לשמור על התוצאה. | FR-D23 |
| `how_calculated` | How I calculated | איך חישבתי | link under the date and on the energy tile |
| `how_pace_1` | Your trend went from %1$s to %2$s kg in the last 21 days: %3$s kg a week. | המגמה שלך עברה מ-%1$s ל-%2$s ק״ג ב-21 הימים האחרונים: %3$s ק״ג בשבוע. | sheet (FR-D24) |
| `how_pace_2` | %1$s kg are left to your goal of %2$s. %1$s ÷ %3$s ≈ %4$s weeks. | עד היעד %2$s נשארו %1$s ק״ג. %1$s ÷ %3$s ≈ %4$s שבועות. | sheet |
| `how_pace_capped` | For the date I used a pace of 1% a week, the most Kalil plans for. | לחישוב התאריך השתמשתי בקצב של 1% בשבוע, הקצב המרבי שקליל מתכנן. | sheet, when capped |
| `how_pace_note` | It's an estimate. It updates with every weigh-in and is rounded to a week. | זו הערכה. היא מתעדכנת עם כל שקילה, ומעוגלת לשבוע. | sheet |
| `calc_h_pace` | Pace and estimated date | קצב ותאריך משוער | method page section (T711, questions #10) |
| `calc_pace` | The pace is the slope of the trend over the last 21 days, from 6 weigh-ins at least 14 days apart. The estimated date divides what is left to your goal by that pace, never faster than one percent of your weight a week, and moves to the next Sunday. | הקצב הוא שיפוע המגמה ב-21 הימים האחרונים, מ-6 שקילות שביניהן לפחות 14 ימים. התאריך המשוער מחלק את מה שנשאר עד היעד בקצב הזה, אף פעם לא מהר יותר מאחוז אחד מהמשקל בשבוע, ועובר ליום ראשון הבא. | section body (plain string: no „%“) |
| `calc_why_pace` | A straight line through three weeks of the trend is steady enough to plan by, and the limit keeps the date from rewarding a crash pace. | קו ישר דרך שלושה שבועות של מגמה יציב מספיק כדי לתכנן לפיו, והתקרה דואגת שהתאריך לא יתגמל ירידה מהירה מדי. | „למה?“ |
| `calc_src_pace` | Kalil's own method: an estimate, not a promise | השיטה של קליל: הערכה, לא הבטחה | source line |
| `compare_week` | vs. the 7 days before | לעומת 7 הימים שלפני | tile label (FR-D30) |
| `compare_month` | vs. the 30 days before | לעומת 30 הימים שלפני | |
| `compare_quarter` | vs. the 13 weeks before | לעומת 13 השבועות שלפני | |
| `compare_year` | vs. the 12 months before | לעומת 12 החודשים שלפני | |
| `compare_value` | %1$s %2$s a day | %1$s %2$s ליום | tile value, signed; %2$s = unit (empty for steps → „‎+800 ליום“) |
| `compare_before` | Before: %1$s | לפני: %1$s | tile detail |
| `compare_not_enough` | Not enough days before | אין מספיק ימים לפני | tile detail with „—“ |
| `energy_line` | Estimated burn %1$s | הוצאה משוערת %1$s | end label of the dashed line (FR-D31) |
| `energy_title` | Estimated balance | מאזן משוער | tile label (FR-D32) |
| `energy_value` | %1$s a day | %1$s ליום | tile value; %1$s = intake − burn, always signed and bidi-isolated: „‎−570‎ ליום“, „‎+120‎ ליום“ (A-5, A-27: no „~“) |
| `energy_detail` | Ate %1$s · burn %2$s | אכלת %1$s · הוצאה %2$s | tile detail |
| `energy_needs` | After 4 weeks of logging and weigh-ins | אחרי 4 שבועות של רישום ושקילות | tile detail before the first learned week |
| `energy_no_days` | No logged days in this range | אין ימים עם רישום בטווח | tile detail: learned weeks, but no day of the range has both (A-53) |
| `legend_burn` | Estimated burn | הוצאה משוערת | full-view legend, when the burn line shows (A-28, A-62) |
| `how_energy_1` | Kalil learns your burn from what you ate and how your weight trend moved, every week, over 21 days. | קליל לומד את ההוצאה שלך ממה שאכלת ומאיך שהמגמה של המשקל זזה, כל שבוע, על פני 21 יום. | sheet |
| `how_energy_week` | Week of %1$s: %2$s a day | שבוע %1$s: %2$s ליום | sheet rows (last 3 learned weeks) |
| `how_energy_note` | It's a backward-looking estimate. Kalil doesn't use calories from a watch. | זו הערכה שמסתכלת אחורה. קליל לא משתמש בקלוריות מהשעון. | sheet |
| `pair_title` | Calories and weight together | קלוריות ומשקל יחד | section title (FR-D33) |
| `pair_readout_range` | Average %1$s kcal · trend change %2$s kg | ממוצע %1$s קק״ל · שינוי במגמה %2$s ק״ג | readout, nothing selected |
| `pair_readout_day` | %1$s · %2$s kcal · trend %3$s kg | %1$s · %2$s קק״ל · מגמה %3$s ק״ג | readout, a day selected; „—“ for a missing value |
| `chart_a11y_nogoal` | %1$s, %2$s. Average %3$s, lowest %4$s, highest %5$s, latest %6$s. | %1$s, %2$s. ממוצע %3$s, הכי נמוך %4$s, הכי גבוה %5$s, אחרון %6$s. | MICRO summary (A-13) |
| `pair_a11y` | Calories and weight, %1$s. Average %2$s kcal, weight trend changed %3$s kg. | קלוריות ומשקל, %1$s. ממוצע %2$s קק״ל, המגמה של המשקל השתנתה ב-%3$s ק״ג. | pair summary |

## Retired (only if unused after T715; grep first)
`chart_goal`, `progress_days_7`, `progress_days_30`, `progress_steps_*`, `progress_micro_days_*`: the old `MovementCharts.kt`.

## Examples as they render (he)
- **Weight topic, under the chart:** „בקצב הזה תגיע ל-‎78‎ ק״ג בערך ב-‎14 במרץ‎ · איך חישבתי“.
- **Pace tile:** „קצב / ‎−0.5‎ ק״ג בשבוע / ‎0.6%‎ מהמשקל“.
- **Calories full view, compare tile:** „לעומת 30 הימים שלפני / ‎−50‎ קק״ל ליום / לפני: 1,830“.
- **Energy tile:** „מאזן משוער / ‎−570‎ ליום / אכלת 1,780 · הוצאה 2,350“ (A-27).
- **Hebrew plurals** fill one / two / many / other (Android `values-iw`).
