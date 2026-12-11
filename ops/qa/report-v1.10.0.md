# QA report — v1.10.0 (the first stable public release)

Date 2026-12-11 · branch `016-medication-area` · method `docs/qa-strategy.md`, skill `kalil-qa`.

## Scope
1.10.0 is the code of 1.9.8 (016 T720–T739) released as one stable version; the only changes are the version number,
the documentation and the README screenshots (taken from the current goldens, sample data). No app code, schema or
backup change: schema 7 (`FROZEN_V7_SHA256` unchanged), backup format 5, `ALGORITHM_VERSION` 1. Flow QA for the code
is in `report-v1.9.7.md` and the 1.9.8 entries of `ops/build-log.md` (T737–T739).

## Gate (fresh: `clean`, `--rerun-tasks`)
| Check | Result |
|---|---|
| ktlint, detekt | green |
| `:core:test` | 1261, 0 failed |
| `:app:testDebugUnitTest` with `verifyRoborazziDebug` | 3329, 0 failed, 1 skipped; all goldens match |
| `:app:lintDebug`, `:app:assembleDebug`, `:benchmark` compile | green |
| `buildSrc` tests (`--rerun-tasks`) | green |
| `qa_coverage.py --check` | 1227/1228 — the missing case is F90 E1 (Macrobenchmark on the phone, as since 1.9.6) |
| Beta `1.10.0-beta.125` | `release_smoke.py` OK, 21.5 MB (budget 30 MB), fixed key 3F:24:7B… |

The same code passed a full gate in T739 (3329, 0 failed) before the version change, so it has passed two full runs.

## Open bugs (`ops/qa/bugs.md`)
0 S1, 0 S2, 0 S3 open. Open S4: BUG-005 (deleted rows kept, deliberate), BUG-026 (a Hebrew macro label cut at 200 %,
backlog), BUG-199 (hero minimum height, deferred by the owner). The release gate (§6) is met.

## Owner check
`ops/manual-tests.md` › "Owner check 1.10.0": the release page, the one-time move from Kalil beta to Kalil (backup →
install next to it → restore), what to set again, and an update over the installed app.
