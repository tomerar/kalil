# Roadmap

Single place for "what comes next". Gates are strict: the next stage starts only when the
previous gate is green and the owner signs off.

| Stage | Scope | Gate to pass | Status |
|---|---|---|---|
| **001 · v0.1–v0.7** | MVP: logging, data safety, Claude companion, water & reminders, weight & adaptive target, fasting, workouts, coach | All tasks in `specs/001-mvp-core/tasks.md` | DONE (builder) |
| **001 · Phase 12 QA → v0.7.x stable** | Full QA by flow (six shapes), risk controls, hardening — `tasks-qa.md` | Stable gate in `tasks-qa.md` (100% case coverage, 0 S1/S2, risks covered) + owner QA pass + owner tags | DONE (builder gate green, v0.7.1) — owner QA pass + tag pending |
| **002 · Design refresh → v0.8–v1.0** | `specs/002-design-refresh/`: themes, motion/haptics, bento Today, capture & continuity, fasting Live Update, widgets, charts, Life modes, Weekly Story | **Starts immediately after the Phase 12 stable gate** (owner decision 2026-11-08 — no waiting period). Prep runs in parallel now: design-system v2 + mockups approved → `plan.md` + `tasks.md` for 002 → same QA method per release | **Approved & ready**: spec, design-system-v2, plan, qa-flows F14–F19, tasks T201–T242, mockups (reviewed) |
| **Kalil 1.0** | 002 complete + full QA pass | Release gate + owner sign-off; owner's live use starts on 1.0 (friction notes → `ops/feedback.md` → 1.x) | Merged; hotfixes 1.0.1 (crash, crash reports) and 1.0.2 (keyboard) |
| **003 · Easy Mode → v1.1–v1.2** | `specs/003-easy-mode/`: no-guessing onboarding, day setup that fixes itself, Settings hand-offs, one-tap logging sheet, photo-key wizard, plain Hebrew copy, simple Settings | Seven-shape QA incl. first-time; independent re-audit 0 S1/S2; owner fresh-install acceptance | Merged: v1.1.0 (PR #13), v1.2.x, v1.3.0 Phase 20 (PR #18) |
| **004 · Logging power → v1.4.0–v1.4.1** | `specs/004-logging-power/`: stability D-54 + logging like the best apps (1.4.0), Snap-in-Claude first-time route and targeted fixes (1.4.1). (1.3.0, Claude meal import, was 003 Phase 20, D-52) | Seven-shape QA, fresh state-machine re-reviews, schema 3 frozen | Merged (PR #19, #21) |
| **005 · Polish + shorter Claude loop → v1.4.2** | `specs/005-polish-flow/`: photo handoff experiment (OFF by default), local loop measurement, setup-screen copy, Today header words, Progress "עוד", empty favorites | EGM Goldfish on spec+tasks, regression-first tests, seven-shape QA F30–F33, fresh review after the last fix round, owner runs M-HANDOFF and M-LOOP | **Built 2026-11-12** (T470–T473, T475, T477–T479; T474 skipped, A-22); handoff ships OFF; docs T480; QA T481 done (F30–F33 408/408, `ops/qa/report-v1.4.2.md`); review-1 fix round done; release T482 pending; owner runs M-HANDOFF and M-LOOP before the handoff may default to ON (1.4.3) |
| **014 · A professional tool with a face → v1.9.4** | `specs/014-pro-redesign/`: P17 (one colour per area, data you can read), area colour roles, floating nav + „+“, the bubble in every header (D-104), calorie + macro rings, Food timeline, area screens as one family, `KalilChart` with ranges, scrub and a full view (D-106), the save moment, expressive motion. No schema/backup change | T660–T692, QA F77–F84 green, SC-V1…V9, SC-G1…G3; owner sign-off on device | Specced 2026-12-06 (mockups v4 approved); checked against the 1.9.3 code 2026-12-07; ready to build |
| **1.9.5 · Acceptance fixes** | The 1.9.4 acceptance findings (`docs/reviews/2026-12-08_194-acceptance.md`), branch `fix-1.9.5`, T693 | Fresh check + owner phone check, then Actions › release (public) | In progress (2026-12-08) |
| **015 · Charts you can read, analysis you can trust → v1.9.6** | `specs/015-data-charts/`: P18 (every number shows how it was made), taller charts with a calmer grid, unit, calorie band and crosshair; pace and the projected goal date (D-112); comparison with the period before; energy balance; calories and weight stacked; full view zoom/pan + landscape; every chart incl. Movement and sparklines. No schema/backup change; Vico 3.4.0 | STEP 0 Goldfish (T700), `:core` test-first, seven-shape QA F85–F90, Macrobenchmark, fresh + design reviews, owner phone check | Built 2026-12-09 (local beta 1.9.6-beta.120); waiting for the owner's answers, the phone check and Actions › release |
| **016 · The medication area, from zero → v1.9.7** | `specs/016-medication-area/`: P19; home without medication; a „השבוע“ hero with one action; nearest-dose bookkeeping; quiet evening-before + 3-action dose notification + one follow-up; berry colour; estimated level (D-120) + weight by dose; hunger, hard days, short cards; Tools; supply. Schema 7 + backup format 5 | STEP 0 Goldfish (T720), `:core` test-first, kalil-migration, seven-shape QA F91–F97 + F46–F53 re-run, fresh/design/drift reviews, the owner's one-week phone check (SC-MA9), then Actions › release | Built 2026-12-11 → v1.9.7 (T720–T736; local beta 1.9.7-beta.121); next: the owner's one-week phone check (SC-MA9), then Actions › release |

## How 002 runs
**First: Phase 12.5 carry-over → v0.7.2** (T250–T259: weekly/daily summary timing, conflict
drafts, transactional save, S4 fixes, onboarding day-setup, safety-copy list, `basedOn`) —
see `ops/architect-answers-2026-11-08.md`. Then T201.

The builder continues from the 001 stable gate straight into `specs/002-design-refresh/tasks.md`
(prompt: `ops/finish-all-prompt.md`). Original prep steps (done 2026-11-08):
1. Architect: update `docs/design-system.md` → v2 (motion spec, haptic vocabulary, themes,
   bento rules, shape usage) using `specs/002-design-refresh/research.md`.
2. Architect: new mockup canvas (bento Today in 3 states, Review with floating toolbar,
   theme picker, Weekly Story, Life modes, fasting Live Update) → owner approval.
3. Architect: `plan.md`, `data-model` additions (AppearanceSettings, LifeMode,
   WeeklyStory — via `kalil-migration`), `qa-flows.md` additions (F14+), `tasks.md`.
4. Builder: implement with the same skills; material3 1.5 Expressive swap only once
   1.5.0 is stable.

## Backlog (ideas, not committed)
- Voice logging ("I ate…") through the same text-analysis path.
- Wear OS tile for water/fasting.
- Recipe library with per-portion nutrition.
- Monthly Claude "deep review" session with trend report.
- Real-time `ClaudeProvider` using Max API credits (if available) for photo analysis.
