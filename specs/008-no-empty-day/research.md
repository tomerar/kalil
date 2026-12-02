# 008 — Research: "no day stays empty" (2026-12-02)

Owner, 2026-12-02: "הבעיה שלי זה להזין או לעקוב… היום אכלתי כבר ו[לא רשמתי]… יש לי קצת בעיות התמדה וגם להזין מה יכול
לעזור" — plus: save photos, look at what dietitians recommend. Status: **research only**; no spec yet.

## 1. What the evidence says
Sources were checked via abstracts/secondary summaries; items marked [unverified] could not be confirmed.

| Finding | Source |
|---|---|
| Self-monitoring is consistently associated with weight loss (dose unknown). | Burke, Wang & Sevick 2011, J Am Diet Assoc 111:92 — pubmed 21185970 |
| More self-monitoring ↔ more loss in 74 % of occurrences. | Patel, Wakayama & Bennett 2021 review — PMC8928602 |
| **How often** he logs predicts 5 %/10 % loss; **time spent does not** (fell ~8.6 min/day over 6 months). | Harvey et al. 2019 "Log often, lose more", Obesity 27:380 — pubmed 30801989 |
| Frequency helps only when **consistent** week to week (≈ ≥ 3 logged days/week). | Peterson et al. 2014, Obesity — PMC4149603 |
| "Consistent tracker" = ≥ 6/7 days in ≥ 75 % of weeks; only ¼ reach it; 2.1 kg more loss, 54 % vs 15 % reach 5 %. | Patel, Brooks & Bennett 2020, J Behav Med — pubmed 31396820 |
| Weight + diet tracked together from the start: 5.3 logged days/week vs 2.9 (diet only). | Patel et al. 2019 GoalTracker RCT, JMIR mHealth e12209 |
| **Simplified logging** (high-calorie foods only): logged 97 % of days vs 49 % for full logging, **same weight loss**. | Patel et al. 2022, JMIR Formative e42191 |
| Lower friction → more logging (app 3.4 days/week, web 2.1, paper 1.6). | Turner-McGrievy et al. 2013, JAMIA — PMC3628067 |
| Photo users logged 6.1 more days and stayed 3.5 days longer (self-selection likely). | JMIR mHealth 2019 e11917 |
| A photo **before eating** makes people pause and choose ("think twice"). | Zepeda & Deal 2008, Int J Consumer Studies 32:692 |
| Hand/finger portion estimates: 80 % of foods within 25 % of true weight (vs 29 % household measures). | Gibson et al. 2016, J Nutr Sci — PMC4976119 |
| Missing one day does not harm habit formation; median 66 days (18–254) to form a habit. | Lally et al. 2010, Eur J Soc Psychol |
| "What the hell" effect: dieters who feel the day is "blown" eat more (real-world size debated). | Herman & Mack 1975; Polivy & Herman; 2024 review s12966-024-01566-x |
| Self-compassion after a "diet-breaking" snack reduced overeating. | Adams & Leary 2007, J Soc Clin Psychol 26:1120 |
| If-then plans ("after dinner I log the day"): d≈0.3–0.5 (later meta-analyses smaller). | Adriaanse et al. 2011, Appetite |
| Short sleep → **+385 kcal/day** intake. | Al Khatib et al. 2017, Eur J Clin Nutr |
| Daily or weekly self-weighing helps without harm. | Zheng et al. 2016; Madigan et al. 2015 |

**Takeaway:** what matters is **how many days have any entry, steadily week to week** — not how detailed the entries are.
Approximate logging counts. Friction and guilt are the enemies.

## 2. How the leading apps handle missed days and low effort
- **MacroFactor:** day states fasted (0 kcal) / partial (excluded from the algorithm) / unlogged (skipped, never zero);
  logging earlier days carries no penalty.
- **MyFitnessPal:** "Complete this entry"; the streak needs one item a day; a minimum-kcal gate on completion (users hate it).
- **Yazio:** automatic streak freeze. **MyNetDiary:** up to 2 freezes; logging yesterday today saves the streak; "Mark day
  complete". **Cronometer:** "Mark day complete" [forum]. **Lose It!:** "Done logging" streak [freeze unverified].
- **See How You Eat:** photo diary, no calories, 2 taps, day-at-a-glance, meal reminders.
- **Ate:** photo-only mindful journal, ~3 taps from the lock screen, "what and why" reflection.

## 3. What Kalil already has (code audit, 2026-12-02)
- Photos: `food_entry.photoPath`, `PhotoStore` (≤ 300 KB JPEG under `files/photos/yyyy/MM/`), photos mirrored to the
  backup folder (`BackupService` R07, keep-days), `AiStatus.PENDING` + a "pending" badge (`EntryRow.kt:62`). → "snap now,
  detail later" needs **no schema change**.
- Forgiving streak (`TodayHeader.kt` LoggingStreak: one free miss per 7 days; an empty today never breaks it).
- Days logged per week: only inside the weekly summary card (`WeeklySummaryCard.kt:45`).
- Off-schedule eating insights (`InsightStats`: busiest hour, top reason, after 21:00 share) — shown, not acted on.
- Protein target (1.6 g/kg goal weight); weight chart with ranges; Health Connect steps/workouts.
- Missing: an evening "close the day", rough-size logging, explicit fasted/partial day states, backfill nudge for
  yesterday, waist and progress photos, sleep context, a visible consistency measure.

## 4. Ranked recommendations (evidence → Kalil)
1. **Close the day in the evening** (anchor time, from the notification): empty meals → „כמו בדרך כלל“ / „בערך: קל ·
   רגיל · כבד“ / „לא אכלתי“. (if-then plans, MFP/MyNetDiary completion, frequency > detail)
2. **Snap now, detail later**: one-tap photo in Kalil → a pending entry in the right meal; the evening asks to finish
   all pending photos in one Claude round. (photo logging, Zepeda pause)
3. **Rough size counts**: „ארוחה קלה / רגילה / כבדה“ from his own averages per meal. (Patel 2022 simplified, Gibson)
4. **Day states**: a day can be complete, partial or fasted; an unknown day never counts as 0 in trend/target math.
   (MacroFactor) — the only item that may need a data change.
5. **Yesterday is still open** in the morning; logging yesterday counts. (MyNetDiary, MacroFactor)
6. **Consistency, not a fragile streak**: "5/7 days this week" on Today and Progress, weeks with ≥ 4 days. (Peterson,
   Patel 2020, Lally)
7. **Kind lapse copy** after a big or missed day. (Adams & Leary; what-the-hell effect)
8. Later: sleep from Health Connect as craving context; waist + progress photos; proactive snack nudge.

## 5. Don't
Guilt copy, streaks that reset to 0, a minimum-kcal gate on "complete", counting a blank day as 0 kcal, demanding detail
up front, more reminders without feedback.
