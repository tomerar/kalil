# Gaps: Kalil 1.4.1 vs "polished and a short Claude loop" (005)

Read-only audit of `main` @ cd59008 (v1.4.1, 2026-11-11), done 2026-11-12 from the code, the Hebrew/light/100 %
screenshot set (`android/app/src/test/screenshots/*_light_he_100pct.png`, fixture data) and the 1.4.0/1.4.1 audit and QA
documents. **Not** done: a run on a phone (no timing, no feel). Paths are under `android/app/src/main/` unless stated.
Severity: S1 blocks daily use · S2 friction a user notices every day · S3 polish.

## What exists today (short)
- **Snap in Claude** (`+ › צלם ב-Claude`): copies the bundled instructions and opens the Claude app with its launch
  intent (`claude/ClaudeMeals.kt` `ClaudeApp.open`, `ui/claudemeal/ClaudeGuide.kt`). No deep link, no image, no text goes
  with it. The user then finds a chat, pastes, attaches the photo, sends, waits, shares Claude's answer to Kalil (or
  copies it and a banner offers the import), reviews and taps אשר. A one-time Claude Project removes the paste.
- **Add food hub** (`ui/add/AddFoodScreen.kt`): meal chips, quick calories, **five** capture buttons (Snap, Paste, barcode,
  manual, My foods), search, favorites/recents. The `+` sheet (`TodayScreen.kt captureActions`) lists the same capture
  actions plus water/weight/workout/**"בא לי לנשנש"** (the craving flow from 001 US4 exists: remaining kcal, planned snack,
  10-minute timer, check-in).
- **Today header** (`TodayScreen.kt:946-1050`): greeting, date, calendar button, streak chip, **tappable triple rings with a
  TalkBack click label** (`rings_legend_open`), settings gear, avatar menu (settings, life mode, coach…).
- **Progress**: tabs, chart, trend cards, then two centred text buttons: "כל השקילות — לתקן או להסיר" and "צומות קודמים"
  (`ui/progress/ProgressScreen.kt:207-220`, T463).

## Checked and **not** defects (so nobody "fixes" them)
- The "+" button covering a card at the bottom of the screenshot: the list has `contentPadding(bottom = 112.dp)`
  (`TodayScreen.kt:676`); a floating FAB over scrolling content is normal. (My first review called this a bug — withdrawn.)
- The craving flow: it exists and is two taps from Today (`+` › "בא לי לנשנש"). 1.4.2 does not add a second one; T473
  only **counts** how often it is opened so 1.5 can decide with data.
- The rings are not unlabelled for TalkBack; they are *visually* unlabelled (G-06).

## Gaps

| ID | Gap | Sev | Evidence | Fix (task) |
|---|---|---|---|---|
| G-01 | Hebrew setup step shows `„Kalil“` with mirrored quotes — a visible bidi failure on the new 1.4.1 screen | S2 | `res/values-iw/strings.xml:967` `claude_setup_step1`; screenshot `claude_project_setup_light_he` | T475 |
| G-02 | "…ה-skill kalil-meal עושה…" renders as `skill kalil-meal-ה` (Hebrew prefix glued to a Latin run) | S2 | `values-iw/strings.xml:974` `claude_setup_skills`; same screenshot | T475 |
| G-03 | The German-style quotes `„…“` appear in **22** lines of `values-iw/strings.xml` (e.g. 338, 459, 624, 721, 741, 967, 987, 1049, 1053, 1214, 1215), and a rough scan finds ~53 Hebrew strings with a Latin word between Hebrew text. Only the two worst were seen on screenshots; the rest are unaudited | S2 | `grep -nE "„|“" values-iw/strings.xml`; Hebrew-Latin-Hebrew scan | T476 |
| G-04 | The Claude loop has no shortcut: every meal needs open Claude → find chat/project → attach → (paste) → send, all outside Kalil. Kalil can't send the photo or text itself | S2 (the biggest daily cost) | `ClaudeApp.open` = launch intent only; Kalil's manifest receives `text/plain` only, sends nothing | T470–T472 |
| G-05 | The loop is **not measured**. We estimate ~9–10 actions with a Project and more without; nobody knows the real number or the time | S2 (decisions blind) | no code | T473 |
| G-06 | The triple rings, the streak chip (`12` + flame) and the snowflake (freeze) have no visible words; the legend is behind an unlabelled tap | S3 | `TodayScreen.kt:1012-1019`, `StreakChip.kt:35-58` (text is TalkBack-only) | T478 |
| G-07 | Add-food hub repeats the `+` sheet's capture actions (5 buttons + 5 meal chips + quick kcal + search); the favorites block is a long empty sentence when there are none | S3 | `AddFoodScreen.kt`, screenshot `add_food_light_he`; `add_food_no_favorites` | T477 |
| G-08 | Progress: "כל השקילות" and "צומות קודמים" look like orphaned links; a first-time user won't find fast history | S3 | `ProgressScreen.kt:207-220` | T479 |
| G-09 | Progress cards: "צריך שבועיים של שקילות" wraps to 3 lines; "משקל ממוצע (בלי תנודות יומיות)" wraps to 4 | S3 | `values-iw/strings.xml:1416` `progress_needs_two_weeks`, `:378` `progress_trend`; screenshot `progress_light_he` | T479 |
| G-10 | README "How to log food" still says "Once: add the skill…" — wrong since D-60/1.4.1 | S3 | `README.md:26-30` | T480 |
| G-11 | The share-back step (Claude → Kalil) goes through Android's generic share sheet; Kalil is not a pinned/direct target | S3 | manifest SEND filter only | T474 (optional) |

## Evidence (annotated screenshots, Hebrew · light · 100 %, from the repo's own screenshot tests)
Red boxes and numbers were added for this document; the originals are in `android/app/src/test/screenshots/`.

### G-01 and G-02 — the 1.4.1 setup screen (`claude_project_setup_light_he`)
![setup screen, two bidi failures](evidence/g01-g02-setup-bidi.png)
1. `„Kalil“` — the quotes sit on the wrong sides of the Latin word. The string is `„Kalil“` (German-style low-high
   quotes) inside Hebrew text; in RTL the opening and closing marks swap sides.
2. "ה-skill kalil-meal עושה…" — the reader sees `skill kalil-meal-ה`: the Hebrew prefix "ה-" detaches from its word and
   lands after the Latin run, so the sentence reads backwards at that point.
**Why it matters.** This is the screen the owner opens to set up the *one* thing that removes a step from every
meal. A garbled screen tells a first-time user "this is unfinished". The screenshot existed in 1.4.1; nobody read it
for this (hence P11 and the lint).

### G-04 — what the first-time guide asks the user to do (`claude_steps_light_he`)
![the three-step guide](evidence/g04-claude-steps-text.png)
Three long sentences, each with a different app: Kalil copies → Claude (paste, attach, send) → Claude (share) → Kalil
(review). Correct and honest, but it is the *whole* loop spelled out in words; every item is an action the user performs
for every meal. Flow (estimate, to be measured by T473):
```mermaid
flowchart LR
  A[Kalil: Snap] --> B[Claude: open, find chat/project]
  B --> C[attach photo / camera]
  C --> D[paste instructions<br/>unless a Project is set up]
  D --> E[send, wait]
  E --> F[Claude: Share → Kalil]
  F --> G[Kalil: review, אשר]
  style B fill:#fdd
  style C fill:#fdd
  style D fill:#fdd
```
The red boxes are the part Kalil could do for the user (T470–T472): the photo and the instructions can travel in one
`ACTION_SEND` instead of being rebuilt by hand in another app.

### G-06 — Today header (`today_lunch_light_he`)
![Today header with unlabelled rings and chip](evidence/g06-today-header.png)
1. The small triple ring looks like a decoration. It is actually the entry to the rings legend (and TalkBack says so);
   sighted users get no word.
2. Snowflake + `12` + flame: three symbols, no words. A new user has to guess "12 what?" and "what is the snowflake?".

### G-07 — Add food hub (`add_food_light_he`)
![Add food hub](evidence/g07-add-food-hub.png)
1. Five capture buttons in the hub — the same actions the `+` sheet already lists. Two screens, same list; the hub's real
   job (recents, favorites, search) starts below the fold.
2. With no favorites the block is a heading plus a full sentence in an otherwise empty screen.

### G-08 and G-09 — Progress (`progress_light_he`)
![Progress cards and links](evidence/g08-g09-progress.png)
1. Two cards wrap to 3–4 lines because their labels are sentences ("משקל ממוצע (בלי תנודות יומיות)", "צריך שבועיים של
   שקילות"). The third (7 days) is one line; the row looks uneven.
2. "כל השקילות — לתקן או להסיר" and "צומות קודמים" are centred text with nothing around them. They are the only way to the
   weigh-in list and the fast history (T463 made fasts reachable, but a first-time user cannot recognise these as buttons).

## Out of scope for 1.4.2 (noted for 1.5)
Maintenance mode, a weekly "one change" decision, voice logging, notification-response measurement. The craving flow is
already built; its use is counted in T473.
