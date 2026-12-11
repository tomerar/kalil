# Open Questions & Assumptions (builder → owner/architect)

Format: `- [T###] Question → Assumed: … (change in <file>) — status: open|answered`

<!-- Builder appends below. The owner answers via the architect session, which records
answers in spec.md › Clarifications and marks the item answered. -->

## Phase 0 analysis (builder, 2026-11-07)

- [P0-01] Branch: builder-prompt says `001-mvp-core`, but this cloud session is bound to
  branch `ccr-a6cc6426-ttqle1` (harness rule: push only there). → Assumed: all work on
  `ccr-a6cc6426-ttqle1`; the draft PR from it to `main` plays the role of `001-mvp-core`.
  — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [P0-02] [T006] versionCode scheme: release = `base`, dev = `base*1000 + run` makes every
  dev build's versionCode *higher* than the later tagged release → installing the tagged
  release over a dev build is a downgrade (Android refuses → uninstall → data-loss risk,
  Constitution I). → Assumed: both use `base*1000 + n`; dev `n = run % 999` (0–998),
  release `n = 999`, so a tagged release always installs over every dev build of the
  same version, and the next version's dev builds install over it. (change in
  `android/app/build.gradle.kts`) — status: answered (approved 2026-11-08, see spec.md › Clarifications)
  - Update after checkpoint review: dev builds made after tag vX.Y.Z exists count as
    X.Y.(Z+1) (dev-build.yml sets `KALIL_VERSION_RELEASED`), and the dev suffix is
    `min(run, 998)` (no wrap-around). `assembleRelease` now fails without the signing
    secrets (override `-Pkalil.allowDebugSignedRelease=true` for experiments only — since 1.9.1 (F1-39, drift
    D191-17) `SigningGuard` refuses `KALIL_CHANNEL=release` with the debug cert even with the override).
- [P0-03] [T010] This builder runs in an **ephemeral cloud container** without GitHub
  CLI auth (no `gh secret set`) — a keystore generated here would be lost when the
  container is reclaimed and the owner could never back it up. → Assumed: do NOT
  generate the key here. Provide `ops/create-signing-key.sh` that the owner runs once on
  his own machine (creates `~/kalil-signing/`, sets the 4 GitHub secrets). Until then
  CI builds unsigned-release/debug **workflow artifacts only** and never publishes a
  differently-signed pre-release (that would later force an uninstall). — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [P0-04] [backup-format] The v1 `data` envelope lacks tables that exist in data-model:
  `microExercises`, `microWorkoutLogs`, `fastingConfig`, `fastLogs`, `claudeMessages`
  (and `foodItems` vs `food_item` naming is fine). → Assumed: added as **optional**
  arrays in formatVersion 1 (nothing shipped yet; readers treat missing arrays as
  empty). Contract updated in the same commit as the serializer. — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [P0-05] [data-model claude_message] FR-086 requires per-message outcome tracking
  (acted/ignored + timestamps) but the table has no columns for it. → Assumed: schema v1
  adds `notifiedAt?`, `actedAt?`, `outcome?(ACTED|IGNORED)` now (avoids an early
  migration). — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [P0-06] [ai-food-analysis] Request says `locale: "he-IL"` but FR-070 says AI answers in
  the selected app language. → Assumed: locale = current app language (`en-US` default,
  `he-IL` when Hebrew). — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [P0-07] [data-model profile] No current-weight column; onboarding asks weight. →
  Assumed: onboarding weight is stored as the first `weight_entry` (source MANUAL); the
  target calculator reads the latest weight entry. — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [P0-08] [weight_entry] "logicalDay unique among non-deleted" needs a partial unique
  index, which Room annotations can't express. → Assumed: enforced in
  `WeightRepository` (upsert by day) + test. — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [P0-09] [T022/T047] CI has no emulator. → Assumed: migration test and Compose UI flow
  tests run under **Robolectric** in `src/test` (allowed by Checkpoint P2 text); the
  `androidTest` path from tasks.md is not used. — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [P0-10] [T096] Material Theme Builder is a web tool. → Assumed: schemes generated with
  Google's official `@material/material-color-utilities` (the library Theme Builder
  uses) by a committed script `android/tools/gen-colors.mjs`; output `Color.kt` committed.
  — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [P0-11] Ponytail plugin is not installable in this cloud session (`/plugin` is a CLI
  command). → Assumed: YAGNI rule applied manually per `kalil-task` step 3; owner may run
  `/ponytail-review` later. — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [P0-12] [T097] detekt's latest **stable** line is 1.23.x (2.0 is alpha), which bundles
  an older Kotlin compiler than the project's Kotlin 2.4. → Assumed: use detekt 1.23.8;
  if it cannot analyse Kotlin 2.4 sources, keep ktlint + Android Lint as the gate and
  log detekt as blocked. — status: resolved (works with the Kotlin 2.4 sources, T097)
- [P0-13] Timezone: contracts use `+07:00` / Asia/Bangkok. → Assumed: the owner lives in
  Asia/Bangkok; the app always uses the device zone (no hard-coded zone). — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [T010] Keystore not created by the builder (P0-03). Owner steps: on your own computer,
  with JDK + `gh auth login`: `git clone tomerar/kalil && cd kalil && ops/create-signing-key.sh`
  → back up `~/kalil-signing/` to your password manager → Actions › dev-build › Run
  workflow. Tested here with a stub `gh` (keystore RSA 4096 / 30 y created correctly).
  — status: open (owner action)
- [T098] CI used JDK 17 (stack.md "JDK 17 toolchain"), but Robolectric's SDK 35+ sandboxes
  require a **JDK 21 runtime** (DefaultSdkProvider UnsupportedOperationException). →
  Assumed: CI/build runs on JDK 21; bytecode still targets JVM 17 (`jvmTarget = 17`), so
  the app's compatibility is unchanged. (change in `.github/workflows/*.yml`) — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [Review P1+P2] Language choice is stored only by AppCompat (per-app locale), not in
  `profile.language`, so it is not in backups and Claude can't read it. → Assumed: the
  in-app language switch also writes `profile.language` once a profile exists (done with
  T035 onboarding / Settings). — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [Review US2] Deferred (low): (a) restored `profile.language` is not yet applied to the app
  locale automatically — the owner can switch in Settings; (b) if a debounced backup chain
  fails after its retries, the next change or the daily run covers it (no immediate re-arm).
  — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [T010] Owner answer (2026-11-07): create the key in this session and send the .jks + alias/
  passwords as chat files. Done; secrets could not be set (proxy blocks the Actions secrets API,
  HTTP 403) → owner adds them via GitHub Settings. `ops/create-signing-key.sh` remains for a
  re-upload (`REUPLOAD=1`) or a future machine. P0-03 — status: answered
- [Review P4] Deferred (medium/low): AI hiddenFatLikely/dropped-item flags are not persisted
  (the oil question is always asked — FR-004 requires asking anyway); no "proposal ready"
  notification yet (notifications arrive with US3, v0.3.0); entry-level "same as last time"
  chip and logging a whole multi-item meal from Recents without saving it as a favorite;
  favorite logging from Today is long-press + 2 taps (from the Add Food hub it is 1 tap).
  — status: answered (approved 2026-11-08, see spec.md › Clarifications)
- [v0.1.0] Release APK is ~81 MB (budget < 30 MB, stack.md §4): R8/resource shrinking is off.
  Enabling it untested risks runtime crashes (serialization, Room, Hilt reflection) that debug
  tests can't catch. → Assumed: ship v0.1.0 unshrunk; enable `isMinifyEnabled` +
  `isShrinkResources` with a release smoke test in T092. Verified: the owner's key signs the
  release APK (SHA-256 49:72:32:EE…D4:32). — status: answered (approved 2026-11-08, see spec.md › Clarifications)

## 2026-11-08 — T050 sync (builder assumptions)
- `review/last-run.json` had no defined schema; the app reads `time` (ISO-8601 with offset,
  `runAt` also accepted) and the prompt now says so. Conservative: an unreadable file only
  hides "last Claude review", it never blocks sync.
- Push debounce is 5 min (contract: "≤ 10 min"); changes between 23:00–07:00 are held until 07:00.
- Localized dates in Settings are no longer wrapped in LTR isolation (it scrambled Hebrew dates).
- T051: restoring from GitHub saves the repo + token for sync only after a successful restore
  (same rule as the folder), so "Back → Start fresh" can't push an empty install over the data.
  The snapshot is read raw (works above GitHub's 1 MB JSON limit); shared photos come back
  best-effort from `photos/`.
- T052/T053 delivery policy choices: SUMMARY is exempt from quiet hours and the hourly limit
  (contract: "always pushed"); the limit is a rolling 60 min and a bundle counts once; overflow
  is held until the window frees, then shown as one bundle; bundling waits ≤ 5 min after the
  first due message; intensity scales the limit (Intense ×1, Normal ×⅔, Calm ×⅓, min 1);
  "ignored" = no reaction 3 h after the notification (or by expiry). Quiet hours default
  22:30–07:00 (same as reminders).
- T055: Accept from a notification applies the proposal directly (it is the owner's tap; the
  same NutritionValidator runs). If it can't apply (entry deleted, values out of range) a "tap to
  review" notification opens the feed — Android 12+ forbids opening the app from an action.
  Dismiss = outcome IGNORED (tells Claude the angle didn't land); open/reply/thumbs = ACTED.
  Exact alarms via USE_EXACT_ALARM (personal sideloaded app). Notification permission is asked
  once after onboarding. Quiet hours use the 22:30–07:00 default until US3's reminder settings.
- T056 feed: messages show once due (future ones stay hidden until deliverAt); expired/superseded
  ones never shown. Open corrections are pinned with Accept/Edit/Dismiss; Edit opens the values
  (validated again on Accept). Each reaction triggers a sync so Claude sees it next run. Light
  Markdown in `bodyMd` (bold/italic/links/lists) renders; anything else stays plain text.
  Settings › Claude sync has "Claude: up to N messages per hour" (1–10, default 6).

## 2026-11-08 — v0.2.0 checkpoint review (independent reviewer)
Fixed with tests: H1 an install that never restored can't push over GitHub data (per-install
adoption marker in noBackupFilesDir; Settings offers "Restore from GitHub (keeps both)" or
"Replace GitHub with this phone's data"); H2 a proposal applies at most once (state re-checked in
the transaction; feed actions cancel the notification); H3 notified-then-expired/superseded
messages are closed; M1 dedupe by deliverAt; M2 one delivery evaluation at a time + alert once;
M3 hourly-limit control shows the stored value; M4 messages seen in the open feed aren't notified
later; M5 a late SUMMARY waits for morning after a 60-min grace; M6 all remaining outbox folders
are imported before cleanup; M7 one sync at a time; M8 message ids restricted to a safe charset;
L1 rate-limit 403/429 retries; L2 "repo not found" error; L3 pushes in ≤ 10 MB / 200-file commits;
L6 feed shows messages as they become due; L7 notification Accept needs an unlocked phone.
Deferred (logged): L4 photos of deleted meals stay in the private repo (deleting a path that may
not exist risks a failing tree commit — revisit with a tree listing); L5 target falls back to the
calorie floor when no weight exists (onboarding always records a weight, so only theoretical).
- T063–T066 (US3): meal reminders fire 45 min after a meal window ENDS (tasks.md wording),
  only if that meal has nothing logged. Defaults: water every 90 min 08:00–21:00, weigh-in
  07:30, quiet hours 22:30–07:00 — one quiet-hours setting shared by all reminders and Claude.
  Rows are written only when the owner changes a setting (no migration needed for defaults).
  Snooze ("Later") = 30 min, never into quiet hours. Inline weigh-in accepts 30–300 kg only.
  Onboarding ends with a "reminders that arrive" step (notifications + battery exemption +
  OnePlus guidance); Settings › Reminders shows the same checks plus "a reminder didn't arrive".

## 2026-11-08 — v0.3.0 checkpoint review (independent reviewer): no HIGH
Fixed with tests: M1 a snooze survives later re-arms; M2 reminder times on the wall clock from
one clock reading (DST-safe) + re-arm on time/time-zone change; M3 "didn't arrive" recorded before
a stale schedule is overwritten and cleared when a reminder is off; M4 widgets read live data in
their session (a tap redraws at once); M5 interval stepper labels say what they do; M6 water
windows past midnight work, and a time inside quiet hours shows a hint instead of silently never
firing; L7 reminder settings saved one at a time, quiet hours one shared value; L8 tile tap can't
be lost; L9 grouped/isolated numbers in notifications, widgets, tile; L10 Claude's alarm follows a
quiet-hours change at once.
Deferred (logged): meal notification "Log favorite" action and per-notification deep links
(water → water sheet, weigh-in → weight dialog) — today they open Today; nice-to-have for v1.0.

## 2026-11-08 — Phase 7 (US5) builder choices
- Outlier weigh-ins (> 2 kg from the trend): a weight typed in the dialog is confirmed there
  ("Save anyway"); a Health Connect import that far off is ignored until the owner types that
  day's weight. No schema change needed.
- Weekly update runs from a daily worker and acts once per week (week starts Sunday); a missed
  Sunday is caught up the next day. A row is written also when nothing changes, with the reason.
- target_history.reason is a code + numbers (e.g. `UPDATED;observed=2410;trend=-0.84`), shown in
  the owner's language; the old seed text ("Initial target") is shown as written.
- Current target = manual target (floored) > latest weekly target in effect that day > formula.
- CI note: dev-build #4 failed on a Robolectric jar download (runner network); consider
  pre-fetching Robolectric's android-all jars in CI during polish.


## 2026-11-08 — v0.4.0 checkpoint review (independent reviewer)
Fixed with tests: H1 the weekly update trusts the same confirmed weigh-ins as Progress (one shared
rule); H2 no weight yet → no weekly row (never a floor-locked target, never an estimate seeded
from a fallback); H3 backup merge keeps one weekly target per week (natural key) and Progress
lists by id; M1 the ±150 weekly limit never makes the deficit exceed the safe pace (new reason
PACE); M2 a Health Connect weigh-in the owner deleted stays deleted; M3 switching to maintenance
sets target = estimate from today; M4 "not enough weigh-ins" is its own reason (no blame), and
the regain alert shows in Progress; L1 copy no longer asks for an impossible action; L2 reasons
show the smoothed estimate, no fixed "3 weeks", and a late weekly run takes effect from the run
day (never retroactively). Deferred: Today's weigh-in dialog compares with the latest weight, not
the trend (Progress uses the trend) — small, revisit with the Today redesign (002).

## 2026-11-08 — v0.5.0 checkpoint review (independent reviewer)
Fixed with tests: H1 a fast the owner broke is never recreated for the same night (one fast per
planned start); H2 "Break the fast now?" is asked in the morning part of a fast too — the FR-035
lift applies only after today's eating window closed (or after the cut-off), and Today's card
follows the same rule (`FloorSafety.eatingTimeOver`); H3 a cut-off at/after midnight uses the
state machine (a 00:00 cut-off no longer flags daytime food); H4 food saved inside the active fast
from any path (widget, tile, snack sheet, planned snack, reminder) ends it as broken early at that
time, and a fast that completes checks for food logged inside it; M1 weekday/weekend rates divide
by logged days; M2 weekend = Friday + Saturday (owner in Israel); M3 "after 21:00" includes the
small hours before 04:00; M4 switching to a cut-off mid-fast clears the unfinished fast; M5 a fast
is complete unless food was logged inside it (DST nights no longer count as broken); L1 a cut-off
at the 04:00 day start = no cut-off; L2 the snack wait and planned snacks survive rotation; L3 the
countdown is no longer announced every second; L4 the break is recorded when food is saved (Yes +
cancel = no change) and boot/time-change also syncs the fast log.
Deferred (logged): fasting notification actions "End fast · Snooze 30m" and a live chronometer
(design-system §10) — with the fasting Live Update in 002; under-the-floor food after a lifted
cut-off still gets the (skippable) check-in — harmless, revisit with Insights.

## 2026-11-08 — Phase 9 (US6) builder choices
- Movement settings (reminders, nudge, micro-workout prompts, walk reminder) are stored as JSON in
  the WORKOUT and WALK `reminder_config` rows — no schema change, travel with backups. Quiet hours
  stay one shared value (the reminder rows'); movement and Claude read it from there.
- Seeded exercise names are keys ("@pushups") shown in the owner's language; custom names as typed.
- Seeds (3 plans, 5 exercises) use fixed ids and timestamp 0, so any merged backup row wins.
- Steps are per logical day (04:00–04:00). Workout calories are never added to the budget (US6 #4).
- No chat/history table is needed for Phase 9; a workout or micro-workout can be undone (snackbar)
  or deleted from Progress (soft delete).

## 2026-11-08 — v0.6.0 checkpoint review (independent reviewer)
Fixed with tests: H1 movement notifications got their own id range (they replaced fasting ones);
H2 seeds can't duplicate or resurrect plans after a merge restore (fixed ids, timestamp 0, one
seeding at a time) — F10_R1; M1 Claude's quiet hours read the shared reminder value only; M2 two
workouts on one weekday = one planned day, the reminder names the plan whose time came; M3 the
walk reminder quotes steps only if read in the last hour; M4 undo after logging + delete on
Progress; M5 exercises can be edited (amount) and custom ones deleted; M6 day file
`microWorkouts.prompted` = prompts sent so far; L1 workout and nudge Done no longer share an
intent; L2 notification actions run one at a time; L3 settings changes are read-modify-write;
L7 a revoked Health Connect permission shows "Turn on" again; L10 "1–600" and "19:00" isolated
LTR, unused strings removed, pace formatted locale-free; L11 stepper labels say what they change,
sub-headings are headings.
Deferred (logged): L4 plans before 04:00 are matched to the logical day (rare; revisit with
user data); L5 a workout reminder inside quiet hours is dropped, not deferred; L6 the streak judges
past weeks by today's plan and looks back 26 weeks; L8 the movement summary refreshes on the next
change after 04:00, not exactly at 04:00; background step reads need READ_HEALTH_DATA_IN_BACKGROUND
(Claude's day file has steps from the last time Kalil was open) — polish/1.0.

## 2026-11-08 — Phase 10 (US7) builder choices
- Coach chat history lives only on the screen (not stored); every question is sent with a fresh
  deterministic context (`CoachContextBuilder`, ≤ 2k tokens).
- `memory/food-knowledge.md` is pulled with the sync and cached in no-backup storage (it's Claude's
  file; restored by the next pull).
- Weekly summary week = Sun–Sat (like the weekly target), due Sunday 20:00 (logical day), caught up
  for up to 4 missed weeks; the app's AI text is under "## Coach (Gemini)" so "## Narrative" stays
  Claude's; the file is pushed only while it doesn't exist in the repo.

## 2026-11-08 — v0.7.0 checkpoint review (independent reviewer)
No HIGH. Fixed with tests: M1 the weekly file is never overwritten once in the repo and the app's AI
text has its own heading; M2 one weekly summary per week on merge restore (natural key) and one file
per path per commit; M3 a missing narrative is retried during the following week and up to 4 missed
weeks are summed up (newest notified); M4 coach and narrative calls disable "thinking" and allow 1,024
tokens; M5 the weekly notification is silent during quiet hours; L1 chat turns alternate and start
with the owner; L2 the owner data goes in as quoted data, the rules stay the system instruction; L3 the
food-knowledge cache is deleted when Claude removes the file and is cut on characters; L5 the weekly
card shows its week and only recent weeks; L6 "within target" = floor..target; L7 TalkBack says who
is speaking, answers/errors announced, progress labelled; L8 stats JSON fixture test.
Found while testing: right after midnight on the logical Sunday the summary was treated as not due
yet — fixed (minutes counted from the 04:00 day start).
Deferred (logged): L4 the shared AI rate limit is checked before AI-off/no-key (one token per tap);
L9 "2/3" in the notification isn't bidi-isolated (renders correctly; no Hebrew mixing).

## 2026-11-08 — Phase 11 builder choices
- T092: release builds ship ARM only (arm64-v8a + armeabi-v7a); x86 libraries served emulators
  only (debug keeps all ABIs). Release APK 16.5 MB (budget 30 MB). No emulator here (no KVM), so the
  release smoke test checks the R8 output in CI (size, every @Serializable keeps its serializer,
  every manifest component kept) and the device part is in `ops/manual-tests.md`. Performance
  (cold start < 1.5 s, Today < 300 ms) is measured on the phone with `android/scripts/perf.sh`.
- CI: a minified release (debug-signed, never published) is built on every PR so R8 problems are
  caught before main.
- Found: BackupScheduler/SyncScheduler blocked on WorkManager futures inside coroutines; that hung a
  test (and a CI run). Fixed (Flow API, time-boxed); unit tests now run on a plain Application.
- T093: "What's new" items are a string array per release (en/he), shown once after an update.

## 2026-11-08 — Phase 11 review (independent reviewer)
No HIGH. Fixed: M1 the release smoke check now requires each `$$serializer` by its exact name (a
negative test proved it fails when one is stripped), counts declarations vs annotations; M2 missing
build outputs fail the check; M3 the R8 mapping file is attached to every dev pre-release and
release (decodes crash traces); M4 "What's new" notes carry the version they describe
(`whats_new_version`) — no stale notes after a bump; L1 Glance widget provider keeps its name; L2
worker class names are checked; L4 an update from a build without the feature shows the notes once
(fresh installs never); L5 exercise switches have their own TalkBack name.
Suggestion for the architect (not changed by the builder): add "update `whats_new_items` +
`whats_new_version` (en/he)" to the kalil-release skill checklist; the builder does it at each release.
Deferred (logged): L6 disabled switch label not dimmed; L7 `runCatching` around suspend calls in the
schedulers also catches cancellation (pre-existing, harmless there).

## 2026-11-08 — Phase 12 T110 builder choices (risk controls)
- **[answered A6, ops/architect-answers-2026-11-08.md]** R07 photo retention: risks.md suggests "keep photos 180 days by default". Question → Assumed the
  conservative default **Keep forever** (deleting the owner's photos is data loss); the owner can pick
  1 year or 180 days in Settings › Backups. Photos are removed only after a folder backup that mirrors
  photos succeeded (the folder copy stays). Meals and numbers are never removed. Storage meter turns
  red at 1 GB.
- **[answered A7, ops/architect-answers-2026-11-08.md]** R05 integrity: automatic backups pause when a table that had ≥ 10 rows is empty or the total of the
  key tables (meals, weights, water, favorites, workouts) fell below half of the last backup; the owner's
  "Back up now" counts as confirmation.
- R03 AI health counts are kept on the phone only (no-backup storage), 7 days.
- **[answered A5, ops/architect-answers-2026-11-08.md]** BUG-005 / data-model.md "tombstones purged after 30 days": Question → Assumed keep tombstones (no
  purge). A purged tombstone lets an older backup (merge) resurrect a deleted meal; storage cost is tiny.
  Architect: confirm or amend data-model.md.
- **[answered A8, ops/architect-answers-2026-11-08.md]** QA F01 G1 lists "day setup" and "coach-marks" (ux-flows §9 steps 5 and 7); neither exists in the
  app and no task in tasks.md covers them (meal times are set in Settings, defaults are seeded).
  Question → Assumed out of scope for 001 (the test covers the existing path); propose for 002's
  onboarding redesign. Architect/owner: confirm.
- **[answered A9, ops/architect-answers-2026-11-08.md]** QA F02 M1 "safety copy listed": no screen lists the restore safety copies (they're files in
  `restore-safety/`). Assumed acceptable for 001 (the copy exists and restores); listed for 002.

## 2026-11-08 — Phase 12 charters (T112) — choices and open S4s
- **[answered A3, ops/architect-answers-2026-11-08.md]** **Stale Claude corrections** are detected by time: the meal changed after the message was imported.
  A change between Claude's review (:00) and the import (:05) is not caught; a future outbox field
  "basedOnUpdatedAt" would close it (contract change → architect).
- **Edit form conflict** uses a content fingerprint, not timestamps (two writes in the same ms are caught).
- **Daily self-checks** now run at ≈ 10:00 and skip quiet hours; a reminder is not lost, it comes next day.
- **[answered A1, ops/architect-answers-2026-11-08.md]** **Architect question:** the weekly summary job runs Sunday 23:00 — inside default quiet hours. It is
  posted silently today. Keep 23:00 or move it to Monday 08:00?
- **[answered A11, ops/architect-answers-2026-11-08.md]** **S4 (open, logged for 1.0):** PortableSettings does not carry the Claude hourly limit or the Health
  Connect steps switch; ENTRY_GONE messages stay open in the feed; dismissing one notification of a
  bundle leaves the summary; outcome may be overwritten when the notifier and an owner tap race (guarded
  by ClaudeMessageLock — no repro).
- **[answered A10, ops/architect-answers-2026-11-08.md]** **Phase 12 review (independent reviewer) — fixed:** stale window now covers Claude's review lag
  (90 min, ignoring the first 10 min after logging = AI analysis); deleted meal → ENTRY_GONE, not STALE;
  conflict banner announced (live region) and scrolled into view; quiet hours only hold notifications
  (weekly bookkeeping still runs); restore re-arms alarms even if a later step fails; each re-arm runs
  on its own. **Logged (S4):** on a conflict the owner's typed changes are replaced by the latest meal
  (he re-types; nothing saved is lost); the form's version check is not in the same transaction as the
  save (a sub-second window).
- **[answered A2, A4, ops/architect-answers-2026-11-08.md]** Daily Claude summary moves to 22:00 (before
  quiet hours); R17 platform check = monthly maintenance session (`ops/monthly-maintenance-prompt.md`).

## 2026-11-08 — Phase 12.5 checkpoint review (independent reviewer)
Fixed with tests: safety copies are never pruned automatically and never collide in name (F02 M3);
a meal deleted while editing → "Keep mine" saves the draft as a new meal, "Use latest" closes (F07 M5);
corrections for a removed item close by themselves; meal windows must end before quiet hours
(DaySetup); night-shift quiet hours keep the summary at 22:00 (DailySummaryTime); safety-copy rows wrap
at 200 %. **Logged (LOW, deliberate):** handling one message clears the whole bundle notification (its
other messages stay in the feed); Back from the Reminders step re-enters it (same as the other steps);
tip 3 (the + button) is a card at the top, not anchored to the button — 002 Phase 13 replaces tips with
the v2 components.

## 2026-11-08 — 002 Phase 13 builder choices
- **T202 material3 1.5.0**: Google Maven lists 1.5.0-rc01 as the newest (no stable); the Compose BOM
  2026.09.00 resolves material3 1.4.0. → Assumed: stay on 1.4.0 with the v2 wrappers (KalilMotion,
  KalilShapes, KalilHaptics); T249 stays conditional (re-check at the monthly maintenance session).
- **T203/T204 data-color distinctness**: design-system v2 §B tones measure below the ΔE ≥ 12 rule for
  some pairs (light: calories–Claude 9.0, protein–fasting 9.1, carbs–water 8.1; dark: calories–Claude
  9.5, protein–fasting 7.9, carbs–water 11.4, water–fasting 11.9). The spec says never change data
  colors → Assumed: keep them; ThemeQualityTest tracks these pairs with a 7.5 floor (they never share a
  chart) and enforces ≥ 12 for every other pair and data-vs-primary in all 30 schemes. **Architect
  question:** adjust these tones in a later design pass?
- **T204 Ocean seed**: `#0F6E73` failed data-vs-primary (dark carbs ΔE 11.4) → changed to `#0E6E68`
  (worst ΔE 16.2), per "adjust the seed, never the data colors". Recorded in design-system Part A §A.

## 2026-11-08 — Phase 13 checkpoint review (independent reviewer)
Fixed: the theme-reveal overlay can no longer stick on screen when Settings closes mid-reveal (reset
in `finally`); deleting a meal no longer plays the "Saved" morph/haptic (separate `saved` flag); the
confirm label wraps at 200 % (no clipping); the capture menu honours in-app reduce motion; REJECT +
shake fire once per refused Save (attempt counter, not set equality); the reveal uses the real target
colours (contrast, true black) and doesn't replay for the current theme. **Logged (LOW):** "System"
contrast is read when the root recomposes (no live listener — applies on next open); one frame of
the default theme can show at a cold start before DataStore loads (splash covers it on device).
- **T218/T219**: shared elements implemented for FAB → Review, ring → Progress target, weight tile → weight
  chart, meal row → entry; there is no Claude card detail screen yet (the feed shows the full card) → that
  pair is skipped. Sheet scrim blur: not applied — M3 1.4 bottom sheets have no blur API and RenderEffect
  blur costs frames on the OnePlus; the scrim dims only (spec allows "blur only when supported"). Predictive
  back: enabled in the manifest; Navigation animates it with the same fade-through/shared bounds.

## 2026-11-08 — Phase 14 checkpoint review (independent reviewer)
Fixed: the benchmark build has its own app id (`app.kalil.benchmark`) — it can never clash with the
owner's signed app; the fasting card is back under the ring during an eating window / open cut-off, and a
fast ending while Today is open shows the ring (no empty hero); the layout freeze waits for movement data
and lives in the ViewModel (returning to Today keeps it — no fallback frame); scroll-to-new-entry fires
once; CI prefetch covers `:benchmark`; the water tile announces "Open water"; Review says "Reading your
description…" for text entries. **Logged (LOW):** Review's floating toolbar may leave a nav-bar-high gap
above the keyboard (outer Scaffold insets) — check on device; the calm NextActionCard keeps a "Snap"
button (it matches the text); Review-open Macrobenchmark not written (startup + Today scroll cover SC-D2/3);
life modes reach the layout policy with Phase 16.

## 2026-11-08 — Phase 15 checkpoint review (independent reviewer)
Fixed: End fast (notification or Today) now removes the ongoing notification at once — an ended fast
wins over the plan's "fasting" until the window opens; the app watches the fast log; a fast left "active"
from an earlier night is closed at its planned end (or first meal) so tonight's fast can start. A cut-off
day arms a wake-up exactly when the kitchen closes, so "kitchen closed" appears on time with its own text.
Only a fast refreshes every 15 min; other phases wake only at their edge. The countdown ends on the minute.
The weight widget opens Today's weight dialog once per tap (no reopen when returning to Today). The chart
scrub ticks once per weigh-in crossed. Widgets refresh as soon as the theme changes. A goal more than 5 kg
from the shown weights no longer flattens the chart (the line is left out). The water notification shows a
progress bar only when a goal is set. "New low" copy is now "Lowest so far" / "הכי נמוך עד עכשיו".
**Logged (LOW):** the widget "next action" refreshes on data change or the 30-min update, not on the clock
alone; the "lowest so far" line uses the trend, not single weigh-ins (deliberate: no praise for a noisy dip).

## 2026-11-08 — Phase 16 checkpoint review (independent reviewer)
No data-loss risk found: MIGRATION_1_2 matches 2.json (CREATE only), backup arrays optional, merge keyed.
Fixed: tapping the ring opens Progress again (combinedClickable; long-press = timeline, with a TalkBack
action); the life-mode sheet shows the mode Today knows (never a stale "Normal"); Today, widgets and the
Weekly Story follow life modes (no meal asks or kcal numbers in Sick/Break, Travel without meal asks; a
week mostly in a mode gets a "rest" story, paused days don't count as planned workouts); choosing a mode
ends every open period atomically (a merge restore can't leave two); length options are radio rows that
wrap at 200 %; the avatar is labelled "Settings and life mode"; timeline numbers formatted/LTR and in
logical-day order; the story card sits under the meals (anchors never move); the celebration line stays
2.5 s and never blocks touches; water/weight logging counts as "not quiet"; Claude's story note is plain text.
**Logged (LOW):** "already celebrated" keys are device-local (not in the backup) — after a reinstall today's
milestones may play once more; accepted (harmless, avoids a backup format change).

## 2026-11-08 — 003 Easy Mode (builder)
- Q: `ops/easy-mode-prompt.md` says branch `003-easy-mode`; this builder session may only push to its
  designated branch. → **Assumed**: work on `ccr-a6cc6426-ttqle1` (same flow: PRs into main after green CI).
- Q: "Skip" on Day setup (copy-fixes #5 renames it "Continue with the automatic fix") — what's left for it to do?
  → **Assumed**: it is the same as Continue (keeps wake/sleep, applies fixes), shown as a text link so the
  primary path stays obvious; nothing is ever discarded (U-O-04).
- Q: Where does the "we arranged N meals" confirmation appear when Continue moves to the next step? →
  **Assumed**: a long toast (survives the step change), plural-aware in both languages.

## 2026-11-08 — 003 Phase 17 checkpoint review (independent reviewer)
Fixed (with tests): recognition switched off no longer shows "✓ on" — the wizard says it's off and turns it on
(the camera/coach loop is gone); the Add Food camera and "write what you ate" check for the key too; short days
(8:00–8:14 awake) get a real dinner and every day gets a snack, so every "fix" changes something (exhaustive
wake × awake test); Continue tells when it had to set a bedtime; Skip and Continue are one button whose label says
it will fix; "GitHub already has data" has its own message and the feed's sync errors carry a Fix button;
Settings scrolls to the linked section once (no snapping back); the OnePlus "yes, done" is remembered;
a Snap notification on a cold start waits for the key check; back from Reminders returns to "Your day" without
re-confirming; a tap before meals load keeps them; typed key survives rotation; sheet rows announce as buttons;
copy: gender-neutral "auto-moved" line, quiet-hours note without the old 23:00 exception, "קליל" (no Latin
Kalil), "חיבור ל-Claude" instead of "סנכרון", one feature name, plainer wording (CopyLintTest now also catches
Latin Kalil and "סנכרון" in Hebrew).
- 2026-11-08 T319 "Start fast" on the card for a cut-off plan? → Assumed: intermittent plans only (a cut-off
  kitchen has no fast to start/end; the card shows status there). "End fast" uses the existing kind confirm.
  The craving chip lives in the Snack section (never moves Today's anchors, F15) from 14:00 to the 04:00 day end.
- 2026-11-08 T322 meal chips "in time order" → Assumed: breakfast, lunch, snack, dinner is already the day's order
  (MealPlanSuggester always puts the snack between lunch and dinner); the fix is wrapping (FlowRow) so "Dinner" is
  never cut off. Live barcode = Google code scanner (ML Kit, no camera permission); photo path stays as fallback.
  Rings: kept, with a legend on tap (words + %), not removed.
- 2026-11-08 T323 re-audit #1 (fresh agent): 0 S1, 6 S2, 11 S3, 3 S4; phase review: 2 HIGH, 3 MEDIUM, 7 LOW.
  Fixed: all 6 S2 (R-01 past-day actions, R-02 chart LTR, R-03 per-field errors, R-04 Claude connect steps,
  R-05 repo name in backups + two-key banner, R-06 "Restore this backup"), H1/H2, M1–M3, L1/L3/L5/L7, and S3
  R-07–R-16 (except R-17). Left as S3/S4 polish: R-17 (avatar → Settings label), R-20 (30-day "—"), L2 (Back
  inside Settings), L4 (viewed day shifts at 04:00), L6 (hub subtitles on Android ≤ 12 — owner is on 15).
- Question: past-day water/weight → Assumed: they are "now" things — Today returns to today first, then logs.
- Question: Claude repo name prefilled? → Assumed: not possible (the app can't know his GitHub name); the steps show
  an example and GitHub's key page opens pre-filled (name, 90 days, contents access).
- F12_G1 language test: passes alone, timed out twice under full-suite load → timeout 30 s (assertion unchanged).
- 2026-11-08 T323 re-audit #2 (fresh agent): 0 S1, 6 S2 (E-01…E-06), 8 S3, 2 S4. Fixed all S2 + E-08…E-16 except
  E-07 (weekly notifications open Today, not Progress — S3, kept). Question: weigh-in inside the new quiet hours →
  Assumed: move it (and the water start) to 30 min after waking automatically, say so in the confirmation, and offer
  the same move as a button in Settings › Reminders (his own in-day times are never touched).
- Question: where does the coach live without Claude? → Assumed: "Ask the coach" in Today's avatar menu and
  "Ideas from the coach" in the craving sheet (no new tab).
- 2026-11-08 T323 re-audit #3 (fresh agent): 0 S1, 4 S2 (A-01…A-04), 5 S3, 4 S4. Fixed all S2 + A-10, A-12.
  Question: where to edit goal/profile after onboarding? → Assumed: a "My goal" place in Settings reusing the
  onboarding profile + goal steps, pre-filled; Save keeps everything else and adds a weigh-in only if the weight
  changed. Kept for later (S3): A-05 weigh-in typo check in the notification + editing past weigh-ins, A-06 steps
  permission hand-off, A-07 longer Undo + deleted-items list, A-08 (suspected) sheet at 200 %, A-09 gear icon.
- F12_G1 language test: flaky only under full-suite load (passes alone); kept the 30 s wait, noted as a known issue.
- 2026-11-08 T323 re-audit #4 (fresh agent): 0 S1, 2 S2 (steps deep link, steps denial dead end), 6 S3, 5 S4.
  Fixed both S2 + A-09 (RTL path arrows ‹ in Hebrew), A-13, A-15. Kept (S3): A-03 onboarding resume after a kill
  mid-way (the notifications banner + photo gate cover it), A-04 monthly restore drill has no "check" button,
  A-05 Claude wizard can't create the repo itself, A-06 coach notes line before Claude, A-07 life-mode Save.
- 2026-11-08 T323 re-audit #5 (fresh agent): **0 S1, 0 S2** → T323 passed. Kept (S3/S4, next round): N-01 resume
  onboarding after a kill, N-02 battery warning on Today, N-03 coach notes line before Claude, N-04 coach "AI off"
  copy, N-05 photo screen re-tests on open, N-06 past-day note, N-07 scale weight under Advanced, N-08 remembered
  Health Connect "no", N-09 units in labels + Hebrew article, N-10 (suspected) folder permission failure, N-11–N-13.
- 2026-11-08 CI red on PR #14 (F20_M1): not a regression — the test runs on the real clock and the seed's fasting
  plan asked "Break the fast now?" before the photo-setup offer at night. Fixed the test (no fast in F20 cases);
  local gate had reused cached test results, so fresh `--rerun` runs are now part of the pre-push check.
- 2026-11-09 Phase 19 independent review: 1 HIGH (alias fallback undone by the migration), 6 MEDIUM (test timeout
  lost the evidence; per-request not per-call budget; diagnostics only in crashes; Invalid shown as "works"; copy
  promised a model switch on timeout; fallback could overwrite a model picked mid-call) — all fixed with tests
  (F05_B12, F05_I3, F20_B5). Kept (LOW): 403 "API disabled" reads as BAD_KEY; SSL/proxy errors read as NO_NETWORK;
  the picker hides preview models; thinking refusals are remembered per process only.
  Question: how does the owner send diagnostics? → Assumed: "העתק פרטים" under the test result copies the last 20
  redacted calls to the clipboard (and they are in crash reports).

## 2026-11-09 — 003 Phase 19b (T339–T342, from the owner's 1.2.2 diagnostics)
- Question: a 2.5 model the owner picked on purpose (MODEL_CHOSEN) — keep it? → Assumed: no; every 2.x name reads as
  the 3.x default (Google answers 404 for new keys, so keeping it only costs a round trip). The picker hides 2.x.
  The slow `gemini-flash-latest` alias also always reads as the default: the picker never lists aliases, so only a
  1.2.2 fallback (which marked it "chosen") can have stored it.
- Question: how to fit "try a faster model" into the 25 s test? → Assumed: while a faster model exists, the first
  model gets 60 % of the time left (15 s), the faster one the rest; only once per test; photos never switch on a
  timeout (45 s on one model, retried later by the queue).
- Question: follow any "use models/X" hint? → Assumed: only `gemini-…` names (charset-checked), never one already
  tried in this call; it is kept like any fallback that works.
- Question: the thinking level for 3.x Flash-Lite? → Assumed: "low" (as for 3.x Flash); if Google refuses it, the
  existing one-retry-without-thinking path (F05_B9) covers it.- Independent review of the Phase 19b diff: 2 MEDIUM fixed with tests — M1 a test timeout cut short and replaced a
  model the owner picked (now: a pick gets the whole 25 s and is never swapped, F20_B7); M2 fallbacks were stored as
  "picked" (now `setGeminiModel(model, picked = false)` for fallbacks). L3 fixed: the hint is read in any case and
  never names a closed 2.x or preview model. Kept (LOW): a stored 2.x value is replaced only when read (shown as the
  default everywhere, rewritten on the next fallback/pick); the default (already the fastest) has nothing faster to
  try on a timeout — the error is shown with its "פרטים"; keep() is check-then-set outside one DataStore edit
  (unchanged from 1.2.2, tiny window).

## 2026-11-09 — 003 Phase 20 (T350–T357, D-52: recognition in Claude)
- Question: the contract says "take the first fenced block" and also "several blocks → the last one wins"? →
  Assumed: the **last** block wins (Claude's correction is always the newest); if that last block is broken, Kalil
  says so instead of quietly using an older one.
- Question: what source is a Claude meal saved as? → Assumed: `TEXT` with status CONFIRMED and Claude's note as the
  entry note — no new enum value, so the backup format (v1) and older Kalils stay compatible.
- Question: slot when Claude sends `null` and the time is outside every meal window? → Assumed: Snack (he can change
  it with one tap before Confirm).
- Question: a "time" later than now? → Assumed: up to 15 min ahead is clock skew (= now); more means yesterday
  (he ate at 23:40, shares at 00:30).
- Question: a new share while a Claude review is open? → Assumed: the new answer replaces the open review (newest wins).
- Question: how to avoid Android's "pasted from your clipboard" toast on every return? → Assumed: only a *new* clip
  (by its timestamp) is read, and only when Kalil has focus.
- Question: the coach chat (Gemini) — move or hide? → Assumed: "Ask Claude" opens the Claude app everywhere the coach
  was (Today menu, craving sheet, Claude tab); the weekly summary keeps its numbers, no in-app narrative.
- Question: the stored Google key? → Assumed: deleted from the phone at the first 1.3 start (not just hidden).
- Question: retired AI settings in backups (`aiEnabled`, `geminiModel`)? → Assumed: kept in the backup shape with
  their defaults so older Kalils can still read a 1.3 backup; ignored by 1.3.
- First-time re-audit of the logging flows (1.3.0): 0 S1, 3 S2, 7 S3, 5 S4. Fixed: C-01 (onboarding says Claude is or
  isn't on the phone, "install" button; no "nothing to set up" next to a setup step), C-02 (Hebrew in-app skill
  check instead of the GitHub page), C-03 (old entries say "להזנה ידנית" / "מחכה לאישור שלך", never "waiting for
  analysis"), C-04 (skill check on "no meal in this answer"), C-05 ("עדכן את קליל" button), C-06 (the meal he picked
  before going to Claude is kept, 3 h), C-07 (banner: "העתקת ארוחה מ-Claude — להוסיף אותה?" / הוסף / לא, תודה),
  C-08 (craving "log something else" → all ways to log, for a snack), C-09 (left-out items named), C-12 ("Ask
  Claude" skips the food guide), C-14 (copy). Kept: C-10 (send an old photo to Claude — rare, ≤ 1.2 leftovers only),
  C-11 (old review flashes "waiting" for a frame — unreachable for new meals), C-13 (Claude badge: no way to tell
  a Claude meal from an old text meal without a format change), C-15 (Settings wording, S4).
- Independent code review of Phase 20: 6 MEDIUM fixed with tests — M1 Share opened a second Kalil inside Claude's
  task (MainActivity is singleTask now), M2 a share and a copy of one answer could both be saved (atomic claim at
  Confirm; "Add again" still possible), M3 a time still ahead silently went to yesterday (said in words + "אכלתי את
  זה עכשיו"), M4 back-dated meals looked edited (created = now), M5 the clipboard check read any clip (text only,
  never a sensitive clip), M6 a huge shared chat in the saved state (last 100k chars). LOW fixed: L7 Hebrew `"` before
  raw JSON, L8 one-line fence and "Meal" case, L9 contract wording, L10 legacy Confirm spinner, L12 malformed share.
  Kept (LOW): L11 a ≤ 1.2 backup restored mid-session shows "waiting" until the next start; L13 the yesterday time
  uses today's UTC offset (an hour off only across a DST change — Bangkok has none).

## 2026-11-10 — v1.4.0 run (004 + stability + 1.3 leftovers), builder
- Question: EGM plugin install isn't possible in this cloud session → Assumed (T450 fallback): EGM cloned to a temp
  folder outside the repo, skills followed by reading; Goldfish reviewers dispatched by the main session (a subagent can't
  start subagents here). Nothing from EGM is committed.
- T452 resolutions B0–B22 (`docs/reviews/2026-11-10_004-goldfish-builder.md`), each logged here:
  - B0 tasks.md rewritten as the single source (G30 splits as checkboxes, order, glossary, English glosses).
  - B1 Question: G8's pushSeq needs a per-row sequence the v3 list doesn't have → Assumed: a DB-derived monotonic write
    clock (`updatedAt = max(now, maxUpdatedAtInDb + 1)`), no schema column; cursor stays updatedAt-based, immune to clock
    jumps; merge last-write-wins (G8). Meets G8's "clock back 2 h" test.
  - B2 T433 = G3 table + G4 store (a) and G2 per-app files (b); no cross-app refusal.
  - B3 No schema-3 APK leaves the branch before T419; T455 cut-off = before T417 starts.
  - B4 One FoodRepository write path with side-effect steps in one transaction + architecture test (T439).
  - B5 No coroutine Mutex inside a Room transaction; fast recompute is pure and runs inside the food transaction.
  - B6 Real upgrade = no installId and a legacy DataStore key present; the blocking choice is persisted.
  - B7 Notification Undo works after process death (ids in the PendingIntent, idempotent receiver).
  - B8 Planned entries: PLANNED_ENTRY alarm channel; MealTimeLearner ignores them.
  - B9 `fastBreakKcal` (Int, default 20) in DataStore + PortableSettings, shown in Settings › Habits.
  - B10 T453 gets one line per ID after T451.
  - B11 Reuse: NotificationGate on QuietHours, AlarmLedger = ReminderLog generalised (device-local), device-local store =
    SyncAdoption generalised, FastLogState = row lifecycle (FastState stays), PortionMath and UndoEvent extended.
  - B12 STALE is derived; a sweep writes EXPIRED 24 h after deliverAt.
  - B13 1.3 Claude meals stay TEXT (no backfill).
  - B14 EntryWithItemsRow with tombstone filter.
  - B15 T447b right after T410b.
  - B16 G6 → T410, G25 → T418, G26 → T438.
  - B17 Held notifications are durable (AlarmLedger).
  - B18 DST gap/overlap for re-stamps via ZonedDateTime.of.
  - B19 Jaccard on normalised names.
  - B20 Lock-timeout outcomes (retry / resume / banner).
  - B21 T454 uses session credentials only.
  - B22 T420a (parser) done early with DR-20 — accepted order exception.
  - Stage 8 (intermediate zoom-out): 0 BLOCKER; 4 MAJOR applied: WriteClock owner (T439/T440/T436), `writeSeq` = write-clock
    high-water mark, `fastBreakKcal` owners (T433b, T445), T454 = dry run only until T419.

- **T454 (2026-11-09):** the session proxy accepts REST JSON calls but refuses binary bodies to uploads.github.com (415).
  Assumption: keep `beta-1.1.0.8` as Latest instead of publishing an asset-less release (which would 404 the README
  link); the README states the newest beta version/date and that it arrives as a chat file. Script + dry run kept for
  when uploads work.
- **T453 batch 6 (2026-11-09) assumptions:**
  - DR-25: the Claude tab shows only with a repo + a stored key GitHub hasn't rejected + ≥ 1 synced review.
  - DR-04: "Recently deleted" lives under Settings › My backup and in Today's avatar menu (the Diary tab is hidden).
    Restoring a weight on a day that has a newer live weight sets the newer one aside (it shows in the list) — one live
    weight per day, nothing lost.
  - A-05: the weigh-ins sheet's 6-second Undo keeps a newer same-day weight if one was logged meanwhile; the explicit
    Restore in Recently deleted replaces it (above). Both recoverable.
  - L6: Robolectric has only the Android 16 jar offline; the subtitle test runs there. Android 12 itself is a manual
    check (owner is on Android 15).
  - DR-01: the exporter also writes the 1.4 day-file fields the contract already listed (items qty/unit/ml,
    fluidsMl, drinks[]); `waterMl` = plain water only.
  - DR-06: the walk reminder spreads the step goal evenly over the waking day (quiet end → quiet start).
  - DR-B09: micro-workouts get their own `micro` channel, created with the importance of `movement`.
  - DR-33 (fasting hero split + editable times) and DR-05 (fast history + streak) land with T445 (fast-log wiring);
    DR-02 (intensity) with T431/T447a.
- **T453 Hebrew number runs (bug since 1.0):** `ltr()` kept each inner number's RLM, so "eaten / target" fractions
  (ring, protein, water card) drew target-first in Hebrew. Now one LRI…PDI isolate with inner marks removed, RTL only
  (English text is unchanged). Guard: `T453 a fraction keeps eaten before target in Hebrew`.
- **Flakes seen once under memory pressure (2026-11-09):** F05_B2 (clipboard) — root cause: the test didn't wait
  for `decline()`'s async write; fixed. F01_I3 (day setup draft after process death) — failed once while the
  machine was swapping, passes alone and in two full runs; the code path (touched guard) looks correct. Watched in
  every full gate until T419; if it recurs it is investigated, never retried.
- **T446a TTLs not given by G17:** craving 30 min; held weekly summary / weekly target / daily check 120 min.
  Catch-up = at most one per kind, the latest due wins; a kind that fired since is never caught up again.
- **T443/T444 assumptions:** Welcome is never saved as a step; a saved onboarding step beats "done" (restore marks
  done before Reminders/Photo); a lost folder permission restarts at Welcome. The selected day is tied to the logical
  day it was chosen on (lapses at 04:00) and reset after ≥ 30 min in the background (G18).
- **F02RestoreRearmTest** timed out twice under parallel-build load (passes alone) — on the flake watch list with
  F01_I3; root cause looked at in T448 if it recurs in a quiet full gate.
- **T445/DR-05/DR-33 assumptions:** editing a fast's end = "ended at" (a past time between start and now; a future end
  would need a column); a picked clock time = the latest such time ≤ now; the fasting streak counts completed fasts in a
  row (broken EARLY never counts against it, D-57); fast history opens from the fasting hero (reachable while fasting —
  also from Progress later if the owner asks); DR-33 Live Update segments (bonus) not built.
- **T433–T438 assumptions (data safety):** "real upgrade" (B6) also requires an in-place package update
  (lastUpdateTime > firstInstallTime) — narrows B6, worst case one extra choice, never a lost backup. Before this app's
  per-app file exists, the G3 "F" is a legacy `kalil-latest.json` with our appId or none. Keep separate =
  `kalil-<appId>-<installId8>-latest.json`, answer saved per folder. Push cursor = the DB's newest write stamp
  (device-local); `last_push` in DataStore is display only. Keys prompt only when a repo is set and its key doesn't
  decrypt. Writing pull steps (outbox import + cleanup) need an adopted repo. The GitHub export runs under DataMutex
  (one Room read transaction hung on its flows); the folder snapshot is one transaction. The outbox importer doesn't
  take DataMutex (rows a Replace wipes come back on the next pull — outbox kept 14 days). DR-08's "other backups in
  this folder" list is on the onboarding restore screen only. After every restore the WriteClock re-reads its
  high-water mark (B1 test: `B1 after a restore the write clock stamps newer than every restored row`).
- **T446b–T447c + DR-02 assumptions (alarms and notifications):**
  - Life-mode rule (one rule, in `NotificationGate`): G16 is binding for Sick/Break (drop MEAL, MOVEMENT, CRAVING,
    WEEKLY_TARGET; water, weigh-in, fasting, Claude, weekly summary and daily checks post as in Normal). G16 is silent on
    Travel and no D-xx decides reminders, so the owner-approved FR-D09 rule stays for Travel: only MEAL is dropped.
    `LifeModeEffects.allows` is no longer used for notifications. Sick/Break still *pause fasting* (FR-D09 domain state):
    no fast runs, so the fasting planner plans nothing — that is the fast, not notification gating.
  - Planners attach to the coordinator in `init` (hand-built in tests) and come from a Hilt `@IntoSet` multibinding read
    through a `Provider` (no graph cycle). A planner whose inputs fail keeps its alarms (never cancelled by an error).
  - A channel that is off returns no input: its alarm, any "Later" and its reliability record go (off ≠ "didn't arrive").
  - A "Later" that would land on the next logical day (e.g. moved past quiet hours to 07:00) is never armed and is dropped
    at once (SM-T-03, G18) — the old "Later at 22:15 → 07:00" now lapses.
  - Held notices (weekly target, weekly summary, daily checks) are stored rendered (title, text, tap Intent URI) in the
    ledger and re-posted as they were; Claude needs no hold record — its own planner re-arms from the messages table.
    The gate's Claude hourly counter isn't used: MessageDeliveryPolicy keeps owning the limit (one counter).
  - Reliability: rolling 7 days in the ledger for every counted channel (not Claude, not the ongoing fast); an alert at
    most once a week, any day (not only Sunday), recorded only after it was posted.
  - Data changes re-arm through one debounced (1 s) invalidation observer after commit (B5); an explicit recompute still
    follows each settings/quiet-hours edit and restore.
  - B7: the notification Undo is on the "+250 saved" answer (water only — the drink/food link is T414b); it keeps the 8 s
    timeout of R-08.
  - DR-02: DataStore key `notification_intensity` (default INTENSE = unscaled), in PortableSettings (v2 optional field,
    contract updated) and exported to Claude; the old `profile.notificationIntensity` column is no longer read (no schema
    change). No onboarding step: the Reminders step is the permissions hand-off (one job per screen, P1); Intense keeps
    today's behaviour, so the choice lives in Settings › Reminders only.
  - DR-07: the exact-alarm notice is a hand-off card in Settings › Reminders (and the Today "reminders limited" banner)
    shown only on API 31–32 when denied; API 33+ holds USE_EXACT_ALARM. Tests pin API 31 via `exactAlarmSdk`.
  - ReminderReceivers.kt / ClaudeReceivers.kt were renamed to their single class (ktlint filename rule) after the alarm
    receivers moved to `AlarmTriggers.kt`.

## 2026-11-10 — T448 F28 robustness suite (builder)

- [T448b] F28 E5 says "04:00 rollover while a past day is shown → **the same date stays shown**", but G18 / T444
  (binding, built) say the selected day **resets to today when the logical day changes**, and FR-L18 only requires
  that "today" actions never use a past day. → Followed G18/T444 (the approved decision): at 04:00 Today shows the new
  today; a past day is never shifted by one (the SM-F-12 bug). Test: `F28_E5 SM-F-12 …` (TodaySelectedDayTest).
  If E5's wording is the intended behaviour, it needs a new decision (it would re-open G18). — status: open
- [T448b] F28 I1 Review: a review that opens on an already CONFIRMED meal (the back stack after a process death) is
  treated as done and returns to Today (BUG-021). Review is only opened for meals that still need review, so no
  owner path loses an edit. — status: open (assumption)
- [T448c] F28 E2 "the fast keeps its instants": read as the approved T430/SM-T-08 rule — the same row and start
  instant, one fast, and an ended fast never comes back; while it runs, its planned end follows the plan in the zone
  he is in now (Jerusalem → 14:00 Jerusalem). Pinned by `F28_E2 …` (F28TimeRobustnessTest, FastLogTest). If "instants"
  was meant to freeze the planned end too, that changes T430's design. — status: open
- [T448c] F28 I6 says the notification "בטל" removes "the drink **and its linked food**". The drink↔food link is
  T414b (Phase 21, not built yet), so the test covers the drink only (`F28_I6 B7 …`, F06RemindersFlowTest: the row id
  travels in the PendingIntent, idempotent, nothing in memory). T414b must extend that test to the linked food.
  — status: open
- [T448c] F28 E3 "re-stamp into a DST gap": the owner's own re-stamp (pick day + time) is T401 (Phase 21). Today the
  re-stamp paths are the Claude block's "time" (ClaudeMealTime) and wall-time alarms (AlarmPlan.resolve); both are
  covered (`F28_E3 …`, F28TimeRulesTest, FastLogTest). T401 adds its own gap test. — status: open
- [T448c] F28 E4 "23:50 + 15 min → 00:05": no 15-minute rule exists (meal grace is 45 min, "Later" 30 min). Covered
  both readings: a 15-minute Later from a 23:50 reminder lands on 00:05 of the same logical day and posts; a window
  ending 23:20 reminds at 00:05 tonight (`F28_E4 …`, F28TimeRulesTest; SM-T-15 tests). — status: open
- [T448c] BUG-023: hand-built repositories (no Hilt singleton) default to `WriteClock.forDatabase`, which reads the
  high-water mark at every stamp (a SQL MAX over the tables with `updatedAt`). Only rarely-written rows use it (life
  mode expiry, step cache in tests); the app's own writes all go through the singleton. — status: open (assumption)
- **T449 fixes (re-review #1) assumptions:** a cancelled coroutine keeps the pending restore (SM-D-11), but a Replace
  resumes only over unchanged data (WriteClock high-water mark); otherwise it is held behind a banner ("Keep my
  current data" drops it). A failure shown to the owner (incl. the 30 s lock timeout) drops the job — narrows B20 to
  cold-start resumes. After restoring a file that is not this app's own, the first backup keeps a kalil-previous copy
  (or asks per G3) instead of adopting. kalil-previous names carry the appId; legacy names are pruned among
  themselves. Notification +250/+500 = one save per firing.
- **T449 fixes 2 assumptions:** catch-up grace 30 s (an alarm due < 30 s ago waits for its own broadcast); a held notice
  stuck "being delivered" > 60 s is due again; alarm broadcasts carry their due time (older alarms fall back to the
  ledger's armed time until re-armed once); restore check + safety copy + Replace = one Room transaction; startup
  writers wait for the pending-restore resume; the 1.3 fast cut-off follows restores (1.4 backup lowers it).
- **T411/T414core assumptions:** a recipe = perServing with servingGrams = totalGrams = cooked weight (values for the
  pot); food density > 900 kcal/100 g is out of range; drink default ml: water/sparkling/tea/coffee_milk/milk/juice/
  other 250, coffee 200, soda/diet_soda/beer 330; every drink counts 100 % toward fluid (G12); a missing drink code =
  water, unknown = other (0 kcal until set). FluidPace: ≥ 90 min apart, ≤ 6/day, none in the last 60 min before
  sleep, quiet hours push to their end. MealTimeLearner: ≥ 7 samples in 14 days, shift ≥ 45 min, one sample per
  logical day and slot, entries logged > 30 min after eating ignored, "no" = not asked again for 14 days.
- **T449 fixes 3 assumptions (re-review #3, R3-01…R3-07):** R3-02: the "restore committed" marker lives in the
  database, written in the Replace/Merge transaction. Kalil has no key/value table and the schema (v3) is frozen, so
  it is one extra row (id 4201, `kalil-restore:<jobId>`) in Room's own key/value table `room_master_table`; Room only
  reads/replaces its identity row 42, the row has no `updatedAt` (never moves the high-water mark) and is never
  exported; it is cleared when the job finishes. The job file's `expected` key (R2-03, never released) is dropped.
  R3-05: restores never move the 1.3 fast cut-off any more (replaces the R2-05 assumption above); inside the restore
  transaction a 1.3 backup's hand ends are re-encoded and every restored fast row stamped before the cut-off is
  re-stamped after it (rows a Merge kept from this phone are untouched). R3-03: a missed alarm is counted only once it
  is ≥ 30 s past due; an in-grace one whose broadcast never arrives is not counted (rare: same-kind alarms due at one
  instant). R3-04: a revived held notice retries at its own time; past its TTL from quietEnd it is dropped unposted.
  R3-07: once the restore holds the data lock it runs to the end (NonCancellable); a kill between a held notice's
  notify() and posted() re-posts it once under the same id (at-least-once). R3-06: an Undo "showing" is one emit
  (a token per emit), not data-class equality. — status: open (assumption)
- **T412/T413/T415 assumptions:** label order = energy, protein, carbs, fat (Israeli label); My foods filters add
  "All" (default); My foods opens from the add sheet and Settings; a barcode food must have a weight; the barcode miss
  form is replaced by "Create from the label" (offline keeps the inline form); a recipe starts at a quarter share, pot
  ≤ 10 kg; a meal with the same name updates the existing one; named portions log as grams (no qty/unit on NewItem yet).
- **Owner request (2026-11-09, during Phase 21):** every log path keeps qty + unit next to grams (NewItem gains
  qty/unit; My foods portions, recipes, barcode portions, re-log/quick-log, ×½/×2 scale both); rows show
  "2 פרוסות · 60 ג׳". Claude imports (T420b) reuse the same path. My foods also opens from Today's menu (P8). Folded
  into T407.
- **T407 done (qty/unit):** `NewItem.qty/unit` → `food_item.qty/unit` on every log path (`logMyFood` portions = qty +
  portion name, servings = "serving"; barcode serving chip = "1 serving"; recipe shares and grams stay by weight; a
  saved meal's parts by weight). A portion log remembers lastQty + lastGrams and re-logs in the unit of the last item
  (`LibraryRepository.usual` / `quickLog`). Display "2 slices · 60 g": codes slice/piece/serving/cup/tbsp (+ Hebrew
  names) get plurals, any other portion name shows as typed ("2 קערה"). No schema change; T420b reuses `NewItem.qty/unit`.
- **T409 QA F23/F24 (2026-11-09) — builder notes, no owner question:**
  - BUG-024 (S2) fixed: the edit sheet's "+ Add item" uses manual entry's rules (`itemProblem`: name, kcal 0–2,500,
    grams optional ≤ 2,000, macros optional ≥ 0); the amount is in grams like manual entry. Save on a meal with no
    items is refused with the field marked (never an empty "confirmed" meal). Catalog gained F23 G4 and F23 B3 (new IDs,
    nothing renumbered).
  - F24 M1 ("the photo stays until no live entry uses it"): no code deletes a photo when a meal is deleted; photos go
    only by the retention setting after their folder copy is confirmed (SM-D-03, stricter). Tested as "a delete never
    removes the photo a copy uses"; no reference counting added (YAGNI).
  - F24 G3 "not teaching meal times": `:core` MealTimeLearner ignores planned entries (B8, tested); the learner is wired
    in T418, whose test must re-check it with a planned copy.
  - BUG-026 (S4, open): Hebrew 200 % cuts the "פחמימות" label in item cards (pre-existing since manual entry 1.0);
    backlog, listed for the 1.4.0 changelog.
- **T414a–e assumptions:** the "שתייה" card is the existing water tile + its sheet (anchors never move); the tile's
  action re-logs the last drink; the same drink type within 3 min asks "log again?" (today only); every drink counts
  100 %; fluid goal in 250 ml steps, 1,000–5,000 ml; past-day drinks at noon. Known follow-ups folded into T420b: a
  food-side amount edit/copy of a linked drink keeps the drink in step; drink values (overrides) editor is backlog.
- **T416 History (2026-11-09) — builder notes, no owner question:**
  - Navigation (P8, two ways): Today's ‹ date › row gets a calendar icon next to the date (in its FlowRow, so at 200 %
    it moves under the date) → "Go to a day" month sheet; and the **Diary tab is un-hidden** as the day list. Bottom bar =
    Today · Diary · Progress (+ Claude once connected) = at most 4 tabs. The Diary screen also has the calendar icon.
  - Tap budget "open a day 3 weeks ago" is not in the 004 table → ≤ 3: calendar (1) · previous month when it is in
    the last month (2) · the day (3). Tested (`T416 L9 P10 …`).
  - The ‹ arrow's one-week wall (L9 "history only 7 days") is gone: ‹ and the calendar reach `MAX_DAYS_BACK` = 3653
    days (ten years, only to keep month paging finite); a picked day stays an absolute date (G18 rules unchanged).
  - Dots: filled = complete day by `DayTarget.isComplete` (DR-09, marked or ≥ 2 counted meals and ≥ 60 % of that
    day's target); hollow = any live entry (a pending photo counts as "some logging", not toward kcal); none = nothing.
    Each day's target = `CurrentTarget` for that day with the latest weight (as Today shows a past day).
  - One Room query (`FoodEntryDao.observeDayTotals`, entries ⟕ live items grouped by day ∪ marked day_status) feeds
    both the list and the calendar; no schema change. The list shows days with logging only, newest first.
  - Weeks follow the locale (`WeekFields`); a language-only Hebrew locale (the app's "iw") is treated as Israel →
    Sunday. Future days are shown greyed and do not open.
  - Switching the day from History while Today is in selection mode ends selection (G22), like ‹ ›.
- **T420b assumptions:** the fingerprint leaves out `ref` (G9; 1.3 blocks have no ref so old fingerprints are
  unchanged); Keep mine writes nothing; "Add as new" keeps the ref (the newest live meal with it is the next match);
  "לקשר?" uses G13's ±30 min window, on by default; a water-only Claude block becomes one drinks-diary row (no food
  row, so its re-share isn't recognised — backlog); rows show Claude's count with the unit plural ("4 יחידות ·
  720 ג׳") next to the item name; a replace reverses earlier library learns by name.
- **T418 assumptions:** a notification shows at most 3 actions — meal reminder: "כמו אתמול" (else the favorite), Snap
  if Claude is installed, Later; "mute today" on the Later answer when there's no room. "כמו אתמול" places the copy by
  the shared CopyPlan rule. No water nudge within 30 min after a drink (his own Later skips this). Pace on by default
  (wake = quiet end, sleep = quiet start + 30 min, usual cup = first of his two most-used). "Log favorite" = his most
  logged favorite at that meal in 14 days. Mute today mutes the whole type until 04:00. Meal-move "no" answers are
  device-only (not in backups). Undo of "Log favorite" doesn't roll back the use count (backlog).
- **T455 cut-off (B3):** at the start of T417 there is no `ops/feedback.md` and no report about the owner's 3 real
  meals, and main has nothing new → nothing to fold into 1.4.0; later feedback goes to 1.4.1.
- **T417 QA (F25–F27, F05):** no spec ↔ G-/B-amendment conflict found (F25 filters = G23, F26 G2's 80 kcal = G12,
  F27 = G14/G16). Catalog: F05 got G5, G6, B6, B7, M2, E2–E4, I2, R2, U3 for 1.4's correction re-share, duplicate
  and drink block (new IDs, none renumbered). Review notes kept as-is (not bugs, for the architect): (1) moving a
  hand-logged caloric drink to another time keeps its linked food's meal slot (he may have moved that food on
  purpose; the slot is only picked at creation, G13); (2) "לקשר?" is not offered on a correction (the meal keeps the
  drinks it has) even when he picks "add as new"; (3) a water-only Claude block still isn't recognised on re-share
  (already in backlog, T420b). Step 5b's fresh reviewer subagent could not be spawned (no subagent tool in this
  session); the review was done by the builder against the spec, G9–G14/G23 and the constitution — T419's
  independent re-audit covers the fresh-eyes part.

## 2026-11-09 — T419 fixes A (data, repository, notifications), builder assumptions

No owner question; each is the smallest reading of the review fix, noted for the architect.

- **CR-01 "the drink's own item":** a drinks-diary drink (water row, `foodItemId` null) stands for the oldest item
  with a volume (`ml`) in its food (`FoodDrinkStep.ownItem`). Same type + new ml → that item × ratio (his corrected
  kcal stay his); new type → that item recomputed from the catalog (id and createdAt kept); time only → item untouched.
  A drink that becomes 0 kcal (latte → black coffee) or is deleted takes only that item when the food has others; a
  food with nothing else still goes whole. The drink-side ml follow (`sync`) uses the same own item (it used "the only
  item"), so an amount edited on the food side still reaches the drink when he added sugar.
- **CR-05:** Replace strips `linkWaterId` (the review's second option) — a correction keeps the drinks it has, as the
  review screen already does.
- **CR-06:** learn first, then forget every old name: a name that stays nets 0 uses and keeps its row (favorite,
  archive, last amount, aliases); a dropped name is still forgotten. Undo reverts in reverse order.
- **CR-08:** only an entry the app filed as SNACK *and* off-schedule (logged outside every window) is attributed to the
  nearest window, and only within 180 min of its edge (`MealTimeLearner.MAX_ATTRIBUTE_MIN`); a snack he picked, or a
  03:00 bite, teaches nothing. A meal he filed under its own slot off-window already counted.
- **CR-09:** a "drinks-diary food" = a food linked by a water row with no `foodItemId`; it stops counting as a logged
  meal only while it holds just its one item (a sandwich he added makes it a meal). Today's own log ring
  (`TodayViewModel`, not in this round's files) still counts it — for the UI round.
- **CR-11:** a back-filled meal or drink now also stores that day's UTC offset (not today's), so it reads 12:00 on its
  day. Back-fills written before keep their stamps.
- **CR-15:** new day-bounded reads only (`FoodEntryDao.liveOnDays`, `liveLoggedSince`, `FoodItemDao.libraryItemsSince`,
  `WaterEntryDao.liveOnDay`); no schema change.
- **CR-17:** a value whose text is exactly the rounded display of the exact value keeps the exact value (amount and
  each of kcal/P/C/F, also when he retypes another value of the same item).
- **CR-18:** meal "Later"s are kept per slot in the device-only ledger (`MEAL#LUNCH`); the earliest one arms the meal
  alarm and is used up when it fires; a ledger from before (plain `MEAL`) still counts. Other channels unchanged.
- **CR-19:** in a meal with food, a Claude item that is plain water (code `water`, 0 kcal, with ml) becomes a drinks-diary
  row of its own (no food item, not learned); the log's Undo removes it. A block of water alone keeps the DR-22 path.
  On a **Replace**, plain-water items are dropped (the meal keeps the drink it already has) — a correction that changes
  only the water amount is not reflected (backlog if it matters).
- **D4-01:** `kcal > fastBreakKcal` (G15 + contract); "0 = strict" now means any kcal > 0 breaks it, so a 0 kcal entry
  never does. The two FastLogTest threshold tests that asserted the old `>=` were rewritten to the decision (20 keeps
  the fast, 21 breaks it; strict: 0 keeps, 1 breaks). Copy: "Up to X kcal" / "עד X קק״ל", the note "up to this
  amount" / "עד הכמות הזו", strict "Anything with calories ends it" / "כל דבר עם קלוריות מסיים אותו".
- **D4-02:** defaults for an unknown enum value: FoodSource TEXT, MealSlot OTHER, AiStatus NONE, ItemOrigin MANUAL,
  MeasureSource MANUAL, WorkoutType OTHER, CheckInReason OTHER, FastingMode OFF, FastStatus COMPLETED, FastKind PLANNED,
  FoodOrigin LEARNED, MessagePriority NORMAL, MessageState READ (never re-notifies), NotificationIntensity INTENSE; any
  other enum → its first value. Every `drink` field goes through `DrinkCatalog.code` (unknown → `other`). Applied
  after the checksum check, before decoding.
- **D4-08:** an item's `drink` = the drinks-diary row it owns, or for a drinks-diary food its own item's row; null
  (absent) for food.
- **D4-09:** the ongoing fast notification's drink action is his first usual cup (same rule as the drinks reminder;
  default cups when there is no history → "+250 ml" water as before).
- **D4-04 / D4-10 / FT-10 actions (max 3):** drinks reminder = his two cups + Later (no room: Mute stays on Later's
  answer); meal = T418's rule; weigh-in = Log weight · Later · Mute today; workout and evening nudge = Done · Later ·
  Mute today (Later = the workout's Later); walk = Later · Mute today; micro-workout = Done · Later · Skip (no room);
  fasting heads-ups = End fast (only while a fast runs) · Later (30 min) · Mute today (all three heads-ups, until the
  day ends). **Tapping the reminder itself opens its settings** (FT-10): drinks/meal/weigh-in → Settings › Reminders,
  movement → Settings › Workouts, fasting heads-ups → Settings › My day. So a meal reminder's body no longer opens
  Today; logging stays one tap away on its actions. Answers ("Saved · Undo", "back at …") still open the app.
- **FT-14:** only the channel name and the reminder type label change ("Drinks" / "שתייה"); the channel id stays
  `water`, so his system settings for it stay.
- **T419 FT-10 refinement (main session):** a meal or drinks reminder tap opens Today (logging is what the tap is
  for); weigh-in, movement and fasting taps open their settings. Mute today stays reachable on each reminder or its
  Later answer.
- **T419 fixes B (UI, copy, docs) — narrowed, no owner question:**
  - **DR-31 (D4-05) narrowed → 1.4.1:** the drinks tile has its today + 7-day sheet in 1.4.0; the weight, steps,
    workouts and micro tiles keep opening their full screens (weight chart, Progress › Workouts, steps settings) and get
    their own detail sheets in 1.4.1. Reason: nothing is unreachable today; four new sheets would be new UI with no
    review round left before the release.
  - **Editable drink values (FR-L10 / G12, D4-12) → 1.4.1:** `drinkOverrides` is stored, backed up and applied; only
    its editor waits.
  - **CR-07 days ahead:** Today ‹ › and History open up to today + 7 (G19's planned limit). A day ahead shows its
    planned meals (open, ⋮, swipe, delete) and a "Back to today" card; logging something new from there goes back to
    today first (a planned meal is made by Copy/Move, G19).
  - **CR-12:** Move/Copy offer the 3 days before the shown day (a meal logged on the wrong day), then up to today + 7.
  - **FT-08 wording:** "זה אותו קפה?" uses the drink's own name when it reads right in the masculine singular (coffee,
    coffee with milk, tea, milk, juice, soda, diet soda); water, sparkling water, beer and "other" say "משקה" so the
    Hebrew stays grammatical ("זה אותו משקה?").
  - **D4-07:** `badge_ai` in Hebrew = "זיהוי אוטומטי" (old meals recognised by Gemini before D-52).
  - **FT-05:** dismissing the edit sheet saves a changed draft with "הארוחה עודכנה · בטל"; a draft that can't be saved
    as typed (or a conflict) brings the sheet back with the problem marked — nothing is dropped silently.

## 2026-11-09 — T419 fixes round 2 (FT2-01…16, CR2-01…10), builder assumptions

No owner question; each is the smallest reading of the round-2 fix, noted for the architect.

- **FT2-03 overrides the FT-10 refinement above:** a weigh-in reminder tap opens the weight dialog
  (`ACTION_LOG_WEIGHT`); a fasting heads-up tap opens Today (as in 1.3); meal and drinks taps stay on Today. Tuning
  moved to every "Later" answer ("בסדר, אזכיר ב-…") as a second action "התאם תזכורות" / "Adjust reminders" — reminders
  → Settings › Reminders, fasting heads-ups → Settings › My day (the fasting Later now answers in place too, 15 s, like
  the reminders' one). Movement taps still open Settings › Workouts (not in FT2-03).
- **FT2-01 / CR2-03:** every dismiss (Back, swipe, scrim) closes the sheet; it never bounces back. An empty meal with a
  blank new-item form closes and writes nothing (no snackbar). A draft that can't be saved — or a meal changed
  meanwhile — closes with "השינויים לא נשמרו · החזר" / "Changes not saved · Restore" (the Undo snackbar's timing); the
  meal stays as it was. Restore reopens the same sheet session, so the draft (and its marked problem, or the conflict
  banner) is back. The draft lives in that sheet's view model / SavedStateHandle until the next opening of a meal.
- **FT2-16:** a dismiss while a save runs waits for it; a save that then fails takes the "not saved · Restore" path.
- **FT2-02 copy (the doc had none):** ahead card ends "כל מה שתוסיף מכאן יירשם להיום." / "Anything you add from here
  goes to today."
- **FT2-09:** header label "מחר · מתוכנן" for tomorrow, "מתוכנן" further ahead; the hero caption on a day ahead is
  "נשארו לפי התכנון" / "left as planned" (TalkBack: "…, לפי התכנון"); the day-complete switch is hidden ahead.
- **FT2-14:** days ahead in the calendar are muted and slanted (italic), TalkBack adds "מתוכנן"; the legend says
  "מתוכנן" in the same style (a visible word in each cell doesn't fit at 200 %).
- **FT2-15:** the moved snackbar's date uses the locale's best "d MMM" pattern ("Nov 8" / "8 בנוב׳"); the Move/Copy
  dialog keeps its "Yesterday · 6.11" labels (not in the finding).
- **FT2-10:** the English twins changed too ("Drinks reminders only", "weigh-in and drinks reminders").
- **FT2-11:** when the "הארוחה שמתעדכנת: …" line is shown, the kcal diff no longer repeats the day.
- **CR2-01 rule (documented in `FoodDrinkStep.isMealWater` / `ownFoodId`):** a water row with `foodItemId == null`
  linked to a food is that meal's plain water when its code is `water`, and a drinks-diary drink's link to its own
  food otherwise. Made airtight by pinning plain water at 0 kcal in `DrinkCatalog` (an override can't make it
  caloric), so the drinks diary never gives plain water a food. "Drink-only food" (Today, reminders, CR2-02) = one item
  and it is the volume item (`FoodDrinkStep.drinkOnly`). A meal's glass edited in the drinks diary stays with its meal
  while it stays water; turned into another drink it leaves the meal (and gets its own food if caloric). Deleting it
  there takes only the glass. A glass he logged by hand and linked ("זה אותו מים?") joins the meal; Undo of the log
  gives it back unlinked. Plain-water rows written before this fix (no `foodEntryId`) stay as they are (no migration).
- **CR2-10:** a correction that names water sets the meal's water to its glasses (old rows tombstoned, one Undo puts
  them back); the same amounts, or no water in the correction, keep the meal's water. A correction of water only keeps
  the meal's food and changes just the glass.
- **CR2-05:** a drink whose own item he removed from its food is unlinked on delete (the food is his meal now); on edit
  it gets a food of its own when caloric; the other food is never touched.
- **CR2-06:** restoring a drink whose food was deleted after it brings the food back first, then the drink's own
  item; a meal's glass comes back on its own (the meal stays deleted).
- **CR2-04:** while fasting (fasting or kitchen closed) the ongoing notification offers the first of his usual cups
  whose kcal ≤ `fastBreakKcal` (his drink values), else a 250 ml glass of water; each post carries its own action id.
- **CR2-08:** a heads-up that comes from his "Later" is skipped when the window has closed (or the cut-off passed) by
  then; on-time heads-ups are unchanged.
- **CR2-09:** a back-fill is recognised as exactly 12:00 local by its own stored offset on its logical day.
- **Failing tests from the 0033251 gate:** `LoggingFlowTest` used `performScrollTo` on Save, which FT-05 pinned outside
  the scroll container (test fixed: `assertIsDisplayed` + click). `TodayViewModelTest` timed out on "tomorrow": two
  quick `nextDay()` calls each suspend on `clock.today()` (a Room read) and, resuming on different threads, both read
  the same shown day before either wrote it, landing on +1 instead of +2 — `SelectedDay` steps are now one atomic
  read-and-write (`MutableStateFlow.update`).
- **F23_M1 (gate flake, seen again in this round's first full run):** the test tapped "Delete" in the same instant it
  tapped the row's ⋮ — the menu is a popup window that, under a loaded full run, is composed a frame later (and the rows
  below a swiped one may still be settling). The test now waits for the ⋮ to stand still and for the menu to exist
  before tapping, as CR-12's test does. No retry, no weaker assertion; not an app bug (a finger waits for the menu).

## 2026-11-09 — T419 fixes round 3 (CR3-01…08, FT3-01…12), builder assumptions

- **CR3-01:** both suggested fixes, combined. The ongoing fast's cup carries `fromFast`; a logged tap re-posts the
  ongoing notification (a fresh per-post action id), so a later glass and a glass after Undo log. Double taps: the same
  post twice is one row (per-post id, also covers a redelivered broadcast); a tap that reaches the re-posted
  notification within 2 s is dropped when a live row of the same drink and ml was logged in that window
  (`FAST_CUP_DOUBLE_TAP_MS`). The window applies only to the fast's cup — the water reminder keeps its per-firing id.
- **CR3-05:** a snoozed "closes soon" / "cut-off soon" is shown only when the close is 1–30 min away (the heads-up lead
  time, `HEADS_UP_MIN`); "opens" keeps the CR2-08 rule (window still open).
- **CR3-06 (accepted, no fix):** a process death between a dismiss that couldn't save and Keep editing loses the
  unsaved draft only; the meal in the database is exactly as it was before the sheet opened. Keeping the draft across
  process death would need the snackbar's state persisted for a rare edge — not worth it before 1.4.0.
- **CR3-07:** Undo of a Claude log leaves the meal's tracked plain water (CR2-01 `foodEntryId`) to `setDeleted`, which
  stamps it with the meal's own tombstone; rows not tracked on the meal still go alone (as before).
- **CR3-08:** only the orphan case changed — a drinks-diary drink with no volume item left in its food shows 0 kcal; a
  drink whose own item is there still shows its food's kcal (unchanged).
- **CR3-03 = FT3-07:** an empty meal with a changed meal / time / note goes the save path; a meal can't be saved with
  no items (T409), so it closes with "Not saved — an item needs a fix · Keep editing" and the draft waits there.
- **CR3-02:** the "not saved" snackbar keeps the sheet session it came from; Keep editing restores that session.
  Route-level (TodayRoute + hiltViewModel), no unit test.
- **FT3-01:** the reason travels as `NotSaved` (NEEDS_FIX / MEAL_CHANGED, the latter when the save hit a conflict or a
  deleted meal). The action string id stays `action_restore_draft` (now "Keep editing" / "המשך לעריכה").
- **FT3-02:** on a day ahead the chip copies **today's** meal (not the previous planned day) so "כמו היום" is true on
  every day ahead. Card copy (the doc gave none): "…‏״כמו היום״ מעתיק לכאן את הארוחה של היום; כל דבר אחר שתוסיף
  יירשם להיום." / "…“Same as today” copies today's meal here; anything else you add goes to today."
- **FT3-03:** on an earlier day the tile's quick cup and "+ last" log onto that day (noon of that day, as the drinks
  sheet does) with the usual Undo; a day ahead's tile still goes to today (its card says so).
- **FT3-04:** the ring's TalkBack text on an earlier day says "…that day" / "…ביום הזה" too (`today_ring_cd_past`).
- **FT3-09:** English twin "over target as planned".
- **FT3-10:** only the Hebrew button changed ("להזיז ל-%1$s"); English "Move to %1$s" already matched.
- **FT3-12:** `TodaySamples.tomorrow` — today's breakfast planned there, nothing drunk, "Same as today" under lunch.


## 2026-11-11 — v1.4.1 T459/T460 Snap in Claude, builder

- [T460 QA] Unverified on a real phone (no device here): (a) a ~5.6k-character paste + photo in a new chat of the
  Claude Android app gives a `kalil` block; (b) a Claude Project can be created / its instructions edited in the
  Android app (or only on claude.ai on a computer); (c) a photo chat started from the Project gives a block without
  pasting. Steps: `ops/manual-tests.md` › "QA pass 1.4.1 (F29)". → Assumed: the copy says "קל יותר במחשב" / "Easier
  on a computer" until the owner confirms. — status: open
- [T460b] The paste hint shows for 1.5 s (`SNAP_HINT_MS`) before Claude opens, as a Short snackbar (so it is gone when
  he comes back and never covers Today's + button). "Before Claude opens" needs some delay; 1.5 s keeps Snap quick.
  — status: open
- [T460b #13] Snap with a not-yet-imported Claude meal on the clipboard asks "העתקת ארוחה מ-Claude — להוסיף אותה?"
  (the banner's text) with "הוסף" and the new "לא עכשיו — פתח את Claude" (copies and opens). Dismissing the dialog
  does nothing. — status: open
- [T460a] Any text with `KALIL-INSTRUCTIONS` is NoBlock, as specified — so sharing a *whole chat* that still holds the
  pasted instructions is NoBlock too (F29 E2); sharing Claude's answer itself works. The NoBlock screen covers it.
  — status: open
  - 2026-11-11 (V1-02, V2-03): narrowed — only the header line `KALIL-INSTRUCTIONS v<sha8>` on a line of its own is
    NoBlock; the word in prose (Claude echoing it) parses. A whole shared chat is still NoBlock (the header line is
    in it). Contract, tasks T460a and F29 E2 amended the same day.
- [T462] 2026-11-11 (V1-06, V2-03): the restore list labels each row's kind and pre-selects the newest regular backup
  (a newer safety copy or earlier copy is listed, never pre-selected) — amends T462's "newest first and
  pre-selected". — status: answered (review-1 V1-06)
- [T460c] Copy the spec didn't give: the setup screen's intro "אחר כך ״צלם ב-Claude״ רק פותח את Claude — בלי להדביק כל
  פעם.", the set-up state "מוגדר: ״צלם ב-Claude״ רק פותח את Claude, בלי להעתיק.", the way back "חזור להעתיק את
  ההוראות בכל צילום", "ההוראות הועתקו." (said in words, not a toast), and the new guide step 1. Hebrew step 1 writes the
  Project name as „Kalil“ (CopyLint allows the brand only quoted). Settings, onboarding and the first-time guide show
  "הגדרה חד-פעמית (מומלץ)" as a link under the steps. — status: open
- [T460a] The generated asset is wired per variant with AGP's `addGeneratedSourceDirectory`, so it lands in
  `app/build/generated/assets/generate<Variant>ClaudeInstructions/kalil-instructions.txt` (AGP picks the folder) rather than
  `build/generated/assets/claude/`; the asset name is `kalil-instructions.txt`. — status: open
## 2026-11-11 — v1.4.1 Phase 23 T462 / T464 (builder)

- [T464] Decision: `food_item.unit` may hold a **named-portion name** of the linked food's `servingsJson` (it already
  did since T407: `MyFoods.counted()` writes the portion name). Documentation fix only — data-model.md schema v3 row
  `food_item.unit` and backup-format.md › records; no field, type or `formatVersion` change; golden fixtures untouched.
  Display rule (`:core` `PortionLabel.shown`): a unit code shows as itself; a name shows while it is one of its food's
  portions; otherwise (no `libraryFoodId`, food deleted, portion renamed/removed) "serving", grams kept. Applied on
  Today's rows and in the edit sheet; a rescale in the sheet then saves `serving` (what he sees). — status: answered
  (task text, Goldfish #9)
- [T464] An edit-sheet correction does not change the food's remembered usual amount (`lastQty` / `lastGrams`, G23:
  "updated in the log transaction"); "+" re-logs the amount of the last *log*. → Assumed: keep it (an Undo of the
  edit would otherwise also have to undo the library row). — status: open
- [T464] After a rename, "+" re-logs the remembered grams by weight (the old portion no longer exists); it never
  guesses a count of the new portion. — status: assumed
- [T462] The restore list shows app, date and record count (version left out, the confirm dialog follows); the same
  export twice (same checksum and exportedAt, e.g. today's daily = latest) is listed once; damaged files are left out;
  a folder with only newer-format files says "update Kalil" instead of an empty list. A folder file restores with that
  folder (photos, D-56 adoption only for this app's own F); a phone safety copy restores as before (no folder).
  The task named "backup-format.md row 148" for `unit`; that row is in data-model.md (line 148) — fixed there, and a
  sentence added to backup-format.md. — status: assumed

## 2026-11-12 — v1.4.2 (005) STEP 0, builder assumptions
- [T470] The spec said Kalil "sends nothing" to Claude, but `ClaudeApp.sharePhoto` (C-10) already sends a photo →
  Assumed: refactor it into one `ClaudeHandoff` builder that both callers use (A-8), instead of writing a second one.
  — status: assumed
- [T473] "Device-only DataStore keys" would land in Auto Backup → Assumed: `DeviceLocalStore` (noBackupFilesDir) for
  `handoffEnabled`, the "זה עבד?" answer and the loop events (A-2). Nothing about the loop leaves the phone. — status: assumed
- [T473] Settings › Diagnostics did not exist → Assumed: a Diagnostics block in Settings › מתקדם › About › אבחון, with a "Share report"
  button that works only on tap (A-1). Loop stats are never written into the crash log. — status: assumed
- [T472] The handoff adds a camera/gallery choice, so the realistic budget is ≈ 9 actions, not 8 → Assumed: target "ON ≤ 9
  and fewer than OFF in M-LOOP" (A-4). — status: assumed
- [T479] The 30-day tile needs more than 30 days of weigh-ins, so "שבועיים" was false → Assumed: "אחרי חודש של שקילות"
  (A-3). — status: assumed
- [T475] A generic id regex would flag the correct `kalil-data` repo name → Assumed: forbid only the literal `kalil-meal`
  (A-5). — status: assumed
- [T478] A rings hint can't ride on the 3-step coach tour → Assumed: a separate one-time `rings_hint_seen`, shown after
  the tour (A-6). — status: assumed
- [T470] M-HANDOFF Q1 (research §Unverified 1): does Claude's share receiver open with **both** the photo and the
  instructions text filled in? → Assumed: unknown; the handoff ships OFF (D-64) and the 1.4.1 route stays one tap away.
  Owner, pick one: (a) yes, both are there (recommended outcome to look for) · (b) only the photo · (c) only the text ·
  (d) Claude didn't open — status: open
- [T470] M-HANDOFF Q2 (§Unverified 2): with the current Claude version on the OnePlus 10T, is the ≈ 5.9 KB instructions
  text there in full? → Assumed: yes (`EXTRA_TEXT` equals the asset byte for byte, unit-tested); the phone decides.
  Pick one: (a) all of it, in the message box · (b) all of it, as a pasted-text attachment Claude reads · (c) cut off ·
  (d) missing — status: open
- [T470] M-HANDOFF Q3 (§Unverified 3): is the photo attached as an image Claude can see? → Assumed: yes (`image/jpeg`,
  a content URI with a read grant). Pick one: (a) yes, Claude describes the food · (b) attached as a file Claude can't
  read · (c) no photo arrives — status: open
- [T470] M-HANDOFF Q4 (§Unverified 4, T474): is Kalil offered as a direct-share target (first in Claude's share sheet)?
  → Assumed: no until T474 ships a sharing shortcut. Pick one: (a) yes, first · (b) no, I scroll to קליל · (c) T474
  skipped — status: open
- [T470] M-HANDOFF Q5 (A-23 item 5): which chat does the share land in? → Assumed: a new chat (that is what `EXTRA_TEXT`
  is sent for, whether or not the Project is set up, A-11). Pick one: (a) a new chat · (b) the last open chat · (c) a
  chat in the Kalil Project · (d) Claude asks where — status: open
- [T470] M-HANDOFF Q6 (A-23 item 6): does Claude still need its own Send tap? → Assumed: yes (Kalil can't send inside
  Claude; the A-4 budget counts it). Pick one: (a) yes, I tap Send in Claude · (b) no, it sends by itself — status: open
- [T471] A-13 names only the output (`handoff-<uuid>.jpg`) → Assumed: the camera writes a raw `raw-<uuid>.jpg` in the same
  folder, deleted as soon as it is re-encoded (or at once on cancel); the 24 h sweep catches one left by a process
  death. — status: assumed
- [T472] When does the hint show? → Assumed: "שלח ב-Claude, ואז שתף את התשובה לקליל" shows 1.5 s before Claude opens
  (the 1.4.1 V2-05 pause), so he can read it before Claude covers Kalil. — status: assumed
- [T472] A-9 "the hint offers the 1.4.1 route" when Claude isn't installed → Assumed: the Play Store opens and, back in
  Kalil, the preview is still there with "Claude לא מותקן…" above Send and "לא עבד? העתק הוראות" (no snackbar under a
  full-screen dialog). — status: assumed
- [T472] A-15 "asked at the next Snap" → Assumed: only while the experiment is ON (A-12 keeps OFF identical to 1.4.1);
  dismissing the question without an answer asks again at the next Snap. — status: assumed
- [T473] The shared report → Assumed: plain English data lines in every language (like the crash log), so the owner, a
  builder or Claude read the same thing; the Diagnostics screen itself is he/en. — status: assumed
- [T473] Which saves close a loop (A-10 rule 2) → Assumed: only `logNew` success; a D-59 replace, "Keep mine" and a
  water-only block (drinks diary, not a meal) don't. A Snap ignored by the SnapJobs guard isn't recorded. — status: assumed
- [T473] Diagnostics with no craving opens → Assumed: the craving line is hidden at 0 (F33 R1 "no zeros pretending to
  be data"). — status: assumed
- [T474] Build the optional direct-share target (`androidx.sharetarget` / sharing shortcuts with a `share-target`)? →
  Assumed: skipped (A-22). It adds a dependency and changes the share sheet even with the handoff OFF, and the only
  benefit (קליל first in Claude's share sheet) is ranked by the launcher/system on the OnePlus 10T — a unit test can't
  show it and the builder can't check it on the phone. Kalil stays a plain `text/plain` share target as in 1.4.1; the
  answer back is still Share + pick קליל. M-HANDOFF Q4 → (c) "T474 skipped"; revisit only if M-LOOP shows the share-sheet
  scroll is a real cost. — status: assumed

## 2026-11-12 — v1.4.2 (005) part B, builder assumptions
- [T475] English `claude_setup_skills` keeps lowercase "skills" so the T460c selector ("Already use Claude skills on a
  computer?") stays untouched → Assumed: "Already use Claude skills on a computer? Kalil’s skill does the same." Hebrew
  uses the proposed "Skills"/"Skill". — status: assumed
- [T475] qa_coverage.py reads only `- **G1** [A]` lists in the 001/002 qa-flows files, not 005's tables → Assumed: ids
  added in the F31/F32 Case cells (`**G1** …`) so test names can carry them; wiring 005 into the script is left to T481.
  — status: assumed
- [T478] Freeze explanation as a sheet or a dialog → Assumed: a small AlertDialog ("הרצף שלך", the rule, a snowflake line
  only while the freeze is unused, "הבנתי"); open state is `rememberSaveable` (F31 I1). — status: assumed
- [T478] Tapping the rings hint → Assumed: opens the same rings legend and marks it seen (as a tap on the rings does). The
  hint shows on any shown day while unseen and `coachMark == null`. — status: assumed
- [T478] The fasting chip "keeps a fasts unit" → Assumed: a new visible plural `fast_streak_short` ("3 צומות" / "3 fasts");
  TalkBack keeps `fast_streak_cd`. — status: assumed
- [T478] The tappable Today chip uses the 48 dp minimum touch target, so at 100 % it now wraps under the date in the
  header FlowRow (it fitted beside it before). Not clipped; looks intended by the FlowRow. — status: assumed
- [T479] F32 E1 asks for no 3–4 line wraps at 200 %, but three cards side by side at 200 % wrap to 4–5 lines even with
  the short A-3 texts → Assumed: the summary cards stack full width when the font scale is ≥ 1.5 (side by side below).
  — status: assumed
- [T479] "עוד" section look → Assumed: a titleMedium heading (semantics heading) + one surfaceContainer card with two
  56 dp rows (body text, auto-mirrored chevron, a divider), role Button; the weigh-ins row stays hidden with no data.
  — status: assumed
- [T477] A-19 says only the favorites call of `section()` changes → Assumed: `section()` itself is untouched; the hub calls
  a small `NoFavoritesLine` (outline star, null description, bodySmall) when there are no favorites, and `section()` with
  no empty text otherwise. The string key `add_food_no_favorites` is reused with the new text. — status: assumed
- [T472] R1-03 "later" twice → Assumed: the first "later" moves the question to the next Snap only; a second "later" ends
  it for good (a new send doesn't re-arm it); switching the experiment OFF clears it, so a re-enabled, never-answered
  experiment may ask again. — status: assumed
- [T472] R1-06 a Snap tapped before the handoff flag is read → Assumed: ignored like a busy Snap (not queued); the read is
  a small local file, so the window is a few ms on a cold start. — status: assumed
- [T472] R1-07 sweep on each Snap → Assumed: on every accepted Snap, ON and OFF (A-12 allows the sweep); it deletes only
  files older than 24 h in cache/capture. — status: assumed
- [T479] R1-11 freeze copy → Assumed: en "The snowflake means your free day is still unused: one missed day in any 7 days
  doesn’t break the streak." / he "פתית השלג אומר שהיום החופשי עוד לא נוצל: יום אחד בלי רישום בתוך 7 ימים לא שובר את
  הרצף."; `streak_info_body` ("one day a week") kept — tests pin it and it is the same rule in words. — status: assumed
- [T473] D5-02 → Assumed: en "Claude reviews (GitHub), version, Diagnostics" (the block's own name), he "…, גרסה, אבחון".
  — status: assumed
- [T472] P-02 → Assumed: done, since no test changed (KalilApp passes `startOpening`, the SnapJobs guard, to the host).
  — status: assumed
- [T482] R2-01 the latch test → Assumed: a test-only seam `RestoreService.beforeSafetyList` (like `beforeReplace`) holds
  the post-restore safety-copy listing until the snackbar was shown and `busy` ended. — status: assumed
- [T473] R2-02 the loop file → Assumed: `snap-loop.properties` beside `device-local.properties` in noBackupFilesDir,
  inside `DeviceLocalStore` with its own lock (same public API); the first loop access moves `snapLoopEvents`,
  `handoffEnabled`, `handoffWorked`, `handoffAskPending` once (loop file written first, then the keys removed from the
  identity file; a loop file that already exists wins). The install's `ready()` still runs first (R1-04 test). — status: assumed
- [T473] R2-03 → Assumed: both fixes — the stamp is taken at the call, and `SnapLoopStats.append` inserts in time order
  (stable on equal stamps), so no FIFO dispatcher is needed. — status: assumed
- [T472] R2-05 → Assumed: OFF drops a pending ask ("1"/"2") but keeps "0" (put off twice); a re-enabled experiment that
  was never answered or put off may still ask after the next send (as R1-03 assumed). — status: assumed
- [T472] R2-06 → Assumed: the Undo reopens the preview only if the photo still exists and nothing else (sheet, picker,
  preview) is open; it keeps the "Claude not installed" state; TalkBack keeps the snackbar until dismissed (G20
  `showUndo`). Undo label reuses `action_undo` ("בטל"); new string `handoff_photo_closed`. — status: assumed
- [T472] R2-07 → Assumed: a test-only seam `DeviceLocalStore.beforeLoopRead` makes the first flag read slow (a latch on
  the IO thread), which works because R2-08 moved the read off Main. — status: assumed
- [T472] R2-08 → Assumed: `handoffWorked` falls back to null (unanswered) and Diagnostics to its empty state; after a
  failure the flow stops updating until the screen is recreated. — status: assumed
- [T473] R2-09 → Assumed: "the English 30-day and trend labels" = Progress tiles "Average, no daily swings", "30 days",
  "After a month of weigh-ins" (the Hebrew ones were already pinned); the test is a guard (green before and after).
  Quoted en `claude_setup_body`, `claude_setup_on`, `coach_capture`; he `coach_capture` quoted too for parity. — status: assumed
- [T473] R2-10 → Assumed: `testTempDir()` (one root per JVM, removed by a shutdown hook) for `testSnapLoop()`,
  `testLocal()` and T473 F33_I1. The ~7 700 folders earlier runs left in /tmp were not deleted here (the sandbox refused a
  bulk /tmp delete). — status: assumed
- [T472] R3-01/R3-03 → Assumed: every Snap that starts (any route) and every Send cancel a pending "Photo closed · Undo";
  the cancelled photo waits for the 24 h sweep as after the 6 s. The app-wide snackbar covers Today's Snap button while
  it shows, so the R3-01/R3-03 tests start the second Snap from a meal reminder (`snapRequest`). — status: assumed
- [T472] R3-02 → Assumed: an Undo tapped while "זה עבד?" is up (or about to open the sheet) does nothing; the photo
  waits for the sweep. — status: assumed
- [T472] R3-05 → Assumed: a failed read gives the fallback for that emission only (OFF / unanswered); the next write
  re-reads. — status: assumed
- [T482] R3-06 → Assumed: both — the refresh is conflated (a newer one cancels the older Job; `deleteSafetyCopy`'s join
  returns when cancelled, the newer list lands) and `busy` counts jobs (a plain counter: every launchBusy starts and ends
  on Main). — status: assumed
- [T473] R3-07 → Assumed: the directory fsync is best effort (`runCatching`); the leftover-keys tests are guards. — status: assumed
- [T475] R3-08 → Assumed: the lint flags a ״ that does not follow a Hebrew letter (an abbreviation's gershayim always
  does), and all 12 Hebrew strings it found use „…“ now, not only the three named. Geresh ׳…׳ as single quotes
  (`claude_setup_step2`) left as is. — status: assumed
- [T482] May the photo handoff default to ON in 1.4.3 (D-64)? → Assumed: it stays OFF until you have run M-HANDOFF and
  M-LOOP. Pick one:
  (a) keep it OFF and decide after M-HANDOFF/M-LOOP (recommended)
  (b) turn it ON in 1.4.3 if M-HANDOFF Q1–Q3 all come back "yes"
  (c) remove the experiment
  — status: open
- [T482] A snackbar (for example "Photo closed · Undo", or an Undo after a delete) covers Today's + / Snap button for its
  6 s. With TalkBack it stays until it is dismissed. This was already true before 1.4.2. → Assumed: left as in 1.4.1.
  Pick one:
  (a) lift the snackbar above the + button in 1.4.3 (recommended)
  (b) keep it as it is
  (c) shorten the snackbar
  — status: open
- [T475] R3-08 changed 12 Hebrew strings from gershayim ״…״ to „…“. These had gershayim used as quote marks, against the
  P7 rule; the P7 style itself is unchanged, and the lint now catches the mistake. → Assumed: aligned with P7 (D-62
  stands). — status: assumed

## 2026-11-12 — v1.4.3 (005 Phase 25, brand mark), builder assumptions
- [T490] No Android Studio preview here to check the icon masks → Assumed: I rendered the generator's output under
  circle, squircle and rounded-square masks, plus themed and status-bar sizes (PIL), and checked those. The real
  home-screen and themed icon on the OnePlus 10T are left for the owner. — status: assumed
- [T492] The beta label can't be asserted in a unit test, because unit tests only run the debug variant → Assumed: a
  Robolectric test covers the debug/alpha label and colour, and `release_smoke.py` checks the merged release manifest
  label on every beta build. — status: assumed
- [T493] Is the old 1.4.2 home-screen name "Kalil" also the 1.4.3 beta's name? → Assumed: yes. The beta stays
  `@string/app_name` ("Kalil" / "קליל"), the same as before; only alpha and benchmark change. — status: assumed

## 2026-11-30 — v1.4.4 hotfix (005 Phase 26), builder assumptions
- [T496] How is an "untouched default" weigh-in told apart from a time he chose, with schema 3 frozen? → Assumed: the
  conservative option — the stored weigh-in time equals the shipped default 07:30 → it is the default and follows the
  wake-up (quiet end + 15 min) whenever 07:30 falls inside quiet hours; any other stored time is his and stays. No
  device-only flag: he reinstalls often and restores from backup, and a flag in `noBackupFilesDir` would be lost exactly
  then, so the same chosen time would behave differently before and after a reinstall. The one case this gives up: he
  picks exactly 07:30 while it is inside his quiet hours — it then rings 15 min after he wakes instead of never. The
  `:core` rule takes `chosen` explicitly, so a flag can plug in later without touching the rule. — status: assumed
- [T496] My day's Save used to pin the default weigh-in to wake-up + 30 min (re-audit E-01). → Assumed: the untouched
  default is no longer rewritten there (it follows the wake-up by itself, + 15 min as the owner chose); a time he chose
  is still moved into his day as before, and „the weigh-in and drinks reminders now start after you wake up“ still shows
  when the default's effective time moved. — status: assumed

## 2026-11-30 — v1.4.4 hotfix review
- [T496] R-1: every My day save says the reminders moved, even when nothing changed, because the weigh-in's effective time
  differs from the stored 07:30. → Assumed: ship 1.4.4 as it is (a message, no data or alarm effect) and fix it in
  1.4.5 by comparing the effective time before and after the save. — status: assumed
- [T496] R-2: a 07:30 you pick yourself inside quiet hours rings 15 minutes after you wake, without a warning. A flag
  would need storage that a reinstall loses, or a schema change. → Assumed: a known limit. — status: assumed
- [T496] R-3: a weigh-in time saved by an older version as wake+30 now counts as "chosen", and won't follow later
  wake-time changes unless it falls in quiet hours. → Pick one:
  (a) treat wake+30 as untouched too, in 1.4.5 (recommended)
  (b) leave it as is
  — status: open

## 2026-11-30 — v1.5.0 (006) builder assumptions
- [T500] Every portion needs an English name (A-16), and the caller's example was יחידה בינונית → "1 medium". → Assumed:
  the bank stores the unit only ("medium", "cup", "tbsp", "slice", "piece" …, `UNIT_EN` in the script) and the app
  puts the count in front ("1 medium · 76 kcal"), so "2 medium" never reads "2 1 medium". — status: assumed
- [T500] A-18's tolerance failed for cooked lentils, chickpeas, white and black beans (fibre energy). → Assumed: fibre
  counts 2 kcal/g (EU 1169/2011), so the check is |kcal − (4P + 4C + 9F + 2·fibre)| ≤ max(15 %, 20); and where the
  Israeli row's carbs only fit "by difference" (one row: Medjool dates, 75 → 68.3 g) the fibre is taken off, as for
  every USDA row. `bank.csv` has a new `fiber` column. — status: assumed
- [T500] Density: the sources round each macro, chocolate spread sums to 103.5 g / 100 g. → Assumed: the generator
  allows ≤ 105 g (more is a wrong row). — status: assumed
- [T500] Cold-start order (A-18): 12 foods per meal chosen by the builder (breakfast: hard-boiled egg, whole-wheat bread,
  cottage 5 %, chopped salad, white cheese 5 % …; lunch: roasted chicken breast, white rice, chopped salad, schnitzel,
  hummus, pita …; dinner: omelette, chopped salad, whole-wheat bread, cottage …; snack: apple, banana, almonds, yogurt
  3 %, clementine, Medjool date …). They are in `picks.csv` › `cold_rank`; the owner can reorder them. — status: assumed
- [T500] FR-B03: the owner approves `data/food-bank/REVIEW.md` once before the bank first ships. → Pick one:
  (a) approve the 246 foods as listed (recommended — no row is flagged)
  (b) send changes ("להוסיף / להוריד / לשנות שם / מנה עיקרית") before 1.5.0
  — status: answered 2026-11-30 — owner picked (a), approved as listed (spec › Clarifications Q-3)
- [T503] A-1 "the grams are remembered": a later Claude/confirm log of a promoted or per-100 g food only counts a use and
  remembers its grams (only when the row has a weight); "+" then logs that many grams with the bank's values (150 g of
  apple = 78 kcal, never Claude's number). An OWNER row keeps 1.4's behaviour (use count only). — status: assumed
- [T503] A bank food he already has as a row under the same name but without the link (made by hand before 1.5.0):
  search and usual now hide the bank twin by name, so he keeps logging his own row; nothing merges them. — status:
  assumed
- [T504] The promoted name follows the language on screen (the configuration's locale, as `AppLanguage.fromTag` reads
  it); in the ingredient picker a bank food's name follows the JVM default locale, which AppCompat sets with the app
  language. — status: assumed
- [T504] Add food's search placeholder is now "Search foods" / „חפש מזון“ (a new string), since it finds the bank too;
  My foods keeps „חפש במאכלים שלך“ (it searches his foods only). — status: assumed
- [T505] "Yesterday only" is relative to today; the add sheet opened for an earlier day (T408) shows no repeat row
  (Today's „כמו אתמול“ chip covers that day). — status: assumed
- [T506] The Today chips use the same usual-now list (his foods first, bank basics on a fresh install), so on a fresh
  install the current meal offers e.g. „+ חזה עוף צלוי · 248 קק״ל“; a tap promotes it like any bank log. — status:
  assumed
- [T507] My foods' search uses FoodSearch on the rows of the chosen filter (archived ones are searchable under
  „בארכיון“); results come in FoodSearch's order instead of the list's. — status: assumed
- [T508] Edit-sheet corrections (changing an item's values on Today) still don't reach the library — out of scope by
  A-14, kept for a later version. Also unchanged: Undo, delete and copy don't change use counts. — status: assumed
- [T506] A-10 known limit: dismissals live in `noBackupFilesDir` (device-only); a reinstall forgets them. — status:
  assumed

## 2026-11-30 — v1.6.0 (007) builder assumptions
- [T520] The " (n)" of „שמור כחדש“ is stored as plain ASCII `" (2)"` (A-32); Android's bidi shows it correctly at the
  end of a Hebrew name, so no LRM marks are stored in the name. — status: **resolved (ruling D7-08, 2026-11-30)**:
  stored plain; every displayed name is isolated (review R6)
- [T520] `NameKey` also removes spaces (A-10 "spaces and hyphens"), so „פי תה“ and „פיתה“ clash; the dialog then just
  asks. — status: assumed
- [T520] Undo of a manual log that saved a new food also removes that food (A-8: one Undo removes the entry and reverts
  the row). — status: assumed
- [T520] Selection „שמור לאוכל שלי“ of a single item now saves a food (not a one-part meal) and does not star it; a
  selection of several items is a starred meal as in 1.5.0 (FR-M13 exception). — status: **resolved (ruling D7-12)**
- [T520] ~~My foods „חדש“ creates a second row with a taken name without the clash dialog.~~ — status: **resolved by
  code** (007 review R5, D7-02): a new food (or a copy) with a taken name asks „שמור כחדש“ (the first free " (n)") /
  „ביטול“; restoring an archived food whose name is taken asks „שחזר בכל זאת“ / „ביטול“ (A-33, D7-01).
- [T521] F39 E1's "16:30 between windows" falls inside the default snack window (16:30–17:30); the test uses 15:30.
  Between windows the picker opens on „אחר“ (A-11), so such a log is now OTHER instead of 1.5.0's off-schedule SNACK
  (the off-schedule check-in is unchanged). — status: assumed
- [T521] The edit sheet always offers „אחר“ (as 1.5.0, L14) so a logged meal can still be moved there; FR-M22's "adds
  „אחר“ when the entry has it" is read as a minimum. — status: assumed
- [T521] Move/copy keeps its own target list („השאר בארוחה“ + one button per meal, the no-op disabled): its job (where
  to put a meal, or keep it) differs from choosing the meal of a new log, so it was not replaced by MealPicker
  (P11: a tool with its own job stays). — status: **resolved (ruling D7-10)**
- [T521] Manual entry and barcode show the full picker when opened with no meal (the "+" sheet) and the compact
  „לארוחת X ▾“ when a meal came from an earlier screen (Add food, a meal "+"). — status: assumed
- [T522] Suggestions leave out recipes (their values are the whole pot; Add food logs them by share); meals are
  suggested and fill one item at their servings. — status: assumed
- [T528] Barcode FOUND keeps its own amount block (serving chip · 100 g · grams · meal · „רשום“) instead of embedding
  `AmountStepContent`: it is the same step for a per-100 g product and A-19 keeps the barcode's own Log; the source line
  and "his product logs as his row" are new. — status: **resolved (ruling D7-11)**
- [T528] A manual entry with a carried barcode attaches it only when the entry has one item (several items are a meal,
  which has no barcode). — status: assumed
- [T530] A-30 G-06 "⋮ on every Add-food row": kept as in 1.5.0 — ⋮ holds only „אל תציע“, which applies to a
  suggestion („עכשיו בדרך כלל“); his search results and „שלך“ rows have nothing to put there. — status: **resolved
  (ruling D7-09)**
- [T530] A-30 G-11 (the empty meal row and the hero card say the same thing) is deferred to after 1.6.0, as the map
  says. — status: assumed (deferred)
- [T530] FR-M28: „מאכל/מאכלים“ became „מזון/מזונות“ in every Hebrew string (My foods too), and the selection bar's
  „שמור כארוחה“ is „שמור לאוכל שלי“; manual entry's button is „רשום“ (logging), My food's form keeps „שמור“ / „שמור
  ורשום“ (it saves to My foods). — status: assumed

## 2026-11-30 — v1.6.0 (007) post-build review round
- [R12] Today's save-to-My-foods state: the quick-save Undo offer is now view-model state (it survives a rotation,
  F37_I2), and the selection's clash question was already view-model state (it survives a rotation). Neither survives
  a **process death**: `TodayViewModel` has no `SavedStateHandle`, and adding one changes the constructor of the
  app's busiest view model and every hand-built test rig for a rare case. Both fail safe — while the question is open
  nothing is written, and a lost Undo offer leaves a saved food he can archive in My foods. — status: logged (not
  done, reason above)
- [R5] My foods „חדש“ with a taken name offers only „שמור כחדש“ / „ביטול“, never „עדכן אותו“: the form is a whole
  definition (basis, portions, star), so an "update" would replace the other food's shape and star; to change it he
  edits that food. — status: assumed (recorded in spec.md › Clarifications)

## 2026-12-02 — v1.7.0 (008) builder assumptions
- [T540] A-4 says a FASTED row on a day with a live *counted* entry reads as no state; `DayState` uses *any* live
  entry (a pending photo is food too, A-1), so a FASTED day never shows with a photo on it. — status: assumed
- [T540] G8-15: PROPOSED (≤ 1.2) entries with a photo are read as pending photos like PENDING/FAILED. — status:
  answered (architect, T555 D8-03): PROPOSED is **not** waiting (1.6 behaviour); one predicate `DayState.waitingPhoto`.
- [T548] „כמו אתמול“ in the sheet copies yesterday's entries with the 1.6 copy placement (yesterday's clock time on
  that day, ≤ now), not the window's middle: it is the same writer as Today's chip (P11). — status: answered
  (architect, T555 D8-02): A-2 binds — the copy lands at the window's middle (`CopyPlan.Target.at`).
- [T548] `CloseDaySource` takes the target from the latest weight row and the default 04:00 day start for window
  ordering (as the notification and the widget). — status: answered (architect, T555 R10/D8-10): keep 04:00 as one
  constant, `DayState.DAY_START_MIN`.
- [T548] English labels: the footer and the sheet title read "Close the day", the sheet's complete button "Close this
  day" (Hebrew keeps „לסגור את היום“ / „סגור את היום“). On an earlier day the footer reads like the sheet's title
  („לסגור את אתמול“ / „לסגור את <date>“). — status: answered (architect, T555 D8-08): the button reads "Close the
  day" and the row's skip "I didn't eat" (FR-E80).
- [T548] A row's actions keep the sheet open with its own Undo snackbar; close / partial / fasted dismiss the sheet and
  hand the Undo to Today (`UndoEvent.DayChanged`). — status: assumed
- [T549] The notification's answer („נרשם · בטל“ / „סומן · בטל“, 10 min) has its own id, so the re-check that takes
  the question away (any day write) never takes the Undo with it. Undo carries ids or day + slots in the intent
  (nothing in memory, B7). — status: assumed
- [T549] The weekly summary's A-6 spacing mark (today's close-day minute and today's post) is read inside
  `AlarmCoordinator.decide` — one place for every caller — instead of being passed by the notice. — status: assumed
- [T549] „בערך: רגילה“ logs the REGULAR size chip of that meal (the same number the sheet shows) as an ESTIMATE at the
  window's middle; „כמו אתמול“ uses the 1.6 copy writer (`copyOnce`), „כמו בדרך כלל“ `quickLog` with an id from the
  firing — so a double tap logs once. — status: assumed
- [T549] Settings › Reminders: „סגירת היום“ has no red "inside quiet hours" warning or "move it" button — it never
  falls silent there (G8-18); the row says the time it really comes instead. The battery hint's "missed reminders"
  check does not include CLOSE_DAY (its alarm is not a `ReminderScheduler` channel). — status: assumed
- [T550] A photo keeps the round ref it already has when he sends it again (a second round, or after a failed
  send): an answer Claude gives to the first round still completes it. Only PENDING/FAILED photos with a file get a
  ref (A-14). — status: assumed
- [T550] „round_sent“ is stored as one loop event with a count (`R@<time>#<n>`); 1.6 readers drop the unknown event.
  It closes the Snap part of an open loop like a handoff send. — status: assumed
- [T550] The queue: photo blocks first (in the order Claude answered), then the rest's 1.6 meal if the share has one.
  After a process death the queue holds only the photos still pending; „תמונה N מתוך M“ keeps counting from the saved
  step. — status: assumed
- [T550] The one-pending checkbox is computed when the answer loads (its meal and day); changing the meal in the
  review afterwards doesn't move it. — status: assumed
- [T550] With „שליחה מרובה“ on, the share carries the whole round text (instructions + lines) as `EXTRA_TEXT`; one
  at a time, each photo carries only its own line (the whole text is on the clipboard). — status: assumed
- [T551] Line A is said once per missed run: on the first missed morning. From the second morning the life-mode
  card (FR-E52, with line B's words) speaks instead; in Travel (no life-mode card) nothing is said. — status: assumed
- [T551] „לא עכשיו“ on the yesterday card also puts away its line for that morning; the one-line card's ✕ hides only
  the line. Both are device-only marks for that logical day. — status: assumed
- [T551] No card and no line when nothing was logged in the 30 days before today (a fresh install, or a long gap): the
  look-back replaces "the profile creation day". — status: answered (architect, T555 R9): a long gap is not a fresh
  install — any earlier entry counts, so line B shows after a lapse > 30 days.
- [T551] The one-line lapse card sits in the hero's slot, right above the hero (not a separate list item), so the
  Today item count and the scroll anchors stay as they were. — status: assumed
- [T552] The first data day is the earlier of the profile's creation day and the first logged day in the last 8
  weeks; days before it are not counted (G8-20). — status: assumed
- [T552] A planned entry ahead becomes "logged" when its time comes; the chip and History re-read on the next data
  change or day roll-over, not on the minute. — status: assumed
- [T552] The Progress card shows once any of the 8 weeks has a logged day; paused days are written under the week
  („2 ⏸“) and said in TalkBack. — status: assumed
- [T552] F31's streak cases (005) are kept by id and now test the consistency chip (noted in 005 qa-flows). — status:
  assumed
- [T553] „pauses streaks“ in the life-mode copy stays: the fasting and workout streaks still pause; only the logging
  streak is retired. — status: assumed
- [T553] What's new 1.7.0 says „ימים עם רישום“ without „במקום רצף“ in Hebrew (no „רצף“ next to a change word); the
  English item says "instead of a streak". — status: assumed

- [T554 audit, S3] The close-day footer says „סגור כחלקי“ when meals are still open; the line under it explains it
  („ימים חלקיים לא נכנסים לחישוב היעד“). Kept; a plainer label is for the architect. — status: assumed
- [T554 audit, S3] The yesterday card's ⋮ („לא עכשיו“) sits between the words and „להשלים“ at he 100 %. Usable (48 dp,
  TalkBack label); kept. — status: assumed
- [T554 audit, S3] At he 200 % the consistency chip wraps to two lines („השבוע: 3 / מתוך 3“) under the date — allowed
  by F31 G2 (the chip may wrap at 200 %); kept. — status: assumed
- [T554] `ops/qa/report-v1.7.0.md` was not written in this run: the builder's file tool refused a new report file; the
  report's content is in the hand-back (and in build-log T554). — status: closed (the architect wrote it in
  `a4118a9`; T555 corrected its test id and column wording).
- [T554] Screenshot timing flakes inside the full unit-test run (6–7 of 72, varying; all green alone and the
  screenshot suite green alone) — needs a look before release (T555). — status: open

## 2026-12-03 — v1.8.0 (009) builder assumptions
- [T560] A due time before the day start (e.g. a daily 01:30 pill) belongs to the logical day before, rung on the next
  calendar morning (the `LogicalDay.restamp` rule). — status: assumed
- [T560] On a weekly dose day, today's due takes the card from the logical day start even if last week's dose is still
  unmarked (one card; last week's stays „לא סומן“ in history). — status: assumed
- [T560] A due on or before the latest answered due date is never asked about (an answer under an earlier weekday closes
  the question after a weekday change). — status: assumed
- [T561c] `MedicationRepository` does not take `DataMutex` for its writes, like every other repository: the restore holds
  the mutex and its high-water check sees module writes (B5 lock order — a writer taking it could deadlock under a
  restore). Tasks.md names `DataMutex`; the existing rule wins. — status: assumed
- [T562] „דלג בינתיים“ returns to the Settings hub (the module stays on); the hub row reads „עוד אין תרופה“. — status:
  assumed
- [T562] A-13's "after any GitHub restore" is a device-local mark set by `GitHubRestore`; the check runs once, at the
  next folder connect in Settings › Backups (onboarding asks for the folder there too). — status: assumed
- [T563] A task reminder's „מחר“ is kept device-local (DeviceLocalStore) — a reinstall forgets it and the task rings
  at its own time again. — status: assumed
- [T563] The dose notification's tap opens Today (the card); the follow-up's „לא עכשיו“ only dismisses it (no row).
  — status: assumed
- [T561c] The crash report now runs its whole trace and log through `Redaction` (tokens too, not only module names). —
  status: assumed
- [T564] The gradual goal (`walkGoal`, `walkGoalWeek`) and a non-default target (`walkTarget`) live in the WALK reminder
  row's JSON (plan §2 table) and are written only while steps are on and granted — with steps off nothing new is
  stored, so the export of the same 1.7 data stays as A-15 (b) says. — status: assumed
- [T564] The goal setting (target 30–300, ±10) sits in Settings › Movement under the daily step goal; its image is not
  in the screenshot matrix (below the captured height), so no recorded image changed there. — status: assumed
- [T564] Lowering the target lowers a higher goal to it at once (F50 E2); raising it again does not bring back the old
  goal — the weekly +15 rolls on from there. — status: assumed
- [T565] Sick/Break days (targets hidden, FR-D09): no protein-gap chips (no pace without a target), but the low-intake
  day line still shows and the day counts for 3-of-7 — it is about eating, not the target, and is the advice a sick
  person on the medication needs. — status: assumed
- [T565] A day with nothing logged is not "low" (its meals are open); only a finished day can be. The 7 days of the
  repeated line end today. — status: assumed
- [T565] The care card's "once per trigger" keys: `severe:<SYMPTOM>:<day>`, `run:<SYMPTOM>:<first day>`; vomiting one
  day and diarrhea the next are not a run. Where the shown keys are stored is decided in T569. — status: assumed
- [T566] „ירידה מהירה מ-1% בשבוע“ is read as: the trend covers ≥ 3 weeks in the range and its average weekly loss is
  > 1 % of the first trend value. A due still open (under 4 h, no answer) is not counted; an extra TAKEN row outside
  the counted dues (also one answered while the module was off) is listed as „מנה נוספת“. Water averages the days
  with water logged; walking averages the weeks that touch the range. — status: assumed
- [T566] The summary prints numbers the same in both languages (d.M.yyyy, HH:mm, one decimal with a dot); signed
  numbers are one LTR run (LRI…PDI) so Hebrew never shows „4.8-“. — status: assumed
- [T567] The form's defaults for a new medication: injection, once a week on today's weekday at 09:00 — every one is
  shown and changed in one tap; the start day defaults to today. The NC-4 list holds common generic and brand names
  (Latin and Hebrew spellings), names only. — status: assumed
- [T567] The medication screen shows the last 12 dose rows and the last 8 injection sites; the side-effect, care-card,
  tasks and summary entry points join it in T569, T571 and T572. Lines built from app words with isolated names and
  dates take the UI's direction (a leading date would otherwise turn a Hebrew line LTR). — status: assumed
- [T568] Today's card sits right under the next step (only on today's page, never on an earlier or later day). Its
  site chips show the enabled sites with the suggestion chosen (one more tap picks another — budget 1 + 1); arms
  appear only after he turns them on in the form. „לקחתי“ on an unmarked dose offers the due time first (the
  default, budget 2), then yesterday / today at the due's clock time (never later than now) and „שעה אחרת“ (that
  clock time today, or yesterday when still ahead). — status: assumed
- [T568] The answered line stays for the rest of the logical day of the answer (also for an earlier dose answered
  today); A-11's collapsed line „התרופה שלי · הבא: חמישי“ opens the module's place; its „איך אתה מרגיש?“ link and
  ⋮ › „מתי לפנות לעזרה“ arrive with T569. „לא לקחתי“ is one tap and shows „סומן: לא נלקח“ with „בטל“.
  „רשום מנה נוספת“ is a ⋮ on each medication row of the medication screen: a dialog with „רק אם הרופא הורה כך“,
  the site (injections) and „רשום“, time now, Undo in the snackbar. — status: assumed
- [T568] Every change to medications or dose rows (a save, an end, a card answer, an Undo, a restore) re-plans the
  dose reminders once (ModuleState); a card answer also clears that medication's posted dose notification.
  — status: assumed
- [T569] The care card's self-opening keys are remembered on this device only (not backed up): after a reinstall a
  red-flag chip can open it once more. „מחק את נתוני הליווי“ clears them. — status: assumed
- [T569] Today's card carries the ⋮ („מתי לפנות לעזרה“ · the module's place) and „איך אתה מרגיש?“ in every form; the
  collapsed door is the one line plus that link. The fluids line shows on the card and in the drinks sheet (today
  only). The dots use the theme's primary colour (sizes carry severity), the empty days a faint outline. — status:
  assumed
- [T570] "Protein first" (FR-RX20): Today's hero already shows protein as its only macro, and entry rows already read
  P · C · F, so no order changes. The first-meal hint is the hero's protein line („חלבון 0 / 140 גרם — כדאי להתחיל
  בחלבון“) while nothing is logged today, not a line on the first meal's card. — status: assumed
- [T570] The chips sit under the ring (their own TalkBack stops), recompute on every log, Undo and resume (no timer).
  „מהמאגר“ basics = bank foods whose usual portion gets at least a third of its kcal from protein. "Uses" = entries
  in 28 days linked to the food or with its name. QA F49 G1's „חסרים עוד 60“ reads target − eaten (core, T565),
  so 40 / 140 g shows 100. — status: assumed
- [T570] The low-intake line has a yesterday wording („אתמול אכלת מעט…“) for the next morning. With the close-day
  reminder off, 21:00 is the line's time. A day with no entries and no closed state is never a low day (no data ≠
  low). The repeated line's last day is kept on this device only and cleared by „מחק את נתוני הליווי“. — status:
  assumed
- [T571] Medical tasks sit on the medication screen after „איך אתה מרגיש?“. The new task's button is „הוסף“; no edit
  or delete of a saved task in 1.8.0 (Undo after saving, „בוצע“ / „פתח שוב“ after). A reminder needs a date; the
  repeat shows only for a dated task. — status: assumed
- [T572] The summary opens on 4 weeks (not "since the last shared": nothing records a share). „מאז ההתחלה“ starts at
  the earliest medication start, capped at 12 weeks. The screen's language is the app's until he picks the other one.
  „סיכום לביקור“ is a button under „הוסף תרופה“ on the medication screen. — status: assumed
- [T572] The week-4 line shows once a live medication started 3+ weeks ago (so it is there by the end of week 4) and
  goes for good on either button (kept on this device; „מחק את נתוני הליווי“ clears it). „הכן סיכום“ is on follow-up
  and dietitian reminders only. — status: assumed
- [T573] What's new 1.8.0 lists one general item (walking minutes) for everyone; the two module items show only while
  the module is on — so nobody with it off learns about it from What's new (P13); a user who turns it on later sees
  them in Settings › About › „מה חדש“. — status: assumed
- [T573] Copy changes found in the module read: „למי שמקבל טיפול תרופתי לירידה במשקל“ (the switch's line), the
  repeated low-intake line ends „חשוב שהם ידעו“ (no hint that treatment would change), the fast-loss line says
  „יותר מאחוז אחד בשבוע“. — status: assumed
- [T574] After a reboot the dose, follow-up and task alarms are re-armed from the rows; a dose whose time passed while
  the phone was off rings once on re-arm (one catch-up, not one per missed alarm), inside the channel's time-to-live
  (dose 3 h, follow-up 2 h, task 4 h); older ones stay silent and the card shows the dose as unmarked. — status: assumed
- [T574] The switch row's one-line explanation is inside the row (`LabeledSwitch(supporting=)`), so TalkBack reads the
  name, the line and the state as one stop (QA F46 U1). — status: assumed
- [T574] The folder backup's change trigger watches the module tables too (the folder carries them, A-13); the data
  repo's sync push does not, so a medication change never causes a push (FR-RX52). — status: assumed
- [T574] S3 kept: under Robolectric a signed number inside a Hebrew line is drawn „0.3-“ in screenshots (same as the
  released `progress_weekly`); the text is LRI/PDI-isolated (P7) and the phone is checked in M-PDF. — status: assumed
- [T574] Seven Roborazzi images (claude_feed, claude_meal_update, components_fab, edit_entry, today_selection,
  review_proposed, my_foods_amount) fail only in a full verify run, also on the untouched 1.7.0 code (009 base); they
  are green when the screenshot classes run alone. Left for the architect (test infra, not 009). — status: resolved
  in T575 (Compose's process-wide `AndroidUiDispatcher.Main` stuck after a looper reset; `restartComposeMainDispatcher`).
- [T575] A-13 (R5): the folder's module data is now also looked for whenever Settings › Backups opens with a folder
  connected (not only when one is picked), so a folder connected before the GitHub restore gets the offer too. The
  newest folder file that carries the module is used (this phone's own later backups without it never hide it); the
  flag clears only when he answers or when the folder has nothing to offer. — status: assumed
- [T575] D9-05: the summary opens on „מאז הסיכום הקודם“ once a summary was shared (text or PDF writes
  `med_settings.lastSummaryTo`), else „מאז ההתחלה“ (the earliest start, ≤ 12 weeks). The week-4 „once“ and the
  „הכן סיכום“ offers live in `med_settings.summaryOffers` (backed up), replacing the device-only flag of [T572].
  No schema change (both columns are in schema 5). — status: assumed
- [T575] D9-07: a taken dose in the medication screen's history opens a bottom sheet: the day (that day / the day
  before), the time (never in the future) and a note ≤ 200; Save shows „המנה עודכנה“ with „בטל“. Skipped rows are not
  editable. — status: assumed
- [T575] D9-04: yesterday's low-intake line shows from the day start until 12:00 the next day. — status: assumed
- [T575] D9-08: „הכן סיכום“ is on the reminder posted the day before a follow-up or dietitian task only (not on the
  day or 3 days before), once per task. — status: assumed
- [2026-12-03, public repo] The repository became public; release builds are signed with the committed
  `android/app/alpha-debug.keystore` (D-43), so anyone can sign an APK that installs over Kalil. Owner decision
  (2026-12-03, (a)): say so openly in SECURITY.md and plan a move to a private release key (needs a spec: one-time backup →
  uninstall → install → restore, announced in the changelog, D-43 to be superseded by a new decision). Until then, no key
  change. — status: open (planned)
- [T580] A-4 vs T580 "remove every public link to app.kalil.beta": A-4 (binding) says README/SECURITY/downloads switch
  to a public link only when the public release exists (T596). So T580 stops every *workflow* from publishing the
  beta/alpha (A-2), makes `release.yml` the only public path and writes the move guide; the README/SECURITY download
  links are swapped to `releases/latest` (`kalil.apk`) in T596 once the owner has run the workflow. Safer: no README link
  to a file that doesn't exist yet. — status: assumed (T596 owner of the swap)
- [2026-12-03, public repo] (above) → superseded by D-92 (010 T580): `app.kalil` signed only by Actions. — status: done
  in workflow; waits for the owner's key

## [T584] A-10 needs no matching rule (2026-12-03, builder)
Evidence: 1.8.0 already keyed a weekly due by the weekday he chose (`DoseIds.scheduled(m, Thursday)` for "Thursday
01:30"); only its instant was Friday 01:30 (`atClock`). 010 moves the instant to Thursday 01:30 and keeps the date, so
every 1.8.0 weekly row still matches a due (`DoseIds.dueDate` → Thursday → `isDueDate` true). Daily ids and instants
are unchanged (`T584NightDoseTest › A-10 …`). The 24 h matching rule of A-10 would never trigger, so it was not added
(safer: no new matching code; no behaviour change).

## [T593] A-25 [nice] deferred to the backlog (2026-12-03, builder)
Done in T593: `DatabaseVersionGuard`'s own opens (version read, WAL checkpoint) use a no-op `DatabaseErrorHandler`
(Android's default deletes a corrupt file). Not done in 1.8.1 (A-25 allows backlog): a Room
callback that keeps a corrupt file aside, excluding `restore-safety/` from Auto Backup + keeping the newest 3, and
reading `source` once in `FolderBackupWriter.preserveExisting`. Reason: each touches the open/restore path that the
schema-5 freeze and the byte-identical backup goldens protect; they need their own tests (corrupt-file fixture, Auto
Backup rules) and are not launch blockers. Note: `DatabaseVersionGuard.exportCopy` (T593) opens the database
read-write only for `PRAGMA wal_checkpoint(TRUNCATE)` — never a schema or `user_version` change. — status: deferred

## [T596 drift] D10-09 / D10-14 code-side items to the backlog (2026-12-04, builder)
From `docs/reviews/2026-12-04_010_DRIFT_REPORT.md`. The doc side is fixed (the review prompt R15 and the coach system
prompt use "the day's minimum" = the floor, or the day's target when lower). Not changed in code for 1.8.1:
- **Fasting lift** (`FloorSafety.liftToday`, `HabitsRepository.shouldAskToBreakFast`, `TodayViewModel`): with a target
  at maintenance below the floor, the fast lifts for today once eating time is over and the day is under the floor.
  The right "day minimum" is `min(floor, target)`, but that needs the day's target at three call sites and changes
  F09 behaviour; the current behaviour errs on the side of eating more (it only stops asking "break the fast?").
- **Medication low intake** (`MedCareSource.lowIntake` / `lowIntakeOn`, `LowIntake.lowDay`): uses the floor as the
  day minimum, so a user at maintenance below the floor can see "low intake". For a medication user eating too little
  is the main risk the module watches (P13, FR-RX), so lowering the line is a health-safety choice for the architect,
  not a drift fix; it also needs the per-day target in the med source.
- **WeeklyTarget maintenance mode** (`WeeklyTarget.kt:134`) floors with `maxOf`, not `SafeTarget.of`: correct for
  MAINTAIN (no loss cap applies); D-91's wording is narrowed to "every target" instead.
- **50 MB cap on folder restore** (`BackupFolder.read` → `RestoreService.scanFolder`, `listBackups`): reading through
  `BackupIo.readCapped` would throw `TOO_LARGE` from inside the scan, which today maps any I/O error to "unreadable"
  for the whole folder or skips a file — the fallback to an older backup when the latest is too large needs its own
  design and tests on the restore path (data-safety). Low risk: the folder is the user's own. FR-L53's cap covers the
  file picker (Settings › import).
— status: backlog (architect: decide the fasting and low-intake "day minimum"; design the capped folder read)

## 2026-12-04 — T605: the close-day sheet's Undo (builder, safer option chosen)
A-10 maps `CloseDaySheet`'s Undo to the change bar, but the bar sits **under** any open sheet (ux §6.1), so while the
close-day sheet is open its last answer could not be undone where he is looking (F41 G1/FR-E08 relied on it). Safer
option taken: the sheet keeps its own Undo line (it already reverts the journal group, T603); the bar shows the same
change after the sheet closes. Owner, which do you want?
(a) Keep the sheet's own Undo line inside the sheet (current build).
(b) Only the bar — answers in the sheet are undone after closing it.
(c) Lift the bar above the sheet while the close-day sheet is open.
— status: closed (owner 2026-12-04: (a) — the sheet keeps its „בטל“ line; after it closes the bar shows the same change
once; one journal group, never two Undo surfaces at once. Recorded in 011 spec › Clarifications 2026-12-04.)

## 2026-12-04 — T609: add-flow details not built yet (builder)
The add flow stays open with its meal tray (FR-H30…H33). Four smaller items of ux §13 were left for later so the
core flow could ship tested: tap-to-edit an item **inside** the tray (today: ✕ only; the item edits from Food), the
barcode icon **inside** the search field (the „ברקוד“ button stays under the list), the „סרוק עוד“ line after a scan,
and the 2 s highlight of the new rows when „סיום“ returns to Food. Owner, how should these go?
(a) Build them in 1.9.1 (polish, after the home and navigation are in).
(b) Build them now, before T611 (delays the new home).
(c) Drop them — the tray as built is enough.
— status: answered 2026-12-05 by the owner: (a) build them in 1.9.1 (drift D11-10).

## 2026-12-04 — T611: where the backup-broken banner sits on home (builder, safer option chosen)
ux §2.1 lists the backup banner 6th on home (after the cards). In the app-level tests at phone size it landed below
the first screen, so a broken backup could go unseen — data safety (Constitution I) comes first. Safer option taken:
the banner is the first thing under the header, inline (never in the status sheet). Owner, which do you want?
(a) Keep it at the top of home while backups are broken (current build).
(b) Move it back under the cards, as ux §2.1 drew it.
(c) Top of home, and also a row in the status sheet.
— status: answered 2026-12-05 by the owner: (a) top of home (current build).

## 2026-12-04 — T612: the 1.8 Diary day list (builder, safer option chosen)
The Diary tab is gone (D-87); Food's 📅 opens the month calendar. The 1.8 Diary also had a **day list** (each day with
its kcal vs that day's target and a complete mark) that the calendar sheet does not show. Safer option taken: the
list's code and tests stay (no function deleted), but nothing opens it in 1.9.0. Owner, how should it go?
(a) Add the day list under the calendar in Food's „ימים קודמים“ sheet (1.9.1).
(b) Drop it — the calendar's marks are enough.
(c) Open it from More as „ימים קודמים“.
— status: answered 2026-12-05 by the owner: **now, in 1.9.0** — Food's 📅 „ימים קודמים“ opens the existing day list
  as it was (full screen, no new design; the list keeps its calendar icon). No 1.8 job may be lost (SC-H4). Built:
  `PastDaysRoute`, test `T416HistoryTest` „owner 2026-12-05 SC-H4 …“.

## 2026-12-04 — T612: More › „המזונות שלי“ vs the screen „האוכל שלי“ (builder, safer option chosen)
copy.md names the More row „המזונות שלי“ (My foods), but the screen it opens (and every other place) says
„האוכל שלי“. Safer option taken: the row uses the screen's own name, so the row and the screen it opens match.
(a) Keep „האוכל שלי“ everywhere (current build).
(b) Rename everything to „המזונות שלי“.
— status: answered 2026-12-05 by the owner: (a) „האוכל שלי“ everywhere.

## 2026-12-04 — T612a: a drink with calories on a closed day (builder, safer option chosen)
D-94 locks food and keeps water open. A drink with calories (juice, milk, a latte) is logged in the Water area and
also writes a linked food row with its kcal. Safer option taken: it belongs to water, so it stays open — nothing he
drinks is refused or lost — and its kcal still count in the closed day's total.
(a) Keep drinks open on a closed day, calories included (current build).
(b) A drink with calories asks „היום סגור. לפתוח ולהוסיף?“ like food; plain water stays open.
(c) Log the water only and drop the calories on a closed day.
— status: answered 2026-12-04 by the owner: **(b)** a drink with calories locks like food and asks; plain water stays
open. Built in `DayLock` (the area no longer exempts a change; any food row locks) — also closes fresh-review R1.

## 2026-12-04 — T612a: an in-notification meal action on a closed day (builder, safer option chosen)
„כמו אתמול“ / a favorite tapped inside a meal notification runs in the background, where no question can be shown.
Safer option taken: nothing is written, the notification stays as it was, and the question waits — the next time he
opens Kalil (while the phone keeps the app in memory) „היום סגור. לפתוח ולהוסיף?“ appears and „פתח והוסף“ logs it.
(a) Keep it so (current build).
(b) Also open Kalil straight away with the question when he taps the action.
(c) Hide those actions from a closed day's notifications.
— status: answered 2026-12-04 by the owner: **(a)** keep it so.

## 2026-12-04 — 011 review R10: journal the fast's start, end and time edit? (fixer, safer option chosen)
A-2 says a hand fast action is a DAY change in the bar and „שינויים“. Today they are not journaled: `fast_log` is
derived from the food, and journaling hand actions needs a per-change role, new sentences („הצום התחיל“, „הצום
הסתיים“, „שעות הצום תוקנו“ and their Undo forms) and a precondition the hourly recompute often breaks. Safer option
taken: unchanged in 1.9.0 — End fast is corrected by the fast's own time edit (DR-33), Start fast by End fast.
(a) Keep it so; record in the spec that the fast's controls are its own Undo (current build).
(b) Journal them in 1.9.1 (new copy to approve; „נערך אחרי זה“ when the plan has moved the fast since).
— status: answered 2026-12-04 by the owner: **(a)** keep as built (the fast's own controls are its Undo; not journaled in 1.9).

## 2026-12-04 — 011 review R18: „אל תציע“ Undo (fixer, safer option chosen)
Hiding a suggestion („אל תציע“) is a device-only setting, not a table, so it is not in the journal and keeps its 1.6
timed snackbar Undo (A-10 maps it to the change bar). Safer option taken: unchanged (no journal kind for settings).
(a) Keep the snackbar; record in the spec that settings stay outside the bar (current build).
(b) Journal it as a FOOD/EDIT change in the bar (a new non-table journal kind, 1.9.1).
(c) No Undo; the hidden suggestion comes back from My foods.
— status: answered 2026-12-04 by the owner: **(a)** keep the snackbar with „בטל“.

## 2026-12-04 — 011 review R4/R13: weigh-in Undo on a re-weighed day; asks after rotation (fixer, safer options chosen)
R4: Undo of a weigh-in's delete on a day that has a newer weigh-in refuses („נערך אחרי זה“ opens the newer one);
Recently deleted's restore still sets the newer one aside, as in 1.8. R13: a closed-day ask is a queue (never replaced);
an in-app ask leaves with the screen on rotation — he taps the "+" again; a notification keeps its own question.
(a) Keep both (current build).
(b) R4: the Undo replaces the newer weigh-in (it goes to Recently deleted) like the restore does.
(c) R13: keep the in-app ask across rotation (needs a saved intent per screen).
— status: answered 2026-12-04 by the owner: **(a)** R4 keep as built (the Undo is refused, „נערך אחרי זה“ + „פתח“; one weigh-in per day). R13 kept as built (architect: an in-app ask is dropped on rotation, he taps again).

## 2026-12-04 — 011 drift D11-06: Food rows per item (ux §13.5) (fixer, safer option chosen)
ux §13.5 and mockup 4 show a Food row per **item**: a Claude lunch of 4 foods = 4 rows under a light label „מ-Claude ·
13:06“, a tap opens that item's editor with a link „כל הארוחה (4 פריטים)“. The build shows one row per **meal entry**
(„Claude lunch · 4 items · 820“), whose tap opens the whole entry. Changing it touches the rows, selection (item or
entry), delete/move/copy of one item, the bar's sentences, TalkBack order and every Food screenshot — a redesign, not a
fix. Safer option taken: 1.9.0 keeps entry rows (all its QA, tap counts and screenshots are on them).
(a) Keep entry rows in 1.9.0; item rows in 1.9.1 as their own task with new screenshots to approve (current build).
(b) Build item rows before 1.9.0 ships (delays the release; new screenshots to approve first).
(c) Keep entry rows for good and drop item rows from ux §13.5.
— status: answered 2026-12-05 by the owner: (a) entry rows in 1.9.0; item rows in 1.9.1.

## 2026-12-05 — v1.9.1 is a finish pass; deferred items move to 1.9.2 (owner brief)
The owner's v1.9.1 brief is fixes, dead code, tests and docs only. Everything earlier deferred "to 1.9.1" moves to
**1.9.2** and is not built now: Claude item rows (D11-06), the Add-food details (D11-10: edit inside the tray, barcode
in the field, „סרוק עוד“, highlight on return), the day list under the calendar (the 1.8 list already opens from
Food's 📅 since 1.9.0), journaling the fast's hand actions (R10), and „אל תציע“ in the bar (R18 keeps its snackbar).
*(Drift D12-02, 2026-12-06: item rows and the Add-food details were built in 1.9.2 (012 T629/T630); R10, R18 and the
day list under the calendar are withdrawn: owner (a) 2026-12-04, see 012 spec › Out.)*
Also 1.9.2 (drift D191-01, 2026-12-06): the shared-element card → area transition (D11-13, FR-H73; the areas use the
standard screen transition) and T613's ux §11 walk (Food card → Food tab → a demo change bar; the three coach tips
show in place of the card).
— status: recorded (owner, 2026-12-05).

## 2026-12-05 — v1.9.1 finish: assumed, to confirm (builder; recommended option taken)
1. **The selected day across areas (hunt H4-5).** A day picked in Food (e.g. yesterday) is also the day home and the
   areas (Water, Weight, Movement) show, and a cup added there lands on that day; the area's header names the day.
   Assumed: (a) keep — one shared day (FR-H20), the header says which day. (b) Areas opened from More always open on
   today. — status: **answered (a) by the owner 2026-12-06** (one round, all recommended).
2. **The avatar menu on home (H4-7).** The spec's function table moves its items to More, but life mode has no other
   entry. Assumed: (a) keep the avatar menu as a second way (P8) and home's 📅. (b) Move life mode to More and drop
   the avatar menu. — status: **answered (a) by the owner 2026-12-06** (one round, all recommended).
3. **J4 "edit one in the tray" (v1.9.1 brief).** The tray has no edit (finish, ✕ with Undo, quick-calories save); edit
   inside the tray is D11-10, deferred to 1.9.2. Assumed: (a) J4 is tested with the item edited from Food after
   „סיום“, and tray edit stays in 1.9.2. (b) Build tray edit now. — status: **answered (a) by the owner 2026-12-06** (one round, all recommended).
4. **Pruning the safety copies to the newest 3 (F1-31, 010 A-25).** A-25 asks to exclude `restore-safety/` from Auto
   Backup *and* keep the newest 3; the backup contract (`contracts/backup-format.md` › Folder safety rules) says they
   are never pruned automatically („trying copies one by one must not lose the oldest“), and with no backup folder the
   phone's copy is the only one. Data safety → the safer option: (a) exclude them from Auto Backup and device
   transfer (done: the 25 MB quota no longer fills) and keep every copy; he deletes them in Settings › Backups. (b) Also
   prune to the newest 3 (contract change). — status: **answered (a) by the owner 2026-12-06** (one round, all recommended).
5. **A barcode's new product is its own change (J4).** Scanning a product Kalil doesn't know saves it to the food
   library (one change, no row of the day) and then logs it (a second change). Assumed: (a) keep two changes — Undo
   of the meal keeps the saved product for next time (FR-H07/P14: each change undone on its own). (b) One change —
   undoing the log also forgets the product. — status: **answered (a) by the owner 2026-12-06** (one round, all recommended).
6. **A copy to several days at once (J15).** Copy to Today + Tomorrow is one change; its sentence names only the
   first day („Copied 4 items to today“). Assumed: (a) keep for now, a „to 2 days“ wording in 1.9.2 (new strings in
   both languages). (b) Write it now. — status: **answered (a) by the owner 2026-12-06** (one round, all recommended).
7. **„צלם לאחר כך“ inside Add food (Phase 5 review P5-08, ux §13.1, mockup 5).** Add food has no „צלם לאחר כך“ chip
   (Food's meals, home and the launcher shortcut have it). It belongs with the other add-flow details of D11-10 that
   the owner moved to 1.9.2. Assumed: (a) deferred to 1.9.2 with D11-10 (BUG-089). (b) Build it in 1.9.1. — status:
   **answered (a) by the owner 2026-12-06** (one round, all recommended).
8. **A closed day's next-step card (P5-04 fix).** On a closed day home no longer asks for a meal (D-94); the card then
   says „אתה בכיוון.“ with its usual button (Claude / „הוסף אוכל“, from 14:00 „בא לי לנשנש“) — a tap that would add
   food asks „היום סגור. לפתוח ולהוסיף?“ first. Assumed: (a) keep this calm card. (b) A closed-day wording without a
   food button (new strings). — status: **answered (a) by the owner 2026-12-06** (one round, all recommended).
9. **Appearance: say what contrast and reduce motion change (flow gap F14-U1).** Settings › Appearance names every
   choice (themes as radio buttons, the reduce-motion switch), but contrast and reduce motion have no line saying what
   they change. Assumed: (a) keep as is in 1.9.1 (fixes and tests only; F14 U1 tests what is built). (b) Add one
   line under each in 1.9.2 (new strings, en + he). — status: **answered (a) by the owner 2026-12-06** (one round, all recommended).
10. **The first Weekly Story (flow gap F18-U1).** A week he installed in mid-week gets no story (the code: "no story for
   a week before Kalil was set up"); his first story comes the Monday after his first full week. Assumed: (a) keep —
   nothing "rough" about days he wasn't here (F18 U1 tests it). (b) A short "welcome week" story for the part-week. —
   status: **answered (a) by the owner 2026-12-06** (one round, all recommended).
11. **A closed day's next-step card: what else it hides (fresh review R6, drift D191-10).** On a closed day (D-94)
   home asks for no meal (F1-45); F1-45 also hid the life-mode suggestion and both fasting heads-ups. The review asked
   to keep a "fast-ending" prompt, but home has none (a running fast shows no card): the two heads-ups are „חלון
   האכילה נסגר בעוד 20 דק׳ — זמן טוב למה שתכננת.“ and „המטבח נסגר בעוד…“ — both invite eating, which a closed day
   locks. Assumed: (a) the life-mode suggestion comes back (it asks for no meal); both heads-ups stay hidden (F1-62).
   (b) Also show the fasting window's heads-up on a closed day. — status: **answered (a) by the owner 2026-12-06** (one round, all recommended).
12. **What's new after updating to 1.9.1 (drift release note).** `whats_new_version` still says 1.8.0 with the walking
   item (1.9.0 kept it and showed the one-time „מה זז“ card instead). 1.9.1 is fixes only. Assumed: (a) keep it — no
   What's new dialog for a fixes-only release; the CHANGELOG lists the fixes. (b) Show a short "1.9.1: 63 fixes"
   dialog. — status: **answered (a) by the owner 2026-12-06** (one round, all recommended).
13. **The „התקדמות“ tab label at 200 % text (Phase 5, docked-bar golden).** At 200 % the bottom tab label shows
   „התקדמ…“ (one line, by design since 1.9.0); the icon and TalkBack name are whole. Assumed: (a) keep one line with
   the ellipsis in 1.9.1; consider a shorter label or two lines in 1.9.2. (b) Change it now. — status:
   **answered (a) by the owner 2026-12-06** (one round, all recommended).
14. **Add food's open step after Android closes Kalil in the background (fresh review 3 RX2).** Add food remembers
   which step it opened (My foods, a scan, Claude) only while Kalil runs; if Android ends Kalil during a Claude round
   trip, the meal he then saves is still saved and shows in Food, but not in Add food's tray. Assumed: (a) keep — the
   meal is never lost, only the tray line. (b) Save the open step with the tray so it comes back too. — status: **answered (a) by the owner 2026-12-06** (one round, all recommended).

## 2026-12-06 — v1.9.2 (012): assumed, to confirm (builder; recommended option taken)
1. **Minimum watch workout 10 min; walks under 30 min skipped (FR-W07).** Assumed: (a) as specced. (b) Import every
   session. — status: answered (a) by the owner 2026-12-07.
2. **Short night = under 6 h (FR-W34).** Assumed: (a) 6 h. (b) 7 h. — status: answered (a) by the owner 2026-12-07.
3. **Typed wins on the same day + type (FR-W08).** Assumed: (a) the typed workout stays, the watch one is skipped.
   (b) Keep both. — status: answered (a) by the owner 2026-12-07.
4. **Background read asked together with workouts (FR-W14), optional in the dialog.** Assumed: (a) asked, optional.
   (b) Never ask; read only while Kalil is open. — status: answered (a) by the owner 2026-12-07.
5. **No automatic pruning of `restore-safety/` or `corrupt/` (T631/T632 said "newest 3").** The owner answered on
   2026-12-06 (1.9.1 #4) to keep every safety copy; a damaged database may hold the only copy of data. Safer option
   taken: (a) keep every copy, excluded from Auto Backup; he deletes them in Settings › Backups. (b) Keep the newest 3.
   — status: **answered by the owner** (1.9.1 #4, 2026-12-06; Amendment A-1) — not asked again (drift D12-09).
6. **A run typed after the watch already brought it, and a typed run deleted (STEP 0 A-24, F66 M3/R3).** Typed wins only
   when the typed run is there first; typing one the watch already imported leaves both (both count), and deleting a
   typed run lets the watch's copy import next time. Assumed: (a) keep this simple rule (P15: the watch fills in; he
   deletes the extra one in Movement). (b) Detect the pair later and hide one. — status: see #18 / #19 (the same
   question, asked there; drift D12-09).
7. **Where „מה שכבר נכנס נשאר“ shows (T624, FR-W15).** Assumed: (a) under the workouts switch while it is off and the
   watch already brought at least one workout (the moment the sentence answers "what happens to them"); while on, the
   line shows the last workout instead. (b) Always under the switch. — status: answered (a) by the owner 2026-12-07.
8. **Last night's minutes kept in memory only (T627, FR-W33).** FR-W33 allowed `{logicalDay, minutes}` in
   `DeviceLocalStore`; the build keeps the minutes only in memory (a StateFlow in `HealthConnectSleep`) and writes only
   the dismissed day. Privacy-safer (SC-W3: no sleep value on disk at all); the cost: after Kalil is closed by the
   system, the Settings status line says „עוד אין לילה מהשעון“ until the next open reads again (once, after 05:00).
   Assumed: (a) memory only. (b) Store `{day, minutes}` device-locally as the spec allowed. — status: answered (a) by the owner 2026-12-07.
9. **Food item rows: what keeps the 1.9.1 meal row (T629, FR-W50).** Assumed: (a) a one-item meal and a meal waiting for
   review keep the 1.9.1 row and the meal editor (SC-W2 pins); only counted meals of 2+ items show item rows. (b) Item
   rows for every meal. — status: answered (a) by the owner 2026-12-07.
10. **Group label of a copied Claude meal (T629, A-20).** A-20's order puts Claude first, so a copy of a Claude meal says
   „מ-Claude“; „כמו אתמול“ cannot be told apart from another copy without new data, so every other copy says „הועתק“.
   Assumed: (a) as built. (b) „הועתק“ wins over Claude. — status: answered (a) by the owner 2026-12-07.
11. **The item editor (T629, FR-W51).** ×½ ×1 ×2 act on the item as it was logged (×1 returns to it); the editor shows
   only the item (meal and time live in „כל הארוחה“); the photo shows on the first item row only; deleting the last
   item deletes the meal (A-9). Assumed: (a) as built. (b) Show meal/time in the item editor too. — status: answered (a) by the owner 2026-12-07.
12. **The tray's editor (T630, FR-W60, A-32).** A tray item of a one-item entry opens Food's editor sheet on that item
   (the T629 item editor: ×½ ×1 ×2, „כל הארוחה“), several items open the meal editor; both close back onto the tray.
   Assumed: (a) the one sheet (P11). (b) A separate tray-only editor. — status: answered (a) by the owner 2026-12-07.
13. **When „סרוק עוד“ shows (T630, FR-W62).** Only after a log of the flow whose source is the barcode (a product found
   or typed on the scan screen); a miss saved through manual entry or a label is not a scan. A new scan restarts the
   10 s. Assumed: (a) as built. (b) After any step. — status: answered (a) by the owner 2026-12-07.
14. **The 2 s tint after „סיום“ (T630, FR-W63, A-11).** Back and ✕ leave like „סיום“ and tint too; the list scrolls to
   the latest entry the flow added; a flow begun on home returns home with no tint. With reduce motion every Food tint
   (a single log's too, DR-35) is static — no fade in or out. Assumed: (a) as built. (b) Tint only on „סיום“. — status:
   answered (a) by the owner 2026-12-07.
15. **Restore after a damaged database (T631, FR-W71, A-2 e).** „שחזר מהגיבוי האחרון“ restores with Replace (the fresh
   database is empty; anything written since is kept as a safety copy first) the newest backup in the folder (or this
   phone's safety copies) exported at or before the damage. When only later backups exist, or no folder is set, the
   button is disabled with „אין גיבוי בתיקייה“ (a later backup would be the empty database's). Assumed: (a) as built.
   (b) Fall back to the newest backup whatever its time. — status: answered (a) by the owner 2026-12-07.
16. **What refuses while the database is marked damaged (T631, A-2 d).** The folder backup (also "Back up now"), sync
   push and pull (Claude's messages), the data-repo export and the watch imports (workouts, the pre-reminder import,
   sleep, the smart-scale weights) refuse; the app starts nothing at launch and MainActivity shows only the recovery
   screen. A notification or widget action (a water cup) still writes into the fresh database — never lost, a Replace
   restore keeps it in a safety copy first. Assumed: (a) as built. (b) Block those too. — status: answered (a) by the owner 2026-12-07.
17. **Damaged database and newer data together (T631, F70 M1).** The recovery screen comes first; once the marker is
   cleared the newer-data screen shows (a restore there fails safely — the newer file can't be opened). Assumed: (a)
   as built (qa-flows M1). — status: answered (a) by the owner 2026-12-07.
18. **A watch run imported, then the same run typed (T633, A-24, F66 M3).** Both rows stay and both count (the week
   counts workout days, so that day still counts once; Movement shows two rows). Typed wins only before an import
   (FR-W08); an imported run is never taken back by a later typed one. Assumed: (a) as built — he deletes the one he
   doesn't want. (b) A typed run of the same type and day hides the imported one. — status: answered (a) by the owner 2026-12-07.
19. **A typed run deleted after it blocked a watch session (T633, A-24, F66 R3).** The skipped session is not
   remembered: the next import (within the 7-day window) brings the watch run in. Assumed: (a) as built. (b) A session
   skipped once stays skipped. — status: answered (a) by the owner 2026-12-07.
20. **A test seam in `HealthConnectWeights` (T633 gap (a); A-30 said "untouched").** To prove the smart-scale refusal
   while the database is marked damaged (A-2 d) without a Health Connect client, the grant check and the read moved
   behind a small internal `WeightSource` (the app's default calls the client exactly as before; the import logic and
   order are unchanged). Assumed: (a) the seam (test-only, behaviour unchanged; `I05`, `F129` green). (b) Keep the
   class untouched and leave the refusal untested. — status: answered (a) by the owner 2026-12-07.
21. **The card → area shared-element transition (D11-13 / FR-H73) and the ux §11 walk (drift D12-01).** 011 promised
   them for 1.9.2, but 012's scope does not include them and they are not built. Assumed: (a) later — after 1.9.3, as
   its own small task (keeps 1.9.2 and 1.9.3 to their approved scope). (b) In 1.9.3. (c) Drop it. — status: answered by the owner 2026-12-07: **in 1.9.4** (the 014
   redesign rebuilds home and the areas; 014 FR-V50 / T683, see the owner round below).
22. **„שתף עותק לבדיקה“ after a damaged database (T634, fresh review R-1, D-79 — medication safety, safer option
   taken).** The kept copy is the whole raw database; with the medication module on it holds the medication tables in
   clear, and the button's purpose is to send it to someone. Assumed: (a) hide the share when the module is on — read
   from the kept copy; a copy that can't be read counts as on (it usually can't, being damaged), and a module turned
   off but still holding medications counts as on too; otherwise the share asks first („בעותק הזה יש את כל הנתונים
   שלך…“). (b) Always offer it, with that warning. — status: answered (a) by the owner 2026-12-07.
23. **What's new after updating to 1.9.2 (T635 release step).** `whats_new_version` still says 1.8.0 (its walking
   item): 1.9.0 showed the one-time „מה זז“ card instead and 1.9.1 kept it (answered (a), 1.9.1 #12). 1.9.2 adds
   optional features (watch workouts, the sleep line) that live behind switches in Settings › „בריאות ושעון“; Movement
   already offers „לחבר את השעון“. Assumed: (a) keep it as the 1.9.x releases did — no What's new dialog; the CHANGELOG
   and Movement's link tell. (b) Bump it to 1.9.2 with two items (watch workouts, item rows) in en + he. — status:
   answered (a) by the owner 2026-12-07.

Note (T634, not a question — later work): the recovery screen restores only from the backup folder. Two ideas the
fresh review raised stay for a later version: R-4 — offer this phone's `restore-safety/` copies when no folder is set
(the screen now says "no backup folder is set" instead); R-5 — a best-effort "recover what can be read" from the kept
copy (open it read-only, export the readable tables to a backup file, offer it first). Not built in 1.9.2.

## 2026-12-06 — v1.9.3 (013): assumed, to confirm

Numbered list (T640 STEP 0, 2026-12-06; the review is `docs/reviews/2026-12-06_013-goldfish-review.md`):
1. **The bubble's name** (spec › Assumed 1). (a) No name of its own — it is „קליל“. (b) Give it a name. — status: answered (a) by the owner 2026-12-07.
2. **Breastfeeding offer numbers** (spec › Assumed 2). (a) Pace ≤ 0.5 kg/week and floor ≥ 1,800 kcal, offered only when
   the current values are not already stricter. (b) Other numbers. — status: answered (a) by the owner 2026-12-07.
3. **Existing-user safety card** (spec › Assumed 3). (a) Once after the update, ✕ hides it for good on this phone (it may
   show once more after a reinstall, A-32). (b) Never for existing users. — status: answered (a) by the owner 2026-12-07.
4. **How an accepted safety offer is undone** (G13-02, A-2; health privacy → the safer option). The profile is not in the
   „שינויים“ journal, and a journal line "safety check: protein 0.8" would reveal the answer. (a) The result screen's
   „בטל“ undoes it at once; afterwards the values are changed in Settings › „היעד שלי“; nothing is labelled „בדיקת בטיחות“.
   (b) Add the profile to the journal (new stored area, bigger change). — status: answered (a) by the owner 2026-12-07.
5. **Where the safety check sits in onboarding** (G13-05, A-5). (a) Right after the profile is saved (before „היום שלי“),
   so an offer changes a real profile. (b) Before the goal step (offers would need a second code path). — status: answered (a) by the owner 2026-12-07.
6. **Way back from „שמירה“ after the pregnancy offer** (G13-11, A-11). (a) Running „בדיקת בטיחות“ again with "none of these"
   offers „חזרה לירידה במשקל“. (b) No way back in 1.9.3 except „בטל“ right away. — status: answered (a) by the owner 2026-12-07.
7. **Fewer bubble places than the spec table** (G13-03/04/13/16/17/18/19, `specs/013-bubble-brand/placement-map.md`):
   no bubble on the Food, Weight and Progress headers, the setup/goal steps, celebrations or food search (each sits next
   to kcal/kg); the empty Food day gets a MEDIUM bubble; „Claude reads“ becomes the empty Claude feed. (a) As mapped.
   (b) Keep the spec's places even near numbers (breaks P16 / SC-B3). — status: answered (a) by the owner 2026-12-07.
8. **Break-mode art** (G13-21, A-21). `companions/30.png` is a suitcase, which reads as "travel". (a) Break uses the
   sleepy mood (draft_12); the suitcase is not shipped. (b) Use the suitcase for Break anyway. — status: answered (a) by the owner 2026-12-07.
9. **Kalil's grammatical gender** (G13-30, A-30). (a) Masculine everywhere: „איך קליל מחשב“ (most strings already say
   „הוא מסביר“, „קליל מתחיל“). (b) Feminine „איך קליל מחשבת“ as in the spec. — status: answered (a) by the owner 2026-12-07.
10. **„מה זה קליל“ and Claude sync** (G13-07, A-7). (a) Say the data stays on the phone and in his backup, "and leaves only
    if you connect Claude yourself". (b) Keep the absolute "stays on your phone". — status: answered (a) by the owner 2026-12-07.
11. **The brand page shows all eight moods in a row** (G13-22, A-22), the one exception to "one bubble per screen".
    (a) Yes, static. (b) One bubble only. — status: answered (a) by the owner 2026-12-07.
12. **The new launcher icon lands with the assets (T641).** tasks.md T641 says to delete the old vector drawables and the
    launcher colour, so `ic_launcher.xml` already points at the bubble mipmaps from T641; T644 adds the splash, the blink,
    the medication glyph wiring and the icon screenshot tests. The blink frame (`icon-foreground-blink.png`) is not
    exported yet — T644 adds it to the script with its overlay. (a) As done. (b) Keep the aperture until T644. — status:
    answered (a) by the owner 2026-12-07.
13. **Medium/high contrast in the brand theme (T642, A-9).** The brand surfaces (cream / night) and the ink primary hold
    at every contrast level; the exact mint container and cream onPrimary are the standard level's. Medium/high keep
    Material's generated pairs, which are stronger for text (tested ≥ standard), but M3's medium container pairs sit at
    ~5:1 (AA) instead of standard's ~8:1. (a) As done. (b) Force the standard container pairs at every level. — status:
    answered (a) by the owner 2026-12-07.
14. **The bubble's size inside its box (T643; rewritten at T652 to what was built — DS-2 / BUG-131 added the outline,
    see #35).** The art keeps the ChatGPT canvas margins, so the bubble itself fills about half of SMALL 40 dp (a
    companion's face is ~16–20 dp). On light surfaces `KalilBubble` now draws the 1 dp ink outline at 12 % from the
    picture's own edge (#35), so the cream bubble stays visible on cream. (a) As built: margins kept, outline drawn.
    (b) Crop the margins in the export script for SMALL/MEDIUM so the bubble looks bigger. — status: answered (a) by the owner 2026-12-07.
15. **The cold-start blink (T644, FR-B03, A-14).** Compose repeats the splash (ink, the adaptive icon masked to a 160 dp
    circle, drawn from the same 108 dp mipmaps the platform splash uses) and blinks once: 120 ms open → 120 ms closed →
    120 ms open → 120 ms fade (480 ms). Once per process, launcher intent only; while the start screen is read, a launcher
    start keeps the ink (no cream flash between splash and blink); onboarding and reduce-motion end it at once (the ink
    may show for a few ms, still). The alpha shows its slate icon background in the splash too. (a) As done. (b) No
    blink, the platform splash only. — status: answered (a) by the owner 2026-12-07.
16. **Where a bubble steps back (T645, A-16, A-17, P13).** CRAVING shows beside the countdown only when Claude's ideas
    row sits between it and „נשארו X קק״ל היום“ (without the row the kcal line is within 48 dp → no bubble). CLOSED is
    hidden on the close-day sheet when the medication module is on (its low-intake header). MORNING appears only in
    onboarding; Settings › My day carries FASTING on its title instead (one bubble per screen). Header bubbles (SMALL)
    look small because of the art's margins (see #14). (a) As built. (b) Show them anyway. — status: answered (a) by the owner 2026-12-07.
17. **Early weeks only for plans that start with 1.9.3 (T646, FR-C01, SC-C1, A-1; owner rule "existing profiles get
    identical targets").** The spec assumed his profile is older than 14 days, but his data starts around 2026-11-08, so
    the rule would still have reached into the 21-day window (days 28–34 change the measured trend). Safer option taken:
    `AdaptiveTdee.EARLY_WEEKS_FROM = 2026-12-07` — a plan whose earliest day (profile day / first weigh-in / first
    target week, A-1) is before that date is an existing plan → `planStart` null → exactly the 1.9.2 targets (SC-C1 goldens
    byte-identical). New plans: the first two weeks are dropped only while they still reach into the 21-day window (so
    from day 35 the result equals `planStart` null — the A-1 Merge case never restarts learning). (a) As built.
    (b) Apply the rule to every profile younger than 35 days. — status: answered (a) by the owner 2026-12-07.
18. **Activity rows (T646, FR-C02).** Each radio row now shows the copy.md §3 line („יושבני/ת — עבודה מול מחשב…“) instead
    of the old label + hint; the old `activity_*_hint` strings are removed, the short labels stay for „{level}“ in T648.
    The hint line sits under the four rows. Note: with SEDENTARY and the 1.8.1 floor (max(1,200, BMR)), an owner-like new
    profile (92 kg, 178 cm, 38) starts at the floor (1,850) instead of 1,990; the weekly learning corrects it from day 28.
    (a) As built. (b) Keep the old short label above each example line. —
    status: answered (a) by the owner 2026-12-07.
19. **The safety check's first screen (T647, FR-C03).** „אף אחד מאלה“ is ticked by default ("default none"); ticking an
    answer unticks it and the reverse. Every offer on the next screen starts unticked (D-102: offers, never defaults).
    (a) As built. (b) Nothing ticked at first, „המשך“ disabled until he picks. — status: answered (a) by the owner 2026-12-07.
20. **How offers are accepted (T647, A-2; rewritten at T652 to what was built after DS-13).** Each answer gets a card
    (its words, and its offer as a checkbox); one „המשך“ applies everything ticked at once; „לא עכשיו“ changes nothing.
    The result screen is titled „היעד עודכן ✓“ / "Target updated ✓" and lists what changed as "label: before → after"
    rows („קצב: …“, „מינימום קלוריות ביום: …“, „חלבון: …“; a manual target turned off has its own row), with „בטל“ (back
    to the offers, everything restored) and „המשך“. Nothing is journaled. (a) As built. (b) One screen per answer. —
    status: answered (a) by the owner 2026-12-07.
21. **Breastfeeding while in maintenance, or together with pregnancy (T647, D-91, health → safer).** In „שמירה“ there is no
    deficit, and a floor of 1,800 would lift the target above maintenance, so no pace/floor offer; when both
    „עבור/י לשמירה“ and „התאם/י קצב ורצפה“ are ticked, maintenance wins (the pace/floor part is not applied).
    (a) As built. (b) Apply the floor in maintenance too. — status: answered (a) by the owner 2026-12-07.
22. **Which weight the offers use (T647).** Kidney protein = 0.8 × the latest weigh-in, rounded to 5 g (no weigh-in → the
    words only, no offer); „חזרה לירידה במשקל“ appears only while the goal is below the weight trend (A-11).
    (a) As built. (b) The trend for both. — status: answered (a) by the owner 2026-12-07.
23. **The existing-user card (T647, A-32).** Shown on home when a profile exists and the check was never finished or put
    away on this phone, but only after the „מה זז“ card is done (one card at a time). A restored phone (the restore path
    skips the profile step) sees it too. (a) As built. (b) Only after an in-place update. — status: answered (a) by the owner 2026-12-07.
24. **The onboarding step's place in "step X of Y" (T647, A-5).** No stored step of its own (no new enum value): it shows
    in the profile step's frame. A swipe-away during the check resumes on the goal step (profile already saved);
    „מתחילים עם קליל“ then brings the check again, empty. (a) As built. (b) Count it as its own step (a new stored
    value). — status: answered (a) by the owner 2026-12-07.
25. **„איך זה מחושב?“ in Settings › „היעד שלי“ (T647, A-15).** The button is wired by T648 (its page does not exist yet);
    until then only „בדיקת בטיחות“ shows there. `safety_title` is `safety_check_title` in the app (the backup's safety
    copies already own `safety_title`). (a) As built. — status: answered (a) by the owner 2026-12-07. *T648: now wired and shown
    in Settings › „היעד שלי“ (opens „איך קליל מחשב“ at daily calories).*
26. **„על קליל“ layout (T648, FR-I01, A-6).** More › „על קליל“ opens page 1 „מה זה קליל“ (WELCOME + wordmark + tagline +
    the A-7 text), then two rows „איך קליל מחשב“ and „על המותג“ that open pages 2 and 3, then the existing About content
    unchanged (its own heading „אודות“, version, What's new, crash share, credits, diagnostics). (a) As built. (b) Three
    tabs on one screen. — status: answered (a) by the owner 2026-12-07.
27. **The calc page's extra words (T648, copy.md §2).** copy.md had no section headings, no „למה?“ texts and no sources, so
    T648 added `calc_h_*`, `calc_why_*`, `calc_src_*` and `calc_bmi`, written from `docs/nutrition-method.md` §1–§5 (short
    citations, e.g. „Mifflin 1990; Frankenfield 2005; Jensen 2013 (AHA/ACC/TOS)“; no dietitian claim). (Rewritten at
    T652 to what was built after R-11 / BUG-117 and DS-16.) „בשבועיים הראשונים…“ (`reason_early_weeks`) shows in the
    weekly section **only for a plan started with 1.9.3** (an older plan, like yours, never sees it, because the rule
    does not apply to it); „אחרי שלמד ממך: כ-…“ only once a weekly update really learned (a "not enough data" row alone
    never counts). Before setup the page shows an example person (90 kg, 180 cm, 35, activity „קל“ — the same label as
    onboarding, without its examples — goal 80, 0.5 kg a week), marked „דוגמה“. (a) As built. (b) Reword. — status:
    answered (a) by the owner 2026-12-07.
28. **Where the links sit (T648, FR-I02).** Today: one „איך זה מחושב?“ under the ring and protein line (not while Sick/
    Break rest the targets); Progress › targets: under the „יעדים“ title (opens the weekly learning); Settings › „היעד
    שלי“: beside „בדיקת בטיחות“ (opens daily calories). (a) As built. (b) Other places. — status: answered (a) by the owner 2026-12-07.
29. **F72 B1 "a missing picture logs a masked warning" (T650, qa-flows F72 B1).** A bubble kind is a closed enum whose
    picture is a compile-time `R.drawable` (T643), and T641 checks every density is exported, so an unknown kind or a
    missing picture cannot build; there is no runtime path to log. (a) As built: the case reads "no kind → nothing
    drawn; every kind loads at every density" (`F72BubbleQaTest` F72_B1). (b) Add a runtime guard and a warning anyway.
    — status: answered (a) by the owner 2026-12-07.
30. **QA catalog letters (T650).** The 013 catalog used F1 / S1 and one "G1–G5" line, which the coverage script does not
    read. T650 renamed them (F74 F1 and F76 F1 → U1, F75 S1 → E3, G1…G5 one line each) and added ids for table cells
    without a bullet (F71 G3 G4 B1 M1 E3 I2 R1 U1 · F72 M1 E3 I1 U1 · F73 M1 E2 I1 U1 · F74 B1 M1 E2 E3 E4 I1 R1 ·
    F75 B1 E2 I1 U1 · F76 B1 M1 E2 I1 R1 R2). Nothing was renumbered. (a) As built. (b) Other ids. — status: answered (a) by the owner 2026-12-07.
31. **Accepted safety offers are visible as ordinary targets (T651, fresh review R-8).** The answers are never stored,
    but an accepted offer changes stored values — floor 1,800 with pace 0.5 (breastfeeding), protein 0.8 g × kg
    (kidney), maintenance + its target row (pregnancy). The profile goes to the data repo and into Claude's context,
    where those values look like any target he could set by hand; nothing says why they changed. (a) Keep as is: the
    same values can be set by hand, no answer is stored, and `safety_private` („התשובות לא נשמרות בשום מקום.“) stays
    literally true. (b) Hide those targets from the data repo and Claude (a repo-scope change, like the medication
    module's `BackupScope.REPO`). — status: answered (a) by the owner 2026-12-07.
32. **Secure window beyond the safety check (T651, fresh review R-9).** The safety check's screens now set
    `FLAG_SECURE` while shown (no Recents snapshot, no screenshot) and clear it when they leave. The review noted that
    the medication screens would benefit in the same spirit (D-79), but there it would also block his own screenshots of
    a dose log or visit summary. (a) As built: the safety check only. (b) Also every medication screen. — status:
    answered (a) by the owner 2026-12-07.
33. **What a failed safety write says (T651, fresh review R-14).** A database error while applying or undoing an offer
    now shows „לא הצלחנו לשמור הפעם — שום דבר לא השתנה. אפשר לנסות שוב.“ (new copy key `safety_failed`, copy.md §4) under
    the before → after, and nothing is logged (SC-C4: the check's files never log, so not even the error). (a) As
    built. (b) Log a masked line without the exception text. — status: answered (a) by the owner 2026-12-07.
34. **„לגביך/ייך“ (T651 B, design review DS-6).** The safety question is now „האם משהו מאלה נכון לגביך/ייך?“ (the app's
    slash convention). (a) As built. (b) A genderless rewording („האם אחד מאלה נוגע לך?“). — status: answered (a) by the owner 2026-12-07.
35. **The bubble's outline on light surfaces (T651 B, DS-2).** Drawn in `KalilBubble` (never in the art): the picture's
    own silhouette, 1 dp, brand ink at 12 %, whenever the surface is light (any theme) — so props are outlined too.
    (a) As built. (b) A plain circle around the body only (needs per-picture geometry). — status: answered (a) by the owner 2026-12-07.
36. **The brand page's moods (T651 B, DS-8).** Eight MEDIUM (72 dp) moods in one row that scrolls sideways (A-22's "one
    static row" kept). (a) As built. (b) Two rows of four. — status: answered (a) by the owner 2026-12-07.
37. **The close-day button beside the FAB (T651 B, DS-3).** In Food the footer is narrower at its end (the FAB's 96 dp
    lane) instead of moving below the FAB. (a) As built. (b) Extra bottom space so it scrolls clear only. — status:
    answered (a) by the owner 2026-12-07.
38. **Units on „איך קליל מחשב“ (T651 B, DS-17).** The page now says „קלוריות“ / "calories" after every energy number
    (not „קק״ל“ / "kcal"), like its first line. (a) As built. (b) „קק״ל“ / "kcal". — status: answered (a) by the owner 2026-12-07.

## 2026-12-07 — owner round (1.9.2 + 1.9.3), AskUserQuestion
- 1.9.2 assumptions #1–#23: all confirmed as built (a).
- 1.9.3 assumptions #1–#38: all confirmed as built (a).
- #31 (R-8) accepted safety offers stay visible to Claude and the data repo as ordinary targets: keep as is (a).
- #21 (D12-01) the card → area shared-element transition (D11-13 / FR-H73): **in 1.9.4** (owner's choice; the 014
  redesign rebuilds home and the areas) — to be added to `specs/014-pro-redesign/` at its STEP 0.

## 2026-12-07 — v1.9.4 (014): assumed, to confirm

**Owner answers 2026-12-08 (one round, after beta 1.9.4-beta.118):** #1 four topics (a); #2 ±10 % of the day's own target (a); #3 the last 12 months (a); #4–#65 all accepted as built (a), including #63 (an unconfirmed weigh-in is drawn; the trend still leaves it out until confirmed). #66 stays open for 1.9.5. Anything new from the phone check goes to 1.9.5.
Logged by T660 (STEP 0). #1–#3 are the spec's open assumptions (spec › Clarifications › Assumed #3–#5); #4 comes from
Amendment A-3. #5–#7 are the places where the T660 function table (`specs/014-pro-redesign/screen-map.md` §3, SC-V8)
still finds a 1.9.3 item whose tap count would grow, or that has no named place, after Amendments A-1…A-33; per SC-V8
none is accepted as growth, so (a) is the option that keeps the count and is what the build takes. (The table's other
such rows — the ⚙ gear, the rings legend, the life-mode chip, Progress's first topic and its „עוד“ rows, More › צום,
and the tested accessibility labels — are settled by A-4, A-7, A-8 and A-10 and are not questions.)

1. **Progress topics (spec #3, D-107).** (a) Four topics: קלוריות · משקל · צעדים · חלבון. (b) Five, adding שתייה
   (the water chart also lives in the Water area). — status: assumed (a), to confirm.
2. **"Near target" for calories (spec #4, FR-G07 „ימים ביעד“).** (a) Within ±10 % of that day's own target. (b) At or
   under the day's target (a one-sided band, like steps' "at or above"). — status: assumed (a), to confirm.
3. **The year range (spec #5, FR-G04).** (a) The last 12 calendar months, ending with this month; older days live in the
   full view's table, Food's 📅 list and „כל השקילות“ (the 1.9.3 "All" range is gone). (b) Keep an „הכל“ range beside
   „שנה“ (monthly points since the first entry). — status: assumed (a), to confirm.
4. **Carbs/fat targets (A-3).** Assumed none — Today's ring cluster is calories + protein only; carbs/fat appear as
   grams in the Calories full view, with no target. (a) As built. (b) Add carbs/fat targets later (would need stored
   targets). — status: assumed (a), to confirm.
5. **„צלם לאחר כך“ in Food (F9).** 1.9.3 Food meals have the chip „צלם לאחר כך“ (photo now, details later, D-71; 1 tap).
   FR-V21's "now" meal has „צלם“, „כרגיל · N“ and „+ הוסף“ and does not say what „צלם“ does (A-9 makes Add's „צלם“
   tile the Claude camera). (a) „צלם“ on the now card
   **is** „צלם לאחר כך“ (same capture, `snap_later_cd` as its label; Claude stays on the FAB long-press and in Add), and
   logged / later meals keep the chip in their card menu row. (b) „צלם“ = the Claude camera, and „צלם לאחר כך“ moves
   to the FAB sheet (+1). — status: assumed (a), to confirm. (Related: BUG-089 is reopened — Add food has no
   „צלם לאחר כך“; A-9 does not add it, so closing it needs this answer or a later task.)
6. **„עוד N“ on a meal with more than four items (F15).** 1.9.3 Food shows every item row; an item opens its editor in
    1 tap. FR-V21 folds items 5+ behind „עוד N“: 2 taps for them. (a) Food keeps every item visible (no fold; the per-meal
    line on Today stays the short summary). (b) Fold, and remember the open state per meal for the session (still 2 the
    first time). — status: assumed (a), to confirm.
7. **„איך נקבע היעד“ from the Progress tab (P10, P11).** 1.9.3: Progress › Target tab = 1 tap (its „איך זה מחושב?“ =
   2). 1.9.4 (D-110, A-7): the targets live in the Calories full view; from the Progress tab that is topic קלוריות +
   „⤢“ = 2 (and 3 to „איך זה מחושב?“), because A-7's „עוד“ rows list only „כל השקילות“, „צומות קודמים“ and „אימונים“.
   (From Today the ring opens it in 1, A-15.) (a) Add a fourth „עוד“ row, „איך נקבע היעד“ → `ChartFullDest(CALORIES,
   section = TARGET)` (A-15), on every topic: 1 tap (2 to „איך זה מחושב?“). (b) Accept 2 from the Progress tab (1 from
   Today). — status: assumed (a), to confirm.
8. **The „+“ on Progress and More while Food shows another day (T664, A-18).** The day is shared (`SelectedDay`): if he
   leaves Food on yesterday and opens Progress or More, the „+“ there captures for **today** (A-18), and Food's
   „+“ still captures for the day it shows. (a) As built: Progress and More always mean today (a closed today asks
   first, D-94). (b) Follow the day Food shows. — status: assumed (a), to confirm.
9. **Today's header layout (T665, A-4).** The bubble, the greeting and ⋮ on the title row; beside the bubble, under the
   greeting, one wrapping row: ‹ date › 📅, the visible ⚙ (1 tap), the rings' legend button, the planned-day words,
   the life-mode chip and the week chip — every 1.9.3 tap count kept and the header about as tall as 1.9.3's (home's
   cards stay where the tap tests find them). FR-V12 lists 📅 as action 1; it sits by the date (as 1.9.3). The week
   chip and the legend button go into the hero card with the ring cluster in T666. (a) As built. (b) 📅 and ⚙ as
   header actions (the greeting then wraps on a 360 dp phone). — status: assumed (a), to confirm.
10. **Today's title on another day (T665).** The greeting is today's only (`Greeting.forHour`), so on another day the
    header's title is the date and the subtitle row has ‹ › and the planned words. (a) As built. (b) Title „היום“ /
    the tab name with the date in the subtitle. — status: assumed (a), to confirm.
11. **Food's header gap (T665, FR-V12).** FR-V12 asks 24 dp between Food's header and the day summary; at 24 the
    bubble sat 40 dp from the day's kcal, under the 48 dp rule. (a) 36 dp (the rule wins, the bubble stays). (b) 24 dp
    and no Food header bubble. — status: assumed (a), to confirm.
12. **The hero's TalkBack sentence (T666, A-3).** Kalil stores no carbs or fat target, so the hero reads the calorie
    ring's sentence (`today_ring_cd` / `today_ring_cd_over`) and then „חלבון 85 מתוך 140 גרם“ — the protein sentence
    only when a protein target exists. The Food part's numbers are not repeated there: it keeps the 1.9.3 Food card's
    sentence („אוכל, … פותח אוכל“), the one the SC-H3 tap tests use. (a) As built. (b) One long sentence for the whole
    hero. — status: assumed (a), to confirm.
13. **The hero's height (T666, F15 G2).** Every hero variant (rings, fasting split, kitchen closed) keeps one height at
    normal text so home's cards never jump when the fast starts or ends; the rings hero has some air around the
    cluster. At 200 % text no height is reserved (every variant grows anyway) and the protein ring sits beside the
    calorie ring while its words fit, else under it. (a) As built. (b) Each variant its own height (the cards move
    when a fast starts). — status: assumed (a), to confirm.
14. **The fasting tile on a cut-off kitchen (T667, A-17).** A-17 lists Open → „התחל“ and KitchenClosed → „סיים“, but a
    cut-off kitchen has no fast Kalil can start or end (1.9.3 `FastControls.button` and `FastLog.startEarly`: intermittent
    plans only), so such a button would do nothing. (a) As built: the tile shows „עד 21:00“ and „המטבח פתוח / סגור“ with
    no action; „התחל“ while eating and „סיים“ (with the 1.9.3 confirmation) while fasting, as the 1.9.3 card. (b) Give
    the cut-off a start/end of its own (new behaviour, a later task). — status: assumed (a), to confirm.
15. **Where the fasting tile goes before the Fasting area (T667 → T691).** T691 builds `FastingDest`; until then the
    tile opens Settings › „היום שלי“ (where More › צום goes in 1.9.3). (a) As built, T691 points it at `FastingDest`.
    (b) Open the past fasts sheet meanwhile. — status: assumed (a), to confirm.
16. **The water and movement tiles' words (T667).** The water tile reads „1.3“ over „ליטר מתוך 2.5“ (copy's `water_of`;
    `tile_water_of` alone, „מתוך 2.5“, leaves the litres unsaid); the movement tile shows today's steps „6,240“ over
    „מתוך 8,000“ while steps are on, else the 1.9.3 walking line; TalkBack keeps the 1.9.3 sentences (steps added in
    front when shown). (a) As built. (b) The mockup's „1.3 ל׳“ with a new unit string. — status: assumed (a), to confirm.
17. **The fasting tile on another day (T667, A-21).** No action there; it shows that day's fast from the history
    (length and the D-57 outcome words) or „—“ when none started that day. (a) As built. (b) Hide the tile on other
    days (the weight tile would then change width). — status: assumed (a), to confirm.
18. **The water „+N“ haptic (T667, ux §1 says CONFIRM).** One CONFIRM per save (T663); the 1.9.3 pill plays the light
    `SEGMENT_TICK` and the change bar confirms the save. (a) As built: the tick stays. (b) CONFIRM on the tile.
    — status: assumed (a), to confirm.
19. **The first date on the chart's x-axis (T669).** A date label that would sit closer to the plot's start
    than half a step is left out (it was cut to „10.…“), so the month shows 3 dates + „היום“. (a) As built. (b) Shift
    every label instead (moves the plot; Vico's shiftExtremeLabels broke the tap geometry). — status: assumed (a), to
    confirm.
20. **„איך נקבע היעד“ twice until T675 (T670, A-15/A-36).** The full view (calories, section TARGET) has the target
    cards, and Progress's Target tab still shows them until T675 replaces the tabs; Progress › More gets the row that
    opens the full view at that section. (a) As built. (b) Hide the Target tab now. — status: assumed (a), to confirm.
21. **„הכי נמוך“ counts a fasted day (T670).** FASTED is a real 0 for calories, so the lowest tile can read „0 קק״ל“.
    (a) As built (the summary counts LOGGED + FASTED). (b) The lowest of the eaten days only. — status: owner answered (a)
     2026-12-09.
22. **The Weight area's own ⤢ (T670).** The full view opens from Progress's weight chart and „איך נקבע היעד“; the
    Weight area's chart keeps no ⤢ until T676 rebuilds that area. (a) As built. (b) Wire it now. — status: assumed
    (a), to confirm.
23. **The hero's per-meal line (T672, A-35, copy `hero_meals_left`).** The Food part keeps the 1.9.3 per-meal line
    („בוקר 520 · צהריים —“, the SC-H3 selector) under „אכלת … מתוך …“; the mockup's „3 ארוחות נשארו“ (`hero_meals_left`)
    and a „עוד N“ fold are not added (FR-V20 names the per-meal line). (a) As built. (b) Replace the line with
    „N ארוחות נשארו“ (new plural with the Hebrew two form, A-13; the SC-H3 selector moves). — status: assumed (a), to confirm.
24. **The next step's buttons (T672, ux §1).** The card is ink (dark: mint); „צלם“ and the single-action buttons are
    filled with mint, „כרגיל · N“ and „רשום ארוחת …“ have the 2 dp outline, „משהו אחר“ is a text button — the 1.9.3
    buttons in their 1.9.3 order (the mockup puts „צלם“ first). (a) As built. (b) „צלם“ first at the start side.
    — status: assumed (a), to confirm.
25. **Where the ring lands (T672, A-15).** The RING shared element lands on the „איך נקבע היעד“ heading of the full view
    (the section's first element; the target cards are built per week below it). The ring's TalkBack click label reads
    „איך נקבע היעד“ (`full_how_target`, was „פתח התקדמות“). (a) As built. (b) Land on the first week's card.
    — status: assumed (a), to confirm.
26. **The now card's „צלם“ reads „צלם לאחר כך“ (T673, A-34).** A-34 makes the now meal's „צלם“ the D-71 capture; the
    button shows its own words „צלם לאחר כך“ (`snap_later`, TalkBack `snap_later_cd`), not the mockup's bare „צלם“, so it is
    never mistaken for „צלם ב-Claude“. (a) As built. (b) The short „צלם“ with the same TalkBack label.
    — status: assumed (a), to confirm.
27. **Food's meal headings drop the window range (T673, ux §2).** The rail shows the meal's start time; the heading keeps
    the name only (at 200 % the range was cut, „08:00–09:3“). The windows stay in Settings › My day. (a) As built.
    (b) Keep the range under the name. — status: assumed (a), to confirm.
28. **A later meal keeps its small „+“ (T673, F6).** A tap anywhere on the dashed card opens Add for that meal; the
    „+“ (TalkBack „הוסף לארוחת ערב“) stays as its second way (P8). (a) As built. (b) The card only.
    — status: assumed (a), to confirm.
29. **Food's opening stagger and the day-change slide (T673, ux §2 motion) are left to T683** (transitions map); T673
    builds the now dot's pulse. (a) As built. (b) Build them in T673. — status: assumed (a), to confirm. Built in T683
    (#52).
30. **Add keeps the full meal picker row (T674, ux §3).** The mockup's compact „צהריים ▾“ chip in the header would move
    the meal change and break the 1.9.3 tap counts (T609, F65); the picker row stays under the header, restyled with
    the sheet. (a) As built. (b) The header chip (a tap-count change, needs a decision). — status: assumed (a), to confirm.
31. **The tray keeps its one line `tray_line` (T674, A-13).** „צהריים: נוספו שני פריטים · 600 קק״ל“ — one line, as T609
    reads it; A-13's „שני פריטים“ is the line's Hebrew "two" form, no separate `tray_count`/sum keys. (a) As built.
    (b) Two lines, count and sum. — status: assumed (a), to confirm.
32. **„צלם לאחר כך“ in Add only on today's flow (T674, A-37).** Another day's Add (from Food's 📅) has no chip: the D-71
    capture always lands on today. (a) As built. (b) Show it and snap for today anyway. — status: assumed (a), to confirm.
33. **The Weight topic keeps the three 1.9.3 summary tiles (T675, D-110).** Trend, 7 days and 30 days stay under the
    weight chart (T479 F32_E1 reads them), beside the chart's own readout. (a) As built. (b) Drop them; the readout and
    the Weight full view's tiles carry them. — status: assumed (a), to confirm.
34. **No „חלבון בממוצע“ tile on Progress (T675, plan §4.1).** The mockup's protein-average tile is not in the D-110
    card list; the protein topic's chart readout shows the average. (a) As built. (b) Add the tile under every topic.
    — status: assumed (a), to confirm.
35. **Each Progress topic keeps its own range in memory (T675, A-7).** Weight opens on a month (as 1.9.3 and T669),
    the bar topics on a week; the header's dates follow the topic on screen. Nothing is stored. (a) As built. (b) One
    range for all topics. — status: assumed (a), to confirm.
36. **The weigh-in field opens empty, ± starts from the trend (T676, ux §7).** ux §7 says "pre-filled with the last
    value"; 1.9.3's „שקילה“ opened an empty field (a pre-filled value saved by mistake would be a false weigh-in). The
    ± 0.1 steppers start from the typed value, else the trend. (a) As built. (b) Pre-fill the last weigh-in.
    — status: assumed (a), to confirm.
37. **Water has no bottom pill (T676, ux §6).** His cups (56 dp, water button tone) are the area's actions; a 60 dp
    pill would repeat the first cup. Weight's „שקילה“ is its pill (under the frame's change bar). (a) As built.
    (b) A „+ כוס“ pill for the first cup. — status: assumed (a), to confirm.
38. **The Water header keeps the area's name `area_water` (T676, ux §6).** Hebrew „שתייה“ as ux §6; English "Water"
    (the home tile's word) — the 1.9.3 card title "Drinks" is gone (the header names the area). (a) As built.
    (b) English "Drinks". — status: assumed (a), to confirm.
39. **The fasting area always shows the fast now (T691, D-110).** `FastingDest` reads the plan and the fast log for now
    (its own small view model), not Today's chosen day — Today on yesterday never empties it. Start/end/edit call what
    Today's controls call (not journaled, A-5). (a) As built. (b) Follow Today's day. — status: assumed (a), to confirm.
40. **The week line's words when nothing was shorter (T691, copy `fast_week_line`).** Shorter fasts → „5 צומות מלאים,
    אחד קצר יותר. זה בסדר.“; only full fasts → the count alone („5 צומות מלאים“); no fasts → no line (no new string).
    The card's heading reuses `readout_range_week` („7 הימים האחרונים“, no new key). (a) As built. (b) A new line for
    "all full" (new copy). — status: assumed (a), to confirm.
41. **„במסך הנעילה“ shows the phone's own switch (T691, ux §9).** There is no Kalil setting for the ongoing fast
    notification (no new DataStore key, brief); the row shows whether the `fasting_live` channel is on and opens its
    system page (the 010 FR-L32 hand-off). The line under it reuses the channel's name „צום פעיל“. (a) As built.
    (b) A Kalil switch (a new stored setting). — status: assumed (a), to confirm.
42. **The ring's two times (T691, ux §9).** Eating: „התחיל 12:00“ / „מסתיים 20:00“ (the window, plain text); fasting with
    a running fast: its start and end as buttons (DR-33 edit, as Today's hero). The existing `fasting_started` /
    `fasting_ends` words, no new „נפתח/נסגר“ keys. The FR-035 floor note („the fast is off for today“) shows under the
    ring while Today is on today. (a) As built. (b) „נפתח“ / „נסגר“ labels (new copy). — status: assumed (a), to confirm.
43. **The watch link keeps its 1.9.3 words (T677, ux §8).** copy.md's `move_connect_watch` „חבר את השעון (דקה)“ would
    replace `movement_connect_watch` „לחבר את השעון“ (012 FR-W02, read by T624 and the Settings switch's flow); the
    link, its ✕ and its permission flow are unchanged, so its words stay. `move_from_watch` = the existing
    `workout_from_watch` „מהשעון“. (a) As built. (b) The new words (copy only). — status: assumed (a), to confirm.
44. **English "A 18-minute walk" (T677, copy `move_suggest`).** copy.md's English is "A %d-minute walk", so 8, 11, 18 and
    80–89 read "A 8-/18-minute walk" (not "An"). Hebrew is right. (a) As built (copy word for word). (b) "Walk for %d
    minutes" (a copy change). — status: **fixed at T678 (b)**: the English reads "Walk for 1 minute" / "Walk for %d
    minutes" (copy.md updated; Hebrew unchanged; goldens `area_movement_en_*` re-recorded).
45. **Movement shows no ring or chart with steps off (T677, ux §8).** Without steps there is no number to draw: the
    1.9.3 „חבר צעדים מהטלפון“ link stays, then the workouts and „+ אימון“. At or past the goal the ring is full and no
    line or suggestion shows. (a) As built. (b) An empty ring with the link. — status: assumed (a), to confirm.
46. **More's backup row when the last backup was before today's date but within the day (T678, copy `backup_last`).**
    copy.md has only „היום ב-%s“; a backup from 22:00 yesterday is neither stale nor "today", so the row shows the
    phone's short date and time („6.11.26, 22:00“). (a) As built. (b) A new „אתמול ב-%s“ string. — status: assumed (a),
    to confirm.
47. **Close-day ✓ rows show the meal's name only (T679, ux §11).** The mockup's „נשנוש • כרגיל“ second word has no
    stored source for logged meals; a meal answered „לא אכלתי“ reads „נשנוש · לא אכלת“ (existing strings). The sheet's
    button in Hebrew now reads „לסגור את היום“ (copy.md `close_button`, D8-08 same words as its heading) on the existing
    key `close_day_close`; „היום נסגר ✓“ is the new `close_done`. (a) As built. (b) Size words on the ✓ rows (needs a
    reading of the entry's size). — status: assumed (a), to confirm.
48. **The empty Food page sits after the meals, and its days (T680, FR-V41, ux §12).** The mockup draws the page
    alone; Food keeps every meal row above it so every 1.9.3 tap (per-meal „+“, „כמו אתמול“, the now card) keeps its
    count (SC-H3/SC-V8), and the page replaces the MEDIUM `empty_bubble` there. It shows on today and on an earlier
    empty day (an earlier day is over → the evening page with „הערכה גסה“); none on a day ahead, a closed day or a day
    with a state (fasted, sick). „צלם ארוחה“ = the D-71 „צלם לאחר כך“ capture (A-34). Only Food has the page (Today's
    hero is never blank). The charts' first week = fewer than 7 days from the first day with data in view → no
    average in the readout or the full view's tile. (a) As built. (b) The page alone, the meals under a „ארוחות“
    fold. — status: assumed (a), to confirm.
49. **Claude data chips (T681, FR-V42).** A chip is a `cardJson` progress/table row whose label names an area (calories
    and protein → Food's colours, P17; water; weight/trend; steps/workouts; fasting) and whose value has a number —
    at most three, in the card's order; the card's own rows stay under them (their goals are not lost). The filter
    chips reuse `feed_filter_*` (the same words as copy's `claude_filter_*`). „Typing“ shows while a pull runs (the
    app has no live stream from Claude). The stale line „מבוסס על נתונים מ-%s“ (ux §13, not in copy.md's table) is
    the Accept rule (`CorrectionStaleness`) on open corrections, with `basedOn` or the arrival time. Not connected: the
    banner stays and the large THINKING page gains „חבר את Claude (2 דקות)“ (both → Settings › Claude). (a) As built.
    (b) Chips replace the rows they show. — status: assumed (a), to confirm.
50. **The tile → area container's timing (T683, FR-V50 "500 ms").** The container grows on the design-system token for
    shared elements, `spatial.slow` (spring 0.8 / 200, ~500 ms to the eye; design-system §C), and the area's content
    fades in from 250 ms for 250 ms (ux §14). (a) As built. (b) An exact 500 ms tween. — status: assumed (a), to confirm.
51. **Today's medication card keeps its fade (T683, FR-V50 "the med card → its route").** The card opens Settings ›
    התרופה שלי (1.9.3, 1 tap, kept), which has no area hero to grow into, so it keeps the tab fade-through; More's
    „התרופה שלי“ tile grows into the medication place (`AREA_MED`). Today's tiles and More's tiles have their own keys
    (`@more`), so a tab switch never pairs them. (a) As built. (b) The card opens the medication place (a tap-path
    change). — status: assumed (a), to confirm.
52. **Entrances (T683, ux §1 "Cards enter", ux §2 "Opening", question #29).** Today's cards (hero, next step,
    spotlight, tiles, medication card) and Food's meals rise 14 dp and fade in, 40 ms apart with the delay capped at the
    sixth (`staggerDelay`), on the first open of each tab in the session (memory and instance state only); only what is
    on screen in the first frame enters. A Food day change slides the day's content 24 dp in from the swipe's side and
    fades it in (300 ms). Reduce motion: none of it. (a) As built. (b) Every open of the tab. — status: assumed (a),
    to confirm.
53. **The walk's "seen" (T692, FR-V51 "offered once").** The walk stores nothing of its own. From „מה זז“ its end
    (any step's „הבנתי“, or back) is the card's 1.9.0 „הבנתי“ (`WhatMovedSource.done`, DeviceLocalStore). From What's
    new 1.9.4 „להראות לך איפה הכל?“ ends the notes exactly as „הבנתי“ does (the existing `whats_new_seen`), so it is
    offered once with no new key; Settings › About's What's new has no offer. (a) As built. (b) A separate "walk seen"
    flag (a new stored key). — status: assumed (a), to confirm.
54. **The walk's buttons and words (T692, A-11 vs ux §15).** A-11 binds the 1.9.0 words: each card shows
    „טיפ N מתוך 3“ + `coach_1…3`, „הבא“ (`coach_next_tip`) and „הבנתי“ (`coach_done`) as the end button on every step
    (ux's „סיום“); step 1's words („הקש על כרטיס…“) sit at the Food part, as A-11 places them. Only `whats_new_walk`
    and `walk_demo_bar` are new strings; `walk_step_*`, `walk_next/done`, `walk_step_cd` are not added. (a) As built.
    (b) The ux §15 step words (`walk_step_*`) — needs A-11 lifted. — status: assumed (a), to confirm.
55. **The walk and TalkBack (T692, FR-V51 "focus moves to its anchor").** While the walk shows it is modal: the frame
    under it leaves the accessibility tree; the card is a polite live region read as one line („טיפ 1 מתוך 3: …“),
    and the next node is the anchor itself (a node over the Food part / the „אוכל“ item with its own name); input focus
    goes to „הבא“. Compose cannot move TalkBack's focus by code, so this is the nearest form. (a) As built. (b) Leave
    the frame readable under the walk. — status: assumed (a), to confirm.
56. **The water glass's colours (T684, BUG-149, SC-V2).** The words over the water were 2:1 (dark) and 3.3:1 (light).
    The glass's water is now the water `button` role (light: the darker `#1A63AD`, not the accent `#1D6FC2`; dark: the
    accent, unchanged) and the words on it `onButton` (white / ink); above the water they stay `onSurface`, drawn as
    two copies with the water's copy clipped to the wave. (a) As built. (b) Keep the accent water and put the words on a
    small backing pill instead. — status: assumed (a), to confirm.
57. **The chosen chart range (T684, BUG-150, WCAG 1.4.11).** The selected Week / Month / 3 months / Year button is now
    ink (light) / mint (dark) with its label in `onPrimary`, like Progress's topic pill; it was a 1.1:1 mint tint.
    (a) As built. (b) Keep the tint and bring back M3's check icon (the labels then shrink or wrap at 100 %).
    — status: assumed (a), to confirm.
58. **BUG-145: F20 F05_G1 vs the empty Food day's „צלם ארוחה“ (T687).** The 1.3 check "no Snap a meal" guards the
    logging sheet (no in-app photo/text AI, D-52); the empty day's „צלם ארוחה“ is the D-71 photo-for-later capture
    (FR-V41/T680, A-24). (a) As built: the check skips only the empty-day page's node (still covers the sheet and the
    rest of the screen) and the case runs on a fixed clock in all three bands. (b) Rename the empty page's button
    (e.g. „צלם לאחר כך“) so the unscoped check holds — copy.md change. — status: assumed (a), to confirm.
59. **Older view-model tests that close their database without stopping their view models (T687).** The BUG-155 shape
    (a view model's Room read outliving `TestDb.close`, failing the next test in the fork) still exists in about 30 older
    view-model tests (e.g. `EditEntryViewModelTest`, `ClaudeMealViewModelTest`, `SetupViewModelTest`); none failed in
    T687's stress rounds or full runs. (a) Leave them; fix one the first time it fails, with its stack. (b) Register and
    stop every hand-built view model in all of them now (test-only, a sweep across ~30 files). — status: assumed (a),
    to confirm.
60. **The chart's selection in the full view (T688, review L4, FR-G07 "with the same range and selection").** The ⤢
    opens the full view with the card's range; a day selected on the card is not carried over (the route has topic,
    range and section only). (a) As built: the full view opens on the range's summary; its table lists every day. (b)
    Carry the selected day in the route and open the full view with it selected (a route field, no stored data). —
    status: assumed (a), to confirm.
61. **Ponytail items left for later (T688, PT-02, PT-03, PT-04, PT-07; drift D14-05).** Each changes shared UI or the
    chart's drawing with no device here to measure: PT-02 Water area and the „+ › שתייה“ sheet share one body; PT-03 the
    tile's line reuses `WeekSparkline` (that one has a heading, dots and runs right→left in Hebrew — the tile is LTR, R-02,
    so the merge changes looks and goldens); PT-04 the chart model built once, the bars grown by an `ExtraStore` fraction
    and the line by a clip reveal (A-12's route, FR-G08's 1,000 ms line); PT-07 one small view model for the „+“ on
    Progress and More instead of a second `TodayViewModel`. (a) As built: leave them for 1.9.5 with a device run (T685's
    manual steps). (b) Do them in 1.9.4 before the release. — status: assumed (a), to confirm.
62. **The weight chart's goal line (T688, drift D14-09, FR-G03 "a goal line where there is a goal").** The Weight chart
    draws the goal line only when the goal is within 5 kg of the weights it plots (`GOAL_NEAR`), so a far goal does not
    squash the trend into a flat line. (a) As built. (b) Always draw it (the axis stretches to the goal). — status:
    assumed (a), to confirm.
63. **O-2: an unconfirmed weigh-in on the chart (BUG-174, acceptance O-2).** The owner's 120.0 (5.12) is 3 kg off the
    trend and was not typed in the dialog, so it waits for his OK: the trend leaves it out (today's trend 117.36 → the
    „117.4“ of his screenshot) and 1.9.3 did not draw it at all. (a) As built: the chart draws every stored weigh-in —
    this one too, at the value logged, a solid dot like the others; the trend and the target are unchanged, and
    Progress still asks him to confirm it. (b) Draw an unconfirmed
    one hollow (ring only) until he confirms it. — status: assumed (a), to confirm.
64. **O-1: which cards follow the 60 % rule (BUG-173).** (a) As built: every card with words and one button in a row —
    the Food part, the next step, the area cards, Food's meal header („העתק להיום“ broke „Breakfas/t“) and its
    not-logged line, the change rows — through one `WordsAndAction` layout; the ≥ 150 % layouts are unchanged.
    (b) Only the two cards named in O-1. — status: assumed (a), to confirm.
65. **O-2: the month range and 8.11 (BUG-174).** „חודש“ is the last 30 days (9.11–8.12), so the 117.0 of 8.11 sits one
    day before it; the week and month show 120.0 and 117.5, „3 חודשים“ and the full view's table all three. (a) As
    built. (b) Make the month 31 days. — status: assumed (a), to confirm.

66. **For 1.9.5 (found during O-2, not fixed now — owner 2026-12-08: only O-1/O-2 in 1.9.4).** At 200 % in Hebrew the
    weight readout's second line wraps inside the change („… • −1.6“ / „ק״ג ב-30 יום“): readable, but the number and its
    unit sit on two lines (golden `area_weight_light_he_200pct`). (a) Leave as is. (b) In 1.9.5 keep each part of the
    line whole (a no-break space between number and unit, or one part per line at large text). — status: fixed in 1.9.5 (BUG-203).

## 2026-12-08 — v1.9.5 fix pass: assumed, answered by the owner (all (a))

1. **BUG-178: the recovery screen when no backup in the folder is ours.** The one-tap restore now takes this install's
   newest file, else this app's, and another app's (e.g. `app.kalil.beta`) only when the folder holds none of ours. The
   recovery screen does not name the file it restores, so that last fallback is silent. (a) As built: keep the fallback
   (one tap still restores something; Replace keeps a pre-restore safety copy). (b) Add a label „גיבוי של אפליקציה
   אחרת“ under the button in that case. (c) No one-tap restore from another app's file; only Settings › Restore. —
   status: answered (a) by the owner 2026-12-08.
2. **BUG-183: a meal reminder tapped on a later day.** „כמו אתמול“ / the favorite on a reminder posted for an earlier
   logical day now writes nothing and takes the reminder away. (a) As built (never logs onto a day other than the
   reminder's). (b) Log it on the reminder's own day instead. — status: answered (a) by the owner 2026-12-08.
3. **BUG-182: the close-day tap needs Kalil's token.** The question's tap now carries Kalil's internal token; a question
   already in the shade from before 1.9.5 has none, so its tap opens Kalil without the sheet (once; the next evening's
   question has it). (a) As built. (b) Also trust a token-less tap when its day is a real date. — status: answered (a) by the owner 2026-12-08.
4. **BUG-186: where the „ימים עם רישום“ bars start.** They now start at the week of the first data day — the same day
   the chip already counts from (G8-20: the profile's creation or the first logged day, whichever is first), so no 0
   bars for the time before Kalil had data; a week after it with nothing logged still shows 0 (a real gap). At large
   text (> 115 %) every other date is shown, counted back from this week. (a) As built. (b) Start at the first
   *logged* week even when the profile is older (hides the weeks between install and the first log). — status:
   answered (a) by the owner 2026-12-08.
5. **BUG-197: which first-run card first after a restore.** A finished restore of data from before 1.9 starts the
   first-Today tips and „מה זז“ together. Now one at a time: (a) as built — the tips first (they lead Today's list),
   then „מה זז“, then the safety card. (b) „מה זז“ first, then the tips. — status: answered (a) by the owner 2026-12-08.
6. **BUG-196: „בוצע שינוי“ after a dark-mode / font change — not reproduced.** A recreation (plain, „+night“, font 2.0)
   after a water add, its undo, or a two-item add keeps the bar's own sentence in the Robolectric app test; the bar
   reads everything from the journal. (a) Keep the regression test and close it; reopen with the exact steps if it is
   seen again on the phone (what the bar said before, which change, how the mode was switched). (b) Hold 1.9.5 until
   it is found on the emulator. — status: answered by the cause: the last change was a „צלם לאחר כך“ photo, whose
   sentence had no words (not the recreation); fixed — „נוסף: תמונה“ (BUG-196 verified).
7. **BUG-199: the hero's 244 dp minimum.** It is the fasting split hero's own height (measured at 100 %: the cards
   under the hero sit at 644 dp with the rings, 730 dp with a fast, 590 dp calm, without the minimum). It keeps the
   cards still when the hero switches between rings and a fast (002 US-D3 #2, F15_G2). (a) As built: keep the 244 dp
   (the rings hero keeps ~86 dp of air). (b) The hero fits its content and the cards below move when a fast starts or
   ends (changes US-D3 #2 and F15_G2). (c) Make the fasting split hero shorter in a later design pass, then lower the
   minimum to it. — status: answered (a) by the owner 2026-12-08 (not changed in 1.9.5).
8. **BUG-205: the Windows DataStore rename flake.** Each full `:app` run on this PC fails 1 of 2974 tests, a different
   one each time, on DataStore's own file rename (something on the host holds the new file open; AVG left as is). The
   failed tests pass on a re-run. (a) Keep as is: a full run plus a re-run of what failed counts as green on this PC.
   (b) The owner excludes the Robolectric temp folder from AVG's real-time scan. (c) Run the full suite on CI only.
   — status: answered (a) by the owner 2026-12-08.

## 2026-12-08 — v1.9.6 (015): assumed, to confirm (builder; recommended option taken)

The spec's Assumed #1–#6 (spec › Clarifications), built as written; asked in the one round at the end.

1. **The pace thresholds.** A pace shows after ≥ 6 real weigh-ins in the last 21 days, the first and last ≥ 14 days
   apart; the trend counts as "moving" from −0.1 kg a week. (a) As built. (b) 8 weigh-ins (the research's number).
   (c) 4 weigh-ins. — status: owner answered (a) 2026-12-09.
2. **The date snap.** The estimated date is the Sunday on or after the computed day (the Sun–Sat weeks of D-73).
   (a) As built. (b) No snap (the exact day). (c) The first of the month. — status: owner answered (a) 2026-12-09.
3. **The calorie band.** A light ±10 % band behind the bars on Calories only. (a) As built. (b) Also on protein (90 %
   and up). (c) No band. — status: owner answered (a) 2026-12-09.
4. **The micro-workouts chart.** „תרגילים קצרים“ is a full `KalilChart(MICRO)` with ranges and a full view. (a) As
   built. (b) A text line only („השבוע: 4 תרגילים“). — status: owner answered (a) 2026-12-09.
5. **The pace above 1 % a week.** One neutral line („מותר לאכול קצת יותר…“) when both the last 21 days and the 21
   days before last week are faster than 1 % a week; the date then uses 1 % a week. (a) As built. (b) No line, only
   the capped date. — status: owner answered (b) 2026-12-09 — no line, only the capped date: follow-up after 1.9.6.
6. **The too-fast line in a plan's first weeks.** Shown as in any week (the safer option: it only permits eating
   more, changes nothing). (a) As built. (b) Hidden in the early weeks (`EARLY_WEEKS_DAYS`). — status: owner answered (a)
   2026-12-09 (moot after #5 (b): no too-fast line at all).
7. **Resetting the zoom (STEP 0 G0-22, A-56).** No double-tap: the „הכל“ chip (and its TalkBack action) or a range
   change returns to the whole range, and a tap always selects at once. (a) As built. (b) Also a double-tap. —
   status: owner answered (a) 2026-12-09.
8. **„איך חישבתי“ on the energy tile (G0-23, A-57).** It scrolls to „איך נקבע היעד“ on the same screen, which already
   lists each learned week's burn, with one line on top: „זו הערכה שמסתכלת אחורה. קליל לא משתמש בקלוריות מהשעון.“
   (a) As built. (b) A separate sheet with the last three learned weeks. — status: owner answered (a) 2026-12-09.
9. **The Macrobenchmark baseline (SC-D5, A-47).** The benchmark build is a separate app with no data; a meaningful run
   needs a year of weigh-ins on the reference device. See the build log for what was measured here. (a) The owner
   runs `ops/manual-tests.md` › "QA pass 1.9.6" › performance on the phone. (b) Accept the emulator numbers. —
   status: owner answered (a) 2026-12-09.
10. **Where „איך קליל מחשב“ lands from the pace sheet (T711, FR-D24).** The method page's trend text is 013 copy, locked
    word for word, so the pace got its own section after it: „קצב ותאריך משוער“ (`CalcSection.PACE`, new copy
    `calc_h_pace` / `calc_pace` / `calc_why_pace` / `calc_src_pace`, the text of `nutrition-method.md` §3). (a) As
    built. (b) Land on „קו המגמה“ with no pace section. — status: owner answered (a) 2026-12-09.
11. **When „איך חישבתי“ shows (T711).** Under the date line whenever the pace is known and a date state applies (LOSS
    with a goal): the sheet needs his numbers. Line 2 (the division) only when there is a date. (a) As built. (b) Only
    with a date. — status: owner answered (a) 2026-12-09.
12. **The calorie band is very faint (T716 design review DS-6).** Measured from the goldens: about 1.03:1 against the
    card in light, 1.13:1 in dark (the spec's food container at 60 %). (a) As built (a quiet hint; the legend names it).
    (b) A stronger fill or 1 dp edges. — status: owner answered (a) 2026-12-09.
13. **One far weigh-in widens the weight axis (DS-9, the owner's O-2 picture).** A single weigh-in near 120 sets the top
    tick and the trend runs along the base. (a) As built (every real weigh-in fits on the chart). (b) The axis fits
    the trend and outliers are clipped with a mark. — status: owner answered (a) 2026-12-09.
14. **Partial-day bars at 45 % (DS-7).** About 1.7:1 in light; opacity is their only channel, and the readout and
    TalkBack say "partial". (a) As built. (b) Add an outline to partial bars. — status: owner answered (a) 2026-12-09.

## 2026-12-10 — v1.9.7 (016): assumed, to confirm (builder; recommended option taken)
Spec §8 Assumed #1–#8 plus the builder's STEP 0 choices (A-23…A-37). Asked in ONE round at the end of the build.

1. **The evening notice in quiet hours (Assumed #1, FR-MA51).** (a) It posts silently on the quiet channel (no sound,
   no heads-up). (b) It is dropped inside quiet hours. — status: assumed (a), to confirm.
2. **The follow-up's 22:00 cap (Assumed #2, FR-MA56, A-10).** (a) A fixed 22:00 local time (and never before the
   quiet-hours end). (b) The quiet-hours start instead of 22:00. — status: assumed (a), to confirm.
3. **The daily-pill supply line (Assumed #3).** (a) The area line at 14 days left, no notification. (b) At 7 days. —
   status: assumed (a), to confirm.
4. **The hunger comparison (Assumed #4, A-21).** (a) Against his first Sun–Sat week with ≥ 3 answers. (b) Against the
   module's first week. — status: assumed (a), to confirm.
5. **The More tile ring (Assumed #5).** (a) The small week ring only for a weekly hero. (b) Also 7 dots for a daily
   one. — status: assumed (a), to confirm.
6. **Several curve-eligible medications (Assumed #6).** (a) The first by order, with a chip to switch. (b) Only the
   hero medication. — status: assumed (a), to confirm.
7. **A paired watch (Assumed #7, A-20).** (a) Module notifications stay on the phone (`setLocalOnly`). (b) The watch
   gets the public version „תזכורת מקליל“ only. — status: assumed (a), to confirm.
8. **What's new (Assumed #8, A-2).** (a) No medication line in the global What's new; a one-time line in the area.
   (b) A line in What's new for module users. — status: assumed (a), to confirm.
9. **A weekday change after a mark (A-5, A-23).** (a) The new day starts automatically at the first new-plan due
   after the latest mark + 6 days, stated in the form before saving. (b) The form offers the two next dates to pick
   from. — status: assumed (a) (fewer taps; the architect's A-5), to confirm.
10. **A dose right after a late mark (A-26, medication safety → the safer option).** (a) The DUE hero and the dose
    notification show „הקודמת נרשמה {day} {time}“ and his instructions, and the pill opens the sheet instead of a
    one-tap mark. (b) As the spec before STEP 0 (one tap, no line). — status: assumed (a), to confirm.
11. **Stale notifications (A-25, safety → the safer option).** (a) A dose notification disappears when the dose can
    no longer be marked, and its buttons write nothing after that (they open the area). (b) It stays until swiped.
    — status: assumed (a), to confirm.
12. **Semaglutide's half-life (A-37).** The labels say "about 1 week"; the spec had 165 h. (a) 168 h (the label's
    number). (b) 165 h. — status: assumed (a) (label wins, T720 rule), to confirm.
13. **The emergency number in English (copy §H, A-14).** (a) English says "call your local emergency number"; the
    „חייג 101“ chip only in Hebrew. (b) 101 in both. — status: assumed (a), to confirm.
14. **„נלקח“ on a notification that outlived its dose (A-25, T728; safety → the safer option).** Android does not let
    a notification button open an app screen any more (no "trampolines"), so: (a) nothing is written and a short
    notice says „לא נרשם · אפשר לסמן באזור התרופות“, its tap opens the area. (b) The old dose is written anyway. —
    status: assumed (a), to confirm.
15. **The task date in words (FR-MA59, G-12; T728).** Java's Hebrew month name has no „ב“ („16 דצמבר“). (a) The
    pattern adds it: „יום ד׳, 16 בדצמבר“ as the copy. (b) Leave Java's form. — status: assumed (a) (the copy), to
    confirm.
16. **The supply line for a medication that is neither a pen nor a pill (A-15, T731).** The copy has pen and pill
    lines only. (a) „OTHER“ uses the pill / pack words („נשארו N“, „קניתי חבילה“). (b) A third set („נשארו N מנות“).
    — status: assumed (a), to confirm.
17. **Several counted medications (FR-MA63, T731).** (a) One line per medication that is due, the name first when
    more than one medication is active. (b) Only the hero medication's line. — status: assumed (a), to confirm.
18. **The chart's medication chips (spec Assumed #6, T732).** (a) A chip for every active scheduled medication that has
    something to show, the curve-eligible ones first (a daily pill gets its weight-by-dose view too). (b) Chips only
    between curve-eligible medications. — status: assumed (a), to confirm.
19. **The level hint (plan §2.1, T732).** (a) It shows for a weekly injection with no listed ingredient **or** no mg
    in today's dose (both are needed for a curve), once, until „הבנתי“ (kept on this phone only, cleared with the
    module's data). (b) Only when the ingredient is missing. — status: assumed (a), to confirm.
20. **The level axis (FR-MA72, T732).** „0 to the next whole mg above the peak, 3 ticks“: (a) the top is rounded up to
    an even number so the middle tick is whole (peak 2.7 → 0 · 2 · 4, as screen 07). (b) The top is the next whole mg
    (2.7 → 0 · 1.5 · 3). — status: assumed (a), to confirm.
21. **The weight-by-dose labels (FR-MA77, T732).** (a) Up to 8 weeks the time axis has a date every 7 days and „היום“
    at the right (as screen 09); longer spans use Progress's 3-month / year labels. (b) Always the 3-month labels.
    — status: assumed (a), to confirm.
22. **A red-flag symptom from the feel sheet (1.8 FR-RX34, T733; safety → the safer option).** The hard-day help already
    ends with the full help card. (a) As in 1.8, a severe stomach pain (or two days of diarrhoea / vomiting) still opens
    the help card by itself, once per trigger, over the feel sheet. (b) No self-opening: the card at the end of the help
    is enough. — status: assumed (a), to confirm.
23. **Today's protein and water in the hard-day help (FR-MA86, T733).** (a) Each number shows only when it has a goal
    (a protein target, a water goal), as one line „חלבון היום 46 / 120 ג׳“ with a bar in Progress's data colour. (b)
    Always show both, „46 ג׳“ alone without a goal. — status: assumed (a), to confirm.
24. **„האזור התחדש“ (A-2, assumed #8, T733).** (a) It shows once to anyone who had seen the 1.8 intro before 1.9.7,
    until „הבנתי“ (kept on this phone only); someone who sees the intro in 1.9.7 never gets it. (b) Show it to everyone
    once. — status: assumed (a), to confirm.
25. **The hunger slider before he touches it (FR-MA82, T733).** (a) The thumb rests in the middle, the track stays grey
    and the value reads „—“ (TalkBack: „לא נבחר“); „שמור“ then saves nothing. (b) No thumb until the first touch (not
    possible with the stock slider without a custom control). — status: assumed (a), to confirm.
26. **Tools' own lines that copy §J does not give (FR-MA94, T734a).** (a) As built: History groups by „שבוע 1.11“ with
    one line per dose „יום חמישי 15.10 · 18:04 · בטן ימין · 2.5 mg · נלקח“ (states „נלקח“, „לא נלקח“, „לא סומן“, „עוד
    פתוח“, „נוספת“) and a schedule change as „מ-2.11: כל יום חמישי ב-18:00“; Sites „הבא בסבב: …“, „8 הפעמים
    האחרונות“, „המקומות שבהם אתה מזריק“, „מקום אחד לפחות נשאר פעיל.“; Symptoms one line a day „שבת 7.11 · בחילה (קל)“ (the
    1.8 strength words; T735 fixes the agreement to „(קלה)“);
    Hunger one line a week „שבוע 1.11 · 4 בממוצע · 6 תשובות“. (b) Other words — tell me which. — status: assumed (a),
    to confirm.
27. **Hunger in Tools (FR-MA94 row 4, T734a).** (a) A plain list of weekly averages, newest first (no chart; the area's
    hunger line keeps the comparison). (b) A small weekly chart. — status: assumed (a), to confirm.
28. **A symptom on a past day (FR-MA94 row 3, T734a).** (a) Tapping a day in Symptoms opens that day: change the
    strength, remove (journaled, undo in the bar), or add one for that day; a past day never opens the help card by
    itself. (b) Past days are read only. — status: assumed (a), to confirm.
29. **„התרופות שלי“ (FR-MA94 row 7, T734b).** (a) As built: one card per active medication — name, form · schedule,
    the dose as prescribed, the instructions, the dose count line — with „ערוך“, „ספירת מנות“ and „סיום טיפול“, and ↑ ↓
    to change the order (when there are two or more); „הוסף תרופה“ under them; then „הסתיימו“ with each ended one and
    its date. Ending asks „לסיים את {name}? הרשומות נשמרות.“ and the change bar can undo it. (b) A different layout —
    tell me which. — status: assumed (a), to confirm.
30. **„תזכורות“ (FR-MA94 row 8, T734b).** (a) Per medication with a set time: „תזכורת בשעת המנה“ (switch), „בשעה
    18:00“ with „שנה“ (opens the form — the time is the schedule, A-5), and for a weekly one „הודעה בערב שלפני“ (switch)
    with its time (a tap picks it); then the follow-up rule in one line. A medication without a set time says „אין שעה
    קבועה — אין תזכורת.“; a daily one has no evening notice (FR-MA51). (b) Change the dose time right here, without
    the form. — status: assumed (a), to confirm.
31. **Changing a medical task (FR-MA94 row 5, gaps G-13, T734b).** (a) Tap the task: its editor opens filled in
    („שינוי · {kind}“), „שמור“ keeps the same task, „מחק“ deletes it at once and the change bar can undo it. (b) Ask
    „למחוק?“ before deleting. — status: assumed (a), to confirm.
32. **The 3-step form (FR-MA100, T734c).** (a) As built: „שלב 1 מתוך 3“ — name (with the suggestions), form, active
    ingredient; „שלב 2“ — schedule, day, time, start day, „תזכורת בשעת המנה“, „תזכורת בערב שלפני“ with its time; „שלב 3“
    — the dose as prescribed, the mg number (only for an injection with tirzepatide or semaglutide), your instructions,
    the leaflet link, and „ספירת מנות (אם תרצה)“ folded. „המשך“ / „חזרה“ between steps; the edit is one page. Injection
    sites are set in Tools › „מקומות הזרקה“ (no longer in the form). (b) A different split — tell me which. — status:
    assumed (a), to confirm.
33. **A new pen in the form (FR-MA63, T734c).** (a) „כמה מנות בעט / בחבילה?“ typed and „כמה נשארו עכשיו?“ left empty on a
    new medication = a full pen (left = the number per pen). (b) Leave the count empty until he types how many are left.
    — status: assumed (a), to confirm.
34. **The mg number when it no longer applies (FR-MA104, T734c).** (a) The mg field shows only for an injection with a
    listed ingredient; switching to a pill or to „אחר / לא יודע“ saves no mg (the dose text stays; a change of amount
    starts from the next mark, FR-MA106). (b) Keep the mg hidden but saved. — status: assumed (a), to confirm.
35. **After the intro (FR-MA04, T734c).** (a) „הבנתי“ on the intro opens the form when he has no medication yet; „ביטול“
    on the form lands in the area's empty state. (b) Always land in the area first. — status: assumed (a), to confirm.
36. **A dose note from 1.8 (screen-map row 19, T734d).** 1.8 let him add a note to a dose („אחרי ארוחת בוקר“); 016's
    History edit is „נלקח“ / „לא נלקח“ and the time (FR-MA95). (a) As built: an existing note stays in the data and
    shows read only at the end of its History line; no new notes. (b) Let him add or change the note from the History
    edit sheet. — status: assumed (a), to confirm.
37. **„כבה את הליווי“ from the area's ⋮ (FR-MA12, T734d).** (a) As built: the module turns off at once and the area
    shows „הליווי הוסתר — הנתונים נשמרו“ with „בטל“ (the 1.8 Undo, P9); without Undo the area closes when the message ends.
    (b) Close the area at once and show the message on the screen he lands on. — status: assumed (a), to confirm.
38. **„בטל“ when a sixth medication would come back (A-6, review R-3, T736).** A change that brings back a medication
    while 5 are active is refused (nothing is written). (a) As built: the bar and „שינויים“ say „כבר יש 5 תרופות
    פעילות“, and the row opens the medication area. (b) The general „נערך אחרי זה“ line. — status: assumed (a), to
    confirm.
39. **„קניתי עט“ / „יש לי עכשיו“ in the bar (review R-2, T736).** (a) As built: „קניתי עט“ says what the pen added to
    what was left („נוספו 4 מנות · עכשיו 5“); a typed count is a correction and says „יש לי עכשיו 3 מנות“, never „נוספו“.
    (b) Both say „נוספו“. — status: assumed (a), to confirm.
40. **An early mark's line in the mark sheet (A-26, drift D16-01, T736).** (a) As built: a mark two or more days before
    its due (and the dose reminder on) says before „סיום“: „התזכורת של חמישי 10.12 לא תצלצל.“ — the fact only. (b) No
    line (the hero's EARLY state already says it after the mark). — status: assumed (a), to confirm.
41. **The visit summary's signed numbers (design review DS-11, from 1.8).** The weight line reads „(-4.8 ק״ג, -5.1%)“:
    the sign stays with its number, but in Hebrew the „%“ sits outside the left-to-right run, so some renderers show it
    on the other side. (a) Keep as is in 1.9.7 (the summary is 1.8 text, unchanged by 016, and goes to a doctor as
    text/PDF), fix with the next summary change. (b) Fix now (the % inside the run; changes the summary text). —
    status: assumed (a), to confirm.
42. **Small design notes kept as built (design review DS-7, DS-8, DS-12…DS-15, T736).** (a) Kept: the hero's subtitle
    may wrap between its two parts at 200 %; a help line's bullet can end a line; „שנה“ on the reminder row (as in the
    rest of Kalil); „ג׳“ in tight numbers and „גרם“ in sentences; the hunger slider shows its thumb in the middle until
    touched, with „—“ as its value and „לא נבחר“ for TalkBack (FR-MA82: nothing is saved until touched); the dark hero's second pill is the
    outlined style used everywhere. (b) Tell me which to change. — status: assumed (a), to confirm.
43. **Review items deferred as refactors (ponytail PT-01, PT-05, PT-07, PT-08, PT-11, PT-12, T736).** (a) Kept: the
    1.8 dose-state code stays as the tested definition of the F47/F54 cases (T584NightDoseTest, MedModelTest), and
    `editDose` stays for the 1.8 note tests and #36 (b); the rest are refactors with no behaviour change, left for a
    quiet release. (b) Remove them now. — status: assumed (a), to confirm.

## 2026-12-11 — owner round (1.9.7), AskUserQuestion
- 1.9.7 assumptions #1–#43: all confirmed as built (a).
- Asked on their own and confirmed (a): #10 a dose right after a late mark shows „הקודמת נרשמה …“ and his
  instructions, the pill opens the sheet; #12 semaglutide 168 h (the label); #41 the visit summary's „%“ stays as in
  1.8 in 1.9.7, fixed with the next summary change.

## 2026-12-11 — v1.9.8 fix pass (T737): assumed, to confirm (medication safety → the safer option)
44. **„סימנתי שלקחתי“ on an injection (A-38, BUG-208).** (a) As built: it opens the mark sheet with the suggested site
    selected, „סיום“ saves — 2 taps, and the site is always seen. (b) Back to one tap with the suggested site, and the
    bar's „נרשם … · בטן שמאל“ is the only check. — status: **confirmed (a)** by the owner 2026-12-11.
45. **The notification's „נלקח“ (A-38).** (a) As built: one tap, the button names the site („נלקח · בטן ימין“); to use
    another site, tap the notification and mark in the area. (b) No „נלקח“ button on an injection's notification —
    always mark in the area. — status: **confirmed (a)** by the owner 2026-12-11.

## v1.10.0 (2026-12-11)
46. **What's new in 1.10.0.** Since 1.9.6 no release changed `whats_new_version` (#23 (a)), so More › About Kalil ›
    What's new still lists 1.9.5's three lines under the title "What's new in Kalil 1.10.0". (a) Keep as is for 1.10.0;
    a small follow-up can write 1.10.0 notes. (b) Write three 1.10.0 lines now (a dialog once after the update). —
    status: assumed (a), to confirm.

