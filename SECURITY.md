# Security policy

## Reporting a vulnerability
Please **don't open a public issue** with the details of a security problem. Use GitHub's private reporting:
**Security › Report a vulnerability** on this repository
([direct link](https://github.com/tomerar/kalil/security/advisories/new)).

If that button isn't there, open an issue titled **"Security contact request"** with no details at all
([direct link](https://github.com/tomerar/kalil/issues/new?title=Security%20contact%20request)); the maintainer will
reply with a private way to send the report.

Include what you found, how to reproduce it and the app version (More › About Kalil). You'll get an answer as soon as
possible. Kalil is a small volunteer project, so there is no bug bounty.

## Supported versions
Only the latest release is supported. Fixes ship in a new release.

## Official download
The official download is the APK on [GitHub Releases › Latest](https://github.com/tomerar/kalil/releases/latest)
(the first one is 1.10.0). Its SHA-256 is published next to it in the same release, and it is signed with Kalil's
private release key, which is not in this repository.
- Check the SHA-256 of the file you downloaded against the one in the release.
- Never install a Kalil APK someone sends you from another source.

## Known issue: beta builds use a public key
Beta builds (`app.kalil.beta`) are signed with a key that is committed to this repository
(`android/app/alpha-debug.keystore`). It was meant for private testing, and the repository is now public. In theory,
someone could use it to sign an app that installs over such a beta and reads its data.

If you still use a beta, move to the release: Android only accepts updates signed with the same key, so the move is a
one-time backup, install of the release and restore. The steps are in [ops/install-guide.md](ops/install-guide.md)
("Moving from beta to Kalil"), so no data is lost.

## What protects your data today
- All data is stored in the app's private storage. There is no Kalil server and no account.
- Medication data never appears on the home screen and stays on the phone and in Kalil's own backups (your backup folder and Android's backup to your
  Google account, if it is on). It is never part of the GitHub sync, never sent to Claude, and masked in crash reports.
- Medication notifications keep their text hidden on the lock screen. Other reminders show their text there;
  Android's own lock-screen setting can hide them all.
- Crash reports stay inside the app until you choose to share one.
- Network traffic uses HTTPS only (cleartext traffic is disabled).
