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

## Rationale and examples (read before building)

Each block: **Why** (the owner's problem), **Example** (a concrete before → after or a code/test sketch), **Proof of done**.
Examples are illustrations of intent, not code to paste; where one disagrees with the code or an amendment, the code and
the amendment win — say so in `ops/questions.md`.

### T470 Spike — hand the photo to Claude
**Why.** The owner's #1 struggle is consistency of tracking (`docs/product-brief.md`); the leading apps win on *actions per
meal* (research §1). Our loop is long only because Kalil cannot give Claude the photo or the instructions. One `ACTION_SEND`
could replace "open Claude, find the chat, attach, paste". It is also the part we know least (research §Unverified), so it
goes first and ships OFF.
**Example.**
```kotlin
fun build(context: Context, photo: Uri, instructions: String) = Intent(Intent.ACTION_SEND).apply {
    setPackage(ClaudeApp.PACKAGE)                       // "com.anthropic.claude"
    type = "image/*"
    putExtra(Intent.EXTRA_STREAM, photo)                // content:// from our FileProvider, never file://
    putExtra(Intent.EXTRA_TEXT, instructions)           // same text D-60 copies today
    clipData = ClipData.newRawUri("", photo)            // makes the grant reliable for the receiver
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
```
Tests: `type == "image/*"`, package set, `EXTRA_STREAM.scheme == "content"`, `EXTRA_TEXT == asset text`, flags contain the read grant;
the fallback order (package → chooser with same extras → 1.4.1 route) with a fake resolver.
**Proof of done.** Tests green; `ops/manual-tests.md › M-HANDOFF` exists with the four questions; flag default false.

### T471 Take or pick the photo
**Why.** Two ways to everything (P8): some meals are photographed now, some are already in the gallery. The photo must not
become a second copy of the user's data (R33).
**Example.** `cache/capture/<uuid>.jpg` → preview → send; "לא עכשיו" deletes it. Fake-clock test: a file dated 25 h ago is
gone after `sweep(now)`, one dated 23 h ago stays.
**Proof of done.** No row in `food_entry`/`food_item`, nothing in a backup export (golden unchanged).

### T472 Snap states
**Why.** A new route must never be able to strand the user: the working 1.4.1 route stays visible.
**Example.** Preview screen: big "שלח ל-Claude", small "לא עכשיו", and always "לא עבד? העתק הוראות". Hint after sending:
"שלח ב-Claude, ואז שתף את התשובה ל-Kalil". First use asks "זה עבד?" → stored, shown in the diagnostics report.
**Proof of done.** Flag off: byte-for-byte the 1.4.1 behaviour (a regression test that drives both).

### T473 Loop stats
**Why.** We have estimated the loop (≈ 9–10 actions) but nobody has measured it; the next release should be decided from a
number. MacroFactor publishes its speed as action counts (research §1); we can do the same for one flow.
**Example.**
```
events: snap_tap@10:00:00  handoff_sent@10:00:21  answer_seen@10:01:10  saved@10:01:35  (UI counted 8 actions)
→ loop = 95 s, 8 actions;  median of last 7 loops = 92 s;  craving_open count today = 1
```
Orphan `snap_tap` older than 3 h is dropped, never counted as a 3-hour meal.
**Proof of done.** `:core` tests with a fake clock; Settings › Diagnostics shows the median; the report includes it.

### T474 Direct-share target (optional)
**Why.** After Claude answers, the user must find Kalil in the share sheet — one more scroll. Skip it rather than ship
something flaky; log the result either way.

### T475 The two seen bidi failures
**Why.** Both are on the 1.4.1 screen that sets up the one-time Project. See `evidence/g01-g02-setup-bidi.png`.
**Example (resource text; `⁨` = FSI, `⁩` = PDI).**
```xml
<!-- before -->
<string name="claude_setup_step1">1. צור ב-Claude פרויקט בשם „Kalil“</string>
<string name="claude_setup_skills">כבר משתמש ב-skills של Claude במחשב? ה-skill kalil-meal עושה את אותו הדבר.</string>
<!-- after (a proposal; check it in the screenshot) -->
<string name="claude_setup_step1">1. צור ב-Claude פרויקט בשם “⁨Kalil⁩”</string>
<string name="claude_setup_skills">אם אתה כבר משתמש ב-Skills של Claude במחשב, אפשר להשתמש ב-⁨kalil-meal⁩ במקום.</string>
```
**Regression-first test (red on 1.4.1).**
```kotlin
@Test fun `setup step 1 uses Hebrew quotes and isolates the brand`() {
    val s = hebrewString(R.string.claude_setup_step1)
    assertFalse("„" in s || "“Kalil" in s)               // red on 1.4.1: it has „Kalil“
    assertTrue("⁨Kalil⁩" in s)
}
```
**Proof of done.** Re-read the new screenshot; the build log says what you checked (order of words, side of the quotes).

### T476 `CopyLint` + sweep
**Why.** 22 Hebrew lines use `„…“`; ~53 Hebrew strings have a Latin word in the middle. We saw two on screenshots; the
point of a lint is that nobody has to *see* the third.
**Example rules.** (1) fail on `„` or `“` in `values-iw` unless it is the Hebrew pair “…” with balanced marks; (2) fail on a
Latin run of ≥ 2 letters that touches a Hebrew letter through `-` or `־` without FSI/PDI around the run; (3) fail on an
unbalanced FSI/PDI. Output names the string id: `values-iw: claude_setup_step1 — rule 1 (line 967)`.
Allow-list: `android/app/src/test/resources/copylint-allow.txt`, one id per line with a reason, reviewed in the PR.
**Proof of done.** 0 findings; the list of ids you changed or allowed is in the build log.

### T477 Add-food hub declutter
**Why.** The hub repeats the `+` sheet's capture list (G-07) and pushes recents/favorites — its real job — down the screen.
Decluttering is only safe if no action gets slower (P10), so the table comes first.
**Example (fill the real numbers in the PR).**

| Action | Budget (004) | 1.4.1 from Today | 1.4.2 from Today |
|---|---|---|---|
| Barcode | — | `+` › ברקוד = 2 | unchanged (the `+` sheet is untouched) |
| Same as yesterday | ≤ 2 | meal card chip = 1–2 | unchanged; also first-class in the hub |
| Recent food at usual amount | ≤ 2 | `+` › מהאחרונים › item = 3 or hub row `+` = 2 | unchanged |
| Manual entry | — | `+` › הזנה ידנית = 2 | unchanged |
The hub's capture row becomes Snap + Same as yesterday + "עוד" (barcode, manual, paste, My foods). If any number in the
right column is worse than the middle one, change the design, not the table.

### T478 Words for the rings and the streak
**Why.** A new user sees ring, snowflake, flame, "12" and must guess (G-06). Easy Mode P1: no guessing.
**Example.** Chip "12 ימים" (plural resource `streak_days` already exists for TalkBack); tap → a one-line explanation of the
snowflake ("יום הקפאה: מגן על הרצף ביום שלא רשמת"). One-time hint under the rings: "הקש על הטבעות להסבר". At 200 % the
chip moves under the date (the FlowRow already does this).

### T479 Progress "More" and card copy
**Why.** G-08/G-09, see `evidence/g08-g09-progress.png`. Labels that are sentences wrap; links that are plain text are not found.
**Example.**
```
before:  [משקל ממוצע (בלי תנודות יומיות)]   [צריך שבועיים של שקילות]        … then two centred green texts
after:   [ממוצע ללא תנודות]                  [עוד שבועיים של שקילות]
         עוד ─────────────────────────────
         כל השקילות — לתקן או להסיר      ›
         צומות קודמים                    ›
```
Both rows stay ≤ 2 taps from the tab Progress opens on.

### T480–T482 Docs, QA, release
**Why.** G-10: the README still tells a new user to install a skill. A project this spec-driven lives or dies on its docs
matching the app; the drift report and the post-fix review are how we know.
