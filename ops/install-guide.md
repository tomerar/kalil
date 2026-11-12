# Installing and using Kalil (owner guide)

## Two apps
| | **Kalil beta** — daily use | **Kalil alpha** — try new builds |
|---|---|---|
| App id | `app.kalil.beta` | `app.kalil.dev` |
| When a new one appears | each new version (v0.10, v1.0, …) | every merge to main |
| Where | GitHub › tomerar/kalil › **Releases › Latest** (`beta-…`) | Releases › `alpha-…` (pre-release) |
| Speed / size | optimized (R8) | debug, bigger and slower |

Both are signed with one fixed key (D-43), so **every update installs over the previous one and
keeps all data. Never uninstall first.**

## First install (once, ~10 min)
1. On the phone, open github.com/tomerar/kalil/releases/latest in the browser (signed in to
   GitHub — the repo is private) → tap the `.apk` → allow "install unknown apps" for the browser.
2. Onboarding: profile, goals, day setup.
3. Permissions — say yes to: notifications, alarms & reminders (exact alarms), camera.
   **Battery: choose "Don't optimize"** (OnePlus kills reminders otherwise — the onboarding
   battery step opens the right screen).
4. Settings › Backup → choose a folder (e.g. `Documents/Kalil`). Automatic backups go there.
   This is what protects your data and moves it between apps.
5. Food photos (D-60; no key needed): Kalil › + › „צלם ב-Claude“ copies the instructions and opens Claude → paste them
   in a new chat (or once into a Claude Project) → attach the photo and send → Share Claude's answer → Kalil → אשר.
   The skill `kalil-meal` is optional. Manual and barcode logging always work.
6. Optional: Health Connect (steps), widgets on the home screen.

## Update
Open Releases › Latest → download → install over. Done.

**Never install an older Kalil over a newer one** (for example a 1.3 APK over 1.4). Newer versions change the
data format, and an older app can't read it. From 1.4 on, an older app that finds newer data does not crash: it
shows "this data needs a newer Kalil" with an **Export** button — export, then install the newest version again
(G6).

## Move data between beta and alpha (or to a new phone)
In the source app: Settings › Backup › Back up now. In the target app: Settings › Backup →
choose **the same folder** → Restore → pick the newest file. The app keeps a safety copy
before restoring.

## If Kalil crashes
Open Kalil again once. A report appears in `Download/Kalil/kalil-crash-<time>.txt` (Files app)
and in `logs/` inside your backup folder. Attach that file in the chat with the architect.
Beta builds are minified; the release's `*-mapping.txt` decodes the report.

## Later (optional)
- Claude companion (hourly review): needs the private `kalil-data` repo + a fine-grained token
  + the scheduled task — set up together with the architect.
- A "real" release key (`app.kalil`) only matters for the Play Store; not needed now.
