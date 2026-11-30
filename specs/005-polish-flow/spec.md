# Feature Spec: Polish and a shorter Claude loop (005)

**Status**: Approved with amendments (STEP 0 Goldfish 2026-11-12, [tasks.md › Amendments](./tasks.md#amendments) A-1…A-24 bind) · **Created**: 2026-11-12 · **Reviewed**: 2026-11-12
([architect self-review](../../docs/reviews/2026-11-12_005-architect-review.md), AR-01…AR-13 applied) · **Release**: v1.4.2
**Input**: owner request 2026-11-12 (scope: "polish + shorten the Claude loop"; depth: code and screens audit + app
comparison; no waiting for real-use notes), [research.md](./research.md), [gaps.md](./gaps.md).
**Builds on**: 004 (P8–P10), 003 (P1–P7, incl. **P7 one name, one language, „…“ quotes**), D-52 / D-60.
**Layout**: like 004, the plan is folded into [tasks.md](./tasks.md) (order, rules, rationale and examples per task)
and its `## Amendments` block; there is no separate plan.md.

## Why
Logging by photo is the owner's main habit, and his main struggle is consistency (`docs/product-brief.md`). The photo is
taken and judged in a different app, and every meal costs about **10 actions** (estimate, gaps G-04): open Claude →
find the chat → attach → send → share back → confirm. Half of those happen where Kalil can't help today. A few screens
also make a first-time user guess (G-06, G-08, G-09), and the README still describes the old setup (G-10).
1.4.2 removes the overhead Kalil can remove, **measures** the loop, and fixes what a user sees.
**Evidence**: annotated screenshots and a flow diagram in [gaps.md](./gaps.md#evidence-annotated-screenshots-hebrew--light--100--from-the-repos-own-screenshot-tests);
a before → after and a test sketch for every task in [tasks.md](./tasks.md#rationale-and-examples-read-before-building).

## Goal (one sentence)
A meal photo gets from Kalil to Claude and back in **fewer actions than today, measured**, and the touched screens
explain themselves to a first-time user.

## Scope
**In**: (A) photo handoff to Claude (experiment, OFF by default) + loop measurement; (B) screen polish: setup-screen
jargon, Today header words, Progress "More" section and card copy, empty favorites block; (C) docs drift (README).
**Out** (1.5 candidates): maintenance mode, a weekly "one change" decision, voice logging, notification-response
analytics, a second craving feature (one exists: `+` › "בא לי לנשנש", craving chip, 10-minute timer, check-in), any
change to the Hebrew quote style (P7 stands, AR-01/AR-02).
**No schema change** (D-58; schema 3 stays frozen); new keys are device-only DataStore keys, never in
`PortableSettings`; backup goldens stay byte-identical.

## Action budget for the photo loop (new, like 004's tap budgets)
Counted in **actions** (taps, selections, switching app), the way MacroFactor counts them (research §1). The 1.4.1 column
is an estimate; T473 measures Kalil's part and the owner counts Claude's part in `M-LOOP`.

| Step | 1.4.1 (Project set up) | 1.4.2 handoff ON (target) |
|---|---|---|
| Start in Kalil | Snap (1) | Snap (1) |
| Photo into Claude | open the Project (1), new chat (1), camera (1), shutter (1), accept (1), send (1) | source pick (1), shutter (1), accept (1), "שלח ל-Claude" (1), Send in Claude (1) |
| Answer back | Share (1) + pick קליל (1) | Share (1) + pick קליל (1) (T474 skipped, A-22) |
| Confirm | אשר (1) | אשר (1) |
| **Total** | **≈ 10** | **≈ 9** (A-4) |

*Amended (A-4): ON adds a source pick (camera/gallery) → ≈ 9; budget ON ≤ 9 and fewer than OFF in M-LOOP.* Budget (original): **handoff ON ≤ 8 actions** from Today to a saved meal; handoff OFF is exactly 1.4.1 (not worse).

## User stories
- **US-P1 Send the photo from Kalil (P8, P10).** With the experimental handoff on, Snap opens the camera or the gallery
  (two ways), then one button, "שלח ל-Claude", opens Claude with the photo and the instructions in one share. A line says
  what to do next ("שלח ב-Claude, ואז שתף את התשובה לקליל"); it shows for 1.5 s *before* Claude opens over Kalil (the
  1.4.1 hint's pause; leaving Kalil in that time cancels the share and keeps the photo, R1-01). A visible "לא עבד? העתק הוראות" always runs the 1.4.1 route
  (D-60). Off = today's behaviour exactly.
- **US-P2 Know the real number (P10).** Kalil keeps, on this device only (`DeviceLocalStore`, A-2), the time of the last
  loops (Snap → answer imported → saved), the Kalil events of each loop (A-10 rule 5), and how often the craving flow opens.
  Settings › מתקדם › About › אבחון (A-1) shows "בדרך כלל" (the median) and the last seven per route; "שתף דוח" shares a
  plain-text report only on his tap. Nothing leaves the phone otherwise. *(Amended per A-1, A-2, A-10.)*
- **US-P3 Plain words on the setup screen (P7).** The one-time setup note for skill users drops the developer id
  `kalil-meal`; `CopyLintTest` keeps such ids out of Hebrew copy.
- **US-P4 A calmer Add-food hub (P2).** With no favorites the hub shows one short line instead of a heading and a
  sentence. The capture buttons stay: the hub is the "all the ways to log" screen of the craving sheet (re-audit C-08).
- **US-P5 Words where there were only icons (P1).** The streak chip says "12 ימים" and explains the freeze on tap; the
  triple rings get a one-time hint.
- **US-P6 Progress that explains itself (P1).** "כל השקילות" and "צומות קודמים" become a labelled "עוד" list with chevrons;
  the two wrapping cards get short, true texts (A-3): "ממוצע ללא תנודות", and the 30-day tile's empty value "אחרי חודש של
  שקילות" (the change needs more than 30 days of trend). At 200 % the cards stack so no text wraps to 3–5 lines.
- **US-P7 Docs match the app (D-60).** README "How to log food" describes the 1.4.1 route.

## Functional requirements
- **FR-P01** `ClaudeHandoff` builds an `ACTION_SEND` intent: `setPackage(com.anthropic.claude)`, type `image/jpeg` (A-8),
  `EXTRA_STREAM` = a `FileProvider` content URI (authority `${applicationId}.files`, cache path `capture/`),
  `EXTRA_TEXT` = the bundled instructions (`ClaudeInstructions.text`, the D-60 generator, one source), `ClipData` with the
  URI, `FLAG_GRANT_READ_URI_PERMISSION`. Fallbacks in order: package can't resolve → system chooser with the same extras →
  the 1.4.1 route.
- **FR-P02** Handoff is **off by default**, labelled an experiment (D-64), switch in Settings › זיהוי אוכל (A-17). After the first use
  Kalil asks once "זה עבד?" (yes/no); the answer is a device setting and appears in the diagnostics report.
- **FR-P03** Handoff photos live in app cache only, are deleted after 24 h and on "לא עכשיו"; they never enter the log or
  backups. A photo is shared only on the user's tap.
- **FR-P04** `SnapLoopStats` (`:core`, test-first). Events (A-10): `snap_tap`, `source_pick`, `handoff_sent`,
  `copy_instructions`, `answer_imported` (a `kalil` block arrives by Share, clipboard banner or paste), `saved` (a **new**
  Claude meal), `craving_open` (his tap only). A loop is `snap_tap` → `saved` within 3 h; an orphan `snap_tap` is dropped
  after 3 h; a Snap after an import, a send or a copy starts a new loop (A-10 rule 1, amended by R1-02). Kalil records
  duration and **its own** events; the Claude-side count comes from `M-LOOP` (owner). Median and last seven are derived
  per route. One serialized key in `DeviceLocalStore` (never `PortableSettings`, the settings DataStore or Auto Backup,
  A-2), bounded to the last 200 events. *(Amended per A-1, A-2, A-10.)*
- **FR-P05** `CopyLintTest` (existing, 003 FR-E12) also forbids developer ids such as `kalil-meal` in `values-iw`.
- **FR-P06** Today: the streak chip shows its unit (new plural `streak_days_short`: "12 ימים"; `streak_days` stays the
  TalkBack sentence) and explains the freeze on tap (the real rule: one missed day per 7 days doesn't break the streak,
  two in a row end it, `core/.../today/TodayHeader.kt`); the fasting chip keeps a fasts unit and no tap (A-7). The rings
  get a one-time hint through a separate device flag `rings_hint_seen`, shown only after the coach-mark tour
  (`coachMark == null`, A-6). At 200 % nothing is clipped; the chip wraps under the date (a FlowRow), at 100 % too when
  the date is long (D5-11).
- **FR-P07** Progress "עוד" list: two rows with chevrons, each ≤ 2 taps from the tab Progress opens on (as T463).
- **FR-P08** Add-food hub: the empty favorites block is one line. No capture button moves (C-08).
- **FR-P09** Every new or changed string: he/en, passes `CopyLintTest` (P7), screenshots of the touched screens
  (he/en, light/dark, 100/200 %), and the Hebrew screenshots are read at native size.
- **FR-P10** (S3, optional) Kalil is a direct-share target so it is first in Claude's share sheet; skipped if unreliable.
  **Skipped** 2026-11-12 (A-22): a new dependency that changes the share sheet even when OFF, and the ranking is the
  launcher's; Kalil stays an ordinary `text/plain` share target.

## Success criteria
- **SC-P1** With handoff ON on the owner's phone: Today → saved meal in ≤ 9 actions and fewer than with handoff OFF
  (A-4; Kalil part from T473, Claude part from `M-LOOP`); with handoff OFF the flow is unchanged from 1.4.1 (regression test).
- **SC-P2** `FROZEN_V3_SHA256` green, backup goldens byte-identical, no `Migration`.
- **SC-P3** All existing tests green incl. `CopyLintTest` and F28; new tests fail on 1.4.1 first (regression-first,
  logged); F30–F33 pass in the seven shapes.
- **SC-P4** A fresh-context review (EGM Goldfish) **after the last fix round** passes with 0 S1/S2.

## Risks (in `docs/risks.md`)
- **R32** The handoff doesn't work with Claude's receiver (image + text, new chat). Prevention: spike first, default OFF,
  the 1.4.1 route one tap away. Detection: loop stats and the "זה עבד?" answer.
- **R33** A meal photo is sent to Claude by mistake, or stays on the phone. Prevention: explicit tap, cache-only, 24 h sweep.

## Clarifications
### 2026-11-12 (owner, via the architect session)
- Scope of 1.4.2: **polish + shorten the Claude loop** (not polish only; not a craving button).
- Research depth: **code and screens audit + comparison with leading apps**.
- The spec is written now; real-use findings go to `ops/feedback.md` and 1.5.
### 2026-11-30 (owner, multiple choice — hotfix 1.4.4)
- The Settings › Reminders overlap (the „התראות“/„סוללה“ cards drawn over „כמה תזכורות“ and the toggles): **fix now, as
  hotfix 1.4.4** (Phase 26, T495).
- The weigh-in reminder **follows the wake-up time**: its default is **15 minutes after quiet hours end**; a time he chose
  himself stays (and still gets the quiet-hours warning when it can't ring). Phase 26, T496.
### Decisions the architect took (owner can overturn)
- D-61 scope; D-62 no new bidi rule (P7 stands); D-63 local loop measurement; D-64 handoff is an experiment, OFF by default.
- Corrections to the architect's earlier advice: the craving flow already exists (measured, not rebuilt); the "+" button
  does not hide a card (bottom padding 112dp); the Hebrew "bidi bugs" were not bugs (AR-01).

[NEEDS CLARIFICATION: none blocking. After `M-HANDOFF` the owner decides whether the handoff may default to ON in 1.4.3.]
