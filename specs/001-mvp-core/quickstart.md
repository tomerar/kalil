# Quickstart — Owner Setup

One-time steps only the owner can do. The builder lists which are needed each morning
in `ops/build-log.md`.

## 1. Install an APK on the OnePlus 10T
1. On the phone open GitHub (app or browser, signed in) → `tomerar/kalil` → Releases.
2. Download the newest `kalil-*.apk` (dev pre-releases are named `dev-<n>`).
3. Allow "Install unknown apps" for the browser/GitHub app when prompted.
4. Updates: install the newer APK over the existing one — never uninstall first.

## 2. Back up the signing key (critical, once)
The builder created `~/kalil-signing/` on the machine where it ran. Copy the `.jks` file
and the passwords into your password manager. Without it, new versions can't update the
installed app.

## 3. Gemini API key (free)
1. Go to Google AI Studio → Get API key (no credit card needed for the free tier).
2. Kalil → Settings → AI → paste key → "Test connection".

## 4. Data repo for Claude (v0.2.0+)
1. Create a **private** repo `tomerar/kalil-data` (empty).
2. GitHub → Settings → Developer settings → Fine-grained tokens → New token:
   repository access = only `kalil-data`; permissions → Contents: Read and write.
3. Kalil → Settings → Claude sync → repo `tomerar/kalil-data` + token → "Sync now".

## 5. Claude hourly review (v0.2.0+)
Follow `ops/claude-scheduled-task.md` (created by the builder in T058): ask Claude (the
architect session) to create the scheduled task — hourly 07:00–23:00 Asia/Bangkok.

## 6. First run in the app
1. Choose "Start fresh" (or restore), pick a backup folder (e.g., `Documents/Kalil`).
2. Allow notifications and exempt Kalil from battery optimization (OnePlus:
   Settings → Battery → Battery optimization → Kalil → Don't optimize).
