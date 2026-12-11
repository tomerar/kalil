# Feature specs

Kalil is built spec-first (see [CONTRIBUTING.md](../CONTRIBUTING.md)): every feature has a folder here, and feature
code traces back to a task in its `tasks.md`. The [constitution](../.specify/memory/constitution.md) and the settled
[decisions](../docs/decisions.md) bind every spec. Inside a folder, **Amendments (A-n) in `tasks.md` or `spec.md` win
over the first draft**, and the binding order is Amendments → spec → plan → ux-flows → copy → screens/mockups.

| Folder | Shipped in | What it added | Principles |
|---|---|---|---|
| [001-mvp-core](001-mvp-core/) | 0.1–0.7.x | Logging, four backup layers, Claude companion, water, reminders, weight trend, adaptive target, fasting, workouts; `contracts/` holds the backup format and the data-repo layout | Constitution I–VII |
| [002-design-refresh](002-design-refresh/) | 0.8–1.0.x | Themes, motion and haptics, bento Today, widgets, charts, Life modes, Weekly Story | — |
| [003-easy-mode](003-easy-mode/) | 1.1–1.3 | Onboarding without guessing, one-tap logging, plain Hebrew | P1–P7 |
| [004-logging-power](004-logging-power/) | 1.4.0–1.4.1 | State machines (D-54), logging like the best apps | P8–P10 |
| [005-polish-flow](005-polish-flow/) | 1.4.2–1.4.4 | Shorter Claude loop, photo handoff (off by default) | — |
| [006-food-bank](006-food-bank/) | 1.5.0 | 246 bundled foods, usual-now, repeat yesterday | — |
| [007-one-add](007-one-add/) | 1.6.0 | One add flow and one save writer | P11 |
| [008-no-empty-day](008-no-empty-day/) | 1.7.0 | Close the day, snap for later, „השבוע: X מתוך Y“ (schema 4, backup 3) | P12 |
| [009-medication-support](009-medication-support/) | 1.8.0 | The optional medication module (schema 5, backup 4) | P13 |
| [010-launch-readiness](010-launch-readiness/) | 1.8.1 | Public signing (D-92), safe targets (D-91), private crash reports | — |
| [011-calm-home](011-calm-home/) | 1.9.0–1.9.1 | Area cards, four tabs, change bar, 30-day change list (schema 6) | P14 |
| [012-watch-and-finish](012-watch-and-finish/) | 1.9.2 | Watch workouts and sleep, Food item rows, damaged-database protection | P15 |
| [013-bubble-brand](013-bubble-brand/) | 1.9.3 | The Kalil bubble, how Kalil calculates, safer calculations | P16 |
| [014-pro-redesign](014-pro-redesign/) | 1.9.4–1.9.5 | One colour per area, floating nav + „+“, `KalilChart`, Fasting area | P17 |
| [015-data-charts](015-data-charts/) | 1.9.6 | Pace, projected goal date, compare, energy balance, zoom | P18 |
| [016-medication-area](016-medication-area/) | 1.9.7–1.10.0 | The medication area from zero (schema 7, backup 5); 1.9.8 fixes A-38…A-40 | P19 |

A typical folder: `research.md` → `spec.md` (FR-…, SC-…, Clarifications) → `plan.md` → `tasks.md` (T-numbers,
Amendments) → `qa-flows.md` (flow cases F-nn in seven shapes; `android/scripts/qa_coverage.py --check` proves each has
a test). Reviews of each spec are in [docs/reviews](../docs/reviews/); QA reports in [ops/qa](../ops/qa/).
