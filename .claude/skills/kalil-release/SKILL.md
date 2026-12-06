---
name: kalil-release
description: Prepare a Kalil release checkpoint — version bump, changelog, README status, merge the feature branch to main after green CI, then the owner runs Actions › release (D-92) which builds, signs, tags and publishes app.kalil as Latest. Never creates tags.
---

# Kalil release checkpoint

Precondition: `kalil-checkpoint` passed for the phase.

1. Bump `android/version.properties` to the release version from the spec's Release
   Mapping. Commit `release: vX.Y.0 ready for owner testing`.
2. Append to `CHANGELOG.md` (Keep a Changelog format; English + one Hebrew summary line):
   Added / Changed / Fixed, referencing task IDs and user stories.
3. Update README "Status" and the Releases table (mark the version "in testing").
4. Push; the local gate (twice, `--rerun-tasks`) is the merge check — `ci` and `dev-build` run only by hand
   (owner, 2026-12-04: save Actions minutes; every commit subject, the merge title included, ends `[skip ci]`).
   Merge with a **merge commit**, not squash. `dev-build` keeps a debug APK as a short-lived Actions artifact;
   it publishes no release (D-92).
4b. Write the QA report `ops/qa/report-vX.Y.Z.md` (skill `kalil-qa`); the release gate
   in `docs/qa-strategy.md` §6 must be met (0 open S1/S2).
5. Write a short **owner test script** for this release in `ops/manual-tests.md`
   (what to tap, what should happen, including an uninstall/reinstall check).
6. **Do not create or push a `v*` tag.** `release.yml` creates `v<version>` itself when the owner runs it (step 1
   below); a failed run leaves no tag.
7. Re-open/continue work on the feature branch for the next release.

## Public release (D-92, replaces the D-43/D-44/D-50 distribution, 2026-12-04)
The public app is `app.kalil`, signed only on GitHub Actions with the owner's private key (4 Actions secrets, made by
`ops/create-signing-key.sh`; the builder never sees the key). After the release PR is merged to main:
1. Ask the owner to press **Actions › release › Run workflow** (on `main`). The workflow reads
   `android/version.properties`, refuses an existing `v<version>` tag, missing secrets, a missing CHANGELOG section
   and the public debug certificate, then tests, builds, signs, smoke-tests and publishes `v<version>` as **Latest**
   with `kalil.apk` + `kalil.apk.sha256` (fixed names — the README and the in-app Update link point to
   `releases/latest`), `kalil-<version>.apk` + its SHA-256 and `kalil-<version>-mapping.txt`. Release notes = the
   CHANGELOG section for this version. Before that, Gradle's `SigningGuard` (`buildSrc/SigningGuard.kt`, 1.9.1
   F1-39) refuses `KALIL_CHANNEL=release` signed with the debug certificate even with
   `-Pkalil.allowDebugSignedRelease=true`, so a debug-signed public APK can't be built locally either.
2. Confirm the run is green and `releases/latest` is `v<version>` with `kalil.apk` and `kalil.apk.sha256`. README ›
   Download still resolves; README › Status describes the new version in 2–3 lines.
3. `beta-build` (`app.kalil.beta`, the fixed debug key) and `dev-build` (`app.kalil.dev`) are **internal Actions
   artifacts only** — never a release, never linked from README, SECURITY or the install guide.
4. Never touch `android/app/alpha-debug.keystore` or the `.beta` app id (the owner's old install depends on them).
5. Report the release link to the owner in the build log.

The `downloads` branch and `scripts/publish_release.py` (D-50) are **no longer the public path**: do not update the
branch or publish a beta as Latest. Without Actions minutes, stop at step 1 and tell the owner — a public release is
only ever built and signed by `release.yml`. `ops/local-release.md` keeps the local gate.
