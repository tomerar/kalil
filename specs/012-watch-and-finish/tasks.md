# Tasks: the watch fills in, plus the 1.9 leftovers (012) → v1.9.2

**Inputs:** [spec.md](./spec.md) (P15, FR-W01…W73, SC-W1…W5) · [plan.md](./plan.md) · [copy.md](./copy.md) ·
[qa-flows.md](./qa-flows.md) (F66–F70) · [mockups.html](./mockups.html) (3 new screens) · 011 ux-flows §13.5 +
`specs/011-calm-home/mockups.html` screen 4 (item rows, approved T600).

**Status:** Ready after: (1) 1.9.1 merged to `main`; (2) STEP 0 (T620). Builders never wait (CLAUDE.md): an open point
takes the recommended option, is logged in `ops/questions.md` ("assumed, to confirm"), and is asked once at the end.

**Rules**
- **No schema change.** Schema 6 and backup format 4 stay. If any task seems to need one → stop that task, log it as a
  question, take the no-schema route (ponytail), continue.
- Pure logic in `:core`, test-first (red → green logged in `ops/build-log.md` under "## v1.9.2 (012)").
- Every write through `ChangeWriter`; the architecture test (R61) stays green.
- **Regression-first:** before T629/T630 touch Food or the tray, pin today's behaviour and tap counts (SC-W2, SC-W5).
- UI per P1–P15, design-system §P, `kalil-screen`: he/en, 200 %, TalkBack, 48 dp, RTL, „…“ quotes, light/dark,
  per-keystroke typing in UI tests.
- Health Connect is faked in tests (an interface over the client; no real HC in unit tests). Never the owner's real data.
- One task = one commit with its id; `[skip ci]`; local gate (D-50).

## Phase 0 — STEP 0
- [ ] **T620 STEP 0** EGM Goldfish review of spec + plan + tasks + qa-flows + copy (`/egm:egm-review`, artifacts in
  `docs/reviews/`); accepted findings → `## Amendments` (binding). Re-check the file:line references against `main`.
  **Health Connect data check:** the owner's Samsung → Health Connect data list is an owner item (screenshot of Health
  Connect › Data and access, or Samsung Health › Settings › Health Connect). Do not wait for it: build everything;
  R67 status lines cover a phone that shares nothing. Also list the existing doors to the barcode scanner (FR-W61).

## Phase 1 — `:core` (test-first)
- [ ] **T621** `WatchWorkouts`: `typeOf` table (FR-W06, unknown → OTHER), filters (FR-W07), typed-wins (FR-W08),
  overlap merge (FR-W09), deterministic ids, insert-if-absent over live/edited/tombstoned (FR-W04), day rule 04:00 and
  DST. ≥ 30 cases.
- [ ] **T622** `SleepNight` (FR-W31: window, union, awake stages, < 60 min = unknown, DST nights, two sources) +
  `SleepLine` (FR-W34: < 6 h, until 14:00, once a day, never on a past day, dismissed day).

## Phase 2 — Workouts from the watch
- [ ] **T623** Manifest permissions + rationale text (plan §2); `HealthConnectWorkouts` reader + import through
  `ChangeWriter` (`Source.HEALTH_CONNECT`, one group per run); `SettingsStore.healthConnectWorkouts`; foreground call in
  `KalilApplication`. Tests with a fake client: import, re-import (no change), edit then re-import (edit kept), delete
  then re-import (stays deleted), typed same day/type (skipped), closed day (imported, FR-W16).
- [ ] **T624** Settings › Health switch „אימונים מהשעון“ + status line + „מה שכבר נכנס נשאר“ (FR-W01, W15);
  Movement link „לחבר את השעון“ with ✕ (FR-W02); Movement-area open triggers import (FR-W03 c). Mockups 1 and 3.
- [ ] **T625** Imported rows: watch mark + „מהשעון“ in Movement and Progress; TalkBack; editor unchanged (FR-W12).
  Counts in week / ring / Claude / repo unchanged in code — add one test per consumer proving an imported row counts
  (FR-W11).
- [ ] **T626** `MovementAlarms`: import before the workout reminder and the 19:00 nudge, 5 s timeout, failure = old
  behaviour (FR-W14). Tests: imported workout today → no reminder; read throws → reminder as today.

## Phase 3 — Sleep
- [ ] **T627** `HealthConnectSleep` + `SettingsStore.healthConnectSleep` + `DeviceLocalStore` values; Settings switch
  „שינה“ + status line (FR-W30, W32, W36). SC-W3 tests: backup JSON, repo export and coach context contain no sleep.
- [ ] **T628** Home sleep line (FR-W34, W35) under the header, below the backup banner; ✕; once per day; until 14:00.
  Mockup 2. Screenshot he/en, light/dark, 200 %.

## Phase 4 — Food item rows (D11-06)
- [ ] **T629** Regression pins first (entry rows' tap counts). Then item rows + group label + item editor with
  „כל הארוחה (N פריטים)“ + item selection (delete/move/copy, split on move, re-join on revert) + bar sentences +
  TalkBack (FR-W50…W55). Per 011 mockup 4. New Food goldens; SC-W5 tap test.

## Phase 5 — Add-flow details (D11-10)
- [ ] **T630** Tray item edit (FR-W60), barcode icon in the field (FR-W61, keep the button if it is the only other door),
  „סרוק עוד“ (FR-W62), 2 s highlight on return with reduced-motion fallback (FR-W63). F63 cases re-run.

## Phase 6 — Corrupt-database protection (A-25)
- [ ] **T631** `SafeOpenHelperFactory` (move aside, never delete; newest 3; marker) + `CorruptDataScreen` (reuse
  NewerDataScreen) + restore latest backup (FR-W70, W71). Fixture: a truncated/garbled `kalil.db` → the file is in
  `files/corrupt/`, the screen shows, restore brings the data back, „התחל מחדש“ asks twice.
- [ ] **T632** Auto Backup exclusions for `restore-safety/` and `corrupt/` + prune to 3 (FR-W72);
  `preserveExisting` reads `source` once (FR-W73). Tests.

## Phase 7 — QA, review, release
- [ ] **T633** QA F66–F70 in seven shapes (`kalil-qa`), registered in `android/scripts/qa_coverage.py` (add
  `specs/012-watch-and-finish/qa-flows.md` to FLOWS); full suite incl. F01–F65 green; SC-W2 regression pins with every
  switch off.
- [ ] **T634** Fresh-context review (`/ponytail-review` + an independent reviewer subagent) and `/egm:egm-drift-report`;
  fix accepted findings; record in `docs/reviews/`.
- [ ] **T635** ✅ Release 1.9.2 (`kalil-checkpoint`, `kalil-release`): version, CHANGELOG (he/en: watch workouts,
  sleep line, item rows, add-flow, safety), README status, `docs/decisions.md` D-95…D-98, `docs/risks.md` R67…R71,
  CLAUDE.md state; local beta (next run number per `ops/local-release.md`); then ONE AskUserQuestion round with the
  "assumed, to confirm" list and the new screenshots (Food item rows, Settings › Health, home sleep line).

## Amendments
(STEP 0 adds here; binding.)
