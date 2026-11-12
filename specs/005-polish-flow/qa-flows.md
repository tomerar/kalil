# QA flows for 005 (v1.4.2) — F30–F32

Method: `docs/qa-strategy.md`, skill `kalil-qa`; each flow is run in the **seven shapes** (good, bad, mixed, edge,
interruption, recovery, first-time) plus the i18n/a11y/theme passes (he/en, light/dark, 100/200 %). IDs continue 004's
F28/F29. Automatable cases are tests; cases marked **(owner)** need the real Claude app and are in `ops/manual-tests.md`.

## F30 — Snap with photo handoff (T470–T473)

| Shape | Case | Expect |
|---|---|---|
| good | handoff ON, photo taken, "שלח ל-Claude" | intent: package Claude, `image/*`, content URI, text = bundled instructions; Claude opens (owner); after the answer, share → review → אשר saves |
| good | handoff ON, photo picked from the gallery | same as camera (two ways) |
| good | handoff OFF | exactly the 1.4.1 route (copy + open) — regression test against 1.4.1 behaviour |
| bad | Claude not installed | Play Store page opens (as today); no crash; no photo left in cache after "Not now" |
| bad | the Claude receiver rejects the intent | fallback chain: chooser with the same extras → 1.4.1 route; message is supportive, never blames |
| bad | camera permission/app missing, or the camera is cancelled | back to Snap; no empty file; no meal created |
| mixed | photo + a typed note in Claude, then a correction block shared later | update-by-ref (D-59) still works; loop pairs by the first `snap_tap` |
| edge | very large photo / low storage | cache write fails → clear message, 1.4.1 route offered; nothing half-written |
| edge | the instructions text is long | `EXTRA_TEXT` equals the asset byte for byte (test); if the owner's phone truncates it → recorded in `ops/questions.md` (unknown #2) |
| edge | two Snaps in a row | one preview at a time; the older cache file is swept |
| interruption | app killed on the preview / phone call between camera and send | preview state restored from saved state or the file is swept at next start (≤ 24 h); no crash |
| interruption | back from Claude without sending | nothing is logged; the loop stays open ≤ 3 h then is dropped (T473) |
| recovery | "זה עבד?" answered No | stored; next Snap offers the 1.4.1 route first; report shows the answer |
| recovery | switch handoff off in Settings mid-way | next Snap uses the 1.4.1 route; stats unaffected |
| first-time | fresh install, handoff is off | no mention of handoff except the Settings switch; the 1.4.1 first-time guide is unchanged and still correct |
| first-time | owner enables the experiment | the explanation says what is sent (one photo + instructions), to Claude only, on his tap |
| privacy | photos never in backup/export, never in `food_entry`; cache swept at 24 h | tests on the backup golden + cache sweeper with a fake clock |

## F31 — Hebrew text correctness (T475, T476, T478, T479)

| Shape | Case | Expect |
|---|---|---|
| good | `CopyLint` on the whole `values-iw` | 0 findings except the reviewed allow-list |
| good | setup screen he screenshot (100/200 %) read by a person | quotes and Latin runs read in order (G-01, G-02) |
| bad | a new string with `„…“` or a glued Latin prefix is added | the lint fails the build with the string id |
| mixed | a string with a number + unit + Latin brand (e.g. "750 מ״ל", "Kalil") | isolates present; numbers keep order (FT-07 precedent) |
| edge | 200 % font on the touched screens (setup, Today header, Progress, Add-food hub) | nothing clipped or overlapping |
| edge | English locale | unchanged strings, no stray isolates visible |
| interruption | rotate / dark mode switch on the setup dialog | text and focus preserved |
| recovery | n/a (static copy) | — |
| first-time | a user who never saw the hint | the rings hint shows once, never again; the streak chip says what it counts |

## F32 — Add-food hub and Progress navigation (T477, T479)

| Shape | Case | Expect |
|---|---|---|
| good | every capture action reachable from Today within its 004 budget | click-count test per action; table in the PR |
| good | Progress → "עוד" → "צומות קודמים" / "כל השקילות" | ≤ 2 taps, labelled rows with chevrons |
| bad | no favorites | one short line, no large empty area |
| mixed | favorites + recents + yesterday's meal present | "Same as yesterday" appears only if yesterday had that meal |
| edge | no weigh-ins / < 2 weeks of data | the two cards show the short copy, no 3–4-line wraps at 200 % |
| interruption | back from "עוד" sub-screen restores the hub scroll | state kept |
| recovery | owner prefers the old layout | nothing lost: every action still reachable (P8 two ways) |
| first-time | new user opens the hub | Snap is the obvious first thing; "עוד" is understandable without help |
