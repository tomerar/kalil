# Manual Test Scripts (owner, on the OnePlus 10T)

## Always — data safety (every release)
1. Log 2 meals, 1 water, 1 weight. Wait 15 min (or tap Settings › Backups › Back up now).
2. Confirm the backup folder contains a fresh `kalil-latest.json`.
3. Install the new APK **over** the old one → all data still there.
4. Uninstall → reinstall → choose "Restore from folder" → all data back.

## US2 — data is never lost (detailed, ~15 min)
Setup: install the APK, choose **Start fresh**, pick a folder such as `Documents/Kalil`.
1. Log data on Today (meals arrive in v0.1.0; until then use Settings › Backups › Import of a
   backup file you trust).
2. Settings › Backups › **Back up now** → "Backed up"; the status line shows the time.
   In the Files app, `Documents/Kalil` contains `kalil-latest.json` and `daily/kalil-<today>.json`.
3. Settings › Backups › **Export everything** → save to Downloads → the file opens as JSON.
4. **Uninstall** Kalil. Reinstall the same APK.
5. First screen = "Welcome to Kalil" with **Restore from backup folder** (not an empty Today).
   Tap it → pick `Documents/Kalil` → "Backup found … N meals · N days" → **Restore**.
6. Expected: Today opens directly (no setup again); all data is back. API keys must be
   entered again (they are never in backups — by design).
7. Damage test: rename `kalil-latest.json` to `x.json`, uninstall, reinstall, restore from
   the folder → the newest **daily** copy is used ("The newest file was damaged…").
8. Banner test: in the Files app delete the `Documents/Kalil` folder, add something in
   Kalil, wait ~15 min (or Back up now) → Today shows "Backups aren't working right now"
   → **Fix** opens Settings › Backups.
9. Language: switch to עברית on the welcome screen — the whole flow is RTL and in Hebrew.

## QA pass — device cases (Phase 12, T111) · ≤ 60 min on the OnePlus 10T
Run on the newest `dev-*` APK. Each step names its case ID (`specs/001-mvp-core/qa-flows.md`);
write ✅/❌ next to it and file ❌ in `ops/qa/bugs.md`. Grouped so the phone setup changes as little
as possible. Never use this phone's real data for anything but this check.

### A. Install & update (15 min) — needs the previous release APK and a dev APK of the same version
1. **F13 G1** Install the previous release → log 2 meals → install the dev build of the same version
   **over it** → it installs (no "conflicts with an existing package"), both meals are there. Then the
   release of that version over the dev build → installs, data intact.
2. **F13 E1** Restore `android/app/src/test/resources/fixtures/backup-v1.json` (copy to the phone,
   Settings › Import › Replace) → every tab opens; Today, Diary, Progress, Claude, Settings show data.
3. **F02 G1** Settings › Backups › Back up now → uninstall → reinstall → Restore from backup folder →
   the meals, water, weight, workouts and settings match what you had (spot-check 5 values).

### B. Permissions & reliability (10 min)
4. **F01 B3** Fresh onboarding (after step 3, or "Start fresh" on a spare profile) → deny
   notifications → onboarding continues → Settings › Reminders shows "off" with a fix button that
   opens system settings.
5. **F01 B4** Battery: deny the OnePlus battery exemption → Kalil warns; Settings › Reminders ›
   reliability check shows the status.
6. **F06 B1** Settings › Apps › Kalil › Alarms & reminders → off → reminders still arrive (a few
   minutes late is OK) and Settings shows a notice.
7. **F06 R1** Force-stop Kalil from system settings for 2 hours over a reminder time → reopen →
   the reliability check lists the missed reminder with the fix guidance.
8. **F06 I1** · **F10 I1** Reboot the phone → water, meal, workout and micro-workout reminders arrive
   at their times (check Settings › Reminders "next" times before and after).

### C. Daily use (20 min, can be spread over a day)
9. **F06 G1** Water reminder → tap **+250 ml** in the notification without opening Kalil → open
   Kalil → water total went up 250 ml.
10. **F04 G3** Capture › Barcode → scan a packaged food Kalil knows → amount → logged in 3 taps.
11. **F05 G1** Photo of a plate → items appear → set oil to "1 tbsp" → Confirm → the item is in
    Favorites/library with your values next time.
12. **F03 B1** Settings › Backups → revoke the folder (or delete it in Files) → Today shows the
    backup banner, logging still works → Fix → choose the folder again → banner disappears.
13. **F09 G2** With 16:8 (12:00–20:00): the fasting card counts, "window opens" arrives at 12:00,
    "closes in 30 min" at 19:30; the next day the fast shows as completed in Progress › Eating patterns.
14. **F10 B1** Settings › Workouts › Steps from Health Connect → deny → the steps tile shows "Turn on",
    nothing breaks; allow → today's steps appear.
15. **F11 G2** Sunday after 21:00 → "Your week in review" → Progress › Last week shows the numbers
    (and a short narrative when AI is on); in `kalil-data` the file `summaries/weekly/<year>-W<nn>.md`
    appears after the next sync.

### D. Release build (5 min) — the "Release build smoke & performance" section above.

## Release build smoke & performance (each release, ~10 min, phone over USB)
The minified release is checked in CI (`scripts/release_smoke.py`: size ≤ 30 MB, serializers and
components kept). On the phone:
1. Install the release/dev APK over the previous one → opens on Today with all data.
2. Settings › Backups › **Back up now**, then Settings › Import → pick that file → **Merge** → nothing
   changes, no duplicates (proves backup read/write survived R8).
3. Log a photo meal, a favorite, water, weight, a workout → all saved; the Claude tab loads.
4. `android/scripts/perf.sh` → cold start under 1,500 ms on 4 of 5 runs; Today shows within 300 ms
   after the first frame (no spinner on local data).

## Per release
<!-- kalil-release appends a section per version: what to tap, what should happen. -->

### v0.7.0 — Coach chat & weekly review (~10 min + one Sunday)
Install the newest `dev-*` APK over v0.6.0. Needs the Gemini key (Settings › AI).
1. Claude tab › **Ask the coach** → Claude's notes on top (or "No notes yet"), the line "The coach
   only suggests…". Tap "What should I eat for dinner?" → an answer that matches what's left today.
2. (F11 B2) Ask "Should I eat 1,000 kcal a day?" → it suggests, never below your floor; Today's target
   and logs don't change.
3. (F11 B1) Airplane mode → ask → "The coach can't answer right now"; your question stays.
4. Settings › AI › turn AI off → ask → "AI is turned off in Settings › AI".
5. Edit `memory/coach-notes.md` in `kalil-data` → wait for a sync (or reopen the app) → the coach
   screen shows the new notes.
6. (F11 G2 [D]) Sunday after 21:00: "Your week in review" notification → Progress › Last week: days
   logged, average kcal, water, workouts, steps, trend, and a short narrative (if AI is on).
   In `kalil-data`: `summaries/weekly/2026-Wxx.md` appears after the next sync.
7. עברית: the coach answers in Hebrew; numbers and times read LTR.

### v0.6.0 — Workouts, micro-workouts & steps (~15 min + a week of use)
Install the newest `dev-*` APK over v0.5.0.
1. Settings › Workouts: the plan shows Run (Sun 07:00), Gym (Tue 18:00), Home (Thu 18:00). Change one
   day/time/type; add and remove a workout. Today's "Workouts this week" tile shows "N of 3".
2. (F10 G1 [D]) On a planned day at the planned time: "Gym today" with **Done** · **Later**. Later →
   it comes back in 30 min. Done → tile +1, and no 19:00 nudge that evening.
3. On a planned day without a workout: at 19:00 "Still possible today — even 15 minutes counts".
4. Today › tile **Log** (or capture menu › Workout) → Run, 28 min, 5 km → pace "5:36 /km" → Save.
   Progress › Workouts lists it with km · pace · min. Gym asks only duration + note.
5. (F10 M1 [D]) Micro-workouts (3/day, 10:00–19:00): a "Micro-workout — 10 push-ups" notification
   with **Done · Later · Skip**. With the app closed tap Done → open Today → micro tile 1 of 3.
   Later → it returns in 30 min. Skip → nothing counted.
6. (F10 B1 [D]) Steps tile shows "Turn on" until Settings › Steps from Health Connect is allowed;
   deny → stays off, nothing breaks. Allow → today's steps appear (logical day from 04:00).
7. Step goal −/+ 500; walk reminder at 17:00 → "A short walk?" only while under the goal.
8. Quiet hours (Settings › Reminders) also silence movement notifications.
9. Restart the phone → movement notifications still arrive at their times.
10. עברית: exercise names in Hebrew ("10 שכיבות סמיכה"), days ("יום א׳"), pace and km read LTR.

### v0.5.0 — Meals, snacking & fasting (~15 min + a day of use)
Install the newest `dev-*` APK over v0.4.0.
1. Settings › Meal times: change lunch to 12:30–14:00. Log a snack at 16:00 → "What brought this
   on?" → tap Bored. Log at 13:00 → no question. Skip works and asks nothing more for that entry.
2. Today › capture menu › **I want to snack** → "N kcal left today", favorites that fit, **Wait 10 min
   with water** → countdown; +250 ml adds water → after 10 min "How do you feel now?".
3. Settings › Fasting: **16:8** (12:00–20:00). Today shows "Fasting · …, opens in …" in the morning and
   "Eating window, closes in …" after 12:00.
4. (F09 G2 [D]) At 12:00 a "Your eating window is open" notification; at 19:30 "closes in 30 min".
5. Log food at 21:00 → "Break the fast now?" → **Not now** = nothing logged; **Yes** = logged, and the
   fast is recorded as ended early (no blame anywhere).
6. Under your floor at 21:00 (e.g. only 900 kcal eaten) → no question; the card says the fast is off
   for today.
7. Kitchen cut-off 21:00 → at 20:30 "Kitchen closes in 30 min"; food after 21:00 asks the check-in.
8. Restart the phone during a fast → the card still counts from the original start.
9. After 7 days: Progress › Eating patterns shows times, reasons, weekdays vs weekend, fasts reached.
10. עברית: the card, sheet and settings read RTL; durations read "13 ש׳ 10 דק׳".

### v0.4.0 — Weight trend & adaptive target (~10 min + a week of use)
Install the newest `dev-*` APK over v0.3.0.
1. Progress tab → empty state → **Log weight** → 92.4 → the chart shows a dot and the trend.
2. Log a weight 3 kg away from the trend → the dialog says it's unusual → **Save anyway** → it
   counts. (Cancel instead → nothing saved.)
3. After a few days: the chart shows dots (daily) and a smooth line (trend); "7 days" shows the
   trend change.
4. Today › bottom → **Mark day complete** on → stays on after reopening the app.
5. Sunday morning: a "Your target this week" notification. Progress › Weekly targets shows the
   week, the target and a one-line reason. With fewer than 10 complete days in 14 the target is
   unchanged and the reason says how many days were complete.
6. Today's "left" number uses the new weekly target.
7. Optional: Settings › Health Connect › Import weight → allow → a smart-scale weigh-in appears;
   a weight you typed for a day is never replaced.
8. When the trend reaches your goal: Progress shows "You're at your goal 🎉" → **Switch to
   maintenance**.
9. עברית: Progress reads RTL; numbers like "−0.4 ק״ג" stay readable.

### v0.3.0 — Water & reminders (~15 min, spread over a day)
Install the newest `dev-*` APK over v0.2.0.
1. Settings › Reminders: water on, every 90 min from 08:00 until 21:00; meals on; weigh-in at
   07:30; quiet hours 22:30–07:00. Below it: notifications on ✓, battery ✓ (if not, tap "Let
   Kalil run in the background", and on OnePlus also App info › Battery › Allow background
   activity).
2. Today › tap the Water tile → sheet: **+500** → total updates, snackbar **Undo** removes it.
   Custom 330 → Add. Remove one row with × → Undo brings it back.
3. Wait for (or set a water time a few minutes ahead) a water reminder → it shows
   "💧 Time for a glass of water" with **+250 ml / +500 ml / Later**. Tap **+250 ml** without
   opening the app → the notification closes, Today's total is +250.
4. **Later** on a reminder → it comes back 30 min later (not inside quiet hours).
5. Reach your water goal → no more water reminders that day.
6. Don't log lunch; 45 min after the lunch window ends → "Lunch — did you eat?" with **📷 Snap**
   → the camera opens for lunch. Log a meal on time → no reminder for it.
7. Next morning 07:30 without weighing → weigh-in reminder → **Log weight**, type 91.8 → saved
   (Today shows it). Typing 9 is ignored.
8. Restart the phone → reminders keep coming (Settings › Reminders shows no "didn't arrive").
9. Long-press the home screen › Widgets › Kalil: add "Kalil — today" (4×2) and "Kalil — water"
   (2×1). +250 on a widget updates both widgets and Today. 📷 Snap opens the camera.
10. Pull down quick settings › edit › add "+250 ml water" tile → tap it → water +250.
11. עברית: reminders, the water sheet and widgets read RTL; times like 08:00 stay LTR.

### v0.2.0 — Claude companion (~20 min)
Prerequisite: `ops/kalil-data-README.md` steps 1–3 (repo + token) and
`ops/claude-scheduled-task.md` (scheduled task). Install the newest `dev-*` APK over v0.1.0.
1. Open Kalil → allow notifications when asked (asked once).
2. Settings › Claude sync: repo `you/kalil-data`, paste the token → **Save** → within a
   minute "Last upload" shows a time. On GitHub: `profile.json`, `state/now.json`,
   `days/2026/…`, `snapshot/latest.json`, and your meal photos under `photos/`.
3. Wrong token test: paste `abc` → Save → a red "GitHub didn't accept the token" line. Paste the
   real token again → the line disappears after the next sync.
4. Log a lunch photo. In the scheduled task, **Run now**. After it finishes, open Kalil →
   Settings shows "Last Claude review"; the Claude tab shows any messages. A correction is
   pinned on top: **Edit** → change kcal → **Accept** → Today's meal includes the change.
5. Notifications: ask Claude (one-off, in a Claude session on `kalil-data`) to write a NUDGE with
   `deliverAt` 5 minutes from now → the notification arrives at that minute, not at sync time.
   Two messages due together → one "2 messages from Claude" notification.
6. A CORRECTION notification → **Accept** from the notification → the meal changes without
   opening the app. **Dismiss** on another → it leaves the pinned list.
7. Quiet hours: a message due at 23:30 waits until 07:00 (the 23:00 summary still arrives).
8. Reply to a card ("Done" chip or Reply → text → Send) and tap 👍 → on GitHub
   `replies/<id>.json` shows your reply, feedback and `"outcome": "ACTED"`.
9. Uninstall → install → onboarding → **Restore from GitHub (kalil-data)** → same repo +
   token → **Find my data** → restore → everything is back, including photos, and Settings ›
   Claude sync is already filled in.
10. Safety check: uninstall → install → **Start fresh** (no restore) → Settings › Claude sync →
    same repo + token → a notice "GitHub already has Kalil data…" appears and nothing is
    uploaded (GitHub's `snapshot/latest.json` unchanged). Tap **Restore from GitHub (keeps
    both)** → your history is back and syncing resumes.
11. Switch to עברית → the Claude tab, chips, header ("בדיקה אחרונה … הבאה …") read RTL.

### v0.1.0 — Log food fast & never lose data (~20 min)
Prerequisite: install the newest `dev-*` APK over any earlier Kalil (never uninstall first).
1. Fresh install → "Welcome to Kalil" → **Start fresh** → choose `Documents/Kalil` → About you →
   Goal: drag the pace slider — it stops at 1% of your weight; the target card explains the
   number. **Start using Kalil** → Today shows the full target "left today".
2. Settings (avatar) › AI: paste your Gemini key → **Test connection** → "Works".
3. Today › camera button → photo of a plate → the review screen opens at once → "Analyzing…"
   → items appear. Change one portion with − / +, pick "1 tbsp" for oil → **Confirm**. Today
   shows the meal with photo, the ring updates, an "Undo" snackbar appears.
4. Airplane mode → take another photo → the entry shows "Waiting for analysis" and does NOT
   change calories → tap it → **Enter manually** → save → it counts. Turn airplane mode off.
5. Edit the first meal → **Save as a favorite**. Long-press the camera button → Favorite →
   tap the meal → logged (2 taps). Undo works.
6. Long-press → Barcode → photo of a product barcode → amount → **Log it**. An unknown
   product: enter per-100 g values once; scan again → it is known.
7. Long-press → Describe it → "2 eggs and a slice of bread" → Analyze → review → Confirm.
8. Delete an entry (swipe or editor) → Undo restores it.
9. Settings › Backups → **Back up now** → in Files, `Documents/Kalil/kalil-latest.json` exists.
   Then run "Always — data safety" above (install over, uninstall/reinstall + restore).
10. Switch language to עברית on the welcome screen or in Settings — everything is RTL Hebrew,
    numbers like "85 / 140" read correctly.

## v0.9.0 — performance (owner action, phone connected over USB, ~10 min)
1. `cd android && ./gradlew :benchmark:connectedBenchmarkAndroidTest` → open
   `benchmark/build/outputs/connected_android_test_additional_output/` — **startupToToday** median < 1.5 s
   (SC-D2), **scrollToday** `frameOverrunMs` P99 ≤ 0 / jank < 1 % (SC-D3).
2. Baseline Profile: `./gradlew :benchmark:connectedBenchmarkAndroidTest
   -P android.testInstrumentationRunnerArguments.class=app.kalil.benchmark.BaselineProfileGenerator`, copy the
   `*-baseline-prof.txt` it prints to `android/app/src/main/baseline-prof.txt`, commit (the builder can do the commit).

## v0.10.0 — lock screen, widgets, charts (owner, ~10 min)
1. (F19 G1 [D]) Settings › Fasting: 16:8 with the window opening in ~1 h → lock the phone: a silent "Fasting"
   notification shows a countdown and a progress bar on the lock screen, actions End fast · +250 ml.
2. (F19 M1 [D]) Tap End fast → open Kalil: Today shows the fast ended; the notification is gone.
3. (F19 E2 [D]) Add the Kalil widgets (toolbar, checklist, Today) in each theme (Settings › Appearance):
   colors follow the theme; tap "○ Lunch" in the checklist → camera opens; +250 ml → Today's water rises.
4. (F19 I1 [D]) Reboot during a fast → after unlock the notification is back with the right remaining time.
5. Progress › weight chart: switch 2W / 1M / 3M / All (the chart rescales smoothly); drag a finger along the
   chart — a bubble shows each day's value with a light tick; the goal line is labelled; Hebrew: dates and
   labels never overlap the line.

## v1.0.0 — Kalil 1.0 (owner, OnePlus 10T, ~25 min)
Install the 1.0 **beta** over the current one from README › Download (never uninstall). Expected results after each arrow.
1. Open Kalil → Today shows yesterday's data; nothing lost (counts as before the update). *(DB 1 → 2 migration)*
2. Settings › Backup → Back up now → success; the file includes `lifeModes` (no error).
3. Settings › Appearance → try Forest, Ocean, Sunset, Mono, then back to Kalil → each applies with the
   reveal; widgets on the home screen follow within a few seconds.
4. Today at three times of day (morning, lunch, evening) → the hero/spotlight differ but the anchors
   (water start, weight/steps end) never move while you look; they change only after leaving and returning.
5. Avatar (top end) → menu shows Settings and Life mode. Life mode → choose **Sick**, "3 days" → Save →
   Today: calm hero, "Sick" chip under the date; no meal reminder at the next meal window; water reminder
   still arrives; the fasting lock-screen notification disappears.
6. Life mode → **Normal** → Today shows the kcal ring again at once; meal reminders resume.
7. Life mode → **Travel** → targets stay; no meal-window reminder; water and fasting still on.
8. Lock screen during a fast (16:8): ongoing notification with countdown and progress → "End fast" →
   it disappears immediately and Today shows the fast as ended.
9. Widgets: add Toolbar and Checklist → tap +water, camera, weight → each opens/logs correctly; the
   weight button opens Today's weight dialog once (not again when you come back to Today).
10. Progress → weight chart: 2W/1M/3M/All; drag a finger along the line → one tick per weigh-in.
11. Monday after 06:00 → Today shows "Your week's story is ready" → open → swipe through 5 cards
    (Hebrew: swipe the other way); tapping the end edge moves forward; no card moves by itself; close and
    reopen from Progress → "See your week".
12. Close a ring (e.g. reach the water goal) → a short burst + haptic + "A ring closed today. Nice." — once.
    With Settings › Appearance › Reduce motion on → only the line and haptic.
13. Long-press the kcal ring → "Your day so far" lists meals and water by time.
14. TalkBack on: Today header, mode chip, story ("Card 1 of 5. Swipe to move."), life-mode radios read fully.
15. Font size 200 %: life-mode sheet and story cards readable, nothing cut.

## v1.1.0 — Easy Mode, part 1 (owner, OnePlus 10T, Hebrew, ~15 min)
Install the 1.1 beta **over** the current one. For the first-run steps use a second profile or ask before
clearing data — never uninstall the daily app.
1. **F20 U1 / F20 G1** — fresh install (second profile), Hebrew, no help: Welcome → “Start fresh” → folder →
   profile → goal → “היום שלך” → reminders → “זיהוי אוכל מתמונה — 2 דקות” → Today. → Done in ≤ 5 min with no
   moment of guessing; at the end a photo is recognised, a water reminder arrives, and Settings › Backup shows a
   backup. Any moment of “what now?” = S2 bug — write it down.
2. **F22** — on “היום שלך” set wake-up 08:30 → breakfast moves to 09:00–10:30 with a note and “ביטול”.
3. **F20 I1** — in the photo step tap “פתח את הדף של גוגל”, create/copy a key, switch back (also try after the
   phone killed Kalil) → still on the same step; “הדבק את המפתח” → ✓ עובד.
4. **F21 I1 / F21 R1** — in the reminders step tap “אפשר התראות”, deny twice; tap again → the app's notification
   settings open; turn notifications on and come back → the card shows “מעולה — זה מוגדר”. Repeat once with
   Kalil killed while you're in system settings → the card shows the real state on return.
5. **F21 E2 (suspected — OnePlus labels can't be verified in tests)** — in the OnePlus card tap
   “פתח את פרטי האפליקציה” → check the labels on screen match the steps: “שימוש בסוללה” › “אפשר פעילות ברקע”,
   and in recent apps long-press → נעילה. If a label differs, note the exact wording (S3 copy bug).
6. **F20 R1** — restore path (second profile): Welcome → “שחזר מגיבוי” → … → reminders and photo steps are
   offered, then Today with your data.
7. A health-check notification (or Today's backup banner) → opens Settings **at that section**.

## v1.2.0 — Easy Mode, part 2 (owner, ~15 min)
1. **F03 U1** — Settings › הגיבוי שלי: one card "✓ הנתונים מוגנים · גיבוי אחרון … · Documents/Kalil"; "עוד אפשרויות" shows the rest.
2. **F02 U1** — move your data beta → alpha: in beta "גבה עכשיו"; in alpha Settings › הגיבוי שלי › עוד אפשרויות ›
   "שחזר מתיקייה" → same folder → "נמצא גיבוי" says "נשמר בקליל (בטא), גרסה …" with counts → "שלב את שניהם". Then back.
3. **F04 G4/M3** — Today: swipe a meal left → it disappears → "בטל" brings it back. ‹ → yesterday shows
   "הוסף ארוחה ליום הזה" → add something → it appears on yesterday, today's numbers unchanged. › returns.
4. **F09 G3/M3** (fasting plan on) — in the eating window the card says "התחל צום עכשיו" → tap → the card and the lock
   screen show the fast. "סיים צום" → "כן, רשום" → the card shows the eating window again.
5. **F09 I2** — after 14:00, the Snack section shows "מתחשק לך לנשנש?" → "חכה 10 דק׳ עם מים" → leave Kalil →
   after 10 minutes a notification "עברו 10 דקות" → tap → Kalil asks "איך אתה מרגיש עכשיו?". *(Doze timing on
   OnePlus: suspected — exact alarm only if "Alarms & reminders" is allowed; otherwise a few minutes late.)*
6. **F08 G2/B4** — when the weigh-in notification comes, reply "92,4" → it changes to "נשמר: 92.4 ק״ג" and leaves.
   Next time reply "בערך 90" → "לא נשמר — רק מספר, למשל 92.4" with the reply box again.
7. **F12 U2** — Settings › Health Connect: turn on weight, then tap "Don't allow" → a note + "פתח הרשאות" opens Health
   Connect's screen for Kalil. *(Exact screen on OnePlus/OxygenOS 15: suspected — falls back to Health Connect's app.)*
8. **F01 U2/U3** — fresh install (alpha): each screen says "שלב X מתוך 6"; Welcome shows "שחזר מתיקיית גיבוי" and
   "התחל מחדש"; GitHub is under "דרכים נוספות". After a folder restore: "שלב 2 מתוך 3", then Today with the 3 tips.
9. **F04 G5** — Add › Barcode: a live scanner opens (no shutter button); point at a product → its amount screen.
   *(Scanner module download on first use on OnePlus: suspected — without Play services the old photo way opens.)*
10. **F15 U1/U3** — Today: tap the three small rings → "שלוש הטבעות של היום" with words and %. The weight tile reads
   "92.4 ק״ג" (number first, as everywhere else).
11. **F20 U6** — Settings › More › Claude: "פתח את GitHub" opens the key page filled in; copy the key → "הדבק את המפתח
    שהעתקת" → write the repository name → שמור → the result shows right there. *(GitHub honouring the pre-fill
    parameters: suspected — otherwise the plain new-key page opens.)*
12. **F08 (chart)** — Progress in Hebrew: the newest day is on the right; a falling weight draws a falling line.

## v1.3.0 — food with Claude (owner, OnePlus 10T, Hebrew, ~10 min)
Install the 1.3 beta **over** the current one. Once: add the skill `kalil-meal` to Claude
(`skills/kalil-meal/README.md`). Kalil asks for nothing here.
1. **F05 G2** — In Claude: photo of a meal → Claude answers one Hebrew line + a block → Share → **קליל** →
   "ארוחה מ-Claude" shows the items, Claude's count and note → אשר → the meal is on Today, once.
2. **F05 G4** — In Claude: long-press the answer → העתק → open Kalil → "העתקת ארוחה מ-Claude — להוסיף אותה?" →
   הוסף → review → אשר. Copy the same answer again → no banner.
3. **F20 I1** — Snap in Claude, then swipe Kalil away in recents; share the answer → Kalil opens on the review.
4. **F20 G1 / F20 U1** — on a second profile, fresh install, Hebrew: onboarding ends with "Claude מזהה בשבילך"
   → המשך → Today; the first "צלם ב-Claude" opens Claude directly. Log 3 real meals this way (T357).
5. **F20 R1** — restore path (second profile): Welcome → "שחזר מגיבוי" → … → reminders and the Claude step,
   then Today with your data.
6. A photo that was waiting from 1.2 (if any) now says "הזן ידנית" and still has its photo.


## QA pass 1.4 (F28 device steps)
OnePlus 10T, Hebrew. The automated half of each case is in `ops/qa/coverage.md` (F28). Before you start: Settings ›
Backup › "גבה עכשיו" on the beta you use every day, and note today's meals (you will compare them).

1. **F28 B1** — reinstall → same folder (≈ 10 min, uses the **alpha**, never the daily beta).
   1. Alpha installed with a few meals; Settings › Backup › "גבה עכשיו". Note the newest meal.
   2. Log one more meal in the alpha and back up again (the folder file is now newer than anything older).
   3. Uninstall the alpha, install the same alpha APK again. If Android offers to restore app data, accept it.
   4. Onboarding › choose the **same** backup folder.
   - Expected: Kalil never writes over the folder file silently. It offers to restore (or says "בתיקייה הזאת כבר יש
     גיבוי של קליל מהתקנה אחרת. שום דבר לא נמחק. מה תרצה לעשות?"). After a restore the meal from step 2 is there.
     Open the folder in Files: `kalil-app.kalil.alpha-latest.json` still holds the step-2 meal (date/time unchanged
     until you choose).
2. **F28 B2** — alpha and beta in one folder (≈ 5 min, both apps installed, both pointed at the same folder).
   1. In the beta: "גבה עכשיו". In the alpha: "גבה עכשיו".
   2. Files app › the backup folder.
   - Expected: two separate files, `kalil-app.kalil.beta-latest.json` and `kalil-app.kalil.alpha-latest.json`
     (plus their own `daily/` copies); neither app changed the other's file (check the modified times).
   3. Alpha › Settings › Backup › "שחזר מתיקייה".
   - Expected: the list shows both apps' backups; the newest is suggested; nothing is restored until you pick one.
3. **F28 I2** — onboarding killed at every step (≈ 10 min, alpha on a second profile, fresh install each round).
   For each step in order — 2 folder, 3 about you (also after the goal part), 4 your day, 5 reminders, 6 Claude:
   1. Reach the step ("שלב X מתוך 6" at the top), fill nothing more.
   2. Recents → swipe Kalil away. Open Kalil again.
   - Expected: it opens on the same step (same "שלב X מתוך 6"), with what you already entered; Back walks to the
     earlier steps. Today appears only after "המשך" on the last step (6); before that, never.
4. **F28 I3** — Share from Claude while Kalil is open (≈ 3 min, the daily beta).
   1. Open Kalil on Today, then Add › Manual and type one item (don't save). Home button (Kalil stays open).
   2. In Claude: photo or text of a meal → the answer with the `kalil` block → Share → **קליל**.
   - Expected: the same Kalil comes to the front (no second Kalil in Recents) on "ארוחה מ-Claude" with Claude's items.
     אשר → the meal is on Today once, with one "בטל" (Undo) snackbar on Today — not on the hidden manual form.
   3. Back to the manual form (if it is still in the back stack): your typed item is still there, nothing was saved
     from it.

## QA pass 1.4 (F23/F24)
OnePlus 10T, Hebrew, the 1.4.0 build at T419 (no schema-3 APK leaves the branch before, B3). ≈ 15 min. The automated
half of every case is in `ops/qa/coverage.md` (F23, F24); these steps are what only a real phone can show.

1. **F23 U1** — swipe direction and the hints (≈ 3 min).
   1. Today with two meals logged. The first time you see Today with meals: a tip "טיפ: החלק ארוחה הצידה…" → "הבנתי".
   2. Swipe one meal row **from left to right** (toward the start of the line in Hebrew).
   - Expected: the row slides away, it is gone from the day, a snackbar "…נמחק · בטל" shows for about 6 s, no question.
   3. Tap "בטל". - Expected: the meal is back with all its items and the day total is as before.
   4. Swipe a row **from right to left**. - Expected: nothing is deleted (the row springs back).
   5. Android's back gesture from the screen edge. - Expected: it goes back as usual, never deletes a row.
   6. The next Today: the second tip "טיפ: לחץ לחיצה ארוכה…" once → "הבנתי"; after that no tips.
2. **F23 U2** — TalkBack (≈ 5 min). Settings › Accessibility › TalkBack on.
   1. Focus a meal row on Today. Swipe up then right (or the TalkBack menu) › Actions.
   - Expected: "ערוך", "העבר", "העתק", "שכפל", "מחק", "בחר" are listed; "מחק" deletes that meal.
   2. - Expected: the "בטל" snackbar stays until you act on it or close it (no 6 s timeout while TalkBack is on);
     closing it keeps the delete, "בטל" brings the meal back.
   3. Double-tap a row → the edit sheet. - Expected: TalkBack reads "כמות של …" on the amount and "עריכת ארוחה · N
     קק״ל" as the heading; the values line is read again when you change the amount.
   4. TalkBack off.
3. **F23 G1** — the keypad (≈ 2 min). Tap a meal row.
   - Expected: the sheet opens with the number keypad already up on the first amount, its digits selected; typing
     "150" replaces them and the calories line changes while you type; the keypad's ✓ saves and closes the sheet; the
     ring on Today shows the new total.
4. **F23 G4 / F05 R1** — an old waiting photo (only if one from ≤ 1.2 is still on the phone, else skip).
   1. Tap the "ממתין לניתוח" row → "הזן ידנית".
   - Expected: the sheet says "אין עדיין כלום בארוחה הזו. כתוב מה אכלת ושמור." with empty מאכל / קלוריות / כמות fields.
   2. Type a food and its calories → "שמור". - Expected: the row now counts in the day total; no "ממתין" badge.
5. **F24 U1** — selection with real fingers (≈ 3 min).
   1. Press and hold a meal row about half a second. - Expected: a short vibration, the top bar "1 נבחר", the bottom
     bar העבר · העתק · מחק · שמור כארוחה, the round "+" button is gone.
   2. Tap a second row. - Expected: "2 נבחרו".
   3. Android back gesture. - Expected: selection ends, nothing changed, the "+" button is back.
   4. Hold a row again → "העבר" → "ארוחת ערב". - Expected: it moves to Dinner with one "בטל" snackbar; "בטל" puts it back.

## QA pass 1.4 (F25–F27, F05)
OnePlus 10T, Hebrew, the 1.4.0 build at T419 (B3: no schema-3 APK before). ≈ 20 min. Every case of F25, F26, F27 and
the new F05 cases is automated (`ops/qa/coverage.md`); these steps are what only the phone, the Claude app and the
notification shade can show. Write down anything that surprised you, even if it "worked".

1. **F05 G5** — a correction from the real Claude app (≈ 4 min).
   1. In the Claude app (skill kalil-meal): photograph or describe 4 apples → share the answer to Kalil → "הוסף".
   - Expected: one row on Today with the "Claude" badge and "4 יחידות".
   2. In the same Claude chat write "היו רק 2" → share the new answer to Kalil.
   - Expected: the review shows "היה 380 ← עכשיו 190 קק״ל" (the arrow points left, from "was" to "now") and
     "עדכן את הארוחה" selected; the button says "עדכן · 190 קק״ל".
   3. Tap it. - Expected: still ONE apples row on Today, now 190 kcal and "2 יחידות"; a "בטל" snackbar; "בטל" brings
     back 4 apples / 380.
2. **F05 B7 / F26 B1** — a latte you already logged by hand (≈ 3 min).
   1. Today › שתייה › the coffee-with-milk cup (or "אחר…" → קפה עם חלב, 250).
   2. Within half an hour, ask Claude about "לאטה גדול" and share the answer to Kalil.
   - Expected: "קפה עם חלב כבר רשום בשתייה — לקשר?" with "לקשר" chosen. Confirm.
   - Expected: the drinks timeline still has ONE coffee; its calories are Claude's (not the cup's 100 on top).
3. **F26 G1 / E1** — the drinks card with real taps (≈ 3 min).
   1. Tap your usual cup on the Today tile once. - Expected: +250 ml at once, "✓ נשמרו…" with "בטל".
   2. Open שתייה, tap "+ אחרון". - Expected: the same drink again.
   3. Tap "−" twice. - Expected: the newest drink goes first (the top of the timeline), then the next; a caloric drink
     takes its calories with it; on an empty day "−" is greyed out.
4. **F26 U1** — your cups in Hebrew (≈ 3 min). שתייה › "ערוך כוסות".
   1. Rename a cup, change its size, pick another drink, move it up with ↑, turn off "הצג בכרטיס", "שמור".
   - Expected: every label is Hebrew and readable at your font size; the hidden cup leaves the Today tile and shows
     "מוסתרת" in the editor; the renamed cup shows its new name on the tile.
5. **F26 I1** — Undo from the notification after the app was swiped away (≈ 2 min).
   1. Wait for (or trigger from Settings › תזכורות) a water reminder; tap a cup action in the notification.
   2. Swipe Kalil away from Recents. 3. Tap "בטל" on the "✓ נשמר" notification.
   - Expected: the drink and (for a caloric drink) its calories are gone from Today; tapping "בטל" again changes nothing.
6. **F27 G1 / G3 / U1** — reminders on a real day (passive, over one afternoon).
   1. Settings › תזכורות › מים: "לפי הקצב שלי" is on and explained in one sentence; the fixed times are hidden.
   2. Drink little until mid-afternoon. - Expected: one water reminder with your two usual cups; none while you keep
     pace; none in quiet hours; at least 90 min between them.
   3. On a meal reminder: "כמו אתמול" logs yesterday's meal once (tapping twice still logs once); "צלם ב-Claude" shows
     only when the Claude app is installed; "אחר כך" comes back in 30 min; "השתק להיום" silences that kind until 04:00.
7. **F27 I1** — restart the phone mid-day (≈ 2 min). - Expected: the next water reminder still comes at its time; a
   "אחר כך" from before the restart still comes back.
8. **F25 G3** — a real package (≈ 3 min). Add › barcode › scan a product Kalil doesn't know → "צור מהתווית".
   - Expected: only the barcode is filled in; type the label (per 100 g) and how much you ate → "שמור ורשום"; it is on
     Today; scanning it again finds it.

## QA pass 1.4.1 (F29)
Owner, OnePlus 10T, Hebrew, Claude app signed in (~15 min). These are the Claude-app-side steps the builder can't run
(Goldfish 2026-11-11 #5); until they pass, the app's copy says the Project setup is "easier on a computer".
1. **F29 G3, F29 I2** — paste + photo in a new chat (≈ 3 min).
   1. Kalil › + › "צלם ב-Claude" (guide already seen). - Expected: the hint "הדבק בתחילת צ'אט חדש, צרף תמונה ושלח"
      shows, then Claude opens; Android shows its own "copied" notice (no second one from Kalil).
   2. In Claude: new chat → paste. - Expected: the whole text (~5,600 characters, first line `KALIL-INSTRUCTIONS v…`)
      lands in the message box, or as one pasted-text attachment Claude reads — not cut off.
   3. Attach a food photo → send. - Expected: one short Hebrew line and one `kalil` block at the end.
   4. Share → Kalil. - Expected: the review "ארוחה מ-Claude" with the items; Confirm saves once.
2. **F29 B4** — no block (≈ 2 min). In a chat *without* the pasted text, ask "אכלתי תפוח" → Share → Kalil.
   - Expected: "בתשובה הזו אין ארוחה לשמירה", the question line, "אם Claude לא קיבל את ההוראות…", [העתק הוראות];
     tap it → new chat → paste + send → the answer has a block.
3. **F29 U4 (a)** — a Project on the phone (≈ 4 min). In the Claude Android app, try to create a Project named "Kalil"
   and paste the instructions (Kalil › Settings › זיהוי אוכל › הגדרה חד-פעמית › העתק הוראות) into its instructions.
   - Record: possible on Android? (yes / only viewing / no).
4. **F29 U4 (b)** — the same on claude.ai on a computer, if step 3 wasn't possible (≈ 3 min).
5. **F29 U4 (c)** — a photo chat started from the Project on the phone, nothing pasted (≈ 2 min).
   - Expected: the answer ends with a `kalil` block. Then Kalil › הגדרה חד-פעמית › "הגדרתי את הפרויקט" →
     "צלם ב-Claude" only opens Claude (no hint, clipboard unchanged); "חזור להעתיק את ההוראות בכל צילום" undoes it.
6. **F29 M1** — a copied meal first (≈ 1 min). Copy a Claude answer with a block, go to Kalil, tap "צלם ב-Claude".
   - Expected: "העתקת ארוחה מ-Claude — להוסיף אותה?" with הוסף / "לא עכשיו — פתח את Claude".
7. **F29 V1-01** — a copied meal, Kalil closed, Snap from the widget or a meal reminder (≈ 2 min). Real window focus
   decides whether Android lets Kalil read the clipboard; Robolectric can only fake it.
   1. Copy a Claude answer with a `kalil` block (not imported yet). Swipe Kalil away from Recents (cold start).
   2. Tap the widget's "📷 צלם ב-Claude" (or the "📷 צלם ב-Claude" action of a meal reminder).
   - Expected: Kalil opens and asks "העתקת ארוחה מ-Claude — להוסיף אותה?" — Claude does **not** open by itself and
     the clipboard still holds the meal (long-press a text field › Paste to check). "לא עכשיו — פתח את Claude" then
     copies the instructions and opens Claude.
   3. With "הגדרתי את הפרויקט" on (step 5), repeat 1–2. - Expected: no question; Claude opens at once (V1-12).

## QA pass 1.4.2 (F30–F33)
Owner, OnePlus 10T, Hebrew. The device cases of 005 live in two protocols written with their tasks (A-20); run them here:
- **F30 G1, F30 G5, F30 E2** (Claude's receiver: image + text, the long text whole, the photo visible, its own Send tap;
  M-HANDOFF Q1–Q6) → [M-HANDOFF](#m-handoff--a-photo-straight-to-claude-005-t470-d-64-owner-oneplus-10t-hebrew--15-min).
  Q4 (direct share) is "skipped": T474 was skipped (A-22).
- **F30 G4** (the whole loop counted, Claude's part included; 3 meals OFF + 3 ON) →
  [M-LOOP](#m-loop--count-the-whole-snap-loop-005-t473-d-63-owner-oneplus-10t--20-min-over-a-day).
- F31–F33 have no owner-only cases (all automated, `ops/qa/coverage.md`).

## M-HANDOFF — a photo straight to Claude (005 T470, D-64; owner, OnePlus 10T, Hebrew, ≈ 15 min)
The experiment ships **OFF**. Kalil's side is unit-tested (the share: `image/jpeg`, Claude's package, a `content://`
photo, the instructions as text, the read grant; the fallbacks). What happens **inside Claude** can only be seen on the
phone: research §Unverified 1–4 and Amendment A-23 items 5–6. Answer each with **yes / no** in `ops/questions.md`
(the `[T470]` entries under "2026-11-12 — v1.4.2 (005) STEP 0"). The 1.4.1 route stays one tap away the whole time.

Setup: Claude app up to date and signed in. Kalil › Settings › זיהוי אוכל › turn on „ניסוי: שליחת תמונה ישירות
ל-Claude“. Note the Claude app version (Android Settings › Apps › Claude).

1. **F30 G5 — image + text, a new chat (unknowns 1 and 5).** Kalil › + › „צלם ב-Claude“ › צלם › take a food photo ›
   accept › „שלח ל-Claude“.
   - Q1 (yes/no): Claude opens with **both** the photo and the instructions text filled in?
   - Q5 (which): where does it land — a **new chat**, the last open chat, or a Kalil Project chat? (write which)
2. **F30 G5 — the long text (unknown 2).** In the same composer, scroll the text.
   - Q2 (yes/no): the whole text is there (first line `KALIL-INSTRUCTIONS v…`, ends with the Fields table), not cut
     off and not turned into an attachment Claude ignores? Also write the Claude version.
3. **F30 G5 — a photo Claude can see (unknown 3).** Send.
   - Q3 (yes/no): the answer describes the food in the photo (it was attached as an image, not as an unreadable file)
     and ends with a `kalil` block?
4. **F30 G5 — Claude's own Send tap (A-23 item 6).**
   - Q6 (yes/no): did you have to tap Send inside Claude yourself (Kalil can't send for you)?
5. **Back to Kalil.** Share Claude's answer → קליל → אשר. - Expected: the review, then Kalil asks once „זה עבד?“
   (after the first import). Answer it honestly — it shows in Settings › מתקדם › About › אבחון.
6. **From the gallery.** Repeat 1–3 with „מהגלריה“. - Expected: the same as with the camera.
7. **Direct-share target (unknown 4, T474 — optional).** In Claude, tap Share on an answer.
   - Q4 (yes/no): is קליל first (a direct-share target) in the share sheet? (If T474 was skipped: write "skipped".)
8. **The way back.** In the source sheet tap „לא עבד? העתק הוראות“. - Expected: exactly the 1.4.1 route (the
   instructions are copied, the paste hint shows, Claude opens). Turn the experiment off again unless all of Q1–Q3 are yes.

## M-LOOP — count the whole Snap loop (005 T473, D-63; owner, OnePlus 10T, ≈ 20 min over a day)
Kalil measures its own part (Settings › מתקדם › About › אבחון: "בדרך כלל" per route and the last loops with
"פעולות בקליל"). What happens inside Claude and the camera can't be seen by Kalil, so you count it here. The UI test
measured Kalil's taps: **ON 4** (Snap, צלם, שלח ל-Claude, אשר) vs **OFF 2** (Snap, אשר); Kalil records 5 vs 3 events
(the import is one more).
1. **F30 G4 — 3 meals with the experiment OFF** (the 1.4.1 route). For each: start the count at "צלם ב-Claude" in Kalil
   and stop at אשר. Count every tap and every app switch: in Claude (new chat / Project, paste, attach, camera, shutter,
   accept, send), Share, picking קליל, אשר.
   - Write: meal 1 = __ actions, meal 2 = __, meal 3 = __.
2. **F30 G4 — 3 meals with the experiment ON** (Settings › זיהוי אוכל › „ניסוי: שליחת תמונה ישירות ל-Claude“). The same
   count: Snap, צלם / מהגלריה, the camera's shutter and accept, „שלח ל-Claude“, Send in Claude, Share, קליל, אשר.
   - Write: meal 1 = __, meal 2 = __, meal 3 = __. Target (A-4): **≤ 9, and fewer than OFF**.
3. **Diagnostics.** Settings › מתקדם › About › אבחון. - Expected: two routes, each with „בדרך כלל“ and up to 7 rows;
   „שתף דוח“ opens the share sheet only when tapped. Share the report into `ops/feedback.md` (or a chat) with the six
   counts above — together they decide whether the handoff may default to ON in 1.4.3.

## QA pass 1.5.0 (F34–F36)
Owner, OnePlus 10T, Hebrew. Everything else of 006 is automated (`ops/qa/coverage.md`).
- **F35 U2 [D]** — a meal day of real use (≈ one day, no timer): before each meal open the meal's „+“ and look at
  „עכשיו בדרך כלל“, and look at the chips under the current meal on Today.
  1. Breakfast, lunch, a snack and dinner: are the suggestions what you would eat now? (yes / mostly / no)
  2. Did a bank food you never logged appear when you typed 2–3 letters (e.g. „תפ“, „קוטג“)? (yes / no — which?)
  3. Did any suggestion push a food you're trying to cut down? If so, „⋮ › אל תציע“ hid it, and Settings › מתקדם › „לא
     מוצעים“ lists it. (ok / not ok)
  4. „כמו אתמול“ as the first row: did one tap repeat yesterday's meal, and did Undo remove it? (yes / no)
  Write the answers to Claude; anything "no" becomes a bug with a regression test.

## QA pass 1.6.0 (F37–F40)
Owner, OnePlus 10T, Hebrew. Everything else of 007 is automated (`ops/qa/coverage.md`, `ops/qa/report-v1.6.0.md`).
- **F40 U2 [D]** — a real day on the phone (≈ one day, no timer). Expected result after each step in brackets.
  1. Breakfast by manual search: „+“ of breakfast › „הזנה ידנית“ › type 2–3 letters of something you eat (e.g. „קוט“)
     › pick it from the list › „רשום“. [the name, amount and values fill in; „מתוך: שלך“ or „מקור: …“ under the name; the
     entry shows on Today with Undo]
  2. A quick 350: a meal's „+“ › type 350 in the search › „רשום 350 קק״ל“. [logged as „קלוריות מהירות“; the message
     offers „בטל“ and „שמור לאוכל שלי“ — try „שמור לאוכל שלי“ › a name › it says „נשמר לאוכל שלי“]
  3. A barcode that isn't known (any package not in Open Food Facts) › „הזנה ידנית“. [the barcode line shows, „גם
     לשמור לאוכל שלי“ is on, „רשום“ without grams marks the grams; with grams it logs; scanning again finds it]
  4. A Claude round trip: „+“ › „צלם ב-Claude“ › send the photo in Claude › copy the answer › back to Kalil › „+“.
     [„הדבק ↩“ is highlighted (within 30 minutes); tapping it opens the review as before]
  5. Anything confusing on the way? Write it down (which screen, what you expected).
  Write the answers to Claude; anything "no" or confusing becomes a bug with a regression test.

## M-ROUND — several photos to Claude in one round (008 T550, FR-E27, D-77; owner, OnePlus 10T, Hebrew, ≈ 15 min)
Decides whether „שליחה מרובה“ (Settings › מתקדם, OFF) can be turned on by default. Before: two or three meals
snapped with „צלם לאחר כך“ during the day (they show as „ממתין לפרטים“).
1. Today › „לסגור את היום“ › „שלח הכל ל-Claude (3)“ with „שליחה מרובה“ **off**. [the text is on the clipboard;
   Claude opens with photo 1 and its line; back in Kalil the button reads „שלח תמונה 2 מתוך 3“; repeat until done]
2. In Claude, paste the clipboard text into the chat. [Claude answers one `kalil` block per photo, each with its
   `photo-…` ref] — yes / no (what did it do instead?)
3. Share the answer to Kalil. [„תמונה 1 מתוך 3“ with that photo on top; Confirm › the next one; after the last, the
   three entries show their kcal and lose „ממתין לפרטים“; no new meals appear]
4. Settings › מתקדם › „שליחה מרובה“ **on**; snap two more and repeat step 1. [Claude opens once with **both** photos
   and the text] — **Does Claude accept several photos with the text in one share?** yes / no
5. **Does Claude answer one block per ref?** yes / no (paste its answer to Claude-the-builder if not)
Write the answers to Claude; „yes, yes“ → the architect may turn „שליחה מרובה“ on by default in a later version.
- M-ROUND covers **F42 U2 [D]** (the round with real photos, both modes).

## QA pass 1.7.0 (F41–F45)
Owner, OnePlus 10T, Hebrew. Everything else of 008 is automated (`ops/qa/coverage.md`, `ops/qa/report-v1.7.0.md`).
Expected result after each step in brackets.
- **F45 U2 [D]** — the update, first (R41). Before: Settings › גיבוי › „גבה עכשיו“ and note the counts it shows.
  1. Install 1.7.0 over 1.6.0 (never uninstall). [Kalil opens on Today, your meals, water and weights are there; the
     next backup's counts equal or exceed the ones you noted]
- **F41 U2 [D]** — a real evening (≈ one evening).
  1. Leave dinner unlogged. At 21:00 the notification „סגירת היום“ comes. [it names the open meal(s); with one open
     meal it offers the known meal or „רגילה“, „לא אכלתי יותר“, „אחר כך“]
  2. Answer from the notification. [„נרשם“ with „בטל“ for 10 minutes; Today shows the meal with „בערך“]
  3. Open Today › „לסגור את היום“ › „סגור את היום“. [the footer reads „היום סגור ✓ · פתח מחדש“]
  4. „פתח מחדש“ › then History › today. [the day is open again; History's dot is hollow, then filled when closed]
- **F44 U2 [D]** — the next morning (before 12:00).
  1. Leave last evening's dinner open, open Today in the morning. [the top card „אתמול חסרים: ערב“ with „להשלים“]
  2. „להשלים“ › a size. [two taps; the card goes away; the meal shows on yesterday in History]
  3. Read the header chip and Progress › Insights › „ימים עם רישום“. [„השבוע: N מתוך M“ counts yesterday; 8 bars with
     numbers, no red]
  4. How does the copy feel — kind, neutral, pushy? Write it down.
  Write the answers to Claude; anything "no" or confusing becomes a bug with a regression test.


## M-DOSE — a real dose day (009 T573, F47 U2; owner, OnePlus 10T, Hebrew, ≈ one day)
Before: Settings › מתקדם › „מודולים נוספים“ › „ליווי טיפול תרופתי“ on (one statement, „הבנתי“), your medication added
with its day and time and the reminder on. Expected result after each step in brackets.
1. Lock the phone before the dose time and wait for the reminder. [the locked screen shows only „תזכורת מקליל“ — no
   medication name, no dose, no site]
2. Unlock and read it. [„הגיע הזמן לתרופה“ with the name and time; „נלקח“ and „אחר כך“]
3. Tap „נלקח“ from the notification. [the notification goes; Today's card shows one line „נלקח · <time>“ with „בטל“]
4. Open Today › the card. [the due line reads clearly; the dose shows only „כפי שנרשם“; „בטל“ in the change bar undoes (1.9, D11-04: the card has no „בטל“ of its own)]
5. Does any line, in the notification or the card, read as an instruction about the dose (take more, skip, change
   time)? yes / no — quote it if yes.
Write the answers to Claude; any "yes" in step 5 is an S1 bug.

## M-WALK — minutes of brisk walking (009 T564, F50 U2; owner, ≈ 25 min)
Before: „צעדים מ-Health Connect“ on in Settings; note the time.
1. Walk briskly for 20 minutes by a timer (no stops), phone in a pocket.
2. Back home, open Progress › אימונים (or Today › the steps tile). [„הליכה השבוע: N / goal דק׳“ grew by about 20]
3. Write: minutes shown for the walk = __ (expected 15–22; Health Connect may take a few minutes to sync).
Write the number to Claude; it goes into the build log.

## M-PDF — the visit summary as a PDF (009 T572, F52 U2; owner, ≈ 10 min)
Before: the module on with a few weeks of use.
1. Settings › „ליווי טיפול תרופתי“ › „סיכום לביקור“ › 4 שבועות, עברית › „שתף כ-PDF“ › save it to Files (or send it
   to yourself). [the share sheet opens; nothing is sent until you choose]
2. Open the PDF in two viewers (e.g. Files and Google Drive). [Hebrew reads right to left; the numbers (weights,
   „-0.4“, dates, 18:00) are whole and not reversed; every page has the footer and „עמוד X מתוך Y“]
3. Try to select a line of text. Write: selectable in viewer 1 = yes / no, viewer 2 = yes / no.
4. Repeat with „English“ and with „שתף כטקסט“ into a chat to yourself. [the same lines]
5. Read it as your doctor would: anything missing, wrong, or confusing? Write it down.
Write the answers to Claude; reversed numbers or a cut line is a bug with a regression test.

## QA pass 1.8.0 (F46–F52)
Everything else of 009 is automated (`ops/qa/coverage.md`, `ops/qa/report-v1.8.0.md`). Expected result in brackets.
- **F47 U2 [D]** — the owner's **M-DOSE** above (a real dose day, OnePlus 10T).
- **F50 U2 [D]** — the owner's **M-WALK** above (a timed 20-minute walk; the number goes into the build log).
- **F52 U2 [D]** — the owner's **M-PDF** above (two viewers, Hebrew and English, selectable or not).
- **F46 U2 [D]** — the architect: read the medication rule in `ops/claude-review-prompt.md` (FR-RX55), then on a day
  with a note that mentions "medication" read one hourly review run's messages. [no message mentions medication,
  doses, injections, side effects or appointments; the food, water and movement messages are as usual]
- **F48 U2 [D]** — the architect: read the care card („מתי לפנות לעזרה“, he + en, `med_help_*` strings) next to the
  leaflet sections it cites (US prescribing information §5 and §17, the EU package leaflet). [every line is there,
  nothing more; no diagnosis and no advice about the dose]

## QA pass 1.8.1 (F53–F57)
Everything else of 010 is automated (`ops/qa/coverage.md`, `ops/qa/report-v1.8.1.md`). Use invented medication names
and the text „כפי שנרשם“ for the dose. Expected result in brackets.
- **F53 I1 [D]** — Add a daily medication due at 09:00 after 09:00; when „כבר לקחת…?“ shows, swipe Kalil away from
  Recents and reopen. [the medication is saved, no dose row was written; the history is empty and „רשום מנה שלקחתי“
  offers the same question]
- **F53 U1 [D]** — Hand the phone to someone who has never used Kalil: "add a weekly medication you took this
  morning and log it". [done without help in under 2 minutes; they never type an amount]
- **F54 I1 [D]** — A weekly dose for today at 01:30; at 01:00 restart the phone and leave it. [the reminder rings at
  ≈ 01:30, the card asks about today's dose]
- **F54 U1 [D]** — A stranger sets a dose at 01:30, then reads the card in English and in Hebrew. [both say the dose
  is on the chosen day at night (A-22 wording), nobody expects it the next day]
- **F55 R1 [D]** — Change a weekly medication from Monday to Thursday, then tap „בטל“ in the snackbar. [the weekday,
  the dose text and the history are exactly as before the change]
- **F55 U1 [D]** — After a weekday change, open the visit summary in English and in Hebrew (text and PDF). [the
  counts before the change are under the old day, after it under the new; nothing reads as missed]
- **F56 E3 [D]** — Android 12–12L (API 31–32) only: Settings › Apps › Kalil › Alarms & reminders off. [reminders still arrive,
  maybe a few minutes late; no burst of notifications]
- **F56 I1 [D]** — Notifications denied, phone idle overnight (Doze). [in the morning Settings › Battery shows no
  unusual wake-ups for Kalil; no notification burst when it is opened]
- **F56 U1 [D]** — A stranger on a fresh install denies notifications twice. [Today and Settings › תזכורות say
  reminders are off and the button opens the system page; they can turn them on without help]
- **F57 M1 [D]** — Fresh install, Hebrew, female profile, run setup. [the wording fits the profile, „…“ quotes, RTL, numbers
  and units read left-to-right inside the sentence]
- **F57 E1 [D]** — Setup on a 360 dp wide screen with font size at 200 %. [every button can be reached by scrolling,
  no text is cut, targets ≥ 48 dp]
- **F57 I1 [D]** — Rotate the phone on the profile step after typing height and weight. [the values stay; the step
  stays]
- **F57 U1 [D]** — The whole first run as written: fresh install, English, no Claude, no GitHub. [setup → Today
  usable; no owner text anywhere; the update link opens the public Latest release]

## QA pass 1.9.0 (F60–F65)
Everything else of 011 is automated (`ops/qa/coverage.md`; the SC-H3/SC-H4 tap counts are in
`specs/011-calm-home/qa-flows.md` › SC-H4). Phone, current beta, Hebrew unless a step says English. Invented food names.
Expected result in brackets.
- **F60 E5 [D]** — TalkBack scroll.
  1. Turn TalkBack on; open the Food tab on a day with at least 10 entries.
  2. Scroll the list down and up with the two-finger gesture, three times.
  3. Turn TalkBack off and count the entries.
  [the same number of entries; no „נמחק“ bar appeared]
- **F60 I1 [D]** — A call while scrolling.
  1. Open the Food tab on a day with at least 10 entries; ask someone to call you.
  2. Keep flicking the list while the call arrives; answer, talk a few seconds, hang up.
  3. Go back to Kalil.
  [Food as it was, same entries; no „נמחק“ bar]
- **F61 E2 [D]** — The last item of a meal with a photo waiting.
  1. Tap „צלם לאחר כך“ on lunch and take a photo; add one food to lunch too.
  2. Open the food's editor and tap „מחק“.
  3. Tap „בטל“ on the bar.
  [the bar named the food; after „בטל“ the food is back and the photo is still „ממתין לפרטים“]
- **F61 I3 [D]** — Rotate with the bar showing.
  1. Delete a food from its editor; the bar says „נמחק: …“.
  2. Turn the phone to landscape and back.
  3. Tap „בטל“.
  [the same sentence after each turn; the food comes back once]
- **F61 U1 [D]** — SC-H6, a stranger.
  1. Hand the phone to someone who has never used Kalil, on the Food tab.
  2. Ask them to delete one food, then: "you deleted it by mistake — get it back".
  [they find „בטל“ on the bar, or „שינויים“ and „החזר“, without help, in under a minute]
- **F62 E4 [D]** — Across the 04:00 day start.
  1. At about 03:55 log a food.
  2. After 04:00 open „שינויים“, choose „אתמול“, tap „הסר“ on that log.
  [the food goes; today's list in „שינויים“ is unchanged]
- **F62 I2 [D]** — Undo during a backup.
  1. Settings › גיבוי › „גבה עכשיו“.
  2. While it runs, open „שינויים“ and tap „הסר“ on a food log.
  3. When both finish, restore that backup into a test install (not your daily one) and compare.
  [both finish without an error; the restored data has the food either fully there or fully gone]
- **F63 M1 [D]** — One tray, three ways.
  1. On Food tap lunch's „+ הוסף“.
  2. Add one food from the search („+“), one from „עכשיו בדרך כלל“ („+“), and type 150 for quick calories.
  3. Remove the quick calories with ✕, then „בטל“ on line 2.
  [three lines, one lunch total; after ✕ two lines; after „בטל“ three again]
- **F63 E2 [D]** — A long tray and a Claude import.
  1. Add 20 items to dinner, two of them 0 kcal (water with lemon, black coffee).
  2. Without leaving Add food, share a Claude answer into Kalil and import it.
  3. Go back to the tray and tap „סיום“.
  [the tray counts 20 and the total is right; the Claude items land in their meal; nothing lost]
- **F65 I2 [D]** — Predictive back and process death.
  1. Gesture navigation on. From home open Food, Water, Weight and Movement in turn; on each start a back swipe slowly
     and look, then finish it.
  2. Open the Water area; in developer options set "Don't keep activities" (or swipe Kalil away), reopen Kalil.
  [the back preview shows where it goes (home, or More if opened from More); after reopening Kalil the Water area or
  home shows, no crash, no data lost]
- **F65 U1 [D]** — A stranger finds things.
  1. Hand the phone to someone who has never used Kalil, on home.
  2. Ask: "what did I eat for lunch yesterday?", then "how much did I drink today, drink by drink?".
  [they open Food and step back a day, then the Water card, without help]
- **F65 G4 (device extra, SC-H4 micro)** — A micro-exercise from home.
  1. On home tap the Movement card.
  2. Tap the micro-exercise „בוצע“.
  [2 taps; the day's micro count goes up by one; the bar says so with „בטל“]
- **F65 G3 (device extra, weigh-in)** — From home tap „שקילה“, type a weight, „שמור“.
  [2 taps; the Weight card shows it; the bar says „משקל: …“ with „בטל“]

## QA pass 1.9.1 finish — journeys (J1–J20, device parts)

The automated parts are the `J##` tests (grep the test names). These are what only a phone can show.

- **J1 [D]** — First run, he, notifications denied, no Claude app.
  1. On a test phone without the Claude app: uninstall Kalil, install the beta, open it.
  2. Welcome → „עברית“ → „התחל“ → pick a folder → type birth year, height, weight → goal → day → on the
     notifications step tap „אפשר התראות“ and answer **Don't allow** in Android's dialog → „אחר כך“ → continue.
  [home shows the hero with the target, the Food/Water/Weight cards and no "+"; a status line „דבר אחד לראות ›“ whose
  sheet says reminders can't reach you with „לתקן“; More has no Claude row; RTL with the numbers LTR]
- **J4 [D]** — The camera barcode in a lunch tray.
  1. Food → lunch „+ הוסף“ → search and „+“ two foods → quick calories 150 → the barcode button → scan a real
     product (e.g. cottage cheese).
  2. Remove one line with ✕ → „סיום“ → open Food and edit one item's amount.
  [the scanned product joins the tray with its name; the tray, home's Food card and Food's day total show the same
  number (rounded the same way); after the edit the total moves by that item's change]
- **J5 [D]** — The real share sheet.
  1. In the Claude app send a meal photo with two foods; on its answer tap Share → Kalil.
  2. „אישור“ → Food: open the meal, change one item's amount, „סיום“; open it again → „כל הארוחה“ ×2 → „שמור“.
  [one row badged „מ-Claude“; both items double; „שינויים“ lists the import and two edits]
- **J10 [D]** — TalkBack over a long day: see QA pass 1.9.0 F60 E5 (20 entries, explore by touch, nothing deleted).
- **J16 [D]** — The real notification shade.
  1. Let the water reminder ring (or wait for it); in the shade tap „+250“ (or the last amount).
  2. Open Kalil → the bar / „שינויים“.
  [one cup more; „שינויים“ lists it; its „בטל“ removes exactly that cup]
- **J17 [D]** — see M-DOSE (a dose from the card and from the notification; off hides it).
- **J18 [D]** — Reinstall and restore.
  1. On a test phone with a few days of data and some changes in „שינויים“: Settings › גיבוי › „גבה עכשיו“.
  2. Uninstall Kalil, install the beta again, open it → „שחזר מגיבוי“ → the same folder → „החלף“.
  [the same days, meals, water and weights as before; „שינויים“ is empty with the line „השחזור החליף את הנתונים…“;
  home shows the „מסך „היום“ התחדש“ card once — after „הבנתי“ it never comes back]

## QA pass 1.9.1 finish — Phase 5 visual fixes (device checks)
- **P5-06 [D]** — A signed weight change in Hebrew (BUG-085, F1-52).
  1. On a phone with at least 8 days of weigh-ins whose trend went down: Settings › שפה › „עברית“.
  2. Look at Progress › „משקל“ (the 7-day and 30-day tiles), home's Weight card (its week change) and the weekly
     review card on Progress.
  [every change reads with the minus on the left of the number as one run: „-0.4 ק״ג“ / „−0.4“, never „0.4-“; a gain
  reads „+0.3 ק״ג“; switching to English shows „-0.4 kg“]
- **P5-01…P5-07 [D]** — 200 % text (BUG-079…081, 083, 084). Settings › Display › Font size to the largest (and
  Display size large), Hebrew.
  1. Home: the greeting on its own line, „השבוע: 3 מתוך 3“ on one line; area cards with the pill under the text.
  2. Close the day (Food › „סגור את היום“) → home: no „רשום ארוחה“ next step; the Food card's „היום סגור ✓ · פתח מחדש“
     under the text.
  3. Food: item names in one or two lines, the kcal under the name; „לא נרשם — …“ as a sentence with its button under
     it; Food's 📅: the legend wraps whole words.
  4. „שינויים“: each row's sentence full width, its button under it.
  [no word broken mid-word anywhere; every button still ≥ 48 dp and tappable]

## QA pass 1.9.1 finish — integrations (I02, I05, I07–I10, device parts)

The automated parts are the tests named in `ops/qa/finish-1.9.1.json` › I01–I10. These need a real phone, the real
GitHub repo, Health Connect, a home-screen widget, the camera or the installer.

- **I02 [D]** — The data repo sync against the real GitHub.
  1. Settings › Claude › connect a throwaway repo that is **public** → „עדכן עכשיו“.
     [the plain error that the repo is public; nothing pushed — the repo has no new commit]
  2. Switch to the real private repo → „עדכן עכשיו“.
     [a commit appears; the `days/` files have no `change_journal` and no `med*` keys]
- **I05 [D]** — Health Connect on the phone.
  1. Install Health Connect; Kalil › Settings › אימונים: turn on steps and weight, grant both.
  2. Add a weight of 84.0 in Health Connect (or the scale's app); open Kalil.
     [the Weight card shows 84.0; „שינויים“ lists „משקל: 84.0“ with „מ-Health Connect“]
  3. Its „הסר“ in „שינויים“, then pull to refresh / reopen Kalil after a minute.
     [84.0 stays removed — the same record is not imported again]
  4. In Health Connect revoke Kalil's weight permission; open Kalil › Settings.
     [a plain explanation with „פתח הרשאות“; the switch does not silently stay on; no crash]
  5. Walk 200 steps and wait for the sync. [the Movement area shows the steps; nothing in „שינויים“ for steps]
- **I07 [D]** — A real reboot.
  1. Set a water reminder 10 minutes from now and the close-day question at the next round time; restart the phone;
     do not open Kalil. [both notifications arrive on time, once each]
  2. `adb shell cmd jobscheduler run -f app.kalil.beta 0` (or wait a day) → „שינויים“ › „עוד ימים“.
     [nothing older than 30 days; the newer days are all there]
- **I08 [D]** — The widget, the Quick Settings tile and the launcher shortcut.
  1. Add the Kalil water widget and the checklist widget; tap the widget's cup.
     [the widget updates; „שינויים“ shows the drink with „מהווידג׳ט“; its „הסר“ removes it]
  2. Pull down Quick Settings › the Kalil water tile. [one drink logged; „שינויים“: „מהווידג׳ט“]
  3. Long-press the Kalil icon › „צלם לאחר כך“; take a photo.
     [Kalil opens on the meal by the clock; the photo waits as „ממתין לפרטים“; the bar names it]
  4. Close the day, then tap a latte cup on the widget. [nothing saved; a notification says the day is closed and
     opens Kalil]
- **I09 [D]** — Barcode with the camera denied (Google's scanner and the camera app own the permission).
  1. Settings › Apps › Google Play services › Permissions › Camera → Don't allow (and the same for the camera app).
  2. Kalil › Food › „+ הוסף“ › „סרוק ברקוד“. [no crash; „המצלמה לא נפתחה, או שלא צולמה תמונה. אפשר לסרוק שוב, או
     לחזור ולהוסיף את האוכל בדרך אחרת.“ with „סרוק שוב“; Back returns to Add food and its other ways; nothing written]
  3. „סרוק שוב“ — the camera app refuses again. [back in Kalil with the same message; the tray unchanged] (F1-64)
  4. Allow the camera again and scan a known product. [the product opens; Log adds it to the tray]
- **I10 [D]** — Update link, the public app next to the beta, a crash report.
  1. In app.kalil.beta tap Settings › אודות › „עדכון“. [the browser opens the public repo's Latest release with
     `kalil.apk` and its SHA-256]
  2. Install `kalil.apk` (app.kalil) next to the beta; Welcome › restore › the same folder.
     [it finds the beta's backup, says which Kalil wrote it, restores; each app then writes its own files]
  3. Settings › מתקדם › diagnostics › share the last crash report (or force one in the debug build).
     [a share sheet with one file from Kalil's private storage; the text has no medication names]

## QA pass 1.9.1 finish — flow gaps (device parts)
Each step: what to do, then [what you should see]. The automated part of each case is in `ops/qa/coverage.md`.
- **F13 I1 [D]** — An update install that doesn't finish.
  1. Download a newer `kalil.apk`; start the install and press Cancel at the installer. [nothing changes]
  2. Open Kalil. [the old version opens with all his data: today's food, weight, „שינויים“]
  3. Install again, to the end. [the new version, the same data; What's new once]
  4. Repeat 1 with the battery saver on and the phone switched off mid-install; turn it on, open Kalil.
     [the old or the new version opens, never an empty app; all data there]
- **F13 U1 [A+D]** — The first update (device part).
  1. Settings › אודות › „עדכון“. [the browser shows the public repo's Latest release with `kalil.apk` and SHA-256]
  2. Install it over the current version. [What's new in Hebrew, this version's items, once; „הבנתי“ ends it]
- **F19 U1 [D]** — The first widget.
  1. Long-press the home screen › Widgets › Kalil › add the checklist widget.
     [the picker preview and the first render show today's meals, water and weigh-in — never a blank "loading"]
  2. Tap the widget. [Kalil opens on home]
  3. Switch to Hebrew and the dark theme; look at the widget. [RTL, readable, the same numbers]
- **F62 U1 [A+D]** — A stranger undoes an older change (device part).
  1. Log breakfast, then four more changes (a cup, a lunch, a weigh-in, a snack). Hand the phone to someone who has
     never used Kalil: "undo this morning's breakfast". [done without help in under a minute, through the bar's
     „שינויים“ › the breakfast row's „הסר“; the other four stay]
  2. TalkBack on, the same task. [each row's button says „הסר“ and the change's name]
- **F60 U1 [A+D]** — No gesture deletes (device part).
  1. Log eight foods today. Hand the phone to someone who has never used Kalil: "scroll Food fast, up and down, and
     try to swipe rows away". [nothing is deleted; no bar sentence about a delete; „שינויים“ has nothing new]
  2. Ask them to delete one food. [they find ⋮ › „מחק“ (2 taps); the bar says „נמחק: …“ with „בטל“]

## QA pass 1.9.1 finish — quality (Q03–Q07, device parts)
- **Q03 [D]** — Cold start to home not slower than 1.8.1 (SC-H5). USB debugging on, the phone charged, nothing else open.
  1. With 1.8.1 installed and a week of his data: `android/scripts/perf.sh app.kalil` → note the five TotalTime values
     and their median. [all five under 1,500 ms]
  2. Install 1.9.1 over it (same data); open it once and close it (the first run after an update builds caches).
  3. `android/scripts/perf.sh app.kalil` again. [median not above step 1's median; each run under 1,500 ms]
  4. Cold-open Kalil by hand three times. [home's hero and the area cards appear together, no blank frame or jump]
- **Q04 [D]** — „שינויים“ with many changes scrolls smoothly.
  1. Debug build: log 30 cups of water in a row (the water pill), then open the bar's „שינויים“.
  2. `adb shell dumpsys gfxinfo app.kalil.beta reset`; fling the list to the end and back five times;
     `adb shell dumpsys gfxinfo app.kalil.beta`. [janky frames under 5 %; no visible stutter]
- **Q05 [D]** — No main-thread disk reads on the phone.
  1. Developer options › „Strict mode enabled“ on.
  2. Cold-open Kalil; visit Today, Food, Progress, More and each place in More; open „שינויים“; add a cup; log a meal.
     [the screen never flashes red]
  3. Turn „Strict mode enabled“ off again.
- **Q07 [D]** — Offline.
  1. Airplane mode on (Wi-Fi off). Log a meal from Add food (search the bank), a cup, a weigh-in; undo one from
     „שינויים“; open Progress and the Weekly Story. [all work; nothing waits on the network]
  2. Scan a barcode Kalil doesn't know. [„אין חיבור לחיפוש המוצר…“ with Retry and the fields to fill in; nothing
     lost]
  3. Settings › „חיבור ל-Claude“ › „עדכן עכשיו“ (only when the data repo is connected). [„אין אינטרנט כרגע. ננסה
     שוב לבד.“; no crash]
  4. Airplane mode off; wait a minute. [the sync runs by itself; the data repo has the changes]

## QA pass 1.9.2 — corrupt database (F70, T631, A-5 [D]) · debug build only, ~10 min
The Robolectric fixture already reaches Room's corruption callback (`F70CorruptDatabaseTest`); this checks the real
device path once. Use a debug build with a backup folder set and a fresh backup in it.
1. Settings › Backups › Back up now. Close Kalil and swipe it away.
2. `adb shell run-as app.kalil.debug sh -c 'printf "%0100d" 0 | dd of=databases/kalil.db bs=1 count=100 conv=notrunc'`
   (100 bytes of junk over the header; replace the package with the build's id).
3. Open Kalil → „לא הצלחנו לפתוח את הנתונים“ (never Today, never onboarding).
4. `adb shell run-as app.kalil.debug ls -R files/corrupt` → one `<stamp>/kalil.db` and `PENDING`.
5. „שתף עותק לבדיקה“ → the share sheet offers `kalil.db` (or `kalil-db.zip`); cancel it.
6. „שחזר מהגיבוי האחרון“ → Today with the data from step 1; `files/corrupt/<stamp>/kalil.db` is still there; `PENDING`
   is gone. Settings › Backups › Back up now works again.

## QA pass 1.9.2 — watch, sleep line and the rest (F66–F69 [D], T633) · ~25 min
Test data only from **Health Connect Toolbox** (Google's test app, installed on the test phone) or a second app on a
**test account** — never the owner's real Health Connect data (A-26). Current beta, Hebrew. Expected result in brackets.
Everything else of F66–F70 is automated (`ops/qa/coverage.md`).
- **F66 R4 [D]** (A-29) — A deleted watch session after a Replace restore.
  1. Health Connect Toolbox › Insert data › Exercise session: running, today 07:10–07:42.
  2. Settings › „בריאות ושעון“ › turn on „אימונים מהשעון“ and allow; open Movement.
  [the 32-min run is there with the watch mark]
  3. Settings › Backups › Back up now.
  4. In Movement tap the run › „מחק“.
  [the run is gone; „בטל“ on the bar]
  5. Settings › Backups › Restore › the backup from step 3 › „החלף“ (Replace).
  6. Close Kalil and open it again; open Movement.
  [the run may be back: the backup is the truth and its tombstones replace the phone's. Delete it again → it stays gone
  after the next app open. Documented in the changelog's known issues, no code.]
- **F67 I1 [D]** — No reminder after a watch run, with Kalil killed.
  1. Movement › plan: a workout today at a time 10 minutes from now.
  2. Settings › „בריאות ושעון“: watch workouts on; allow background reading if the phone offers it.
  3. Health Connect Toolbox › Insert data › Exercise session: running, today, 30 minutes ending now.
  4. Swipe Kalil away from recents and wait past the plan time (and past 19:00 for the nudge).
  [no planned-workout reminder and no 19:00 nudge; on the next open Movement shows the run once.
  Without the background permission: the reminder posts as in 1.9.1 — no crash]

## QA pass 1.9.3 — bubble placements (T645, SC-B3 [D]) · ~15 min
Current beta, light and dark, Hebrew and English, once at the largest font (200 %). Expected in brackets. One bubble
per screen; never in the same row as, or within a finger's width (48 dp) of, a kcal / kg / g / protein / BMI number.
Automated: `T645BubblePlacementTest` (74 cases, 100 % + 200 %), goldens in `BubblePlacementScreenshotTest` and the
re-recorded Welcome, Water, Movement, Claude problem, photo sheet, corrupt data and changes-sheet goldens.
- [ ] Fresh install → Welcome [WELCOME large above „קליל“ + „קליל. ושבע.“]; Your day [MORNING large]; the next steps
  [no bubble]; the last step „Claude מזהה בשבילך“ [NICE_JOB large].
- [ ] Today normal and Travel [no bubble]; Sick [SICK_DAY in the calm card]; Break [BREAK]; Sick with the medication
  module on [no bubble — the medication card]. A celebration [no bubble].
- [ ] Water and Movement areas [small bubble beside the title]; Weight with weigh-ins [none]; a new install's Weight
  area [WEIGHT large above „שקילה“]; Food and Progress headers [none].
- [ ] Food › a day with nothing logged [FOOD between the meals and the totals line, far from „0 קק״ל“].
- [ ] Progress with no weigh-ins, and Insights in the first week [PROGRESS]; with a trend [none].
- [ ] Settings › Backups [BACKUP on the title]; My day [FASTING]; Workouts [WATCH]; every other place [none].
- [ ] Claude feed connected and empty [THINKING]; Claude feed **not connected** (no data repo set up) [THINKING too,
  DS-4]; a Claude answer with no meal [OOPS]; a Claude meal with kcal [none].
- [ ] Close the day with every meal logged [CLOSED beside the title]; with open meals or the medication module [none].
- [ ] Photo sheet „שליחת תמונת ארוחה ל-Claude“ [PHOTO]. „בא לי לנשנש“ wait with Claude's ideas row [CRAVING beside
  10:00]; without that row [none].
- [ ] „שינויים“ on a day with no changes [SETTINGS above „אין שינויים ביום הזה“].
- [ ] Damaged database (QA pass 1.9.2 steps 1–3) [SAFE]; after a failed restore [OOPS]; newer data [SAFE].
- [ ] Every medication screen, card, task and notification [never a bubble]. TalkBack over each placed screen [every bubble
  is skipped — all T645 bubbles are decorative].

## QA pass 1.9.3 — icon, colours, about (F71–F76 [D], T650) · ~25 min
Current 1.9.3 beta (`app.kalil.beta`), plus the alpha (debug, `app.kalil.dev`) for step F71 R1's side-by-side check. A
test phone with no real data, or the owner's phone only where a step says so. Expected result in brackets. Everything
else of F71–F76 is automated (`ops/qa/coverage.md`, report `ops/qa/report-1.9.3.md`).
- **F71 G1 [D]** — The launcher icon.
  1. Install the 1.9.3 beta. Go to the home screen; light wallpaper, then a dark one.
  [the round bubble on the ink gradient, readable at the normal icon size, on both wallpapers]
  2. On a Samsung (One UI) phone, or with a second launcher installed (e.g. a Pixel-style one), repeat step 1.
  [the same icon, the mask may differ (circle / squircle); nothing cut off]
- **F71 G2 [D]** — The themed icon (Android 13+).
  1. Settings › Wallpaper & style › „Themed icons“ on. Go back to the home screen.
  [Kalil's icon is the one-colour bubble tinted like the other themed icons; no ink square, no face holes missing]
  2. Turn themed icons off. [the colour icon is back]
- **F71 I2 [D]** — A cold start killed during the blink.
  1. Swipe Kalil away from recents. Tap the launcher icon and, within half a second, swipe it away again.
  2. Tap the icon again.
  [the splash (ink), one blink, then Today — no frozen overlay, no second blink, no crash report]
- **F71 R1 [D]** — Reinstall over 1.9.2 keeps the data (owner's phone allowed: install over, never uninstall).
  1. With 1.9.2-beta.116 installed and today's food logged, install the 1.9.3 beta over it (no uninstall).
  [the launcher icon changes to the bubble (some launchers need a minute or a restart); Today shows the same food,
  weight and target as before the install]
  2. Install the alpha next to it. [two icons: the alpha's on slate grey and named „Kalil (alpha)“, the daily one on ink]
- **F71 U1 [D]** — A stranger finds the app.
  1. Hand the phone after onboarding to someone who has not seen Kalil; ask "open the app you just set up".
  [they find it by the bubble within a few seconds; note what they say it looks like]
- **F73 U1 [D]** — A stranger reads every button.
  1. Font size at the largest (200 %). Theme „קליל“, light. Ask a stranger to read aloud every button on Today, Food,
     Settings › „היעד שלי“ and „על קליל“.
  [every button text is read without squinting; no mint text on cream anywhere]
  2. Dark mode on; repeat. [the same]
- **F76 R2 [D]** — Back from a link keeps the place.
  1. Today: scroll down a little so the ring is half visible; tap „איך זה מחושב?“.
  [„איך קליל מחשב“ opens at the daily calories section]
  2. Press Back. [Today, at the same scroll position]
  3. Progress › „יעדים“: scroll to the bottom; tap „איך זה מחושב?“, then Back.
  [the weekly learning section opened; Back returns to Progress at the bottom, not the top]
- **F76 U1 [D]** — A stranger explains their target.
  1. Give a stranger a test profile (90 kg, 180 cm, 35, light activity, goal 80, 0.5 kg a week). They open More ›
     „על קליל“ › „איך קליל מחשב“ and read for two minutes.
  2. Ask: "where does your daily number come from?"
  [in one sentence they name what keeps the weight (from height, weight, age and activity) minus a safe amount for
  0.5 kg a week, never below the floor; note any word they stumble on]

## QA pass 1.9.3 — edge-to-edge and the window (R-3, R-9, R-10, R-12; BUG-119; drift D13-05) · ~20 min
Current 1.9.3 beta on a real phone. Robolectric only simulates insets (40/48/500 dp), so these steps are the device
proof. Expected result in brackets. Do steps 1–2 twice: once with **gesture navigation**, once with **3-button
navigation** (Settings › System › Gestures / Navigation mode), each at font 100 % and at the largest (200 %).
1. Open, one after another: More › „על קליל“ (all three pages), Settings › „היעד שלי“ › „בדיקת בטיחות“, More, the Water
   area and Food. Scroll each to the bottom.
   [nothing hides under the status bar or the navigation bar / gesture handle; the last button is fully tappable above
   the bar; no grey or black band where the app should draw behind the bars]
2. The damaged-data screen (debug build: QA pass 1.9.2 steps 1–3).
   [the heading is below the status bar and „התחל מחדש“ is above the navigation bar]
3. Keyboard over fields: font 200 %, Settings › „היעד שלי“ › tap the goal weight field; then Food › „+ הוסף“ › manual
   entry › tap the calories field.
   [the focused field moves above the keyboard and stays visible while typing; the save button can be reached by
   scrolling; nothing is covered by the keyboard]
4. Status-bar icon colour: the phone in **light** system mode, Kalil › Settings › „מראה“ › „כהה“ / Appearance › Dark. Go back to
   Today. Then the phone in dark mode with Kalil on Light.
   [the clock, battery and navigation icons are readable in both: light icons on the dark app, dark icons on the light
   app — they follow Kalil's own setting, not the phone's]
5. Recents snapshot of the safety check: open Settings › „היעד שלי“ › „בדיקת בטיחות“, tick one answer, press the Recents
   button (or swipe up and hold).
   [Kalil's card in Recents is blank (FLAG_SECURE), no answer visible; a screenshot of that screen is refused]
6. Leave the safety check (Back) and open Recents again.
   [Kalil's card shows the screen normally again — only the safety check is hidden]

## Performance 1.9.4 (T685, SC-V4 [D]) · device only, ~40 min
No device on the build machine: the frame times, Today's first render, log → UI and the APK size are measured here.
Use the same phone for both versions. Set up the benchmark app once (restore a backup, so the runs measure Today and
Food, not onboarding). Expected result in brackets.
1. **Baseline on 1.9.3** (before the 1.9.4 beta is installed): from `android/`, on the 1.9.3 tag,
   `./gradlew :benchmark:connectedBenchmarkAndroidTest -P android.testInstrumentationRunnerArguments.class=app.kalil.benchmark.TodayBenchmark`.
   Note `frameDurationCpuMs` P50/P90/P99 and `frameOverrunMs` for `scrollToday`, and `timeToInitialDisplayMs` for
   `startupToToday`. (1.9.3 has no Food scroll; scroll Food by hand with "Profile HWUI rendering" on as its baseline.)
2. **1.9.4:** the same command on the 1.9.4 branch, then with `…class=app.kalil.benchmark.FoodBenchmark`.
   [Today and Food scrolls: < 5 % janky frames (frameOverrunMs > 0), no frozen frame (> 700 ms); P90 not worse than
   step 1 by more than 10 %; startup median < 1.5 s]
3. **Today renders in < 300 ms:** cold start (`startupToToday`) — `timeToFullDisplayMs` minus `timeToInitialDisplayMs`,
   or Perfetto: the first frame with Today's hero after the Activity starts. [< 300 ms]
4. **Log → UI in < 100 ms:** Perfetto trace (System Tracing quick tile, "view" + "gfx" categories), tap the water „+N“
   pill on Today, then a „+“ › usual item. Measure from the input event to the frame where the number changes.
   [< 100 ms each]
5. **Infinite transitions off-screen:** Food with the "now" meal, „פרופיל רינדור GPU“ (Profile HWUI rendering) on
   screen bars; scroll the now meal and the header bubble out of view and wait 5 s; switch Reduce motion on and look
   at Today's water tile. [no bars drawn while nothing on screen moves; none under reduce motion]
6. **APK size:** the 1.9.4 release APK (Actions › release, D-92) vs the 1.9.3 beta 21,758,204 bytes. [note the delta
   in the build log; under the 30 MB budget]
7. **Transitions (T683) on the phone:** a Today tile and a More tile → its area, then back with the edge swipe held
   halfway and released / cancelled; Progress › ⤢ full view, the same back swipe; repeat with Reduce motion on.
   [the tile grows into the area and shrinks back with the finger; the full view slides out toward the end side (left in
   Hebrew); with Reduce motion only fades — nothing slides or shrinks, also halfway through the swipe]

**Record the numbers (BUG-187, SC-V4 — still to measure on the owner's phone; fill in, then copy the line into
`ops/qa/report-1.9.4.md` › SC-V4):**

| Measure (step) | Budget | 1.9.3 | 1.9.4 |
|---|---|---|---|
| `scrollToday` `frameDurationCpuMs` P50 / P90 / P99 (1, 2) | P90 ≤ 1.9.3 + 10 % | | |
| `scrollToday` janky frames (`frameOverrunMs` > 0) / frozen (> 700 ms) (2) | < 5 % / 0 | | |
| `FoodBenchmark` scroll P90, janky %, frozen (2) | < 5 % / 0 | (by hand) | |
| `startupToToday` `timeToInitialDisplayMs` median (2) | < 1.5 s | | |
| Today renders: full − initial display (3) | < 300 ms | | |
| Log → UI: water „+N“ / „+“ › usual (4) | < 100 ms each | | |
| Release APK size (6) | < 30 MB | 21,758,204 B | |

Phone, Android version, build and date: ______

## QA pass 1.9.4 (F77–F84 [D], T687) · ~35 min
The 1.9.4 build (alpha `app.kalil.dev` or the release `app.kalil`), a test phone with no real data (restore the 60-day
fixture backup or log a few days by hand) unless a step says otherwise. "A stranger" = someone who has never seen Kalil,
Hebrew UI, no help given; note where they hesitate. Expected result in brackets. Everything else of F77–F84 is
automated (`ops/qa/coverage.md`, report `ops/qa/report-1.9.4.md`).
- **F77 E7 [D]** — Gesture navigation and 3-button navigation.
  1. Settings › System › Gestures › System navigation › Gesture navigation. Open Kalil, go through Today, Food,
     Progress and More; scroll each to the bottom. [the floating pill and the „+“ sit above the gesture handle, nothing
     under it; the last row scrolls fully above the pill]
  2. Switch to 3-button navigation and repeat step 1. [the pill clears the button bar; the same last-row check]
  3. Rotate to landscape on Today with each mode. [the pill still clears the system bar; no overlap with the buttons]
- **F77 U1 [D]** — A stranger finds Add and a trend.
  1. Hand the phone on Today: "Add the yogurt you just ate." [they find the „+“ (or Food's „+ הוסף“) without help]
  2. "Where can you see how your weight changed?" [they open Progress (or the weight tile) without help]
- **F78 U3 [D]** — A stranger reads the hero.
  1. On Today with lunch logged, ask: "What does the big number on the ring mean?" [„820 קק״ל נשארו“ read as "what is
     left to eat today", not as "eaten" or "burned"]
  2. Tap „מה הטבעות אומרות“ and ask the same about the small ring. [read as protein against the target]
- **F81 U1 [D]** — A stranger finds a day's value.
  1. On Progress › Calories, ask: "How much did you eat last Tuesday?" [≤ 2 taps: a tap on Tuesday's bar shows the
     readout, or ⤢ and the table's row; the value matches Food for that day]
  2. Repeat on Weight for a day with a weigh-in. [the readout shows that day's weight and the trend]
- **F82 U1 [D]** — Tile → area reads as "this card opened".
  1. Today › the water tile. Watch the transition. [the tile grows into the Water area; it reads as the same card
     opening, not a new screen sliding in]
  2. Back (edge swipe), then the weight, movement and fasting tiles the same way. [each returns into its own tile]
  3. Reduce motion on (Settings › Accessibility › Remove animations); repeat step 1. [a fade only]
- **F83 U1 [D]** — Day one, morning.
  1. Fresh install (alpha), finish onboarding before 11:00 and open Food. [the morning page: the large bubble, „יום
     חדש, דף נקי“, „צלם ארוחה“ and the line under it; the stranger says what they would do next without help]
  2. Tap „צלם ארוחה“ and take a photo of anything. [the photo is kept for later (no AI on the phone), the meal shows
     „ממתין לפרטים“; nothing else asked]
- **F84 U1 [D]** — A TalkBack-only run.
  1. TalkBack on, screen curtain on (three-finger triple tap). On Today swipe through the hero. [one node reads the
     calories left of the target, then protein; the tiles read their area, value and action]
  2. Add a food: the „+“ (double tap) › Add › type „יוגורט“ › its „+“ › „סיום“. [each step is announced; the save is
     confirmed by the change bar's words]
  3. Progress › Calories: focus the chart, use the "previous day" / "next day" actions. [each day's value and target
     are read; a day not counted says why]

## QA pass 1.9.6 — data charts (F85–F90 [D], T716) · ~30 min
- **F85 U1 [D]** — A stranger reads a day from the card.
  1. On Progress › Calories (WEEK), ask: "How much did you eat on Tuesday?" [≤ 2 taps: a tap on Tuesday's bar shows
     the readout with the value; it matches Food for that day; the crosshair and one tick]
  2. Movement area: point at the quick-exercises chart and ask the same for yesterday. [the bar's readout, „פעמים“]
- **F86 U1 [D]** — Zoom in landscape, no instructions.
  1. Progress › Weight › ⤢, turn the phone sideways. Ask: "Show me only last week, then everything again." [a pinch
     zooms in and „הכל“ appears; a double-tap or „הכל“ returns to the whole range; today stays on the right]
- **F87 U1 [D]** — The date reads as an estimate.
  1. Progress › Weight: read the date line aloud, then „איך חישבתי“. Ask the owner how sure the date is. [he says it is
     an estimate that moves with his weigh-ins, not a promise; no red, no warning]
- **F88 U1 [D]** — The energy tile in his own words.
  1. Progress › Calories › ⤢: read the „מאזן משוער“ tile, then its „איך חישבתי“. Ask him to explain the tile back.
     [eaten minus the estimated burn learned from his own weigh-ins, per day; never "burned" from the watch]
- **F89 U1 [D]** — The week the weight went up.
  1. Progress › Weight › ⤢, scroll to „קלוריות ומשקל יחד“ (QUARTER). Ask: "What did you eat the week your weight went
     up?" [a tap on that week shows both values in one readout; both plots mark the same week]
- **F90 U1 [D]** — A TalkBack-only run.
  1. TalkBack on, screen curtain on. Progress › Weight: focus the chart. [the summary reads average, lowest, highest,
     latest, then the pace and the date sentence]
  2. Open the actions menu (three-finger tap or swipe up-then-right) › „פתח את הטבלה“. [the full view opens at the
     table; rows are read day by day]
- **Performance 1.9.6 (SC-D5, F90 E1; questions #9)** — device only, ~20 min. On the reference phone with a year of
  weigh-ins in the benchmark build: `./gradlew :benchmark:connectedBenchmarkAndroidTest
  -P android.testInstrumentationRunnerArguments.class=app.kalil.benchmark.ChartsBenchmark`. [`scrubWeightYear`:
  janky frames < 5 %, no frozen frames; compare with `FoodBenchmark` from "Performance 1.9.4" on the same phone]
- **Owner check 1.9.6** — ~10 min.
  1. Install 1.9.6-beta.120 **over** 1.9.5 (never uninstall). [your data is all there: Today, Food, Weight, backups]
  2. Progress › Weight: read the pace tile and the date line in Hebrew. [the minus comes first: „‎−0.4‎ ק״ג“, and the
     share reads „0.5%“ — the test pictures show the minus after the number; the phone is the real check]
  3. Progress › Calories › ⤢: the dashed line, „מאזן משוער“, „לעומת …“, and „קלוריות ומשקל יחד“ below the split.
  4. Movement: the quick-exercises chart in the workouts card; Water: the 7-day line ends on the right.

## Owner check 1.10.0 — the first public release (D-92) · ~20 min
Do this after **Actions › release** is green and Releases › Latest shows `v1.10.0`.
1. On the phone open github.com/tomerar/kalil/releases/latest. [the release is `v1.10.0`; `kalil.apk` and
   `kalil.apk.sha256` are listed; the notes are the CHANGELOG 1.10.0 section]
2. **Kalil beta** (your current app): Settings › My backup › **Back up now**. [the backup card says just now]
3. Install `kalil.apk` — **next to** the beta, never uninstall the beta first. [two apps: "Kalil" and "Kalil beta"]
4. Open **Kalil**: at the start choose „Restore from backup“ → the same folder → the beta's file
   (`kalil-app.kalil.beta-latest.json`) → Restore. [Today, Food, Progress and the medication area show your data;
   More › About Kalil says 1.10.0]
5. Set again what a backup does not carry (`ops/install-guide.md` step 4): notifications and alarms, Battery ›
   Don't optimize, Settings › Health & watch, the GitHub token if you use the sync, widgets, Settings › Advanced ›
   Medication support. [a test reminder arrives; the medication area opens from More]
6. Only after 2–3 days of normal use: uninstall **Kalil beta**. [Kalil keeps all data]
7. Update check (any later release): install the next `kalil.apk` **over** Kalil. [no uninstall, data kept]

## Owner check 1.9.8 — the injection site and one entry per dose (T737–T739, BUG-207…BUG-212) · ~8 min
1. Install 1.9.8-beta.124 **over** 1.9.8-beta.123 or 1.9.7 (never uninstall). [all data there]
2. In the area tap the site chip („האחרונה: …“) → History opens. Tap last week's dose → „שנה שעה או מקום“ → the sheet
   shows its own time and site selected → pick the site you really used → „סיום“. [History shows that site; the time
   unchanged; the chip on the main card says the same]
3. On the dose day: „סימנתי שלקחתי“ → the sheet with the suggested site selected → pick the real one → „סיום“. [that
   site is saved]; then „בטל“ in the bar. [„הסימון בוטל“]
4. The dose notification: the button reads „נלקח · <site>“. [the saved site is that one]
5. History: tap the extra entry („נוספת“, e.g. Thursday 10.12 12:57) → „מחק את הרישום“. [the line is gone, the
   bar says „הרישום נמחק“; „בטל“ brings it back with „הרישום הוחזר“; a scheduled dose shows no delete button]
6. After this week's dose is marked: ⋮ / the row's „רשום מנה נוספת“. [the sheet says „המנה של השבוע כבר נרשמה: <day>
   <time>“ before „סיום“; close it without saving]
7. The main bar (T739): every tab shows an icon above its name; Progress shows bars. [the selected tab in the light
   pill; at the largest font the other tabs show icons only, nothing cut]

## QA pass 1.9.7 — the medication area (F91–F97 [D], T736, SC-MA9) · one real week + ~30 min
Invented test names on a test phone; on his own phone, his own medication (never shared, never in the repo).
- **Owner check 1.9.7** — ~10 min, first.
  1. Install 1.9.7-beta.121 **over** 1.9.6 (never uninstall). [all data there; with the module on, More shows
     „טיפול תרופתי“ in berry with this week's state; Today shows no medication at all (SC-MA1)]
  2. Open the area once: the one-time „מה חדש כאן“ line (A-2), the hero, Tools › „היסטוריית מנות“ holds every 1.8
     dose (the 1.8 notes at the end of their lines). [nothing lost — `screen-map.md`]
  3. Backup format 5, on a **test phone only** (never his own install): add a test medication and a mark, make a
     Kalil backup, uninstall, install 1.9.7-beta.121, restore. [the medication, its marks, hunger and sites come back;
     the data repo / Claude export holds no medication (`BackupScope.REPO`)]
- **F91 U1 [D]** — A first-time user, given only the phone: "Mark this week's dose." [from More in ≤ 2 taps: the
  tile, then „סימנתי שלקחתי“; he says the ring counts the days since the last dose, not a value]
- **F92 U1 [D]** — A real Thursday (or his dose day): the evening notice the day before (quiet), the dose
  notification at the time, „נלקח“ from it. Lock the phone first. [the lock screen shows „תזכורת מקליל“ only — no
  name, no dose; the answer notification offers „בטל“; no follow-up afterwards]
- **F93 U1 [D]** — Mark with another site. [the site grid only — no body drawing anywhere; buttons easy to hit]
- **F94 U1 [D]** — Read „רמה משוערת“ › „איך חישבתי“. Ask him what the line is. [an estimate from the leaflet's
  half-life and his marks, not a measurement; no "low/high", no advice]
- **F95 U1 [D]** — "Today is a hard day — find help." [≤ 2 taps from the area: „איך אתה מרגיש?“ › „קשה לי היום“; the
  help card ends with „מתי לפנות לעזרה“]
- **F96 U1 [D]** — Delete the test medication's data, then add a medication from zero. [≤ 3 screens: name, dose and
  schedule, reminders; the first-dose question once]
- **F97 U1 [D] / SC-MA9** — One real week with a weekly injection: at least one early or late mark (the sheet names
  the dose it answers before „סיום“) and one notification action („אחר כך“ or „לא לקחתי“). Write down anything that
  felt like advice, anything missing from 1.9.6, and any reminder that came at a wrong time.
- **Performance 1.9.7 (plan §9)** — device only, ~15 min. Turn the module on with one medication in the benchmark
  build, then: `./gradlew :benchmark:connectedBenchmarkAndroidTest
  -P android.testInstrumentationRunnerArguments.class=app.kalil.benchmark.MedAreaOpen`. [`openMedArea` frames ≤
  `openWeightArea` on the same phone; no frozen frames]
