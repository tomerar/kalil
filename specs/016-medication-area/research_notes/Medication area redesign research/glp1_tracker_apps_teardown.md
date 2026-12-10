# GLP-1 / injection tracker apps: screen-by-screen teardown (late 2026)

Scope: Shotsy, Glapp, Pep (GLP-1 Tracker: Pep, Shred Apps LLC), MeAgain, Lilly Health, plus Pokii, GlucoPal, JabKeeper, Apple Health Medications and a few smaller trackers that came up while searching.

Method and source caveats (read first):
- Research date: 2026-12-10. App Store listings were fetched directly. Dates without a year on those listings ("Nov 17", "Nov 20") are 2026, because the same version histories show 2025 dates written in full (e.g. "12/21/2025").
- Google Play pages came back truncated because they render with JavaScript. Reddit threads and YouTube walkthroughs did not show up in search. **No Play Store reviews, Reddit opinions or video walkthroughs were checked first-hand.** What we know about Android comes from developer sites and comparison articles.
- Most "best GLP-1 tracker" comparison pages are written by competitors: shotsyapp.com, meagain.com, jabkeeper.com, pepglp1.com, glucopal.com and gila.coach. Each one ranks itself first and describes rivals in a self-serving way. Where they disagree, the notes say so.
- No source gives a pixel-exact home-screen layout for any app. The home-screen content below comes from store descriptions, release notes and the developers' marketing pages, not from screenshots I could inspect.
- Several apps named in the brief were not found: "Injex", "PenPal", "Drop", "TrackShot" and "Glucose/GLP-1 Buddy". A "GLP Buddy" (iOS, launched April 2026, minimalist) is mentioned once by [Gila](https://gila.coach/learn/best-glp1-tracking-apps-compared-2026). No listing for the others came up. They are treated as not found, not as nonexistent.

---

## 1. First screen / home of each app: hero element and card order

### Takeaway
The leading apps put the **next dose** at the top of home: a countdown, the next-shot date and time, or a "due" banner, often with the next injection site. The **estimated medication-level curve** sits just below it or on its own chart screen. Shotsy's top area is called "Summary" and has an animated next-shot countdown gauge. Glapp's dashboard stacks next shot, level %, weight change, goal progress and current dose, and the user can reorder its sections. Pep's home is a "Today" screen showing what has been logged and what is next. Weight is never the hero in a dedicated GLP-1 tracker. MeAgain and Lilly Health are broader apps (food, community, education), and their home screens are not documented precisely.

### Cited Findings
**Shotsy** (iOS 18+, Mac, Vision Pro, Android; 4.8★ from about 36K US ratings)
- The top-level screen is named "Summary" and has a next-shot countdown. Release note 3.2.5: "Add smooth animation to the Summary screen next shot countdown". The same release fixed the "next shot countdown home screen widget gauge", which suggests the countdown is drawn as a gauge — [App Store CA](https://apps.apple.com/ca/app/id6499510249)
- With multiple medications, each schedule has its own next shot. 3.4.0/3.4.1: "Track each schedule's next shot in Summary, widgets, and reminders" — [App Store CA](https://apps.apple.com/ca/app/id6499510249); [App Store US](https://apps.apple.com/us/app/id6499510249)
- Widgets link straight into logging. 3.0.1: "allow widgets to link directly to Edit Shot screen". 3.4.1 added a free "Progress widget" for mini-goals — [App Store CA](https://apps.apple.com/ca/app/id6499510249)
- The estimated-level chart has a "Jump to today" button that is always shown (3.0.1). A later fix covered "Estimated Medication Levels and Results charts opening on older data, and Jump to today needing a second tap" (3.4.2). This implies two chart screens, *Estimated Medication Levels* and *Results* — [App Store CA](https://apps.apple.com/ca/app/id6499510249)
- There is a "Journey" screen alongside "Results" (3.3.3: "maintenance duration not matching between your Journey and Results"). "Maintenance Mode" activates "a new chart experience when you reach your goal weight" (3.0.0) — [App Store CA](https://apps.apple.com/ca/app/id6499510249)
- Shotsy's site says reviewers praise its "home-screen widgets and dose countdowns" — [Shotsy comparison (vendor)](https://shotsyapp.com/best-glp-1-tracker-apps/)
- A reviewer says: "I can see the level I'm at all the time" and uses it to see "which days I need to be more careful about what I eat or drink" — [App Store GB](https://apps.apple.com/gb/app/id6499510249)
- A reviewer notes a slow start: "when you open the app, it can take a bit before your data shows up" — [App Store US](https://apps.apple.com/us/app/id6499510249)

**Glapp** (iOS/watchOS/Android/web; 4.8★ from 1.2K ratings; launched 2026)
- Dashboard contents per glapp.io: next shot date and time, medication level shown as a percentage with its mg amount, weight change, goal progress with pounds remaining, a goal prediction date, and the current dose with its start date. The hero copy shows a percentage, not a curve. A countdown appears on a separate "shot phase" screen labelled "Shot phase 3 of 6" / "Peak effect" — [glapp.io](https://glapp.io)
- Home is "Customizable – hide or reorder sections". The "Next shot site" is shown on Home. The menstrual cycle is shown on Home when period tracking is on. A "customizable main screen" arrived in 1.1.17 (Jul 8). A "Progress tab with full-page chart cards" arrived in 1.1.55 (Nov 24) — [App Store](https://apps.apple.com/app/id6756984097)
- The level curve uses "a 7-day average [that] smooths weekly peaks and dips" — [App Store](https://apps.apple.com/app/id6756984097)
- Weight can be hidden (1.1.55: "weight-hiding") — [App Store](https://apps.apple.com/app/id6756984097)

**Pep — "GLP-1 Tracker: Pep"** (Shred Apps LLC; iOS/Mac/Android; 4.7★ from about 1K ratings)
- "The Today screen shows what you've logged and what's next". A calendar shows doses, weight, meals and symptoms together — [App Store](https://apps.apple.com/us/app/glp-1-tracker-pep/id6504788281)
- The website screenshot previews shot history, weight, water and quick logging — [pepglp1.com](https://pepglp1.com/)
- A reviewer wants "an at-a-glance look of what I still need to intake through the day" — [App Store](https://apps.apple.com/us/app/glp-1-tracker-pep/id6504788281)
- Naming confusion: "Pep: Peptide Tracker", "Pep AI" and "PepTrack" are separate peptide apps. Shotsy's comparison describes a "Pep" with a reconstitution calculator, a 75+ compound library and "no functional free tier" from $3.99/week. That description does not match the Shred Apps listing and probably refers to another "Pep" — [Shotsy comparison](https://shotsyapp.com/best-glp-1-tracker-apps/); [search results listing the separate apps](https://apps.apple.com/app/id6758924191)

**MeAgain** (Dots Future Technologies; iPhone and Android; 4.8★ from 43K ratings)
- The listing shows next-dose due, a "Medication widget", a "Daily Log" that collects everything, weekly goal cards (protein, fiber, water, steps, activity), streaks, insight cards and a "Journey card" — [App Store](https://apps.apple.com/app/id6744178534)
- The Capy (capybara AI) widget on the phone's home screen shows "daily protein, fiber, water, and activity goals at a glance" and is Premium. The website lists features in this order: GLP-1 Score, Log with Ease, Real Community, Meet Capy, Perfect Dose Day (the estimated level graph). This is the marketing order, not a confirmed home-screen order — [meagain.com](https://meagain.com/)
- Gila, a competitor, calls it "Gamification-heavy (the capybara widget is fun, not clinically meaningful)" — [Gila](https://gila.coach/learn/best-glp1-tracking-apps-compared-2026)

**Lilly Health** (Eli Lilly, built on the Welldoc platform; US adults 18+ only; 4.8★ from about 6K ratings)
- The listing's feature order is: Logbook ("Track medicines, activity, and more"), personalized support (education, insights, "timely notifications"), custom dosing alerts, trends and charts with custom time ranges to share with a provider, medicine support (savings card, dose tracking, updating the regimen when the doctor changes it), device connections, and Learn & explore (articles, recipes, guided movement videos). It covers Zepbound, Mounjaro and Foundayo (oral orforglipron) — [App Store](https://apps.apple.com/us/app/-/id6744534749)
- No source describes Lilly Health's home layout.

**Pokii** (Runpoint LLC; iOS; 4.7★ from 829 ratings)
- "Shot Day and Overdue banners show which medicine is due when multiple schedules exist" (3.3.0). "Paused or off-medication schedules replace the next-shot countdown, with an optional resume-date reminder" (2.6.0). The next-shot countdown is therefore the default hero, and a pause state replaces it — [App Store](https://apps.apple.com/us/app/id6746722120)
- Weight and projected GLP-1 levels are "charted side by side, with color coding by dose or medication" — [App Store](https://apps.apple.com/us/app/id6746722120)
- Gila describes Pokii as having an "attractive, anxiety-reducing design" — [Gila](https://gila.coach/learn/best-glp1-tracking-apps-compared-2026)

### Inferences
- Nearly every app uses the same top of home: **next dose (countdown or date) + next site → current dose → level → weight/goal**. Glapp's list of dashboard items is the clearest public evidence of that order. Shotsy's "Summary + countdown gauge + Jump to today chart" points the same way.
- Glapp's customizable, hideable home sections and weight-hiding answer the "too much on one screen" and "don't show me my weight" needs. This is a signal for an app built for one owner.
- When a medication is paused, a state message replaces the countdown (Pokii). That is a pattern worth copying instead of showing an overdue countdown that keeps growing.

### Gaps
- No screenshot-level card order was available for any app. Video walkthroughs and Reddit were not reachable through search.
- Android home layouts for Shotsy, MeAgain and Glapp were not documented. Google Play pages came back truncated.

---

## 2. Logging a dose: tap count, fields, early/late handling

### Takeaway
Every app markets "one-tap" logging. Shotsy, Pep and Pokii use exactly that phrase, and MeAgain and Glapp say "in seconds". The fields are dose (mg), date/time and injection site, with the site **pre-filled from a rotation**. Glapp adds the pen/vial used and deducts it from supply. How early and late doses are handled is barely documented. Shotsy schedules forward from "the date you want the next injection". It added a list to "Review past scheduled shots you haven't marked as taken". It also fixed a bug where an early shot on a schedule's first day was not counted. Pep ships a "missed-dose guide". No app was found that documents whether the whole schedule shifts after an early or late dose.

### Cited Findings
- Shotsy: "Log injections or daily pills with a single tap" — [App Store GB](https://apps.apple.com/gb/app/id6499510249). Its Mounjaro page says each injection is logged "with dose, time, and injection site". Users pick their sites and "Shotsy rotates through them automatically" — [shotsyapp.com/mounjaro-tracker](https://shotsyapp.com/mounjaro-tracker/)
- Shotsy rotation: "Keep your selected injection site when saving a shot, even outside your usual rotation" (3.4.1). Added "Stomach - Left Mid"/"Right Mid" (3.0.1). Added "explanatory text to injection site rotation list" (3.2.5) — [App Store CA](https://apps.apple.com/ca/app/id6499510249)
- Shotsy, early dose: "Fix a shot taken earlier on a new schedule's first day not counting toward that day's dose" (3.4.2). Missed or untaken doses: "Review past scheduled shots you haven't marked as taken" (3.4.0). It also removed the red app-icon badge for untaken shots — [App Store CA](https://apps.apple.com/ca/app/id6499510249); [App Store GB](https://apps.apple.com/gb/app/id6499510249)
- Shotsy schedule complaint: "a major update made the scheduling feel a bit glitchy and more complicated". Injections must be set "from the date you want the next injection" — [App Store GB reviews](https://apps.apple.com/gb/app/glp1-tracker-shotsy/id6499510249?see-all=reviews). 3.1.0 "Simplifies automatic schedule creation so the schedule behavior is more predictable". 3.2.0 added weekday scheduling — [App Store CA](https://apps.apple.com/ca/app/id6499510249)
- Shotsy release notes do not mention "every N days", late or missed-dose shifting — [App Store CA](https://apps.apple.com/ca/app/id6499510249)
- Glapp fields: medication and dose (e.g. "7.5 mg tirzepatide"), date and time, injection site (e.g. "left thigh"), vial used (e.g. "Vial #2"). The site is suggested "from your chosen plan". The dose volume is "automatically deduct[ed] from the selected vial". Dose calculators convert mg to units — [glapp.io](https://glapp.io). Schedules can use "fixed weekdays with individual times" (1.1.39) — [App Store](https://apps.apple.com/app/id6756984097)
- Pep: "One-tap logging for weekly shots and daily pills". Site rotation "tracks where the next shot goes". "Dose escalation tracking follows prescription step-ups". It includes a "missed-dose guide" for schedule disruptions — [App Store](https://apps.apple.com/us/app/glp-1-tracker-pep/id6504788281)
- MeAgain: logs each dose, "recording each site and how it felt", and shows "when the next dose is due". It adds a shot-day checklist and lets the user log a dose by telling Capy, then "tapping a card to confirm" — [App Store](https://apps.apple.com/app/id6744178534)
- Pokii: one-tap logging. Its "Shot scheduler" lets the user "simulate shots and adjust timing" and projects future levels — [App Store](https://apps.apple.com/us/app/id6746722120)
- Klick (small app): "two-tap logging from the app" — [search result summary of App Store listing](https://apps.apple.com/app/id6794609784). Simple GLP: logs a weekly shot in one tap from the iPhone, Apple Watch or a Home Screen widget — [App Store](https://apps.apple.com/app/id6770137909)
- Apple Health Medications (built-in baseline): records each dose as taken or skipped and cannot record the injection site — [JabKeeper comparison](https://jabkeeper.com/blog/best-glp-1-tracker-apps)
- Lilly Health: lets the user "update your regimen if your doctor changes it". An App Store reviewer asks it to "track injection location so I'm not forgetting and injecting the same spot as last week". This suggests Lilly Health had no site tracking at the time of that review — [App Store](https://apps.apple.com/us/app/-/id6744534749); [search summary](https://apps.apple.com/app/id6744534749)

### Inferences
- "One tap" in these apps most likely means: the scheduled dose, current time and next rotation site are pre-filled, and one confirm button saves. Editing any field adds taps. The Shotsy fix to "keep your selected site... outside your usual rotation" confirms that the site is pre-filled and can be overridden.
- Early or late handling looks like a weak spot across the category. Shotsy's own release notes show bugs around early doses and schedule predictability, and none of the apps document a clear rule such as "next due = logged time + 7 days" or "keep the weekday".

### Gaps
- No exact tap counts were verifiable. They are marketing claims only.
- No app documents whether logging a dose late or early moves later doses or keeps the weekday. The content of Pep's "missed-dose guide" was not visible.
- Pen-specific fields (pen strength, clicks left, pen ID) are documented only for Glapp, as supply tracking with pen support added in 1.1.17.

---

## 3. Linking medication to outcomes

### Takeaway
There are three main visual patterns: (1) a **half-life-based estimated level curve** (Shotsy, Glapp, Pep, MeAgain, Pokii), always labelled "an estimate"; (2) **weight grouped by dose step**, called "weight lost on each shot", "results by dosage" or "weight at each dose vs trial data" (Shotsy, Glapp); (3) **symptoms on the same timeline or calendar as doses** (Shotsy, Pep, MeAgain, GlucoPal). Glapp is the only app with structured **food-noise and hunger ratings** tied to dose performance.

### Cited Findings
- Shotsy level model: tirzepatide about 5-day half-life, semaglutide about 1 week. "The chart is an estimate for context, not a measurement." It can show several medications on one chart — [shotsyapp.com/mounjaro-tracker](https://shotsyapp.com/mounjaro-tracker/); [search summary of shotsyapp.com](https://shotsyapp.com/glp-1-tracker/)
- Shotsy shows weight trends "broken down by dose step", progress charts "by injection site and dosage", and a maintenance-mode weight-range chart — [shotsyapp.com/mounjaro-tracker](https://shotsyapp.com/mounjaro-tracker/); [shotsyapp.com comparison](https://shotsyapp.com/best-glp-1-tracker-apps/). Version 3.3.1 added "Dosage and injection-site stats" — [App Store US](https://apps.apple.com/us/app/id6499510249)
- A Shotsy reviewer says it "shows you how much weight you've lost on each shot and plots your weight loss in a graph" — [App Store GB reviews](https://apps.apple.com/gb/app/glp1-tracker-shotsy/id6499510249?see-all=reviews)
- Sources disagree on whether Shotsy's level chart is paid. JabKeeper says the estimated level chart is in Shotsy+ ($9.99/mo or $39.99/yr) — [JabKeeper](https://jabkeeper.com/blog/best-glp-1-tracker-apps). Search summaries of Shotsy's own site say the level chart is a Shotsy+ extra — [shotsyapp.com](https://shotsyapp.com/glp-1-tracker/). Gila says "Completely free — all features included, no paywalls" — [Gila](https://gila.coach/learn/best-glp1-tracking-apps-compared-2026). Contradiction not resolved. The App Store shows subscriptions at $9.99–$19.99 a month and $39.99–$59.99 a year — [App Store US](https://apps.apple.com/us/app/id6499510249)
- Glapp: "Weight at each dose compared with trial data and peers, plus a weekly report on what worked". Food noise and hunger are rated "to see how each dose performs" — [App Store](https://apps.apple.com/app/id6756984097). The appetite section rates hunger, food noise and cravings on a "five-level scale from absent to intense". Check-ins are shown "alongside injections, doses, weight, and estimated medication levels" — [glapp.io](https://glapp.io). Peer comparison filters by age and gender (1.1.37, 1.1.46) — [App Store](https://apps.apple.com/app/id6756984097)
- Glapp's estimated levels are free. Glapp Max ($4.99/wk, $9.99/mo, $39.99/yr) adds progress reports, milestones and predictions — [JabKeeper](https://jabkeeper.com/blog/best-glp-1-tracker-apps); [App Store](https://apps.apple.com/app/id6756984097)
- Pep: "Tapping the chart shows the level at a given time". The calendar "shows how symptoms line up with doses". Release 3.x made level estimates "rise after each dose and taper over time" — [App Store](https://apps.apple.com/us/app/glp-1-tracker-pep/id6504788281)
- MeAgain "Perfect Dose Day": estimated levels "from dose day to dose day", free, "an estimate based on your logs, not a blood test" — [meagain.com](https://meagain.com/). A reviewer says the medication estimate helped their doctor adjust a dose — [App Store](https://apps.apple.com/app/id6744178534)
- MeAgain tracks food noise and appetite changes as side effects, alongside 36 built-in side effects on a 0–10 scale — [meagain.com](https://meagain.com/). Counts differ between sources: 18 ([JabKeeper](https://jabkeeper.com/blog/best-glp-1-tracker-apps)) and 36 (MeAgain's own site).
- Pokii: weight and projected GLP-1 level are charted side by side, coloured by dose or medication. "Relative" check-ins rate side effects, mood and appetite against the last check-in rather than as numeric scores. "Cycle-Aware Weight" excludes period-related swings — [App Store](https://apps.apple.com/us/app/id6746722120)
- GlucoPal: a symptom-history widget tied to dose timing, a calendar view, and an injection-site rotation map. Gila calls its symptom timeline "genuinely unique" — [Gila](https://gila.coach/learn/best-glp1-tracking-apps-compared-2026). Shotsy's page says GlucoPal has "no side-effect correlation charts" — [Shotsy comparison](https://shotsyapp.com/best-glp-1-tracker-apps/)
- Lilly Health: "View charts and custom time ranges to share with a health care provider" — [App Store](https://apps.apple.com/us/app/-/id6744534749)
- Doctor reports: Shotsy PDF (doses, side effects, weight); Glapp PDF (weight, shots, side effects, estimated level; 3 free, unlimited with Max); MeAgain emailed PDF (free); Pokii customizable PDF — [Shotsy comparison](https://shotsyapp.com/best-glp-1-tracker-apps/); [Glapp App Store](https://apps.apple.com/app/id6756984097); [meagain.com](https://meagain.com/); [Pokii App Store](https://apps.apple.com/us/app/id6746722120)

### Inferences
- "Weight per dose step" is the outcome view reviewers mention most ("weight lost on each shot"). It suits the "is this dose working?" question better than a raw level curve.
- Pokii's "relative" check-ins (better, same or worse than last time) are the lowest-effort way to record appetite or food noise. Glapp's 5-level scale is the most structured.
- Every vendor labels the level curve an estimate. This is a consistent industry norm and fits a "never shows a medical number as fact" stance.

### Gaps
- No app was found with an explicit "side effects vs days since shot" aggregate chart, such as nausea averaged by day 1–7 of the cycle. Shotsy shows days since shot on the shot timeline and level chart only.
- No screenshots were available showing exactly how dose-escalation timelines are drawn (steps on the chart, coloured bands and so on). Pokii's colour coding by dose is the only described technique.

---

## 4. Post-shot hard days: check-ins, tips, side-effect timelines

### Takeaway
Glapp has the only structured model of the week after a shot: a **six-phase "shot cycle"** ("Shot phase 3 of 6", "Peak effect" 24–72 h after the shot) that predicts hunger, cravings and energy dips, plus a daily check-in. Other apps rely on a daily side-effect reminder (Glapp), a shot-day checklist (MeAgain), or the user reading their own calendar (Shotsy, Pep).

### Cited Findings
- Glapp shot phases "Predict hunger, cravings, and energy shifts around each shot". A countdown appears on the shot-phase screen, showing "Shot phase 3 of 6" and "Peak effect" (24–72 hours) — [App Store](https://apps.apple.com/app/id6756984097); [glapp.io](https://glapp.io). Glapp describes the model as activation, peak effect, then gradual fading, built from prescribing information and pharmacology studies — [Glapp blog](https://glapp.io/blog/how-long-does-mounjaro-zepbound-take-to-work/)
- Glapp offers an optional daily reminder to log side effects. The daily check-in covers side effects, cravings, mood, energy, bowel movements, sleep quality and period — [App Store](https://apps.apple.com/app/id6756984097)
- MeAgain: "shot-day checklist"; side effects such as "sulfur burps", reflux and constipation; a bowel log, mood and daily notes — [App Store](https://apps.apple.com/app/id6744178534)
- Shotsy shows no post-shot check-in. Its side-effects page explains that digestive effects "cluster during dose escalation". It gives a "what to log" table and says to contact the care team for "persistent vomiting, severe abdominal pain, or signs of dehydration". "Shotsy tracks and organizes; it never diagnoses." Patterns take "a few weeks of consistent logging" — [shotsyapp.com/glp-1-side-effects-tracker](https://shotsyapp.com/glp-1-side-effects-tracker/)
- Pokii: a "shot-day timer notifies you when it's time to warm up your medication" — [App Store](https://apps.apple.com/us/app/id6746722120)

### Inferences
- A phase label that names the time ("Day 2 — often the strongest day") can make hard days feel expected without asking the user for anything. Glapp's phase screen is the clearest example, but it shows predictions as if they were facts, which may not suit a calm app.

### Gaps
- No app was found that sends an automatic "how are you feeling?" check-in tied to day 1–2 after the shot, beyond Glapp's daily side-effect reminder.
- Glapp's six phase names were not found in any indexed source.

---

## 5. Education content: what, from whom, how presented

### Takeaway
Education differs sharply between apps. **Lilly Health** has pharma-authored articles, recipes and guided movement videos. **Glapp** has "Wisdom", AI Q&A citing trials and peer-reviewed papers, plus lifestyle tips citing ASN, ACLM and OMA guidelines. **MeAgain** has a clinician-led brand (CMO, RDN), a dietitian-built "GLP-1 Score" for foods, and community posts. **Shotsy and Pep** have almost no in-app education. Their education lives on their websites.

### Cited Findings
- Lilly Health: "Learn & explore: articles, healthy recipes, and guided movement videos"; "Personalized support: education, insights, and timely notifications"; savings-card information — [App Store](https://apps.apple.com/us/app/-/id6744534749). It is built by Welldoc ("educational resources and targeted support") — [Welldoc](https://www.welldoc.com/news/welldoc-works-with-lilly-launch-new-platform-for-lillys-incretin-therapies)
- Glapp "Wisdom" answers GLP-1 questions "using clinical trials and peer-reviewed research", with sample prompts such as whether constipation is normal at 2.5 mg. Lifestyle tips reference ASN, ACLM and OMA guidelines. Weekly reports compare progress with clinical-trial outcomes — [App Store](https://apps.apple.com/app/id6756984097); [glapp.io](https://glapp.io); [Shotsy comparison](https://shotsyapp.com/best-glp-1-tracker-apps/)
- MeAgain: Dr. Marsha Novick, MD (CMO, obesity medicine) and Erin Seprish, RDN (helped create the GLP-1 Score, which rates foods out of 100). Community content (food reviews, polls, stories) is user-generated, not clinician-reviewed. Capy "is not a healthcare provider" — [meagain.com](https://meagain.com/); [App Store](https://apps.apple.com/app/id6744178534). A reviewer says Capy "is the worst AI I've 'talked' to yet" and made BMI math errors — [App Store](https://apps.apple.com/app/id6744178534)
- Gila on Shotsy: "no education, habit tools, or community features" — [Gila](https://gila.coach/learn/best-glp1-tracking-apps-compared-2026). Pep's App Store description shows no educational content. Its site has guides and calculators — [App Store](https://apps.apple.com/us/app/glp-1-tracker-pep/id6504788281); [pepglp1.com](https://pepglp1.com/)

### Inferences
- The best-reviewed core trackers (Shotsy, Pep) do fine without in-app education. Education is a differentiator, not a must-have. Where it exists, its credibility comes from naming sources: trials, guidelines or named clinicians.

### Gaps
- No screenshots of how Lilly Health presents articles (feed, cards, lessons).

---

## 6. Reminders: timing, notification actions, tap destination, pills

### Takeaway
Reminder timing ranges from **"at shot time" to "up to 24 hours before"** (Glapp) or **day-before plus shot-day** (JabKeeper). The richest notification design is **Pokii's**: a Lock Screen reminder with **"+Shot" and "Snooze (15 minutes)"** buttons, a configurable Live Activity snooze, and one quiet follow-up "a few hours after... never later than 10 pm" that is cleared by logging. Shotsy widgets deep-link to the **Edit Shot** screen. For **daily pills**, apps switch to a morning reminder plus a **30-minute fasting countdown** (MeAgain, and Shotsy on iOS 26).

### Cited Findings
- Glapp: "Choose whether shot reminders arrive at shot time or up to 24 hours before" (configurable since 1.1.39). Also an optional daily side-effect reminder and refill reminders for supply — [App Store](https://apps.apple.com/app/id6756984097); [glapp.io](https://glapp.io)
- JabKeeper: reminders "the day before and on the day" — [JabKeeper](https://jabkeeper.com/blog/best-glp-1-tracker-apps)
- Apple Health Medications: will "send a follow-up reminder 30 minutes later if you haven't logged it" — [JabKeeper](https://jabkeeper.com/blog/best-glp-1-tracker-apps)
- Pokii: Lock Screen reminders with "+Shot" and "Snooze (15 minutes)" buttons (3.1.0). Live Activity snooze is configurable from 5 minutes to 1 hour. A quiet follow-up comes "a few hours after the Live Activity (never later than 10 pm)" if the shot is not logged, and logging clears it. The missed-reminder fix means the reminder "moves on to your next shot" (3.4.0). It also fixed a reminder that kept firing after a medicine was paused for maintenance (3.5.0). There is an "Evening Save Streak" reminder before midnight — [App Store](https://apps.apple.com/us/app/id6746722120)
- Shotsy: "countdowns, reminders, and next-dose notifications". "Improve dose reminder reliability when schedules change" (3.3.9). "Improves reminder permission prompts" (3.2.5). Widgets link "directly to Edit Shot screen" (3.0.1). Its FAQ says notifications follow the user's schedule and show the days left until the next injection — [App Store CA](https://apps.apple.com/ca/app/id6499510249); [shotsyapp.com/mounjaro-tracker](https://shotsyapp.com/mounjaro-tracker/)
- Shotsy pills: "support for tracking daily GLP-1 pills, including an automatic fasting time countdown timer (iOS 26 only)" (3.0.1), then Foundayo (orforglipron) support (3.2.5). Its comparison says pill support is iOS-only — [App Store CA](https://apps.apple.com/ca/app/id6499510249); [Shotsy comparison](https://shotsyapp.com/best-glp-1-tracker-apps/)
- MeAgain: "shot-day and daily morning pill reminders" and "a 30-minute timer for pills taken before breakfast". Capy "can set reminders" (2.5.0). A reviewer wants "separate dose reminders" — [App Store](https://apps.apple.com/app/id6744178534)
- Pep: customizable reminders for shots, pills, water, meals and weigh-ins — [pepglp1.com](https://pepglp1.com/)
- Klick: "one quiet reminder on shot day or dose day", plus a shot-day Live Activity — [App Store (search summary)](https://apps.apple.com/app/id6794609784)
- ShotLock: an optional mode locks distracting apps at shot time until the dose is logged, because "notifications were too easy to swipe away" — [App Store (search summary)](https://apps.apple.com/app/id6775583244)
- Lilly Health: "Customize alerts: Set dosing reminders"; "timely notifications" — [App Store](https://apps.apple.com/us/app/-/id6744534749)

### Inferences
- The best pattern found: one reminder at a time the user picks, a log action on the notification, one quiet follow-up with a curfew, logging clears everything, and the reminder moves to the next dose instead of nagging. This is Pokii's set, reported only through its release notes.
- For pills, the UI changes from a weekly countdown to a daily habit with a fasting timer, because oral semaglutide and similar pills need a wait before eating. Both Shotsy and MeAgain treat the 30-minute timer as part of the pill flow.

### Gaps
- No source confirms where a tap on the notification body lands for Shotsy, Glapp, Pep, MeAgain or Lilly. Shotsy documents only the widget → Edit Shot deep link.
- Android notification actions were not documented for any app. Pokii's buttons are iOS Lock Screen / Live Activity.

---

## 7. App store reviews: recurring praise and complaints

### Takeaway
Praise centres on **simplicity, widgets/countdowns, seeing the estimated level, weight per shot, and fast developer support**. Complaints cluster on **paywalls and trial confusion** (Pep, Shotsy, MeAgain billing), **scheduling glitches after updates** (Shotsy), **bugs and data that won't load after updates** (Lilly Health, Shotsy), a **weak AI companion and clunky food re-logging** (MeAgain), and **single-medication limits** (Glapp, since addressed). I found no review complaining of too many notifications, but the review sample visible to me was small.

### Cited Findings
**Praise**
- Shotsy: "I appreciate the regular updates and especially the widgets" ("Really Fantastic!") — [App Store US](https://apps.apple.com/us/app/id6499510249). "The interface is clean, intuitive, and incredibly easy to use" ("A must have"). "I like that it shows the estimated level in your system". "Exceptional customer support... resolved the issues" — [App Store GB reviews](https://apps.apple.com/gb/app/glp1-tracker-shotsy/id6499510249?see-all=reviews)
- Shotsy (UK free user): "there is absolutely no need to [pay] as I would not benefit from them" — [App Store GB](https://apps.apple.com/gb/app/id6499510249)
- Glapp: "It estimates how much medication is in my system". "I hope the app can continue to be free" — [App Store](https://apps.apple.com/app/id6756984097). On Trustpilot: "certainly the best FREE app available for GLP-1 tracking" and "the generated weekly reports are incredibly helpful" — [Trustpilot](https://ca.trustpilot.com/review/glapp.io)
- Pep: "this one by far is THE BEST out of those popular ones" — [App Store](https://apps.apple.com/us/app/glp-1-tracker-pep/id6504788281). "keeps me on track without overwhelming me" — [search summary of reviews](https://appshunter.io/ios/app/glp-1-tracker/id6504788281/reviews). "No more juggling several different apps" — [JustUseApp](https://justuseapp.com/en/app/6504788281/glp-1-tracker-pep/reviews)
- MeAgain: "Tracking food is really easy - barcode, voice, and amazingly accurate" — [App Store](https://apps.apple.com/app/id6744178534)
- Lilly Health: "I've been on Zepbound for two years now and have lost 95 pounds" — [App Store](https://apps.apple.com/us/app/-/id6744534749)
- Pokii: "functioning just as well if not better than the paid ones" — [App Store](https://apps.apple.com/us/app/id6746722120)

**Complaints**
- Paywall and trial: Pep, "Advertised a 7-day trial, but charged $40 immediately". The developer replied: "That's our fault for not making that clearer on our paywall" — [App Store](https://apps.apple.com/us/app/glp-1-tracker-pep/id6504788281). "it is a little pricey, 10 a month, or 40 a year" — [App Store](https://apps.apple.com/us/app/glp-1-tracker-pep/id6504788281). "the $50 price tag for a year is kind of wild to me" — [JustUseApp](https://justuseapp.com/en/app/6504788281/glp-1-tracker-pep/reviews). Shotsy: "as soon as I saw that after a one week trial I would have to pay, I had my usual reaction - nope" — [App Store US](https://apps.apple.com/us/app/id6499510249)
- MeAgain billing: an aggregator reports complaints about "charges after cancellation" and logouts. This is unverified and second-hand — [chrome-stats](https://chrome-stats.com/d/id6744178534)
- Scheduling: Shotsy, "a major update made the scheduling feel a bit glitchy and more complicated" — [App Store GB reviews](https://apps.apple.com/gb/app/glp1-tracker-shotsy/id6499510249?see-all=reviews). A search summary of other reviews mentions a user who "could only add a medication as an every day shot" — [App Store reviews (watch platform view)](https://apps.apple.com/us/app/shotsy-glp-1-tracker/id6499510249?see-all=reviews&platform=watch)
- Bugs and data: Lilly Health, "App crashes on launch everytime... my saved data (dosage logs, reminders) isn't loading". The developer's only answer was to call 1-800-LillyRx. Another review says "Mostly confused by updates... no longer clear how to save a meal" — [App Store](https://apps.apple.com/us/app/-/id6744534749). Shotsy: "the app was not retaining my weight data" (traced to the Apple Health import). "a couple of glitches after updates" — [App Store GB reviews](https://apps.apple.com/gb/app/glp1-tracker-shotsy/id6499510249?see-all=reviews). Pep: "I have to recreate my profile every time I use it" — [JustUseApp](https://justuseapp.com/en/app/6504788281/glp-1-tracker-pep/reviews)
- Clutter and findability: Pep, "the notetaking is not in the same spot of where I put my weight" — [JustUseApp](https://justuseapp.com/en/app/6504788281/glp-1-tracker-pep/reviews). MeAgain: food logging "super clunky sometimes" — [App Store](https://apps.apple.com/app/id6744178534)
- AI: MeAgain, "Capy is the worst AI I've 'talked' to yet" — [App Store](https://apps.apple.com/app/id6744178534)
- Single medication: Glapp, "track more than one medication" (the developer was working on it) — [App Store](https://apps.apple.com/app/id6756984097)
- Reminder reliability (from release notes, not reviews): Shotsy fixed "dose reminder reliability when schedules change". Pokii fixed missed shot reminders and reminders firing after a pause. An Android app, Dosio, notes "fixes in notification service for reliable reminders" — [App Store CA](https://apps.apple.com/ca/app/id6499510249); [Pokii](https://apps.apple.com/us/app/id6746722120); [Dosio (search summary)](https://play.google.com/store/apps/details?id=com.dosio)

### Inferences
- Reminder failures show up more often in developers' fix logs than in visible reviews. The likely failure modes are: the schedule changes, the medication is paused, or a dose is taken without being logged.
- In a category where the free tier is generous, paywall anger concerns **opaque trials** more than price.

### Gaps
- Reddit (r/Mounjaro, r/Zepbound) "best app" threads could not be retrieved, so community-level sentiment is missing.
- No Google Play reviews were retrieved, so complaints specific to Android (e.g. a "weaker Android experience" for Shotsy, mentioned only in a search summary) are unverified.
- I found no review complaining about too many notifications.

---

## 8. Privacy and on-device data claims

### Takeaway
The privacy labels split the apps cleanly. **Pokii: "Data Not Collected". Shotsy: no account on iPhone, on-device storage plus private iCloud, nothing "linked to you". GlucoPal and JabKeeper: no account.** **Glapp and Pep** need accounts and link some data. **MeAgain** lists data "used to track you". **Lilly Health** links nine categories to the user, including Sensitive Info and Surroundings, for purposes that include marketing.

### Cited Findings
- Shotsy: "data is stored on-device and synced via iCloud". The label lists Health & Fitness, User Content, Usage and Diagnostics as **not linked** to the user, with no tracking — [App Store US](https://apps.apple.com/us/app/id6499510249). There is no account on iPhone — [JabKeeper](https://jabkeeper.com/blog/best-glp-1-tracker-apps). Shotsy 3.4.1 expanded "automatic backups" — [App Store CA](https://apps.apple.com/ca/app/id6499510249)
- Pokii: "Data Not Collected" (developer-reported), with an iCloud backup — [App Store](https://apps.apple.com/us/app/id6746722120)
- Glapp: linked data is Health & Fitness, Name, Email, User ID and Product Interaction. "We never sell or monetize your health information". "encrypted syncing". It takes no pharma sponsorship — [App Store](https://apps.apple.com/app/id6756984097); [glapp.io](https://glapp.io)
- Pep: linked data is limited to User Content (photos). The website says health data is "never shared with advertisers or ad networks" and uses ATT for anonymous ad measurement — [App Store](https://apps.apple.com/us/app/glp-1-tracker-pep/id6504788281); [pepglp1.com](https://pepglp1.com/). JabKeeper says Pep lists Identifiers under "Data Used to Track You", which conflicts with the current listing — [JabKeeper](https://jabkeeper.com/blog/best-glp-1-tracker-apps)
- MeAgain: "Data used to track you: Identifiers, Usage Data". Linked data includes Health & Fitness, Purchases, Contact Info, User Content (photos, audio, messages), Search History and Sensitive Info, with advertising/marketing among the purposes. It says it "does not sell consumer health data" — [App Store](https://apps.apple.com/app/id6744178534); [meagain.com](https://meagain.com/)
- Lilly Health: linked data is Health & Fitness, Contact Info, User Content, Identifiers, Usage Data, Sensitive Info, Diagnostics, Surroundings and Other Data. Purposes include "Developer's advertising or marketing" — [App Store](https://apps.apple.com/us/app/-/id6744534749)
- GlucoPal: no account, syncs via the user's own iCloud, "no tracking and nothing linked to you". JabKeeper: no account, no sync, data on one iPhone. Phaze: has a "local-first storage option" — [JabKeeper](https://jabkeeper.com/blog/best-glp-1-tracker-apps); [MeAgain comparison](https://meagain.com/best-glp-1-tracker-apps)
- Velto and ShotFit: their developers state they do "not collect any data from this app" — [search summary of App Store listings](https://apps.apple.com/us/app/velto-glp-1-tracker/id6745454932)

### Inferences
- "No account, data on the device, nothing linked" is now a selling point in this category: Shotsy's App Store copy leads with it, and Gila praises its "privacy-first design". A local-first Android app can claim the same honestly.
- Apps with AI companions, community features or pharma backing (MeAgain, Lilly) collect the most data.

### Gaps
- Google Play "Data safety" sections were not retrievable for any app, so Android-side claims are unverified.
- All App Store privacy labels are developer-reported and "not verified by Apple".
