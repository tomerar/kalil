# Showing whether the medication is working, without medical claims or discouragement

Scope: how a phone app can show the link between a weekly GLP-1/GIP injection (or a daily pill) and the user's own outcomes:
- weight trend by dose period;
- appetite and "food noise";
- side effects by day since the shot;
- protein on low-appetite days;
- adherence.

Researched 2026-12-10. Markers:
- **[unverified]** means the claim comes from background knowledge or a non-primary source and was not checked in this pass.
- **[my inference]** means design reasoning, not evidence.

The pass ran to about 16 searches and fetches, so some primary figures (the STEP-1 and SURMOUNT-1 time-course plots, the CoEQ validation paper) were not opened. They are listed under Gaps.

## 1. Which visualisations do GLP-1 trackers and prototypes use, and which are sound? (including estimated drug-level curves)

### Takeaway
Commercial trackers have converged on four views:
- an estimated "medication level" curve;
- weight progress split by dose;
- side-effect logs tied to doses;
- injection-site history.

None of them publishes its method. Weight by dose period and side effects by day since the shot are sound as **descriptive** views of the user's own data. An estimated drug-level curve is a population pharmacokinetic (PK) model presented as if it were personal. It invites dosing decisions and does not fit an app that must not give dosing advice.

### Cited findings

**Shotsy**
- The App Store listing says its charts "show how medication levels change over time" and are "based on peer-reviewed clinical data". It covers semaglutide (Ozempic, Wegovy, Wegovy Pill, Rybelsus), tirzepatide (Mounjaro, Zepbound), liraglutide and dulaglutide. — [Shotsy App Store listing](https://apps.apple.com/us/app/-/id6499510249)
- User reviews quoted in the listing describe using the estimate to see "how much of the medication was in my body" while **re-titrating after side effects**. Users act on the curve when making dose-related decisions. — [Shotsy App Store listing](https://apps.apple.com/us/app/-/id6499510249)
- Release notes mention "fixes to estimated medication level charts for edge cases". The model is not described. — [Shotsy App Store listing](https://apps.apple.com/us/app/-/id6499510249)
- Shotsy's website shows the estimate only on a "Summary screen showing estimated medication levels and next dose". It gives no half-life or model and no disclaimer specific to the estimate.
  - The general disclaimer reads: "Shotsy does not provide medical advice, diagnosis, or treatment. Always consult your healthcare provider before making any medical decisions."
  - Side-effect entries can be linked to doses, sites, nutrition or hydration "to spot patterns between doses".
  - The app offers a PDF export for the care team. — [shotsyapp.com](https://shotsyapp.com/)

**Glapp**
- Claims "weight loss progress at every dosage" and to "analyze the effectiveness of each dose by tracking food noise and hunger levels". — [Glapp App Store listing](https://apps.apple.com/app/id6756984097)
- Its website adds a weekly report with "weight change by dose" and shot-site charts.
- It also offers a goal prediction "using your historical weight-loss pace and dosage history". — [glapp.io](https://glapp.io/)
- These are the company's own claims. No method is published.

**Pharmacokinetic facts behind any level curve**
- Tirzepatide's elimination half-life is about 5 days, according to Lilly Medical citing the prescribing information. — [Lilly Medical: half-life of Mounjaro](https://medical.lilly.com/us/products/answers/what-is-the-half-life-of-mounjaro-tirzepatide-311137)
- Semaglutide is listed at about 168 h (7 days). **[unverified: not a label source]** — [Drugs.com comparison](https://drugs.com/compare/mounjaro-vs-semaglutide)
- Steady state after about 4–5 weeks of weekly dosing was **not confirmed** in this pass. — (no source; see Gaps)

**Timing of side effects**
- GI adverse events cluster at **initiation and during titration** and tend to settle once the maintenance dose is reached. This comes from a post hoc analysis of LEADER, STEP 2, SUSTAIN-6 and PIONEER 6. — [PMC10834386](https://pmc.ncbi.nlm.nih.gov/articles/PMC10834386)
- No source found here gives a peak at a specific number of days after an injection. — (see Gaps)
- A 2026 Frontiers review estimates that about 60–70 % of patients reach the full dose with little GI upset and 30–40 % struggle during escalation. — [Frontiers in Endocrinology 2026](https://public-pages-files-2025.frontiersin.org/journals/endocrinology/articles/10.3389/fendo.2026.1788698/xml)
- If side effects appear, clinicians may slow escalation or hold the current dose longer. That decision is clinical, not the app's. — [Cleveland Clinic](https://health.clevelandclinic.org/how-to-manage-glp-1-side-effects)

**Weight trajectory by dose (SURMOUNT-1, 72 weeks)**
- Mean change was −15.0 % on 5 mg, −19.5 % on 10 mg and −20.9 % on 15 mg, against −3.1 % on placebo. — [Healio on Jastreboff et al., NEJM 2022](https://www.healio.com/news/endocrinology/20220707/weekly-tirzepatide-confers-substantial-weight-loss-in-obesity-without-diabetes-surmount1)
- These are randomised **fixed-dose arms**. They are not the same as one person stepping through doses (see section 2).

### Inferences
**Estimated drug-level curve [my inference]**
- The curve is a population model drawn as one person's line, which is false precision. Absorption varies by person and injection site, and the user has no measurement to check it against. No app found discloses its model or confidence band.
- Users already read it as a guide for re-titrating and timing. For an app bound by "no dosing advice", that is the main risk. A visible "level" trough invites "should I inject earlier or take more?"
- It also conflicts with Kalil's rule that every derived number shows how it was computed. Showing the method honestly would mean "population half-life about 5 days, not your body". That honest version undermines the chart's own premise.
- **Recommendation:** do not show a drug-level curve.
  - If anything at all, use a neutral **"day N of 7 since your shot"** position marker, which is a fact the app knows.

**Sound views (descriptive, from the user's own data)**
- (a) The weight trend with **dose-period bands** or background shading. Label it "while on 2.5 mg" and avoid "because of".
- (b) A **side-effect strip by day since the shot** (day 1…7). Keep it as counts, not rates, and only after several weeks of entries.
- (c) A **"week N of treatment" timeline** with markers for dose changes.
- (d) **Adherence** as a simple week row: one cell per week, marked taken, taken late or not recorded.
- (e) **Protein on low-appetite days**, shown as the user's own days set against their own protein target, with no causal language.

**Results-by-dose stats** (Glapp's "effectiveness of each dose")
- These are the riskiest of the descriptive views because they invite cross-dose comparison that is confounded by time (see section 2).
- Prefer showing periods on one time axis over a bar chart that ranks doses.

### Gaps
- None of Shotsy, Glapp, Pep or similar apps publishes the PK model, its parameters or a validation. Their actual chart UI was not seen, because the listings give text only.
- No peer-reviewed study was found that evaluates any consumer GLP-1 tracker's visualisations, and no research prototype was found.
- No source was found on a day-since-injection pattern of nausea or appetite within the weekly cycle. Patient anecdote says symptoms peak in the first 1–3 days after the shot **[unverified]**. The app should let the user's own data show this rather than assert it.
- The time to steady state and the semaglutide label half-life were not confirmed from labels.

## 2. Pitfalls and how to reduce each one

### Takeaway
The five named risks are real and partly evidenced:
- false causality;
- plateau discouragement;
- small-data noise;
- comparing to trial averages;
- fear of regain.

The strongest evidence concerns how negative or unclear weight feedback drives people to stop self-monitoring. The plateau and late-responder data from the trials give honest, kind context. All fixes favour descriptive wording, wider time windows, the user's own baseline over population figures, and showing no number when data is thin.

### Cited findings
**Self-weighing, negative feedback and drop-off**
- Weighing more often was linked to better outcomes in about 10,000 free-living smart-scale users. Weight rose during breaks from weighing. — [Vuorinen et al., JMIR 2021](https://jmir.org/2021/6/e25529)
- Weight rose in the period **before** people stopped weighing. The authors suggest that "difficulties with making use of negative weight feedback" and negative emotions such as shame lead to stopping. — [Frie et al., JMIR 2020](https://www.jmir.org/2020/3/e15790/)
- In one weight-loss trial, adherence to self-weighing fell from about 70 % in week 1 to about 20 % at week 70 (cited within the JMIR self-weighing literature). — [Frie et al., JMIR 2020](https://www.jmir.org/2020/3/e15790/)

**Plateaus are the norm on GLP-1 treatment**
- In SURMOUNT-1, by week 72 about 88–90 % of participants in every BMI category had reached a weight plateau. A plateau was defined as less than 5 % change over a 12-week interval and all later intervals.
- Higher doses, younger age and female sex were linked to a **later** plateau. — [Horn et al., Clinical Obesity (PMC12326891)](https://pmc.ncbi.nlm.nih.gov/articles/PMC12326891/); [GWU record](https://hsrc.himmelfarb.gwu.edu/gwhpubs/6377)

**Slow starters usually catch up**
- In SURMOUNT-1, 18 % (278) were "late responders" with less than 5 % loss at week 12.
- Of these, 70 % reached ≥5 % by week 24 and 90 % by week 72. Their mean time to 5 % was 24.8 ± 12.7 weeks.
- At week 72, 29 % of the late responders were at 10–15 % and 3 % were at ≥30 %. — [PubMed 40677091, Diabetes Obes Metab 2025;27(9):5064–5071](https://pubmed.ncbi.nlm.nih.gov/40677091/); [Healio](https://www.healio.com/news/endocrinology/20240611/most-slow-responders-to-tirzepatide-achieve-5-or-greater-weight-reduction-at-72-weeks)
- About 1.8 % lost less than 5 % at week 72 (AACE 2024 presentation). — [Healio](https://www.healio.com/news/endocrinology/20240611/most-slow-responders-to-tirzepatide-achieve-5-or-greater-weight-reduction-at-72-weeks)

**Trial averages are group means of fixed-dose arms under trial conditions**
- STEP-1 reported −14.9 % at week 68 against −2.4 % on placebo. The spread was wide:
  - 86.4 % reached ≥5 %;
  - 69.1 % reached ≥10 %;
  - 50.5 % reached ≥15 %.
- About half of participants were therefore below the "headline" range. — [Wilding et al., NEJM 2021 (PubMed 33567185)](https://pubmed.ncbi.nlm.nih.gov/33567185/)

**Regain after stopping is documented**
- One year after semaglutide was withdrawn in the STEP-1 extension, participants regained about two-thirds of the prior loss, and cardiometabolic gains reverted toward baseline. — [Wilding et al., Diabetes Obes Metab 2022](https://discovery.ucl.ac.uk/id/eprint/10149199/1/Diabetes%20Obesity%20Metabolism%20-%202022%20-%20Wilding%20-%20Weight%20regain%20and%20cardiometabolic%20effects%20after%20withdrawal%20of%20semaglutide%20.pdf)

**Trend detection on noisy data fails in real products**
- Apple Health "Trends" fits a **step function** ("you used to average X, now Y").
- A critique shows it flagging noise as a trend. It also shows inconsistent handling of the partial current week, with a trend value higher than almost every weekly average it covers, and inconsistent thresholds between metrics. — [leancrew, "Apple Health trends", 2024](https://leancrew.com/all-this/2024/11/apple-health-trends/)

### Inferences (mitigations) [my inference unless cited]

**1. False causality** (the weight change is credited to a dose step)
- Dose steps are confounded with time on treatment. Weight loss slows naturally as it goes on, so a later, higher dose will often show a *slower* rate. Dose escalation also usually comes on a fixed schedule, not as a response.
- Mitigations:
  - Show dose **periods as context bands** on the single weight trend.
  - Never show a "kg per mg" or "dose effectiveness" ranking.
  - Copy says "while on 5 mg: −1.2 kg over 4 weeks" and never "5 mg caused".
  - Add a one-line "how this is computed" note saying that other things changed at the same time (food, activity, season). This fits Kalil's "every number shows how it was made" rule.

**2. Plateau discouragement**
- Prepare the user before it happens. Make the norm part of the copy: in SURMOUNT-1 roughly 9 in 10 people reached a plateau, and slow starters often caught up.
- On a plateau, move the focus to what the user can still see:
  - protein days hit;
  - food noise lower than at the start;
  - adherence streak;
  - clothes or measurements, if logged.
- Never colour a flat trend red.
- This follows Frie et al.: unclear or negative feedback predicts dropping out.

**3. Small-data noise**
- Require minimum data before any per-period number appears, for example:
  - at least 2 weeks in a dose period;
  - at least 4 weigh-ins in it;
  - the existing smoothed trend, not raw weights.
- Below that, show "too little data yet" (this matches Kalil's existing rule).
- Prefer a fitted slope or the smoothed trend over step-function "trend" claims, given the Apple Health critique.

**4. Comparing to trial averages**
- Do not show "SURMOUNT patients lost X %" beside the user's line, and never as a target line.
- If trial context is shown at all, put it in an "about" or "how Kalil reads this" sheet. Give it as a **range**, not a mean (for example, "in STEP-1 about 1 in 2 people lost 15 % or more after 68 weeks; many lost less"), and note the trial conditions.
- Keep the user compared only with their own baseline.

**5. Fear of regain**
- The regain data is real. Do not hide it in the education copy, but do not show it as a forecast either.
- In the app, do not draw projections past the end of treatment.
- If treatment is marked as ended (Kalil already has „סיום טיפול“), the chart simply continues with the same calm trend and a "treatment ended" marker. There are no warning colours.
- Point the user to protein, activity and the clinician conversation (the existing visit summary).

**Behaviour-change framing (background, not verified in this pass)**
- Michie's BCT taxonomy lists "feedback on behaviour" and "feedback on outcomes" as separate techniques. **[unverified]**
- Self-efficacy (Bandura) grows through mastery experiences. **[unverified]**
- Together these argue for giving feedback on **behaviours the user controls**, such as:
  - dose taken;
  - protein hit;
  - walking.
- These should carry at least equal weight to the outcome (weight), which the user only partly controls.

### Gaps
- No study was found that directly tests whether a smoothed or trend display (versus raw daily weights) reduces discouragement or drop-off. The evidence is indirect (Frie 2020).
- No study was found on how GLP-1 users react to seeing trial-average comparisons in an app.
- The original Michie BCTTv1 and Bandura sources were not fetched in this pass.

## 3. Simple validated appetite and food-noise measures

### Takeaway
- **Food noise:** the 5-item Food Noise Questionnaire (FNQ, Obesity 2025) is the best-validated measure. It uses a **2-week** recall, which suits a fortnightly check-in.
  - Its sensitivity to change on GLP-1 treatment has not been tested.
  - No cut-offs exist.
  - A Hebrew translation is posted, but Pennington has not validated it.
- **Daily hunger:** the most defensible single question is a 0–10 or 0–100 hunger rating modelled on the VAS hunger item. It is reliable for within-person change, but its reproducibility is only moderate.
- **Craving and control of eating:** the CoEQ (19 items) is the trial instrument (STEP 5) but is too long for daily use.

### Cited findings

**FNQ (Diktas et al., Obesity 2025;33(2):289–297)**
- Exact items, each scored 0 (strongly disagree) to 4 (strongly agree), total 0–20, recall "the past 2 weeks":
  1. "I find myself constantly thinking about food throughout the day"
  2. "My thoughts about food feel uncontrollable"
  3. "I spend too much time thinking about food"
  4. "My thoughts about food have negative effects on me and/or my life"
  5. "My thoughts about food distract me from what I need to do"
  — [Diktas et al., PMC11774004](https://pmc.ncbi.nlm.nih.gov/articles/PMC11774004/)
- Reliability: α = 0.93; test–retest r = 0.79 over about 7 days (n = 137).
- Factor structure: one factor, loadings 0.72–0.89.
- Convergent validity: r = 0.79 with the Food Preoccupation Questionnaire frequency subscale and r = 0.87 with the FCQ-T preoccupation subscale. — [PMC11774004](https://pmc.ncbi.nlm.nih.gov/articles/PMC11774004/)
- Limits:
  - Sample of 400 US adults with mean BMI 31; **people on anti-obesity medication were excluded**.
  - No clinically meaningful cut-points.
  - Sensitivity to change during treatment was not assessed.
  - No single-item version was discussed. — [PMC11774004](https://pmc.ncbi.nlm.nih.gov/articles/PMC11774004/)
- Pennington Biomedical hosts a scoring guide and translations, including **Hebrew**, but states that the translations are not validated by Pennington. — [PBRC FNQ hub](https://www.pbrc.edu/research-and-faculty/research-programs/Clinical-Science-Labs/food-noise-questionnaire/); [Hebrew PDF](https://www.pbrc.edu/research-and-faculty/research-programs/Clinical-Science-Labs/food-noise-questionnaire/files/hebrew.pdf); [scoring guide](https://www.pbrc.edu/research-and-faculty/research-programs/Clinical-Science-Labs/food-noise-questionnaire/files/fnq-scoringguide.pdf)

**RAID-FN (an alternative food-noise scale)**
- It has a 23-item long form and a 7-item short form (α 0.90, test–retest r 0.89).
- It correlates ρ 0.79 with food cravings and ρ 0.68 with food-cue responsivity.
- It was **funded by Ro** (a GLP-1 telehealth company). The Appetite publication is claimed but was not confirmed here. **[unverified]** — [Ro: RAID-FN](https://ro.co/news/raid-fn/)

**CoEQ in GLP-1 trials (STEP 5)**
- The 19-item CoEQ was given at weeks 0, 20, 52 and 104 in a subgroup. It has four domains: craving control, positive mood, craving for sweet and craving for savoury.
- Semaglutide 2.4 mg improved control of eating, and better craving scores tracked weight reduction through week 104.
- p-values were not corrected for multiplicity. — [Wharton et al., STEP 5 CoEQ, PubMed 36655300](https://pubmed.ncbi.nlm.nih.gov/36655300/); [UCL full text](https://discovery.ucl.ac.uk/id/eprint/10164539/1/Batterham_Obesity%20-%202023%20.pdf)

**VAS hunger (Flint et al., Int J Obes 2000;24:38–48)**
- Tested in 55 men.
- Repeatability coefficients ranged from 20 to 61 mm and were better for fasting and peak/nadir values than for 4.5 h means.
- In a paired design, 18 subjects detected a 10 mm difference in fasting ratings.
- 4.5 h mean ratings correlated r ≈ 0.50–0.53 with later energy intake.
- Desire-for-specific-food items were less reproducible. — [Flint et al. 2000 (Nature PDF)](https://www.nature.com/articles/0801083.pdf); [NCI ADOPT: Hunger and Satiety VAS](https://cancercontrol.cancer.gov/brp/research/group-evaluated-measures/adopt/hunger-and-satiety)

### Inferences [my inference]
**Simplest valid options**
- **Daily (optional, one tap):** "How hungry were you today?" on a 0–10 scale or 5 faces, modelled on the VAS hunger item. Use it only for the user's own trend over weeks.
  - Do not read single days. Repeatability is wide (20–61 mm on a 100 mm scale).
  - Show a 7-day median at most.
- **Fortnightly (optional, about 30 s):** the full 5-item FNQ, which is designed for a 2-week window. Show the total 0–20 as the user's own line over time, with no cut-off colours, because none are validated.
- **Single "food noise" item:** if one is wanted, FNQ item 1 or item 3 used alone is **not validated** as a single item. Label it as a personal check-in, not "your food noise score".
- **Hebrew:** use the Pennington-posted Hebrew FNQ text and disclose that it is an unvalidated translation (in the "how this is computed" sheet). Do not invent new wording.

**Ties to the other views**
- Pair hunger ratings with protein. On days rated "low appetite", show whether protein reached the target, to support "protein first" (already in 009 FR-RX).
- Do not treat lower hunger as proof that the drug "works". Hunger also falls with routine, season and so on.

### Gaps
- The original CoEQ validation (Dalton et al., about 2015) was not fetched, so its psychometrics are unconfirmed here.
- No validated **single-item** food-noise measure was found.
- No study was found of FNQ change scores in GLP-1 users, as of this pass.
- FNQ licensing and terms of use for embedding in an app were not checked.
- No study of daily phone-based (ecological momentary) hunger ratings in GLP-1 users was found in this pass.

## 4. Framing "is it working?" kindly and honestly, with trial timelines as context only

### Takeaway
The honest answer to "is it working?" for one person is the user's own trend plus behaviours, set against their own start. Trial timelines give useful **reassurance**, but only as ranges and only in an explanatory layer, never as a target or "you should be at X by week N":
- slow starters mostly catch up;
- plateaus are near-universal;
- escalation takes about 16–20 weeks.

### Cited findings
**Escalation length**
- STEP-1 reached the 2.4 mg maintenance dose by week 16. — [Wilding et al., NEJM 2021 (PMC8089593)](https://pmc.ncbi.nlm.nih.gov/articles/PMC8089593)
- Typical escalation steps are about 4 weeks apart. **[secondary source]** — [Optum Perks](https://perks.optum.com/blog/glp-1-gi-side-effects)

**Early weeks**
- 18 % of SURMOUNT-1 participants had less than 5 % loss at week 12. 90 % of them reached ≥5 % by week 72, at a mean of about 25 weeks. — [PubMed 40677091](https://pubmed.ncbi.nlm.nih.gov/40677091/)

**Plateau**
- About 88–90 % of participants plateaued by week 72, and higher doses plateaued later. — [PMC12326891](https://pmc.ncbi.nlm.nih.gov/articles/PMC12326891/)

**Spread of outcomes**
- In STEP-1 at week 68, 86.4 % reached ≥5 % loss, 69.1 % reached ≥10 % and 50.5 % reached ≥15 %. — [PubMed 33567185](https://pubmed.ncbi.nlm.nih.gov/33567185/)

**Side effects**
- They mostly come during initiation and titration and tend to resolve at the maintenance dose. — [PMC10834386](https://pmc.ncbi.nlm.nih.gov/articles/PMC10834386)

**STEP-1 shape (unverified)**
- The STEP-1 curve shows loss continuing past the end of escalation and flattening toward the later weeks (about week 60 onward). **[unverified: the figure was not opened in this pass; searches did not confirm a "week 60" plateau statement]**

### Inferences [my inference]

**Framing rules**
- Answer with **three separate, factual lines**, not one verdict:
  - "Your trend: −3.1 kg since you started (12 weeks)."
  - "Doses: 11 of 12 weeks recorded."
  - "Food noise: 14 → 8 (your own check-ins)."
- Never use "working / not working", a traffic light or a score.
- Use "since you started" and "in this dose period". Avoid "expected", "on track" and "behind".

**Early-weeks copy**
- In weeks 1–12, say plainly: "Early weeks vary a lot. In large studies some people lost slowly at first and caught up later."
- Link to the "how Kalil reads this" sheet with the late-responder figures. Never show a target curve.

**Plateau copy**
- "Your trend has been steady for 4 weeks. Plateaus are common on this treatment. Keep logging. If you have questions, the visit summary can help with your clinician."
- The app points to the clinician and never suggests a dose change.

**Questions about efficacy or the dose**
- Route these to the existing visit summary (text/PDF). That makes the clinician, not the app, the place where "is my dose right?" is answered. This also keeps to Kalil's P13 and the medication-safety rule.

**Things never to show** (efficacy or dosing promises)
- predicted weight at the next dose;
- "higher dose = more loss";
- percentile against trial participants;
- a goal date driven by the dose. Kalil's projected goal date (D-112) must not use dose as an input. Glapp does this, and it should be avoided.

### Gaps
- The exact week-by-week mean curves (SURMOUNT-1 Figure 1, STEP-1 Figure 1) were not extracted. The report should cite ranges only and avoid inventing intermediate-week numbers.
- No trial data was found on daily-pill time courses (oral semaglutide 25/50 mg, orforglipron) in this pass.

## 5. Mobile chart patterns that stay readable on a small screen

### Takeaway
Use one shared time axis with:
- (1) the existing smoothed weight trend;
- (2) dose periods as subtle background bands, with a short label at each band start;
- (3) a thin **event-marker row** under the chart (doses, dose changes, missed weeks);
- (4) optional small-multiple strips below (hunger, side-effect count, protein), all sharing the same x-axis.

Keep the default simple, with details on tap or scrub. Every chart needs a text or accessibility summary.

### Cited findings
- Apple HIG: "keep a chart simple, letting people choose when they want additional details"; "resist the temptation to pack as much data as possible into a chart". — [Apple HIG: Charting data](https://developer.apple.com/design/human-interface-guidelines/charting-data)
- Apple HIG: titles, subtitles and **annotations** help emphasise the most important information and highlight actionable takeaways. Fit the size of a chart to its function. — [Apple HIG: Charts](https://developer.apple.com/design/human-interface-guidelines/charts)
- Apple HIG: provide accessibility labels describing values, and accessibility elements for interaction. Selection (scrub) gives detail on demand, as in Apple's heart-rate chart. — [Apple HIG: Charts](https://developer.apple.com/design/human-interface-guidelines/charts); [WWDC22 110342](https://developer.apple.com/videos/play/wwdc2022-110342)
- A 2026 paper on mobile health visualisation names poor small-screen design as a key limitation. It recommends intelligent defaults, built-in health annotations and fluid interactions. — [Envisioning Mobile Data Visualization Libraries for Digital Health (2026)](https://www.alphaxiv.org/abs/2604.24448)
- Apple Health Trends' step-function display can present noise as a change. This argues against bold "trend" callouts on short windows. — [leancrew 2024](https://leancrew.com/all-this/2024/11/apple-health-trends/)

### Inferences [my inference; Few/Tufte/Datawrapper guidance from background knowledge, unverified in this pass]

**Dose-period bands**
- Use alternating very light neutral fills (Kalil's calm palette, with no area colour, per the owner's answer).
- Put the label inside the top-left of each band ("2.5 mg", "5 mg").
- Bands plus labels are a second channel for the dose, so colour is never the only cue (matches D-108).

**Event-marker row**
- A 12–16 dp strip under the x-axis: one tick per dose taken, a hollow tick for "not recorded", and a diamond for a dose change.
- This keeps annotations off the weight line, which avoids collisions on a 360 dp-wide screen.
- Scrubbing highlights the matching marker.

**Side effects by day since the shot**
- Use a 7-column strip (day 1…7 after the shot). Each cell holds the count of weeks with that symptom on that day, for example "3 of 8 weeks". It is a small heatmap per symptom, or one row for "any symptom".
- Always label the denominator.
- Hide it until there are 4 or more weeks of entries.
- This replaces today's 28 undated `SymptomDots` (research.md §2.3).

**"Week N of treatment" axis option**
- Offer x = treatment week instead of calendar date in the full view, which makes dose periods easy to read.
- Calendar dates stay the default, for consistency with the other Kalil charts (R-02, today on the right).

**Small multiples**
- Use no more than 3 stacked strips on the phone, sharing the x-axis and one crosshair. This reuses `KalilChartPair` from 015 (D-114).
- Each strip has its own y-scale and a direct label, not a legend.

**Adherence**
- One row of week cells (filled, late, not recorded) in the area header. Do not use a "streak", because Kalil replaced streaks with „השבוע: X מתוך Y“ in 008.

**Accessibility**
- Each chart gets a one-sentence TalkBack summary and a table view. Kalil already has „פתח את הטבלה“ from 015.

### Gaps
- Stephen Few, Datawrapper and NN/g guidance on annotation and small multiples were not fetched in this pass. The specific recommendations above are from background knowledge and are **unverified**.
- No usability study was found that compares dose bands against vertical dose-change lines on mobile weight charts.
