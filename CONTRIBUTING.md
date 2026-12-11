# Contributing to Kalil

Thanks for helping. Bug reports, ideas, Hebrew and English wording fixes, tests and code are all welcome.

## Before you start
- **Bugs and ideas:** open an issue with the [templates](https://github.com/tomerar/kalil/issues/new/choose).
  Search first — it may already be known.
- **Code:** for anything bigger than a small fix, open an issue first so we can agree on the approach.
- **Security:** see [SECURITY.md](SECURITY.md). Don't open a public issue.

## How changes are planned
Kalil uses spec-driven development:

```text
constitution → spec → plan → tasks → code → QA → release
```

- [`.specify/memory/constitution.md`](.specify/memory/constitution.md): the principles every change must respect —
  no data loss, calculations in a tested pure-Kotlin module, accessibility, i18n, supportive wording.
- Each feature has a folder in [`specs/`](specs/) with its spec, plan, tasks and QA flows (index:
  [`specs/README.md`](specs/README.md)). Feature code traces back to a task there; amendments (A-n) in a feature's
  tasks or spec bind over its first draft.
- Settled decisions are in [`docs/decisions.md`](docs/decisions.md). Please don't re-open them in a PR — open an issue.

## Project map
| Path | What |
|---|---|
| `android/app` | The Android app (Kotlin, Jetpack Compose, Material 3, Hilt, Room, WorkManager, Vico) |
| `android/core` | Pure Kotlin: targets, trend, charts' data, medication week and level, reminder rules, search — no Android, written test-first |
| `android/benchmark` | Macrobenchmark (start-up and scrolling; run on a phone) |
| `android/buildSrc` | Build logic: the food bank asset, the bundled Claude instructions, the release signing guard |
| `android/app/schemas` | Exported Room schemas (1–7) — released versions are frozen |
| `android/scripts` | `qa_coverage.py` (every QA case has a test) and `release_smoke.py` (APK checks) |
| `specs/` | Feature specs, plans, tasks and QA flows — [index](specs/README.md) |
| `docs/` | Stack, design system, copy guidelines, decisions, risks, QA strategy, the nutrition and medication methods |
| `data/food-bank/` | The bundled food bank's sources; `scripts/food_bank/build_bank.py` builds it |
| `skills/` | Instructions used by the Claude app for photo logging |
| `.specify/`, `.claude/skills/` | The constitution and the project's agent skills (task, screen, migration, checkpoint, QA, release) |
| `ops/` | Build log, release steps, manual test scripts, QA reports — [index](ops/README.md) |

Start with [`docs/stack.md`](docs/stack.md) (architecture and conventions) and
[`docs/design-system.md`](docs/design-system.md) (UI).

## Build and test
Requirements: JDK 21 (Robolectric runs on API 36) and the Android SDK (platform 37.1). From `android/`:

```bash
./gradlew :app:assembleDebug                      # debug APK
./gradlew ktlintCheck detekt lint                 # style and static checks
./gradlew :core:test :app:testDebugUnitTest       # unit, Robolectric and Compose tests
./gradlew :app:verifyRoborazziDebug               # screenshot tests against the goldens
./gradlew -p buildSrc test                        # build logic tests
python3 scripts/qa_coverage.py --check            # every QA case has a test
```

On a machine with limited memory, add `--max-workers=2 -Dorg.gradle.jvmargs="-Xmx4g"`. A PR is ready when all of these
pass.

## Rules that keep users' data safe
- **Never edit a released Room schema or migration.** A schema change is a new migration plus a migration test.
- **Backup format** changes follow
  [`specs/001-mvp-core/contracts/backup-format.md`](specs/001-mvp-core/contracts/backup-format.md), with a converter
  and a fixture, so older backups keep restoring.
- **Numbers live in `:core`**, with tests written first. The UI only shows them.
- **Never commit secrets** (API keys, tokens, release keystores).
- Don't change the app ids or the signing setup — a new key forces users to uninstall and lose their data.

## UI and wording
- Every string goes in `values/strings.xml` **and** `values-iw/strings.xml` (Hebrew). A parity test checks both.
- Use start/end, never left/right; test in Hebrew (RTL), dark theme and 200 % font size.
- Touch targets of at least 48 dp, labels for TalkBack, no meaning carried by color alone.
- Wording is short, kind and never judgmental — see [`docs/copy-guidelines.md`](docs/copy-guidelines.md).
- Health copy must not give medical advice or recommend doses.
- A changed screen needs updated screenshot goldens: `./gradlew :app:recordRoborazziDebug`, and check each changed image.

## Releases
Version numbers live in `android/version.properties`. The public app (`app.kalil`) is built, signed and published only
by the **release** workflow on GitHub Actions, run by the maintainer: it refuses a missing `CHANGELOG.md` section, an
existing tag or the public debug certificate. Beta and dev builds are internal artifacts, never a release. The local
check list before a release is in [`ops/local-release.md`](ops/local-release.md).

## Pull requests
- One focused change per PR, against `main`, with tests.
- Describe what changed and why, and link the issue or task.
- Use sample data only in tests, fixtures and screenshots — never real personal or health data.
- By contributing, you agree that your contribution is licensed under the [GPL-3.0](LICENSE).
