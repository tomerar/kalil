# QA flows for 005 (v1.4.2) — F30–F32

Method: `docs/qa-strategy.md`, skill `kalil-qa`; each flow is run in the **seven shapes** (good, bad, mixed, edge,
interruption, recovery, first-time) plus the i18n/a11y/theme passes (he/en, light/dark, 100/200 %). IDs continue 004's
F28/F29. Automatable cases are tests; cases marked **(owner)** need the real Claude app and are in `ops/manual-tests.md`.

## F30 — Snap with photo handoff (T470–T473)

| Shape | Case | Expect |
|---|---|---|
| good | handoff ON, photo taken, "שלח ל-Claude" | intent: package Claude, `image/*`, content URI, text = bundled instructions; Claude opens (owner); after the answer, share → review → אשר saves; loop recorded (snap_tap → answer_imported → saved) |
| good | handoff ON, photo picked from the gallery | same as camera (two ways) |
| good | handoff OFF | exactly the 1.4.1 route (copy + open) — regression test against 1.4.1 behaviour |
| bad | Claude not installed | Play Store page opens (as today, A-9); no crash; photo kept ≤ 24 h, hint offers the 1.4.1 route |
| bad | Claude installed but SEND unresolvable / ActivityNotFound | chooser with the same extras → 1.4.1 route (A-9); "receiver rejects" is only detectable via זה עבד? / M-HANDOFF |
| bad | camera permission/app missing, or the camera is cancelled | back to Snap; no empty file; no meal created |
| mixed | photo + a typed note in Claude, then a correction block shared later | update-by-ref (D-59) still works; loop pairs by the first `snap_tap` |
| edge | very large photo / low storage | cache write fails → clear message, 1.4.1 route offered; nothing half-written |
| edge | the instructions text is long | `EXTRA_TEXT` equals the asset byte for byte (test); if the owner's phone truncates it → recorded in `ops/questions.md` (unknown #2) |
| edge | two Snaps in a row | one sheet at a time (SnapJobs guard); a **sent** file is never deleted early, only after 24 h (A-14) |
| interruption | app killed on the preview / phone call between camera and send | preview state restored from saved state or the file is swept at next start (≤ 24 h); no crash |
| interruption | back from Claude without sending | nothing is logged; the loop stays open ≤ 3 h then is dropped (T473); no `answer_imported` |
| recovery | "זה עבד?" answered No | stored; next Snap offers the 1.4.1 route first; report shows the answer |
| recovery | switch handoff off in Settings mid-way | next Snap uses the 1.4.1 route; stats unaffected |
| first-time | fresh install, handoff is off | no mention of handoff except the Settings switch; the 1.4.1 first-time guide is unchanged and still correct |
| first-time | owner enables the experiment | the explanation says what is sent (one photo + instructions), to Claude only, on his tap |
| privacy | photos never in backup/export, never in `food_entry`; cache swept at 24 h | tests on the backup golden + cache sweeper with a fake clock |

## F31 — Copy and header words (T475, T478)

| Shape | Case | Expect |
|---|---|---|
| good | `CopyLintTest` on `values-iw` with the extended forbidden list | green; `claude_setup_skills` has no developer id |
| good | Today header, he/en, 100/200 % | chip shows "12 ימים" / "12 days"; nothing clipped; the chip moves under the date at 200 % |
| bad | a new Hebrew string with `kalil-meal` or the Latin brand "Kalil" | the lint fails with the string id |
| mixed | streak 0, Sick/Break mode, a day ahead | no chip (existing rules unchanged) |
| edge | streak 1 vs many | plural forms right in he and en |
| interruption | rotate / dark mode with the freeze explanation open | state kept, no crash |
| recovery | freeze sheet open + rings hint dismissed, then process death | the hint is not shown again; no crash (A-16) |
| first-time | fresh install, first Today | the rings hint shows once and never again; tapping the chip explains the freeze rule |

## F32 — Progress "עוד" and the Add-food hub empty state (T477, T479)

| Shape | Case | Expect |
|---|---|---|
| good | Progress → "עוד" → "צומות קודמים" / "כל השקילות" | ≤ 2 taps, labelled rows with chevrons |
| good | every capture action in the hub still there | unchanged from 1.4.1 (C-08) |
| bad | no favorites | one short line, no heading |
| mixed | favorites present | the favorites list as before |
| edge | < 2 weeks of weigh-ins; no weigh-ins at all | short card labels; no 3–4 line wraps at 200 %; "כל השקילות" hidden with no data (as today) |
| interruption | back from "צומות קודמים" | Progress scroll position kept |
| recovery | back from weigh-ins after an edit | Progress shows the updated value; the "עוד" rows still there (A-16) |
| first-time | new user on Progress | recognises "עוד" rows as buttons without help |

**F30 additions (A-12, A-13, A-16):** OFF → no camera/picker/image-SEND intent and no new cache file; a UI test counts
Kalil-side actions for ON and OFF; the sent JPEG has no EXIF GPS and is ≤ 300 KB; the merged manifest has no CAMERA.

## F33 — Loop stats & Diagnostics (T473, A-1, A-2, A-10)

| Shape | Case | Expect |
|---|---|---|
| good | Snap → import → אשר | one loop: duration, route, Kalil events; Diagnostics shows "Usually" and the last 7 |
| good | Share report | plain text via the chooser on tap only; holds the loops, craving count, זה עבד? answer |
| bad | `saved` with no open loop / a correction by ref (D-59) | ignored; no loop opened or closed |
| mixed | handoff loops and clipboard loops | medians per route, never mixed |
| edge | orphan snap > 3 h; clock moved back; 201st event | dropped; negative dropped; bounded to 200 |
| interruption | process death between Snap and אשר | events persisted; the loop completes after restart |
| recovery | Diagnostics with no data | a calm empty line, no zeros pretending to be data |
| first-time | fresh install | Diagnostics empty; nothing recorded until the first Snap |
| privacy | stats storage | in `DeviceLocalStore` (noBackupFilesDir), not in the `settings` DataStore or PortableSettings; never in the crash log |
| craving | chip and `+` › בא לי לנשנש counted; check-in reopen and rotation not counted | count = user taps |
