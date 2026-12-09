# How Kalil calculates — method and sources

**Status:** written by the architect, 2026-12-05, for 013 / v1.9.3.
- **Not yet reviewed by a licensed clinical dietitian.** Until the Review section below is signed, the app may say only „מבוסס על הנחיות מקצועיות“ (based on professional guidelines), never „מאושר ע״י דיאטנים“ (R74).
- **Single source:** this file is the source for the in-app page „איך קליל מחשב“ (013 FR-I01; Kalil is masculine, A-30), and its Constants table is checked against the code by a test (013 SC-C3).
- **Medical stance:** Kalil is a self-tracking tool for healthy adults. It does not diagnose or treat anything, and it is not a diet plan.

## 1. Daily calories: the starting target
1. **Resting expenditure (BMR):** the Mifflin-St Jeor equation.
   - BMR = 10·kg + 6.25·cm − 5·age + 5 (men) / −161 (women).
   - Why: a systematic review found it the most accurate of the common equations for both non-obese and obese adults. It is within ±10 % of measured values for most, but not all, people.
   - Sources: Mifflin MD et al., *Am J Clin Nutr* 1990;51:241–7. Frankenfield D et al., *J Am Diet Assoc* 2005;105:775–89.
2. **Activity:** BMR × a standard activity factor.
   - The factors: sedentary 1.2, light 1.375, moderate 1.55, active 1.725.
   - These are the widely used multipliers. People tend to overestimate their activity, so since 1.9.3 onboarding preselects sedentary and says so (013 FR-C02).
   - The result is maintenance: the calories that keep weight stable.
3. **Deficit:** to lose weight, the target is maintenance minus a deficit. The deficit is the **smallest** of three things:
   - the chosen pace × 7,700 kcal/kg ÷ 7;
   - 1 % of body weight per week × 7,700 ÷ 7;
   - 1,000 kcal/day.
   - Why: a 500–750 kcal/day deficit and about 0.5–1 kg/week is the range in the AHA/ACC/TOS adult obesity guideline. The 1 %-of-body-weight cap protects smaller people.
   - Source: Jensen MD et al., 2013 AHA/ACC/TOS Guideline, *Circulation* 2014;129(25 Suppl 2):S102–38.
4. **Safety floor:** the target is not set below the floor — except in the one case of point 5.
   - For a **new** profile the floor is max(1,200, BMR) rounded to 50 kcal. A stored floor is never changed by the app (an older profile may hold 1,500). It can be changed in Settings between 1,000 and 3,000, in steps of 50, with a warning under 1,200.
   - Why: the same guideline's typical diets are 1,200–1,500 kcal/day for women and 1,500–1,800 for men. Eating under one's own BMR is not advised without supervision.
5. **Never above maintenance:** while losing weight, the target is never higher than maintenance (D-91, Constitution 1.3.1).
   - One rule decides: target = min(max(raw, floor), maintenance).
   - So maintenance can sit **below** the floor. Then the target is maintenance (below the floor), and the app says so kindly: "your floor is at or above what keeps your weight, so your target is maintenance".

## 2. The weekly learning (adaptive expenditure)
Equations can be off by 10 % or more, so once a week Kalil checks itself against reality.
- **Data:** it uses the last 21 days of food logged on *complete* days and the change in the smoothed weight trend.
- **Rest days:** days lived in Sick, Travel or Break mode are left out; they never change the target.
- **Formula:** observed expenditure = average intake − (trend change × 7,700 ÷ days).
- **Smoothing:** new estimate = 0.7 × previous + 0.3 × observed.
- **Limit:** the target usually moves at most 150 kcal per week. The one exception: when that limit would make the deficit bigger than the safe pace, the pace wins and the target rises further (reason PACE). The deficit cap, the floor and the maintenance rule always apply again.
- **When it runs:** only with ≥ 14 days of history, ≥ 10 complete days in the last 14, and weigh-ins at least 7 days apart.
- **Since 1.9.3, the first 14 days after the plan starts are ignored.**
  - Why: early loss is mostly water and glycogen, which would make expenditure look higher than it is.
  - The 7,700 kcal/kg rule is a population approximation that fits weeks-long changes better than the first days.
  - Source: Hall KD et al., *Lancet* 2011;378:826–37.
  - Who it applies to: a plan whose day 0 is on or after 2026-12-07. Day 0 = the earliest of the day the profile was
    created, the day the first weigh-in was **written** (a weight imported from Health Connect or typed for an earlier
    day counts from the day it was added) and the first weekly target. Plans from before that date keep the 1.9.2
    behaviour exactly — their targets don't change. The date is a fixed cutoff, not a version marker (review R-5,
    2026-12-07): only the owner ran 1.9.2, and his profile predates it. A phone whose clock is set months back could
    misjudge a brand-new plan; accepted.

## 3. The weight trend
Daily weight jumps with water, salt and the scale.
- **The trend line:** an exponential moving average (α = 0.1, about a 10-day memory).
- **Outliers:** a weigh-in more than 2 kg from the trend is set aside unless you typed it yourself.
- **Status:** this is a practical smoothing method, not a clinical one.
- **The road to the goal (since 1.9.4):** in weight-loss mode the Weight area shows how much of the way is done:
  (start − trend) ÷ (start − goal), between 0 and 100 %, rounded down to a whole percent (it never shows 100 % before
  the goal). The start is the first confirmed weigh-in on record (an unconfirmed outlier is never the start). In
  maintenance it shows no percentage.
- **The pace (since 1.9.6):** the slope of the trend over the last 21 days (an ordinary least-squares line through
  the daily trend, up to the last real weigh-in), in kg a week and as a percent of the trend. It shows only from 6
  real weigh-ins (not set aside, not filled in) at least 14 days apart; until then Kalil says how many more are
  needed. When the loss is faster than 1 % of the body weight a week in both the last 21 days and the 21 days before
  last week, a calm line says you may eat a little more. Nothing changes by itself.
- **The projected date (since 1.9.6):** in weight-loss mode, (trend − goal) ÷ the pace gives the weeks left, counted
  from the last real weigh-in. The pace is never taken faster than 1 % of the body weight a week. The date is moved to
  the Sunday on or after it, so small daily changes do not move it. No date when the trend is not going down by at
  least 0.1 kg a week, or when it is more than 104 weeks away. It is an estimate at the pace so far, not a promise.

## 4. Protein
- **The starting rule:** 1.6 g per kg of *goal* weight, rounded to 5 g, set once when the profile is made.
- **The target in use is the stored one:** it is not recomputed when the goal changes; he can change it, and the safety check's kidney offer changes it. The page shows the stored value and, when it differs, the starting rule.
- **Why:** during a calorie deficit, 1.2–1.6 g/kg/day helps keep lean mass and fullness.
  - Sources: Leidy HJ et al., *Am J Clin Nutr* 2015;101:1320S–1329S. Morton RW et al., *Br J Sports Med* 2018;52:376–84.
- **Kidney disease:** this target is not suitable. The safety check offers 0.8 g/kg (013 FR-C03).
  - Source: KDIGO 2020 Clinical Practice Guideline for Nutrition in CKD (with KDOQI), *Am J Kidney Dis* 2020;76(3 Suppl 1):S1–S107.

## 5. Water, steps, BMI
- **Water:** the default is 2,500 ml from drinks, adjustable. EFSA's adequate total water intake is 2.0 L/day for women and 2.5 L/day for men, food included.
  - Source: EFSA NDA Panel, *EFSA Journal* 2010;8(3):1459.
- **Steps:** the default is 8,000 a day. Mortality benefit levels off around 6,000–8,000 steps (age ≥ 60) and 8,000–10,000 (under 60).
  - Source: Paluch AE et al., *Lancet Public Health* 2022;7:e219–28.
- **The walk suggestion (since 1.9.4):** with steps left to the day's goal, the Movement area suggests a brisk walk of
  ⌈steps left ÷ 100⌉ minutes (about 100 steps a minute is a brisk, moderate pace), at most 90 minutes; none at the
  goal. Source for the cadence: Tudor-Locke C et al., *Int J Behav Nutr Phys Act* 2011;8:79.
- **Charts (since 1.9.4):** a calorie day counts as "on target" within ±10 % of that day's own target; a protein day
  counts when it reaches at least 90 % of the protein target. These are display rules only — they change no target.
- **BMI note:** a goal under BMI 18.5 gets a gentle warning, and under 18 years of age the app shows a note.
  - Source: WHO BMI classification.

## 6. Safety check (since 1.9.3, nothing stored)
- **The questions:** pregnant or trying · breastfeeding · eating disorder now or before · insulin or a medicine that can cause low sugar · kidney disease.
- **What it does:** each answer leads to an explanation and an *offer* the user may decline. Answers are never stored.
- **The offers and why:**
  - **Pregnancy:** no weight-loss deficit; offer maintenance. ACOG advises against weight loss during pregnancy.
  - **Breastfeeding:** a gradual pace (≤ 0.5 kg/week) and at least about 1,800 kcal/day, after milk supply is established. Source: Academy of Nutrition and Dietetics position on lactation.
  - **Eating disorder:** recommend professional support before calorie tracking. Source: NICE NG69 (2017).
  - **Insulin or sulfonylureas:** a deficit can cause low blood sugar, so talk to a doctor first; doses may need adjusting. Source: ADA Standards of Care in Diabetes.
  - **Kidney disease:** protein 0.8 g/kg (see §4).

## Constants (checked against the code by a test — keep in sync)
| name | value | where |
|---|---|---|
| Mifflin kg factor | 10.0 | `Bmr.KG` |
| Mifflin cm factor | 6.25 | `Bmr.CM` |
| Mifflin age factor | 5.0 | `Bmr.AGE` |
| Mifflin male constant | 5.0 | `Bmr.MALE` |
| Mifflin female constant | -161.0 | `Bmr.FEMALE` |
| kcal per kg | 7700.0 | `TargetCalculator.KCAL_PER_KG` |
| max deficit kcal/day | 1000.0 | `TargetCalculator.MAX_DEFICIT_KCAL` |
| max weekly loss fraction | 0.01 | `TargetCalculator.MAX_WEEKLY_LOSS_FRACTION` |
| protein g/kg goal weight | 1.6 | `TargetCalculator.PROTEIN_G_PER_KG` |
| protein rounding g | 5 | `TargetCalculator.PROTEIN_ROUNDING` |
| min default floor kcal | 1200 | `SafeTarget.MIN_DEFAULT_FLOOR` |
| floor range | 1000–3000 | `SafeTarget.FLOOR_MIN`, `SafeTarget.FLOOR_MAX` |
| floor step kcal | 50 | `SafeTarget.FLOOR_STEP` |
| floor warning below kcal | 1200 | `SafeTarget.FLOOR_WARN_BELOW` |
| adaptive window days | 21 | `AdaptiveTdee.WINDOW_DAYS` |
| adaptive min history days | 14 | `AdaptiveTdee.MIN_HISTORY_DAYS` |
| adaptive recent days | 14 | `AdaptiveTdee.RECENT_DAYS` |
| adaptive min complete of last 14 | 10 | `AdaptiveTdee.MIN_COMPLETE_RECENT` |
| adaptive min weigh-in span days | 7 | `AdaptiveTdee.MIN_SPAN_DAYS` |
| adaptive max weekly change kcal | 150 | `AdaptiveTdee.MAX_WEEKLY_CHANGE` |
| adaptive smoothing keep/new | 0.7 / 0.3 | `AdaptiveTdee.KEEP`, `AdaptiveTdee.NEW` |
| early weeks skipped (days) | 14 | `AdaptiveTdee.EARLY_SKIP_DAYS` (new in 1.9.3) |
| first update not before day | 28 | `AdaptiveTdee.EARLY_WEEKS_DAYS` (new in 1.9.3) |
| early weeks from (plan day 0 on or after) | 2026-12-07 | `AdaptiveTdee.EARLY_WEEKS_FROM` (new in 1.9.3) |
| trend alpha | 0.1 | `WeightTrend.ALPHA` |
| trend outlier kg | 2.0 | `WeightTrend.OUTLIER_KG` |
| pace: min real weigh-ins in 21 days | 6 | `WeightPace.MIN_WEIGH_INS` (new in 1.9.6) |
| pace: min days between first and last | 14 | `WeightPace.MIN_SPREAD_DAYS` (new in 1.9.6) |
| goal date: losing at least kg a week | 0.1 | `GoalDate.MOVING_KG` (new in 1.9.6) |
| goal date: no date beyond weeks | 104 | `GoalDate.FAR_WEEKS` (new in 1.9.6) |
| brisk steps per minute | 100 | `WalkMinutes.BRISK_STEPS` |
| walk suggestion max minutes | 90 | `WalkMinutes.MAX_SUGGESTION_MIN` (new in 1.9.4) |
| chart: near the calorie target (share) | 0.1 | `ChartSeries.NEAR_TARGET` (new in 1.9.4) |
| chart: protein target met (share) | 0.9 | `ChartSeries.PROTEIN_OK` (new in 1.9.4) |
| compare periods: min counted days / min % of days | 3 / 40 | `ChartSeries.COMPARE_MIN_DAYS`, `ChartSeries.COMPARE_MIN_PERCENT` (new in 1.9.6) |
| underweight BMI | 18.5 | `GoalCheck.HEALTHY_BMI_MIN` |
| adult age | 18 | `GoalCheck.ADULT_AGE` |
| activity factors | 1.2 / 1.375 / 1.55 / 1.725 | `ActivityLevel.SEDENTARY`, `ActivityLevel.LIGHT`, `ActivityLevel.MODERATE`, `ActivityLevel.ACTIVE` |
| kidney protein g/kg | 0.8 | `SafetyCheck.KIDNEY_PROTEIN_G_PER_KG` (new in 1.9.3) |
| breastfeeding max pace / min floor | 0.5 / 1800 | `SafetyCheck.BF_MAX_PACE`, `SafetyCheck.BF_MIN_FLOOR` (new in 1.9.3) |

How the test reads this table (`MethodConstantsTest` in `:core`, 013 SC-C3, A-23): every row's `where` names one or more
constants in backticks; a value cell with several values is split on `–` or ` / ` in the order of the `where` list;
a date constant's value is an ISO date (D13-02).
Every row must name a constant the test knows, and every constant the test knows must have a row — drift either way
fails the build. Private constants that the test must read are `internal` (no behaviour change).

## Review (owner item)
- **Reviewer:** licensed clinical dietitian (דיאטנית קלינית), name, licence number and date.
- **Scope:** §1–§6 and the in-app text of „איך קליל מחשב“ (013 copy.md §2).
- **Outcome:** ☐ approved as is · ☐ approved with changes (listed here) · ☐ not approved.
- **Until this is signed:** the app's wording stays „מבוסס על הנחיות מקצועיות“.
