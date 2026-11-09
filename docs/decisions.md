# Decision Log (ADR-lite)

Every significant decision made with the owner during the architecture session
(2026-11-07), with the reason. Builders: these are settled — don't re-litigate them; if
one looks wrong, write it in `ops/questions.md` and follow it anyway.

| # | Decision | Why | Where it lives |
|---|---|---|---|
| D-01 | Native Android only: Kotlin + Jetpack Compose + Material 3 | Owner uses only Android; needs exact alarms, Health Connect, SAF, notification actions | `docs/stack.md` |
| D-02 | Local-first: Room is the source of truth; no own backend, no accounts | $0, offline, privacy | Constitution III |
| D-03 | **Four backup layers** (Room → folder JSON snapshots via SAF → Android Auto Backup → private GitHub data repo) | Owner will uninstall/reinstall often; Auto Backup timing is not controllable | `plan.md` §1, `contracts/backup-format.md` |
| D-04 | **One permanent signing key**, created once, stored in GitHub secrets + owner's password manager | Same signature = updates install in place = no forced uninstall = no data loss | `tasks.md` T005/T010 |
| D-05 | Restore-first onboarding (offer restore before anything else) | Reinstalls must never start empty by accident | `ux-flows.md` §9 |
| D-06 | Deterministic core in pure-Kotlin `:core`, test-first; AI only proposes | Owner asked for "AI + deterministic processes"; numbers must be trustworthy | Constitution II |
| D-07 | Adaptive TDEE (MacroFactor-style) implemented as plain code, weekly, ±150 kcal/week clamp, 1%/week pace cap, 1,500 kcal floor | Static formulas are often hundreds of kcal off; safety for a regain-prone owner | `plan.md` §2 |
| D-08 | Photo AI = **Gemini Flash free tier**, behind a swappable `AiProvider` | Best free vision API; Claude subscription cannot be used as an app API key | `research.md` D4 |
| D-09 | Photo estimates always need confirmation + "oil/butter/sauce?" step + personal food library | Research: photo apps underestimate ~⅓; hidden oil is the main error | `spec.md` US1 |
| D-10 | **Claude companion = hourly scheduled task (07:00–23:00) on the owner's Max plan**, reading/writing the private `kalil-data` repo | Uses the existing subscription at $0 extra; Claude acts as the "dietitian" reviewing Gemini, water, fasting, workouts | `spec.md` US8, `contracts/data-repo-layout.md`, `ops/claude-review-prompt.md` |
| D-11 | Claude's messages are delivered **only inside Kalil** (notifications + feed), as structured cards | Owner wants accurate info, at the right time, in the right structure | `spec.md` FR-082–084 |
| D-12 | Notifications are the core motivation tool: **up to 6 Claude messages/hour**, no daily cap, habit reminders uncapped, intensity default "Intense", adapt when ignored; nothing at night | Owner explicitly rejected a low cap — notifications drive his actions | `spec.md` FR-083/086 |
| D-13 | Claude companion ships early (**v0.2.0**) | Highest-value differentiator; also an extra backup layer | Release mapping |
| D-14 | Fasting: both eating cut-off and intermittent fasting (16:8 etc.), optional, never below calorie floor | Owner asked for both | `spec.md` US4 |
| D-15 | Workouts: running + gym + home, **3/week**, plus **micro-workouts** through the day (e.g., 10 push-ups) | What worked for the owner before + his request | `spec.md` US6 |
| D-16 | Device: **OnePlus 10T** → battery-optimization exemption in onboarding + reminder reliability check | OxygenOS aggressively kills background work | `spec.md` FR-024 |
| D-17 | **English default, full Hebrew (RTL)** i18n, in-app switch | Owner's request; done properly with resources, plurals, bidi | Constitution V, design-system §11 |
| D-18 | Visual language: Kalil green, fixed semantic data colors, no red for eating more, Rubik font, remaining-centric Today, camera-first FAB, 3 daily rings | Research of Cal AI, MacroFactor, Zero, Apple rings, Duolingo, Noom — good parts only | `docs/design-system.md`, mockup canvas |
| D-19 | Mockup canvas approved **as a starting point** (2026-11-07) | Owner: "looks good as a start" | design-system §3.1 link |
| D-20 | Spec-Driven Development (Spec Kit layout) + project skills + **ponytail** (YAGNI) | Senior-level, verifiable, resumable work by an autonomous builder | Constitution VII, `CLAUDE.md` |
| D-21 | APKs via GitHub Actions: dev pre-release on every merge to `main`; owner tags `v*` releases after testing | Installable builds without Play Store; owner stays in control of "real" releases | `plan.md` §6 |
| D-22 | Health safety: 1,500 kcal floor, ≤1%/week loss, kind copy, maintenance mode with regain alert | Regain history; sustainable change | Constitution IV |
| D-23 | Questions to the owner are always **multiple-choice** | Owner preference | `CLAUDE.md` |
| D-24 | versionCode `base*1000+n` (dev `n≤998`, release `999`), dev after a tag = next patch | Tagged release must always install over dev builds (no downgrade → no uninstall) | spec › Clarifications 2026-11-08 |
| D-25 | Build/CI on JDK 21 runtime, bytecode JVM 17; UI/migration tests under Robolectric | Robolectric SDK 35+ needs JDK 21; no emulator in CI | `docs/stack.md` |
| D-26 | **Full QA by flow** in six shapes (good, bad, mixed, edge, interruption, recovery) + i18n/a11y/theme/perf passes; Phase 12 before "stable" | Owner asked for complete, professional QA | `docs/qa-strategy.md`, `qa-flows.md`, `tasks-qa.md`, skill `kalil-qa` |
| D-27 | **Prevention first**: risk register R01–R19 with prevention + detection + test, reviewed every release | Owner: "prevention is better than cure" | `docs/risks.md` |
| D-28 | Roadmap gates: 001 → Phase 12 QA (stable) → **002 design refresh immediately** (prep in parallel) → Kalil 1.0 → live use | Owner: don't live with a half-nice product; stability gate still required before 002 | `docs/roadmap.md` |
| D-29 | 002 decisions: wait for material3 1.5 **stable**; **no companion**; themes = Kalil + Forest/Ocean/Sunset/Mono; top priorities bento Today, motion/haptics/transitions, fasting Live Update, Weekly Story + Life modes | Owner answers 2026-11-08 | `specs/002-design-refresh/spec.md` |
| D-30 | 002 approved; mockups reviewed by an independent reviewer and fixed | Owner approval 2026-11-08 | `specs/002-design-refresh/` |
| D-31 | Lock screen: P1 = ongoing countdown notification (owner's OnePlus 10T stays on Android 15); Android 16 Live Update is a bonus | Device won't get Android 16 (reported) | 002 spec US-D6, FR-D07 |
| D-32 | Bento with **fixed anchors** (hero, NextActionCard, water, FAB, nav) + one spotlight; re-layout on resume only | Muscle memory, ≤ 1.5 s to log water | 002 FR-D05 |
| D-33 | Data colors fixed (not harmonized) + ΔE distinctness and contrast tests; theme seeds Forest=moss, Ocean=teal, Sunset=plum | Meaning must never blur across themes | design-system-v2 §A–B |
| D-34 | Rings never mirror in RTL; bidi-isolated signs; localized compact numbers | Correct Hebrew reading | design-system-v2 §G |
| D-35 | Value spring (no overshoot) for numbers; CONFIRM haptic on commit; KalilHaptics API table | Data integrity in motion; responsiveness | design-system-v2 §C–D |
| D-36 | Life modes change logic in a small, tested way (exclude non-normal days from adaptive TDEE, pause streaks) | Kindness without corrupting the algorithm | 002 FR-D09 |
| D-37 | Builder flow: 001 → Phase 12 stable → 002 Phases 13–16 → v1.0.0 in one continuous plan | Owner: no waiting period | `ops/finish-all-prompt.md` |
| D-38 | Weekly summary Sunday 21:00; daily summary 22:00 (outside quiet hours); 23:00 run = bookkeeping | Owner choice + quiet-hours conflict found in QA | `ops/architect-answers-2026-11-08.md` A1–A2 |
| D-39 | Claude corrections carry `basedOn.entryUpdatedAt`; exact staleness, time-window fallback | Never apply a correction to a meal the owner already changed | `contracts/data-repo-layout.md` |
| D-40 | Tombstones and photos kept forever by default | Old backups must never resurrect deleted data; storage is cheap | `data-model.md` |
| D-41 | R17 owner = monthly maintenance builder session | Library/platform drift needs a named owner | `ops/monthly-maintenance-prompt.md` |
| D-42 | 001 QA carry-overs run as 002 Phase 12.5 (v0.7.2) before design work | Fix known S4s before adding UI surface | `specs/002-design-refresh/tasks.md` |
| D-43 | Alpha channel: a fixed, non-secret debug key in the repo (`android/app/alpha-debug.keystore`, passwords "android"); dev-build publishes `alpha-N` pre-releases of app id `app.kalil.dev` while release secrets are absent. Updates install over and keep data. Moving to the release app later = Backup › Restore. | Owner 2026-11-08: start real use now, no secrets setup | `.github/workflows/dev-build.yml` |
| D-44 | Beta channel for daily use: `beta-build.yml` builds an optimized (R8) APK, app id `app.kalil.beta`, fixed alpha key, on every version bump on main (or by hand); published as the repo's "Latest" release. Alpha (`app.kalil.dev`, every merge) is for trying new builds. Data moves between them via Settings › Backup (same backup folder → Restore). | Owner 2026-11-08: a stable app to use every day + a test app | `.github/workflows/beta-build.yml` |
| D-45 | Actions budget: CI runs on push only (no duplicate pull_request run); CI debug-APK artifacts kept 2 days; dev-build uploads no artifact (alpha release replaces it) | Private repo on GitHub Free = 2,000 min + 500 MB artifacts/month; ~1,140 min used by 2026-11-08 | `.github/workflows/` |
| D-46 | Crash reports: local, no service — written on crash to internal storage, exported on next start to `Download/Kalil/` and `<backup>/logs/` (`app.kalil.diagnostics.CrashLog`). Crashlytics/Sentry rejected for now: account + third-party data, and the architect can't read their consoles; the file can be attached in chat. | Owner 2026-11-08 after the onboarding crash | `ops/install-guide.md` |
| D-47 | 003 Easy Mode approved: principles P1–P7 (no guessing, app fixes what it can compute, errors are help, never strand in Settings, visible not hidden, nothing half-set-up shown as working, one name). Photo-key step in onboarding; Claude tab hidden until set up. Phase 17 → v1.1.0, Phase 18 → v1.2.0, by the builder | Owner's first install of 1.0.1; audit of 63 findings | `specs/003-easy-mode/` |
| D-48 | Seventh QA shape "first-time" + input realism (real touches, per-keystroke typing, double permission denial, Hebrew) | 1.0 passed 176 correctness cases yet failed comprehension | `docs/qa-strategy.md` |
| D-49 | Photo AI stays Gemini free tier only for now. Backlog (after 1.2.0, only if Gemini quota/quality becomes a problem): generic OpenAI-compatible provider with automatic fallback (Groq first; NVIDIA/GLM/OmniRoute possible via Advanced), validated on real meal photos. OmniRoute rejected as a requirement: needs a self-hosted always-on server | Owner 2026-11-08 after comparing NVIDIA, Groq, Z.ai, OmniRoute | `docs/decisions.md` |
| D-50 | When GitHub Actions minutes run out (Nov 2026) and the owner chooses not to pay: the builder gates locally (fresh, `--rerun-tasks`), merges via REST, builds the beta locally with the fixed key (run numbers 100+) and publishes it as Latest via REST; fallback = APK as a chat file | Owner 2026-11-09, after Actions quota ran out right after 1.2.0 | `ops/local-release.md` |
| D-51 | Gemini reliability hotfix (003 Phase 19, v1.2.2): classify every AI failure and show it plainly with diagnostics; control thinking per model family; stable default model with tested fallback; fatal vs retryable per kind | Owner's valid key failed with an ambiguous "no internet or quota"; review G1–G10 | `specs/003-easy-mode/gemini-review.md` |
| D-52 | Food recognition moves to the owner's Claude app: skill `kalil-meal` returns a `kalil` JSON block; Kalil imports it via Share (clipboard fallback), validates and asks to confirm. Gemini is removed from the app (supersedes D-49, Phase 19c) | Owner 2026-11-09: Claude recognizes better; $0 on Max; no keys | `contracts/claude-meal-share.md` |
