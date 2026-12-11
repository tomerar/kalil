# QA Strategy — Kalil

How we prove Kalil works before the owner trusts it with his health data. Binding for
the builder (skill **`kalil-qa`**) and for every release gate. Flow-by-flow cases (F01–F97) live in each
feature's `qa-flows.md` (`specs/001-mvp-core/` … `specs/016-medication-area/`); `android/scripts/qa_coverage.py --check`
proves every case has a test or a scripted manual step.

## 1. Principles
1. **Flows, not screens.** We test what the owner *does* (log lunch from a notification
   while offline), end to end, not isolated widgets.
2. **Every flow is tested in 7 shapes** (below; *first-time* added 2026-11-08, D-48). A flow with only a happy path is untested.
3. **Data safety outranks everything.** Any defect that can lose, corrupt or silently
   change user data is S1 and blocks release.
4. **Automate what repeats, explore what's new.** Deterministic rules → unit tests;
   flows → Robolectric/Compose UI tests; device-only behavior → scripted manual tests;
   new features → time-boxed exploratory sessions.
5. **Prevention before detection** — see [`docs/risks.md`](risks.md): each top risk has a
   preventive control *and* a test.

## 2. The seven flow shapes

| Shape | Question it answers | Examples |
|---|---|---|
| **Good flow** (happy path) | Does the intended path work, fast and correctly? | Snap in Claude → share the `kalil` block → confirm → ring updates |
| **Bad flow** (negative) | Does every failure fail *safely and kindly*? | No network, 429 quota, invalid JSON, denied permission, wrong token, 900 kg typo |
| **Mixed flow** | Do features work *together* and in sequence? | Log meal during a fast → check-in → Claude correction → accept → backup → restore |
| **Edge flow** (boundaries) | Do limits and odd values behave? | 03:59 vs 04:00 day boundary, 0/max grams, 30 entries in a day, empty states, first day ever |
| **Interruption flow** | Does it survive real life? | App killed mid-analysis, reboot, update over old APK, rotation, process death, low battery, airplane mode toggles, permission revoked in Settings |
| **Recovery flow** | After something broke, can the owner get back to a correct state? | Restore after reinstall, retry after quota, re-grant folder, re-enter token, undo delete |
| **First-time flow** (comprehension) | Would a non-technical, Hebrew, first-time user know what to do on every screen — without guessing? | Fresh install, no instructions; errors name the field and the fix; every Settings hand-off explains, deep-links and confirms; nothing half-set-up looks "working"; Easy Mode principles P1–P7 (`specs/003-easy-mode/spec.md`) |

**Tap budgets and gestures (D-53):** core actions are measured against the budgets in
`specs/004-logging-power/spec.md`; every gesture needs a visible alternative, a one-time hint, no conflict
with system/back gestures, correct RTL direction and a TalkBack action.

**Input realism (D-48):** UI tests use real touch input (`performTouchInput`), type numeric fields one
character at a time (incl. deleting back to empty), deny permissions twice, and run in Hebrew. Two 1.0
bugs (keystroke crash, keyboard trap) slipped past semantic clicks and whole-value input.

Plus cross-cutting passes on every flow: **i18n** (en LTR + he RTL), **accessibility**
(TalkBack, 200% font, contrast), **theme** (light/dark), **performance** (no jank, budgets).

## 3. Test levels (pyramid)

| Level | Tool | Scope | Where |
|---|---|---|---|
| Unit | JUnit 5 + Truth | All `:core` rules, validators, policies, mergers | `android/core/src/test` |
| Integration | Robolectric + Room in-memory + fake HTTP (MockWebServer-style) | Repos, workers, backup/restore, sync, importer, notifications | `android/app/src/test` |
| Flow (UI) | Compose UI test under Robolectric | Each flow's good/bad/mixed paths with fakes | `android/app/src/test/kotlin/app/kalil/<feature>/` (and `qa/` for cross-cutting suites) |
| Screenshot | Roborazzi | Every screen × light/dark × en/he × 100/200% | `.../screenshot/` |
| Contract | Fixture tests | Backup v1+, outbox messages, Claude `kalil` blocks, day files | `src/test/resources/fixtures/` |
| Device manual | Scripts in `ops/manual-tests.md` | Alarms, OEM battery, camera, Health Connect, widgets, real reinstall | OnePlus 10T |
| Exploratory | 30-min charters | New features, risky areas | QA report |

Fakes over mocks: a test clock (QaKit's `TestDb`, fixed Saturday 2026-11-07 13:00 Asia/Bangkok), the `FakeGitHub`
server, `FakeHealthConnect` and `FakeClip`. Tests never hit the real network.

## 4. Severity & priority

| Sev | Meaning | Release |
|---|---|---|
| **S1 Critical** | Data loss/corruption, crash on launch, can't log food, update requires uninstall, secret leak, health-safety rule bypassed (floor/pace) | Blocks |
| **S2 Major** | A flow broken with no workaround; wrong numbers shown; notifications not delivered; RTL broken on a main screen | Blocks |
| **S3 Minor** | Workaround exists; cosmetic issue on a main screen; copy wrong | Fix in next release |
| **S4 Trivial** | Polish | Backlog |

## 5. Bug report template (`ops/qa/bugs.md`)

```markdown
### BUG-### <title>  — S1|S2|S3|S4 — status: open|fixed|verified
Flow: F## (shape: good|bad|mixed|edge|interruption|recovery|first-time)  ·  Build: <versionName>
Steps: 1… 2… 3…
Expected: …        Actual: …
Evidence: test name / screenshot path / log excerpt (no secrets)
Fix: commit <sha> + regression test <name>
```

Every fixed bug gets a **regression test** at the lowest level that reproduces it.

## 6. Release gates
A version may merge to `main` only when:
1. All automated levels green in the local gate (`ops/local-release.md`: unit, integration, flow, screenshot,
   contract, lint) — CI runs only by hand.
2. Every flow touched by the release has all seven shapes covered (automated or scripted
   manual) and marked in the coverage matrix (`ops/qa/coverage.md`).
3. Zero open S1/S2; S3 listed in the changelog.
4. Data-safety suite passes: backup round-trip, all fixtures restore, migration tests,
   update-over-previous-APK test (versionCode increases, same signature).
5. Owner manual script for the release written; QA report `ops/qa/report-vX.Y.Z.md` done.

## 7. Exploratory charters (examples)
- "Explore logging during a busy day: 8 entries, 2 edits, 1 delete, offline lunch, in Hebrew."
- "Explore the first 10 minutes after reinstall: restore paths, permissions, reminders."
- "Explore what happens when Claude and the owner change the same meal within minutes."
- "Explore notifications at the edges: quiet hours start/end, snooze into quiet hours,
  6/hour Claude limit, bundling."
Record notes, findings and new test ideas in the QA report.

## 8. Test data
- `fixtures/personas/`: *new user day 1*, *steady 30 days*, *messy logger (gaps, edits,
  late night)*, *fasting 16:8 for 3 weeks*, *traveller (time zone change)*, *goal reached
  → maintenance*. Generated deterministically by a seed script so every run is identical.
- Never use the owner's real data in tests or screenshots.
