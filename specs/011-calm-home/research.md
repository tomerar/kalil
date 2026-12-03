# Research summary: calm home, safe changes (011)

There are two research notes (web, 2026-12-03). This page gives the decisions they support and where 011 knowingly goes
against them. The details and sources are in the notes:
- [research-logging.md](./research-logging.md): delete gestures and multi-item add (MacroFactor, Lose It!, Cronometer,
  MFP, Noom, Yazio; Material, NN/g, Wear guidance).
- [research-home-undo.md](./research-home-undo.md): summary vs diary, undo/redo on mobile, navigation, what reads as
  professional (MacroFactor, MFP 2026, Cronometer, Oura, Apple Health, Google Health, Samsung Health; Apple HIG, NN/g).

A third note, [design-research.md](./design-research.md), covers the platform side: Material 3 Expressive
(material3 1.5), Android 16 / targetSdk 37, components, RTL and TalkBack, and five conflicts (C1–C5) between the spec
and the platform. C1, C2, C3 and C5 are applied in design-system §P, ux-flows and tasks (T600a). C4 is open
(see below).

## What the research says → what 011 does
| # | Finding | Evidence | 011 decision |
|---|---|---|---|
| 1 | A swipe that deletes on release is the main source of "it disappeared" complaints, especially while scrolling | Cronometer forum threads; NN/g contextual swipe; Wear threshold guidance | **No swipe on rows at all** (owner: "no swipe"). Delete = editor „מחק“ or selection mode, two ways (P8). FR-H50/H51 |
| 2 | Undo must say *what* it undoes, and it must not vanish while the user is busy | NN/g (Drive snackbar easy to miss); Apple HIG (name the action, show the result) | A **persistent change bar** that names the item, amount and kcal, with no timeout. FR-H42 |
| 3 | Undoing only the last action is not enough when users act in quick bursts | NN/g Rosala 2020 | A **journal** with any-group revert, for 30 days. FR-H40/H41/H43 |
| 4 | A redo stack is lost by the next change, which confuses users | Stack-model behaviour; HIG | **Revert = a new change; redo = revert of the revert.** It is never lost. plan §3 |
| 5 | A trash nobody can find doesn't help | Kalil G-4; Drive/Photos trash patterns | „רק מחיקות“ inside the changes sheet + More › „נמחקו לאחרונה“ + the bar's „שינויים“ link |
| 6 | Users who log a meal of several foods hate bouncing between screens | MacroFactor Plate, Cronometer multi-add, Noom "Add more", MFP "Add checked" | **Stay in the add flow** with a meal tray; "+" per row adds the default portion. FR-H30…H32 |
| 7 | Splitting summary and diary works only if home keeps a 1-tap way to log, and nothing small disappears | MFP 2026 backlash (rating 1.82→2.23): lost glanceable list, copy item, day swipe; Cronometer "dashboard adds clicks" | Food card shows per-meal kcal + a one-tap usual chip; function table with "≤ old taps + 1" (SC-H4); copy, move and day swipe kept in Food |
| 8 | A surprise layout switch angers users | MFP: users learned of the change after the update | One-time "what moved" card + 3-step coach mark (H7) |
| 9 | 3–5 bottom destinations; areas as real nav destinations for predictive back | Android design guide; Navigation Compose ≥ 2.8 | Today · Food · Progress · More; areas are routes. FR-H10/H11 |
| 10 | Professional look = one hero metric, equal secondary cards, one primary action, state colour only, dense lists, not giant cards | Oura 2025, MacroFactor, Apple Health; MFP counter-example | Hero + equal `AreaCard`s + FAB; compact rows in Food. design-system §P |

## Where 011 goes against a research recommendation (on purpose)
- **research-logging rec. 7 ("keep the meal list on Today")**: the owner chose summary + area cards (2026-12-03,
  answer 2). The risk (MFP) is mitigated by finding 7: per-meal kcal on the Food card, 1-tap usual, and the
  regression-pinned function table.
- **research-home-undo rec. 6 ("per-area list, 7 days")**: 011 keeps one sheet with area filters, for **30 days**
  (aligned with tombstones, D-42) so restore and history tell the same story.
- **research-home-undo rec. 4 ("snackbar, Long duration")**: replaced by the persistent bar (owner: "the undo button
  is too short… needs a better solution").

## Open: C4, how long the bar stays
The platform research recommends showing a change on home only if it is under 10 minutes old (stale feedback reads
as current state). The owner asked for a bar that "doesn't disappear". The spec keeps the owner's rule (it goes on
the next change, ✕, tab switch or a new day) until he decides; it is a question for T600.

## Open (to measure, not to guess)
- Tap counts of competitors are our counts, not published figures [U in the notes]. SC-H3 measures Kalil's own.
- Compose snackbar durations (4 s / 10 s) are from memory [U]. They no longer matter: the bar has no timeout.
