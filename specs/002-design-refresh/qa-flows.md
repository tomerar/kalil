# QA Flow Catalog — 002-design-refresh (F14–F19)

Method: [`docs/qa-strategy.md`](../../docs/qa-strategy.md) (six shapes: **G** good · **B** bad ·
**M** mixed · **E** edge · **I** interruption · **R** recovery). `[A]` automated · `[D]` device.
F01–F13 from 001 remain the regression baseline for every 002 release.

## F14 Themes, contrast, reduce motion (US-D1, US-D2 · FR-D02–D04, FR-D11)
- **G1** [A] Each theme × light/dark renders all key screens (screenshot matrix).
- **G2** [A] Distinctness test: ΔE ≥ 12 among data colors and vs primary in every scheme.
- **G3** [A] Contrast test: AA for every text role in every scheme × contrast level.
- **B1** [A] Corrupt/unknown appearance value in DataStore/backup → falls back to Kalil/System.
- **M1** [A] Change theme while a sheet is open → sheet re-themes, no crash, state kept.
- **E1** [A] System contrast High + in-app override Standard → override wins; clear override → system.
- **E2** [A] Animator scale 0 → no animation; in-app reduce motion → 150 ms fades.
- **I1** [A] Process death during theme reveal → theme applied on restart.
- **R1** [A] Restore backup → appearance restored.
- **U1** [A] First visit to Settings › Appearance at 200 %: every theme is one radio button named by its theme, exactly one (the current) reads as selected, reduce motion is one named switch; en + he. *(added 1.9.1 finish)*

## F15 Bento Today & layout policy (US-D3 · FR-D05, FR-D13)
- **G1** [A] Persona states (morning, lunch window, active fast, workout evening, all done)
  → expected hero, spotlight and slot order (policy unit tests).
- **G2** [A] Anchors (water tile, FAB, NextActionCard, nav) have identical bounds across all states.
- **B1** [A] Missing data (no weight yet, no Health Connect) → tiles show empty states, no gaps.
- **M1** [A] Fast ends while the app is open → layout unchanged until next resume.
- **E1** [A] Font scale 1.5/2.0 → one column, same order, no truncated numbers.
- **E2** [A] Occlusion check: no text under FAB/nav in en/he, 100/200% (FR-D13).
- **I1** [A] Rotation / process death → same layout.
- **R1** [A] Life mode switched back to Normal → hero and spotlight restored on resume.
- **U1** [A] (003 T322) Tap the three rings → a legend in words and numbers ("Water: 50%").
- **U2** [A] (003 T322) Steps off → the tile says "Connect steps from your phone".
- **U3** [A] (003 T322) A number with its unit is one bidi-isolated run in Hebrew ("92.4 ק״ג").
- **U4** [A] (003 T323 E-03) Steps off → the tile opens Settings › Workouts, where the steps switch is.

## F16 Capture continuity & motion (US-D4, US-D5 · FR-D01–D03, FR-D06)
- **G1** [A] One FAB tap opens the labelled "what to log" sheet (003 FR-E09); long-press / the TalkBack action "Snap in Claude" opens the Claude app (D-52). *(changed 003/1.3.0; was: tap = camera, long-press = menu of 6)*
- **G2** [A] Confirm → exactly one CONFIRM haptic at commit; value spring ends without overshoot.
- **B1** [A] A meal with no usable items (a ≤ 1.2 photo left without analysis, now FAILED by T354) → Confirm stays disabled, "Enter manually" shown, no haptic. *(changed 1.3.0; there is no in-app analysis since D-52)*
- **M1** [A] Confirm while the target meal slot is off-screen → fade fallback, Today scrolls to entry.
- **E1** [A] 10 rapid +250 taps → 10 logs, ticks rate-limited per type.
- **E2** [A] Predictive back mid-gesture cancel → state unchanged.
- **I1** [A] Process death on Review → nothing lost: the Claude meal comes back for review (001 F05 I1 still green).
- **R1** [A] Confirm on a Claude review for a closed day → „ביטול“ in the ask keeps the review with its items, nothing written, no haptic; „פתח והוסף“ later saves it once with exactly one CONFIRM haptic. *(added 1.9.1 finish)*
- **U1** [A] First tap on the main button: every way to log is listed and labelled in words (003 FR-E09). *(added 1.9.1 finish)*

## F17 Life modes (US-D8 · FR-D09)
- **G1** [A] Each mode applies the FR-D09 table to reminders, targets, streaks, fasting/workouts.
- **G2** [A] Adaptive TDEE excludes Sick/Travel/Break days (fixture).
- **B1** [A] Planned end in the past → mode ends at next resume, Normal restored.
- **M1** [A] Travel + time-zone change → logical day follows device zone, no duplicate day.
- **E1** [A] Mode starts mid-day → that day counts as mode day; streak paused, not broken.
- **R1** [A] Backup/restore and data-repo export include the mode; Claude-visible in `profile.json`.
- **I1** [A] A reboot while Sick: the reminders re-armed by a fresh process still follow Sick (no meal nag, water helps); after the planned end Normal brings the meal reminder back. *(added 1.9.1 finish)*
- **U1** [A] First look at life modes: four choices, each one radio button with its name and one line of what changes, Normal marked current, no length to choose for Normal; en + he. *(added 1.9.1 finish)*

## F18 Weekly Story (US-D8 · FR-D10)
- **G1** [A] Persona week → 5 deterministic cards; Monday 06:00 availability.
- **B1** [A] Week with < 3 logged days → rough-week variant, kind copy.
- **M1** [A] Claude narrative missing → cards complete without it.
- **E1** [A] RTL: chart and tap zones mirror; numbers isolated.
- **E2** [A] No auto-advance; TalkBack reads each card fully.
- **I1** [A] Process death mid-story → resume on same card.
- **R1** [A] The phone was off on Monday morning → on the next start the story of the week just ended is built once (five cards), never twice across starts, and waits unseen for the status line. *(added 1.9.1 finish)*
- **U1** [A] The first story ever: installed on Thursday → no story about that part-week; after his first full week (two days logged) the kind rough-week variant ("Every logged meal helps"), each card one readable node; en + he. *(added 1.9.1 finish)*

## F19 Lock screen, widgets, notifications (US-D6 · FR-D07, FR-D08)
- **G1** [A+D] API ≤ 35: ongoing fasting notification with countdown, progress, actions (owner's phone).
- **G2** [A] API 36 with promotion allowed → ProgressStyle promoted; content identical.
- **B1** [A] Promotion not allowed / permission missing → P1 fallback automatically.
- **M1** [A+D] End fast from notification → Today, fast history and Claude export updated.
- **E1** [A] Update cadence ≤ every 15 min + phase edges (no battery drain).
- **E2** [A+D] Widgets in each theme; checklist toggles update Today.
- **E3** [A] Cut-off day, kitchen still open → no notification, but a wake-up exactly when it closes (added by the builder, Phase 15 review).
- **I1** [D] Reboot during fast → notification restored with correct remaining time.
- **R1** [A] Notifications were off when the fast started; he turns them back on mid-fast and returns to Kalil → the ongoing fasting notification comes back at once with the right end time (one notification, no second fast). (BUG-090) *(added 1.9.1 finish)*
- **U1** [D] First time adding a widget: the picker preview and the first render show today's numbers (never a blank "loading"), and a tap opens Kalil on home. *(added 1.9.1 finish)*
