# How Kalil estimates a medication level — method and sources

**Status:** drafted by the architect on 2026-12-10, for 016 / v1.9.7 (D-120); every source re-read by the builder at T720 on 2026-12-10 (the „Checked“ column; 016 A-37). A test (`MedicationMethodTest`) keeps the Constants table equal to `:core` `DoseLevel.PARAMS`.

**Medical stance:**
- This is an **estimate from an average model, not a measurement**.
- It is shown only as a curve with „איך חישבתי“.
- No part of Kalil reads it to decide anything: no reminder, line or card uses it (016 FR-MA73).
- When to inject, and what to do after a missed dose, come from the user's leaflet, pharmacist or doctor (D-80).

## 1. When a curve is drawn
All four conditions must hold:
- a medication with the form **injection**;
- the schedule **weekly**;
- the active ingredient **tirzepatide** or **semaglutide**, chosen by the user;
- at least one dose marked TAKEN with an **mg number the user typed**.

Kalil never reads the mg from the dose text.

## 2. The model
It is one compartment with first-order absorption, the standard textbook shape for a dose given under the skin. For one dose of D mg given at time t₀, the amount at time t (Δ = t − t₀ ≥ 0, in hours) is:

  A(t) = D · F · ka / (ka − ke) · (e^(−ke·Δ) − e^(−ka·Δ)), where ke = ln 2 / half-life.

- The curve is the sum of A(t) over the doses the user marked.
- Unmarked or skipped doses add nothing.
- It is sampled every 3 hours over the last 28 days, up to now. It never goes into the future.
- The time of peak for one dose is ln(ka/ke) / (ka − ke).
- **The amounts add up.** Each injection has not cleared when the next arrives, so with weekly doses the peak settles at about 1 / (1 − e^(−ke·168)) times a single dose's peak: about 1.6× for tirzepatide and about 2× for semaglutide (with the 168 h half-life). That is why the estimate can read above the dose he types. It is expected, and it says nothing about dosing (016 A-13).
- ka is chosen so the peak falls inside the label's stated range. ka is the one constant that is fitted rather than quoted.

## 3. Constants
| Ingredient | Half-life | F (bioavailability) | ka | Peak (model) | Label range for peak | Source | Checked |
|---|---|---|---|---|---|---|---|
| Tirzepatide | 120 h (≈ 5 days) | 0.80 | 0.10 /h | ≈ 30 h | 8–72 h | Mounjaro / Zepbound US Prescribing Information §12.3 (Eli Lilly) | 2026-12-10: Mounjaro "approximately 5 days", F 80 %, Tmax 8–72 h, steady state after 4 weeks (USPI rev. 11/2026); Zepbound "approximately 5-6 days", F 80 %, median Tmax 24 h (8–72 h) |
| Semaglutide (subcutaneous) | 168 h (≈ 1 week) | 0.89 | 0.05 /h | ≈ 54 h | 1–3 days | Wegovy / Ozempic US Prescribing Information §12.3 (Novo Nordisk) | 2026-12-10: both "approximately 1 week", F 89 %, Tmax 1–3 days, steady state 4–5 weeks (Ozempic rev. 05/2026; Wegovy rev. 06/2026). **Changed from 165 h to 168 h** — 165 h is not in either label (A-37) |

**Oral semaglutide** (a daily tablet) has very low and variable absorption, so no curve is drawn for it.

## 4. What it is not
- Not a blood level, and not a level in any one person's body. Weight, kidneys, the injection site and the day all change the real curve.
- **It has no threshold.** Kalil never calls a value low, high or effective.
- Not a reason to change a dose or its timing.

## 5. Sources
**Checked at T720, 2026-12-10:**
- Mounjaro (tirzepatide) US Prescribing Information §12.3, https://pi.lilly.com/us/mounjaro-uspi.pdf (rev. 11/2026); Medication Guide https://pi.lilly.com/us/mounjaro-us-mg.pdf (rev. 11/2026).
- Zepbound (tirzepatide) US Prescribing Information §12.3, https://pi.lilly.com/us/zepbound-uspi.pdf (rev. 11/2026); Medication Guide https://pi.lilly.com/us/zepbound-us-mg.pdf (rev. 11/2026).
- Wegovy (semaglutide) US Prescribing Information §12.3 and Medication Guide, https://www.novo-pi.com/wegovy.pdf (rev. 06/2026).
- Ozempic (semaglutide) US Prescribing Information §12.3, https://www.novo-pi.com/ozempic.pdf (rev. 05/2026).
- All four labels: exposure is similar in the abdomen, thigh and upper arm. The Medication Guides say to change the site with each injection (Mounjaro / Zepbound: abdomen or thigh; the back of the upper arm only when someone else injects — the reason arms are off by default, `SitesOff.DEFAULT_OFF`).
- The red flags in 016 copy §H and the kept 1.8 `med_help_*` list (A-7) are all in the Medication Guides: pancreatitis, gallbladder, dehydration / kidney problems, severe stomach problems, serious allergic reaction (incl. a very rapid heartbeat), vision changes (Mounjaro / Zepbound also list sudden vision loss, NAION), thyroid tumour signs, food or liquid in the lungs under anaesthesia / deep sedation, and low blood sugar only with insulin or a sulfonylurea (the 1.8 conditional line). Suicidal thoughts are no longer in these guides (removed 2026).

**Hard-day help and knowledge cards** (016 copy §H, §I):
- Mozaffarian D. et al., the 2025 joint advisory (ACLM, ASN, OMA, TOS) on nutrition with GLP-1 therapy, PMC12125019.
- Wharton S. et al., *Diabetes Obes Metab* 2022;24:94–105.
- NHS medicines guidance.
