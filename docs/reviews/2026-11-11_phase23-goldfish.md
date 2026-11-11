# EGM Goldfish review — 004 Phase 23 (v1.4.1), 2026-11-11

This is a fresh-context, read-only review in the uninterrupted preset. The personas were played in sequence in a single context, so it counts as one reviewer's pass. Total: **2 BLOCKER · 9 MAJOR · 7 NIT**. All of them are applied to tasks.md Phase 23. The rewritten tasks name each finding (#1–#18).

| # | Sev | Finding | Resolution (applied) |
|---|---|---|---|
| 1 | 🔴 | The copied instructions contain an example `kalil` block, so it parses as a Meal. The clipboard banner would then offer the example, and Paste would import it. | Add a marker line `KALIL-INSTRUCTIONS`. The parser returns NoBlock for any text that contains it. Regression tests cover this. |
| 2 | 🔴 | The guide only shows while `guideSeen` is false. The owner already has it as true, so they would never see the new button. A second button would also break P1/P10. | The existing Snap action **always** copies, then opens Claude, with no second button. The guide, Settings and onboarding use the same button. A device-only flag `claudeProjectSetUp` switches it to open-only. Snap → Claude = 1 tap. |
| 3 | 🟡 | The "compact form" was undefined, so it could drift. A test that calls the generator proves nothing. SKILL.md lives outside `android/`. | A generator in buildSrc with SKILL.md as `@InputFile` and `compact:start/end` markers. A reviewed golden file, a field-coverage test, a clipboard == asset test, and a limit of ≤ 6,000 chars. |
| 4 | 🟡 | Existing copy, the skill README and the contract still push the skill route on mobile. D-52 was not amended. | T460f rewrites that copy and records D-60. |
| 5 | 🟡 | Claims about the Claude app were unverified: Project creation on Android, a long paste, Project instructions applying to photo chats. | Device verification steps go in ops/manual-tests.md. Until the owner confirms them, the copy says "on a computer". |
| 6 | 🟡 | The banner never sees a no-block clip. NoBlock is also the correct result when Claude asks a question or the photo isn't food. | T460d covers Share and Paste only. Keep the question line and add the copy-instructions line and button. |
| 7 | 🟡 | T461 overrode tile taps: weight goes to Progress via a shared element, workouts go to capture. The series were undefined, and gaps were drawn as 0. | Tapping the tile body opens the sheet, and the sheet's primary action keeps today's behaviour. The `:core` WeekSeries has nullable values, with the series defined per tile. The shared sparkline lives in ui/components. |
| 8 | 🟡 | T462 already mostly exists. | T462 becomes the restore **list** (DR-08): every backup file, newest first, newer-format files disabled. |
| 9 | 🟡 | T464 and the contract disagreed: `unit` holds the portion name, but the contract lists a fixed set of units. | A documentation fix to backup-format, with no format change. The UI falls back to "serving" when the portion is gone. Round trip includes a renamed portion. |
| 10 | 🟡 | The order: review and QA cases must come before code. Regression-first was unscoped. | Add T459 to run first. Regression-first applies to a named list, and the failing runs are logged in build-log. |
| 11 | 🟡 | The frozen-schema rule pointed at the wrong decision. New DataStore keys would leak into backups. | It is the owner's release rule. `FROZEN_V3_SHA256` stays green. New keys are device-only and never go into PortableSettings, and the backup golden stays byte-identical. |
| 12–18 | 🟢 | No duplicate toast on API 33+. An unimported meal already on the clipboard. Hebrew for the T460c/d copy. T463 entry point. T465 retry only on 5xx. Sparkline RTL. T460e wording. | Applied in the task text. |

**Note 2026-11-11 (after review-1 V1-02, review-2 V2-03):** #1's resolution was narrowed in 1.4.1. The parser returns
NoBlock only for the instructions' header line `KALIL-INSTRUCTIONS v<sha8>` on a line of its own
(`^KALIL-INSTRUCTIONS v[0-9a-f]{8}$`), not for any text that contains the word: an answer that mentions it in prose
parses. The bundled text and a whole shared chat that still holds it stay NoBlock. See
`specs/001-mvp-core/contracts/claude-meal-share.md` and qa-flows F29 E2.
