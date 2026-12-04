# Tasks: launch readiness (010) → v1.8.1

**Input:** [spec.md](./spec.md) (FR-L01…L56), [qa-flows.md](./qa-flows.md), the review
`docs/reviews/2026-12-03_pre-launch-review.md` (K-ids) and its details folder.
**Before T580:**
- The owner answers NC-1…NC-6 (spec › Clarifications, multiple choice, via AskUserQuestion); the answers are
  recorded with the date.
- **STEP 0:** a Goldfish review of spec + tasks, and re-verify every K-id's file:line on current `main` (the review
  was made at b54662e). Findings go into `## Amendments`, which is binding.

**Constitution Check (010, A-23):** I data — schema 5 frozen, backup format and goldens unchanged, the move to
`app.kalil` is a backup → restore (nothing deleted); II/III — pure rules (`SafeTarget`, dose-time rules, the schedule
timeline) in `:core`, test-first; IV — amended to 1.3.0 before T588 (D-91: floor bounds a loss target, never above
maintenance; settable with a warning); III privacy — private-repo check, photo upload off for new installs, crash files
private (amends D-46, D-93); release — the public app is signed only by Actions from the owner's secrets (D-92, amends
D-43/D-44 and D-50 for the `release` channel; local releases stay for the owner's beta only).

**Rules**
- **Schema 5 stays frozen** (`FROZEN_V5_SHA256` green); no backup format change; the backup goldens are
  byte-identical.
- **Regression-first:** each fix starts with a test that fails on 1.8.0 (red line, then green, logged in
  `ops/build-log.md` under "## v1.8.1 (010)").
- **The red line (D-80):** no code parses, compares or suggests a dose. The medication changes are about *when*, never
  *how much*.
- Never touch `alpha-debug.keystore` (D-43), and never commit or print a release key. The owner creates the key
  (`ops/create-signing-key.sh`) and adds the secrets himself.
- One task = one commit with the id; `[skip ci]` subjects; local gate (D-50).

**Order (most harm first, cheapest first within a tier):**
T580 → T581 → T582 → T583 → T584 → T585 → T586 → T587 → T588 → T589 → T590 → T591 → T592 → T593 → T594 → T595 → T596.

- [x] **T580 (FR-L01, K-1, NC-1)** Public channel with a private key.
  - Build config: the `release` channel (`app.kalil`) signed by secrets only, as today. Remove every public link to
    `app.kalil.beta`.
  - Write `ops/install-guide.md` § "Moving from beta to Kalil" (backup → install → restore), and test that path with
    a fixture.
  - The owner creates the key and the secrets; the builder verifies with `apksigner` that the cert ≠ the debug cert
    (SC-L1).
- [x] **T581 (FR-L02, K-3)** One `UPDATE_URL` constant used by `ClaudeMeals` and `SystemIntents.updateKalil`, pointing
  to the public download. Unit test on the constant. Clean up the GitHub releases (REST, with the owner's OK: list
  first, then act).
- [x] **T582 (FR-L10, K-5)** Generic bundled Claude instructions, the golden updated, and a build test that bans
  owner text. Keep the owner's personal prompt outside the repo (tell him where to paste it).
- [x] **T583 (FR-L30, K-4)** Don't arm reminders when notifications can't show, plus a 60 s minimum gap; a fake-clock
  test (SC-L3).
- [x] **T584 (FR-L40, FR-L41, K-2, K-12, NC-4)** Dose times before the day start, and med „אחר כך“ across 04:00.
  `:core` tests first (weekly Thu 01:30, daily 02:00, DST in Asia/Jerusalem and America/New_York).
- [x] **T585 (FR-L42, FR-L43, K-9, K-16)** "Already took today's dose?" on save; „רשום מנה שלקחתי“ when the history
  is empty; a time choice on the Due line and the extra dose. UI tests in Hebrew, per keystroke.
- [x] **T586 (FR-L44, K-10)** Schedule timeline in `doseChangesJson` (check 1.8.0 tolerance first: write the test
  that a 1.8.0 parser reads the new JSON); `VisitSummary` uses the plan in force per day.
- [x] **T587 (FR-L45, FR-L46, K-14, K-15)** Idempotent `taskDone` + notification cancel; the med copy fixes.
- [x] **T588 (FR-L20, FR-L22, K-7, K-19, NC-2)** The floor setting with a warning, the new default, target ≤ TDEE,
  and the adaptive TDEE window and clamp. `:core` test-first with the review's arithmetic examples (SC-L5).
- [x] **T589 (FR-L21, K-8, NC-3)** BMI check on the goal (setup + My goal) and the age note.
- [x] **T590 (FR-L12, K-6)** Private-repo check before sync; fake-server tests for public, private, 404 and 403.
- [x] **T591 (FR-L11, FR-L50, K-26, K-18, NC-5)** Sync copy, PRIVACY.md, photo upload default for new installs
  (stored only for new installs, so the owner's setting is untouched).
- [x] **T592 (FR-L31, FR-L32, K-13, K-27)** Clear future "fired at" on time change; detect the disabled medication
  channel.
- [x] **T593 (FR-L51, FR-L52, K-20, K-28, K-34)** Private crash/DB-copy storage via FileProvider + WAL checkpoint; the
  `MainActivity` internal-action token.
- [x] **T594 (FR-L53, FR-L54, K-21, K-29…K-32)** Input caps, the scheme allow-list, decimal comma, import size and
  formatVersion guard, backup work off the main thread.
- [x] **T595 (FR-L03, FR-L55, FR-L56, K-17, K-38, K-39, K-40, K-42, NC-6)** Docs and repo hygiene; the Gemini leftovers;
  the flaky test; the security reporting channel (owner action); the personal-docs decision applied.
- [x] **T596** *(2026-12-04: gate, reviews, merge (PR #30) and beta 1.8.1-beta.113 done; the public `app.kalil` release is deferred by the owner — run Actions › release when wanted)* Checkpoint + release 1.8.1: full gate twice (SC-L6), QA F53–F57, a fresh-context review after the last
  fix round, the EGM drift report, CHANGELOG (user words only), README, the public APK + SHA, Latest marked.

## Amendments

Source: STEP 0 Goldfish review `docs/reviews/2026-12-03_010-goldfish.md` (K-ids re-verified on 072bd1d: 27 true,
5 moved, 0 wrong; S-1…S-8 verdicts in §2). Accepted in full on 2026-12-03, with the owner rulings below. Binding.

**Owner rulings (2026-12-03):**
- A-1: the public app is built and signed on GitHub Actions by a button the owner presses (`workflow_dispatch`); the
  builder never sees the key and never creates tags. The beta/alpha workflows stop publishing (A-2).
- A-7: the owner asked for the most correct rule after research. Architect decision D-91: in LOSS mode
  `target = min(max(raw, floor), maintenance)` — the floor protects nutrition, the maintenance cap guarantees a
  weight-loss target never causes gain. When `floor ≥ maintenance` the target is maintenance and a kind line says so,
  suggests movement (which raises maintenance and opens room for a deficit) and a dietitian/doctor. Same pattern as
  MyFitnessPal/NIH floors (1,200/1,500 are nutrition minimums, not goals). Constitution IV → 1.3.0.

Binding — from `docs/reviews/2026-12-03_010-goldfish.md` (STEP 0, 2026-12-03). Severity: [blocking] must land
before/with the task; [should] lands in the task unless the log gives a reason; [nice] optional.

- **A-1 [blocking] (T580, T596; FR-L01, SC-L1) — the public APK is built and signed only by GitHub Actions.**
  The builder can't sign `app.kalil` locally (no key; proxy blocks uploads and `/actions/secrets`), so D-50's local
  release does not apply to the `release` channel. Path: (1) T580 proves Actions runs on the now-public repo: push the
  010 branch once WITHOUT `[skip ci]` so `ci.yml` runs (read-only); log the run URL and result. If it still fails on
  billing, stop and ask the owner (multiple choice: enable Actions billing at $0 limit / owner builds and signs on his
  computer with the documented `KALIL_CHANNEL=release ./gradlew :app:assembleRelease` + the 4 env vars). (2)
  `release.yml` gains `workflow_dispatch` (main only): it reads `version.properties`, refuses if tag `v<version>`
  exists, then tests, builds, signs, smoke-tests and publishes, and `gh release create --target` creates the tag only
  then (amended in T596 M1: a failed run leaves no tag) — so "tags only by the owner"
  stays true (the owner presses Run workflow; the builder never creates tags). (3) New steps: `apksigner verify
  --print-certs` must NOT contain 3f247ba32b60192f7a4483d46b4be2e2adae3a612fa2ab6011303eb013d11684 (fail the job);
  assets `kalil.apk` (fixed name), `kalil-<v>.apk`, `kalil-<v>.apk.sha256`, mapping; `--latest`; notes = the
  CHANGELOG section for `<v>` (no `--generate-notes`). (4) D-50 is amended by a new decision (A-23): local releases
  remain only for the owner's beta. Evidence: `gh api repos/tomerar/kalil` → `private:false`; last runs 2026-11-30
  failed with 0 steps; `release.yml` lines 1-74; `ops/local-release.md` §4 (415).

- **A-2 [blocking] (T580; FR-L01/L02, R65) — no workflow may publish a debug-signed APK publicly again.** With free
  minutes, `beta-build.yml` (push on `version.properties`, `--latest`, `kalil-beta.apk`) would make the 1.8.1 bump a new
  debug-signed Latest, and `dev-build.yml` publishes `alpha-N` (debug key) on every main push. In T580: remove the
  `push` trigger from `beta-build.yml` (keep `workflow_dispatch`; as built in T596 M3 it uploads an Actions artifact
  only, never a release), and stop `dev-build.yml` from publishing `alpha-*` releases (upload an Actions artifact only). Also make
  `dev-build`'s release-key `dev-N` pre-releases of `app.kalil` artifacts-only (a stranger must not end up on a dev
  versionCode). A test is not possible; T596 checks `GET /releases` shows no new `beta-*`/`alpha-*` after the merge.

- **A-3 [should] (T580; NC-6) — neutral certificate subject before the key exists.** `ops/create-signing-key.sh` uses
  `-dname "CN=Kalil, O=Personal, C=TH"`; the subject is permanent and public in every APK. Change to `CN=Kalil` before
  the owner runs it, and update its last line (it tells him to re-run `dev-build`, which A-2 changes).

- **A-4 [blocking] (T580, T596 order) — owner-action fallback.** Code/workflow work in T580 proceeds without the key.
  T596 publishes the public release only when the owner has run the script and pressed Run workflow. If the secrets
  are missing at T596: merge 1.8.1, give the owner a local beta build as a chat file (D-50) for his own use, do NOT
  update README/SECURITY/downloads to a public link, and log "public launch blocked on owner key". The apksigner check
  (SC-L1) moves from T580 to T596.

- **A-5 [should] (T583; FR-L30, SC-L3) — the guard, the loop's root cause, and the harness.** (1) Per channel:
  `canNotify(context) && channelEnabled(channelId)` where `channelEnabled` = `getNotificationChannel(id)?.importance !=
  IMPORTANCE_NONE` and its group not blocked; on API 29–32 `areNotificationsEnabled()` is the app-level check (no
  POST_NOTIFICATIONS). (2) Only channels with `kind != null` are suppressed; `WIDGET_EDGE`, `PLANNED_ENTRY` and `HELD`
  keep arming. (3) Root cause: when the water post returns false for ANY reason (permission, channel, gate Drop/Hold),
  record the attempt in the ledger so the next nudge follows the intensity spacing; the 60 s minimum gap is a backstop
  per channel (from that channel's last fire), not a global gap. (4) Harness: Robolectric fake clock + `ShadowAlarmManager`;
  loop "next scheduled alarm → set clock → deliver to `AlarmTriggerReceiver`" for 24 h with the water goal behind;
  cases: notifications off (sdk 29 and 33), POST_NOTIFICATIONS denied (sdk 33), water channel importance NONE, a
  life-mode Drop window. Assert ≤ 24 alarms in 24 h total and ≤ 1 per channel per hour.

- **A-6 [should] (T583/T592; FR-L30 "re-arm when permission returns")** — there is no system broadcast for a runtime
  grant. Add: one `recompute()` when the app comes to the foreground and `canNotify`/channel state differs from the last
  recompute (ProcessLifecycle ON_START), after the onboarding permission result, and manifest actions
  `NotificationManager.ACTION_APP_BLOCK_STATE_CHANGED` + `ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED` on the
  existing `AlarmTriggerReceiver` (explicit to the package). Test: deny → 0 water alarms; grant + resume → armed.

- **A-7 [blocking] (T588; FR-L20, SC-L5, Constitution IV) — one precedence rule, and the constitution amended
  first.** Rule: new-profile default `floor = clamp(max(1200, round50(BMR)), …)` and, in LOSS mode, `target =
  min(max(raw, floor), TDEE)`; when `floor ≥ TDEE` the target is maintenance and the kind line shows (FR-L20 text).
  Because this lets the target sit below a stored floor, Constitution IV is amended before T588 (written reason,
  1.2.0 → 1.3.0, "the floor bounds weight-loss targets; at or above maintenance the target is maintenance; the user can
  change it with a warning"), recorded as a decision (A-23). One `:core` function (`SafeTarget.of`) is used by
  `TargetCalculator`, `AdaptiveTdee.safeTarget`, `DayTarget.kcal` and `WeeklyTarget` (today four separate `maxOf(…,
  floor)` at `TargetCalculator.kt:103`, `AdaptiveTdee.kt:96`, `DayTarget.kt:25`, `WeeklyTarget.kt:134`). Settable range
  1,000–3,000 in 50s; below 1,200 a second warning (owner confirms the range with NC-2). Tests: SC-L5 woman (BMR 976.5,
  TDEE 1,172 → floor 1,200, target 1,172, line shown), a 100 kg sedentary man, the owner-like profile with stored 1500
  (unchanged), manual target below TDEE.

- **A-8 [blocking] (T588; FR-L20 vs existing data) — never change a stored floor.** `ProfileEntity.calorieFloorKcal =
  1500` and `TargetInput.calorieFloorKcal = DEFAULT_FLOOR_KCAL` stay as they are (schema 5 frozen; backups
  `encodeDefaults = true`). The new default is computed only when setup creates a new profile; `editExisting` keeps the
  stored value; restore keeps the file's value. Test: a 1.8.0 profile with 1500 + upgrade + My goal save → 1500. Also
  check `MedCareSource.lowIntake` (`:110,:133`) keeps a sane threshold when the floor is user-set (test at floor 1,000
  and 2,000).

- **A-9 [blocking] (T588; FR-L22, Constitution IV) — keep the pace exception.** The ±150 clamp stays symmetric EXCEPT
  where the clamp would make the deficit larger than `plannedDeficit` (the existing `TargetReason.PACE`,
  `AdaptiveTdee.kt:38,95`) — the 1 %/week cap wins. The new rule is only: the two trend points used for `span` are
  real (non-interpolated, non-outlier) weigh-ins ≥ 7 days apart, else `NotEnoughData`. Tests: weigh-ins 1 day apart →
  NotEnoughData; estimate +400 → target rises with reason PACE, not +150.

- **A-10 [should] (T584; FR-L40) — weekly rows from 1.8.0 keep counting.** The fix moves weekly due instants for
  `timeMin < dayStart` by one day, so 1.8.0 answers keyed `dose-<m>-<old logical date>` no longer match a due. Rule:
  a scheduled id (`DoseIds.dueDate != null`) with no matching due, for a med with `timeMin < dayStart`, matches the due
  whose instant is within 24 h of its `takenAt`/id date and is shown as that due (never EXTRA). Daily plans keep the
  same instants and ids (test it). Tests: a 1.8.0 weekly Thu 01:30 history → visit summary counts n/n, no EXTRA.
  *Not built, not needed:* 1.8.0's weekly ids already carried the chosen weekday, so no old id lost its due
  (`ops/questions.md` [T584]).

- **A-11 [blocking] (T585; FR-L42, F53) — "yes" before startDay.** If the due asked about is before `startDay`, the
  same transaction moves `startDay` to that due date, so the answer is a due (not EXTRA); Undo restores both. "Another
  time" accepts only `due − 12 h ≤ t ≤ now`. Test: weekly Mon med added Wed, "yes at 09:00" → summary 1/1, 0 extra.

- **A-12 [blocking] (T586; FR-L44) — the timeline format.** Schedule rows are `{fromDay, schedule, weekday, timeMin}`
  and MUST NOT carry `text` (1.8.0's `DoseChanges.decode` drops text-less rows; a row with text would show as a dose
  change on 1.8.0's summary). On the first schedule change, write two rows: the old plan from `startDay` and the new
  plan from the change day (the plan before the first change is stored nowhere today). `doseTimeline` and every
  re-encode preserve schedule rows. Test with a frozen copy of 1.8.0's `DoseChanges` (as a test fixture): it reads the
  new JSON and returns exactly the dose-text rows. Backup goldens unchanged (the column is a string).

- **A-13 [should] (T584; FR-L41) — a med Later answers its own due.** The snooze record keeps the due id; a Later
  that crosses the day start rings and its „נלקח“ writes that id, not the new day's due. Test: Later at 03:40 on a
  02:00 dose → rings ~04:10, answers yesterday's logical due.

- **A-14 [blocking] (T595; FR-L55, K-39) — Gemini cleanup keeps the backup shape.** `geminiModel` and `aiEnabled` stay
  in `PortableSettings` (written as today, never read — the `trueBlack` precedent); only dead code goes
  (`SystemHandoff.AI_KEY_URL`, `aiKeyPage`, unused strings). Goldens byte-identical.

- **A-15 [should] (T581; FR-L02) — the URL and Latest.** `UPDATE_URL = "https://github.com/tomerar/kalil/releases/latest"`
  (the page: notes + SHA-256), used by `ClaudeApp.openUpdate` and `SystemIntents.updateKalil`; it becomes correct once
  A-1 marks `v1.8.1` Latest. Cleanup: list releases first; after the owner's OK delete every `beta-*` and `alpha-*`
  release (all debug-signed; `GET /releases` shows beta-0.10.0.4…beta-1.1.0.8, alpha-21…31). On the `downloads`
  branch, one new commit removes `kalil-beta.apk` and points README.txt to Releases (normal push, never force).

- **A-16 [should] (T591; FR-L50) — the photo default without flipping anyone.** Read default becomes `false`; a
  one-shot first-start step pins `true` when the key is absent AND `dataRepo != null` (sync already configured =
  existing user); flag in DeviceLocalStore. The beta→app.kalil move lands on a fresh install (key not in
  `PortableSettings`, backup format frozen) → the install guide tells the owner to re-enter the token and turn photo
  sharing back on. Tests: upgrade with sync → true; upgrade without sync → false; fresh → false.

- **A-17 [should] (T580; FR-L01) — the move guide lists what doesn't move.** `ops/install-guide.md` § "Moving from
  beta to Kalil": install next to beta → choose the same backup folder → restore (beta files are listed:
  `RestoreService.scanFolder` scans every app's `kalil-<appId>-latest.json`) → re-grant notifications, exact alarms
  and battery exemption → reconnect GitHub sync (token) and photo sharing → Health Connect grants → re-add widgets →
  check, then uninstall beta. Fixture test: a folder holding only `kalil-app.kalil.beta-latest.json` is found and
  restored by the `app.kalil` build. A last beta build may be labelled "Kalil beta" so the two icons differ [nice].

- **A-18 [should] (T590; FR-L12) — outcomes.** `private == true` → sync; `false` → refuse with the plain-words message;
  404 → "repo not found or the token can't see it"; 401/403 → token problem; network error → normal retry, never
  "public". Only the push paths are gated (restore-from-GitHub reads aren't). Fine-grained tokens always include
  Metadata:read, so the call needs no new permission.

- **A-19 [should] (T591; S-6, FR-L50)** — PRIVACY.md also says the barcode scanner uses Google ML Kit / Play services,
  which may send usage metrics to Google.

- **A-20 [should] (T587; S-5, FR-L46)** — Undo of „סיום טיפול“ re-checks the slot: if a live med holds it, the restored
  med takes the lowest free slot; with 5 active meds the undo keeps it ended and says so. Test: save A → end → save B →
  undo → distinct `notifSlot`.

- **A-21 [should] (T593; FR-L52)** — the token is required only for state-changing actions (`ACTION_OPEN_FEED`'s
  `opened(id)` write, the med-summary flag). Navigation actions (open settings/progress, snap, the launcher shortcut,
  the widget weight dialog) stay open, because 1.8.0's shortcuts/widget PendingIntents don't carry it; shortcuts and
  widgets are re-published at start.

- **A-22 [should] (qa-flows F54, F56; D-48)** — F54 First-time: "a stranger sets 01:30 and reads the card in en and
  he". F56 Edge "exact alarms revoked" applies to API 31–32 only (`SCHEDULE_EXACT_ALARM maxSdk=32`; 33+ uses
  `USE_EXACT_ALARM`).

- **A-23 [should] (before T580) — record the decisions.** Add a short 010 Constitution Check (top of tasks.md) and
  D-91… in `docs/decisions.md`: public channel `app.kalil` signed by Actions only (amends D-43/D-44/D-50); beta frozen
  to the owner; crash reports private + share (amends D-46); the floor rule (with Constitution 1.3.0, A-7).

- **A-24 [should] (T593; FR-L51)** — moving crash reports out of `Download/Kalil` needs a visible "Share crash report"
  in Settings › About (FileProvider, per-URI grant, add only `crash/` to `file_paths.xml`); the `<backup>/logs` copy
  stays (the user's own folder). Old files in `Download/Kalil` are left alone and mentioned in the CHANGELOG.

- **A-25 [nice] (backlog or T593; S-1, S-3, S-4)** — `DatabaseVersionGuard` opens with a no-op `DatabaseErrorHandler`
  (never deletes) and Room gets a callback that keeps the corrupt file aside; exclude `restore-safety/` from Auto Backup
  and keep the newest 3; read `source` once in `FolderBackupWriter.preserveExisting:113`. If not done in 1.8.1, list in
  `ops/questions.md`.

- **A-26 [nice] (backlog; S-8)** — cache `DatabaseVersionGuard.isNewerThanApp` per process (3 Main-thread SQLite opens
  at cold start: `KalilApplication.kt:69`, `MainActivity.kt:124,183`); measure in 011's benchmark.

- **A-27 [should] (T594; FR-L53, K-29)** — besides the cap (keep the existing 100,000-char share cap; add the same to
  the clipboard path `ClaudeClipboard.kt:102`), fix the quadratic scan (`objectAround` stops after the first
  unclosed scan) and run `parseAll` on `Dispatchers.Default`. Test: 100 k crafted text parses in < 200 ms on the JVM.

- **A-28 [should] (T592; FR-L31)** — on `TIME_SET`/`TIMEZONE_CHANGED`, clear every future stamp in the ledger:
  `firedAt`, the water `nudged` time and snooze records with `createdAt > now`; then recompute. Test: clock +2 h, fire,
  clock −2 h → the next water and med alarms ring.

- **A-29 [should] (Rules) — regression-first scope.** Docs/workflow/release tasks (T580 workflow parts, T581 cleanup,
  T595 docs, T596) are exempt from "a test that fails on 1.8.0"; each logs a concrete check instead (grep, REST listing,
  apksigner output).

- **A-30 [should] (T582; FR-L10)** — the generated text says "Reply in the language the user writes in; `name` in that
  language (add `nameEn` when it isn't English)" — no runtime injection, so the `KALIL-INSTRUCTIONS v<sha8>` header
  stays the first line. The ban test covers `Tomer`, `טומר`, `Bangkok`, `tomerar`. The owner's personal skill copy
  (installed in his Claude app from this file, D-52) changes too: tell him before merge.
