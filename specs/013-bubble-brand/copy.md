# Copy: 013 (he / en)

These rules come from P1–P16:
- Kind, never judging.
- Short.
- „…“ quotes and bidi-isolated numbers.
- No medical promises.
- CopyLintTest covers every key.
- `{x}` is a value from the app.
- T651 (design review DS-1, DS-17 d): a number range in Hebrew sits in an invisible left-to-right isolate (U+2066 … U+2069,
  e.g. `act_moderate`'s „3–5“), and the formula name „Mifflin-St Jeor“ is one run (a word joiner after the hyphen, a
  no-break space; isolated in Hebrew). The marks are in the cells below; CopyLintTest checks every Hebrew range.
- T651 (DS-22): English uses typographic ’ and “…”; never a straight ' or ".

## 1. Brand
| key | he | en |
|---|---|---|
| tagline | קליל. ושבע. | Light. And full. |
| whats_new_193 | לקליל יש פנים חדשות, ועכשיו הוא גם מסביר איך הוא מחשב. | Kalil has a new face, and now explains how it calculates. |
| about_row | על קליל | About Kalil |
| about_what_title | מה זה קליל | What Kalil is |
| about_what_body | קליל עוזר לך לרשום מה אכלת בכמה שניות, לראות את המגמה ולא את הקפיצות, ולהתקדם בקצב בטוח. בלי פרסומות, בלי חשבון — הנתונים שלך נשארים בטלפון ובגיבוי שלך, ויוצאים מהם רק אם חיברת את Claude בעצמך. קליל לא שופט, לא מתקן אותך ולא נותן דיאטה. | Kalil helps you log what you ate in seconds, see the trend instead of the jumps, and move at a safe pace. No ads, no account — your data stays on your phone and in your own backup, and leaves only if you connect Claude yourself. Kalil doesn’t judge, scold, or give you a diet. |
| about_brand_title | על המותג | About the brand |
| about_brand_body | „קליל“ — כי זו המטרה: להרגיש קל יותר, בלי להיות רעב/ה. הבועה היא חבר/ה שקט/ה: היא שמחה איתך, אף פעם לא כועסת, ולא יושבת ליד מספרים. ירוק כהה, קרם ומנטה הם של קליל; כל שאר הצבעים שייכים לנתונים שלך. | “Kalil” means light in Hebrew — that’s the goal: to feel lighter without being hungry. The bubble is a quiet friend: happy with you, never angry, and never sits next to a number. Ink green, cream and mint are Kalil’s; every other colour belongs to your data. |

*Key in the app (D13-06): `whats_new_193` ships as the `string-array whats_new_items` (with `whats_new_version` 1.9.3).*

## 2. „איך קליל מחשב“ (source: docs/nutrition-method.md; A-10, A-30)
Section headings (`calc_h_*`), the „למה?“ texts (`calc_why_*`), the sources (`calc_src_*`) and `calc_bmi` were added by T648
from `docs/nutrition-method.md` §1–§5 (FR-I01: each section has a „למה?“ expander and its source).

| key | he | en |
|---|---|---|
| calc_title | איך קליל מחשב | How Kalil calculates |
| calc_intro | כל מספר באפליקציה מגיע מנוסחה מוכרת. הנה שלך. | Every number in the app comes from a known formula. Here are yours. |
| calc_intro_example | כל מספר באפליקציה מגיע מנוסחה מוכרת. | Every number in the app comes from a known formula. |
| calc_bmr | מנוחה: הגוף שלך שורף כ-{bmr} קלוריות ביום במנוחה (נוסחת ⁦Mifflin-⁠St Jeor⁩). | At rest: your body burns about {bmr} calories a day (Mifflin-⁠St Jeor equation). |
| calc_activity | עם הפעילות שבחרת („{level}“): כ-{maint} קלוריות ביום. זה מה ששומר על המשקל. | With the activity you chose (“{level}”): about {maint} calories a day. That keeps your weight stable. |
| calc_deficit | כדי לרדת בקצב של {pace} ק״ג בשבוע: פחות {deficit} קלוריות ביום. הגרעון אף פעם לא עולה על 1% ממשקל הגוף בשבוע או 1,000 ביום. | To lose {pace} kg a week: {deficit} fewer calories a day. The deficit never exceeds 1% of body weight a week or 1,000 a day. |
| calc_floor | רצפת בטיחות: היעד לא יורד מתחת ל-{floor} קלוריות. | Safety floor: the target never goes below {floor} calories. |
| calc_at_maintenance | הרצפה שלך גבוהה או שווה למה ששומר על המשקל, אז היעד הוא שמירה: {maint} קלוריות. | Your floor is at or above what keeps your weight, so your target is maintenance: {maint} calories. |
| calc_target | היעד שלך היום: {target} קלוריות. | Your target today: {target} calories. |
| calc_manual | קבעת יעד ידני: {target} קלוריות. קליל לא משנה אותו. | You set a manual target: {target} calories. Kalil doesn’t change it. |
| calc_weekly | פעם בשבוע קליל בודק את עצמו: לפי מה שאכלת בימים מלאים ולפי מגמת המשקל, הוא מתקן את היעד — בדרך כלל עד 150 קלוריות בשבוע; מהר יותר רק כדי לשמור על קצב בטוח. | Once a week Kalil checks itself: from what you ate on complete days and your weight trend, it adjusts the target — usually at most 150 calories a week; faster only to keep the pace safe. |
| calc_learned | אחרי שלמד ממך: כ-{estimate} קלוריות ביום שומרים על המשקל. | After learning from you: about {estimate} calories a day keeps your weight stable. |
| calc_rest_days | ימי מחלה, נסיעה והפסקה לא משנים את היעד. | Sick, travel and break days never change the target. |
| calc_early | בשבועיים הראשונים רוב הירידה היא מים. קליל מתחיל ללמוד ממך מהשבוע השלישי. | In the first two weeks most of the loss is water. Kalil starts learning from you in week three. |
| calc_trend | הקו מחליק את הקפיצות של המשקל היומי (מים, מלח, המשקל עצמו). | It smooths the daily jumps (water, salt, the scale itself). |
| calc_protein | {protein} גרם ביום — 1.6 גרם לכל ק״ג ממשקל היעד, כדי לשמור על שריר ושובע. | {protein} g a day — 1.6 g per kg of goal weight, to keep muscle and fullness. |
| calc_protein_set | היעד שלך: {protein} גרם ביום. כלל ההתחלה הוא 1.6 גרם לכל ק״ג ממשקל היעד. | Your target: {protein} g a day. The starting rule is 1.6 g per kg of goal weight. |
| calc_water_steps | מים: {water} מ״ל · צעדים: {steps}. שניהם ניתנים לשינוי בהגדרות. | Water: {water} ml · Steps: {steps}. Both can be changed in Settings. |
| calc_bmi | יעד מתחת ל-BMI 18.5 מקבל אזהרה עדינה, ומתחת לגיל 18 מוצגת הערה. | A goal under BMI 18.5 gets a gentle warning, and under 18 years of age the app shows a note. |
| calc_h_calories | קלוריות ביום | Daily calories |
| calc_h_weekly | הלמידה השבועית | The weekly learning |
| calc_h_protein | חלבון | Protein |
| calc_h_trend | קו המגמה | The trend line |
| calc_h_water_steps | מים וצעדים | Water and steps |
| calc_h_bmi | הערת BMI | BMI note |
| calc_why_calories | נוסחת המנוחה קרובה בטווח של כ-10% למדידה אצל רוב האנשים, לא אצל כולם. ההנחיות למבוגרים ממליצות על גרעון של בין 500 ל-750 ביום, כחצי ק״ג עד ק״ג בשבוע; התקרה של 1% ממשקל הגוף שומרת על אנשים קטנים יותר. | The resting equation is within about 10 percent of measured values for most people, but not all. The adult guideline advises a deficit of 500 to 750 a day, about half a kilo to a kilo a week; the cap at 1 percent of body weight protects smaller people. |
| calc_why_weekly | נוסחאות יכולות להיות רחוקות ב-10% ויותר מהמציאות, אז פעם בשבוע קליל בודק את עצמו מולה. בהתחלה רוב הירידה היא מים וגליקוגן, ולכן קליל לא לומד ממנה. | Equations can be off by 10 percent or more, so once a week Kalil checks itself against reality. Early loss is mostly water and glycogen, so Kalil doesn’t learn from it. |
| calc_why_protein | בזמן גרעון קלורי, בין 1.2 ל-1.6 גרם לק״ג ביום עוזרים לשמור על השריר ועל השובע. במחלת כליות היעד הזה לא מתאים. | During a calorie deficit, 1.2 to 1.6 g per kg a day helps keep muscle and fullness. With kidney disease this target is not suitable. |
| calc_why_trend | ממוצע נע שזוכר כ-10 ימים. שקילה שרחוקה יותר מ-2 ק״ג מהמגמה נשארת בצד, אלא אם הקלדת אותה בעצמך. | A moving average with about a 10-day memory. A weigh-in more than 2 kg from the trend is set aside unless you typed it yourself. |
| calc_why_water_steps | הכמות המומלצת של מים לנשים היא 2 ליטר ביום ולגברים 2.5 ליטר, כולל מה שבאוכל. התועלת של צעדים מתייצבת בין 6,000 ל-10,000 ביום, לפי הגיל. | The advised total water is 2 litres a day for women and 2.5 for men, food included. The benefit of steps levels off between 6,000 and 10,000 a day, depending on age. |
| calc_why_bmi | BMI הוא כלי גס, אבל מתחת ל-18.5 נחשב תת-משקל אצל מבוגרים. | BMI is a rough tool, but under 18.5 counts as underweight in adults. |
| calc_src_calories | Mifflin 1990; Frankenfield 2005; Jensen 2013 (AHA/ACC/TOS) | Mifflin 1990; Frankenfield 2005; Jensen 2013 (AHA/ACC/TOS) |
| calc_src_weekly | Hall 2011 (Lancet) | Hall 2011 (Lancet) |
| calc_src_protein | Leidy 2015; Morton 2018; KDIGO 2020 | Leidy 2015; Morton 2018; KDIGO 2020 |
| calc_src_trend | שיטת החלקה מעשית, לא קלינית | A practical smoothing method, not a clinical one |
| calc_src_water_steps | EFSA 2010; Paluch 2022 (Lancet Public Health) | EFSA 2010; Paluch 2022 (Lancet Public Health) |
| calc_src_bmi | WHO | WHO |
| calc_why | למה? | Why? |
| calc_source | מקור: {citation} | Source: {citation} |
| calc_disclaimer | מבוסס על הנחיות מקצועיות מפורסמות. זו לא המלצה רפואית; במצב רפואי — היוועצ/י ברופא/ה או בדיאטנ/ית. | Based on published professional guidelines. Not medical advice; with a medical condition, talk to a doctor or dietitian. |
| calc_example | דוגמה — אחרי ההגדרה תראה/י כאן את המספרים שלך. | Example — after setup you’ll see your own numbers here. |
| calc_link | איך זה מחושב? | How is this calculated? |

*Key in the app (D13-06, A-8): `calc_early` ships as `reason_early_weeks` — one text, one key; CopyLintTest maps it.*

## 3. Activity (onboarding)
| key | he | en |
|---|---|---|
| act_sedentary | יושבני/ת — עבודה מול מחשב, נסיעה ברכב, מעט הליכה | Sedentary — desk work, driving, little walking |
| act_light | קל — הליכות קצרות רוב הימים, עבודה עם קצת תנועה | Light — short walks most days, a job with some movement |
| act_moderate | בינוני — אימון ⁦3–5⁩ פעמים בשבוע או עבודה פיזית | Moderate — training 3–5 times a week or a physical job |
| act_active | פעיל/ה — אימון כמעט כל יום או עבודה פיזית קשה | Active — training almost daily or hard physical work |
| act_hint | רוב האנשים בוחרים רמה אחת גבוה מדי. אם אינך בטוח/ה — בחר/י את הנמוכה; קליל יתקן לבד אחרי כמה שבועות. | Most people pick one level too high. If unsure, pick the lower one; Kalil corrects itself after a few weeks. |
| activity_sedentary | יושבני/ת | Sedentary |
| activity_light | קל | Light |
| activity_moderate | בינוני | Moderate |
| activity_active | פעיל/ה | Active |

## 4. Safety check
| key | he | en |
|---|---|---|
| safety_title | בדיקה קצרה לפני שממשיכים | A quick check before we go on |
| safety_q | האם משהו מאלה נכון לגביך/ייך? | Does any of these apply to you? |
| safety_private | התשובות לא נשמרות בשום מקום. | Your answers aren’t saved anywhere. |
| safety_pregnant | בהריון או מנסה להיכנס להריון | Pregnant or trying |
| safety_breastfeeding | מניקה | Breastfeeding |
| safety_ed | הפרעת אכילה, עכשיו או בעבר | An eating disorder, now or in the past |
| safety_insulin | אינסולין או תרופה שעלולה לגרום לסוכר נמוך | Insulin or a medicine that can cause low sugar |
| safety_kidney | מחלת כליות | Kidney disease |
| safety_none | אף אחד מאלה | None of these |
| safety_pregnant_body | בזמן הריון לא מומלץ לרדת במשקל. אפשר להשתמש בקליל לשמירה — לרשום, לראות, בלי גרעון. | Losing weight isn’t advised during pregnancy. You can use Kalil to maintain — log and see, without a deficit. |
| safety_pregnant_offer | עבור/י לשמירה | Switch to maintain |
| safety_bf_body | בהנקה עדיף לרדת לאט: עד חצי ק״ג בשבוע, ולא פחות מכ-1,800 קלוריות ביום. | While breastfeeding, slower is better: up to half a kilo a week, and not under about 1,800 calories a day. |
| safety_bf_offer | התאם/י קצב ורצפה | Adjust pace and floor |
| safety_ed_body | ספירת קלוריות יכולה להיות קשה כשיש או הייתה הפרעת אכילה. כדאי ללוות את זה עם איש/אשת מקצוע. אפשר להמשיך — ובכל רגע לעצור. | Counting calories can be hard with an eating disorder, now or past. It’s worth doing this with a professional. You can go on — and stop at any time. |
| safety_insulin_body | לפני גרעון קלורי — כדאי לדבר עם הרופא/ה; ייתכן שצריך להתאים מינונים. | Before a calorie deficit, talk to your doctor; doses may need adjusting. |
| safety_kidney_body | במחלת כליות בדרך כלל ממליצים על פחות חלבון: כ-0.8 גרם לק״ג. היוועצ/י ברופא/ה. | With kidney disease, less protein is usually advised: about 0.8 g per kg. Talk to your doctor. |
| safety_kidney_offer | שנה/י את יעד החלבון ל-{protein} גרם | Change protein target to {protein} g |
| safety_continue | המשך | Continue |
| safety_decline | לא עכשיו | Not now |
| safety_journal | בדיקת בטיחות | Safety check |
| safety_card | בדיקת בטיחות קצרה ליעד שלך · 30 שניות | A 30-second safety check for your target |
| safety_card_start | להתחיל | Start |
| safety_settings_row | בדיקת בטיחות | Safety check |
| safety_manual_off | היעד הידני שלך: {kcal} קק״ל ← כבוי, כך שאין גרעון | Your own target: {kcal} kcal → off, so there is no deficit |
| safety_failed | לא הצלחנו לשמור הפעם — שום דבר לא השתנה. אפשר לנסות שוב. | Couldn’t save this time — nothing changed. Please try again. |
| safety_applied_title | היעד עודכן ✓ | Target updated ✓ |
| safety_row_pace | קצב: {change} ק״ג בשבוע | Pace: {change} kg a week |
| safety_row_floor | מינימום קלוריות ביום: {change} קק״ל | Daily calorie minimum: {change} kcal |
| safety_row_protein | חלבון: {change} גרם | Protein: {change} g |

*Keys in the app (D13-06; the table rows stay as written because CopyLintTest reads them):*
- *`safety_title` ships as `safety_check_title` — the backup's safety copies already own `safety_title` (question #25).*
- *`safety_journal` is **not built** (A-2: nothing is journaled); the app must not have it (CopyLintTest).*
- *Built but not in the table: `safety_back_to_loss` „חזרה לירידה במשקל“ / "Back to losing weight" (A-11's text).*

## 5. Bubble descriptions (TalkBack; only where the bubble carries a state)
| key | he | en |
|---|---|---|
| bubble_thinking | קליל קורא את הארוחה | Kalil is reading the meal |
| bubble_safe | הנתונים שלך בטוחים | Your data is safe |
| bubble_oops | משהו השתבש, אפשר לתקן | Something went wrong, it can be fixed |
| bubble_closed | היום נסגר | Day closed |

*Not used (D13-06): every bubble placed in 1.9.3 is decorative (T645, ponytail "checked and kept"), and "Kalil is reading
the meal" has no placement since A-18. None of these four keys exists in the app.*

## 6. Review fixes (T651, 2026-12-07; design review DS-4, DS-5)
| key | he | en |
|---|---|---|
| feed_not_connected_body | כשתחבר/י את Claude, ההודעות שלו יגיעו לכאן. | Connect Claude and its messages land here. |
| weight_empty_body | מגמת המשקל תופיע כאן אחרי השקילה הראשונה. | Your weight trend shows here after your first weigh-in. |
