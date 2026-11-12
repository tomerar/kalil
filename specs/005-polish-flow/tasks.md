# Tasks: Polish and a shorter Claude loop (005) → v1.4.2

**Input**: [spec.md](./spec.md), [research.md](./research.md), [gaps.md](./gaps.md), [qa-flows.md](./qa-flows.md),
[architect self-review](../../docs/reviews/2026-11-12_005-architect-review.md) (AR-01…AR-13, already applied here).
Status: draft — the builder runs `/egm:egm-review` on this file and the spec first and puts the findings in the
`## Amendments` block at the end (binding, like 004).

**Rules** (same as 004 Phase 23)
- **Schema 3 stays frozen**: no `Migration`, no column; `FROZEN_V3_SHA256` stays green; new DataStore keys are
  device-only, never in `PortableSettings`; backup golden fixtures stay byte-identical.
- Pure logic in `:core`, test-first. **Regression-first**: every fix has a test that fails on 1.4.1 before the fix, logged
  (test name, red line, green line) in `ops/build-log.md`.
- UI follows `docs/design-system.md` Part A (Easy Mode P1–P7, incl. **P7: "קליל" in Hebrew, quotes „…“**, and P8–P10),
  `kalil-screen`, he/en, 200 % font, TalkBack labels. `CopyLintTest` stays green.
- Supportive, plain copy (Constitution IV). No new network calls; a photo leaves the phone only on the user's tap.
- One task = one commit with the task id. Never write code that is not traced to a task here.

**Order** T470 → T471 → T472 → T473 → T475 → T478 → T479 → T477 → T474 → T480 → T481 → T482 (release).
The spike goes first because it is the least known and shapes T471/T472. T476 is withdrawn (AR-02).

## Phase 24 — v1.4.2

### A. Shorter Claude loop
- [ ] **T470 [S2] Spike: hand the photo to Claude.** `app.kalil.claude.ClaudeHandoff` (a pure intent builder,
  unit-testable) per FR-P01; resolve check with `queryIntentActivities` (`com.anthropic.claude` is already in
  `<queries>`); ordered fallbacks. Tests: intent shape for each fallback; `EXTRA_TEXT` equals the bundled asset; the URI is
  `content://`, never `file://`; the read grant is set. Device-only flag `handoffEnabled`, default **false** (D-64).
  Write `ops/manual-tests.md › M-HANDOFF` (owner, OnePlus 10T): the four unknowns in research §Unverified, each answered
  yes/no in `ops/questions.md`. **Done when** unit tests are green and the protocol exists; the phone answer is the owner's.
- [ ] **T471 [S2] Take or pick the photo.** System camera through the `TakePicture` contract into the existing `cache/capture/`
  path (FileProvider `${applicationId}.files`, `res/xml/file_paths.xml` already share it with the camera) **and** gallery
  pick through `PickVisualMedia` (two ways, P8). Sweep: delete files older than 24 h at start and on "לא עכשיו" (FR-P03).
  Tests: sweep with a fake clock; a cancelled camera leaves no file; no photo ever reaches `food_entry` or a backup.
- [ ] **T472 [S2] Snap states.** When `handoffEnabled`: Snap › camera/gallery › preview with **שלח ל-Claude** (primary) and
  **לא עכשיו**; after sending, the one-line hint. Always visible: **לא עבד? העתק הוראות** (the 1.4.1 route). After the
  first use ask once "זה עבד?" (yes/no) → device setting + diagnostics report. When off: Snap is exactly 1.4.1. Settings ›
  Claude: switch "ניסוי: שליחת תמונה ישירות ל-Claude" with a line saying what is sent (one photo + the instructions), to
  whom (Claude), and when (only on your tap). he/en; screenshots he/en light/dark 100/200 %.
- [ ] **T473 [S2] Loop stats (D-63).** `:core` `SnapLoopStats`, test-first with a fake clock, per FR-P04. App side: a
  device-only DataStore store (last 200 events); hooks in Snap, the handoff send, the Share/clipboard/paste import, the save
  of a Claude meal, and the craving sheet opening. Settings › Diagnostics: "זמן ממוצע לארוחה דרך Claude" (median + last
  seven); the diagnostics report includes the stats and the "זה עבד?" answer. Write `ops/manual-tests.md › M-LOOP`: the
  owner counts the taps inside Claude for 3 meals with handoff off and 3 with handoff on. Never uploaded.
- [ ] **T474 [S3, optional] Direct-share target.** A sharing shortcut (`androidx.sharetarget`) so Kalil is first in the share
  sheet for `text/plain`; skip and log in `ops/questions.md` if it can't be made reliable on the OnePlus 10T.

### B. Copy and screen polish
- [ ] **T475 [S3] Setup note without developer ids (US-P3, FR-P05).** Rewrite `claude_setup_skills` (he and en) without
  `kalil-meal`; add `kalil-meal` (and the pattern `[a-z]+-[a-z]+` for ids) to the Hebrew forbidden list in the existing
  `CopyLintTest`. Red first: the extended lint fails on 1.4.1's `claude_setup_skills`.
- ~~**T476** CopyLint + bidi sweep~~ — **withdrawn** (AR-01, AR-02): the strings render correctly and P7 already defines
  the quote style and has a lint.
- [ ] **T477 [S3] Empty favorites block (US-P4, FR-P08).** One short line when there are no favorites (no heading). The
  capture buttons stay (C-08). Screenshot he/en.
- [ ] **T478 [S3] Words for the streak and the rings (US-P5, FR-P06).** Chip shows "12 ימים" / "12 days" (plural resource);
  tap → a short sheet or tooltip with the freeze rule. One-time hint for the rings through the existing coach-mark state.
  200 % screenshot: nothing clipped (the FlowRow already moves the chip under the date).
- [ ] **T479 [S3] Progress "עוד" and card labels (US-P6, FR-P07).** Replace the two centred text buttons with an "עוד"
  list (rows with a chevron). Short labels: `progress_trend` → "ממוצע ללא תנודות", `progress_needs_two_weeks` →
  "אחרי שבועיים של שקילות" (English to match). Check other users of `progress_trend` before changing it. Screenshots.

### C. Docs, QA, release
- [ ] **T480 [S3] Docs.** README "How to log food" → the 1.4.1/1.4.2 route (no required skill); `ops/install-guide.md` and
  `skills/kalil-meal/README.md` consistent with D-60; `ops/manual-tests.md` M-HANDOFF and M-LOOP; roadmap row.
- [ ] **T481 [S2] QA.** F30–F32 (qa-flows.md) in the seven shapes incl. first-time; `ops/qa/coverage.md`;
  `ops/qa/report-v1.4.2.md`; the 1.4.1 regression suite and F28 stay green.
- [ ] **T482 [S2] Release 1.4.2.** A fresh-context review **after the last fix round**; `/egm:egm-drift-report`;
  `/ponytail-review`; `kalil-checkpoint` gate fresh with `--rerun-tasks` (kill stale Java/Gradle processes first);
  1.4.2 version bump, CHANGELOG, README status and Latest link, `ops/build-log.md`; local release per
  `ops/local-release.md` (D-50); APK on the `downloads` branch. Final report lists the owner's actions: run M-HANDOFF and
  M-LOOP, answer the unknowns, decide the handoff default for 1.4.3.

## Rationale and examples (read before building)

Each block gives the **Why** (the owner's problem), an **Example** (before → after, or a code/test sketch) and **Proof of
done**. The sketches show intent. Where they disagree with the code or an amendment, the code and the amendment win.
Say so in `ops/questions.md`.

### T470 Spike: hand the photo to Claude
**Why.** Consistency of tracking is the owner's main struggle, and the leading apps compete on *actions per meal*
(research §1). Our loop is long because Kalil gives Claude neither the photo nor the instructions. One `ACTION_SEND` could
replace "open the Project, new chat, camera". It is also the least known part (research §Unverified), so it goes first and
ships OFF.
**Example (sketch; the code wins).**
```kotlin
fun build(photo: Uri, instructions: String) = Intent(Intent.ACTION_SEND).apply {
    setPackage(ClaudeApp.PACKAGE)                  // "com.anthropic.claude"
    type = "image/*"
    putExtra(Intent.EXTRA_STREAM, photo)           // content:// from our FileProvider, never file://
    putExtra(Intent.EXTRA_TEXT, instructions)      // the same text D-60 copies today
    clipData = ClipData.newRawUri("", photo)       // makes the grant reach the receiver
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
```
Tests: `type == "image/*"`, package set, `EXTRA_STREAM.scheme == "content"`, `EXTRA_TEXT == asset text`, read grant set;
fallback order (package → chooser with the same extras → 1.4.1 route) with a fake resolver.
**Proof of done.** Tests green; M-HANDOFF written; flag default false.

### T471 Take or pick the photo
**Why.** Two ways to everything (P8): some meals are photographed now, some are already in the gallery. The photo must not
become a second copy of the owner's data (R33).
**Example.** `cache/capture/<uuid>.jpg` → preview → send; "לא עכשיו" deletes it. Fake clock: a file 25 h old is gone after
`sweep(now)`, a file 23 h old stays.
**Proof of done.** Nothing in `food_entry`/`food_item`; backup golden unchanged.

### T472 Snap states
**Why.** A new route must never strand the owner. The working 1.4.1 route stays visible.
**Example.** Preview: a big "שלח ל-Claude", a small "לא עכשיו", and always "לא עבד? העתק הוראות". After sending:
"שלח ב-Claude, ואז שתף את התשובה לקליל". First use: "זה עבד?" → stored → in the diagnostics report.
**Proof of done.** Flag off: the 1.4.1 behaviour exactly (a regression test drives both states).

### T473 Loop stats
**Why.** The loop has been estimated (≈ 10 actions) but never measured. The next release should be decided from a number.
MacroFactor publishes its speed as action counts (research §1). Kalil can't see inside Claude (AR-03), so it measures
time and its own taps, and the owner counts Claude's part in M-LOOP.
**Example.**
```
snap_tap 10:00:00 · handoff_sent 10:00:21 · answer_imported 10:01:10 · saved 10:01:35 · Kalil taps 4
→ loop 95 s; median of last 7 = 92 s; craving_open today = 1
```
An orphan `snap_tap` older than 3 h is dropped, never counted as a 3-hour meal.
**Proof of done.** `:core` tests with a fake clock; Diagnostics shows the median; the report includes it.

### T474 Direct-share target (optional)
**Why.** After Claude answers, the owner has to find קליל in the share sheet. That is one more scroll. Skip it rather than
ship something flaky, and log the result either way.

### T475 Setup note without developer ids
**Why.** `kalil-meal` is a folder name, and P7 forbids jargon in Hebrew. The note is for people who already use skills, so
the word "Skills" can stay. See `evidence/g02-setup-jargon.png`.
**Example (resource text, a proposal; check it on the screenshot).**
```xml
<!-- before -->
<string name="claude_setup_skills">כבר משתמש ב-skills של Claude במחשב? ה-skill kalil-meal עושה את אותו הדבר.</string>
<!-- after -->
<string name="claude_setup_skills">כבר משתמש ב-Skills של Claude במחשב? ה-Skill של קליל עושה את אותו הדבר.</string>
```
**Regression-first.** The extended `CopyLintTest` lists `claude_setup_skills` on 1.4.1 (red). After the fix it is green.

### T477 Empty favorites block
**Why.** On a first day, the hub shows a heading and a full sentence above nothing (G-07, `evidence/g07-add-food-hub.png`).
The capture buttons above it stay. They are the "all the ways to log" screen of the craving sheet (C-08, AR-04).
**Example.** Before: "מועדפים" + "שמור ארוחה כמועדפת והיא תירשם מכאן בנגיעה אחת." → after: one line in body-small
"⭐ ארוחה שתסמן כמועדפת תופיע כאן".

### T478 Words for the streak and the rings
**Why.** A new user sees a ring, a snowflake, a flame and "12", and has to guess (G-06, `evidence/g06-today-header.png`).
Easy Mode P1 says no guessing.
**Example.** Chip "12 ימים" (`streak_days` plurals already exist for TalkBack). Tap → "יום אחד בשבוע שלא רשמת לא שובר
את הרצף" (the rule in `TodayHeader.kt`). One-time hint under the rings: "הקש על הטבעות להסבר".

### T479 Progress "עוד" and card labels
**Why.** G-08 and G-09 (`evidence/g08-g09-progress.png`). Labels that are sentences wrap, and plain text links go
unnoticed.
**Example.**
```
before:  [משקל ממוצע (בלי תנודות יומיות)]   [צריך שבועיים של שקילות]   … then two centred green texts
after:   [ממוצע ללא תנודות]                  [אחרי שבועיים של שקילות]
         עוד ─────────────────────────────
         כל השקילות — לתקן או להסיר      ›
         צומות קודמים                    ›
```

### T480–T482 Docs, QA, release
**Why.** G-10: the README still tells a new user to install a skill. In a spec-driven project the docs have to match the
app, and the drift report plus the post-fix review are how we check that.

## Amendments
*(filled by the EGM review before building)*
