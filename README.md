# Kalil (קליל)

Personal Android weight-loss companion — AI photo calorie logging, smart reminders,
adaptive calorie targets, workouts and habits. Built for one person. Local-first, $0/month,
developed with **Spec-Driven Development** ([GitHub Spec Kit](https://github.com/github/spec-kit) conventions).

## ⬇️ Download (always the latest)

| | Link | Use |
|---|---|---|
| **Kalil beta** | **[Download APK](https://github.com/tomerar/kalil/releases/latest/download/kalil-beta.apk)** · [release notes](https://github.com/tomerar/kalil/releases/latest) | Daily use — a new build with every version |
| Kalil alpha | [Releases › `alpha-…`](https://github.com/tomerar/kalil/releases) | Try the newest merge (bigger, slower) |

Open the link on the phone (signed in to GitHub — private repo) → install **over** the existing
app. Never uninstall first: your data stays. First-time setup and moving data between apps:
[`ops/install-guide.md`](ops/install-guide.md).

## Status

🧪 **v1.0.0 in testing — Kalil 1.0** — life modes (sick, travel, break), a Monday Weekly Story and earned celebrations, on v0.10.0 lock-screen fasting, widgets and explorable charts (design refresh part 3), on v0.9.0 bento Today, capture and connected screens, v0.8.0 themes, motion and haptics and v0.7.2: fully QA-tested (176 flow cases in six shapes, risk controls), with your day set up in onboarding; an in-app coach chat and a Sunday weekly review, on top of v0.6.0 workouts (plan, reminders, pace), micro-workouts from the notification and Health Connect steps, on top of v0.5.0 meal times, a kind "I want to snack" flow and fasting (cut-off or 16:8-style windows, never below your calorie floor) plus eating patterns, on top of v0.4.0 weight trend & a weekly adaptive calorie target, v0.3.0 water & reminders and v0.2.0 Claude companion: hourly review via your private `kalil-data` repo,
corrections you approve, timely notifications and a Claude tab (on top of v0.1.0: log food fast and
never lose data). Setup: [`ops/kalil-data-README.md`](ops/kalil-data-README.md) and
[`ops/claude-scheduled-task.md`](ops/claude-scheduled-task.md). Next: polish (Phase 11) and the full QA pass (Phase 12) before 1.0.
Builder progress: [`ops/build-log.md`](ops/build-log.md).

## Where things are

| Path | What |
|---|---|
| [`.specify/memory/constitution.md`](.specify/memory/constitution.md) | Non-negotiable principles (data safety, deterministic core, $0, health safety) |
| [`docs/market-research.md`](docs/market-research.md) | What we learned from MacroFactor, Noom, Cal AI, Lose It, MFP |
| [`specs/001-mvp-core/spec.md`](specs/001-mvp-core/spec.md) | **What & why** — user stories, requirements, success criteria, release mapping |
| [`specs/001-mvp-core/plan.md`](specs/001-mvp-core/plan.md) | **How** — architecture, algorithms, backup layers, AI, CI/APK |
| [`specs/001-mvp-core/research.md`](specs/001-mvp-core/research.md) | Technical decisions & rejected alternatives |
| [`specs/001-mvp-core/data-model.md`](specs/001-mvp-core/data-model.md) | Entities and invariants |
| [`specs/001-mvp-core/contracts/`](specs/001-mvp-core/contracts/) | Backup format, AI schema, Claude memory repo layout |
| [`docs/stack.md`](docs/stack.md) | Tech stack, architecture, conventions, budgets |
| [`docs/design-system.md`](docs/design-system.md) | Colors, typography, components, motion, notifications, i18n/RTL |
| [`specs/001-mvp-core/ux-flows.md`](specs/001-mvp-core/ux-flows.md) | Navigation, every screen's hierarchy, key flows |
| [`specs/001-mvp-core/tasks.md`](specs/001-mvp-core/tasks.md) | Ordered task list for the builder |
| [`.claude/skills/`](.claude/skills/) | Project skills: task, screen, migration, checkpoint, release |
| [`docs/product-brief.md`](docs/product-brief.md) | Who Kalil is for and what it must solve |
| [`docs/decisions.md`](docs/decisions.md) | Settled decisions D-01…D-29 with reasons |
| [`docs/roadmap.md`](docs/roadmap.md) | Stages & gates: 001 → QA stable → live use → 002 → 1.0 |
| [`docs/qa-strategy.md`](docs/qa-strategy.md) · [`qa-flows.md`](specs/001-mvp-core/qa-flows.md) | QA method (six flow shapes) and flow case catalog |
| [`docs/risks.md`](docs/risks.md) | Risk register with prevention & detection |
| [`specs/002-design-refresh/`](specs/002-design-refresh/) | Design refresh (approved): spec, design-system-v2, plan, QA flows, tasks T201–T242 |
| [`ops/finish-all-prompt.md`](ops/finish-all-prompt.md) | **Builder prompt: finish 001 → stable → 002 → v1.0.0** |
| [`ops/kickoff-prompt.md`](ops/kickoff-prompt.md) | **The prompt to start a builder session** |
| [`ops/builder-prompt.md`](ops/builder-prompt.md) | Autonomous builder operating manual |
| [`ops/build-log.md`](ops/build-log.md) · [`ops/questions.md`](ops/questions.md) | Builder progress & open questions |
| [`ops/claude-review-prompt.md`](ops/claude-review-prompt.md) | Hourly Claude companion instructions |
| [`CLAUDE.md`](CLAUDE.md) | Instructions/memory for AI coding agents |

## Workflow (Spec-Driven Development)

```text
constitution → specify → clarify → plan → tasks → implement → release (APK)
```

Each feature lives in `specs/###-name/` with its own branch. No code without an approved
spec and plan.

## Releases

APK builds are produced by GitHub Actions: every push to `main` → dev pre-release,
every `v*` tag → release. All signed with the same key so updates install in place and
data is never lost.

| Version | Theme |
|---|---|
| v0.1.0 | Log food (photo/favorites/text) & never lose data — **in testing** |
| v0.2.0 | Claude companion — hourly review, corrections, smart notifications — **in testing** |
| v0.3.0 | Water & reminders — **in testing** |
| v0.4.0 | Weight trend & adaptive target — **in testing** |
| v0.5.0 | Organized eating, mindful snacking & fasting — **in testing** |
| v0.6.0 | Workouts, micro-workouts & steps — **in testing** |
| v0.7.0 | In-app AI coach chat & weekly review — **in testing** |
| v0.7.x | **Stable** — Phase 12 full QA & hardening — **v0.7.1 candidate, owner QA pass** |
| v0.8–v1.0 | Design refresh (002) → Kalil 1.0 |
| v1.0.0 | Stable after 4 weeks of real use |
