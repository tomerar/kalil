# Feature Spec: Polish and a shorter Claude loop (005)

**Status**: Draft for review (EGM Goldfish before building) · **Created**: 2026-11-12 · **Release**: v1.4.2 (one release)
**Input**: owner request 2026-11-12 (scope: "polish + shorten the Claude loop"; depth: code and screens audit + app
comparison; no waiting for real-use notes), [research.md](./research.md), [gaps.md](./gaps.md).
**Builds on**: 004 (P8–P10), 003 (P1–P7), D-52 / D-60 (Claude meal import and first-time route). Easy Mode principles still apply.

## Why
Logging by photo is the owner's main habit, and it is the one place the app still costs a lot of effort: the photo is
taken and judged in a different app, and every meal needs open Claude → find the chat → attach → (paste) → send →
share back → confirm (see [gaps.md](./gaps.md) G-04). On top of that the newest screens have visible Hebrew
direction bugs (G-01…G-03) and a few screens are harder to read than they need to be (G-06…G-09). 1.4.2 removes the
overhead we control, measures the rest, and fixes what a user sees.
**Evidence**: annotated screenshots and a flow diagram in [gaps.md](./gaps.md#evidence-annotated-screenshots-hebrew--light--100--from-the-repos-own-screenshot-tests);
before → after examples and a test sketch for every task in [tasks.md](./tasks.md#rationale-and-examples-read-before-building).

## Goal (one sentence)
A meal photo gets from Kalil to Claude and back in **fewer actions than today, measured**, and nothing on the touched
screens looks broken in Hebrew.

## Scope
**In**: (A) Claude loop shortcuts + loop measurement; (B) Hebrew/RTL copy correctness; (C) screen polish: Add-food hub,
Today header words, Progress "more" section and card copy; (D) docs drift (README).
**Out** (stay in 1.5 candidates): maintenance mode, a weekly "one change" decision, voice logging, notification-response
analytics, a second craving feature (the craving flow exists). **No schema change** (D-58; schema 3 stays frozen);
new keys are device-only DataStore keys, never in `PortableSettings`; backup goldens stay byte-identical.

## New principle (added to `docs/design-system.md` Part A as §N)
- **P11 Text that mixes scripts is part of the design.** Any Hebrew string that contains a Latin word, a number with a
  unit, or quotes is checked by the copy lint and a screenshot. Quotes are Hebrew-style “…”; a Latin run next to
  punctuation or a Hebrew prefix is isolated with FSI/PDI. A new screen is not done until its Hebrew screenshot has
  been read with this in mind.

## Action budgets for the photo loop (new, like 004's tap budgets)
Counted in **actions** (taps, selections, typing, switching app), the way MacroFactor counts them (research §1).
Estimates, to be replaced by the measured numbers from T473:

| Step | Today (1.4.1, Project set up) | 1.4.2 handoff ON (target) |
|---|---|---|
| Start in Kalil | Snap (1) | Snap (1) |
| Get the photo into Claude | open Claude, find the Project/new chat, attach/camera, send (≈ 5–6) | camera shutter + accept (2), "Send to Claude" (1), Send in Claude (1) |
| Bring the answer back | Share + pick Kalil (2) | Share + pick Kalil (2) — T474 may make it 1 |
| Confirm | אשר (1) | אשר (1) |
| **Total** | **≈ 9–10** | **≈ 7–8** |

Budget: **handoff ON ≤ 8 actions** from Today to a saved meal; handoff OFF must not get worse than 1.4.1.

## User stories
- **US-P1 Send the photo from Kalil (P8, P10).** With the experimental handoff on, Snap opens the camera (or the gallery:
  two ways), then one button, "שלח ל-Claude", opens Claude with the photo and the instructions already in a new chat.
  A line says what to do next ("שלח, ואז שתף את התשובה ל-Kalil"). If Claude doesn't open or shows nothing, a visible
  "לא עבד? העתק הוראות" runs today's 1.4.1 route (D-60). Off = today's behaviour exactly.
- **US-P2 Know the real number (P10).** Kalil keeps, on the device only, the time and action count of the last loops
  (Snap → answer seen → saved) and how often the craving flow is opened. Settings › Diagnostics shows the median and the
  last seven; the shareable report includes them. Nothing leaves the phone.
- **US-P3 Hebrew that reads right (P11).** The setup screen and every Hebrew string with quotes or Latin words reads
  correctly in RTL; a lint keeps it that way.
- **US-P4 A calmer Add-food hub (P2, P8).** The hub stops repeating the whole capture list: Snap and "Same as yesterday" stay
  first-class; barcode, manual, paste and My foods sit one tap away under "עוד", and no action's tap budget gets worse.
  An empty favorites block is one short line.
- **US-P5 Words where there were only icons (P1).** The triple rings say what they are (a one-time hint, then a small
  caption), and the streak chip says "12 ימים" with its freeze mark explained on tap.
- **US-P6 Progress that explains itself (P1).** "Past fasts" and "All weigh-ins" become a labelled "More" list with chevrons;
  the two wrapped cards get short copy.
- **US-P7 Docs match the app (D-60).** README "How to log food" describes the 1.4.1 route.

## Functional requirements
- **FR-P01** `ClaudeHandoff` builds an `ACTION_SEND` intent: `setPackage(com.anthropic.claude)`, type `image/*`,
  `EXTRA_STREAM` = a `FileProvider` content URI of the photo, `EXTRA_TEXT` = the bundled instructions (same generator as
  D-60, one source), `FLAG_GRANT_READ_URI_PERMISSION`. If the package can't resolve it, fall back to the system chooser
  with the same extras; if that fails, the 1.4.1 route.
- **FR-P02** Handoff is **off by default** and labelled an experiment (D-64) until the owner has verified it on his phone;
  the switch lives in Settings › Claude. A "it worked / it didn't" answer after the first use is stored as a device
  setting and written to the diagnostics report.
- **FR-P03** Photos taken for the handoff live in app cache only, are deleted after 24 h and on "Not now"; they are never
  added to the log or backups. Sharing happens only on the user's tap.
- **FR-P04** Loop stats (`SnapLoopStats`, `:core`, test-first): events `snap_tap`, `handoff_sent`, `answer_seen`,
  `saved`, `craving_open`; a loop is `snap_tap` → `saved` within 3 h; actions are counted by the UI; median and the last
  seven are derived. Stored as device-only DataStore keys (no schema).
- **FR-P05** Copy lint (`CopyLint`) fails the build on: `„`/`“` pairs in `values-iw`; a Latin run (≥ 2 letters)
  adjacent to a Hebrew letter through `-` / `־` without isolates; an unbalanced FSI/PDI. A short allow-list is
  explicit and reviewed.
- **FR-P06** Today: the rings get a visible caption/hint (once), and the streak chip shows words; at 200 % font both
  still fit (FlowRow already moves the chip under the date).
- **FR-P07** Progress "More" list: two rows ("כל השקילות", "צומות קודמים") with a chevron, reachable in ≤ 2 taps as today.
- **FR-P08** Add-food hub: capture buttons reduced to Snap + Same as yesterday + "עוד"; every action keeps its budget
  from 004 (documented before/after in the PR).
- **FR-P09** Every new Hebrew string passes P11; screenshots for the touched screens (he/en, light/dark, 100/200 %).
- **FR-P10** (S3, optional) Kalil is published as a direct-share target so it is first in Claude's share sheet; skipped if
  not reliable (T474).

## Success criteria
- **SC-P1** `CopyLint` reports 0 findings on `values-iw`; the two known strings (G-01, G-02) are fixed and their screenshots
  re-read.
- **SC-P2** With handoff ON on the owner's phone: Today → saved meal in ≤ 8 actions, recorded by T473; with handoff OFF the
  count is no worse than 1.4.1 (also recorded).
- **SC-P3** `FROZEN_V3_SHA256` green, backup goldens byte-identical, no `Migration`.
- **SC-P4** All existing tests green; new tests fail on 1.4.1 first (regression-first, logged); the seven QA shapes pass for F30–F32.
- **SC-P5** Fresh-context review (EGM Goldfish) **after the last fix round** passes with 0 S1/S2.

## Risks (added to `docs/risks.md` as R32–R34 by T480)
- **R32** The handoff does not work with Claude's receiver (image + text, new chat). Prevention: spike first, default OFF, the
  1.4.1 route stays one tap away. Detection: T473 loop stats and the "it didn't work" answer.
- **R33** A photo of food is sent to Claude by mistake. Prevention: explicit "שלח ל-Claude" tap, cache-only, 24 h cleanup.
- **R34** Hub decluttering buries an action the owner uses. Prevention: tap-budget table before/after, "עוד" is one tap,
  QA flows F32.

## Clarifications
### 2026-11-12 (owner, via the architect session)
- Scope of 1.4.2: **polish + shorten the Claude loop** (not polish only; not the craving button).
- Research depth: **code and screens audit + comparison with leading apps**.
- Owner will not wait for real-use notes before the spec is written; real-use findings go to `ops/feedback.md` and 1.5.
### Decisions the architect took (owner can overturn)
- D-61 scope; D-62 bidi rule; D-63 local loop measurement; D-64 handoff is an experiment, OFF by default.
- Correction to the architect's earlier advice: the craving flow already exists, so it is *measured*, not rebuilt.

[NEEDS CLARIFICATION: none blocking. Owner to confirm after the T470 spike whether the handoff default may be switched to ON in 1.4.3.]
