# Feature spec: launch readiness (010) → v1.8.1

**Status**: Approved — the owner answered NC-1…NC-6 on 2026-12-03, all (a) (see Clarifications › Answers). The
direction comes from the pre-launch review.
**Release**: v1.8.1 (hotfix line before the public launch) · **No schema change** (schema 5 stays frozen) · **No
backup format change**.

**Input:** [docs/reviews/2026-12-03_pre-launch-review.md](../../docs/reviews/2026-12-03_pre-launch-review.md)
(findings K-1…K-42; evidence per finding in `docs/reviews/2026-12-03_pre-launch-details/`). Every High/Critical
finding was re-verified by an independent reviewer (`…-details/VERIFY.md`).

## Why
Kalil goes public. Until now it had one user, so several things were safe only because that user was the owner:
- The beta APK is signed with a key that is in the public repo.
- The bundled Claude instructions name the owner.
- The calorie floor can't be changed.
- The update button points to a month-old release.

The medication module (1.8.0) also has four schedule bugs, and the water reminder has a battery loop. 1.8.1 fixes
what would hurt a stranger in the first week, with no schema change. The home and undo redesign is 011 (v1.9.0).

## Functional requirements (each traced to review findings)

### L1 Distribution and updates
- **FR-L01 (K-1, NC-1)** The public channel is signed with a **private** release key that lives only in GitHub
  Actions secrets / the owner's offline backup, under a new application id (recommended `app.kalil`, the existing
  `release` channel). `app.kalil.beta` + the public debug key stay for the owner's existing install only, and are
  never linked publicly again. The owner moves his data once: backup in beta → restore in the public app (an
  existing, tested path).
  - SECURITY.md and the install guide explain this (amended: A-1, A-4 — the README only links the latest release; the
    `downloads/` branch is no longer a public path).
  - `ops/create-signing-key.sh` exists. The owner runs it; the builder never sees the key.
  - Before public users exist this costs one restore. After that it would need APK v3 key rotation with the old
    key public, which is not safe.
- **FR-L02 (K-3)** Every in-app "update Kalil" link opens the place that always has the newest public APK (the
  `downloads` page or the Latest release). The stale GitHub releases (`beta-*`, `alpha-*` from November) are
  deleted or marked pre-release, and the newest public release is marked Latest. A test asserts the URL constant.
- **FR-L03 (K-17)** Turn on GitHub private vulnerability reporting (owner action) or change SECURITY.md and the
  issue-template link to a working channel.

### L2 Owner-specific behaviour removed
- **FR-L10 (K-5)** The bundled Claude instructions (`skills/kalil-meal/SKILL.md` → the generated asset) are generic:
  no name and no city or time zone; they answer in the language the user writes in (amended: A-30); meal times come from the share
  timestamp in the user's zone. The owner's personal version can live in his own Claude Project. A build test fails
  if the generated text contains "Tomer", "טומר" or "Bangkok", and the golden file is updated.
- **FR-L11 (K-26)** The sync setup example says `your-name/kalil-data`. The "hourly Claude review" explanation says
  it is an advanced, owner-run scheduled task (link to the guide), and that the sync alone sends nothing to anyone
  else.
- **FR-L12 (K-6)** Before the first push and on each sync, `GET /repos/{repo}`. If `private != true`, refuse, and
  say so in plain words with the next step (make the repo private or pick another). Test with a fake server.

### L3 Health safety for strangers
- **FR-L20 (K-7, NC-2)** The calorie floor is settable in Settings › My goal, with a warning (Constitution IV says
  only the owner can change it, with a warning). The default floor stops being 1,500 for everyone; recommended
  default: the larger of 1,200 kcal and BMR × 1.0, rounded to 50. The weight-loss target never exceeds the estimated
  TDEE (if floor ≥ TDEE, show a kind line: "your target equals your maintenance; talk to a dietitian"). `:core`
  test-first, with the review's examples as tests.
- **FR-L21 (K-8, NC-3)** The goal weight is checked against height: below BMI 18.5, recommended a warning that
  requires one extra confirmation and suggests a professional; never silent. Age < 18: show a kind note.
- **FR-L22 (K-19)** Adaptive TDEE needs at least 7 days between the two trend points, and the target moves at most
  ±150 kcal per weekly update, in both directions.

### L4 Reminders
- **FR-L30 (K-4)** No reminder alarm is armed while notifications can't be shown (`canNotify()` false or the
  channel disabled). Re-arm when permission returns (the existing re-arm triggers). Each reminder channel keeps a
  minimum 60 s gap from that channel's last firing (amended: A-5). A Robolectric test with permission denied asserts ≤ 1 alarm per planner per hour.
- **FR-L31 (K-13)** On `TIME_SET`/`TIMEZONE_CHANGED`, ledger "fired at" values in the future are cleared before the
  re-plan.
- **FR-L32 (K-27)** A disabled `medication` channel is detected, and the medication screen shows how to turn it on.

### L5 Medication fixes (red line unchanged: Kalil never parses or suggests a dose)
- **FR-L40 (K-2)** A dose time earlier than the day start (00:00–03:59) belongs to the **same calendar date the user
  chose** (Thursday 01:30 = the night between Wednesday and Thursday, i.e. calendar Thursday 01:30), and the card
  says "Thursday 01:30". The due window and "נלקח" from Today answer the dose whose due time is nearest, never a
  future one more than 12 h away. Recommended alternative if NC-4 (b): forbid such times in the form. Tests: weekly
  Thursday 01:30; daily 02:00 with a morning "נלקח"; DST nights in Asia/Jerusalem.
- **FR-L41 (K-12)** A medication „אחר כך“ is exempt from the "Later lives only today" rule.
- **FR-L42 (K-9)** Saving a new medication whose due time today (or this week's due day) has passed asks once:
  „כבר לקחת את המנה של <יום>?“ with three answers: yes, at <due time> / yes, at another time (time picker) / not yet.
  "Yes" writes the scheduled answer (`repo.answer`, the deterministic id). When the history is empty, the module
  screen shows „רשום מנה שלקחתי“ (day + time) that answers the scheduled dose. The Due line on Today gets the same
  time choice („עכשיו / בשעה אחרת“) at any time, not only after due + 4 h.
- **FR-L43 (K-16)** „מנה נוספת“ gets a time picker (default now).
- **FR-L44 (K-10)** Changing the weekday, time or schedule after doses exist appends a schedule change (fromDay,
  schedule, weekday, timeMin) to the existing `doseChangesJson` timeline. `VisitSummary` computes past dues with the
  plan that was in force on each day. No schema change; check that 1.8.0's parser ignores unknown fields
  (`ignoreUnknownKeys`), else the new fields go into a new sibling key that 1.8.0 ignores.
- **FR-L45 (K-14)** `taskDone` returns early if the task is already done; marking it done in the app cancels its
  notification.
- **FR-L46 (K-15)** Copy: „שנה“ (start date) → „שינוי תאריך“; „הסתיים“ button → „סיום טיפול“ (+ Undo); „%1$s
  מ%2$s“ → „%1$s של %2$s“. Re-read every med string for verb/noun ambiguity.

### L6 Privacy, security, robustness (small)
- **FR-L50 (K-18)** PRIVACY.md lists meal photos uploaded to GitHub when sync is on. For new installs photo upload is
  **off by default** (recommended NC-5); the owner's existing setting stays.
- **FR-L51 (K-20)** Crash reports and the NewerDataScreen database copy are written to app-private storage and shared
  through FileProvider. The NewerDataScreen copy checkpoints the WAL first (K-34).
- **FR-L52 (K-28)** `MainActivity` acts on internal action extras only from Kalil's own PendingIntents (an unguessable
  token extra stored per install).
- **FR-L53 (K-29, K-30, K-31, K-32)**:
  - Shared and pasted text is capped at 100,000 characters (the end is kept) before parsing (amended: A-27), and macros at sane maxima (protein/carbs/fat ≤ 1,000 g
    per item).
  - `withScheme` allows only http, https and tel.
  - The Claude feed editor accepts a decimal comma.
  - Backup import caps the file size (e.g. 50 MB) and catches a malformed `formatVersion`.
- **FR-L54 (K-21)** Export, back-up-now and import parse and serialize on `Dispatchers.Default`.
- **FR-L55 (K-38, K-39, K-42)**:
  - Docs hygiene: no internal ids in the user-facing CHANGELOG or `downloads/README.txt`.
  - SECURITY.md is accurate about the lock screen.
  - The Open Food Facts User-Agent is `Kalil/<version>`.
  - Gemini leftovers are removed.
  - CLAUDE.md's medication wording is corrected.
- **FR-L56 (K-40)** Fix the flaky `T414DrinksTodayTest › F26_U1` (passes alone, fails in the full run).

### Deferred to 011 (v1.9.0), on purpose
K-11 (Claude-only meal action on Today) and K-24 (welcome screen's primary button) are UX changes to home and
onboarding that 011 redesigns anyway. K-22 (Today recomposition) is solved by 011's plan §4. K-23, K-25 (gendered
Hebrew, L effort), K-35…K-37, K-41 go to the backlog in `ops/questions.md`.

## Success criteria
- **SC-L1** The public APK's certificate is not the committed debug key (`apksigner verify --print-certs`), and the
  in-app update link resolves to that APK.
- **SC-L2** A generated-instructions test proves no owner text.
- **SC-L3** With notifications denied for 24 h (fake clock), ≤ 24 alarms in total.
- **SC-L4** Medication QA F53–F55 pass in seven shapes.
- **SC-L5** A stranger profile (woman, 60, 150 cm, 50 kg, sedentary) gets a target ≤ TDEE and can change the floor.
- **SC-L6** Full gate green twice in a row (no flaky test).

## Clarifications — open questions for the owner (multiple choice; recommended first)
- **NC-1 Public signing:** (a) new private key + public app id `app.kalil`, owner moves his data by backup/restore
  once; (b) keep `app.kalil.beta` + the public key and warn in the README (not recommended: anyone can ship a fake
  update that reads all data).
- **NC-2 Calorie floor:** (a) default max(1,200, BMR) rounded to 50, settable with a warning; (b) keep 1,500, settable
  with a warning; (c) by sex: 1,500 men / 1,200 women, settable.
- **NC-3 Low goal weight:** (a) warn + one extra confirmation below BMI 18.5; (b) block below BMI 18.5; (c) no check.
- **NC-4 Dose times 00:00–03:59:** (a) allowed and shown on the chosen calendar day (FR-L40); (b) not allowed in the
  form ("choose 04:00 or later").
- **NC-5 Photo upload for new users:** (a) off by default, existing users unchanged; (b) on by default as today.
- **NC-6 Personal details in the public repo** (CLAUDE.md, product brief, skills; also in git history): (a) move
  personal context to a private note and neutralise the public docs from now on (history stays); (b) also rewrite
  history (destructive, needs a new clone everywhere); (c) leave as is.

### Answers (2026-12-03, owner, multiple choice — all the recommended option)
- **NC-1 → (a)** new private key + public app id `app.kalil`; the owner moves his data once by backup/restore.
- **NC-2 → (a)** default floor max(1,200, BMR) rounded to 50, settable with a warning; a stored floor never changes
  silently.
- **NC-3 → (a)** below BMI 18.5: a kind warning + one extra confirmation, suggesting a professional.
- **NC-4 → (a)** dose times 00:00–03:59 allowed, shown and rung on the chosen calendar day (FR-L40).
- **NC-5 → (a)** photo upload off by default for new installs; the owner's existing setting unchanged.
- **NC-6 → (a)** move personal context to a private note outside the repo and neutralise the public docs from now on;
  git history stays.
