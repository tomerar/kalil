# How Kalil estimates a medication level — method and sources

**Status:** drafted by the architect on 2026-12-10, for 016 / v1.9.7 (D-120). T720 re-reads every source and fills in the „checked“ column. A test (`MedicationMethodTest`) keeps the Constants table equal to `:core` `DoseLevel.PARAMS`.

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
- **The amounts add up.** Each injection has not cleared when the next arrives, so with weekly doses the peak settles at about 1 / (1 − e^(−ke·168)) times a single dose's peak: about 1.6× for tirzepatide and about 2× for semaglutide. That is why the estimate can read above the dose he types. It is expected, and it says nothing about dosing (016 A-13).
- ka is chosen so the peak falls inside the label's stated range. ka is the one constant that is fitted rather than quoted.

## 3. Constants
| Ingredient | Half-life | F (bioavailability) | ka | Peak (model) | Label range for peak | Source | Checked |
|---|---|---|---|---|---|---|---|
| Tirzepatide | 120 h (≈ 5 days) | 0.80 | 0.10 /h | ≈ 30 h | 8–72 h | Mounjaro / Zepbound US Prescribing Information §12.3 (Eli Lilly) | T720 |
| Semaglutide (subcutaneous) | 165 h (≈ 1 week) | 0.89 | 0.05 /h | ≈ 54 h | 1–3 days | Wegovy / Ozempic US Prescribing Information §12.3 (Novo Nordisk) | T720 |

**Oral semaglutide** (a daily tablet) has very low and variable absorption, so no curve is drawn for it.

## 4. What it is not
- Not a blood level, and not a level in any one person's body. Weight, kidneys, the injection site and the day all change the real curve.
- **It has no threshold.** Kalil never calls a value low, high or effective.
- Not a reason to change a dose or its timing.

## 5. Sources
**To be checked at T720, with URL and date:**
- Mounjaro (tirzepatide) US Prescribing Information, §12.3 Pharmacokinetics.
- Zepbound (tirzepatide) US Prescribing Information, §12.3.
- Wegovy (semaglutide) US Prescribing Information, §12.3.
- Ozempic (semaglutide) US Prescribing Information, §12.3.
- The Medication Guides for Mounjaro, Zepbound and Wegovy (the red-flag list in 016 copy §H).

**Hard-day help and knowledge cards** (016 copy §H, §I):
- Mozaffarian D. et al., the 2025 joint advisory (ACLM, ASN, OMA, TOS) on nutrition with GLP-1 therapy, PMC12125019.
- Wharton S. et al., *Diabetes Obes Metab* 2022;24:94–105.
- NHS medicines guidance.
