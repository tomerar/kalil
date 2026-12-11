# Installing and using Kalil (owner guide)

## The apps
| | **Kalil** — the public app (first release 1.10.0) | **Kalil beta** — the owner's old install |
|---|---|---|
| App id | `app.kalil` | `app.kalil.beta` |
| Signed with | a private release key (GitHub Actions secrets only, D-92) | the public test key in this repo (D-43) |
| Where | GitHub › tomerar/kalil › **Releases › Latest** (`kalil.apk` + its SHA-256) | internal builds only (sent as a file); never published |

Each app installs over its own previous version and keeps all data. **Never uninstall first.** The beta and the
public app are two different apps (different keys), so one can't install over the other: move the data once with a
backup (below). The alpha (`app.kalil.dev`) builds are no longer published.

## Moving from beta to Kalil (once)
The beta is signed with a key anyone can read in this repository, so it can't be the public app. Move once, while
both apps are installed — never uninstall the beta first.
1. **In Kalil beta:** Settings › My backup › **Back up now**. Note the backup folder (for example `Documents/Kalil`).
2. **Install Kalil** (`app.kalil`) from Releases › Latest (`kalil.apk`) — next to the beta. Check the SHA-256 shown on
   the release page if you like.
3. **In Kalil:** at the start choose "Restore from backup" (or later Settings › My backup › More options › Restore from folder) → choose
   **the same folder**. The beta's file (`kalil-app.kalil.beta-latest.json`) is listed → Restore.
4. **Things that don't move with a backup — set them again in Kalil:**
   - permissions: notifications, alarms & reminders (exact alarms), and **Battery › Don't optimize**;
   - GitHub sync: paste the token again (Settings › Claude connection) — tokens are never in a backup — and turn photo sharing
     back on if you used it (it starts off in a new install);
   - Health Connect (Settings › Health & watch): steps and weight, and workouts and sleep from the watch if you use them;
   - home-screen widgets: remove the beta's widgets and add Kalil's;
   - the medication area (Settings › Advanced › Medication support) if you used it — its data comes back with the
     backup — and any custom notification sounds.
5. Check Today, Food, Progress and the backup card in Kalil. Then uninstall the beta.

## First install (once, ~10 min)
1. On the phone, open github.com/tomerar/kalil/releases/latest in the browser → tap `kalil.apk` → allow
   "install unknown apps" for the browser.
2. Onboarding: profile, goals, day setup.
3. Permissions — say yes to: notifications and alarms & reminders (exact alarms). The barcode scanner and photos use
   the system's own scanner and camera, so Kalil asks for no camera permission.
   **Battery: choose "Don't optimize"** (OnePlus kills reminders otherwise — the onboarding
   battery step opens the right screen).
4. Settings › My backup → choose a folder (e.g. `Documents/Kalil`). Automatic backups go there.
   This is what protects your data and moves it between apps.
5. Food photos (D-60; no key needed): Kalil › + › „צלם ב-Claude“ copies the instructions and opens Claude → paste them
   in a new chat (or once into a Claude Project) → attach the photo and send → Share Claude's answer → Kalil → אשר.
   The skill `kalil-meal` is optional. Manual and barcode logging always work.
6. Optional: Settings › Health & watch (steps, weight, watch workouts and sleep), widgets on the home screen, and the
   medication area (Settings › Advanced › Medication support, then More › Medication).

## Update
Open Releases › Latest → download → install over. Done.

**Never install an older Kalil over a newer one** (for example a 1.3 APK over 1.4). Newer versions change the
data format, and an older app can't read it. From 1.4 on, an older app that finds newer data does not crash: it
shows "this data needs a newer Kalil" with a **Share a copy of the data** button — share a copy, then install the newest version again
(G6).

## Move data to a new phone
In the source app: Settings › My backup › Back up now. In the target app: "Restore from backup" at the start, or
Settings › My backup › More options › Restore from folder → choose **the same folder** → pick the newest file. The app keeps a safety copy
before restoring.

## If Kalil crashes
Open Kalil again once. Kalil keeps the report inside the app: More › About Kalil › **Share crash report** sends it
where you choose (for example the chat with the architect). A copy also appears in `logs/` inside your backup folder
(`kalil-crash-<time>.txt`). Release builds are minified: the `kalil-<version>-mapping.txt` asset on the `v<version>`
release decodes the report (for an internal beta build, the mapping is in its `kalil-beta-apk` Actions artifact).

## Later (optional)
- Claude companion (hourly review): needs the private `kalil-data` repo + a fine-grained token
  + the scheduled task — set up together with the architect.
