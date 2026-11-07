# Manual Test Scripts (owner, on the OnePlus 10T)

## Always — data safety (every release)
1. Log 2 meals, 1 water, 1 weight. Wait 15 min (or tap Settings › Backups › Back up now).
2. Confirm the backup folder contains a fresh `kalil-latest.json`.
3. Install the new APK **over** the old one → all data still there.
4. Uninstall → reinstall → choose "Restore from folder" → all data back.

## Per release
<!-- kalil-release appends a section per version: what to tap, what should happen. -->
