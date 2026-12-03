# Security policy

## Reporting a vulnerability
Please **don't open a public issue** with the details of a security problem. Use GitHub's private reporting:
**Security › Report a vulnerability** on this repository
([direct link](https://github.com/tomerar/kalil/security/advisories/new)).

If that button isn't there, open an issue titled **"Security contact request"** with no details at all
([direct link](https://github.com/tomerar/kalil/issues/new?title=Security%20contact%20request)); the maintainer will
reply with a private way to send the report.

Include what you found, how to reproduce it and the app version (Settings › About). You'll get an answer as soon as
possible. Kalil is a small volunteer project, so there is no bug bounty.

## Supported versions
Only the latest beta is supported. Fixes ship in a new beta.

## Known issue: the current signing key is public
Current Kalil builds are signed with a key that is committed to this repository (`android/app/alpha-debug.keystore`).
It was meant for private testing, and the repository is now public. In theory, someone could use it to sign an app
that installs over Kalil and reads its data.

To stay safe:
- Install Kalil **only** from the [official download link](https://github.com/tomerar/kalil/raw/downloads/kalil-beta.apk),
  and check the SHA-256 against
  [README.txt on the `downloads` branch](https://github.com/tomerar/kalil/blob/downloads/README.txt).
- Never install a Kalil APK someone sends you from another source.

**Plan:** move to a private release key. Because Android only accepts updates signed with the same key, that switch
will require a one-time backup, reinstall and restore. It will be announced in the changelog with step-by-step
instructions, so no data is lost.

## What protects your data today
- All data is stored in the app's private storage. There is no Kalil server and no account.
- Medication data stays on the phone and in Kalil's own backups (your backup folder and Android's backup to your
  Google account, if it is on). It is never part of the GitHub sync, never sent to Claude, and masked in crash reports.
- Medication notifications keep their text hidden on the lock screen. Other reminders show their text there;
  Android's own lock-screen setting can hide them all.
- Crash reports stay inside the app until you choose to share one.
- Network traffic uses HTTPS only (cleartext traffic is disabled).
