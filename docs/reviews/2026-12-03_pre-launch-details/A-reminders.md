# A — Reminders, alarms and notifications: pre-launch review (read-only)

Scope: `app/.../notify/*`, `work/*`, `habits/FastingAlarms.kt`, `movement/MovementAlarms.kt`, `health/DailyChecksWorker.kt`,
`core/.../notify/*`, `core/.../reminders/*`, `core/.../med/DoseSchedule.kt`, `MedTasks.kt`, `AndroidManifest.xml`.
minSdk 29, targetSdk/compileSdk 37 (`app/build.gradle.kts:71-76`). Paths below are relative to `android/`.

## Findings

### A-1 — HIGH — Water "pace" alarm loops about once a second when notifications are not allowed — PROVEN (code path)
**Evidence**
- `app/src/main/kotlin/app/kalil/notify/ReminderScheduler.kt:130-131`
  `val soonest = ctx.now + ARM_SOON_MS` / `val next = SmartReminders.nextWaterNudge(pace, ctx.now, ctx.zone, dayStart)?.coerceAtLeast(soonest)` (`ARM_SOON_MS = 1_000L`, line 621)
- The spacing comes only from nudges that were posted: `ReminderScheduler.kt:239-242`
  `val posted = coordinator.post(...)` … `if (posted && pace) coordinator.ledger.nudged(AlarmChannel.WATER, clock.nowMillis())`
- `post` returns false without posting when notifications are off: `AlarmCoordinator.kt:408`
  `if (d !is GateDecision.Post || !canNotify(context)) return false`
- `core/.../reminders/FluidPace.kt:75-76`: `val gap = i.lastReminderAt?.plus(...)`, `val earliest = listOfNotNull(due, i.now, gap, i.notBefore).max()`. With no nudge recorded, `earliest = now`.
- Defaults make this likely: water reminder `enabled = true` (`Reminders.kt:153`), `pace` defaults on (`Reminders.kt:35`, "absent = on").
- After each firing, `AlarmCoordinator.deliver` → `recompute()` (line 317) arms WATER again at now+1 s. Every firing also appends an `OutcomeRecord`
  (`AlarmLedger.firedState`). Those records are kept for 8 days, so `alarm-ledger.json` keeps growing and is rewritten
  whole on every firing. Part of that write is synchronous on the main thread (`AlarmTriggerReceiver.onReceive` → `dispatching`).
- Compare `ClaudeNotifier.kt:105`: `dueNow = (ctx.now + 1).takeIf { gate is GateDecision.Post && canNotify() }`. Claude's planner
  checks `canNotify()`; the water planner does not.

**User impact.** A new user on Android 13+ who declines the notification prompt, or turns Kalil's notifications off,
keeps water reminders on by default. Whenever they fall behind pace during the waking day, the app wakes about once a
second. Each wake runs DB queries and a ledger write. The result is battery drain and a ledger file that keeps growing,
which can eventually cause slow `onReceive` calls or ANRs. Nothing tells the user.

**Fix.** In `paceInput` (or in the coordinator for any `Due` closer than some floor), skip arming, or arm at the next
regular slot, when `!canNotify(context)`. Record an "attempt" in the spacing even when nothing was posted, or set
`next = max(next, now + MIN_GAP)`. Add a Robolectric test: deny POST_NOTIFICATIONS, set a 2,000 ml goal with nothing
drunk at 12:00, run `recompute()`, fire the alarm, and assert the next WATER alarm is at least `MIN_GAP` away.
**Effort** S. **Confirm by** the test above (Robolectric `ShadowAlarmManager.getNextScheduledAlarm()`).

### A-2 — MEDIUM — Moving the clock forward and then back mutes the affected channels (medication included) until real time catches up — PROVEN (code path), rare trigger
**Evidence**
- `AlarmCoordinator.kt:276`: `if (dueAt != null && fired != null && fired >= dueAt) return@update before // already delivered`
- `AlarmPlan.kt:98` (`unfiredAt`) and `:263` (`unfired`) both treat a future `firedAt` as "already fired". `plan()` also blocks catch-ups when
  `kindLastFired >= due` (line 292).
- `AlarmTriggers.onSystem(ACTION_TIME_CHANGED)` (`AlarmTriggers.kt:87-94`) only recomputes. It never repairs `firedAt` values that are
  now in the future.
- When `dispatching` returns null, the receiver skips `deliver()`, so no recompute runs after that firing
  (`AlarmTriggerReceiver.onReceive`, `AlarmTriggers.kt:34-50`).

**Scenario.** The date is set a day ahead by hand, or by a bad RTC/NITZ value after a reboot. Every due alarm fires at the
bogus time and records `firedAt = F`. When the clock is corrected, each regular alarm due before F fires, is treated as
"already delivered", and is dropped without a re-arm. MED_DOSE, MEAL, WATER and the rest stay silent until the real
time passes F.

**Fix.** On `ACTION_TIME_CHANGED`, clamp every ledger `firedAt > now` to null (and `nudges`/`outcomes` in the future).
Also make the idempotency check `fired in dueAt..now`. **Effort** S. **Confirm by** a fake-clock test: fire MED_DOSE at
T+1 day, set the clock back, fire the next dose alarm, and assert it posts.

### A-3 — MEDIUM — A medication „אחר כך“ (Later) that crosses the logical day start is dropped without notice — PROVEN (code path), narrow
**Evidence**
- `AlarmCoordinator.kt:129`: `val lives = { r: SnoozeRecord -> r.day == today && LogicalDay.of(r.until, zone, dayStart).toString() == r.day }`
- `afterPlan` removes any snooze that is not `lives` (`AlarmCoordinator.kt:183-189`). `AlarmPlan.channelSlot` also requires
  `snooze.logicalDay == today` (`AlarmPlan.kt:215`).
- The medication Later uses `moveOutOfQuiet = false` (`MedActionReceiver.kt:174`). The comment at `NotificationGate.kt:199` assumes
  "so it stays on its logical day", but `now + 30 min` can cross `DEFAULT_DAY_START_HOUR = 4` (for example, a Later tapped at 03:40).

The habit rule (G18, "no nag about yesterday's dinner") is applied to a prescribed dose. A-4 / FR-RX17 say a medication
Later rings at its time. The follow-up may still come because the record is gone after the next recompute, but the
promised 30-minute ring never happens.
**Fix.** Exempt MED_DOSE snoozes from the logical-day rule in both places (or give the dose's `Snooze` the logical day of
`until`). Add an F47 case for a Later at 03:40. **Effort** S.

### A-4 — MEDIUM (conditional on Play distribution) — USE_EXACT_ALARM and REQUEST_IGNORE_BATTERY_OPTIMIZATIONS are Play-restricted
**Evidence** `AndroidManifest.xml:8-15`: `<!-- Personal sideloaded app: USE_EXACT_ALARM on 33+. -->`, `USE_EXACT_ALARM`,
`SCHEDULE_EXACT_ALARM maxSdkVersion=32`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`. The stated rationale is "personal sideloaded
app". `docs/stack.md:37` says distribution is via GitHub Releases.
**Impact.** This is fine for sideloaded APKs. If the "real users" launch goes through Google Play, both permissions
need a policy declaration, and a calorie or habit app does not qualify for USE_EXACT_ALARM (alarm/calendar apps only).
The fix in that case is to switch to `SCHEDULE_EXACT_ALARM` (no maxSdk), make `exactAllowed()`/`exactAlarmsDenied()` cover
API 33+ (not only 31–32, `AlarmTriggers.kt:129-131`), and show the existing DR-07 notice on every API level.
Note: on API 33+ the `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` path is already wired, so only the SDK-range guard changes.
**Effort** S–M.

### A-5 — MEDIUM — Medication dose uses `setExactAndAllowWhileIdle`, not `setAlarmClock` — SUSPECTED (OEM behavior)
**Evidence** `AlarmCoordinator.kt:229-236`: every channel, MED_DOSE included, uses `setExactAndAllowWhileIdle(RTC_WAKEUP, …)`, or
`setAndAllowWhileIdle` when exact alarms are denied.
**Impact.** On aggressive OEMs (OnePlus/Oppo/Xiaomi, which the project already calls out in the manifest) and in deep
Doze, only `setAlarmClock` is reliably exempt. The 180-minute catch-up TTL (`AlarmPlan.kt:56`) limits the damage, and the
Today card covers the dose (FR-RX18). Even so, a prescribed dose is the one notification where lateness matters most.
**Fix.** Use `setAlarmClock(AlarmClockInfo(at, openTodayPI), pi)` for MED_DOSE only. The status-bar alarm icon only
appears for the next alarm clock, so check the privacy trade-off with the owner, since it shows "an alarm at 08:00".
**Effort** S. **Confirm by** manual testing on a OnePlus with battery optimisation on and `adb shell dumpsys deviceidle force-idle`.

### A-6 — LOW/MEDIUM — A blocked `medication` channel is not detected; missed medication reminders are not surfaced
**Evidence**
- `canNotify()` checks only app-level enablement and the permission (`ReminderScheduler.kt:44-50`). No code reads
  `getNotificationChannel("medication").importance == IMPORTANCE_NONE`. The only `getNotificationChannel` use is in `MovementAlarms.kt:77`.
- The "missed" banner looks only at water, meals and weigh-in: `BatteryStep.kt:79-81` / `TodayScreen.kt:436`,
  `ReminderRepository.TYPES.filter { … ReminderScheduler.channelOf(type) … }`. `channelOf` returns null for MED_* (`ReminderScheduler.kt:672-677`).
**Impact.** If a user turns off just the "Personal reminders" channel (a common reflex after one loud alert), dose
reminders stop and the module still looks on. **Fix.** In Settings › ליווי טיפול תרופתי, show a line with a button to
`Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS` when the channel is blocked, and include MED_DOSE in `missedRecently`. **Effort** S.

### A-7 — LOW — Ledger I/O on the main thread inside `onReceive`; the lock is held across AlarmManager binder calls — SUSPECTED
`AlarmTriggers.kt:34-38` calls `coordinator.dispatching(...)` synchronously, which runs `ledger.update` (file write + rename,
`AlarmLedger.kt:249-256`) on the main thread. `recomputeLocked` holds the same JVM lock while it calls `arm()`/`cancel()` for
every channel (`AlarmCoordinator.kt:139-162`). This is cheap today, but it gets worse with A-1's ledger growth. A StrictMode
run or a trace would show whether it matters. **Effort** S (keep, but bound the ledger size).

### A-8 — LOW — Not direct-boot aware: no LOCKED_BOOT_COMPLETED
`AndroidManifest.xml:94-104` registers BOOT_COMPLETED only. After an overnight auto-reboot, nothing is re-armed until the first
unlock. The catch-up (TTL 180 min for doses) covers most cases, and the DB is credential-encrypted anyway.
Consider documenting this rather than fixing it.

## Checked and OK (with evidence)
- **Exact alarms.** API 33+ holds USE_EXACT_ALARM, so `canScheduleExactAlarms()` is true. API 31–32 falls back to `setAndAllowWhileIdle`
  (`AlarmCoordinator.kt:231-239`), the user sees a DR-07 notice and fix (`BatteryStep.kt:280`, `TodayScreen.kt:438`), and
  `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` triggers a recompute (`AlarmTriggers.kt:67-75`, manifest:102). A SecurityException is only
  possible in a revocation race on 31–32. It would abort that recompute, which callers wrap in `runCatching` (not a crash).
- **System triggers.** BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIME_SET (= `ACTION_TIME_CHANGED`), TIMEZONE_CHANGED and the exact-alarm change go to
  one non-exported receiver, which runs `goAsync` + `finish` in `finally` (`AlarmTriggers.kt:29-57`). Every process start also re-arms
  (`KalilApplication.kt:138-151`). The daily WorkManager jobs (checks, backup, sync pull) therefore act as a re-arm fallback after an
  OEM kill. A force-stop is unrecoverable until the next launch (platform rule).
- **Time math.** Wall times resolve via `ZonedDateTime.ofLocal(local, zone, null)`, so a time in a gap moves forward and an overlap takes the
  earlier offset (`AlarmPlan.kt:186-187`). The same applies to `DoseSchedule.atClock` (`DoseSchedule.kt:91-95`), `MedTasks.reminderAt/tomorrow`, and
  `NotificationGate.quietEnd` (keeps the current offset). No `86_400_000`-style day arithmetic is used for scheduling. The fixed-millis
  constants are only retention windows (`AlarmLedger.kt:293-294`, `ReminderReliability.kt:14`, `DailyChecksWorker.kt:118`). DST tests exist for
  Asia/Jerusalem (`AlarmPlanTest.kt:165,183`; `AlarmCoordinatorTest.kt:132`).
- **Quiet hours** that span midnight: `QuietHours.contains` (`ReminderRules.kt:8-11`). The medication dose rings in quiet hours and in
  every life mode, the follow-up is dropped in quiet hours, and tasks move to quiet end
  (`NotificationGate.kt:138-156`, `MedAlarmPlanner.kt:202-212, 236`). Tests: F47 M1, A-4, D9-10.
- **Idempotency and duplicates.** One request code per channel (`AlarmPlan.requestCode`, base 20000, clear of legacy codes), `FLAG_IMMUTABLE |
  FLAG_UPDATE_CURRENT`, stale keys cancelled with the same intent identity, legacy codes cancelled once on update, the firing recorded
  before async work (NEW-08), and per-meal and per-medication notification ids. Notification id ranges do not collide
  (5100–5160, 7100–7952, 8100–8150; Claude uses `hashCode`, so a collision is negligible).
- **Module off.** No inputs, so alarms are cancelled, `cancelAll()` clears notifications (`MedAlarmPlanner.kt:74-78, 323-334`), and the channel is deleted
  (`ModuleState.kt:90-104`).
- **Lock screen.** Every module post and answer is `VISIBILITY_PRIVATE` with a neutral public version (`MedAlarmPlanner.kt:289-304`,
  `MedActionReceiver.kt:247-256`), and the channel's lockscreenVisibility is PRIVATE. Tested in `F47DoseReminderTest.kt:102-103`.
- **Receivers.** All action receivers are `exported="false"` with explicit-component PendingIntents. The only mutable PI is the weigh-in
  RemoteInput, which is explicit (`ReminderScheduler.kt:582-596`). Claude "accept" requires unlock (`setAuthenticationRequired(true)`).
- **POST_NOTIFICATIONS.** It is requested with a rationale and a Settings fallback (`BatteryStep.kt:109-128`). The in-app indication is
  "reminders blocked" on Today and in Settings (`TodayScreen.kt:431`, `SettingsScreen.kt:161`). Channels are created in `Application.onCreate`
  before any post, except the medication channel (created when the module turns on).

## Test coverage gaps
- No test with notifications denied for the water pace channel (A-1). A loop guard is untested.
- No clock-forward/back test of ledger idempotency (A-2). `F28TimeRobustnessTest` covers zone jumps and a TIME_SET race only.
- No medication Later across the 04:00 day start (A-3).
- No DST test outside Asia/Jerusalem for alarms (for example America/New_York 02:00 gap and 01:00 overlap, or a southern-hemisphere zone), though the
  logic is zone-agnostic.
- No test for a blocked per-channel importance (A-6), or for a SecurityException from `setExactAndAllowWhileIdle`.
- Doze, OEM kill and `setAlarmClock` behavior can only be verified on a device (Robolectric cannot).

## Summary
Proven: A-1 High (water pace alarm loops about once a second, with ledger growth, when notifications are denied; the defaults make this likely for new users),
A-2 Medium (clock forward then back silences channels, including the dose), A-3 Medium (a medication Later crossing 04:00 is dropped).
Conditional or suspected: A-4 (Play policy for USE_EXACT_ALARM and battery exemption), A-5 (setAlarmClock for doses), A-6 (blocked medication channel and medication misses not surfaced), A-7/A-8 Low.
The architecture is solid: one coordinator, DST-safe wall-time math, a full system-trigger set, idempotent re-arm, private lock-screen posts, non-exported receivers.
