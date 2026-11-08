# QA report — v1.1.0 (003 Easy Mode, Phase 17: unblock day 1)

Date 2026-11-08 · Method `docs/qa-strategy.md` (seven shapes incl. **first-time**, input realism, D-48) ·
Skill `kalil-qa` · Builder session.

## Scope
T301–T311: MealPlanSuggester + DaySetup v2 (`:core`, test-first), Day setup v2, SystemHandoff + Reminders step,
notification permission only on that step, SettingsRoute(section) deep links, photo key wizard + optional
onboarding step + camera gate, main button sheet, jargon/paths removed + Claude tab hidden until connected,
one brand name + quote fix + CopyLintTest. Audit IDs closed: U-O-01…12, U-O-16, U-O-20, U-S-01…05, U-S-07, U-S-08,
U-S-12, U-S-14, U-D-01…04.

## Coverage (`android/scripts/qa_coverage.py --check`)
**207 / 207 cases (100 %)** — F01–F22, now including **F20 First run**, **F21 Settings hand-offs**, **F22 Day setup**.
New UI tests use real touches (`performTouchInput { click() }`) and run in Hebrew (F20_U2, F21_U1, F22_U1).

## First-time walkthrough per flow (zero-knowledge, Hebrew, touch only — P1–P7 checklist)
| Flow | What a first-time owner sees and does | Verdict |
|---|---|---|
| F22 Day setup | Sets wake 08:30 → breakfast moves to 09:00–10:30 with "עודכנה … לפי השעות שלך · ביטול"; a hand-set meal that clashes shows the problem under that meal with "הזז ל-09:00–10:30"; bedtime 11:00 asks "התכוונת ל-23:00? כן"; "המשך" always works and says what it fixed. | no guessing |
| F21 Hand-offs | Each card says why, lists the exact on-screen labels, the fix is the big button, skip says the cost; after two denials the button opens the app's notification settings; on return "מעולה — זה מוגדר" or "עוד לא הופעל · נסה שוב · הראה לי איך"; OnePlus: "הצלחת?". | no guessing (OnePlus labels **suspected**, owner check step 5) |
| F20 First run | Photo step "זיהוי אוכל מתמונה — 2 דקות": open Google's page → "הדבק את המפתח" → automatic test "✓ עובד!"; skipping is fine — the camera later offers "הפעל עכשיו – 2 דקות" or "רשום בלי תמונה"; Claude tab absent until connected; a health-check notification opens Settings at its section. | no dead ends |
| F01/F02 (re-run) | Same flows, one more optional step after reminders; restore path also offers it. | green |

## Bugs found during the build (fixed, regression tests kept)
- Settings deep link would have opened at the top (no section) — now `SettingsRoute(section)` + anchors (F20_E1).
- Notification button did nothing after two denials (U-O-08) — `notificationAction()` (F21_B1).
- System dialog popped up mid-onboarding on every start (U-O-09) — removed the auto-ask (only the Reminders step asks).
- Quotes stripped by aapt in 5 strings (U-S-14) — `CopyLintTest` now fails the build on bare quotes.

## Risks
R04 (OnePlus kills alarms): prevention strengthened (explained steps + "did it work?"); detection unchanged
(missed-reminder check). R09: no change. New risk none.

## Known issues
- OnePlus background-activity labels can't be verified in tests (marked suspected; owner step 5).
- Claude setup itself (repo + GitHub access) is still a technical form under Settings — simplified in Phase 18 (T314).

## Checkpoint review (independent reviewer)
2 HIGH (recognition switched off looked "on" → a setup loop; the Add Food camera and "write it" skipped the key
check), 8 MEDIUM, 8 LOW. All HIGH/MEDIUM and all LOW fixed with regression tests (F20_B3, F20_R2, F22_E2,
exhaustive wake × awake suggester test, F21_E2 remembers "yes, done"); details in `ops/questions.md`.
Ponytail plugin not installed — manual YAGNI pass: one shared `SystemHandoffCard` for every hand-off, one
`syncErrorText`, the Day setup screen reused for Settings later (T316), no new tables.

## Recommendation
**Ship v1.1.0** to owner testing; device script `ops/manual-tests.md` › v1.1.0 (~15 min, Hebrew, OnePlus).
