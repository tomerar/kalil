---
name: kalil-release
description: Prepare a Kalil release checkpoint (v0.x.0) — version bump, changelog, README status, merge feature branch to main after green CI so a dev APK is produced. Never creates tags.
---

# Kalil release checkpoint

Precondition: `kalil-checkpoint` passed for the phase.

1. Bump `android/version.properties` to the release version from the spec's Release
   Mapping. Commit `release: vX.Y.0 ready for owner testing`.
2. Append to `CHANGELOG.md` (Keep a Changelog format; English + one Hebrew summary line):
   Added / Changed / Fixed, referencing task IDs and user stories.
3. Update README "Status" and the Releases table (mark the version "in testing").
4. Push; ensure CI green; mark the PR ready; merge with a **merge commit**
   (`gh pr merge --merge`), not squash. The `dev-build` workflow publishes a signed dev
   pre-release APK — record its link in `ops/build-log.md` › Morning report.
4b. Write the QA report `ops/qa/report-vX.Y.Z.md` (skill `kalil-qa`); the release gate
   in `docs/qa-strategy.md` §6 must be met (0 open S1/S2).
5. Write a short **owner test script** for this release in `ops/manual-tests.md`
   (what to tap, what should happen, including an uninstall/reinstall check).
6. **Do not create or push a `v*` tag.** The owner tags after testing on his phone.
7. Re-open/continue work on the feature branch for the next release.

## Distribution check (D-43/D-44, added 2026-11-08)
After the release PR is merged to main (version.properties changed):
1. Confirm the `beta-build` run is green and the new `beta-<version>.<n>` release is **Latest**
   with `kalil-beta.apk` attached; confirm `dev-build` published `alpha-<n>`.
2. README › Download links still resolve; README › Status describes the new version in 2–3
   lines (not a growing run-on list). Release notes = the CHANGELOG section for this version.
3. Never touch `android/app/alpha-debug.keystore` or the `.beta` app id.
4. Report the download link to the owner in the build log.

## Downloads branch (added 2026-11-10, while Actions/uploads are unavailable, D-50)
Every local release also updates the orphan branch `downloads` (only `kalil-beta.apk` + `README.txt`): one new
commit that replaces the APK with the build that passed the release smoke test, README.txt with version, date,
source commit and SHA-256; a normal push, never a force-push. Then set the version and date next to the main
link in README › Download (`https://github.com/tomerar/kalil/raw/downloads/kalil-beta.apk`). Steps:
`ops/local-release.md` §5. First try the Releases upload (`scripts/publish_release.py`); if it works, do both.
