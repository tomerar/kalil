# Local release — the normal path (D-50, amended by D-92)

Since the owner's ruling of 2026-12-04 (save Actions minutes) `ci` and `dev-build` run only by hand, so this local gate
is the merge check for every release. The builder session has the Android SDK; GitHub's REST API still works.

**Before a public release** (`release.yml` refuses otherwise): `android/version.properties` holds a version with no
`v<version>` tag yet, and `CHANGELOG.md` has a `## [<version>]` section (its text becomes the release notes).

1. **Gate locally** on the PR branch, fresh (no cached test results):
   `./gradlew --console=plain clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks`
   then `:app:verifyRoborazziDebug :app:assembleDebug`, then `./gradlew -p buildSrc test --rerun-tasks` (V1-08:
   buildSrc is its own build). All green, or don't merge.
2. **Merge the PR** with the REST API (`PUT /repos/tomerar/kalil/pulls/<n>/merge`, merge_method=merge) and
   note in the PR: "CI unavailable (Actions quota); local gate green at <sha>".
3. **Publish (D-92, since 1.8.1):** the public app (`app.kalil`) is built and signed only by GitHub Actions. Ask the
   owner to press **Actions › release › Run workflow** on `main`. It creates the `v<version>` tag and publishes
   `kalil.apk` + `kalil.apk.sha256` (and `kalil-<version>.apk`, its SHA-256 and the mapping) as **Latest**. Without
   Actions minutes there is no public release: stop here and tell the owner. Never sign a public APK locally.
   Gradle enforces this too (1.9.1, F1-39): `buildSrc/SigningGuard.kt`, run before `preReleaseBuild`, refuses
   `KALIL_CHANNEL=release` signed with the debug certificate, **even with** `-Pkalil.allowDebugSignedRelease=true`
   (the override is only for non-release experiments). Release.yml's apksigner check stays the second guard.
4. **Internal builds only:** `beta-build` (`app.kalil.beta`, the fixed debug key) and `dev-build` (`app.kalil.dev`) are
   Actions artifacts, never releases. A local beta build (below) is only for the owner's existing `app.kalil.beta`
   install, sent as a chat file if he asks — never published, never linked:
   ```
   git checkout main && git pull
   cd android
   KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=<n> ./gradlew --console=plain -Dorg.gradle.jvmargs="-Xmx5g" :app:assembleRelease
   python3 scripts/release_smoke.py
   ```
   Local beta builds use run number **100, 101, …** (versionCode = base·1000 + n); never reuse one.
5. **Retired (D-92):** publishing a beta as Latest via REST (`scripts/publish_release.py`) and the `downloads`
   branch (`raw/downloads/kalil-beta.apk`) are no longer the public path. Don't update either.
6. Log everything in `ops/build-log.md`.

**History (before D-92):** the entries below record the old local beta path (beta as Latest via REST, chat file, the
`downloads` branch).

**v1.4.0 (2026-11-10):** beta 1.4.0 run **104** built from main 1366211 (PR #19), `app.kalil.beta` 1.4.0-beta.104
(code 10400104), fixed key 3F:24:7B…, smoke OK (18.5 MB). Upload dry run still 415 → sent as a chat file. **v1.4.1 (2026-11-11):** beta 1.4.1 run **105**, `app.kalil.beta` 1.4.1-beta.105 (code 10401105), fixed key
3F:24:7B…, smoke OK (18.5 MB), holds `assets/kalil-instructions.txt`; published via the `downloads` branch.
**v1.4.2 (2026-11-12):** beta 1.4.2 run **106**, `app.kalil.beta` 1.4.2-beta.106 (code 10402106), fixed key, published
via the `downloads` branch.
**v1.4.3 (2026-11-12):** beta 1.4.3 run **107**, `app.kalil.beta` 1.4.3-beta.107 (code 10403107), fixed key, new icon (D-65),
published via the `downloads` branch.
**v1.4.4 (2026-11-30):** hotfix, beta 1.4.4 run **108**, `app.kalil.beta` 1.4.4-beta.108 (code 10404108), fixed key
(Phase 26: reminder cards overlap T495, weigh-in follows wake-up T496).
**v1.5.0 (2026-11-30):** food bank (006 Phase 27), beta 1.5.0 run **109**, `app.kalil.beta` 1.5.0-beta.109 (code 10500109),
fixed key 3F:24:7B…, smoke OK (18.7 MB), holds `assets/food-bank.json` (82 KB); sha256 814a3afe…0f962; published via the
`downloads` branch.
**v1.6.0 (2026-11-30):** one job, one tool (007 Phase 28), beta 1.6.0 run **110**, `app.kalil.beta` 1.6.0-beta.110 (code
10600110), fixed key 3F:24:7B…, smoke OK (18.8 MB), holds `assets/food-bank.json`; sha256 45d020b2…0630e; published via the
`downloads` branch.
**v1.7.0 (2026-12-02):** no day stays empty (008 Phase 29), beta 1.7.0 run **111**, `app.kalil.beta` 1.7.0-beta.111 (code
10700111), fixed key 3F:24:7B…, smoke OK (19.0 MB), holds `assets/food-bank.json`; sha256 3dd8d1f4…eb37a; schema 4 /
backup format 3; published via the `downloads` branch.
**v1.8.0 (2026-12-03):** optional medication support (009 Phase 30), beta 1.8.0 run **112**, `app.kalil.beta` 1.8.0-beta.112
(code 10800112), fixed key 3F:24:7B…, smoke OK (19.6 MB), holds `assets/food-bank.json`; sha256 41f7f370…ae4b16d; schema 5 /
backup format 4; published via the `downloads` branch. 
**v1.8.1 (2026-12-04):** launch readiness (010), beta 1.8.1 run **113**, `app.kalil.beta` 1.8.1-beta.113 (code 10801113), fixed
key 3F:24:7B…, smoke OK (19.6 MB); sha256 75a4df43…891512fe; schema 5 / backup format 4; sent to the owner as a chat file
(owner 2026-12-04: no public release yet).
**v1.9.0 (2026-12-05):** calm home, safe changes (011), beta 1.9.0 run **114**, `app.kalil.beta` 1.9.0-beta.114 (code
10900114), fixed key 3F:24:7B…, smoke OK (20.1 MB); sha256 4c674638…fec30c703; schema 6 / backup format 4; sent to the owner
as a chat file.
**v1.9.1 (2026-12-06):** the finish pass, beta 1.9.1 run **115**, `app.kalil.beta` 1.9.1-beta.115 (code 10901115), fixed
key 3F:24:7B…, smoke OK (20.1 MB); sha256 5e9fbb23…08bb7ccac; schema 6 / backup format 4; sent as a chat file.
**v1.9.2 (2026-12-06):** the watch fills in (012), beta 1.9.2 run **116**, `app.kalil.beta` 1.9.2-beta.116 (code 10902116),
fixed key 3F:24:7B…, smoke OK (20.3 MB); sha256 0f4332dc…2e950327; schema 6 / backup format 4; a chat file only.
**v1.9.3 (2026-12-07):** the Kalil bubble (013), beta 1.9.3 run **117**, `app.kalil.beta` 1.9.3-beta.117 (code 10903117),
fixed key 3F:24:7B…, smoke OK (20.8 MB; 21,758,204 bytes, +522,008 vs 1.9.2-beta.116); sha256 a0dc6cf5…0442e082f8;
schema 6 / backup format 4; a chat file only.
**v1.9.4 (2026-12-08):** the pro redesign (014), beta 1.9.4 run **118**, `app.kalil.beta` 1.9.4-beta.118 (code 10904118),
fixed key 3F:24:7B…, smoke OK (21.1 MB; 22,081,332 bytes, +323,128 vs 1.9.3-beta.117); sha256 a6aafbef…22e0acab;
schema 6 / backup format 4; built on `014-pro-redesign` before the merge; a chat file only. **Rebuilt 2026-12-08** after
acceptance O-1/O-2 (same run 118, never installed by the owner before): 22,081,800 bytes (21.1 MB); sha256
210180a7…b9cb52c5; same fixed key, smoke OK.
**v1.9.5 (2026-12-08):** fixes from the 1.9.4 acceptance check (T693, BUG-175…205), beta 1.9.5 run **119**,
`app.kalil.beta` 1.9.5-beta.119 (code 10905119), fixed key 3F:24:7B…, smoke OK (21.1 MB; 22,099,152 bytes, +17,352 vs
1.9.4-beta.118); sha256 f27faa14…cfac243a; schema 6 / backup format 4; built on `fix-1.9.5` before the merge; a chat file
only.
**v1.9.6 (2026-12-09):** charts you can read (015), beta 1.9.6 run **120**, `app.kalil.beta` 1.9.6-beta.120 (code
10906120), fixed key 3F:24:7B…, smoke by hand (no Python: aapt2 badging + apksigner; 21.1 MB; 22,169,852 bytes, +70,700
vs 1.9.5-beta.119); sha256 55cdcc07…895ee8e2; schema 6 / backup format 4; built on `main` 927a0955; a chat file only.
**v1.9.7 (2026-12-11):** the medication area (016), beta 1.9.7 run **121**, `app.kalil.beta` 1.9.7-beta.121 (code
10907121), fixed key 3F:24:7B…, smoke OK (21.5 MB; 22,533,352 bytes, +363,500 vs 1.9.6-beta.120); sha256
ae744570…3320c52d; schema 7 / backup format 5; built on `016-medication-area` 13b6903 before the merge, after a fresh
gate (`clean`, `--rerun-tasks`); a chat file only.
**v1.9.8 (2026-12-11):** the injection site (016 T737, BUG-207…210), beta 1.9.8 run **122**, `app.kalil.beta`
1.9.8-beta.122 (code 10908122), fixed key 3F:24:7B…, smoke OK (21.5 MB; 22,551,552 bytes, +18,200 vs 1.9.7-beta.121);
sha256 ad19d9fc…f768def0; schema 7 / backup format 5; built on `016-medication-area` c58fb870 before the merge; a chat
file only.
**v1.9.8 run 123 (2026-12-11):** one dose, one entry (016 T738, BUG-211/212), `app.kalil.beta` 1.9.8-beta.123 (code
10908123), fixed key 3F:24:7B…, smoke OK (21.5 MB; 22,553,444 bytes, +1,892 vs 1.9.8-beta.122); sha256
3c3cafed…8ca2ef1b; schema 7 / backup format 5; built on `016-medication-area` b2e1ff88 before the merge; a chat file only.
**v1.9.8 run 124 (2026-12-11):** icons in the main bar (016 T739, A-40), `app.kalil.beta` 1.9.8-beta.124 (code
10908124), fixed key 3F:24:7B…, smoke OK (21.5 MB; 22,553,444 bytes); sha256 f042c61f…8b818805; schema 7 / backup
format 5; built on `016-medication-area` 39925011 before the merge; a chat file only.
**v1.10.0 run 125 (2026-12-11):** the first stable release (code of 1.9.8 + docs), `app.kalil.beta` 1.10.0-beta.125
(code 11000125), fixed key 3F:24:7B…, smoke OK (21.5 MB; 22,553,448 bytes); sha256 0f47dfe2…a47da1f3; schema 7 /
backup format 5; a chat file only. The public `v1.10.0` comes only from Actions › release (D-92).
**Next run number: 126.**

**README (since 2026-12-03, public repo):** at each release update only the version in README's Download/Status lines;
the details go to CHANGELOG.md. The download link stays `releases/latest` (D-92).
