# Copy: the medication area (016) → v1.9.7

**Rules:**
- Hebrew first; English second.
- New keys are `medx_*`. Reuse an existing key only when the text is identical (plan §7).
- Placeholders:
  - `{name}`, `{dose}`: the medication's name and dose text, LTR-isolated;
  - `{time}` HH:mm;
  - `{day}`: the weekday name;
  - `{date}`: d.M;
  - `{n}`: a number, in plurals where it counts.
- Signed numbers go through `signedRun`.
- Never „החמצת“, „פספסת“, „שכחת“; never advice (§L).
- The voice is masculine singular, as the rest of the app ("אתה").

## A. Header, More tile, empty state
| Key | he | en |
|---|---|---|
| area_med (existing, changed) | טיפול תרופתי | Medication |
| medx_sub_weekly | {name} · {dose} · {day} {time} | {name} · {dose} · {day} {time} |
| medx_sub_daily | {name} · {dose} · כל יום {time} | {name} · {dose} · daily {time} |
| medx_tile_due | היום · {time} | Today · {time} |
| medx_tile_taken | נלקח ✓ | Taken ✓ |
| medx_tile_next | {day} · {time} | {day} · {time} |
| medx_tile_late | עוד לא סומן | Not marked yet |
| medx_tile_skipped | לא נלקח השבוע | Not taken this week |
| medx_empty_title | עוד אין תרופה כאן | No medication here yet |
| medx_empty_cta | הוסף תרופה | Add a medication |
| medx_notif_off | ההתראות כבויות בטלפון, אז התזכורות לא יגיעו. · הפעל | Notifications are off on this phone, so reminders won't arrive. · Turn on |

## B. Hero (weekly)
| Key | he | en |
|---|---|---|
| medx_late_kick | המנה של {day} {date} | The {day} {date} dose |
| medx_late_big | עוד לא סומנה | isn't marked yet |
| medx_late_line | מה שהיה, נרשום כמו שהיה. | Whatever happened, we'll record it as it was. |
| medx_instr_label | ההוראות שכתבת | Your instructions |
| medx_instr_none | מה לעשות כששוכחים: לפי העלון, הרוקח או הרופא. | What to do after a missed dose: your leaflet, pharmacist or doctor. |
| medx_more | עוד | More |
| medx_leaflet | פתח את העלון | Open the leaflet |
| medx_not_taken | לא לקחתי | I didn't take it |
| medx_due_kick | היום, יום {day} | Today, {day} |
| medx_last_week | בשבוע שעבר: {site} | Last week: {site} |
| medx_site_suggested | מקום מוצע: {site} | Suggested site: {site} |
| medx_other | שעה או מקום אחר | Another time or site |
| medx_eve_kick | מחר, יום {day} | Tomorrow, {day} |
| medx_eve_line | מתכוננים בערב, מסמנים מחר. | Get ready tonight, mark it tomorrow. |
| medx_taken_kick | נלקח היום | Taken today |
| medx_next_line | הבאה: {day} {date}, {time} | Next: {day} {date}, {time} |
| medx_early_kick | נלקח מוקדם, {day} {time} | Taken early, {day} {time} |
| medx_early_big | נרשם ל{day} | Counted for {day} |
| medx_early_line | התזכורת של {day} לא תצלצל. היום הקבוע נשאר {day}. | The {day} reminder won't ring. Your usual day stays {day}. |
| medx_skipped_kick | השבוע | This week |
| medx_skipped_big | לא נלקח | Not taken |
| medx_skipped_line | נרשם כמו שהיה. הבאה: {day} {date}, {time}. | Recorded as it was. Next: {day} {date}, {time}. |
| medx_between_kick | הזריקה הבאה | Next injection |
| medx_between_line | {date}, {time} · עוד {n} ימים (plural: מחר / עוד יומיים / עוד {n} ימים) | {date}, {time} · in {n} days (plural) |
| medx_last_chip | האחרונה: {day} {date} · {site} | Last: {day} {date} · {site} |
| medx_early_btn | לקחתי מוקדם | I took it early |
| medx_ring_day | יום | Day |
| medx_ring_of | מתוך 7 | of 7 |
| medx_ring_today | היום | Today |
| medx_hero_a11y_between | הזריקה הבאה: {day} {date} בשעה {time}, בעוד {n} ימים | Next injection: {day} {date} at {time}, in {n} days |

## C. Hero (daily), rows, bottom pill
| Key | he | en |
|---|---|---|
| medx_daily_due | היום · {time} | Today · {time} |
| medx_daily_taken | נלקח {time} ✓ | Taken {time} ✓ |
| medx_daily_late | עוד לא סומן היום | Not marked today |
| medx_daily_skipped | היום לא נלקח | Not taken today |
| medx_row_mark_a11y | סמן ש{name} נלקח עכשיו | Mark {name} as taken now |
| medx_row_log | רשום מנה | Log a dose |
| medx_pp_due | סימנתי שלקחתי | I took it |
| medx_pp_late | לקחתי… | I took it… |
| medx_pp_eve | כבר לקחתי | Already took it |
| medx_pp_feel | איך אתה מרגיש? | How are you feeling? |
| medx_bar_taken | נרשם {time} · {site} | Recorded {time} · {site} |
| medx_bar_skipped | נרשם: לא נלקח | Recorded: not taken |
| medx_undo | בטל | Undo |

## D. Mark sheet and sites
| Key | he | en |
|---|---|---|
| medx_mark_title | סימון הזריקה | Mark the injection |
| medx_mark_title_pill | סימון הכדור | Mark the pill |
| medx_mark_for | זה יירשם למנה של {day} {date} | This counts for the {day} {date} dose |
| medx_mark_late_sub | בחר מתי זה היה באמת. | Pick when it really happened. |
| medx_when | מתי | When |
| medx_when_now | עכשיו, {time} | Now, {time} |
| medx_when_due | במועד, {time} | On time, {time} |
| medx_when_due_day | ביום המועד, {time} | On the due day, {time} |
| medx_when_today_now | היום, עכשיו {time} | Today, now {time} |
| medx_when_other | שעה אחרת | Another time |
| medx_when_other_day | יום ושעה אחרים | Another day and time |
| medx_where | איפה | Where |
| medx_site_belly | בטן | Belly |
| medx_site_thigh | ירך | Thigh |
| medx_site_arm | זרוע | Arm |
| medx_site_right | ימין | Right |
| medx_site_left | שמאל | Left |
| medx_site_tag_suggested | מוצע | Suggested |
| medx_site_tag_last | בשבוע שעבר | Last week |
| medx_arms_off | זרוע כבויה, כמו בעלון. אפשר להפעיל בכלים. | Arm is off, as in the leaflet. You can turn it on in Tools. |
| medx_done | סיום | Done |

## E. Notifications
| Key | he | en |
|---|---|---|
| medx_ch_quiet | תזכורות אישיות שקטות | Quiet personal reminders |
| medx_n_eve_title | מחר: {name} {dose} · {time} | Tomorrow: {name} {dose} · {time} |
| medx_n_eve_text | מקום מוצע: {site} | Suggested site: {site} |
| medx_n_eve_supply1 | נשארה מנה אחת בעט | One dose left in the pen |
| medx_n_eve_supply0 | העט נגמר | The pen is empty |
| medx_n_dose_title | {name} {dose} · {time} | {name} {dose} · {time} |
| medx_n_dose_shot | הזריקה השבועית · מקום מוצע: {site} | Your weekly injection · Suggested site: {site} |
| medx_n_dose_pill | הגיע הזמן לכדור | Time for your pill |
| medx_n_only_one | זו התזכורת היחידה היום. | This is today's only reminder. |
| medx_n_follow_title | {name} · עוד לא סומן היום | {name} · not marked yet today |
| medx_n_follow_text | זו התזכורת האחרונה להיום. | This is the last reminder today. |
| med_action_taken (existing) | נלקח | Taken |
| medx_action_later | אחר כך | Later |
| medx_action_skip | לא לקחתי | Didn't take it |
| medx_n_done_taken | נרשם {time} · {site} | Recorded {time} · {site} |
| medx_n_done_skip | נרשם: לא נלקח | Recorded: not taken |
| medx_n_done_text | אפשר לבטל מכאן או מהאפליקציה | You can undo here or in the app |
| med_notif_public (existing) | תזכורת מקליל | A reminder from Kalil |
| medx_task_on | {title} · {date_words} | {title} · {date_words} |

**`{date_words}`:** „יום ג׳, 16 בדצמבר“ / "Tue, 16 December". Use `DateTimeFormatter` with a pattern from the locale (gaps G-12).

## F. Supply
| Key | he | en |
|---|---|---|
| medx_supply_2 | נשארו {n} מנות בעט (plural) | {n} doses left in the pen |
| medx_supply_1 | נשארה מנה אחת בעט · כדאי לדאוג לעט הבא | One dose left in the pen · time to sort out the next one |
| medx_supply_0 | העט נגמר · לזריקה הבאה צריך עט חדש | The pen is empty · the next injection needs a new pen |
| medx_supply_pill_n | נשארו {n} כדורים (plural) | {n} pills left |
| medx_supply_pill_0 | החבילה נגמרה | The pack is empty |
| medx_bought_pen | קניתי עט | I bought a pen |
| medx_bought_pack | קניתי חבילה | I bought a pack |
| medx_bar_bought | נוספו {n} מנות · עכשיו {m} | Added {n} doses · now {m} |
| medx_supply_per | כמה מנות בעט / בחבילה? | Doses per pen / pack? |
| medx_supply_now | כמה נשארו עכשיו? | How many are left now? |
| medx_supply_fix | יש לי עכשיו {n} מנות | I have {n} doses now |

## G. Charts and „איך חישבתי“
| Key | he | en |
|---|---|---|
| medx_tab_level | רמה משוערת | Estimated level |
| medx_tab_weight | משקל לפי מינון | Weight by dose |
| medx_level_now | רמה משוערת עכשיו | Estimated level now |
| medx_level_note | הערכה לפי מודל ממוצע, לא מדידה | An estimate from an average model, not a measurement |
| medx_how | איך חישבתי | How I worked it out |
| medx_since_start | מאז שהתחלת | Since you started |
| medx_weight_note | מגמה, לא שקילה בודדת · „בזמן“ ולא „בגלל“ | Trend, not a single weigh-in · "while", not "because" |
| medx_band | בזמן {dose} | On {dose} |
| medx_period_line | {dose} · {n} שבועות · {signed} ק״ג במגמה | {dose} · {n} weeks · {signed} kg trend |
| medx_need_weighins | צריך עוד כמה שקילות כדי להראות שינוי | A few more weigh-ins are needed to show a change |
| medx_need_mg | כדי לראות רמה משוערת, הוסף חומר פעיל ומינון במ״ג | To see an estimated level, add the active ingredient and the dose in mg |

**HowSheet — level** (`medx_how_level_*`):
- **Title:** „איך חישבתי“ / "How I worked it out"
- **Lead:** „הערכה לפי מודל של אדם ממוצע. לא בדיקת דם, ולא עצה מתי להזריק.“ / "An estimate from a model of an average person. Not a blood test, and not advice on when to inject."
- **„מה נכנס לחישוב“:** „רק הזריקות שסימנת, עם המינון במ״ג שכתבת. זריקה שלא סומנה לא נספרת.“ / "Only the injections you marked, with the mg you entered. An unmarked injection doesn't count."
- **„המודל“:** „ספיגה הדרגתית ופירוק בקצב קבוע. {ingredient}: זמן מחצית חיים כ-{h}, זמינות {f}%, שיא אחרי כ-{peak}. מקור: {source}.“ / "Gradual absorption and steady clearance. {ingredient}: half-life about {h}, availability {f}%, peak after about {peak}. Source: {source}."
- **„מה זה לא אומר“:** „אין כאן סף של „נמוך“ או „גבוה“, והקו לא משפיע על התזכורות. מתי להזריק, ומה לעשות אם שכחת: לפי העלון שלך, הרוקח או הרופא.“ / "There's no "low" or "high" line here, and the curve doesn't affect reminders. When to inject, and what to do after a missed dose: your leaflet, pharmacist or doctor."
- **„לתרופה אחרת“:** „לחומר פעיל שלא ברשימה, הקו לא מוצג.“ / "For an active ingredient that isn't listed, there's no curve."

**HowSheet — weight** (`medx_how_weight_*`):
- **Lead:** „השינוי נמדד על קו המגמה של קליל, לא על שקילה אחת.“ / "The change is measured on Kalil's trend line, not on one weigh-in."
- **Body:** „שינוי בתקופה = המגמה בסוף פחות המגמה בתחילה. „בזמן“ ולא „בגלל“: אוכל, תנועה, שינה וגם התרופה משפיעים יחד.“ / "Change over a period = the trend at its end minus at its start. "While", not "because": food, movement, sleep and the medication all play a part."
- **Link:** „איך קליל מחשב את המגמה“ → About › „איך קליל מחשב“ › „קו המגמה“.

## H. Feel sheet, hard day, when to get help
| Key | he | en |
|---|---|---|
| medx_feel_title | איך אתה מרגיש היום? | How are you feeling today? |
| medx_feel_sub | אפשר לדלג. יום בלי תשובה לא משנה כלום. | You can skip. A day without an answer changes nothing. |
| medx_feel_row_sub | רעב, ימים קשים, מה עוזר | Hunger, hard days, what helps |
| medx_feel_row_done | היום: רעב {n} · נרשם | Today: hunger {n} · saved |
| medx_hunger_q | כמה רעב היית היום? | How hungry were you today? |
| medx_hunger_lo | בכלל לא | Not at all |
| medx_hunger_hi | הכי רעב שיש | As hungry as can be |
| medx_hunger_line | רעב השבוע: {a} בממוצע · בשבוע הראשון: {b} | Hunger this week: {a} on average · first week: {b} |
| medx_body_q | והגוף? | And your body? |
| medx_body_ok | בסדר | Fine |
| medx_body_hard | קשה לי היום | Today is hard |
| medx_what_feels | מה מרגיש? | What do you feel? |
| medx_today_protein | חלבון היום {a} / {b} ג׳ | Protein today {a} / {b} g |
| medx_today_water | שתייה היום {a} / {b} ל׳ | Water today {a} / {b} L |
| medx_helps_title | מה עוזר להרבה אנשים | What helps many people |
| medx_helps_text | ארוחות קטנות, חלבון קודם. לגימות מים לאורך היום. לאכול לאט ולעצור כשמרגישים מלא. | Small meals, protein first. Sips of water through the day. Eat slowly and stop when you feel full. |
| medx_helps_src | מקור: הייעוץ המשותף על תזונה ותרופות GLP-1, 2025 | Source: the 2025 joint advisory on nutrition and GLP-1 medicines |
| medx_passes_title | זה בדרך כלל עובר | It usually passes |
| medx_passes_text | במחקרים, בחילה הופיעה בעיקר בשבועות שאחרי שינוי מינון, ורובה הייתה קלה ועברה בתוך ימים. | In studies, nausea came mostly in the weeks after a dose change, and most of it was mild and passed within days. |
| medx_passes_src | מקור: Wharton ואחרים, 2022 | Source: Wharton et al., 2022 |
| medx_save | שמור | Save |
| medx_skip | דלג | Skip |
| medx_bar_feel | נשמר: רעב {n} | Saved: hunger {n} |

**„מתי לפנות לעזרה“** (`medx_help_*`). This is from the Medication Guides; it is the one place where „מיד“ is allowed.
- **Title:** „מתי לפנות לרופא, לפי העלון“ / "When to contact your doctor, per the leaflet"
- **Item:** „כאב בטן חזק שלא עובר, עם או בלי הקאות, לפעמים עד הגב“ / "Severe stomach pain that won't go away, with or without vomiting, sometimes to the back"
- **Item:** „הקאות או שלשול שלא מאפשרים לשתות, סחרחורת, מעט שתן“ / "Vomiting or diarrhoea that stops you drinking, dizziness, little urine"
- **Item:** „כאב בבטן העליונה, חום, הצהבה של העור או העיניים“ / "Upper stomach pain, fever, yellow skin or eyes"
- **Item:** „שינוי פתאומי בראייה“ / "A sudden change in vision"
- **Item:** „גוש בצוואר, צרידות או קושי לבלוע“ / "A lump in the neck, hoarseness or trouble swallowing"
- **Item:** „לפני ניתוח או הרדמה: לספר שאתה נוטל את התרופה“ / "Before surgery or sedation: tell them you take it"
- **Emergency:** „נפיחות בפנים, בשפתיים או בגרון, קושי לנשום, התעלפות: פנה מיד לעזרה · מד״א 101“ / "Swelling of the face, lips or throat, trouble breathing, fainting: get help right away · emergency 101"
- **`medx_help_dial`:** „חייג 101“ / "Dial 101" (`ACTION_DIAL`).

The en copy keeps 101 only for the Hebrew locale. For en, it uses „emergency services“ without a number (Kalil is Israeli-first; a locale-correct number list is out of scope). This is logged as assumed.

## I. Knowledge cards (`medx_learn_{1..7}_title/text/src`)
1. **„חלבון קודם“** / "Protein first"
   - he: „כשהתיאבון קטן, מתחילים את הארוחה מהחלבון. כך קל יותר להגיע ליעד גם בימים של מעט אוכל.“
   - en: "When appetite is small, start the meal with the protein. It makes the target easier on low-food days."
   - Source: the 2025 joint advisory.
2. **„ארוחות קטנות, כל 3–4 שעות“** / "Small meals, every 3–4 hours"
   - he: „ארוחה גדולה עלולה להכביד. כמה ארוחות קטנות מחזיקות יותר טוב.“
   - en: "A big meal can sit heavy. A few small meals often sit better."
   - Source: the 2025 joint advisory.
3. **„הבחילה מגיעה בגלים“** / "Nausea comes in waves"
   - he: „במחקרים, תופעות הבטן הופיעו בעיקר בשבועות שאחרי העלאת מינון, ורובן היו קלות ועברו בתוך ימים.“
   - en: "In studies, stomach side effects came mostly in the weeks after a dose increase, and most were mild and passed within days."
   - Source: Wharton et al., 2022.
4. **„אין בחילה? זה לא אומר שלא עובד“** / "No nausea? That doesn't mean it isn't working"
   - he: „במחקרים, הירידה במשקל הייתה דומה עם תופעות לוואי ובלעדיהן.“
   - en: "In studies, weight loss was similar with and without side effects."
   - Source: Wharton et al., 2022.
5. **„מחליפים מקום כל שבוע“** / "A new site each week"
   - he: „העלון ממליץ להחליף את מקום ההזרקה בכל זריקה. קליל מציע את הבא בסבב, ואתה בוחר.“
   - en: "The leaflet recommends a new site every injection. Kalil suggests the next one in turn; you choose."
   - Source: the Mounjaro / Wegovy Medication Guide.
6. **„עצירות היא ריצה ארוכה“** / "Constipation is a long run"
   - he: „היא נמשכת יותר מבחילה. סיבים, שתייה ותנועה עוזרים להרבה אנשים. אם זה לא משתפר, מדברים עם הרופא.“
   - en: "It lasts longer than nausea. Fibre, fluids and movement help many people. If it doesn't improve, talk to your doctor."
   - Source: NHS.
7. **„רעב שחוזר לקראת סוף השבוע“** / "Hunger coming back late in the week"
   - he: „הרבה אנשים מספרים על זה. זה לא סימן לשנות לבד את המועד: מדברים על זה עם הרופא.“
   - en: "Many people describe it. It isn't a reason to change the timing yourself: talk to your doctor about it."
   - Source: patient reports; the leaflet sets the timing.

**Sources in full,** for `docs/medication-method.md` and the About page:
- Mozaffarian D. et al., "Nutritional priorities to support GLP-1 therapy for obesity: a joint advisory from ACLM, ASN, OMA and TOS", 2025, PMC12125019.
- Wharton S. et al., "Gastrointestinal tolerability of once-weekly semaglutide 2.4 mg in adults with overweight or obesity, and the relationship between gastrointestinal adverse events and weight loss", Diabetes Obes Metab 2022;24:94–105.
- NHS medicines guidance (constipation).
- Lilly Mounjaro / Zepbound Medication Guide and US Prescribing Information §12.3.
- Novo Nordisk Wegovy Medication Guide and US Prescribing Information §12.3.

T720 re-opens each one and records the URL and the date checked.

| Key | he | en |
|---|---|---|
| medx_learn_title | ידע קצר | Short reads |
| medx_learn_sub | כרטיס אחד בכל פעם. החלק הצידה. | One card at a time. Swipe for more. |
| medx_learn_page | {i} מתוך {n} | {i} of {n} |
| medx_src | מקור: {src} | Source: {src} |

## J. Tools
| Key | he | en |
|---|---|---|
| medx_tools | כלים | Tools |
| medx_tools_sub | מה שלא צריך כל יום. | What you don't need every day. |
| medx_t_history | היסטוריית מנות | Dose history |
| medx_t_history_sub | {n} סומנו (plural) | {n} marked |
| medx_t_sites | מקומות הזרקה | Injection sites |
| medx_t_sites_sub | הסבב והשבוע שעבר | The rotation and last week |
| medx_t_symptoms | תסמינים | Symptoms |
| medx_t_symptoms_sub | 28 הימים האחרונים | The last 28 days |
| medx_t_hunger | רעב | Hunger |
| medx_t_hunger_sub | ממוצע לכל שבוע | Average per week |
| medx_t_tasks | משימות רפואיות | Medical tasks |
| medx_t_tasks_sub | בדיקות ותורים | Tests and appointments |
| medx_t_summary | סיכום לביקור אצל הרופא | Summary for a doctor's visit |
| medx_t_summary_sub | טקסט או PDF | Text or PDF |
| medx_t_meds | התרופות שלי | My medications |
| medx_t_meds_sub | שם, מינון, יום, שעה, הוראות | Name, dose, day, time, instructions |
| medx_t_reminders | תזכורות | Reminders |
| medx_t_reminders_sub | ערב לפני · בזמן · תזכורת חוזרת אחת | Evening before · on time · one follow-up |
| medx_rem_follow_info | אם לא סימנת, תגיע תזכורת אחת אחרי שעתיים, ולא אחרי 22:00 ולא בשעות השקטות. | If you haven't marked it, one more reminder comes 2 hours later, never after 22:00 or in quiet hours. |
| medx_hist_taken | נלקח | Taken |
| medx_hist_skipped | לא נלקח | Not taken |
| medx_hist_unmarked | לא סומן | Not marked |
| medx_hist_extra | נוספת | Extra |
| medx_end_q | לסיים את {name}? הרשומות נשמרות. | End {name}? Your records are kept. |
| medx_end_yes | סיים | End |
| medx_ended | הסתיימו | Ended |
| medx_mg_backfill | להחיל {mg} מ״ג גם על {n} הזריקות הקודמות שנרשמו כ„{dose}“? | Apply {mg} mg to the {n} earlier injections recorded as "{dose}" too? |

## K. Form
| Key | he | en |
|---|---|---|
| medx_form_step | שלב {i} מתוך 3 | Step {i} of 3 |
| medx_form_what | מה | What |
| medx_form_when | מתי | When |
| medx_form_dose | מינון והוראות | Dose and instructions |
| medx_form_next | המשך | Continue |
| medx_ingredient | חומר פעיל | Active ingredient |
| medx_ing_tirz | טירזפטייד | Tirzepatide |
| medx_ing_sema | סמגלוטייד | Semaglutide |
| medx_ing_other | אחר / לא יודע | Other / not sure |
| medx_eve_on | תזכורת בערב שלפני | Reminder the evening before |
| medx_dose_text | המינון כפי שנרשם לך | The dose as prescribed to you |
| medx_dose_mg | מספר במ״ג (לגרף ההערכה בלבד) | Number in mg (for the estimate chart only) |
| medx_instructions | ההוראות שלך (למשל מה לעשות כששוכחים) | Your instructions (for example, what to do if you forget a dose) |
| medx_limit | הגעת למקסימום | That's the maximum |
| medx_counter | {n}/{max} | {n}/{max} |

## L. Banned words (the `MedCopyTest` list; plan §7)
- **he:** חובה, אסור, דלג על, קח עוד, מנה כפולה, החמצת, פספסת, נמוך מדי, גבוה מדי, יעיל, לא יעיל, טיפולית.
- **en:** must, skip your, double, missed, too low, too high, effective, therapeutic.
- **The one exception:** §H, the „מתי לפנות לעזרה“ items, which quote the labels.
