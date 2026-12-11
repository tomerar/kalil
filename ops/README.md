# ops — how Kalil is built, checked and released

| File | What it is |
|---|---|
| [local-release.md](local-release.md) | The local gate (the merge check) and the release steps; the public app ships only through Actions › release (D-92) |
| [build-log.md](build-log.md) | Every task's build record: red → green, gate results, betas |
| [manual-tests.md](manual-tests.md) | Scripted checks on a real phone (owner checks per release, device-only QA cases) |
| [qa/](qa/) | `bugs.md` (every bug with its regression test), `coverage.md`, QA reports per release, fix-pass plans |
| [questions.md](questions.md) | Open points a builder assumed (the recommended option) and the owner's answers |
| [install-guide.md](install-guide.md) | Installing, updating, moving data between phones and apps |
| [create-signing-key.sh](create-signing-key.sh) | Makes the release signing key and prints the 4 Actions secrets (the key never enters the repo) |
| [claude-review-prompt.md](claude-review-prompt.md), [claude-scheduled-task.md](claude-scheduled-task.md), [kalil-data-README.md](kalil-data-README.md) | The optional Claude companion: the hourly review's instructions, how to schedule it, the data repo's README |
| [monthly-maintenance-prompt.md](monthly-maintenance-prompt.md) | The monthly dependency-upkeep session |
| [architect-answers-2026-11-08.md](architect-answers-2026-11-08.md) | The record behind D-38…D-42 |

The one-off builder prompts used to build each feature (1.0–1.9.x) were removed in 1.10.0: their work is in the specs,
the build log and the CHANGELOG, and the files are in git history.
