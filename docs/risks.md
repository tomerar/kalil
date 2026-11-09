# Risk Register & Prevention ("prevention is better than cure")

A pre-mortem: *imagine it's three months from now and Kalil failed — why?* Each risk has
a **preventive control** (stop it happening), a **detective control** (notice early) and a
**test** (prove the control works). Review this file at every release checkpoint.

| # | Risk | Likelihood · Impact | Prevention | Detection | Test |
|---|---|---|---|---|---|
| R01 | **Signing key lost** → updates need uninstall → data loss risk | Med · Critical | Key in GitHub secrets + owner's password manager; `create-signing-key.sh REUPLOAD=1` documented | Release workflow fails loudly if secrets missing; build log owner action #1 until confirmed | F13 G1/B1 |
| R02 | **Fine-grained GitHub token expires** (they have an expiry date) → Claude sync silently stops | High · Major | Settings stores the token's expiry date; reminder 14 and 3 days before; docs recommend max allowed expiry | 401 → banner on Today + Settings status; Claude review log shows "no new data for 24 h" | F07 B3 |
| R03 | ~~Gemini free tier changes / quota~~ — **retired by D-52 (1.3.0)**: recognition runs in the owner's Claude app (Max plan), Kalil calls no AI. New residual risk: the Claude app or the `kalil-meal` skill changes its answer format → the parser says so plainly (`v` check, "cut off", "no block") and manual entry always works | Low · Minor | Versioned block (`v`), tolerant parser, manual path | F05 B1/B3 tests on every build | F05 B1, B3, R1 |
| R04 | **OnePlus kills alarms** → reminders don't arrive (motivation engine fails) | High · Major | Battery exemption onboarding, exact alarms, re-arm on boot/update | Reliability check (scheduled vs fired), weekly self-check notification if misses > 20% | F06 B1, R1 |
| R05 | **Room migration bug** wipes or corrupts data | Low · Critical | `kalil-migration` skill, no destructive fallback, migration tests with real-shaped rows | Startup integrity check (row counts vs last backup manifest) | F13 E1, F02 E1 |
| R06 | **Backup silently stops** (folder permission lost after OS update) | Med · Critical | Persisted URI permission, write verification | "Last backup" age > 24 h → Today banner; Claude sees stale `snapshot` | F03 B1 |
| R07 | **Photo storage grows** until phone storage is full | Med · Major | Compression ≤ 300 KB, retention setting (keep photos 180 days by default, data forever), storage meter | Settings shows storage used; warning at 1 GB | F03 B2 |
| R08 | **Photo AI underestimates** → plateau and frustration | High · Major | Oil question, library learning, Claude hourly corrections, adaptive TDEE self-corrects | Weekly: logged vs trend-implied intake gap shown in Insights | F05, F08 G1 |
| R09 | **Notification fatigue** → owner mutes Kalil | Med · Critical | Intensity setting, dedupe, bundling, quiet hours, Claude adapts after 3 ignores | Outcome tracking (acted/ignored); if ignore rate > 70% for 3 days, Claude proposes calmer intensity | F07 E1, R1 |
| R10 | **Claude scheduled task stops** (plan limits, task disabled) | Med · Major | Short runs (diff only), instructions versioned, docs to recreate | App shows "last Claude review"; > 3 h during the day → Settings warning | F07 |
| R11 | **Prompt injection / bad data** in outbox or AI output changes numbers | Low · Major | Strict schema + `NutritionValidator`, proposals only, owner taps to apply | Rejected-message log | F07 B1–B2, F05 B3–B5 |
| R12 | **Secrets leak** (logs, exports, data repo, crash text) | Low · Critical | Tink-encrypted store, excluded from backups, redaction in logger | Automated grep test over every exported artifact | F12 B1 |
| R13 | **Time bugs** (day boundary, travel, DST elsewhere) | Med · Major | `LogicalDay` + injected `Clock`, tz offset stored per entry | Persona "traveller" fixture | F04 E1, F09 E1 |
| R14 | **Owner disengages after a bad week** (regain history) | Med · Critical | Kind copy, no shame, streak grace, Life modes (002), maintenance mode | Claude watches logging gaps > 2 days → gentle check-in | F08 M1 |
| R15 | **Health-safety rule bypassed** (very low intake) | Low · Critical | Floor enforced in `:core`; fasting auto-disable; Claude must not propose below floor | Claude ALERT on 3 days < floor; unit tests on every path that sets a target | F01 E1–E2, F09 B1 |
| R16 | **APK too large / slow** | Med · Minor | R8 + resource shrinking with smoke test (T092), baseline profiles | CI APK size check fails > 40 MB; Macrobenchmark | Polish |
| R17 | **Library/platform churn** (material3 1.5, Android 16/17, Glance) | High · Minor | Pin versions, upgrade in dedicated PRs with screenshot diffs | Renovate-style monthly check task | Screenshot suite |
| R18 | **Scope creep before stability** (002 started too early) | Med · Major | Roadmap gate: 002 starts only after Phase 12 QA green + owner sign-off | Architect review | Roadmap |
| R20 | **Design refresh breaks muscle memory or readability** (moving tiles, hidden text, low contrast) | Med · Major | Fixed bento anchors, re-layout on resume only, occlusion + contrast + ΔE tests (FR-D04, FR-D13) | Screenshot matrix in CI; owner side-by-side rating | F14, F15 |
| R21 | **Lock-screen feature invisible on owner's device** (no Android 16) | High · Major | P1 fallback ongoing notification; Live Update only as bonus | F19 on Android 15 device script | F19 G1/B1 |
| R22 | **Animation hurts data trust** (overshoot shows wrong values) or performance | Med · Minor | Value spring (no overshoot), Macrobenchmark jank < 1%, reduce-motion paths | Benchmarks in CI | F14 E2, F16 G2 |
| R23 | **A life mode silently hides something important** (left on for weeks, reminders stay muted) | Med · Major | Planned end offered on every start; mode chip always visible on Today; mode ends automatically at its planned end; Claude knows the mode (`profile.json`) | Claude: a mode open > 14 days → one gentle check-in | F17 B1, G1 |
| R24 | **First schema migration (1 → 2) on the owner's alpha** loses or blocks data | Low · Critical | CREATE-only migration, `MigrationTest` with v1 rows + tombstones, exported schema, backups before every update | Startup integrity check (R05); restore from folder backup | F17 R1, MigrationTest |
| R25 | **Celebrations feel childish or nag** (too frequent, over a bad day) | Low · Minor | Earned milestones only, once each, ≤ 1 s, reduce-motion path, kind copy | Owner rating at 1.0; Claude notes if the owner mutes | T236 tests |
| R26 | **Implicit state / concurrent writers** (duplicates, stuck flags, lost reminders, backups overwritten) | Med · Critical | D-54 pattern (sealed state in :core, one writer, idempotent re-arm, inverse Undo) | F28 fake-clock + lifecycle suite; state-machine re-review every release | `docs/reviews/state-machines-2026-11-09.md` |
| R19 | **Single device dependency** (phone lost/broken) | Low · Critical | 4 backup layers incl. GitHub snapshot; restore tested | Monthly "restore drill" reminder | F02 G2 |

## Standing preventive habits
- **Restore drill** monthly: reinstall on a spare profile/device and restore (10 min).
- **Release checklist** always runs `kalil-checkpoint` + `kalil-qa` before merge.
- **Monthly dependency check** in a dedicated PR, never mixed with feature work.
- **Risk review** at every release: update likelihood, add new risks from bugs found.
