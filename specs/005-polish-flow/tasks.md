# Tasks: Polish and a shorter Claude loop (005) → v1.4.2

**Input**: [spec.md](./spec.md), [research.md](./research.md), [gaps.md](./gaps.md), [qa-flows.md](./qa-flows.md).
Status: draft — the builder runs `/egm:egm-review` on this file and the spec first and applies the findings (T4xx amendments
go in a `## Amendments` block at the end, like 004).

**Rules** (same as 004 Phase 23)
- **Schema 3 stays frozen**: no `Migration`, no column; `FROZEN_V3_SHA256` stays green; new DataStore keys are
  device-only, never in `PortableSettings`; backup golden fixtures stay byte-identical.
- Pure logic in `:core`, test-first. **Regression-first**: every fix has a test that fails on 1.4.1 before the fix, logged
  (name of the test, red output line, green output line) in `ops/build-log.md`.
- UI follows `docs/design-system.md` Part A (incl. new §N, P11), `kalil-screen`, i18n he/en, 200 % font, TalkBack labels.
- Copy is supportive and plain (Constitution IV, Easy Mode). No new network calls; photos never leave the phone except
  the user's own tap on "שלח ל-Claude".
- One task = one commit with the task id. Never write code that is not traced to a task here.

**Order** T470 → T471 → T472 → T473 → T475 → T476 → T478 → T479 → T477 → T474 → T480 → T481 → T482 (release).
(Spike first because it decides the shape of T471/T472; the hub change last among UI because it touches the most budgets.)

## Phase 24 — v1.4.2

### A. Shorter Claude loop
- [ ] **T470 [S2] Spike: hand the photo to Claude.** `app.kalil.claude.ClaudeHandoff` (pure intent builder, unit-testable):
  `ACTION_SEND`, `setPackage("com.anthropic.claude")`, `type="image/*"`, `EXTRA_STREAM`=FileProvider URI, `EXTRA_TEXT`=
  `ClaudeInstructions.text()`, `FLAG_GRANT_READ_URI_PERMISSION`, `ClipData` set for the URI grant; resolve check
  (`resolveActivity`/`queryIntentActivities` — `com.anthropic.claude` is already in `<queries>`); ordered fallbacks per FR-P01.
  Tests: intent shape for each fallback; text equals the bundled asset; URI is `content://` never `file://`.
  Behind the device-only flag `handoffEnabled` (default **false**, D-64). Manual protocol `ops/manual-tests.md › M-HANDOFF`
  (owner, OnePlus 10T): the 4 unknowns in research §Unverified, each answered yes/no in `ops/questions.md`.
  **Done when** the builder has unit tests green and the protocol is written; the real-phone answer is the owner's.
- [ ] **T471 [S2] Take or pick the photo.** System camera via the `TakePicture` contract into the existing `cache/capture/`
  path (FileProvider `${applicationId}.files` and `res/xml/file_paths.xml` already share it with the system camera) **and** gallery pick via
  `PickVisualMedia` (two ways, P8). Cleanup worker/on-start sweep: delete files older than 24 h and on "Not now" (FR-P03).
  Tests: cleanup with a fake clock; a cancelled camera leaves no file; no photo is ever inserted in `food_entry`/backups.
- [ ] **T472 [S2] Snap states.** When `handoffEnabled`: Snap › camera/gallery › preview with **שלח ל-Claude** (primary) and
  **לא עכשיו**; after sending, a one-line hint "שלח ב-Claude, ואז שתף את התשובה ל-Kalil". Always visible under the preview:
  **לא עבד? העתק הוראות** (runs the 1.4.1 route). After the first use ask once "זה עבד?" (yes / no); the answer is stored
  (device-only) and written to diagnostics. When off: Snap is exactly 1.4.1. Settings › Claude: the switch, labelled
  "ניסוי: שליחת תמונה ישירות ל-Claude". Hebrew/English copy; screenshots he/en light/dark 100/200 %.
- [ ] **T473 [S2] Loop stats (D-63).** `:core` `SnapLoopStats` (test-first, fake clock): events per FR-P04, loop pairing
  (`snap_tap` → `saved` ≤ 3 h; an orphan `snap_tap` is dropped after 3 h), median and last seven, action counts from the UI.
  App side: device-only DataStore store (bounded to the last 200 events), hooks in Snap, the import banner/share handler and
  the save of a Claude meal, and a `craving_open` event. Settings › Diagnostics row "זמן ממוצע לארוחה דרך Claude" +
  the crash/diagnostic report includes the stats and the handoff yes/no answer. Never uploaded.
- [ ] **T474 [S3, optional] Direct-share target.** `androidx.sharetarget` / a published dynamic shortcut so Kalil is pinned
  in the share sheet for `text/plain`; skip and log in `ops/questions.md` if it can't be made reliable on the OnePlus 10T.

### B. Hebrew / RTL correctness
- [ ] **T475 [S2] Fix the two seen failures.** `claude_setup_step1` → quoted brand in Hebrew quotes with isolates;
  `claude_setup_skills` → a sentence where the Latin run is isolated and no Hebrew prefix is glued to it (e.g. isolate
  `skill kalil-meal` or rephrase "אם אתה כבר משתמש ב-Skills של Claude במחשב, אפשר להשתמש בהם במקום"). Red first: a unit test on
  the resource text (the final string contains FSI/PDI around each Latin run and no `„`). Re-read both screenshots.
- [ ] **T476 [S2] `CopyLint` + sweep (FR-P05).** A unit test scanning `values-iw/strings.xml` (and plurals/arrays) with the
  rules in FR-P05 and an explicit allow-list file. Sweep **all** Hebrew strings (22 lines with `„…“`, ~53 Hebrew–Latin–Hebrew
  strings): fix or allow-list each, listing every changed id in the build log. Add the rule to `docs/design-system.md §N`.
  The lint also runs for new strings (it is part of the gate).

### C. Screen polish
- [ ] **T477 [S3] Add-food hub declutter (US-P4, FR-P08).** Before changing anything write the before/after tap table for
  every capture action into the PR (budgets from 004 must not get worse). Reduce the hub's capture row to **Snap** +
  **Same as yesterday** (when yesterday has that meal) + **עוד** (barcode, manual, paste from Claude, My foods). The empty
  favorites block shrinks to one line. Tests: each action still reachable in its budget (Compose test counting clicks);
  screenshots he/en.
- [ ] **T478 [S3] Words for the rings and the streak (US-P5, FR-P06).** One-time hint on first Today after install/update
  ("הקש על הטבעות להסבר") using the existing coach-mark mechanism; a small caption under the rings legend entry; the streak
  chip shows "12 ימים" (plural resource) and explains the freeze on tap. 200 % screenshot: nothing clipped.
- [ ] **T479 [S3] Progress "More" and card copy (US-P6, FR-P07).** Replace the two centred text buttons with a "עוד" list
  (rows with chevron): "כל השקילות — לתקן או להסיר", "צומות קודמים" (still ≤ 2 taps). Short copy for
  `progress_needs_two_weeks` ("עוד שבועיים של שקילות") and the weekly-average card label ("ממוצע ללא תנודות"). Screenshots.

### D. Docs, QA, release
- [ ] **T480 [S3] Docs.** README "How to log food" → the 1.4.1/1.4.2 route (no required skill), `ops/install-guide.md` and
  `skills/kalil-meal/README.md` consistent with D-60; `docs/design-system.md` §N (P11); `docs/risks.md` R32–R34; D-61…D-64
  already in `docs/decisions.md`; `specs/005-polish-flow/qa-flows.md` kept in sync; roadmap row.
- [ ] **T481 [S2] QA.** Implement F30–F32 (qa-flows.md) in the seven shapes incl. first-time; update `ops/qa/coverage.md`;
  `ops/qa/report-v1.4.2.md`; the 1.4.1 regression suite and F28 stay green.
- [ ] **T482 [S2] Release 1.4.2.** `/egm:egm-review` of spec+tasks (before) and a fresh-context review **after the last fix
  round** (after); `/egm:egm-drift-report` (docs vs code); `/ponytail-review`; `kalil-checkpoint` gate fresh with
  `--rerun-tasks`; version bump 1.4.2, CHANGELOG, README status/Latest link, `ops/build-log.md`; local release per
  `ops/local-release.md` (D-50) and publish the APK on the `downloads` branch; kill stale Java/Gradle processes first.
  Final report lists owner actions: run `M-HANDOFF`, answer the four unknowns, decide the handoff default.

## Amendments
*(filled by the EGM review before building)*
