# Roadmap

Single place for "what comes next". Gates are strict: the next stage starts only when the previous gate is green and
the owner signs off. Details of every shipped version are in [`CHANGELOG.md`](../CHANGELOG.md); each stage's spec,
tasks and QA flows are in [`specs/`](../specs/README.md).

## Now: 1.10.0 — the first stable public release

| Step | Gate | Status |
|---|---|---|
| 1.10.0 = 1.9.8's code as the stable release; docs refreshed and cleaned | Local gate (`ops/local-release.md`), QA report `ops/qa/report-v1.10.0.md` (0 open S1/S2), owner script in `ops/manual-tests.md` | Prepared 2026-12-11 (local beta 1.10.0-beta.125) |
| Public release | The owner presses **Actions › release › Run workflow** on `main` (D-92): it tests, signs, tags `v1.10.0` and publishes `kalil.apk` as Latest | Waiting for the owner |

## Shipped stages

| Stage | Version | Scope |
|---|---|---|
| 001 MVP core | 0.1–0.7.x | Logging, data safety (four backup layers), Claude companion, water and reminders, weight trend and adaptive target, fasting, workouts; Phase 12 QA (seven flow shapes) |
| 002 Design refresh | 0.8–1.0.x | Themes, motion and haptics, bento Today, widgets, charts, Life modes, Weekly Story |
| 003 Easy Mode | 1.1–1.3 | No-guessing onboarding, one-tap logging, plain Hebrew; 1.3.0 photo recognition in the owner's Claude app (D-52) |
| 004 Logging power | 1.4.0–1.4.1 | State-machine stability (D-54), logging like the best apps, tap budgets |
| 005 Polish | 1.4.2–1.4.4 | Shorter Claude loop, photo handoff (off by default), brand mark, reminder fixes |
| 006 Food bank | 1.5.0 | 246 bundled basic foods, usual-now, repeat yesterday |
| 007 One add | 1.6.0 | One add flow, one meal picker, one save writer, barcode three ways |
| 008 No empty day | 1.7.0 | Close the day, snap for later, yesterday card, "This week: X of Y" (schema 4, backup 3) |
| 009 Medication support | 1.8.0 | The optional module, off by default (schema 5, backup 4) |
| 010 Launch readiness | 1.8.1 | Public signing only on Actions (D-92), safe targets (D-91), private crash reports |
| 011 Calm home | 1.9.0–1.9.1 | Area cards, four tabs, the change bar and a 30-day change list (schema 6) |
| 012 The watch fills in | 1.9.2 | Watch workouts and sleep via Health Connect, Food item rows, damaged-database protection |
| 013 The Kalil bubble | 1.9.3 | Brand, „על קליל“ with how Kalil calculates, safer calculations |
| 014 Pro redesign | 1.9.4–1.9.5 | One colour per area, floating nav + „+“, `KalilChart`, Fasting area; acceptance fixes |
| 015 Data charts | 1.9.6 | Pace and projected goal date, compare, energy balance, calories + weight, zoom |
| 016 Medication area | 1.9.7–1.9.8 | The medication area from zero (schema 7, backup 5); the owner's phone-check fixes (sites, duplicate entries, nav icons) |

## After 1.10.0
- The owner's daily use on the public app; findings become small fix releases (1.10.x) with a regression test each.
- New features start as a new `specs/0NN-*/` folder: spec → owner answers → Goldfish review → tasks → build.

## Backlog (ideas, not committed)
- Voice logging ("I ate…") through the same text-analysis path.
- Wear OS tile for water and fasting.
- Monthly Claude "deep review" session with a trend report.
- A dietitian review of `docs/nutrition-method.md` (until then the app makes no dietitian claim, D-101).
