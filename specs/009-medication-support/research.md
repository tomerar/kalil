# 009 — Research: optional medication support (2026-12-03)

Owner, 2026-12-03 (binding decisions in [spec.md](./spec.md) › Clarifications): an **optional** module, off by default,
for a user on a prescribed weight-loss medication (weekly injection, daily pill or other) — dose log and reminder,
protein first and low-intake days, side effects and when to seek care, a summary for the doctor/dietitian visit,
walking minutes, a simple medical-tasks list. Medication data stays on the phone (Kalil's own backup only). Kalil never
recommends, computes, changes or questions a dose and never approves exercise.

**Method.** Web search and fetch on 2026-12-03. Official labels were read from the manufacturer/FDA pages; app
features from store listings, press releases and help pages (vendor-written — treated as claims, not verified
behaviour). Anything I could not confirm from a primary page is marked **[unverified]**. No personal medical details of
the owner are used or recorded anywhere in this folder (privacy rule from the brief).

## 1. Companion apps: what they track and how they keep it optional

| App | What it tracks for medication users | How it is optional / framed | Source |
|---|---|---|---|
| **Shotsy** (iOS) | Injections **and** oral pills; several medications with separate schedules; dose, date, **injection site** (counts per site so the user rotates); side effects, weight, calories, protein, water; charts; reminders and a next-dose countdown; an "estimated medication level" chart | A dedicated tracker (the whole app is the module). Listing: "not intended to provide any medical guidance or advice. Always consult with your healthcare provider". | [App Store listing](https://apps.apple.com/us/app/-/id6499510249) |
| **MyFitnessPal — GLP-1 Support** (2024 medication logging; 2026 "GLP-1 Support") | Medication type, dose, injection site, date and time next to the food log; customizable injection-day reminders; protein-forward suggestions and smaller-portion meal planning; side-effect tracking (iOS first) | Free feature **inside** a general nutrition app, opted into by the user; food logging is unchanged for everyone else | [Help: GLP-1 Support](https://support.myfitnesspal.com/hc/en-us/articles/40936733058445-GLP-1-Support), [press 2026-04-28](https://www.globenewswire.com/news-release/2026/04/28/3282728/0/en/MyFitnessPal-Launches-Comprehensive-GLP-1-Support-Helping-Users-Stay-Consistent-and-Build-Habits-Alongside-Medication-to-Maximize-Their-Experience.html), [2024 announcement](https://www.mobihealthnews.com/news/nutrition-app-myfitnesspal-announces-tools-glp-1-medication-support) |
| **Noom — GLP-1 Companion** (free, 2026) | Medication tracker (doses), common side-effect management, proactive medication reminders; paid tier adds "Muscle Defense" (protein tracking, high-protein recipes, workouts) | Built into the existing app as a companion the user turns on [how it is enabled: unverified] | [Noom vs WW](https://www.noom.com:443/blog/noom-vs-weight-watchers-ww), [App Store](https://apps.apple.com/app/noom/id634598719) |
| **WeightWatchers — GLP-1 program** | Dose tracking, side-effect management, specialized nutrition (protein, fibre), community | A separate **program** a member chooses; the standard program is unchanged | [WW GLP-1 program](https://www.weightwatchers.com/eu/en/how-it-works/glp-1-program) |
| **Lose It!** | No official GLP-1 feature found in this search | — | [unverified — third-party comparison only](https://speakrj.com/?p=25475) |
| **Glapp, Pep** | Named in the brief; dedicated GLP-1 trackers (doses, sites, side effects, weight) | Whole-app trackers | **[unverified]** — no primary page fetched |

**Patterns to copy:** (1) the module lives **inside** a general app and is **opt-in** (MFP, Noom, WW); (2) the
universal core is the same five things — dose + date + site, reminder, side effects, weight, protein/water;
(3) every vendor states "not medical advice — ask your provider"; (4) site rotation is shown as **where you injected
last / how often per site**, not as clinical guidance.
**Patterns to avoid:** "estimated medication level" charts (Shotsy) are pharmacokinetic modelling — a computed
medical number. Kalil's red line (owner decision 4) and Constitution II forbid it. No built-in dosing schedules
(titration ladders) either: the user types the dose *as prescribed* and edits it when the doctor changes it.

**Does a small optional list of names help?** Yes for typing on a phone (two letters → a suggestion; fewer typos in
the doctor's summary), and it costs nothing if it is **names only**: generic names (tirzepatide, semaglutide,
liraglutide, orforglipron) and common brand names, free text always allowed, no doses, no schedules, no forms
attached. Owner's call: spec NC-4.

## 2. Official leaflet facts an app may rely on (and only point to)

| Fact | What the label says | Kalil's use | Source |
|---|---|---|---|
| Frequency patterns | Tirzepatide and injectable semaglutide: **once weekly**, any time of day, same weekday. Oral semaglutide (tablets) and **orforglipron**: **once daily**. Liraglutide: once daily injection [from label knowledge, unverified here]. | Two schedule shapes cover them all: **weekly (weekday + time)** and **daily (time)**; plus "no schedule" (log only) for anything else. | [Mounjaro USPI](https://uspl.lilly.com/mounjaro/mounjaro.html); [FDA: orforglipron approved 2026-04-01, once-daily pill](https://www.healio.com/news/endocrinology/20260401/fda-approves-orforglipron-an-oral-glp1-for-adults-with-obesity) |
| Oral administration rules differ per product | Oral semaglutide: on an empty stomach with a small amount of water, then wait before eating [Rybelsus/Wegovy-pill label, from knowledge — unverified here]. Orforglipron: **no food or water restrictions**. | Kalil bakes in **no** administration rule. A free-text "instructions as prescribed" field, typed by the user, is shown in the reminder. A taken pill is not food (never breaks a fast). | [Pharmacy Times 2026-04-01](https://www.pharmacytimes.com/view/fda-approves-orforglipron-first-glp-1-pill-without-time-food-or-water-restrictions) |
| **Missed-dose rules exist and differ** | Tirzepatide: take within 4 days (96 h), else skip and resume the regular day. Injectable semaglutide: the US label uses a 48-hour rule; UK/EU materials use 5 days. Daily pills: generally skip, never double [secondary sources]. | Kalil **never computes** what to do. It shows: "Your medicine's leaflet has a rule for a missed dose — follow it, or ask your pharmacist or doctor", and the user's own leaflet link if he saved one. The fact that the rule *differs by product and country* is exactly why Kalil must not encode it. | [Mounjaro USPI §2](https://uspl.lilly.com/mounjaro/mounjaro.html); [Drugs.com Wegovy dosage](https://drugs.com/dosage/wegovy.htm); [MedExpress UK, Wegovy](https://support.medexpress.co.uk/en/articles/670422-what-should-i-do-if-i-miss-a-dose-of-wegovy) |
| Injection sites | Abdomen or thigh; back of the upper arm when another person injects; **rotate sites with each dose**. | Six default sites (abdomen L/R, thigh L/R, upper arm L/R); the user can turn sites off; Kalil suggests the least recently used enabled site — a convenience the label itself asks for ("rotate"), not a clinical decision. | [Mounjaro USPI §2, §17](https://uspl.lilly.com/mounjaro/mounjaro.html) |
| Most common side effects | Nausea, diarrhea, decreased appetite, vomiting, constipation, indigestion (dyspepsia), abdominal pain. | The quick chips (FR-RX30). | [Mounjaro USPI](https://uspl.lilly.com/mounjaro/mounjaro.html) |
| **Red flags** (patient counselling) | **Pancreatitis:** severe abdominal pain that sometimes radiates to the back, with or without vomiting. **Gallbladder:** contact the provider if gallbladder disease is suspected (pain in the upper right/middle belly, fever, yellow skin/eyes, clay-coloured stool — medication-guide wording, from knowledge [unverified here]). **Kidney/dehydration:** persistent nausea, vomiting or diarrhea → fluid loss. **Serious allergic reaction:** swelling of face/lips/tongue/throat, difficulty breathing, fast heartbeat, fainting → seek help promptly. **Low blood sugar** risk with insulin/sulfonylureas. **Thyroid:** a lump in the neck, persistent hoarseness, trouble swallowing, shortness of breath. **Vision:** sudden vision change. Before surgery/anaesthesia: tell the team. | The static, sourced card „מתי לפנות לרופא“ (FR-RX33). Written as "get help / contact your doctor" — **never** "stop the medication" (that is a dose instruction; the leaflet and the doctor say what to do with it). | [Mounjaro USPI §5, §17](https://uspl.lilly.com/mounjaro/mounjaro.html); [Mounjaro EU SmPC/PIL](https://ec.europa.eu/health/documents/community-register/2022/20220915156773/anx_156773_en.pdf) |

## 3. Lean mass, protein and resistance training on GLP-1/GIP medication

| Finding | Source |
|---|---|
| SURMOUNT-1 DXA substudy (n = 160 with both scans): at 72 weeks, tirzepatide −21.3 % body weight; fat mass −33.9 %, lean mass −10.9 %; **≈ 75 % of the loss was fat and ≈ 25 % lean**, the same proportion as placebo and across subgroups. | Look et al. 2025, *Diabetes Obes Metab* 27:2720 — [PMC11965027](https://pmc.ncbi.nlm.nih.gov/articles/PMC11965027/) |
| Joint advisory ACLM · ASN · OMA · TOS (2025): most people prescribed GLP-1s get no nutrition counselling; priorities include GI side-effect management, nutrient-dense diets, preventing micronutrient deficiency, **adequate protein with strength training to preserve lean mass**, and regular self-monitoring (food logs or **food photos**, weight, activity). | Mozaffarian et al. 2025, *Am J Clin Nutr* 122:344 / *Obesity* 33:1475 — [PMC12304835](https://pmc.ncbi.nlm.nih.gov/articles/PMC12304835/), [pubmed 40450457](https://pubmed.ncbi.nlm.nih.gov/40450457/), [OMA summary](https://obesity.org/nutritional-priorities-to-support-glp-1-therapy-for-obesity) |
| Protein: RDA 0.8 g/kg/day; **1.2–1.6 g/kg/day** proposed during active weight loss, or an absolute **80–120 g/day**; never below 0.4–0.5 g/kg/day; avoid ≥ 2 g/kg/day long-term; **eat protein-rich foods first** in a meal. | same advisory ([PMC12304835](https://pmc.ncbi.nlm.nih.gov/articles/PMC12304835/)) |
| Activity: strength training **≥ 3×/week** plus **≥ 150 min/week** moderate aerobic activity; protein alone does not preserve muscle without resistance training. | same advisory |
| Very low intake: nutrient inadequacy is likely at energy intakes **< 1,800 kcal/day (men)** / < 1,200 (women); recent very-low-calorie diets need assessment. | same advisory |
| GI tips: small meals every 3–4 h, fluids, avoid large/high-fat meals ("vomiting is more likely with large meals"). | same advisory |
| 150 min/week of moderate activity for adults (general health). | WHO 2020 physical-activity guidelines, Bull et al., *Br J Sports Med* 54:1451 [from knowledge] |
| A walking cadence of **≈ 100 steps/min** marks moderate intensity in adults. | Tudor-Locke et al. 2018, *Br J Sports Med* 52:776 (CADENCE-Adults) [from knowledge] |

**Kalil today:** protein target = 1.6 g/kg of goal weight (`core/target/TargetCalculator.kt:79`, `defaultProteinG`) —
inside the advisory's range, so **009 changes no target**. The 3 workouts/week (gym/home/run) already exist (US6).

## 4. Hydration and very-low-intake days — why these alerts matter
- Dehydration from vomiting/diarrhea can cause acute kidney injury; the label tells patients to avoid fluid loss
  ([USPI §5](https://uspl.lilly.com/mounjaro/mounjaro.html); advisory Table 6: "ensure adequate fluids"). Kalil
  already has a fluid goal (D-53); 009 only adds a kind line after a vomiting/diarrhea chip ("sip fluids; if you can't
  keep fluids down, contact your doctor") and puts water in the summary.
- Appetite suppression makes **very low intake days** likely; with low protein this drives lean-mass loss (§3) and
  micronutrient gaps. Constitution IV's calorie floor (1,500 kcal default) stays the line for *targets*; a separate,
  kinder line handles *eating* far below it — never praise, never a "good job" for eating little (same rule as the
  Claude review's R15).
- **Protein first** is the cheapest lever when the stomach holds less: the advisory's "protein-rich foods first";
  Kalil can suggest *his own* high-protein foods (D-66/D-67 bank and his library) when the day's protein is behind.

## 5. Walking minutes from Health Connect (what the phone can see)
- Kalil reads **steps only** today (`AndroidManifest.xml:18`, `movement/HealthConnectSteps.kt:32` — daily totals).
- Options for "walking minutes":
  1. **Cadence minutes from steps** (no new permission): `aggregateGroupByDuration(StepsRecord.COUNT_TOTAL, 1 min)`
     over the day; a minute with ≥ 100 steps counts. Risk: sources that write coarse step records (e.g. 15-min
     chunks) are spread evenly by Health Connect, so brisk minutes inside a slow chunk are under-counted
     [granularity per source unverified — the owner's phone decides; device check M-WALK].
  2. **Exercise sessions** (walking type): needs a new `READ_EXERCISE` permission and only counts walks the watch or
     phone recorded as a session.
  3. **Kalil's own workout log** (WALK/RUN with a duration, `WorkoutType.WALK`): already in Room.
- Proposed: (1) + (3), a logged workout's time range replaces cadence minutes inside it (no double count). (2) later
  if M-WALK shows (1) under-counts.
- Gradual goal: the default 150 min/week is the WHO/advisory figure; the starting goal is his own recent level
  (rounded to 10, at least 60) and moves +15 min/week after a week at or above goal, never above his chosen goal —
  supportive (Constitution IV), and Kalil never "approves" exercise: copy says the goal is a general-health
  suggestion and to check with his doctor what's right for him.

## 6. Privacy of medication data (what Kalil already sends where)
- The **data repo** gets day files, `profile.json`, `state/now.json`, weekly summaries **and the full backup**
  `snapshot/latest.json` (`sync/DataRepoExporter.kt:273-277`) — Claude's hourly review reads that repo. So "not in
  the data repo" means the **snapshot too** must drop medication tables (spec FR-RX52).
- **Android Auto Backup** (L3) backs up the Room database file whole (`res/xml/data_extraction_rules.xml`), so tables
  in the main database travel to the user's Google account backup (end-to-end encrypted with the screen lock on
  Android 9+ [from knowledge]). Owner's call whether that counts as "Kalil's own backup": spec NC-3.
- **Notifications on the lock screen** show their text by default (`FastingOngoing.kt:158` is the only explicit
  visibility today) — a dose reminder must be `VISIBILITY_PRIVATE` with a neutral public version.
- **Widgets** run `TodayRules.nextAction` (`widget/WidgetData.kt:98`) — a medication NextAction would appear on the
  home screen; the module must stay out of widgets.

## 7. Ranked recommendations
1. **Optional by default** as a principle (P13), not a one-off switch: off and invisible, remembered when on, hiding
   never deletes. (MFP/Noom/WW pattern.)
2. **Dose log + reminder** with the dose *as typed*, one tap "taken", site suggestion, a missed-dose card that only
   points to the leaflet. (Shotsy/MFP core; labels §2.)
3. **Side-effect chips + a static, sourced "when to get help" card**, red flags first. (Labels §2.)
4. **Protein first + a kind low-intake line**, from his own foods; the floor untouched. (Advisory §3–§4.)
5. **A visit summary** (text + PDF, on the phone) — the advisory names self-monitoring and dietitian follow-up as
   the gaps; the summary is what makes the visit use the data.
6. **Walking minutes with a gradual goal** (cadence + his walks), and strength workouts shown next to them.
7. **Medical tasks** (blood test, dietitian, follow-up, renewal) with dates and reminders.

## 8. Don't
Compute, suggest, adjust or question a dose; encode titration ladders or missed-dose rules; model drug levels;
"you're cleared to exercise"; "stop taking it" in Kalil's voice; praise eating little; show medication on the lock
screen, in widgets, in the data repo, to Claude, or in shareable diagnostics; nag about adherence (no red, no streaks).
