# Feature Specification: Kalil MVP — Personal Weight-Loss Companion

**Feature Branch**: `001-mvp-core`
**Created**: 2026-11-07
**Status**: Done — shipped in 1.0 (PR #10); amended through 1.3.0.
**Superseded by D-52 (1.3.0)**: food recognition (photo and text) no longer happens in the
app. Gemini, the AI key, in-app photo analysis, "pending" photo entries and the in-app coach
chat are removed. The owner sends the photo or text to his Claude app (skill
`skills/kalil-meal/`), and Kalil imports the returned `kalil` block via Share or clipboard
(`contracts/claude-meal-share.md`). Text below that says "AI analysis", "Gemini" or "coach
chat" is kept as history; the notes marked "D-52" say what holds now.
**Input**: Owner's description: "A personal Android app, only for me. Calorie counting
with photos and AI analysis, reminders (water, meals, weigh-in, movement), weight graph,
AI coach, weekly summary, steps. I have a tendency to gain weight; I lost weight before
with training and organized eating, but now it's harder. My problems: consistency,
snacking/cravings, motivation, basic habits, eating without awareness. Combine AI with
deterministic processes. Data storage is critical — I will delete and reinstall the app
during development. I want APK versions, and I want Claude to have access to my data and
a proper file-based memory, without paying for anything."

Supporting research: [`docs/market-research.md`](../../docs/market-research.md)

## Clarifications

### Session 2026-11-07

- Q: Which training worked before, and how often? → A: Mainly running; also gym
  (weights) — owner has gym access — and home workouts. Target: **3 planned workouts per
  week**. Owner also wants **micro-workouts spread through the day** (e.g., "10
  push-ups now") as an additional option. → US6 extended (scenarios 5–6, FR-053–FR-055).
- Q: Phone model / Android version? → A: **OnePlus 10T** (OxygenOS; launched on
  Android 12, upgradable to newer versions). → minSdk 29 kept; OnePlus battery
  optimization handled explicitly (edge case + FR-024).
- Q: AI provider? → A: **Gemini free tier** to start; provider stays swappable.
  *Superseded by D-52 (1.3.0): no AI provider in the app; recognition runs in the owner's
  Claude app.*
- Q: Use the owner's Claude subscription? → A: Owner has **Claude Max ($100)**. The app
  cannot call Claude with the subscription, so the chosen design is **Gemini (instant, in
  app) + Claude (via the owner's subscription, a scheduled task reading/writing the
  private data repo)**. → new US8 "Claude companion".
- Q: How often does Claude review? → A: **Every hour, 07:00–23:00** (incl. a daily summary
  at 22:00 — moved from 23:00 on 2026-11-08 to stay outside quiet hours). Claude reviews everything — food, water, fasting, workouts, weight — and
  sends notes, alerts, summaries and opinions according to the configured goals.
- Q: Where are Claude's messages delivered? → A: **Only inside Kalil**, as push
  notifications + in-app feed. Priority on UX: accurate information, at the right time,
  in the right structure, summarized precisely.
- Q: Move Claude sync earlier? → A: **Yes, v0.2.0.**
- Q: App language? → A: **English by default**, Hebrew as an option, with proper i18n
  (FR-070, Constitution 1.2.0). UI examples written in Hebrew in the docs are
  illustrative; both languages are required.
- Q: Engineering approach? → A: Senior-level process with project skills and the
  **ponytail** YAGNI plugin (Constitution VII, `CLAUDE.md`).
- Q: Visual design? → A: Mockup canvas (Today EN/HE, review, Claude feed, fasting dark,
  progress, palette) **approved as a starting point**; `docs/design-system.md` is the
  binding source; refinements happen during building with the owner.
- Q: Notification limit? → A: Owner rejected a 6/day cap: notifications are his main
  motivation driver. → **Up to 6 Claude messages per hour**, no daily cap, habit
  reminders uncapped; default intensity "Intense"; Claude adapts when ignored (FR-083,
  FR-086).
- Q: Fasting? → A: Support **both** intermittent fasting windows (e.g., 16:8 with timer)
  and a simple eating cut-off time; each optional. → US4 scenarios 4–6, FR-033–FR-035.
- Note: Max includes monthly API credits per Anthropic's help center; a real-time
  `ClaudeProvider` in the app could later use them — out of scope for MVP.

---

### Session 2026-11-08 (architect review of builder assumptions, `ops/questions.md`)

All builder assumptions from Phase 0–4 are **approved** as written:
- Cloud sessions work on the harness branch; its PR to `main` plays `001-mvp-core` (P0-01).
- versionCode: `base*1000 + n`, dev `n = min(run, 998)`, release `n = 999`; dev builds after
  a tag count as next patch (P0-02) — fixes a downgrade/data-loss risk in the original plan.
- Keystore created in session and delivered to the owner; secrets set by the owner (T010).
- Optional arrays added to backup formatVersion 1 (P0-04); `claude_message` outcome
  columns in schema v1 (P0-05); AI locale = app language (P0-06); onboarding weight =
  first `weight_entry` (P0-07); weight-per-day uniqueness in repository (P0-08).
- Migration and UI-flow tests under Robolectric in `src/test` (P0-09); CI runs JDK 21,
  bytecode targets 17 (T098).
- Color schemes via `material-color-utilities` script (P0-10); detekt 1.23.x (P0-12);
  device time zone, never hard-coded (P0-13).
- Language switch also writes `profile.language` (Review P1+P2); restored language
  auto-apply and immediate backup re-arm deferred (low).
- Deferred to later tasks: AI flag persistence, "proposal ready" notification (US3),
  "same as last time" chip, R8/resource shrinking with a release smoke test (T092 — keep
  priority: APK 81 MB vs 30 MB budget).

### Session 2026-11-08 (Phase 12 questions — `ops/architect-answers-2026-11-08.md`)

- Q: When does the weekly summary run? → A: **Sunday 21:00** (owner), before quiet hours.
- Q: Daily Claude summary at 23:00 falls inside quiet hours (22:30) → A: daily summary at
  **22:00** (or 30 min before quiet-hours start if earlier); the 23:00 run is bookkeeping only.
- Q: Exact staleness of Claude corrections? → A: optional `basedOn.entryUpdatedAt` in outbox
  messages; day files carry each meal's `updatedAt`; time-window rule is the fallback.
- Q: Tombstones? → A: kept forever (no purge). Photo retention default: keep forever.
- Q: R17 owner? → A: monthly maintenance builder session (`ops/monthly-maintenance-prompt.md`).
- Onboarding day-setup + coach-marks, restore safety-copy list, and the S4 review items move
  to 002 Phase 12.5 (T250–T259).

---

## User Scenarios & Testing *(mandatory)*

Stories are ordered by priority. Each is independently testable and shippable as its own
APK release (see Release Mapping at the end).

### User Story 1 — Log food fast and see my day (Priority: P1)

I open the app, see how many calories I have left today, and log what I ate: by photo
(AI estimates, I confirm), by picking a recent/favorite meal, by barcode, or by typing.

**Why this priority**: Tracking is the foundation; without it nothing else has data.
Photo + favorites attack the #1 problem (inconsistency) by making logging nearly free.

**Independent Test**: Install, set a target manually, log 3 meals via photo, favorite and
text. The Today screen shows correct remaining calories and macros.

**Acceptance Scenarios**:

1. **Given** a daily target of 2,000 kcal and nothing logged, **When** I open the app,
   **Then** the Today screen shows 2,000 kcal remaining, water 0, and the next scheduled
   meal.
2. **Given** I take a photo of a plate, **When** the AI returns, **Then** I see the
   detected items, each with portion and kcal, plus a question "Cooked with oil/butter or
   has sauce?", and nothing is saved until I tap Confirm.
3. **Given** I edited an AI estimate (e.g., changed "rice 150 g" to "rice 250 g"),
   **When** I confirm, **Then** the corrected item is saved to my personal food library
   and suggested first next time.
4. **Given** I've logged "Shakshuka + 2 slices bread" before, **When** I open Add Food,
   **Then** it appears in Recents/Favorites and logs in ≤ 2 taps.
5. **Given** no internet or AI quota is exhausted, **When** I take a photo, **Then** the
   photo is kept as a "pending" entry and I can either enter calories manually now or let
   it be analyzed automatically later.
6. **Given** I scan a barcode of a known product, **When** found, **Then** I pick the
   amount and it is logged with the product's nutrition data.

*D-52 (1.3.0)*: scenarios 2, 3 and 5 now run through Claude. I send the photo or a
description to my Claude app (skill `kalil-meal`); it replies with a `kalil` block that I
share (or copy) into Kalil. Kalil validates it, keeps the hidden-fat question (with an
"oil already counted" note when Claude included it, DR-23), and saves nothing until I tap
Confirm. There is no "pending"
entry: without internet I log by favorite, barcode cache or manual entry. Photos that were
pending in ≤ 1.2 became "enter manually" entries with the photo kept (T354).

---

### User Story 2 — My data is never lost (Priority: P1)

I can uninstall, reinstall, update or change phones and always get all my history back.

**Why this priority**: The owner explicitly said this is critical, and he will reinstall
often during development. Losing weeks of history would destroy trust and motivation.

**Independent Test**: Log data on 3 different days, uninstall the app, install the
latest APK, and verify everything (entries, weights, settings except secrets, favorites)
is restored.

**Acceptance Scenarios**:

1. **Given** I have data, **When** any entry is created/edited/deleted, **Then** within
   15 minutes a full backup snapshot is written to my chosen backup folder on the phone.
2. **Given** a fresh install, **When** the app opens for the first time, **Then** it
   offers "Restore from backup folder", "Restore from GitHub" (if configured) and "Start
   fresh" — before onboarding.
3. **Given** I restore from a backup made by an older app version, **When** the restore
   completes, **Then** all data is present and migrated to the current schema.
4. **Given** a new APK version, **When** I install it over the existing app, **Then** it
   installs as an update (no uninstall needed) and all data stays.
5. **Given** I tap "Export everything", **Then** I get a single file with all data I can
   save anywhere.

---

### User Story 3 — Water and basic-habit reminders (Priority: P1)

The app reminds me to drink water and to log meals, and lets me act directly from the
notification.

**Why this priority**: "Basic habits" was explicitly a gap. Water is the simplest habit
and a quick daily win.

**Independent Test**: Set water goal 2.5 L and reminders every 90 min from 08:00–21:00.
Notifications appear on schedule; tapping "+250 ml" in the notification updates the
total without opening the app.

**Acceptance Scenarios**:

1. **Given** water reminders are on, **When** a reminder fires, **Then** the notification
   has "+250 ml" and "+500 ml" actions that log water immediately.
2. **Given** I already reached my water goal, **When** the next reminder time comes,
   **Then** no water reminder is shown.
3. **Given** a meal time (e.g., lunch 13:00) passes with nothing logged within 45 min,
   **When** the check runs, **Then** I get one gentle "Did you eat lunch? Snap it" reminder.
4. **Given** quiet hours 22:30–07:00, **Then** no reminders are shown in that window.
5. **Given** the phone restarts, **Then** all reminders are rescheduled automatically.

---

### User Story 4 — Organized eating and mindful snacking (Priority: P2)

I have a meal schedule I chose. When I log food outside meal times, the app asks a short
question about why, and over time shows me my patterns.

**Why this priority**: Snacking/cravings and eating without awareness were explicitly
named problems; organized eating worked for the owner before.

**Independent Test**: Define 4 meal windows. Log a snack at 22:00. The check-in appears;
after a week of data the Insights screen shows when/why off-schedule eating happens.

**Acceptance Scenarios**:

1. **Given** meal windows Breakfast 08:00–09:30, Lunch 12:30–14:00, Snack 16:30–17:30,
   Dinner 19:00–20:30, **When** I log food at 22:00, **Then** a one-tap check-in asks:
   Hungry / Bored / Stressed / Tired / Social / Craving / Other.
2. **Given** I feel a craving and open "I want to snack", **Then** the app shows my
   remaining calories, suggests a pre-chosen planned snack, and offers a 10-minute
   "wait and drink water" timer, with no guilt messaging.
3. **Given** ≥ 7 days of check-ins, **When** I open Insights, **Then** I see deterministic
   stats (e.g., "62% of off-schedule eating was after 21:00, most often 'Bored'").
4. **Given** an eating cut-off of 21:00 is enabled, **When** it is 20:30, **Then** I get
   one "Kitchen closes in 30 min — anything left to eat?" reminder; food logged after the
   cut-off is marked off-schedule and triggers the check-in.
5. **Given** intermittent fasting 16:8 with eating window 12:00–20:00, **Then** Today shows
   a live fasting/eating timer, I get a notification when the window opens and 30 min
   before it closes, and a food log inside the fast asks "Break the fast now?" before
   saving.
6. **Given** a fast completed, **Then** it is recorded (planned vs actual hours) and counts
   in streaks and Insights; breaking a fast early is recorded neutrally, never shamed.

---

### User Story 5 — Weight trend and adaptive calorie target (Priority: P2)

I weigh myself, see a smoothed trend line instead of noisy daily numbers, and my calorie
target adjusts weekly based on what actually happens to my weight.

**Why this priority**: Motivation suffers from daily fluctuation; static formulas are
often wrong by hundreds of calories. This is MacroFactor's core value, built in.

**Independent Test**: Seed 21 days of intake and weight data in a test; the algorithm
produces the expected TDEE and target within tolerance. In the UI, log weight daily and
see trend + weekly target update.

**Acceptance Scenarios**:

1. **Given** onboarding (sex, age, height, weight, activity level, goal weight, desired
   pace), **Then** an initial target is computed with a standard formula, respecting the
   1%/week pace cap and the calorie floor.
2. **Given** I log weight, **Then** the graph shows daily points and a smoothed trend
   line, plus change over 7 and 30 days based on the trend.
3. **Given** ≥ 14 days with ≥ 10 days of complete logging, **When** the weekly update runs,
   **Then** estimated expenditure is recalculated from intake and trend, the new target is
   shown with a one-line explanation. A cut is limited to −150 kcal per week; a raise is
   not limited, so the deficit never grows beyond the safe pace (`AdaptiveTdee.safeTarget`).
   The calorie floor always holds.
4. **Given** logging was incomplete (< 10 of last 14 days), **Then** the target is NOT
   changed and the app says why.
5. **Given** the trend reaches the goal weight, **Then** the app proposes Maintenance mode:
   target = estimated expenditure, and an alert if the trend rises > 1.5 kg above goal.
6. **Given** a weigh-in reminder (default daily 07:30), **Then** it is shown only if no
   weight was logged that day.

---

### User Story 6 — Workouts and movement (Priority: P2)

I set a weekly workout plan; the app reminds me on workout days, I mark workouts done, and
see streaks. Steps come from the phone automatically.

**Why this priority**: Training was a key part of the owner's past success, and "I trained
today but it doesn't stick" — consistency support is needed.

**Independent Test**: Plan Sun/Tue/Thu workouts. On Tuesday the reminder appears; mark
done; the week view and streak update. Steps for today appear from Health Connect.

**Acceptance Scenarios**:

1. **Given** a weekly plan, **When** a planned workout time arrives, **Then** I get a
   reminder; if I mark it done, no follow-up; if not done by evening, one "Still possible
   — even 15 minutes counts" nudge.
2. **Given** I log a workout (type, duration, optional note), **Then** the weekly
   adherence (e.g., 2/3) and streak of weeks meeting the plan update.
3. **Given** Health Connect permission granted, **Then** today's steps appear on Today and
   a daily step goal can be set with an optional "walk" reminder.
4. **Given** workout calories, **Then** they do NOT get added to the eating budget by
   default (the adaptive TDEE already accounts for activity).
5. **Given** the default plan of 3 workouts/week with types Run, Gym and Home,
   **When** I log a run, **Then** I can enter distance and duration (pace computed);
   gym/home logs need only type, duration and an optional note (no set-by-set logging in
   the MVP).
6. **Given** micro-workouts are enabled (default 3 per day between 10:00 and 19:00),
   **When** a micro-workout prompt fires, **Then** it suggests one small exercise from my
   list (e.g., "10 push-ups", "20 squats", "30 s plank") with "Done" / "Later" / "Skip"
   actions in the notification, and done micro-workouts count toward a daily movement
   tally (they do not replace the 3 planned workouts).

---

### User Story 8 — Claude companion: hourly review, smart messages (Priority: P1)

Every hour from 07:00 to 23:00, Claude (running on the owner's Max subscription as a
scheduled task) reads my latest data from the private data repo, reviews meals and
photos, checks water, fasting, workouts and weight against my goals, and sends me only
the messages that matter now — inside Kalil, as notifications and in a feed.

**Why this priority**: The owner wants Claude as an active, precise coach: right
information, right time, right format. It also corrects the known under-estimation of
photo AI (spec research) at zero extra cost.

**Independent Test**: Log a photo meal at 13:00 → by ~14:05 a Claude correction proposal
(e.g., "Added ~1 tbsp oil: +120 kcal") appears in Kalil; accept with one tap; totals
update. At 22:00 a daily summary notification arrives with a structured card.

**Acceptance Scenarios**:

1. **Given** new data since the last run, **When** the hourly run happens, **Then** Claude
   reviews it and writes zero or more messages to the data repo; **Given** no new data and
   nothing time-relevant, **Then** Claude writes nothing (no noise).
2. **Given** Claude proposes a correction to a logged meal, **Then** Kalil shows it as a
   proposal (old → new, reason) with Accept / Edit / Dismiss; nothing changes without my
   tap (Constitution II). Accepted corrections update my food library.
3. **Given** a message has `deliverAt` in the future (e.g., "before dinner at 18:45"),
   **Then** Kalil delivers the notification at that time, not when synced.
4. **Given** Claude has already pushed the hourly maximum (default 6 per hour,
   configurable 1–10; no daily cap), **Then** further messages that hour are bundled into
   one notification. Habit reminders (water, meals, fasting, workouts, micro-workouts) are
   NOT counted against this limit — they fire whenever their rules say so.
4a. **Given** I ignored 3 Claude notifications in a row, **Then** Claude changes approach
   (shorter, different angle, a concrete one-tap action) instead of repeating itself.
5. **Given** quiet hours, **Then** no Claude notification is shown; messages wait for
   morning or expire per `expiresAt`.
6. **Given** 22:00 (or 30 min before quiet hours start), **Then** a daily summary arrives: a structured card (calories vs
   target, protein, water, fasting, workouts/micro-workouts, steps, weight trend) + 2–3
   sentences: one win, one thing to improve tomorrow, one concrete plan.
7. **Given** the data repo is unreachable or Claude didn't run, **Then** Kalil works
   normally; Settings shows "last Claude review: <time>".
8. **Given** I reply to a Claude message in the feed (quick replies or short text),
   **Then** the reply is pushed to the repo and Claude takes it into account next run.

---

### User Story 7 — In-app AI coach chat and weekly review (Priority: P3)

I can chat with an AI coach that knows my data, get a smart weekly summary, and my data
is mirrored to a private GitHub repo so Claude can analyze it with me and leave
coaching notes that the app shows.

**Why this priority**: High value but depends on stories 1–6 producing data.

**Independent Test**: With 7+ days of data, generate a weekly summary; ask the coach
"What should I eat for dinner?" and get an answer consistent with remaining calories;
enable GitHub sync and see daily files appear in the data repo; edit `coach-notes.md` in
the repo and see the note in the app after sync.

**Acceptance Scenarios**:

1. **Given** Sunday 21:00, **Then** a weekly summary is generated: deterministic numbers
   (avg intake, adherence, weight trend change, water, workouts, steps) plus an AI-written
   narrative of what worked, where it slipped, and one focus for next week.
2. **Given** I ask the coach a question, **Then** the AI receives a compact, deterministic
   context (today's numbers, 14-day stats, goals, recent patterns, coach notes) and must
   never change targets itself; it can only suggest.
3. **Given** GitHub sync is configured with a token limited to the data repo, **Then**
   daily data files and a summary are pushed at least once per day and after the weekly
   summary.
4. **Given** `memory/coach-notes.md` changed in the data repo, **When** the app syncs,
   **Then** the latest notes appear on the Coach screen and are included in the AI context.
5. **Given** AI is unavailable, **Then** the weekly summary still shows all deterministic
   numbers, without the narrative.

*D-52 (1.3.0)*: there is no in-app coach chat and no in-app AI (T355). Talking to the coach
happens in the Claude tab (US8: replies in the feed). The weekly narrative is written by
Claude and arrives as an outbox message with `dedupeKey` `weekly-story-<Monday>`
(`coach/WeeklyStories.kt`); without it the weekly cards are complete on their own. Coach
notes (#4) are pulled from the data repo; the screen that shows them is DR-03 (v1.4).

---

### Edge Cases

- Day boundary: food logged at 00:30 belongs to which day? → configurable "day starts
  at" (default 04:00) so late-night eating counts toward the previous day.
- Timezone change / travel: entries keep their original local date.
- AI returns malformed JSON or nonsense (e.g., 9,000 kcal salad) → reject or flag values
  outside sane bounds per item; ask user to confirm.
- AI recognizes non-food or blurry photo → "Couldn't identify food" with manual entry.
- Duplicate photo submission → idempotency per photo id.
- *D-52*: the three AI cases above now apply to an imported `kalil` block: invalid or
  absurd items are flagged or dropped (`NutritionValidator`), and the same block shared
  twice is recognised by its fingerprint ("already added").
- Backup folder deleted or permission revoked → banner on Today until fixed; app keeps
  working; GitHub/Auto Backup layers still apply.
- Restore conflicts (restore while local data exists) → explicit choice: replace or merge
  by entity id + last-modified time.
- Exact-alarm permission denied → fall back to inexact reminders and show a notice.
- Missing weigh-ins for days → trend interpolates; algorithm requires minimum data.
- Large weight jump (> 2 kg/day) → ask "Typo?" before saving.
- Notification permission denied (Android 13+) → onboarding explains and links to settings.
- OEM battery optimization (OnePlus) kills background work → onboarding requests
  exemption; Settings shows a "reminders reliability" check (last fired vs scheduled).

## Requirements *(mandatory)*

### Functional Requirements

**Logging & Today**
- **FR-001**: The system MUST show a Today screen with: calories eaten/remaining, protein,
  water progress, steps, today's workout status and the next meal window.
- **FR-002**: Users MUST be able to log food by photo, from recents/favorites, by barcode,
  and by free text (e.g., "2 eggs and a slice of bread").
- **FR-003**: Photo and text analysis MUST return structured items (name, portion,
  grams, kcal, protein, carbs, fat, confidence); the user MUST confirm before saving.
- **FR-004**: After AI analysis the system MUST ask about hidden fats (oil/butter/sauce)
  and add the selected amount as separate items.
- **FR-005**: User corrections MUST be stored in a personal food library and preferred
  in future suggestions.
- **FR-006**: Photos MUST be stored locally compressed (≤ 300 KB each) and linked to the
  entry; analysis MUST be retryable when offline/quota-limited.
- *D-52 (1.3.0)*: FR-002…FR-004 and FR-006 now read "by Claude (Share/clipboard import of
  a `kalil` block)" instead of "by photo/text analysis in the app". The structured items,
  the confirm-before-save rule and the hidden-fat question stay. There is no in-app
  analysis to retry; old photos stay linked to their entries.
- **FR-007**: Barcode lookup MUST use a free public food database; unknown products can
  be added manually and saved to the library.
- **FR-008**: Entries MUST be editable and deletable; deletion is soft (recoverable 30
  days).

**Data safety**
- **FR-010**: The system MUST write a full versioned JSON backup to a user-selected folder
  (outside app storage, survives uninstall) after changes (debounced ≤ 15 min) and daily,
  keeping the last 14 daily snapshots.
- **FR-011**: The system MUST support Android Auto Backup for the database and settings
  (excluding secrets).
- **FR-012**: On first launch the system MUST detect available backups and offer restore
  before onboarding.
- **FR-013**: Restore MUST accept every previous backup format version.
- **FR-014**: The system MUST provide manual "Export all" and "Import" actions.
- **FR-015**: Release builds MUST be signed with one permanent key so updates install over
  existing installs.

**Reminders**
- **FR-020**: Configurable reminders for water, meals (only if not logged), weigh-in (only
  if not logged), workouts (planned days) and walking (if step goal not on track).
- **FR-021**: Water notifications MUST include direct "+250 ml / +500 ml" actions.
- **FR-022**: Quiet hours, snooze and per-type on/off MUST be supported.
- **FR-023**: Reminders MUST survive reboot and app update.
- **FR-024**: Onboarding MUST ask for exemption from battery optimization and explain
  OnePlus/OxygenOS background limits, because aggressive battery management can delay or
  kill reminders.

**Habits & behavior**
- **FR-030**: Users MUST define meal windows; food logged outside them triggers a
  one-tap reason check-in (skippable).
- **FR-031**: An "I want to snack" flow MUST show remaining calories, planned snack
  options and a 10-minute delay timer.
- **FR-032**: Insights MUST show deterministic pattern stats (time of day, reasons,
  weekday vs weekend) once ≥ 7 days of data exist.
- **FR-033**: Optional eating cut-off time with a pre-cut-off reminder.
- **FR-034**: Optional intermittent fasting schedule (presets 14:10, 16:8, 18:6, custom)
  with live timer on Today, window open/close notifications, and fast history.
- **FR-035**: Fasting and cut-off MUST be disabled automatically if they would push the
  day's achievable intake below the calorie floor (warn, don't enforce restriction).

**Weight & targets**
- **FR-040**: Users MUST be able to log weight manually; Health Connect weight import is
  optional.
- **FR-041**: The system MUST compute a smoothed weight trend (exponentially weighted).
- **FR-042**: Initial target MUST be computed from a standard BMR formula × activity
  factor minus a deficit, capped at 1% body weight/week and floored at the calorie floor.
- **FR-043**: Weekly adaptive expenditure update MUST follow the rules in plan.md
  (min data, cut at most −150 kcal/week, no upward clamp beyond the safe pace,
  explanation shown).
- **FR-044**: Maintenance mode MUST activate on goal, with a regain alert threshold.
- **FR-045**: The calorie floor (default 1,500 kcal) MUST never be undercut by algorithm
  or AI.

**Workouts & movement**
- **FR-050**: Users MUST be able to define a weekly workout plan and log workouts
  (type, duration, note).
- **FR-051**: Weekly adherence and streaks MUST be shown.
- **FR-052**: Steps MUST be read from Health Connect when permission is granted.
- **FR-053**: Workout types MUST include Run (distance + duration), Gym, Home, Walk and
  Other; default plan = 3 workouts/week.
- **FR-054**: Micro-workouts MUST be configurable (exercise list with reps/seconds,
  prompts per day, time window) and loggable directly from the notification.
- **FR-055**: The Today screen MUST show micro-workouts done today and the weekly
  planned-workout adherence.

**AI & Claude integration**
- **FR-060**: All AI calls MUST go through one provider interface; default provider uses a
  free tier; the API key is entered by the user and stored encrypted.
- **FR-061**: AI usage MUST be rate-limited client-side and fail gracefully.
- **FR-062**: Coach chat MUST receive a deterministic context summary and cannot modify
  targets or data without user confirmation.
- **FR-063**: Weekly summary MUST combine deterministic stats with optional AI narrative.
- **FR-064**: GitHub sync MUST push daily data files (and meal photos if opted in) to a
  private data repo and pull `memory/*` and Claude messages back.
- **FR-065**: The GitHub data repo MUST also be usable as a restore source.
- *D-52 (1.3.0)*: FR-060…FR-062 are retired (no AI provider, no AI key, no coach chat in the
  app). FR-063's narrative comes from Claude's `weekly-story-<Monday>` message.

**Claude companion (US8)**
- **FR-080**: The app MUST push changed data to the data repo within 10 minutes of a
  change (debounced) between 07:00 and 23:00, including compressed meal photos
  (opt-in, default on), so each hourly Claude run sees fresh data.
- **FR-081**: The app MUST pull Claude messages at least every 15 minutes when online and
  immediately on app open.
- **FR-082**: Claude messages follow `contracts/data-repo-layout.md` (types: NUDGE,
  ALERT, CORRECTION, SUMMARY, INSIGHT, QUESTION) with priority, deliverAt, expiresAt and
  optional actions/proposed change.
- **FR-083**: The app MUST enforce delivery rules deterministically: quiet hours, hourly
  push limit (default 6/hour, configurable), de-duplication by `dedupeKey`, expiry,
  bundling. Notifications are a core motivation tool for the owner: the design goal is
  *frequent, timely, action-driving* messages, not minimal ones.
- **FR-086**: Notification intensity setting (Calm / Normal / Intense, default Intense)
  scales reminder frequency and Claude's hourly limit; the app tracks per-message
  outcome (acted / ignored) and exports it so Claude can adapt.
- **FR-084**: A Claude Feed screen MUST list all messages with structured cards and
  quick actions; summaries render as tables/progress bars, not walls of text.
- **FR-085**: The hourly review instructions for Claude MUST live versioned in this repo
  (`ops/claude-review-prompt.md`), and the scheduled task MUST load them each run.

**General**
- **FR-070**: UI MUST default to **English**, with full **Hebrew** support (RTL layout,
  masculine forms) selectable in Settings and via Android per-app language settings;
  every string, plural and unit exists in both languages; numbers/dates formatted per
  locale; metric units. Claude responds in the selected language (Gemini removed, D-52).
- **FR-071**: The app MUST work fully offline except barcode lookup and sync (and the
  Claude app itself).
- **FR-072**: Settings MUST show app version and last successful backup/sync time for
  each layer.

### Key Entities

- **Profile**: sex, birth year, height, activity level, goal weight, pace, calorie floor,
  day-start hour, mode (loss/maintenance).
- **FoodEntry**: date (logical day), time, meal slot, source (photo/favorite/barcode/text/
  manual), items, photo reference, off-schedule reason, AI status (pending/confirmed).
- **FoodItem**: name, grams, kcal, protein, carbs, fat, origin (AI/library/barcode/manual),
  AI confidence.
- **LibraryFood**: the owner's own foods/meals with corrected nutrition, use count,
  favorite flag.
- **WaterEntry**: time, ml.
- **WeightEntry**: date, kg, source.
- **TargetHistory**: week start, estimated expenditure, target kcal, reason text.
- **MealWindow**: name, start, end, days.
- **WorkoutPlan / WorkoutLog**: planned days/time/type; logged type, duration, note.
- **ReminderConfig**: type, schedule, enabled, quiet hours.
- **CheckIn**: time, reason, linked entry.
- **WeeklySummary**: week, deterministic stats, AI narrative.
- **CoachNote**: content pulled from data repo, timestamp.

*D-52*: the AI status and AI confidence fields stay for history and for Claude imports
(see data-model.md › food_entry); nothing new becomes "pending".

All entities carry `id` (UUID), `createdAt`, `updatedAt`, `deletedAt` for merge-safe
backup/restore.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Logging a favorite meal takes ≤ 2 taps; a new photo meal ≤ 20 seconds
  end-to-end (excluding AI latency). *D-52: "photo meal" = photo to Claude → Share back →
  Confirm.*
- **SC-002**: Zero data loss across 20 consecutive uninstall/reinstall cycles in testing.
- **SC-003**: The owner logs food on ≥ 6 of 7 days for 4 consecutive weeks.
- **SC-004**: Water goal met on ≥ 5 of 7 days after the first month.
- **SC-005**: Workout plan adherence ≥ 75% over 4 weeks.
- **SC-006**: Weight trend moves toward goal at 0.25–1% body weight per week, averaged
  over 4 weeks, without going below the calorie floor.
- **SC-007**: All AI-dependent features fail gracefully: 100% of core flows work in
  airplane mode.
- **SC-008**: Monthly running cost is $0 with default settings (beyond the owner's
  existing Claude subscription).
- **SC-009**: ≥ 80% of Claude photo-meal correction proposals arrive within 70 minutes of
  logging (07:00–23:00).
- **SC-010**: Owner rates Claude messages "useful" ≥ 70% of the time (thumbs up/down in
  the feed), and ≥ 40% of action-type notifications (water, meal photo, micro-workout)
  lead to the action within 30 minutes.

## Assumptions

- Single user (the owner), adult male; no medical condition requiring supervision is
  assumed. If a doctor/dietitian sets a target, the owner enters it and it overrides the
  algorithm (still respecting the floor). [The 1,500 kcal default floor assumes an adult
  male.]
- Device: OnePlus 10T (OxygenOS). minSdk 29; Health Connect is used via the system
  integration on Android 14+ or the Health Connect app on older versions.
- AI default: Google Gemini Flash free tier (vision capable), confirmed by the owner.
  Free-tier limits change often and data sent on unpaid tiers may be used by the
  provider to improve its products; the owner accepts this for food photos.
  *Superseded by D-52 (1.3.0): recognition runs in the owner's Claude app (Max plan, $0
  extra, no keys in Kalil).*
- "Claude access" means: the app pushes data to a private GitHub repo owned by the
  owner; Claude reads it in the owner's own Claude sessions and in an hourly scheduled
  task on the owner's Max plan (no extra cost; counts toward plan usage limits) and writes
  messages and memory files back.
- Barcode data from Open Food Facts (free); coverage of Israeli products may be partial.
- Out of scope for this MVP: wearables beyond Health Connect, social features, meal
  plans/recipes generation, iOS, micronutrients beyond protein/carbs/fat.

## Release Mapping (APK versions)

| Version | Stories | Theme |
|---|---|---|
| v0.1.0 | US1 (manual + favorites + photo) + US2 | Log & never lose data |
| v0.2.0 | US8 + data-repo sync (FR-064/065) | Claude companion |
| v0.3.0 | US3 | Water & reminders |
| v0.4.0 | US5 | Weight trend & adaptive target |
| v0.5.0 | US4 (incl. fasting) | Organized eating, snacking, fasting |
| v0.6.0 | US6 | Workouts, micro-workouts & steps |
| v0.7.0 | US7 | In-app coach chat & weekly review |
| v1.0.0 | Polish + 4 weeks of real use | Stable |

What actually shipped after 1.0 (see `docs/roadmap.md`): 0.7.x QA stable gate → 1.0.0
(002 design refresh) → 1.0.1/1.0.2 hotfixes → 1.1.0/1.2.0 (003 Easy Mode) → 1.2.1–1.2.3
Gemini hotfixes → **1.3.0 (D-52: recognition in the Claude app, Gemini and the in-app coach
chat removed)** → 1.4.0 (004 logging power + stability).
