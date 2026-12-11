# Kalil Constitution

Kalil (קליל) is a single-user, personal Android app that helps its owner lose weight
and keep it off. These principles govern every spec, plan, task and line of code.
When a plan conflicts with this document, the plan changes, not the constitution.

## Core Principles

### I. Data Is Sacred (NON-NEGOTIABLE)

The owner will uninstall, reinstall and update the app many times during development.
No user data may ever be lost.

- Every write to the database MUST also be reflected in at least one off-app copy
  within 24 hours (see Backup Layers in `specs/001-mvp-core/plan.md`).
- Database schema changes MUST ship with a tested Room migration.
  `fallbackToDestructiveMigration` is forbidden.
- On first launch after install the app MUST look for an existing backup and offer
  to restore it before showing an empty state.
- Release APKs MUST always be signed with the same key so updates install in place.
- Backup formats are versioned contracts (`contracts/backup-format.md`); a newer app
  MUST be able to restore every older format.

### II. Deterministic Core, AI at the Edges

Numbers that drive decisions are computed by plain, unit-tested code — never by an LLM.

- Deterministic: calorie targets, expenditure (TDEE) estimation, weight trend, streaks,
  water totals, reminder scheduling, safety floors.
- AI is allowed only for: estimating food from a photo/text, conversational coaching,
  narrative summaries and pattern spotting.
- Every AI estimate is a *proposal*: the owner confirms or edits it before it is saved.
- AI output MUST be parsed against a strict schema; invalid output is rejected, never
  guessed at.
- The app MUST remain fully usable when AI is unavailable (offline, quota, no key).

### III. Local-First, Zero Required Cost

- The phone is the source of truth. Every core feature works offline.
- No paid service is required. Free tiers (AI API, GitHub) are optional enhancers and
  must degrade gracefully when limits are hit.
- No accounts, no own backend server, no analytics, no ads.

### IV. Health Safety and Kindness

People who lose weight often regain it. The app supports sustainable change, not
crash dieting.

- A daily calorie floor exists that neither the algorithm nor AI can go below in a
  weight-loss target, except to stop at maintenance: a weight-loss target is never above
  the estimated maintenance (TDEE), so when the floor is at or above maintenance the
  target is maintenance and the app says so kindly (movement, a professional). New
  profiles get max(1,200, BMR) rounded to 50; a stored floor never changes silently. The
  user can change it in Settings, with a warning. (Amended 1.3.0, 2026-12-03, D-91.)
- Planned weight loss rate is capped at 1% of body weight per week.
- Copy is supportive and non-judgmental: no shaming, no "bad food" labels, no guilt
  messages after over-eating. A missed day is data, not failure.
- After reaching the goal the app switches to maintenance mode rather than stopping.

### V. Low Friction Beats Feature Count

Consistency was the owner's #1 problem. Every feature is judged by whether it makes
daily use easier.

- Logging a known meal: ≤ 2 taps. Logging a new meal by photo: ≤ 20 seconds.
- Water: one tap from the notification itself.
- Reminders are respectful: quiet hours, snooze, and they stop once the action is done.
- Internationalized from day one: **English is the default language**, Hebrew is fully
  supported (including right-to-left layout), switchable in-app. No hard-coded strings;
  every string exists in both languages.

### VI. Spec-Driven, Test-First for Logic

- No feature code without an approved `spec.md` and `plan.md` under `specs/`.
- Every user story is independently testable and shippable.
- All deterministic calculations have unit tests written before implementation.
- Database migrations and backup/restore round-trips have automated tests.

## Technical Constraints

- Platform: Android only. Kotlin, Jetpack Compose, Material 3.
- Persistence: Room (SQLite). Secrets in encrypted storage, excluded from backups.
- Background work: WorkManager; exact reminders via AlarmManager.
- The app calls no AI service. Food recognition runs in the user's own Claude app; Kalil imports its answer and
  saves nothing until the user confirms (D-52).
- Photos are stored locally and compressed. They leave the phone only (a) when the user explicitly shares one to
  their own Claude app, and (b) to the user's private GitHub data repo for Claude review (opt-in, off by default).
  Never to any other destination.
- External AI reviewers (e.g., the hourly Claude task) follow Principle II: they may only
  write *messages and proposals*; the app applies a change only after the owner confirms.

## Release and Workflow

- Flow per feature: `/speckit.specify` → `/speckit.clarify` → `/speckit.plan` →
  `/speckit.tasks` → `/speckit.implement`, one feature branch per `specs/###-name`.
- Versioning: Semantic Versioning (`MAJOR.MINOR.PATCH`). `versionCode` increases
  monotonically. The public APK is built and signed only by the `release` workflow on GitHub Actions, started by
  the owner; it creates the `v*` tag and publishes the release with the CHANGELOG section as notes (D-92).
- `main` is always installable. Work happens on feature branches merged via PR.

## Governance

This constitution supersedes other practices. Amendments require: a written reason,
an updated version number below, and a check of all open specs/plans for conflicts.
Versioning of this document: MAJOR for removed/redefined principles, MINOR for added
principles or sections, PATCH for wording. Every `plan.md` must contain a Constitution
Check that passes before implementation starts.

### VII. Build Like a Senior Engineer

- Reuse before writing (YAGNI — the ponytail ruleset): codebase → Kotlin stdlib →
  AndroidX/Compose → existing dependency → new code. Never at the cost of tests,
  validation, security, accessibility, i18n or data safety.
- Work in small, verified steps using the project skills in `.claude/skills/`
  (`kalil-task`, `kalil-checkpoint`, `kalil-screen`, `kalil-migration`, `kalil-qa`, `kalil-release`).
- UI follows `docs/design-system.md` and `ux-flows.md`; stack and conventions follow
  `docs/stack.md`.

**Version**: 1.3.2 | **Ratified**: 2026-11-07 | **Last Amended**: 2026-12-11

*1.2.0 — English default + Hebrew i18n (replaces Hebrew-only); added Principle VII.*
*1.3.0 — IV: the calorie floor bounds weight-loss targets but a target never exceeds maintenance; per-body default
floor, settable with a warning (D-91, owner-requested research ruling, 010).*
*1.3.1 — PATCH wording: IV opens with a general sentence instead of a personal one (public repo, 010 drift fix).*
*1.3.2 — PATCH wording (1.10.0 docs refresh): the technical constraints and release lines now state decisions the
owner already made — no AI in the app (D-52), photos shared only on an explicit tap (D-64), the public APK only from
the release workflow (D-92) — and VII lists `kalil-qa`. No principle changed; no open spec conflicts.*

*1.1.0 — Photos may be synced to the private data repo (opt-in) for Claude review;
external AI reviewers limited to messages/proposals.*
