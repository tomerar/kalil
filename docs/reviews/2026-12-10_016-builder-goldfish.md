# 016 builder STEP 0 (T720): Goldfish round 2 and the label re-read — 2026-12-10

Fresh-context reviewer (EGM Goldfish method; the EGM plugin itself is not installed in this cloud container, so the review ran as an isolated subagent that read only the docs and the code). Accepted as spec Amendments A-23…A-36; the label re-read became A-37.


**G1-01 High: A-5 can't be built on a single-plan `MedWeek`, and its fixed gap is a timing rule.** Plan §3.1 (`MedWeek.state(plan: MedPlan…)`), A-5; `core/med/ScheduleTimeline.kt:21-53`, `med/MedicationRepository.kt:318-331`.
- Past dues need `ScheduleTimeline.dues`, but MedWeek, MedReminderPlan and History each take one `MedPlan`.
- A-5 is worked out when data is read ("latest answered due"), so an undo or a History edit makes dues appear or vanish after the fact.
- The fixed "+6 days" gap silently decides when the next dose comes (D-80).
- A LATE p whose next(p) is null (an ended medication, or a due suppressed by A-5) asks forever.
> **Amendment:** On a schedule change, the form shows the first two new-plan dates after max(now, the latest answered due), and he picks one. Preselect the A-5 date and add no advice line. Save it as `ScheduleChange.fromDay`; the old plan stays in force through the latest answered due. MedWeek, MedReminderPlan, History, k and the summary all get their dues from `ScheduleTimeline.dues(plan, schedules, …)`. When next(p) is null, p asks until dueDate(p) + 6 days at eveMin.

**G1-02 High: A-4's DUE-start formula contradicts F91 E5.** A-4; `DoseSchedule.kt:59-63`.
- Thu 01:30 with dayStartHour 4 sits in logical **Wednesday**, so min(Wed 04:00, Thu 00:30) = Wed 04:00. The clamp then moves it to eveAt (Wed 20:00), so EVE is empty and the one-tap DUE pill shows from 20:00.
- E5 expects EVE Wed 20:00–00:30.
- The EVE notice clamped to 00:30 still says „מחר“.
> **Amendment:** DUE(n) starts at min(dueDate(n) at dayStartHour, due(n) − 60 min), never before eveAt(n). The EVE title uses `medx_due_kick_night` wording when due(n) is before 04:00.

**G1-03 High: stale notifications can answer a due that can no longer be marked.** FR-MA51/52/56/57, A-3; `MedAlarmPlanner.kt:234-299` (no `setTimeoutAfter`), `MedActionReceiver.kt:258-275`.
- DOSE and FOLLOW stay in the shade after the due becomes UNMARKED. EVE (8120+slot) stays next to DOSE (8100+slot).
- On Wednesday evening, „נלקח“ on last week's FOLLOW writes TAKEN for an UNMARKED due. A-3 forbids that.
> **Amendment:** DOSE and FOLLOW get `setTimeoutAfter` until the end of the period in which the due can still be marked (weekly: eveAt(next); daily: the start of DUE(next)). Posting DOSE(n) cancels EVE(n). `ACTION_TAKEN`/`ACTION_SKIP` re-check `MedWeek`: if the due can no longer be marked, write nothing and open the area. Test: F92 E7.

**G1-04 High (safety): a reminder rings right after a late mark.** FR-MA20/43/52, D-80.
- A LATE dose can be marked „היום, עכשיו“ up to Wednesday 19:59. Fourteen hours later the next DOSE rings and the one-tap pill offers another dose with no context. The labels set a minimum gap between doses.
- On BETWEEN, one wrong „לקחתי מוקדם“ tap silences next week's reminder.
> **Amendment:** When the previous due's TAKEN mark falls after its due day, DUE(n) and DOSE(n):
> - show the fact „הקודמת נרשמה {day} {time}“ and his instructions box (FR-MA21);
> - turn the pill into „לקחתי…“ (opens the sheet).
>
> No threshold and no advice. An early mark whose target is more than 1 day ahead shows „התזכורת של {day} {date} לא תצלצל“ in the sheet, before „סיום“.

**G1-05 Medium: the DAILY states overlap.** FR-MA30, FR-MA22, A-3; `DoseSchedule.kt:197-201`.
- A-3's limit "now < eveAt(next)" ends a daily LATE at 20:00 the evening before.
- FR-MA30 runs LATE until the next due, which overlaps the next DUE (from the day start). Since LATE ranks above DUE, he sees yesterday from 04:00 to 08:00.
> **Amendment:** DAILY has no eveAt. p can be marked until the start of DUE(next(p)). LATE(p) ends there.

**G1-06 Medium: FR-MA95 has no write path.** `MedicationRepository.kt:515-547`: `editDose` changes only `takenAt` and `note`. Plan §2.3 adds nothing for status or site.
> **Amendment:** Add a journaled `correctDose(id, status, takenAt?, site?)`:
> - TAKEN↔SKIPPED (SKIPPED clears `takenAt` and the site);
> - site only for an INJECTION;
> - `takenAt` within the A-17 floor and never in the future;
> - it never moves the schedule.
>
> An UNMARKED due goes through `answerDue`. Tests: F96 G2 plus a status flip and undo.

**G1-07 Medium: the first mg number leaves gaps.** FR-MA105/106, A-17; `MedicationRepository.kt:341-348`.
- Saving mg with the same text adds `{fromDay: today}`. A later late mark for an earlier due snapshots the old entry (no mg), so the curve drops after the fact.
- A-17 also contradicts round 4 ("from the next dose he marks").
> **Amendment:** An mg added with unchanged text fills `mg` on every DoseChanges entry with that text (part of the FR-MA105 change). The mark sheet shows the amount it will record („יירשם: 2.5 מ״ג“) with a chip for the newer amount when the due is before the latest change.

**G1-08 Medium: an ingredient change mixes PK models.** FR-MA70/71/102.
- `med_dose` has no ingredient, so after Ozempic → Mounjaro on the same medication the old semaglutide mg are modelled with tirzepatide constants.
> **Amendment:** DoseChanges entries carry `ingredient`. `DoseLevel` adds only marks whose entry matches the current ingredient. The How sheet says „מאז {date}“. Test included.

**G1-09 Medium: the hero never moves with the clock.** Plan §4.1/§4.3. The VM recomputes only on DB writes, so at 14:00 an open area stays DUE and the tile stays stale.
> **Amendment:** `HeroState.nextChangeAt` (the next boundary). The VM and the tile re-evaluate then, and on ON_RESUME, TIME_SET, TIMEZONE_CHANGED and a day-start change. Tests run with a fake clock.

**G1-10 Medium: 120 days of marks is not enough.** Plan §4.1. FR-MA77 (from `startDay`), FR-MA94 („כל המנות“), FR-MA105 and `Supply.left` (since `supplySetAt`) can all reach further back.
> **Amendment:** Read marks per use: the hero 28 days; level 28 + 35 days; weight bands and History from `startDay`; supply from `supplySetAt`.

**G1-11 Medium: QA and plan text contradict amendments the builder will copy into tests.**
- F91 E2 „k = 1 on Saturday“, plan §3.1 "k counts from Saturday" and ux-flows §3 all contradict A-3 (k = 3 on the Saturday after a Thursday due).
- F91 B1 and plan §2.3 say "AlreadyAnswered" (A-16: `AlreadyMarked`).
- Plan §5.6 still names `F91NotificationActionsTest`/`F92NotificationTapTest` (A-18).
- Plan §5.1 still uses "< 22:00" (A-10).
> **Amendment:** T720 rewrites those lines to match. Tests follow the Amendments.

**G1-12 Medium (privacy): medication method content outside the area.** Copy §I ("for `docs/medication-method.md` and the About page"); `MedicationMethodTest` is "like `MethodConstantsTest`" (which tests the global About page).
> **Amendment:** Method text and sources live only in the area's How sheets and ⋮ „על הליווי“. Global „על קליל“ and „איך קליל מחשב“ gain nothing. SC-MA1 adds About, with the module on, showing no medication node.

**G1-13 Low: the feel sheet ignores `showTargets` and a missing target.** FR-MA86; `MedProtein.kt:61,75` (1.8 honours `LifeModeRules…showTargets`).
> **Amendment:** „/ {target}“ shows only when `showTargets` is on and a target exists. Otherwise only the amount.

**G1-14 Low: copy and small leftovers.**
- `medx_supply_1` „כדאי לדאוג לעט הבא“ and `medx_supply_0` „לזריקה הבאה צריך עט חדש“ break FR-MA66; use the count only.
- `medx_early_line` „היום הקבוע נשאר {day}“ → „בקליל היום הקבוע עדיין {day}“.
- FR-MA21 says "leaflet … file", but no file column exists; use the URL only.
- The 1.9.6 DOSE body carried his instructions (`MedAlarmPlanner.kt:242`). Keep them or drop them, and list the choice in screen-map.
- `Supply.showLine` has no interval for NONE (as-needed): use the count ≤ 2 only.
- The EVE supply line is computed when the notice fires, not when it is planned.

## Label re-read (T720)

# GLP-1 label check for 016 (read from official PDFs, 2026-12-10)

Sources (downloaded and read; text extracted with pdftotext):
- Mounjaro USPI https://pi.lilly.com/us/mounjaro-uspi.pdf (Revised 11/2026); MG https://pi.lilly.com/us/mounjaro-us-mg.pdf (Revised November 2026, MOU-0011-MG-20261116)
- Zepbound USPI https://pi.lilly.com/us/zepbound-uspi.pdf (Revised 11/2026); MG https://pi.lilly.com/us/zepbound-us-mg.pdf (Revised 11/2026, ZEP-0011-MG-20261116)
- Wegovy USPI + MG https://www.novo-pi.com/wegovy.pdf (PI and MG both Revised 06/2026; now covers injection 0.25–7.2 mg and 25 mg tablets)
- Ozempic USPI https://www.novo-pi.com/ozempic.pdf (Revised 05/2026)

## §12.3 Pharmacokinetics (subcutaneous)

| Item | Mounjaro §12.3 | Zepbound §12.3 | Wegovy §12.3 (injection) | Ozempic §12.3 | Our value | Verdict |
|---|---|---|---|---|---|---|
| Half-life | "approximately 5 days" | "approximately 5-6 days" (overweight/obesity and OSA) | "approximately 1 week" | "approximately 1 week" | tirz ≈5 d (120 h); sema ≈1 wk (165 h) | Tirz: matches Mounjaro; Zepbound says 5–6 d. Sema: "1 week" matches; **"165 h" is not in either label** (label = ~168 h by plain reading) |
| Absolute F (SC) | 80% (mean) | 80% (mean) | 89% | 89% | 80% / 89% | Match |
| Tmax | "ranges from 8 to 72 hours" | "median 24 hours (8 to 72 hours)" | "1 to 3 days post dose" | "1 to 3 days post dose" | 8–72 h / 1–3 d | Match (Zepbound adds median 24 h) |
| Steady state | "achieved following 4 weeks of once weekly administration" | same, 4 weeks | not stated in weeks (only levels: ~75 nmol/L at 2.4 mg, ~230 nmol/L at 7.2 mg) | "4 to 5 weeks" | ~4 weeks | Tirz: yes. Sema: use Ozempic's 4–5 weeks |
| Injection site | abdomen, thigh, upper arm: similar exposure | same | same | same | – | – |

Other: Wegovy §12.3 says semaglutide stays in circulation ~5–7 weeks after the last dose (Ozempic: ~5 weeks). Clearance: tirz 0.061 L/h (Mounjaro), ~0.06 L/h (Zepbound); sema ~0.05 L/h.

## Medication Guide "serious side effects"

| Item | Mounjaro MG | Zepbound MG | Wegovy MG |
|---|---|---|---|
| Thyroid tumor symptoms (neck lump/swelling, hoarseness, trouble swallowing, shortness of breath) | Yes | Yes | Yes |
| Pancreatitis (stop + call; severe abdominal pain, may go to back) | Yes | Yes | Yes |
| Gallbladder (upper abdominal pain, jaundice, fever, clay-colored stools) | Yes | Yes | Yes (+ "some need surgery") |
| Low blood sugar with insulin / sulfonylurea (signs incl. fast heartbeat) | Yes | Yes | Yes ("in patients with type 2 diabetes") |
| Dehydration leading to kidney problems | Yes | Yes | Yes |
| Severe stomach problems | Yes | Yes | Yes |
| Serious allergic reaction (stop, get help; swelling face/lips/tongue/throat, fainting/dizzy, breathing/swallowing, **very rapid heartbeat**, severe rash/itching) | Yes | Yes | Yes |
| Vision changes (diabetic retinopathy) | "changes in vision" | "in patients with type 2 diabetes" | "in people with type 2 diabetes" |
| Sudden vision loss / NAION | Yes | Yes | **No** |
| Increased resting heart rate (racing/pounding for minutes) | No | No | **Yes** |
| Food/liquid into lungs under anesthesia/deep sedation | Yes | Yes | Yes |
| Suicidal thoughts | No | No (Zepbound PI: "Suicidal Behavior and Ideation (Removed) 02/2026") | No (Wegovy PI: section 5.10 "(Removed) 01/2026") |

## Injection-site rotation (Medication Guides)
- Mounjaro: "Change (rotate) your injection site with each weekly injection. Do not use the same site for each injection." Sites: stomach (abdomen), thigh, or another person injects in the back of the upper arm.
- Zepbound: same, plus "You may use the same area of your body but be sure to choose a different injection site in that area." Same sites (upper arm by another person).
- Wegovy: "Change (rotate) your injection site with each injection." Sites: stomach (abdomen), thigh, or upper arm (no caregiver restriction). IFU: keep 2 inches from the belly button. PI §2.1: "Rotate injection sites with each dose."

## Disposition

| Finding | Amendment | Note |
|---|---|---|
| G1-01 | A-23 | accepted |
| G1-02 | A-24 | accepted |
| G1-03 | A-25 | accepted |
| G1-04 | A-26 | accepted |
| G1-05 | A-27 | accepted |
| G1-06 | A-28 | accepted |
| G1-07 | A-29 | accepted |
| G1-08 | A-30 | accepted |
| G1-09 | A-31 | accepted |
| G1-10 | A-32 | accepted |
| G1-11 | A-33 | accepted |
| G1-12 | A-34 | accepted |
| G1-13 | A-35 | accepted |
| G1-14 | A-36 | accepted |
| labels | A-37 | semaglutide 168 h (label: "approximately 1 week") |

A-23 keeps A-5 (architect, binding) but stores its start at save time; the "pick a date" UI of G1-01 was not taken (P10 tap budget; logged in ops/questions.md). A-29 takes the entry fill only; the sheet amount chip of G1-07 was not taken.
