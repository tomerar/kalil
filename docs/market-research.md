# Market Research — Existing Weight-Loss & Calorie Apps

*Researched: 2026-11-07. Purpose: learn from existing apps so Kalil doesn't miss anything
important, and decide what to copy, adapt or avoid.*

## Apps reviewed

| App | Core idea | What we take | What we avoid |
|---|---|---|---|
| **MacroFactor** | Adaptive expenditure (TDEE) algorithm: back-calculates real energy burn from logged intake + weight trend and adjusts targets weekly. | Deterministic adaptive TDEE + weight trend line. Clean, no-gamification UI. | Manual-only logging; paid ($11.99/mo). |
| **Noom** | Psychology/CBT-based habit change, daily lessons, coach chat. Won't let users go below a calorie floor. | Behavioral layer (triggers, "hungry or bored?"), calorie safety floor, coach chat. | Expensive subscription, long lesson curriculum, "red/green food" color labels (criticized by dietitians). |
| **Cal AI** | Photo-first logging: snap → estimate in ~15 s. Barcode fallback. | Camera-first logging flow as a *retention* mechanic; barcode for packaged food. | Trusting photo estimates blindly; no coaching. |
| **Lose It! (Snap It)** | Simple, friendly tracking with photo AI. | Simplicity, quick re-log of recent foods. | — |
| **MyFitnessPal** | Huge (crowdsourced) food database, integrations. | Health platform integrations (steps). | Ads, variable data quality, static formula targets. |
| **Yazio / others** | Fasting + tracking, visual progress. | Visual progress. | — |

## Key findings that shaped the spec

1. **Adaptive targets beat static formulas.** Static TDEE formulas are commonly off by
   hundreds of kcal; MacroFactor's approach of deriving expenditure from intake and weight
   trend is widely regarded as the most accurate consumer method. → FR for adaptive TDEE,
   implemented as deterministic code (Constitution II).
2. **Photo AI underestimates.** A 2026 NIH-presented study of four photo-based apps found
   calorie and fat estimates roughly one-third too low on average. Hidden oils/fats are the
   biggest error source (1 tbsp oil ≈ 120 kcal, invisible in a photo). → Mandatory
   confirm/edit step, an "oil/sauce?" follow-up, a personal food library that remembers
   corrections, and barcode scanning for packaged items.
3. **Friction kills consistency.** Photo logging's real value is speed, which keeps people
   logging. → Constitution V; re-log favorites in ≤ 2 taps.
4. **Behavior > numbers for regain-prone users.** Noom's differentiator is psychology:
   triggers, mindful eating, habits. → Snack check-in, pattern detection, kind copy.
5. **Safety floor.** Noom enforces a minimum calorie intake. → Hard floor (Constitution IV).
6. **Maintenance matters.** Most apps stop at the goal; the owner's main risk is regain.
   → Maintenance mode with trend-based early warning.

## Gaps none of the reviewed apps fill (Kalil's edge)

- Built for exactly one person: his schedule, his foods, his history.
- An external AI (Claude) that can read the owner's full data history from a private
  repo and write coaching notes back — at zero extra cost.
- Data portability and ownership by design (plain JSON in folders the owner controls).

## Sources

- MacroFactor review — https://grate-six.vercel.app/blog/macrofactor-review
- MacroFactor vs MyFitnessPal — https://nutrola.app/en/blog/macrofactor-vs-myfitnesspal-which-is-better-2026
- NIH photo-app accuracy study (ScienceDaily) — https://sciencedaily.com/releases/2026/07/260726015237.htm
- Cal AI review (hidden oil problem) — https://aumiqx.com/ai-tools/cal-ai-app-review-nutrition-tracker-2026/
- Cal AI product teardown — https://www.raftlabs.com/blog/cal-ai-product-teardown
- Noom review — https://www.choosingtherapy.com/noom-review/
- Noom review (calorie floor) — https://feastgood.com/?p=21894
- Noom dietitian review — https://garagegymreviews.com/?p=164569
