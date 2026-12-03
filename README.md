# Kalil (קליל)

<img src="docs/brand/kalil-mark.svg" width="48" alt=""> Icon: the aperture — "snap your food" ([docs/brand](docs/brand/README.md), D-65).

Personal Android weight-loss companion — food logging with Claude, smart reminders,
adaptive calorie targets, workouts and habits. Built for one person. Local-first, $0/month,
developed with **Spec-Driven Development** ([GitHub Spec Kit](https://github.com/github/spec-kit) conventions).

## ⬇️ Download (always the latest)

| | Link | Use |
|---|---|---|
| **Kalil beta** | **[Download APK](https://github.com/tomerar/kalil/raw/downloads/kalil-beta.apk)** — **1.8.0-beta.112 · 2026-12-03** ([version and SHA-256](https://github.com/tomerar/kalil/blob/downloads/README.txt)) | Daily use — a new build with every version |
| Kalil beta (Releases) | [All releases](https://github.com/tomerar/kalil/releases) | Second option — GitHub Releases stop at an older beta while uploads from the build session are blocked; they update again from Dec 1 (D-50). Use the link above. |
| Kalil alpha | [Releases › `alpha-…`](https://github.com/tomerar/kalil/releases) | Try the newest merge (bigger, slower) |

Open the link on the phone (signed in to GitHub — private repo) → install **over** the existing
app. Never uninstall first: your data stays. First-time setup and moving data between apps:
[`ops/install-guide.md`](ops/install-guide.md).

## Status

🧪 **v1.8.0 in testing (beta 1.8.0, run 112, 2026-12-03): optional medication support (009) — off by default; when turned on in Settings: dose log and reminder, protein first and eating enough, side effects and when to call the doctor, medical tasks, a visit summary (text or PDF); walking minutes for everyone. Medication data stays on the phone — never sent to Claude or the data repo. Data change: schema 5 / backup format 4 — install over 1.7.0, data moves over.** 1.7.0: no day stays empty (008) — close the day in the evening with one tap per meal (light / regular / big, „לא אכלתי“, as usual), „צלם לאחר כך“ with all photos to Claude in one round, fill in yesterday in the morning, and „השבוע: 3 מתוך 3“ instead of a streak; an unknown meal never counts as zero. Data change: schema 4 / backup format 3. 1.6.0: one job, one tool (007) — manual entry searches, quick calories from the search, one Claude row, one meal picker, one way to save to My foods. 1.5.0: food bank and smart reuse (006) — 246 basic foods from Israel's national nutrition database, one search in Hebrew and English, „עכשיו בדרך כלל“ in Add food and on Today, „כמו אתמול“, „אל תציע“; foods you log become yours. 1.4.4: hotfix — the Settings › Reminders cards no longer cover the controls, and the weigh-in follows your wake-up time. 1.4.3: the new aperture icon (D-65). 1.4.2: Polish and a shorter Claude loop (005): an OFF-by-default
experiment that sends the meal photo to Claude from Kalil, loop timing in Settings › מתקדם › About › אבחון, words for
the streak and rings, a clearer Progress. Built on 1.4.1 (Snap in Claude copies the instructions, D-60) and 1.4.0.
**Download:** the link above (the `downloads` branch); GitHub Releases update again from Dec 1 (D-50).

## How to log food

The route since 1.4.1 (D-60). Kalil needs no key; the skill is optional.

1. In Kalil tap **+ › צלם ב-Claude** (or long-press +). Kalil copies its instructions for Claude and opens the Claude app.
2. In Claude, paste the instructions at the start of a new chat — **or** paste them once into a Claude Project's
   instructions (Kalil › Settings › זיהוי אוכל › הגדרה חד-פעמית; easier on a computer) and start meal chats there.
3. Attach the photo of the meal (or write what you ate) and send.
4. Claude answers in one short Hebrew line with a block for Kalil. Tap **Share → קליל** on that answer.
   Copied it instead? Kalil offers *"העתקת ארוחה מ-Claude — להוסיף אותה?"*, or tap **+ › הדבק מ-Claude**.
5. Kalil shows **ארוחה מ-Claude**: the items, Claude's count and note. Fix anything, then **אשר**. Nothing is saved
   before that. Corrections in Claude come as a new complete block — share the latest one.
6. Barcode, recent foods and manual entry are still in the + menu.

**Without Claude (1.5.0, 006):** the meal's **+** opens **Add food**. On top, **עכשיו בדרך כלל** (usual now): what you
usually eat at this hour, with **כמו אתמול** (yesterday's meal) as the first row; one tap on **+** logs your usual
amount. Type in the search box to search your foods (**שלך**) and the built-in **food bank** of 246 basic foods
(**בסיסי**, Israel's national nutrition database, USDA as fallback) in Hebrew or English. A bank food you log becomes
yours; foods you type in by hand are remembered. On **Today**, the current meal shows up to 3 usual chips — one tap
logs it. A suggestion's ⋮ (or a long-press on a Today chip) → „אל תציע“; Settings › מתקדם › לא מוצעים brings it back.

**Optional:** already use Claude skills on a computer? The skill [`skills/kalil-meal`](skills/kalil-meal/README.md) does
the same as the pasted instructions. **Experiment (1.4.2, OFF by default, D-64):** Settings › זיהוי אוכל › „ניסוי: שליחת
תמונה ישירות ל-Claude“ lets Kalil take or pick the photo and send it to Claude together with the instructions; the
copy-and-open route above stays one tap away („לא עבד? העתק הוראות“). The owner verifies it on the phone
(`ops/manual-tests.md` › M-HANDOFF) before it may default to on.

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
| [`specs/006-food-bank/`](specs/006-food-bank/) · [`data/food-bank/`](data/food-bank/README.md) | Food bank and smart reuse (1.5.0): research, spec, tasks, QA flows F34–F36; the bank's source file and maintenance script |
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

**Releases are local (D-50).** GitHub Actions minutes ran out in Nov 2026, so the workflows don't
run. The builder gates locally (fresh, `--rerun-tasks`), merges the PR via the REST API, builds the
beta locally with the fixed key (run numbers 100+) and publishes it as the **Latest** release via
REST. If uploads are blocked, the APK goes to the owner as a chat file. Steps:
[`ops/local-release.md`](ops/local-release.md). Alpha builds are skipped while Actions is down.
Every build is signed with the same fixed key (D-43), so updates install in place and data is
never lost.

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
| v1.1.0–v1.2.0 | Easy Mode (003) |
| v1.2.1–v1.2.3 | Gemini hotfixes (local builds) |
| v1.3.0 | Food recognition in Claude (D-52); Gemini and in-app coach chat removed |
| v1.4.0 | Logging power (004) + stability — in progress |
