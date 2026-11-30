# UX Flows & Screens — Kalil MVP

Visual rules: [`docs/design-system.md`](../../docs/design-system.md). This file defines
information architecture, every screen's content hierarchy, and the key flows. Builders
must not add screens or reorder hierarchy without updating this file.

> Labels below are shown in Hebrew (the owner's language) for illustration. The app
> ships **English by default** with Hebrew as a full option (FR-070); every label
> exists in both.

Onboarding step 1 also offers the language choice (English / עברית) at the top.

## 1. Information architecture

```text
Bottom navigation (4) ─────────────────────────────────────────────
  היום  (Today)        ← default; CaptureFab lives here and on יומן
  יומן  (Diary)        ← history by day, calendar, edit past days
  התקדמות (Progress)   ← weight trend, targets, workouts, insights
  Claude               ← feed of Claude messages (badge = unread)
Top-app-bar (Today): avatar → הגדרות (Settings)
Full-screen flows: Onboarding · Capture/Review · Fasting timer · Workout log ·
                   Snack check ("I want to snack")
Entry points outside the app: notifications · home-screen widget · quick-settings tile
```

**As built (003 FR-E10/FR-E13, 1.3.0)**: the bar shows **היום · התקדמות**, plus **Claude**
only once Claude is set up: repo and token saved, at least one review synced, and the
token not refused (`claudeTabVisible`). The **יומן** tab is hidden; past days are reached
with Today's ‹ day › switcher (§4). The settings entry stays in Today's top bar.

## 2. Today (היום) — content hierarchy, top to bottom

The first viewport (no scroll on a 6.7" phone) must contain items 1–4.

1. **Header row**: date (logical day) · `TripleRings` mini (Log / Water / Move) ·
   `StreakChip` · avatar.
2. **Hero**: `KalilRing` "נשארו **820** קק״ל" (consumed / target under it), protein bar
   below (e.g., 85/140 g). When a fast is active, the hero becomes a split: fasting timer
   (start side) + kcal ring (end side).
3. **NextActionCard**: exactly one suggestion with one button, chosen by
   `:core` rules (priority: overdue fast/window event → unlogged meal window → water
   behind pace → planned workout not done → micro-workout due) or the latest relevant
   Claude NUDGE. Examples: "📷 צלם את ארוחת הצהריים" · "💧 כוס מים — 1,250/2,500".
4. **Quick tiles row** (`MetricTile` ×4, horizontally scrollable if needed): Water
   (+250 one tap) · Weight (tap → number pad) · Steps · Workout (planned/done).
5. **Meals timeline**: `MealSlotSection` per meal window in time order; logged entries
   with photo thumbs; empty past windows show a soft "לא נרשם — צלם/הוסף" row; future
   windows greyed with time. Off-schedule entries appear between windows with a small tag.
6. **Claude preview**: latest unread Claude card (collapsed), "לכל ההודעות".
7. **Day footer**: "סמן יום כמלא" toggle (complete-day for the adaptive algorithm).

Behavior: after any log, return to Today scrolled to the new/updated entry with a
2-second highlight; rings animate. Pull-to-refresh triggers sync.

## 3. Capture & review flow (most important flow)

**Current flow (003 FR-E09 + D-52, 1.3.0; rows as of 1.6.0, 007)**: one tap on the CaptureFab opens the labelled
sheet "מה לרשום?": **צלם ב-Claude | הדבק** (one split row) **· הוספת מזון · ברקוד · הזנה ידנית
· בא לי לנשנש**, then water, weight, workout. Long-press goes straight to "צלם ב-Claude".
"צלם ב-Claude" opens the Claude app (skill `kalil-meal`); the owner snaps or describes the
meal there, then shares Claude's reply to Kalil. "הדבק מ-Claude" reads the clipboard
instead. Kalil validates the `kalil` block and opens the same Review screen (items,
grams, confidence, hidden-fat chips, meal slot) → [אישור] → Today. There is no in-app
camera analysis and no "pending" state. The Gemini flow below is kept as history
(superseded by D-52).

```text
CaptureFab tap ─▶ system camera ─▶ photo taken
   ─▶ Review screen opens immediately with photo + skeleton items ("מנתח…")
   ─▶ Gemini returns (or "Pending — we'll notify you" if offline/quota)
   ─▶ Items list: name · grams stepper · kcal · confidence dot; add/remove item
   ─▶ Hidden-fat chips: "בלי · כפית · כף · 2 כפות" (oil/butter/sauce)
   ─▶ Meal slot auto-selected by time (changeable)
   ─▶ [אישור] ─▶ Today (scrolled to entry) ; corrections saved to library
```
- Target: ≤ 20 s from tap to Confirm (excluding AI latency); Confirm button always
  visible (sticky bottom).
- Library matches shown as a chip "כמו בפעם הקודמת? 520 קק״ל" for one-tap acceptance.
- Off-schedule → after Confirm, the check-in sheet slides up (skippable, 1 tap).

CaptureFab expanded (long-press or second tap): Favorite · Barcode · Text ("2 ביצים
ופרוסה") · Water · Weight · Workout. Favorites sheet shows top 8 by recent use with
one-tap log (2 taps total — SC-001).

## 4. Diary (יומן)

**As built (003 FR-E13, T318)**: there is no Diary tab. Today has a ‹ day › switcher in
its header; going back a day shows that day's meals timeline with the same edit and
delete actions. The week strip, month calendar and the "פריטים שנמחקו" list below are
not built (the deleted-items list is DR-04, v1.4).
- Week strip at top (swipe weeks), selected day below with the same Meals timeline and
  a day summary bar (kcal/target, protein, water, fasting, workout).
- Edit any past entry; deleted entries recoverable 30 days ("פריטים שנמחקו" in Settings).
- Calendar view (month) with a dot per day: filled = complete day.

## 5. Progress (התקדמות)
Segmented tabs: **משקל · יעד · אימונים · תובנות**
- **משקל**: `TrendChart`, trend weight big number, 7/30-day change by trend, log button,
  goal line. Maintenance banner when goal reached.
- **יעד**: current target, estimated expenditure, history list of weekly updates each with
  its one-line reason ("ההוצאה עודכנה ל-2,480 על סמך 12 ימים מלאים").
- **אימונים**: week view (planned vs done), streak of weeks, micro-workouts per day
  bars, steps chart, recent workouts list (run: km · pace · time).
- **תובנות**: deterministic pattern cards (time of day, check-in reasons, weekday vs
  weekend, fasting adherence) + Claude `memory/insights.md` rendered.

## 6. Claude feed
- Reverse-chronological `ClaudeCard`s grouped by day; filter chips: הכל · תיקונים ·
  סיכומים · תובנות.
- Proposal cards pinned at top until handled.
- Quick replies and a short text reply field; 👍/👎 on each card.
- Header: "בדיקה אחרונה: 14:00 · הבאה: 15:00" + sync status.

## 7. Fasting timer (full screen from hero or notification)
Large `FastingTimer` ring, phase ("בצום · 13:20 מתוך 16:00"), start/end times editable,
actions: End fast / Start eating window. Completion → celebration once.

## 8. Snack check ("I want to snack")
Reachable from CaptureFab menu and a Today shortcut after the cut-off time:
remaining kcal → planned snack options (from library, tagged "planned snack") → "Wait
10 minutes + drink water" timer → after timer: "Still hungry? Log it" / "Passed 👍".

## 9. Onboarding (≤ 7 steps, permissions just-in-time)
1. Welcome + **Restore** (folder / GitHub / start fresh) — before anything else.
2. Backup folder picker (required to continue; explains why in one line).
3. Profile (sex, birth year, height, weight).
4. Goal (goal weight, pace slider with weekly kg and projected date; capped at 1%/week).
5. Day setup (wake time, meal windows preset editable, optional fasting).
6. Notifications permission + intensity (Calm / Normal / **Intense**) + battery
   optimization exemption (OnePlus guide).
7. Done → Today with 3 contextual coach-marks (ring, CaptureFab, NextActionCard).
Camera, Health Connect and exact-alarm permissions are requested the first time the
feature is used, not during onboarding.
*D-52 (1.3.0)*: the 003 photo-key step is gone; in its place an optional "Claude מזהה
בשבילך" step explains the Claude flow and links to the skill install guide (T354).

## 10. Settings (הגדרות)
**As built (003 FR-E11, `SettingsScreen.kt`)**: a hub of sections, each row showing its
current state:
**הגיבוי שלי** (folder, last backup, restore) · **היעד שלי** (goal and pace, the onboarding
steps refilled) · **תזכורות** (one screen with times) · **היום שלי** (wake, sleep, meals,
quiet hours from sleep, fasting) · **אימונים** (plan, micro-workouts, steps and scale
weight from Health Connect) · **זיהוי אוכל** (Claude: how it works, paste) · **מראה ושפה**
(language, theme) · **מתקדם** (Claude reviews via GitHub: repo, token, share photos, last
run; version, what's new).
There is no AI/Gemini section (D-52), no wallpaper colors and no deleted-items list (DR-04).

Original plan, kept as history:
Language (English / עברית) · Profile & goals · Meal windows & fasting · Reminders (per type, quiet hours, intensity) ·
Workouts & micro-workouts · AI (Gemini key, model, test) · Claude sync (repo, token,
share photos, last run) · Backups (layers status, export/import, restore) · Appearance
(theme, true black, wallpaper colors) · Deleted items · About (version, what's new).

## 11. Outside-the-app surfaces
- **Home-screen widget** (Jetpack Glance, 4×2): kcal left ring + water +250 button +
  camera button. 2×1 variant: water only. *Since D-52 the camera button is "📷 צלם ב-Claude"
  (`widget_snap`): it opens Kalil's Snap action, which hands off to the Claude app. Toolbar
  and checklist widgets were added in 002 (`widget/CanonicalWidgets.kt`).*
- **Quick-settings tile**: "+250 מ״ל".
- **Notifications**: per design-system §10 with deep links to the relevant screen.

## 12. Empty, loading, error states
- Empty day: hero shows full target, NextActionCard "📷 צלם את הארוחה הראשונה".
- ~~AI pending: entry shows "ממתין לניתוח" with manual-edit option.~~ Superseded by D-52
  (1.3.0): nothing is analysed in the app, so there is no pending state. Entries left
  pending by ≤ 1.2 show as "enter manually" with their photo kept (T354).
- Sync/backup error: one non-blocking banner on Today with "תקן" → exact settings screen.
- Never block the UI with spinners for network work; everything local renders instantly.
