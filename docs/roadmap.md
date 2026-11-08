# Roadmap

Single place for "what comes next". Gates are strict: the next stage starts only when the
previous gate is green and the owner signs off.

| Stage | Scope | Gate to pass | Status |
|---|---|---|---|
| **001 · v0.1–v0.7** | MVP: logging, data safety, Claude companion, water & reminders, weight & adaptive target, fasting, workouts, coach | All tasks in `specs/001-mvp-core/tasks.md` | In progress (v0.3.0 merged) |
| **001 · Phase 12 QA → v0.7.x stable** | Full QA by flow (six shapes), risk controls, hardening — `tasks-qa.md` | Stable gate in `tasks-qa.md` (100% case coverage, 0 S1/S2, risks covered) + owner QA pass + owner tags | Next |
| **Owner live-use period** | 2–4 weeks of real daily use on the phone; Claude hourly review live; collect friction notes in `ops/feedback.md` | No S1/S2 found in daily use; owner OK | After stable |
| **002 · Design refresh → v0.8–v1.0** | `specs/002-design-refresh/`: themes, motion/haptics, bento Today, capture & continuity, fasting Live Update, widgets, charts, Life modes, Weekly Story | design-system v2 + new mockups approved → `plan.md` + `tasks.md` for 002 → same QA method (`kalil-qa`) per release | Spec drafted, owner decisions recorded |
| **Kalil 1.0** | 002 complete + full QA pass + 4 weeks stable | Release gate + owner sign-off | — |

## How 002 will run (prepared now)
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
