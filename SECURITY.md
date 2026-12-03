# Security policy

## Reporting a vulnerability
Please **don't open a public issue** for security problems. Use GitHub's private reporting instead:
**Security › Report a vulnerability** on this repository
([direct link](https://github.com/tomerar/kalil/security/advisories/new)).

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
- Medication data never leaves the phone. It is excluded from the GitHub sync and from Claude, and masked in crash
  reports.
- Notifications with personal details are hidden on the lock screen.
- Network traffic uses HTTPS only (cleartext traffic is disabled).
