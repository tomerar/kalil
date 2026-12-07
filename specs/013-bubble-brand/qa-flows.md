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

**T650 (2026-12-07):** the bullets are the checked catalog (`android/scripts/qa_coverage.py`); every cell of the table
above has at least one. New ids were added for cells that had none; nothing was renumbered. First-time cases use the
script's letter **U** (F74 F1 → U1, F76 F1 → U1), F75 G1–G5 became one line each, and F75 S1 (SC-C4) is **E3**.
F75's table cells "journaled" and "from „שינויים“" read per Amendment A-2 (nothing is journaled; „בטל“ restores).

## F71 — icon, splash, glyph (FR-B01…B03)
- **G1** [D] Launcher icon on a Pixel-style and a Samsung launcher, light and dark wallpaper.
- **G2** [D] Android 13+ themed icon on, then the monochrome icon tinted.
- **G3** [A] The Android 12+ splash takes the brand ink (`values-v31`), no splash library (A-14).
- **G4** [A] A launcher cold start blinks once (frame 1, closed eyes, frame 1, gone within 500 ms; touches pass).
- **B1** [A] Every density is exported, and the adaptive icon has its own background, foreground and monochrome layers
  (a launcher without themed icons uses the colour layers; a missing density falls back to the nearest one).
- **M1** [A] Alpha and daily app side by side: different backgrounds and different labels.
- **E1** [A] `ic_stat_kalil` and `ic_stat_plain` are white and alpha only, at every density.
- **E2** [A] Medication notifications use `ic_stat_plain` (builder test over the notification builders).
- **E3** [A] The welcome at 200 % in Hebrew (RTL): bubble, wordmark and tagline shown, every button 48 dp and reachable.
- **I1** [A] Reduce-motion → no blink overlay.
- **I2** [D] Cold start killed during the blink → the next start is normal, one blink.
- **R1** [D] Reinstall over 1.9.2 → the icon updates, the data is kept.
- **U1** [D] A stranger recognises the app from the icon after onboarding.

## F72 — placements (FR-B05, SC-B3)
- **G1** [A] Every row of the T640 map renders its kind (screenshot per placement).
- **B1** [A] No kind → nothing is drawn and nothing crashes; every kind's picture is in the APK (a kind is a closed enum
  with a compile-time drawable, so an unknown kind or a missing picture cannot build — T650 assumption #29).
- **M1** [A] A header bubble and an empty screen together (Water, Movement with nothing logged) → only one bubble.
- **E1** [A] SC-B3 semantics walk: no number node in the same row or within 48 dp; no bubble on any medication route.
- **E2** [A] Frame clock: 0 frames with reduce-motion, off-screen, or in background.
- **E3** [A] Dark theme: the same placements, one bubble, the picture untinted.
- **I1** [A] Rotate (save and restore the state) while the bubble animates → one bubble, still there, no crash.
- **U1** [A] An empty Food day: the bubble is silent for TalkBack, the words and the add buttons say what to do.

## F73 — colours (FR-B06)
- **G1** [A] `ThemeQualityTest` (A-9: no separate `ThemeContrastTest`): every role pair ≥ 4.5:1 for text (3:1 for large
  text and icons), five themes, light and dark; the Kalil theme wears ink, cream and mint.
- **M1** [A] Switch the theme KALIL → Forest → KALIL: the brand colours come back exactly, data colours never change.
- **E1** [A] The data-colour separation test is unchanged and green.
- **E2** [A] Mint is never text on cream; medium and high contrast never read weaker than standard.
- **I1** [A] A theme switch back to KALIL during the reveal: the theme is saved first, a process death keeps it.
- **U1** [D] A stranger reads every button (light and dark, 200 %).

## F74 — early weeks + activity (FR-C01, C02)
- **G1** [A] SC-C1 golden: 60-day fixture, `planStart` null vs. 400 days ago → identical.
- **G2** [A] SC-C2: new profile, complete logging → day 27 `EARLY_WEEKS`, day 28 `Updated`.
- **B1** [A] Weigh-ins only in the first two weeks → day 28 still waits, with the honest no-weigh-ins reason (not
  `EARLY_WEEKS`), and the target stays.
- **M1** [A] An old profile gets the 1.9.2 targets (the `target_history` golden).
- **E1** [A] Days 13, 14 and 15 after the plan start are dropped, kept and kept.
- **E2** [A] The logical day (04:00): a profile created at 02:30 belongs to the day before; day 0 counts from there.
- **E3** [A] A DST change inside the first four weeks: the first update is still the run on day 28.
- **E4** [A] A restored profile (reinstall + Merge, fresh `createdAt`) never restarts the early weeks (A-1).
- **I1** [A] The weekly run killed before its write → the next start writes the week's one row; a second run that week
  writes nothing.
- **R1** [A] Restore an old backup (a plan from before 1.9.3) on a new install → no early weeks.
- **U1** [A] The onboarding default is SEDENTARY; the hint text is present (he/en).

## F75 — safety check (FR-C03, SC-C4)
- **G1** [A] Pregnant → Maintenance offered, applied with the Progress path.
- **G2** [A] Breastfeeding → pace at most 0.5 and floor at least 1,800.
- **G3** [A] Eating disorder → professional support, no number changes.
- **G4** [A] Insulin or a low-sugar medicine → talk to the doctor, no number changes.
- **G5** [A] Kidney → protein 0.8 g per kg of the latest weight.
- **B1** [A] Decline every offer („לא עכשיו“) → nothing changes.
- **M1** [A] A combination → one apply with every accepted offer, one „בטל“ (A-2).
- **E1** [A] "Stricter already" → no offer.
- **E2** [A] „אף אחד מאלה“ → straight on, only the done flag.
- **E3** [A] SC-C4 (was S1): after every path, no answer string or enum name in Room, DataStore, the backup JSON or the
  crash log.
- **I1** [A] Process death mid-check → restarts clean, nothing stored.
- **R1** [A] „בטל“ restores the profile and the target row (A-2: nothing is journaled).
- **U1** [A] The check's copy (it says nothing is stored) is copy.md word for word, he/en.

## F76 — about + links (FR-I01, I02, SC-C3)
- **G1** [A] The calc page numbers equal the app's own (same `:core` results), for 3 personas.
- **G2** [A] Each link opens its section.
- **B1** [A] No profile yet (first run) → the calc page shows the example, marked as one.
- **M1** [A] A manual target → the page says the target is manual.
- **E1** [A] SC-C3: constants in `docs/nutrition-method.md` = `:core` constants.
- **E2** [A] 200 %: every section has its heading, „למה?“ and source, 48 dp, long sources wrap.
- **I1** [A] Rotate on page 2 with an expander open → the expander stays open, the scroll stays.
- **R1** [A] Coming back to the page (Back, or a restored state) keeps his own scroll; the link does not land again.
- **R2** [D] Back from a link returns to Today / Progress at the same scroll.
- **U1** [D] A stranger reads page 2 and explains their target in one sentence.
