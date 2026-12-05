# QA flows: the Kalil bubble + about + safer calculations (013), F71–F76

**Method:** `docs/qa-strategy.md`, seven shapes.
- **[A]** automated; the test name carries the id (`F71_G1`).
- **[D]** a device step in `ops/manual-tests.md` › "QA pass 1.9.3".
- **Data:** never the owner's real data.

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| **F71 Icon, splash, glyph** | New icon on the launcher; themed icon on 13+; splash ink; one blink | Missing density → falls back cleanly; launcher without themed icons | Alpha and beta installed side by side: different backgrounds and labels | 24 px glyph; 200 % font on the welcome; RTL | Cold start killed during the blink | Reinstall over 1.9.2 → icon updates, data kept | A stranger recognises the app from the icon after onboarding |
| **F72 Bubble placements** | Each FR-B05 place shows its kind | Asset missing → nothing drawn, no crash | Empty state + header on one screen → only one bubble | Reduce-motion; off-screen; background; dark | Rotate with the bubble animating | — | A stranger on an empty Food day understands what to do |
| **F73 Brand colours** | KALIL theme ink, cream, mint; data colours unchanged | — | Switch theme KALIL ↔ Forest ↔ back | AA in every role, light and dark; mint never text on cream | Theme switch during reveal | — | A stranger reads every button |
| **F74 Early weeks + activity** | New profile: day 27 `EARLY_WEEKS` line, day 28 first update | Weights only in the first 2 weeks → still waiting, honest line | Old profile: identical targets to 1.9.2 (golden) | Day 13/14/15 boundaries; DST; logical day 04:00; restored profile | Weekly update killed mid-run | Restore an old backup → no early weeks | Onboarding preselects SEDENTARY; the hint line is visible |
| **F75 Safety check** | Pregnant → offer Maintenance → accept → journaled, revertible | Decline every offer → nothing changes | Breastfeeding + kidney → both offers, one group | Stricter pace already → no pace offer; "none" → straight on | Process death mid-check → restarts, nothing stored | Revert the group from „שינויים“ | A stranger understands that nothing is stored (copy test) |
| **F76 About + links** | Three pages; calc page shows own numbers; links land on their section | No profile yet (first run) → the calc page shows an example, marked as one | Manual target set → the page says the target is manual | 200 %; TalkBack reads each section; long sources wrap | Rotate on page 2 with an expander open | Back from a link returns to the same scroll | A stranger can explain where 1,750 kcal came from after reading |

## F71: icon, splash, glyph (FR-B01…B03)
- **G1** [D] Launcher icon on a Pixel-style and a Samsung launcher, light and dark wallpaper.
- **G2** [D] Android 13+ themed icon on, then the monochrome icon tinted.
- **E1** [A] `ic_stat_kalil` and `ic_stat_plain` are white and alpha only, at every density.
- **E2** [A] Medication notifications use `ic_stat_plain` (builder test over the notification builders).
- **I1** [A] Reduce-motion → no blink overlay.

## F72: placements (FR-B05, SC-B3)
- **G1** [A] Every row of the T640 map renders its kind (screenshot per placement).
- **B1** [A] An unknown kind or missing drawable renders nothing and logs a masked warning.
- **E1** [A] SC-B3 semantics walk: no number node in the same row or within 48 dp; no bubble on any medication route.
- **E2** [A] Frame clock: 0 frames with reduce-motion, off-screen, or in background.

## F73: colours (FR-B06)
- **G1** [A] `ThemeContrastTest`: every role pair ≥ 4.5:1 for text (3:1 for large text and icons), five themes, light and dark.
- **E1** [A] The data-colour separation test is unchanged and green.

## F74: early weeks + activity (FR-C01, C02)
- **G1** [A] SC-C1 golden: 60-day fixture, `planStart` null vs. 400 days ago → identical.
- **G2** [A] SC-C2: new profile, complete logging → day 27 `EARLY_WEEKS`, day 28 `Updated`.
- **E1** [A] Days 13, 14 and 15 after the plan start are dropped, kept and kept.
- **F1** [A] The onboarding default is SEDENTARY; the hint text is present (he/en).

## F75: safety check (FR-C03, SC-C4)
- **G1–G5** [A] One test per answer → its offer or screen.
- **M1** [A] A combination → one ChangeWriter group with every accepted offer.
- **E1** [A] "Stricter already" → no offer.
- **R1** [A] Revert the group → profile back to before.
- **S1** [A] SC-C4: after every path, no answer string or enum name in Room, DataStore, the backup JSON or the crash log.

## F76: about + links (FR-I01, I02, SC-C3)
- **G1** [A] The calc page numbers equal the app's own (same `:core` results), for 3 personas.
- **G2** [A] Each link opens its section.
- **E1** [A] SC-C3: constants in `docs/nutrition-method.md` = `:core` constants.
- **F1** [D] A stranger reads page 2 and explains their target in one sentence.
