# Local release — when GitHub Actions can't run (D-50)

Use when Actions jobs fail with "spending limit / payments" (free minutes used up) and the owner chose
not to pay. The builder session has the Android SDK; GitHub's REST API still works.

1. **Gate locally** on the PR branch, fresh (no cached test results):
   `./gradlew --console=plain clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks`
   then `:app:verifyRoborazziDebug :app:assembleDebug`, then `./gradlew -p buildSrc test --rerun-tasks` (V1-08:
   buildSrc is its own build). All green, or don't merge.
2. **Merge the PR** with the REST API (`PUT /repos/tomerar/kalil/pulls/<n>/merge`, merge_method=merge) and
   note in the PR: "CI unavailable (Actions quota); local gate green at <sha>".
3. **Build the beta from main** (same key and app id as CI, D-43/D-44):
   ```
   git checkout main && git pull
   cd android
   KALIL_CHANNEL=beta GITHUB_RUN_NUMBER=100 ./gradlew --console=plain -Dorg.gradle.jvmargs="-Xmx5g" :app:assembleRelease
   python3 scripts/release_smoke.py
   ```
   Local beta builds use run number **100, 101, …** (versionCode = base·1000 + n); never reuse one.
4. **Publish** with the REST API:
   - `POST /repos/tomerar/kalil/releases` — tag `beta-<version>.<n>`, target = main SHA,
     name `Kalil beta <version> (#<n>, local build)`, `make_latest: "true"`, notes from CHANGELOG.
   - Upload assets to `https://uploads.github.com/repos/tomerar/kalil/releases/<id>/assets?name=…`:
     `kalil-beta.apk` (fixed name — the README link), `kalil-beta-<version>.<n>.apk`, and the mapping file.
   - Verify: `GET /releases/latest` shows the tag and `kalil-beta.apk`.
   Script: `python3 scripts/publish_release.py --version <v> --run <n> --sha <main sha> --notes-file <notes>` (T454).
   It uses the session's authenticated proxy (or a caller-set `GITHUB_TOKEN`) — no credential is ever written to the
   repo or to ops (B21). `--dry-run` checks the API and the upload host without publishing.
   **Dry run 2026-11-09 (T454):** API OK (Latest = `beta-1.1.0.8`), but the session proxy refuses binary uploads
   ("Request bodies must declare Content-Type: application/json", 415) → exit 2. We do **not** create an asset-less
   Latest release: that would turn the README download link into a 404. Latest stays `beta-1.1.0.8` until uploads work,
   and the README states the newest beta's version and date and that it arrives as a chat file.
5. **If uploads are blocked** by the session proxy: send `kalil-beta.apk` to the owner as a chat file
   (he downloads it on the phone and installs over the existing app), and say so in the build log.
   **Also, every release (since 1.4.0): update the `downloads` branch** — an orphan branch holding only
   `kalil-beta.apk` and `README.txt` (version, date, source commit, SHA-256). It is the README's main download link
   (`https://github.com/tomerar/kalil/raw/downloads/kalil-beta.apk`, works in the phone browser while signed in):
   ```
   git fetch origin downloads && git worktree add /tmp/kalil-dl origin/downloads && cd /tmp/kalil-dl
   git checkout -B downloads origin/downloads
   cp <built app-release.apk> kalil-beta.apk     # the same file that passed release_smoke.py
   # edit README.txt: version, date, main sha, sha256sum kalil-beta.apk
   git commit -am "Kalil beta <version>.<n> (<date>)" && git push origin downloads   # normal push, never force
   ```
   One new commit per release replaces the file. Then update the version and date next to the link in
   README › Download (in the release PR, or a small follow-up PR).
6. Alpha (`dev-build`) is skipped while Actions is down. Log everything in `ops/build-log.md`.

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
backup format 4; published via the `downloads` branch. **Next run number: 113.**

**README (since 2026-12-03, public repo):** at each release update only the version badge (`beta-X.Y.Z`) and the
Download line ("— X.Y.Z (beta)") in `README.md`; the details go to CHANGELOG.md.
