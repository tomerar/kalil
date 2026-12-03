# QA report — v1.8.1 (010 launch readiness)

Date 2026-12-03 · builder run T580–T595 · branch `ccr-a6cc6426-ttqle1` · method `docs/qa-strategy.md`, skill `kalil-qa`.
T596 (checkpoint, second gate, fresh-context review, release) is the architect's.

## Scope
010 T580–T595 under Amendments A-1…A-30 and the owner's answers NC-1…NC-6 (all (a)): F53 (first dose already taken),
F54 (night dose times), F55 (a schedule change keeps the history), F56 (notifications denied), F57 (a stranger's first
run). Every earlier flow F01–F52 is re-run by the full suite. Cross-cutting he/en, light/dark, 100/200 %, TalkBack on
the new UI (medication "reminders off" card, first-dose sheet, floor setting, low-goal dialog, About › crash report).

## Coverage (`python3 android/scripts/qa_coverage.py --check`: 748/748, 0 missing, 0 planned)
`specs/010-launch-readiness/qa-flows.md` › "Case catalog": F53–F57 in seven shapes, 45 cases (31 [A], 14 [D]); the
file is in `FLOWS`. Every [A] case has a test whose name carries its id (`ops/qa/coverage.md`). The [D] cases are in
`ops/manual-tests.md` › "QA pass 1.8.1" for the owner on a phone: F53 I1/U1, F54 I1/U1, F55 R1/U1, F56 E3/I1/U1,
F57 M1/E1/I1/U1 (process kill, reboot at night, Doze, exact-alarm revoke, rotation, a stranger's run).

## Bugs found in the pass (all fixed, each with its test)
- **F55 E1 — a schedule change on the due day after the dose was taken moved today to the new plan** (the morning
  dose then counted as extra in the visit summary). Red: `T586ScheduleTimelineTest › F55_E1 … today stays under the
  old plan, the new from tomorrow`, `T586ScheduleChangeRepoTest › F55_E1 … that dose counts under the old plan`. Fix:
  `ScheduleTimeline.append(keepToday)`, true when today's scheduled dose already has a row. No schema/backup change.
- **Lint NewApi (error)** — T594's `BackupIo.readCapped` used `InputStream.readNBytes` (API 33, min is 29): a crash on
  Android 10–12 at import. Now a buffered loop with the same 50 MB cap (`T594InputLimitsTest` green).
- **Hebrew jargon** — T591's `sync_intro` said „הסנכרון“ (`CopyLintTest › F31_G1 F31_B1` red) → „ההעתקה הזו לבדה…“;
  `settings_claude_sync_*_he` re-recorded and read at native size.
- **Test race** — `T404DeleteAnyWayTest › F23_U1 F24_U1 … swipe hint` failed alone too: the setting was asserted, then
  the UI one frame early (as F26_U1 in T595). It now waits for the UI; green twice alone and in the full suite.
- Lint/detekt debt from the 010 code, no behaviour change: helpers for complexity, `MedDeviceEffects` (view model back
  to 9 parameters), `AlarmCoordinator.recompute(onlyIfNotifyChanged)`, long names and lines wrapped.

## Hard rules checked
- Schema 5 frozen (`FROZEN_V5_SHA256` green), no migration, no destructive fallback.
- Backup format 4 unchanged, goldens byte-identical (A-14 keeps `geminiModel`/`aiEnabled`); A-12: a text-only dose
  history is byte-identical to 1.8.0's, and 1.8.0's parser reads the new timeline.
- D-80: Kalil asks *when*, never how much; tests type only „כפי שנרשם“. Medication data stays out of the data repo,
  Claude and crash reports (009 suites green). Nothing hard-deleted; no secret; `alpha-debug.keystore` untouched.

## Gate (end of T595)
| Step | Result |
|---|---|
| `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks` | ktlint ✓, detekt ✓, lint 0 errors (85 warnings, 5 hints); `:core` 805/805; `:app` 1734 (1 skipped) — run 1: lint NewApi + CopyLint (fixed, re-run); run 2: 1 failure T404 F23_U1/F24_U1 (fixed) |
| `-p buildSrc test` | 20/20 |
| `:app:verifyRoborazziDebug :app:assembleDebug` | ✓ — the whole app suite again: 1734, 0 failed, 1 skipped; every screenshot matches; debug APK built |
| `qa_coverage.py --check` | 748/748 |

## First-time read (D-48)
Hebrew and English PNGs read at native size for the new UI (`med_reminders_off_*`, `settings_claude_sync_*`, setup
floor and low-goal states): 0 S1/S2. Supportive, plain copy; bidi-isolated numbers; „…“ quotes in Hebrew.

## Deferred (with reason)
- A-25 rest (corrupt-file keep-aside callback, `restore-safety/` Auto Backup rules, `preserveExisting` single read):
  touches the open/restore path guarded by the schema freeze and backup goldens; backlog (`ops/questions.md` [T593]).
- README/SECURITY download links and the `downloads` branch README: T596 (A-4, A-15), after the owner's release run.

## Owner actions
`ops/build-log.md` › "Owner actions (v1.8.1)" 1–8.
