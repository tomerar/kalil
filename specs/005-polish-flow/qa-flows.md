# QA flows for 005 (v1.4.2) — F30–F33

Method: `docs/qa-strategy.md`, skill `kalil-qa`; each flow is run in the **seven shapes** (good, bad, mixed, edge,
interruption, recovery, first-time) plus the i18n/a11y/theme passes (he/en, light/dark, 100/200 %). IDs continue 004's
F28/F29. Automatable cases are tests; cases marked **(owner)** need the real Claude app and are in `ops/manual-tests.md`.

## F30 — Snap with photo handoff (T470–T473)
*Case IDs added at T473 (2026-11-12) so `android/scripts/qa_coverage.py` can track them; the content is the table that
was here plus the A-12/A-13/A-16/A-21 additions. `[D]` steps are in `ops/manual-tests.md` › M-HANDOFF / M-LOOP.*
- **G1** [A+D] handoff ON, photo taken, "שלח ל-Claude" → intent: package Claude, `image/jpeg` (A-8), content URI, text =
  bundled instructions; Claude opens (owner); after the answer, share → review → אשר saves; loop recorded
  (snap_tap → answer_imported → saved).
- **G2** [A] handoff ON, photo picked from the gallery → same as camera (two ways).
- **G3** [A] handoff OFF → exactly the 1.4.1 route (copy + open) — regression test against 1.4.1 behaviour.
- **G4** [A+D] A-16: a UI test counts Kalil-side actions for ON and OFF; the owner counts Claude's part (M-LOOP).
- **G5** [D] Claude's receiver: image + text in a new chat, the long text whole, the photo visible, its own Send tap
  (research §Unverified 1–3, A-23 5–6; M-HANDOFF).
- **B1** [A] Claude not installed → Play Store page opens (A-9); no crash; photo kept ≤ 24 h, the 1.4.1 route offered.
- **B2** [A] Claude installed but SEND unresolvable / ActivityNotFound → chooser with the same extras → 1.4.1 route (A-9);
  "receiver rejects" is only detectable via זה עבד? / M-HANDOFF.
- **B3** [A] camera app missing, or the camera is cancelled → back to Snap; no empty file; no meal created.
- **M1** [A] photo + a typed note in Claude, then a correction block shared later → update-by-ref (D-59) still works; the
  loop pairs by the first `snap_tap`.
- **E1** [A] very large photo / low storage → cache write fails → clear message, 1.4.1 route offered; nothing half-written.
- **E2** [A+D] the instructions text is long → `EXTRA_TEXT` equals the asset byte for byte; truncation on the owner's
  phone → `ops/questions.md` (unknown #2, M-HANDOFF).
- **E3** [A] two Snaps in a row → one sheet at a time (SnapJobs guard); a **sent** file is never deleted early (A-14).
- **E4** [A] privacy: photos never in backup/export, never in `food_entry`; cache swept at 24 h (fake clock).
- **E5** [A] A-12: OFF → no camera/picker/image-SEND intent and no new cache file.
- **E6** [A] A-13: the sent JPEG has no EXIF GPS and is ≤ 300 KB.
- **E7** [A] A-21: the merged manifest has no CAMERA permission.
- **I1** [A] app killed on the preview → preview restored from saved state, or (file swept) closed; no crash.
- **I2** [A] back from Claude without sending → nothing logged; the loop stays open ≤ 3 h then is dropped; no
  `answer_imported`.
- **R1** [A] "זה עבד?" answered No → stored; the next Snap offers the 1.4.1 route first; the report shows the answer.
- **R2** [A] handoff switched off in Settings mid-way → the next Snap uses the 1.4.1 route; stats unaffected.
- **U1** [A] fresh install, handoff off → no mention of handoff except the Settings switch; the 1.4.1 first-time guide is
  unchanged.
- **U2** [A] the owner enables the experiment → the explanation says what is sent (one photo + instructions), to Claude
  only, on his tap.

**T474 skipped** (A-16, A-22, 2026-11-12): no direct-share target is built, so there is no F30 case for it. Reason: a new
dependency that changes the share sheet even when OFF, and "קליל first" is ranked by the launcher, which no test can show.
The answer back stays Share + pick קליל (unchanged from 1.4.1, covered by F20/F21); M-HANDOFF Q4 is answered "skipped".

## F31 — Copy and header words (T475, T478)
*Case IDs added at T475 (Part B); turned from a table into this list at T481 (2026-11-12) so `qa_coverage.py` reads
them like F30/F33. Same cases, same order; all automated.*
*008 T552 (2026-12-02, FR-E61, FR-E63): the logging streak chip is retired; the streak cases (G2, E1, U1, I1, M1,
R1) now run against the consistency chip that replaced it („השבוע: 3 מתוך 3“, its sheet instead of the freeze rule).
The fasting streak chip (M1) is unchanged. Case ids kept.*
- **G1** [A] `CopyLintTest` on `values-iw` with the extended forbidden list → green; `claude_setup_skills` has no developer id
- **G2** [A] Today header, he/en, 100/200 % → chip shows "12 ימים" / "12 days"; nothing clipped; the chip wraps under the date at 200 % (and at 100 % when the date
  is long, D5-11)
- **B1** [A] a new Hebrew string with `kalil-meal` or the Latin brand "Kalil" → the lint fails with the string id
- **M1** [A] streak 0, Sick/Break mode, a day ahead → no chip (existing rules unchanged)
- **E1** [A] streak 1 vs many → plural forms right in he and en
- **I1** [A] rotate / dark mode with the freeze explanation open → state kept, no crash
- **R1** [A] freeze sheet open + rings hint dismissed, then process death → the hint is not shown again; no crash (A-16)
- **U1** [A] fresh install, first Today → the rings hint shows once and never again; tapping the chip explains the freeze rule
- **G3** [A] (T496, 1.4.4) My day wake-up 08:00 (quiet 22:30–08:00), weigh-in never touched (07:30) → the alarm is armed for
  08:15 (quiet end + 15 min), Settings shows 08:15 and no red „השעה הזו בתוך שעות השקט…“; the stored row stays 07:30
- **E2** [A] (T496, 1.4.4) wake-up 07:00 → the default stays 07:30; a weigh-in time he chose himself inside quiet hours stays
  his (no alarm moved behind his back) and Settings still shows the quiet warning with „Move into my day“

## F32 — Progress "עוד" and the Add-food hub empty state (T477, T479)
*Case IDs added at T475 (Part B); turned from a table into this list at T481 (2026-11-12) so `qa_coverage.py` reads
them like F30/F33. Same cases, same order; all automated.*
- **G1** [A] Progress → "עוד" → "צומות קודמים" / "כל השקילות" → ≤ 2 taps, labelled rows with chevrons
- **G2** [A] every capture action in the hub still there → unchanged from 1.4.1 (C-08)
- **B1** [A] no favorites → one short line, no heading
- **M1** [A] favorites present → the favorites list as before
- **E1** [A] < 2 weeks of weigh-ins; no weigh-ins at all → short card labels; no 3–4 line wraps at 200 %; "כל השקילות" hidden with no data (as today)
- **I1** [A] back from "צומות קודמים" → Progress scroll position kept
- **R1** [A] back from weigh-ins after an edit → Progress shows the updated value; the "עוד" rows still there (A-16)
- **U1** [A] new user on Progress → recognises "עוד" rows as buttons without help

**F30 additions (A-12, A-13, A-16):** now F30 E5, G4, E6 and E7 above.

## F33 — Loop stats & Diagnostics (T473, A-1, A-2, A-10)
*Case IDs added at T473 (2026-11-12) for `qa_coverage.py`; the content is the table that was here.*
- **G1** [A] Snap → import → אשר → one loop: duration, route, Kalil events; Diagnostics shows "Usually" and the last 7.
- **G2** [A] Share report → plain text via the chooser on tap only; holds the loops, craving count, זה עבד? answer.
- **G3** [A] craving: the chip and `+` › בא לי לנשנש counted; the check-in reopen and rotation not counted.
- **B1** [A] `saved` with no open loop / a correction by ref (D-59) → ignored; no loop opened or closed.
- **M1** [A] handoff loops and clipboard loops → medians per route, never mixed.
- **E1** [A] an orphan snap > 3 h → dropped.
- **E2** [A] clock moved back → the negative loop dropped.
- **E3** [A] the 201st event → bounded to 200.
- **E4** [A] privacy: stats in `DeviceLocalStore` (noBackupFilesDir), not in the `settings` DataStore or
  PortableSettings; never in the crash log.
- **I1** [A] process death between Snap and אשר → events persisted; the loop completes after restart.
- **R1** [A] Diagnostics with no data → a calm empty line, no zeros pretending to be data.
- **U1** [A] fresh install → Diagnostics empty; nothing recorded until the first Snap.
