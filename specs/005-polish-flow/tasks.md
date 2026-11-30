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
- [x] **T470 [S2] Spike: hand the photo to Claude.** *(Done 2026-11-12: `claude/ClaudeHandoff.kt` + `sharePhoto` on
  it (A-8), A-9 fallbacks with a fake `Launcher`, `DeviceLocalStore.handoffEnabled` default false; M-HANDOFF written,
  Q1–Q6 open in `ops/questions.md`. MIME is `image/jpeg` per A-8.)* `app.kalil.claude.ClaudeHandoff` (a pure intent builder,
  unit-testable) per FR-P01; resolve check with `queryIntentActivities` (`com.anthropic.claude` is already in
  `<queries>`); ordered fallbacks. Tests: intent shape for each fallback; `EXTRA_TEXT` equals the bundled asset; the URI is
  `content://`, never `file://`; the read grant is set. Device-only flag `handoffEnabled`, default **false** (D-64).
  Write `ops/manual-tests.md › M-HANDOFF` (owner, OnePlus 10T): the four unknowns in research §Unverified, each answered
  yes/no in `ops/questions.md`. **Done when** unit tests are green and the protocol exists; the phone answer is the owner's.
- [x] **T471 [S2] Take or pick the photo.** *(Done 2026-11-12: `food/HandoffPhotos` + `ui/claudemeal/HandoffPhotoSource`;
  files are `cache/capture/handoff-<uuid>.jpg` per A-13 (raw camera files `raw-<uuid>.jpg`), sweep at start off the
  main thread (A-14); no CAMERA in the merged manifest (A-21).)* System camera through the `TakePicture` contract into the existing `cache/capture/`
  path (FileProvider `${applicationId}.files`, `res/xml/file_paths.xml` already share it with the camera) **and** gallery
  pick through `PickVisualMedia` (two ways, P8). Sweep: delete files older than 24 h at start and on "לא עכשיו" (FR-P03).
  Tests: sweep with a fake clock; a cancelled camera leaves no file; no photo ever reaches `food_entry` or a backup.
- [x] **T472 [S2] Snap states.** *(Done 2026-11-12: `ui/claudemeal/SnapHandoff.kt`, orchestration in `KalilApp`
  (`classicSnap` = the 1.4.1 body unchanged), "זה עבד?" in `claude/SnapLoop` + `DeviceLocalStore`; T472SnapHandoffAppTest
  15 cases; screenshots `handoff_*`.)* When `handoffEnabled`: Snap › camera/gallery › preview with **שלח ל-Claude** (primary) and
  **לא עכשיו**; after sending, the one-line hint. Always visible: **לא עבד? העתק הוראות** (the 1.4.1 route). After the
  first use ask once "זה עבד?" (yes/no) → device setting + diagnostics report. When off: Snap is exactly 1.4.1. Settings ›
  Claude: switch "ניסוי: שליחת תמונה ישירות ל-Claude" with a line saying what is sent (one photo + the instructions), to
  whom (Claude), and when (only on your tap). he/en; screenshots he/en light/dark 100/200 %.
  *(See A-4, A-11, A-15, A-17: the switch is in Settings › זיהוי אוכל, not Settings › Claude; the hint shows for 1.5 s
  **before** Claude opens over Kalil, not after sending (D5-11); "later" asks at most once more and OFF clears the
  question (R1-03); Back on the preview keeps the photo until the sweep (R1-12), with "Photo closed · Undo" for 6 s that reopens it (R2-06).)*
- [x] **T473 [S2] Loop stats (D-63).** *(Done 2026-11-12: `:core` `claude/SnapLoopStats` test-first (16); events in
  `DeviceLocalStore` via `claude/SnapLoop`; hooks per A-10; Diagnostics in Settings › מתקדם › About › אבחון (`ui/settings/Diagnostics.kt`,
  A-1, "בדרך כלל"); report on tap only; M-LOOP written; F30/F33 case IDs added, `qa_coverage.py` reads 005.)* `:core` `SnapLoopStats`, test-first with a fake clock, per FR-P04. App side: a
  device-only DataStore store (last 200 events); hooks in Snap, the handoff send, the Share/clipboard/paste import, the save
  of a Claude meal, and the craving sheet opening. Settings › Diagnostics: "זמן ממוצע לארוחה דרך Claude" (median + last
  seven); the diagnostics report includes the stats and the "זה עבד?" answer. Write `ops/manual-tests.md › M-LOOP`: the
  owner counts the taps inside Claude for 3 meals with handoff off and 3 with handoff on. Never uploaded.
  *(See A-1, A-2, A-10, A-18: the store is `DeviceLocalStore`, not a DataStore; the place is Settings › מתקדם › About ›
  אבחון; the label is "בדרך כלל" (median), not "זמן ממוצע"; the events are the A-10 list; A-10 rule 1 amended by R1-02.)*
- ~~**T474 [S3, optional] Direct-share target.**~~ — **skipped** 2026-11-12 (A-22): a sharing shortcut
  (`androidx.sharetarget` / `ShortcutManagerCompat` + `share-target` in `res/xml/shortcuts.xml`) is a new dependency that
  changes the share sheet even when the handoff is OFF, and its one benefit — קליל *first* in the sheet — is ranked by the
  launcher/system (OxygenOS on the OnePlus 10T), which no unit test can prove and the builder can't check. Kalil stays an
  ordinary `text/plain` share target, unchanged from 1.4.1. Logged in `ops/questions.md`; F30 note "T474 skipped";
  M-HANDOFF Q4 = "skipped". *(Original: a sharing shortcut so Kalil is first in the share sheet for `text/plain`; skip
  and log in `ops/questions.md` if it can't be made reliable on the OnePlus 10T.)*

### B. Copy and screen polish
- [x] **T475 [S3] Setup note without developer ids (US-P3, FR-P05).** *(Done: literal `kalil-meal` in CopyLintTest.forbidden, red named `claude_setup_skills`; he "ה-Skill של קליל".)* Rewrite `claude_setup_skills` (he and en) without
  `kalil-meal`; add `kalil-meal` (and the pattern `[a-z]+-[a-z]+` for ids) to the Hebrew forbidden list in the existing
  `CopyLintTest`. Red first: the extended lint fails on 1.4.1's `claude_setup_skills`.
- ~~**T476** CopyLint + bidi sweep~~ — **withdrawn** (AR-01, AR-02): the strings render correctly and P7 already defines
  the quote style and has a lint.
- [x] **T477 [S3] Empty favorites block (US-P4, FR-P08).** *(Done per A-19: decorative star + "ארוחה שתסמן כמועדפת תופיע כאן", no heading; only the favorites call changed; T477EmptyFavoritesTest 5 tests; `add_food` screenshots now with 200 %.)* One short line when there are no favorites (no heading). The
  capture buttons stay (C-08). Screenshot he/en.
- [x] **T478 [S3] Words for the streak and the rings (US-P5, FR-P06).** *(Done: `streak_days_short`, `StreakChip(unitText, onClick?)`, freeze dialog on tap, fasting chip "3 fasts" without tap; `rings_hint_seen` hint after the tour; T478StreakRingsWordsTest 7 tests; `today_rings_hint` screenshots.)* Chip shows "12 ימים" / "12 days" (plural resource);
  tap → a short sheet or tooltip with the freeze rule. One-time hint for the rings through the existing coach-mark state.
  200 % screenshot: nothing clipped (the FlowRow already moves the chip under the date).
  *(See A-6, A-7: `streak_days_short` is a new plural, not `streak_days`; the rings hint is its own flag `rings_hint_seen`,
  not the coach-mark state; the fasting chip gets no tap. The chip wraps under the date at 100 % too when the date is
  long (D5-11).)*
- [x] **T479 [S3] Progress "עוד" and card labels (US-P6, FR-P07).** *(Done per A-3: "ממוצע ללא תנודות", "אחרי חודש של שקילות"; an "עוד" heading + two chevron rows (role Button, 56 dp); cards stack at ≥ 150 % text; T479ProgressMoreTest 8 tests; T463 200 % case scrolls the list first.)* Replace the two centred text buttons with an "עוד"
  list (rows with a chevron). Short labels: `progress_trend` → "ממוצע ללא תנודות", `progress_needs_two_weeks` →
  "אחרי שבועיים של שקילות" (English to match). Check other users of `progress_trend` before changing it. Screenshots.
  *(See A-3: the value is "אחרי חודש של שקילות" / "After a month of weigh-ins"; the key was renamed to
  `progress_needs_month` in the review-1 fix round (R1-11).)*

### C. Docs, QA, release
- [x] **T480 [S3] Docs.** *(Done 2026-11-12: README "How to log food" = the D-60 route, skill optional, handoff experiment OFF; install-guide step 5; `skills/kalil-meal/README.md` already matched D-60 (unchanged); manual-tests "QA pass 1.4.2" cross-links M-HANDOFF/M-LOOP (A-20); roadmap 005 row.)* README "How to log food" → the 1.4.1/1.4.2 route (no required skill); `ops/install-guide.md` and
  `skills/kalil-meal/README.md` consistent with D-60; `ops/manual-tests.md` M-HANDOFF and M-LOOP; roadmap row.
- [x] **T481 [S2] QA.** *(Done: QA F30–F33 408/408, report ops/qa/report-v1.4.2.md.)* F30–F33 (qa-flows.md) in the seven shapes incl. first-time; `ops/qa/coverage.md`;
  `ops/qa/report-v1.4.2.md`; the 1.4.1 regression suite and F28 stay green.
- [x] **T482 [S2] Release 1.4.2.** A fresh-context review **after the last fix round**; `/egm:egm-drift-report`;
  `/ponytail-review`; `kalil-checkpoint` gate fresh with `--rerun-tasks` (kill stale Java/Gradle processes first);
  1.4.2 version bump, CHANGELOG, README status and Latest link, `ops/build-log.md`; local release per
  `ops/local-release.md` (D-50); APK on the `downloads` branch. Final report lists the owner's actions: run M-HANDOFF and
  M-LOOP, answer the unknowns, decide the handoff default for 1.4.3.
  — 2026-11-12: fresh reviews #1–#3 (each PASS, last one after the last fix round, all findings fixed), drift report PASS
  (D5-01…14 fixed), ponytail P-01–P-05/P-07 applied (P-06 skipped); gate fresh: core 561, app 1242 (0 failed), buildSrc 5,
  QA 408/408; beta 1.4.2-beta.106 (10402106, key 3F:24:7B…, smoke OK); merge + `downloads` publish in the release step.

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
*Binding. Source: STEP 0, 2026-11-12. The Goldfish review is `docs/reviews/2026-11-12_005-goldfish.md` (#1–#24). A
separate read-only check of every gaps.md / spec claim against `main` @ 73b95ed found no `android/` or README changes
since cd59008. When an amendment and the text above disagree, the amendment wins.*

### Corrections to gaps.md and the spec (with evidence)
- **G-04** "Kalil sends nothing" is **false**. `ClaudeApp.sharePhoto` (`claude/ClaudeMeals.kt:79-92`, C-10, called from
  `ui/add/ReviewProposalScreen.kt:210`) already sends an `ACTION_SEND image/jpeg` to Claude. It sends no text, has no
  ClipData, and its `cache/capture/share-*` copies are never deleted. Corrected: "Kalil can share a photo, but not with the
  instructions and not from Snap."
- **"Device-only DataStore keys"** is wrong for `SettingsStore`. That DataStore travels in Auto Backup
  (`res/xml/backup_rules.xml`, `data_extraction_rules.xml`; `SettingsStore.kt:261`). Only `DeviceLocalStore`
  (`noBackupFilesDir`, `DeviceLocalStore.kt:9,41-44`) never leaves the phone. → A-2.
- **"Settings › Diagnostics" and "the diagnostics report" do not exist.** `SettingsPlace` has no such place
  (`SettingsScreen.kt:58`). The only report is the crash log, which auto-exports (`diagnostics/CrashLog.kt`). → A-1.
- **G-09 / T479:** `progress_needs_two_weeks` is the *value* of the "30 ימים" tile, not a label. The tile needs more than
  30 trend days (`core/.../WeightTrend.kt:47-49`, `ProgressViewModel.kt:114,139`), so "שבועיים" is false both in 1.4.1 and
  in the proposed "אחרי שבועיים". → A-3.
- **T478:** `streak_days` is the TalkBack sentence ("רצף של %d ימים"), not "12 ימים". The coach-mark state is a 3-step tour
  for a fresh setup only (`SettingsStore.kt:592`; set to 0 only in `DaySetupStep.kt:219`, `RestoreViewModel.kt:178`).
  `StreakChip` is shared with the fasting streak (`FastingHero.kt:107`). → A-6, A-7.
- **T475:** `[a-z]+-[a-z]+` also matches 5 correct `kalil-data` strings (`values-iw` :264, :1305, :1309, :1424, :1425).
  `CopyLintTest`'s `forbidden` is a plain substring list (`CopyLintTest.kt:34,37`). → A-5.
- Minor:
  - The Today header is `TodayScreen.kt:922-1072`, not :946-1050.
  - The `+` sheet has "מהאחרונים / חיפוש" where the hub has "My foods" (`TodayScreen.kt:890-920`).
  - The C-08 comment is in the SnackSheet's `onLogOther` (`:437-441`), not in `captureActions`.
  - P7's lint enforces "no bare quotes" and the brand spelling; it does not require „…“.

### A-1 (🔴 #1) Diagnostics
T473 adds a **"אבחון" / "Diagnostics"** block inside Settings › מתקדם › About › אבחון (`AboutSection`, `ui/settings/WhatsNew.kt`). It shows:
- the loop median per route ("בדרך כלל: %s" / "Usually: %s");
- the last 7 loops (duration · route · Kalil events);
- craving opens in the last 7 days;
- the "זה עבד?" answer.

A **"שתף דוח" / "Share report"** button sends a plain-text report (`ACTION_SEND text/plain` through the chooser) only on
that tap. Loop stats are **never** written into the crash log, which auto-exports. Screenshots: he/en, light/dark,
100/200 %.

### A-2 (🔴 #2) "Device-only" means never in PortableSettings, never in Auto Backup, never in device transfer
`handoffEnabled`, the "זה עבד?" answer and the loop events (one serialized key, last 200 events) live in
**`DeviceLocalStore`** (`noBackupFilesDir`). Test: the keys are absent from `PortableSettings` and from the `settings`
DataStore. F33 privacy case.

### A-3 (🟡 #3) The 30-day tile
`progress_needs_two_weeks` → "אחרי חודש של שקילות" / "After a month of weigh-ins". `progress_trend` (one user,
`ProgressScreen.kt:498`) → "ממוצע ללא תנודות" / "Average, no daily swings". Test: 14 days of data shows the placeholder,
31 days shows a number. Acceptance: ≤ 2 lines at 100 % in `progress_light_he`.

### A-4 (🟡 #4) Source pick and the budget
With handoff ON, Snap opens a small sheet:
- **צלם** (TakePicture)
- **מהגלריה** (PickVisualMedia)
- **לא עבד? העתק הוראות** (the 1.4.1 route)

Budget ON: Snap 1, source 1, shutter 1, accept 1, שלח ל-Claude 1, Send in Claude 1, Share 1, קליל 1, אשר 1 = **≈ 9**.
Target: **ON ≤ 9 and fewer than OFF as measured in M-LOOP**. SC-P1 reads the same way.

### A-5 (🟡 #5) Lint
Add the literal `"kalil-meal"` to `CopyLintTest.forbidden`. No generic regex. The red line on 1.4.1 must name exactly
`claude_setup_skills`.

### A-6 (🟡 #6) Rings hint
- A new device boolean `rings_hint_seen` (the `GESTURE_HINT` pattern).
- Shown only when `coachMark == null`. A tap on the rings or on the hint sets it. `COACH_MARKS` stays 3.
- It is a UI hint, so it may live in `SettingsStore`, like the other hints. It is not a stat.
- Tests:
  - a fresh install: the tour first, then the hint once;
  - an existing install: the hint once;
  - never again after a restart.

### A-7 (🟡 #7) Streak chip
- A new plural `streak_days_short`: he "יום אחד" / "יומיים" / "%d ימים"; en "%d day" / "%d days".
- `StreakChip` gets `unitText` and `onClick: (() -> Unit)?`.
- The Today chip shows the days unit and opens the freeze explanation.
- The fasting chip keeps a fasts unit and gets no `onClick`.
- Semantics: an `onClick` label, role Button, and the existing content description.
- The freeze copy follows `TodayHeader.kt:27-32`: one missed day per 7 days is bridged; two misses in a row end the streak.

### A-8 (🟡 #8) Reuse
- T470 refactors `ClaudeApp.sharePhoto` into a pure `ClaudeHandoff.build(uri, text?)` plus a shared send.
- C-10 (no text) and the Snap handoff (with `ClaudeInstructions.text`) both use it.
- MIME `image/jpeg`, ClipData, and the read grant.

### A-9 (🟡 #9) Fallbacks
- Claude not installed → the Play Store (as `ClaudeApp.open` does today). The photo is kept ≤ 24 h, and the hint offers the
  1.4.1 route.
- Installed, but SEND doesn't resolve or throws `ActivityNotFoundException` → the chooser with the same extras. If that also
  fails → the 1.4.1 route.
- "The receiver rejects it" is detectable only through "זה עבד?" and M-HANDOFF. F30 is reworded to match.

### A-10 (🟡 #10) Loop model (`:core` `SnapLoopStats`, test-first)
1. At most one loop is open. A `snap_tap` while one is open counts as a Kalil event of that loop. *(Amended by R1-02:
   only until an import, a send or a copy — see "Review-1 amendments" below.)*
2. `saved` = the confirm of a **new** Claude meal. A D-59 update by ref neither opens nor closes a loop. A `saved` with no
   open loop is ignored.
3. The window is 3 h (`ClaudeMealInbox.HINT_MS`). An older open loop is dropped. A negative or > 3 h duration is dropped.
4. A loop record is {start, duration, route ∈ {handoff, clipboard}, kalilEvents}.
5. **Kalil events** are the enumerated Kalil-side actions from `snap_tap` to `saved`:
   - Snap
   - source pick
   - שלח ל-Claude
   - העתק הוראות
   - import (share, banner or paste)
   - אשר

   Camera and Claude taps are counted only in M-LOOP.
6. The median and the last 7 are per route.
7. `craving_open` is recorded only on the user's tap (the chip, `+` › בא לי לנשנש). It is never recorded on the automatic
   check-in reopen.
8. Events are persisted (process death between events is safe) and bounded to the last 200.

### A-11 (🟡 #11) The orchestration
- Every Snap entry point keeps going through `openClaude` (`KalilApp.kt`).
- With handoff ON, Snap opens the A-4 sheet. The 1.4.1 clipboard-pending check, the focus wait and the guide run only on
  "העתק הוראות", unchanged.
- The first-time guide is skipped while handoff is ON; the Settings switch text is the explanation.
- `projectSetUp` does not change the handoff: `EXTRA_TEXT` is always sent (M-HANDOFF unknown #5).
- The `SnapJobs` guard covers the sheet, the camera and the picker.

### A-12 (🟡 #12) The testable meaning of "OFF = exactly 1.4.1"
With `handoffEnabled=false` the **Snap route** is identical: the intents started, the dialogs, the snackbars, and the
clipboard writes in their order.

Allowed differences: stats recording, the start-up cache sweep, the new Settings rows, T474–T479.

Tests:
- the existing `T460SnapAppTest` and `F20FirstRunAppTest` stay unchanged and green;
- a new test asserts that, with OFF, no camera, picker or image `ACTION_SEND` starts and `cache/capture` gets no new file.

### A-13 (🟡 #13) Photo privacy and size
- Both sources go through `PhotoStore.compress` into `cache/capture/handoff-<uuid>.jpg`. Re-encoding drops EXIF/GPS and
  keeps the file ≤ 300 KB.
- A gallery URI is read once and copied; only our FileProvider URI is shared.
- Test: no EXIF GPS in the output, and it is ≤ 300 KB.

### A-14 (🟡 #14) Sweep
Deleted at once:
- an **unsent** handoff file on "לא עכשיו";
- the file left by a cancelled camera (including 0 bytes).

Everything else in `cache/capture/` older than 24 h, including the C-10 `share-*` leftovers, goes in a sweep at app
start, off the main thread. A sent file is never deleted early.

Tests: a fake clock (23 h stays, 25 h goes), and "a sent file survives a second Snap".

### A-15 (🟡 #15) "זה עבד?"
- Asked once, as a yes/no dialog, at the first `answer_imported` after the first `handoff_sent`. If no import comes, it is
  asked at the next Snap.
- Stored per A-2.
- "No" keeps the switch on, but the next Snap sheet lists "העתק הוראות" first.
- T472 stores the answer; T473 shows it in Diagnostics.

### A-16 (🟡 #16) QA
- New **F33 Loop stats & Diagnostics** in the seven shapes (see qa-flows.md).
- F30 gains a UI test that counts Kalil-side actions for ON and OFF.
- F31 and F32 get recovery cases.
- T474 gets one case, or "skipped" with the reason.

### A-17…A-24 (🟢)
- **A-17:** the switch goes in `ClaudeFoodSettingsSection` (Settings › זיהוי אוכל), not in the GitHub "Claude" section.
- **A-18:** use "בדרך כלל" (median), not "ממוצע".
- **A-19:** T477 uses a decorative star **icon** (no emoji) and the line "ארוחה שתסמן כמועדפת תופיע כאן". Only the favorites
  call of `section()` changes; "no results" keeps its heading.
- **A-20:** T472 stores and T473 displays. M-HANDOFF is written in T470, M-LOOP in T473; T480 only cross-links them.
- **A-21:** T471 adds a test that the merged manifest has no `android.permission.CAMERA` (TakePicture would throw).
- **A-22:** T474 adds a dependency and changes the share sheet even when OFF. Build it only if it is reliable; otherwise
  skip and log it.
- **A-23:** M-HANDOFF also asks (5) which chat or Project a share lands in, and (6) whether Claude still needs its own Send
  tap.
- **A-24:** the wording fixes above (G-04, FR-P06, T479) are made in gaps.md and spec.md.

### Review-1 amendments (2026-11-12, `docs/reviews/2026-11-12_1.4.2-review-1.md`)
- **A-10 rule 1 (amended by R1-02), 2026-11-12:** at most one loop is open. A `snap_tap` while one is open counts as a
  Kalil event of that loop **only until** an `answer_imported`, a `handoff_sent` or a `copy_instructions` in it; a Snap
  after any of those starts a new loop and the old one is dropped (it was abandoned, a water-only import or a D-59
  replace). Test: `SnapLoopStatsTest` "R1-02 A-10 rule 1 amended …".

## Phase 25 — v1.4.3 brand mark (owner 2026-11-12, D-65)

The architect prepared the change on branch `brand-mark-aperture` (PR) but could not compile it: the architect session
has no Android SDK (Google and Gradle hosts are blocked there). The builder gates, fixes if needed, merges and releases.
Rules as in Phase 24 (schema 3 frozen, regression-first where there is logic, he/en, no secrets, D-43 key untouched).

- [x] **T490 [S2] Launcher icon.** `res/drawable/ic_launcher_foreground.xml` (new mark), new
  `res/drawable/ic_launcher_monochrome.xml`, `mipmap-anydpi/ic_launcher.xml` points `<monochrome>` at it. Background colour
  unchanged (`#2F8F6B`). Check: the adaptive icon renders in Android Studio's preview in circle, squircle and rounded square;
  nothing touches the safe-zone edge; themed icon on Android 13+.
- [x] **T491 [S2] One mark in notifications and the tile.** `res/drawable/ic_stat_kalil.xml` replaced (all notifications and
  the water QS tile already use it). Check: a reminder on a real or emulated status bar at 24 dp is recognisable;
  re-record any screenshot that includes it.
- [x] **T492 [S2] Alpha and daily app never look alike.** Manifest `android:label="${appLabel}"`; `defaultConfig` sets
  `@string/app_name`, `debug` and `benchmark` set `@string/app_name_alpha`; `src/debug/res/values/colors.xml` overrides
  `kalil_launcher_background` with slate `#3E4C47`. Test (red first): a unit or manifest-merge check that the merged
  debug manifest's label resolves to `app_name_alpha` and the beta's to `app_name`. Beta keeps id `app.kalil.beta` and the
  fixed key (D-43/D-44): installing over 1.4.2 must keep data.
  — 2026-11-12: `build_mark.py` regenerates all three XML files byte for byte; masks (circle/squircle/rounded square),
  themed and 24 dp status-bar renders checked (build log). `T492AppLabelTest` (3) red on main → green; beta label checked
  by `scripts/release_smoke.py` (merged release manifest label = `@string/app_name`).
- [ ] **T493 [S3] Docs and release 1.4.3.** README (brand line + download), CHANGELOG ("new icon"), `ops/build-log.md`;
  gate per `ops/local-release.md`; run number 107; publish on the `downloads` branch; send the APK as a chat file too.

## Phase 26 — v1.4.4 hotfix (owner 2026-11-30)

Two bugs the owner hit on his phone; decisions in spec.md › Clarifications › 2026-11-30. Rules as in Phase 24: Room
schema 3 frozen (D-58, no Migration, no column), backup goldens byte-identical, regression test red first, he/en strings,
D-43 key untouched.

- [x] **T495 [S2] Reminder settings cards never overlap the controls.** `ReminderSettingsSection` emitted three siblings
  into Settings' `Anchor`, a `Box`, so the „שהתזכורות יגיעו“ title and the access cards were stacked on top of the
  intensity row and the toggles. Fix: one `Column` root; every other `Anchor { … }` content checked for the same
  multi-root pattern. Test (red first): the real Settings place REMINDERS (`SettingsScreen(section = REMINDERS)`, Hilt)
  — the "Notifications" card title sits below the intensity row, bounds compared. Screenshot of the whole place with the
  cards (he + en, dark, 100 %).
- [x] **T496 [S2] Weigh-in follows wake-up time.** Pure rule in `:core` (test-first): an untouched default weigh-in
  (07:30) that falls inside the quiet hours rings at quiet end + 15 min; otherwise the stored time. Used where the alarm
  is armed and where Settings shows the time; no red quiet warning for the untouched default, a time he chose still warns.
  My day's save no longer pins the default to a fixed time. QA F31 G3, E2.
- [ ] **T497 [S3] Release 1.4.4.** PATCH=4, CHANGELOG (en + one he line), README status + download row
  „1.4.4-beta.108 · 2026-11-30“, `ops/local-release.md` (run 108, next 109), build log, `ops/qa/bugs.md`, CLAUDE.md.
