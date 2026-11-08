# Usability audit — Kalil 1.0.x (2026-11-08)

**Trigger.** First real install by the owner (1.0.1 beta, OnePlus 10T, Hebrew). His words: *"It throws
me into Settings without taking me to the right place. Errors you can't understand — you need to know
the programming to know what's next. I wake at 08:30 and didn't move the 08:00 breakfast; it doesn't
show me the problem, just a sentence. It must be easy and simple; I shouldn't have to guess."*

**Method.** Three independent read-only audits (code + both `strings.xml` + recorded Hebrew screenshots),
each as a first-time, non-technical Hebrew user: (1) onboarding, permissions, errors; (2) daily flows;
(3) settings, backup, AI/Claude setup, copy. Grounded in Android platform guidance and NN/g research
(sources at the end). Severity: **S1** blocks or makes him give up · **S2** confusing, forces guessing ·
**S3** polish. Effort S/M/L. File references are to `android/app/src/main/…` unless stated;
`iw:N` = line in `res/values-iw/strings.xml`.

**Root cause.** 1.0 was QA'd for *correctness* (176 flow cases, all automated) but never for
*comprehension*: no test asked "would a first-time user know what to do here?". Automated UI tests also
used semantic clicks and whole-value input, which hid both the keystroke crash (1.0.1) and the
keyboard trap (1.0.2). The fix for the process is in `spec.md` › QA (a seventh QA shape).

---

## 1. Journey map — first run (order in code: KalilApp.kt:214-234)

| # | Step | Verdict |
|---|---|---|
| 1 | Language chips (welcome) | OK |
| 2 | Restore choice: folder / GitHub / start fresh | Folder OK; **GitHub option is jargon** (repo, token) |
| 3 | Backup folder (system picker) | **Confusing** — no guidance, folder doesn't exist yet, picker opens at root |
| 4 | Profile | Confusing errors ("חובה", "כדאי לבדוק את המספר"); 1.0.1/1.0.2 fixed crash + keyboard |
| 5 | Goal | OK, vague error |
| 6 | Day setup (wake, sleep, meals, quiet hours) | **Broken** — wrong error text, no field highlighted, nothing auto-adjusts, Skip discards answers |
| 7 | Reminders — notifications | **Broken after two denials** (button does nothing); system dialog can pop up unexplained |
| 8 | Reminders — battery / OnePlus | **Confusing** — generic App info page, no steps, no confirmation (his "throws me into Settings") |
| 9 | Exact alarms | OK (USE_EXACT_ALARM granted at install) |
| 10 | Camera / Gemini key / Health Connect | **Not in onboarding** → the main action (photo) fails silently on day 1 |
| 11 | Coach-marks, finish | Tip 3 describes a "+" button that doesn't exist |

## 2. The owner's 08:30 case — traced

Defaults: wake 07:00, sleep 23:00 (from quiet hours 22:30–07:00); breakfast 08:00–09:30
(`DefaultSchedule.kt:13`).
1. He sets wake 08:30 → `setWake(510)` changes only wake; meals stay (`DaySetupStep.kt:112`).
2. Continue → `DaySetup.check(510, 1380, windows)`: breakfast start relative to wake = (480−510) mod 1440
   = **1410**, end = **60** → `60 ≤ 1410` → reports **WINDOW_ORDER** (`DaySetup.kt:28`), not "meal
   before wake".
3. He sees one red line above Continue: **"זמן ארוחה צריך להסתיים אחרי שהוא מתחיל."** — no meal named,
   no field highlighted, and false on its face (08:00 → 09:30 *does* end after it starts).
4. Any change clears the message before he has fixed anything (`DaySetupStep.kt:157-160`).
5. Escape hatch "השתמש בזמנים הרגילים" silently discards his 08:30 → quiet hours still end 07:00 →
   reminders and Claude can fire while he sleeps (`DaySetupStep.kt:152-155`).

## 3. Findings

### 3.1 Onboarding, permissions, errors (U-O)

| ID | Step | Sev | What he sees | Why it fails | Fix | Eff | Code |
|---|---|---|---|---|---|---|---|
| U-O-01 | Day | S1 | "זמן ארוחה צריך להסתיים אחרי שהוא מתחיל." | Wrong diagnosis (wrap-around arithmetic) | New problem kind MEAL_BEFORE_WAKE per meal: "ארוחת הבוקר מתחילה ב-08:00, לפני שאתה קם (08:30)" + [הזז ל-09:00–10:30] | M | DaySetup.kt:23-28; iw:675 |
| U-O-02 | Day | S1 | One red line, no meal named, no field marked | Not near the source, not specific (NN/g) | Problems carry the meal; inline under its row; red outline + icon on the time button; scroll to first | M | DaySetup.kt:14; DaySetupStep.kt:125,246-254 |
| U-O-03 | Day | S1 | Moving wake doesn't move meals | Blocks on something the app can compute | `:core` `MealPlanSuggester` (test-first); untouched meals follow wake/sleep: "הזזנו את ארוחת הבוקר ל-09:00 כי אתה קם ב-08:30 · ביטול" | M | DaySetupStep.kt:112 |
| U-O-04 | Day | S1 | "השתמש בזמנים הרגילים" | Silently discards his answers | Skip keeps wake/sleep and applies auto-fix; rename "המשך עם התיקון האוטומטי" | S | DaySetupStep.kt:152-155 |
| U-O-05 | Day | S2 | "זמני הארוחות צריכים להיות בין הקימה לשינה." | Real limit is 30 min before sleep | Specific copy with times + [הקדם ל-…] | S | DaySetup.kt:29; iw:676 |
| U-O-06 | Day | S2 | Error vanishes on first change | Validation only on Continue | Live per-problem validation | S | DaySetupStep.kt:157-160 |
| U-O-07 | Day | S2 | "השאר לפחות 8 שעות ערות…" | Usually an AM/PM slip | "בין 08:30 לשינה ב-11:00 יש רק 2.5 שעות. התכוונת ל-23:00?" [כן] | S | iw:674 |
| U-O-08 | Reminders | S1 | "אפשר התראות" does nothing after 2 denials | Android stops showing the dialog; result ignored | If denied and no rationale → app notification settings, with explanation first | S | BatteryStep.kt:100-117 |
| U-O-09 | Day/Reminders | S2 | System notification dialog pops up unexplained (suspected) | Onboarding marked done after Goal; every resume asks | Ask only on the Reminders step / after finish | S | SetupViewModel.kt:281; MainActivity.kt:129-146 |
| U-O-10 | Reminders | S1 | "ב-OnePlus … פרטי האפליקציה › סוללה…" + "פתח פרטי אפליקציה" | Generic page, no steps, no detection, no confirmation | `SystemHandoff` pattern (§4) with numbered steps and "הצלחת?" on return | M | BatteryStep.kt:133-138,228-235; iw:373 |
| U-O-11 | Reminders | S2 | Battery fallback opens a list of all apps | Hunting in a long list | Fall back to Kalil's App info first; guard every `startActivity` | S | BatteryStep.kt:111-137 |
| U-O-12 | Reminders | S2 | Big filled button is "לא עכשיו…"; body says "שני מתגים" but there are buttons | Hierarchy nudges skipping; copy ≠ screen | Fix is primary; skip is a text link with consequence | S | BatteryStep.kt:192-204; iw:365-366 |
| U-O-13 | Profile/Goal | S2 | "חובה" / "כדאי לבדוק את המספר" | No range, no unit, no reason | "גובה בס״מ, בין 120 ל-230 (למשל 178)"; "היעד צריך להיות נמוך מהמשקל של היום (92 ק״ג)" | S | SetupScreen.kt:272-285; SetupViewModel.kt:225-251 |
| U-O-14 | Folder | S2 | "Documents/Kalil מתאימה." then bare picker | Folder doesn't exist; picker at root; choice never confirmed | Steps before; `EXTRA_INITIAL_URI`=Documents; "נבחרה: Documents/Kalil ✓" after a test write | M | BackupFolderScreen.kt:66-96,146 |
| U-O-15 | Restore | S2 | "מאגר נתונים (owner/name)", "טוקן GitHub" | Jargon on screen one | Move under "דרכים נוספות"; prefill | M | RestoreScreen.kt:165-201 |
| U-O-16 | All | S2 | App name "קליל" (19 strings) and "כליל" (14 strings) | Looks like another app in system Settings | "קליל" everywhere | S | iw:372,373,422… |
| U-O-17 | All | S3 | No progress indicator | Unknown remaining effort | "שלב 3 מתוך 6" | S | — |
| U-O-18 | Settings | S2 | Meal windows editable with no checks; no wake/sleep in Settings although onboarding says "אפשר לשנות בכל רגע" | Broken promise; inconsistent rules | Reuse Day component in Settings › "היום שלי" | M | HabitSettings.kt:~100 |
| U-O-19 | Health Connect | S2 | Switch silently stays off after deny | No feedback | Explanation + [פתח הרשאות]; "update required" link | S | HealthSettings.kt:44-66 |
| U-O-20 | AI | S2 | "קבל מפתח חינמי ב-Google AI Studio" — no link | Dead end | Wizard (U-S-04) | S | AiSettings.kt:172-190 |
| U-O-21 | Restore path | S3 | No day setup, no coach-marks after restore | Coach-marks only enabled in Day setup | Enable after restore | S | KalilApp.kt:216 |

### 3.2 Daily flows (U-D)

Tap counts follow MacroFactor's "actions per common workflow" method.

| Flow | Taps | Verdict |
|---|---|---|
| Photo → AI → confirm (key set) | 4 + wait | easy |
| Photo **without key** (day 1) | 4 → endless spinner | **broken** |
| Recents / same as last time | long-press → "מועדף" → row | hidden |
| Manual | long-press → "מועדף" → "ידני" → fields → save | hidden |
| Barcode | long-press → "ברקוד" → shutter → ✓ → amount → "רשום" (6) | hidden |
| Edit/delete entry | tap → trash (no swipe) | hidden |
| Water / weight in app / undo | 1 / 3 / 1 | easy |
| Weight from notification | 2 + typing; bad input silently dropped | guessing |
| Craving "בא לי לנשנש" | long-press + 3 | hidden (his #2 struggle) |
| Fasting start/end | Settings or notification only | guessing |
| Claude feed / coach not set up | — | **dead end** |
| Fix yesterday | "יומן" tab = "יגיע בגרסה הבאה." | **broken** |

| ID | Screen | Sev | What he sees | Why | Fix | Eff | Code |
|---|---|---|---|---|---|---|---|
| U-D-01 | Photo → Review | S1 | Spinner "מנתח…" forever; meal never counts without a key | Hidden system status; main path fails | Check key before camera: "ניתוח תמונות עוד לא מופעל" [הפעל עכשיו – 2 דקות] [רשום בלי תמונה]; optional guided onboarding step | M | ReviewProposalScreen.kt:149-178; AnalysisService.kt:45 |
| U-D-02 | FAB / tip | S1 | Tip: "כפתור ה-+ למטה…"; button is a camera; menu only on long-press | False tip; undiscoverable gesture | One tap → sheet of large labelled options (צלם · מהאחרונים · ברקוד · כתוב מה אכלת · ידני · בא לי לנשנש); fix tip | M | CaptureFab.kt:123-128; iw:680 |
| U-D-03 | FAB menu | S2 | "מועדף" opens the whole add hub | Label ≠ destination | "מהאחרונים / חיפוש" | S | TodayScreen.kt:410 |
| U-D-04 | Claude / coach | S2 | Text "הגדר סנכרון… בהגדרות" without a button; header "הבאה: 15:00"; coach error only after sending | Dead end; contradictory | CTA button; hide "הבאה" when not set up; check key before typing | S | ClaudeFeedScreen.kt:122-164; CoachScreen.kt:192-205 |
| U-D-05 | Copy | S2 | "טוקן GitHub", "מפתח API", "(ops/…md)", badge "AI" | Jargon, developer paths | Plain words; remove paths; "זוהה אוטומטית" | S | iw:8,37,250,276,627,636-650 |
| U-D-06 | "יומן" tab | S2 | "יגיע בגרסה הבאה." | Dead tab; can't fix a forgotten dinner | Hide tab; add ‹ day › switcher on Today | M | DiaryScreen.kt:9-14 |
| U-D-07 | Today rows | S2 | No swipe; delete inside edit screen | Component supports swipe; Today doesn't pass `onDelete` | Swipe-to-delete + existing undo snackbar | S | TodayScreen.kt:799-816; EntryRow.kt:111 |
| U-D-08 | Weigh-in notification | S2 | "92,4 kg" → notification disappears, nothing saved | No feedback | "נשמר: 92.4 ק״ג" / "לא נשמר — רק מספר, למשל 92.4" | S | ReminderReceivers.kt:84-96 |
| U-D-09 | Craving | S2 | Hidden; 10-min timer lost when leaving | Core struggle hardest to reach | Afternoon/evening chip on Today; timer as notification | M | HabitCards.kt:163-172 |
| U-D-10 | Today/Progress copy | S2 | "ח 24 · פ 48 · ש 26", "מיקרו-אימונים", "מגמה", "רצפת הקלוריות", "סמן יום כמלא" | Jargon; numbers unexplained | "חלבון 24 · פחמימות 48 · שומן 26"; "תרגיל קצר"; "משקל ממוצע (בלי תנודות יומיות)"; "רשמתי את כל מה שאכלתי היום" | S | iw:40,391,397,407,450,531 |
| U-D-11 | Today header | S2 | Three unlabeled rings | Unlabelled icon, duplicates tiles | Remove or legend on tap | S | TodayScreen.kt:449 |
| U-D-13 | Steps tile | S3 | "—" + bare "הפעל" | Unclear | "חבר צעדים מהטלפון" | S | TodayScreen.kt:682 |
| U-D-14 | Meal chips | S3 | "ארוחת ערב" cut off; order בוקר-צהריים-נשנוש-ערב | Hidden option | FlowRow; time order | S | AddFoodScreen.kt:178 |
| U-D-15 | Validation | S3 | "כדאי לבדוק את המספר"; weight field red without text | Not specific | Field + range | S | ManualEntryScreen.kt:214; WeightDialog.kt:47 |
| U-D-16 | Barcode | S3 | System camera + shutter + ✓ | Extra taps, failure path | Live ML Kit scanner | M | BarcodeScreen.kt:52-60 |
| U-D-17 | Tiles (RTL) | S3 | Unit before number on Today ("ק״ג 92.4") | Bidi inconsistency (suspected) | Isolate number+unit | S | MetricTile.kt |
| U-D-18 | Fasting | S3 | Card shows status only | Control buried | "התחל צום" / "סיים צום" on the card | M | HabitCards.kt:50-57 |
| U-D-19 | Photo save failure | S3 | Silent return (suspected rare) | No feedback | Snackbar | S | PhotoCapture.kt:34-37 |

### 3.3 Settings, backup, AI/Claude, copy (U-S)

| ID | Screen | Sev | What he sees | Why | Fix | Eff | Code |
|---|---|---|---|---|---|---|---|
| U-S-01 | Every "fix it" path | **S1** | Banners and "הפעל" land at the top of Settings (Language) | His exact complaint; `SettingsRoute` has no section | `SettingsRoute(section)` → scroll/open sub-screen; banner says where it goes | M | TodayScreen.kt:337-356,683; KalilApp.kt:213 |
| U-S-02 | Health-check notifications | S1 | "צור טוקן חדש (ops/kalil-data-README.md)"; tap opens Today | Repo paths to a non-developer; tap goes nowhere | Plain copy; deep link; token wizard | S | DailyChecksWorker.kt:95-101; iw:636-649 |
| U-S-03 | Claude tab | S1 | "כדאי לבדוק את המשימה המתוזמנת (ops/claude-scheduled-task.md)" | Developer instruction | "Claude לא שלח עדכון כבר 3 שעות. הנתונים שלך בטוחים. אם זה נמשך — ספר בצ׳אט." | S | ClaudeFeedScreen.kt:169; iw:627 |
| U-S-04 | Settings › AI | S1 | "מפתח API של Gemini", free-text "מודל", no link | Dead end; model field invites breakage | 3-step wizard: open aistudio.google.com/apikey → "הדבק" (checks `AIza…`) → auto test "✓ עובד — צלם ארוחה לנסות"; model under Advanced | M | AiSettings.kt:171-226 |
| U-S-05 | Settings › Claude sync | S1 | Repo "owner/name", GitHub token, expiry date picker | Impossible alone | One card "Claude (הגדרה חד-פעמית עם המפתח)"; renew wizard on expiry | L | ClaudeSyncSettings.kt:180-246 |
| U-S-06 | Claude tab | S2 | See U-D-04 | — | — | S | — |
| U-S-07 | Claude sync errors | S2 | Repo-not-found shows "אין חיבור ל-GitHub — ננסה שוב" | Wrong diagnosis → he waits forever | Map every error code like Settings does | S | ClaudeFeedScreen.kt:171-180 |
| U-S-08 | Coach | S2 | "הוסף מפתח Gemini בהגדרות › AI…" | Path instead of a button | [הגדר עכשיו] deep link | S | CoachScreen.kt:196-207 |
| U-S-09 | Settings | S2 | One scroll, ~10 sections, ~40 controls; Language first | Android guideline: >10–15 items overwhelms | IA in §5 | M | SettingsScreen.kt:62-73 |
| U-S-11 | Reminders | S2 | Reminders split across 4 sections; meal reminder has no time | "How do I change dinner reminder?" unanswerable | One "תזכורות" screen; each row shows time, tap to edit | M | ReminderSettings.kt:108-140 |
| U-S-12 | Reliability notification | S2 | "פתח הגדרות › תזכורות › בדיקת אמינות" — no such screen | Broken path | Deep link + titled card "שהתזכורות יגיעו" | S | iw:642 |
| U-S-14 | Quotes | S2 | "אחר כך דוחה…" with quotes stripped (en + he) | aapt2 strips unescaped `"` | `\"` or „…" | S | iw:363,623,653,657 |
| U-S-15 | Backups | S2 | 5 equal buttons + GitHub + "Wi-Fi בזמן טעינה" | Can't tell what protects him | Status card "✓ הנתונים מוגנים · גיבוי אחרון 07:20 · Documents/Kalil"; 2 visible actions; rest under Advanced | M | BackupSettings.kt:103-151 |
| U-S-17 | Safety copies | S2 | "נשמרים עד שתמחק אותם" | They're app-internal → uninstall deletes them | Also write to backup folder, or say so | M | RestoreService.kt:119-134 |
| U-S-18 | Beta ↔ alpha | S2 (suspected) | Both write `kalil-latest.json` to one folder | Last writer wins; no source shown | Guided "העבר נתונים" flow; show app + record counts on "נמצא גיבוי" | M | FolderBackupWriter.kt:110 |
| U-S-19 | Welcome | S3 | GitHub restore equal to folder restore | Technical on screen one | Under "דרכים נוספות" | S | RestoreScreen.kt:165 |
| U-S-20 | Appearance | S3 | Contrast, true black | Rarely used | Under Advanced | S | AppearanceScreen.kt:157-171 |

## 4. Pattern: `SystemHandoff` (explain → deep link → detect → confirm)

1. **Explain in-app**: one line *why*, numbered steps quoting the exact on-screen labels, primary
   "פתח את ההגדרה", secondary "דלג" that states the consequence.
2. **Deep link** to the most specific screen for Kalil; every launch guarded with a fallback chain.
3. **Detect on return** (ON_RESUME): success → ✓ "מעולה — זה מוגדר" and auto-advance; failure →
   "עוד לא הופעל · [נסה שוב] [הראה לי איך]".
4. **Undetectable (OEM)**: ask "הצלחת?" and later rely on missed-reminder detection.

| Need | Primary | Fallback | Detect |
|---|---|---|---|
| Notifications | `RequestPermission(POST_NOTIFICATIONS)` while Android still shows it | `ACTION_APP_NOTIFICATION_SETTINGS` + `EXTRA_APP_PACKAGE`; channel: `ACTION_CHANNEL_NOTIFICATION_SETTINGS`; then `ACTION_APPLICATION_DETAILS_SETTINGS` | `areNotificationsEnabled()` |
| Battery | `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` + `package:` (in-app dialog) | App details → all-apps list | `isIgnoringBatteryOptimizations()` |
| OnePlus extras | App details + steps (background activity; lock in recents) | — | Ask; re-check periodically (OnePlus resets) |
| Exact alarms | Only if `canScheduleExactAlarms()` is false: `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` + `package:` | — | broadcast `…PERMISSION_STATE_CHANGED` |
| Health Connect | Permission contract | Health Connect permissions screen (verify on API 34+) | granted set |
| Backup folder | `OpenDocumentTree` with `EXTRA_INITIAL_URI` = Documents, steps shown first | — | test write, show folder name |
| Gemini key | Browser `aistudio.google.com/apikey` → paste button | — | automatic test |

## 5. Settings information architecture (target)

Six rows, each with its current value as subtitle: **הגיבוי שלי** (status, back up now, move/restore) ·
**תזכורות** (all reminders, Claude per hour, quiet hours, "שהתזכורות יגיעו") · **היום שלי** (wake, sleep,
meals, fasting cut-off) · **אימונים** · **זיהוי אוכל מתמונה** (wizard, test) · **מראה ושפה**.
**מתקדם** (collapsed, subtitle lists contents): Claude connection, export/import, Google/GitHub backup
rows, AI model, contrast, true black, photo retention, Health Connect, version.

## 6. Copy fixes (top 40, Hebrew)

See `copy-fixes.md` for the full table (string → current → proposed). Rules applied: say what happened,
where, and the next step; one action per message, as a button; no file paths, no "API", "token",
"sync", "model", "outbox"; numbers always with unit; "קליל" everywhere; Hebrew quotes „…".

## Sources

- Android — Notification runtime permission: https://developer.android.com/develop/ui/views/notifications/notification-permission
- Android 14 — Schedule exact alarms: https://developer.android.com/about/versions/14/changes/schedule-exact-alarms
- Android — Doze & App Standby (battery intents): https://developer.android.com/training/monitoring-device-state/doze-standby
- Android — Settings design guidelines: https://source.android.com/docs/core/settings/settings-guidelines
- dontkillmyapp — OnePlus: https://dontkillmyapp.com/oneplus
- NN/g — Error-message guidelines: https://www.nngroup.com/articles/error-message-guidelines/
- NN/g — Permission requests: https://www.nngroup.com/articles/permission-requests/
- NN/g — Progressive disclosure: https://www.nngroup.com/articles/progressive-disclosure/
- NN/g — Empty states: https://www.nngroup.com/articles/empty-state-interface-design/
- MacroFactor — Fastest food logger (action-count method): https://macrofactor.com/fastest-food-logger/
- GhostUI (hidden gestures are hard to discover), arXiv 2601.19258: https://arxiv.org/html/2601.19258
