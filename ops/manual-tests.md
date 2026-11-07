# Manual Test Scripts (owner, on the OnePlus 10T)

## Always — data safety (every release)
1. Log 2 meals, 1 water, 1 weight. Wait 15 min (or tap Settings › Backups › Back up now).
2. Confirm the backup folder contains a fresh `kalil-latest.json`.
3. Install the new APK **over** the old one → all data still there.
4. Uninstall → reinstall → choose "Restore from folder" → all data back.

## US2 — data is never lost (detailed, ~15 min)
Setup: install the APK, choose **Start fresh**, pick a folder such as `Documents/Kalil`.
1. Log data on Today (meals arrive in v0.1.0; until then use Settings › Backups › Import of a
   backup file you trust).
2. Settings › Backups › **Back up now** → "Backed up"; the status line shows the time.
   In the Files app, `Documents/Kalil` contains `kalil-latest.json` and `daily/kalil-<today>.json`.
3. Settings › Backups › **Export everything** → save to Downloads → the file opens as JSON.
4. **Uninstall** Kalil. Reinstall the same APK.
5. First screen = "Welcome to Kalil" with **Restore from backup folder** (not an empty Today).
   Tap it → pick `Documents/Kalil` → "Backup found … N meals · N days" → **Restore**.
6. Expected: Today opens directly (no setup again); all data is back. API keys must be
   entered again (they are never in backups — by design).
7. Damage test: rename `kalil-latest.json` to `x.json`, uninstall, reinstall, restore from
   the folder → the newest **daily** copy is used ("The newest file was damaged…").
8. Banner test: in the Files app delete the `Documents/Kalil` folder, add something in
   Kalil, wait ~15 min (or Back up now) → Today shows "Backups aren't working right now"
   → **Fix** opens Settings › Backups.
9. Language: switch to עברית on the welcome screen — the whole flow is RTL and in Hebrew.

## Per release
<!-- kalil-release appends a section per version: what to tap, what should happen. -->

### v0.1.0 — Log food fast & never lose data (~20 min)
Prerequisite: install the newest `dev-*` APK over any earlier Kalil (never uninstall first).
1. Fresh install → "Welcome to Kalil" → **Start fresh** → choose `Documents/Kalil` → About you →
   Goal: drag the pace slider — it stops at 1% of your weight; the target card explains the
   number. **Start using Kalil** → Today shows the full target "left today".
2. Settings (avatar) › AI: paste your Gemini key → **Test connection** → "Works".
3. Today › camera button → photo of a plate → the review screen opens at once → "Analyzing…"
   → items appear. Change one portion with − / +, pick "1 tbsp" for oil → **Confirm**. Today
   shows the meal with photo, the ring updates, an "Undo" snackbar appears.
4. Airplane mode → take another photo → the entry shows "Waiting for analysis" and does NOT
   change calories → tap it → **Enter manually** → save → it counts. Turn airplane mode off.
5. Edit the first meal → **Save as a favorite**. Long-press the camera button → Favorite →
   tap the meal → logged (2 taps). Undo works.
6. Long-press → Barcode → photo of a product barcode → amount → **Log it**. An unknown
   product: enter per-100 g values once; scan again → it is known.
7. Long-press → Describe it → "2 eggs and a slice of bread" → Analyze → review → Confirm.
8. Delete an entry (swipe or editor) → Undo restores it.
9. Settings › Backups → **Back up now** → in Files, `Documents/Kalil/kalil-latest.json` exists.
   Then run "Always — data safety" above (install over, uninstall/reinstall + restore).
10. Switch language to עברית on the welcome screen or in Settings — everything is RTL Hebrew,
    numbers like "85 / 140" read correctly.
