# Tasks: the Kalil bubble + about + safer calculations (013) → v1.9.3

**Inputs:**
- [spec.md](./spec.md): P16, FR-B01…B09, FR-I01…I02, FR-C01…C04, SC-B1…B5, SC-C1…C4.
- [plan.md](./plan.md).
- [copy.md](./copy.md).
- [qa-flows.md](./qa-flows.md): F71–F76.
- `docs/nutrition-method.md`.
- The assets in `docs/brand/bubble/chatgpt/`.
- The visual preview the owner approved: https://claude.ai/artifact/7xE64HvVxZv4FCFKqn3Gnb.

**Status:** ready once 1.9.2 is merged to `main`. Builders never wait (CLAUDE.md). An open point:
- takes the recommended option;
- is logged in `ops/questions.md` ("assumed, to confirm");
- is asked once, at the end.

**Rules**
- **No schema or backup change.** If a task seems to need one: stop it, log it, take the no-schema route.
- **Pure logic in `:core`, test-first.** Log red → green in `ops/build-log.md` under "## v1.9.3 (013)".
- **Every write goes through `ChangeWriter`.** The architecture test (R61) stays green.
- **Regression-first:** before T646 changes `AdaptiveTdee`, add the SC-C1 golden (a 60-day fixture, today's output).
- **UI:** per P1–P16, design-system §P/§Q and kalil-screen. That means he/en, RTL, 200 % font, TalkBack, 48 dp, light/dark, „…“ quotes, bidi-isolated numbers, and per-keystroke typing in UI tests.
- **Commits:** one task = one commit with its id, `[skip ci]`; local gate (D-50).

## Phase 0
- [ ] **T640 STEP 0**
  - EGM Goldfish review of spec, plan, tasks, qa-flows, copy and `docs/nutrition-method.md`; accepted findings go to `## Amendments` (binding).
  - Re-check every file:line in plan.md.
  - Build the **FR-B05 map**: every screen and empty state, with what it shows today and what it will show.
  - List every `setSmallIcon` call, and mark the medication ones.

## Phase 1 — look
- [ ] **T641 Assets.** Write `android/scripts/export_bubble.py` (plan §1) and run it. Commit the outputs and delete the old vector drawables and the launcher colour. Check the size budget (SC-B5).
- [ ] **T642 Theme.**
  - Brand colours in `Color.kt`; the KALIL scheme in light and dark (FR-B06).
  - `ThemeContrastTest` covers all five themes at AA.
  - The data-colour separation test is unchanged and green.
- [ ] **T643 `KalilBubble`.**
  - The `BubbleKind` enum and the asset map (plan §2), with a test that every kind resolves to a drawable.
  - Sizes, idle float and GLOW pulse; reduce-motion, off-screen and background mean no frames (SC-B2, a test with a frame clock).
  - Previews he/en, light/dark.
- [ ] **T644 Icon, splash and notifications.**
  - Adaptive icon, monochrome, and the alpha slate background.
  - Splash background, and the cold-start blink overlay (reduce-motion → none).
  - `ic_stat_kalil` everywhere, except medication notifications, which get `ic_stat_plain`.
  - Icon screenshot tests at 48 dp and 24 px (SC-B1).

## Phase 2 — placements
- [ ] **T645 Placements per the T640 map** (FR-B05).
  - Each placement replaces or fills; nothing is added.
  - The SC-B3 semantics test walks every placement and asserts there is no calorie, weight, protein or BMI text node in the same row or within 48 dp, and no bubble on any medication route.
  - Screenshot checklist in `ops/manual-tests.md` › "QA pass 1.9.3".

## Phase 3 — calculations and safety
- [ ] **T646 `:core` early weeks + activity default** (FR-C01, C02).
  - Write the SC-C1 golden first.
  - Then the tests: `planStart` null, old `planStart`, a new profile on day 27 (`EARLY_WEEKS`) and on day 28 (first update), a restore that keeps `createdAt`, and the activity default.
  - Wire `WeeklyTarget.kt`; add the activity hint line and the per-level examples.
- [ ] **T647 Safety check** (FR-C03).
  - `:core` `SafetyCheck` test-first: every answer and combination, plus "stricter already set → no offer".
  - The onboarding step (before the target), Settings › יעדים › „בדיקת בטיחות“, and the one-time existing-user card (dismissal in DeviceLocalStore).
  - Offers are applied as one ChangeWriter group and are revertible.
  - SC-C4: after every path, grep Room, DataStore, the backup JSON and the crash log for the answers. Nothing may be found.

## Phase 4 — about
- [ ] **T648 „על קליל“** (FR-I01, FR-I02).
  - A More row, then three pages.
  - „איך קליל מחשבת“ shows the user's own numbers through existing `:core` results, with a „למה?“ expander and a source per section.
  - Three „איך זה מחושב?“ links.
  - SC-C3: the constants test against `docs/nutrition-method.md`.
- [ ] **T649 What's new + consistency pass** (FR-B09, B08).
  - One line in `WhatsNew`.
  - Audit every screen against the tokens; fix only differences.
  - Retire the D-65 files to `docs/brand/archive/`.
  - Regenerate the goldens once.

## Phase 5 — release
- [ ] **T650 QA.** F71–F76 in seven shapes, registered in `android/scripts/qa_coverage.py`. The whole suite F01–F76 must be green.
- [ ] **T651 Reviews.** `/ponytail-review`, an independent fresh-context reviewer, and `/egm:egm-drift-report`. Fix the accepted findings.
- [ ] **T652 Release checkpoint 1.9.3.**
  - Version, CHANGELOG he/en, README (new icon and tagline).
  - Mark decisions D-99…D-102 and risks R72…R76 as built; update CLAUDE.md state and design-system §Q.
  - Local beta, sent to the owner as a chat file.
  - Then ONE AskUserQuestion round (spec › Assumed, plus screenshots of: icon, welcome, Food header, empty state, About › calc page, safety check).

## Amendments
(T640 adds the accepted Goldfish findings here. They are binding.)
