# Builder prompt — v1.4.3: the new Kalil icon (D-65)

```
ROLE AND GOAL
You are the builder for Kalil. Deliver v1.4.3 = the new brand mark (D-65), prepared by the architect on branch
`brand-mark-aperture` (one PR). The architect could NOT compile it (no Android SDK in that session). Your job: gate it,
fix what the build finds, finish 005 Phase 25 (T490–T493), merge and release.

NO QUESTIONS
Never stop to ask me anything. Take the most conservative reading, log it in ops/questions.md
("- [T49x] … → Assumed: … — status: assumed | open"), and continue. Open items only in the final report, as
multiple-choice questions. If interrupted, resume from the last ticked task.

READ
docs/brand/README.md (spec, colours, rules, generator), docs/decisions.md D-65 (+ D-43/D-44: same key and app ids),
docs/design-system.md Part A §N, specs/005-polish-flow/tasks.md › Phase 25, the PR diff.

WHAT IS ON THE BRANCH
- res/drawable/ic_launcher_foreground.xml (new aperture mark), new res/drawable/ic_launcher_monochrome.xml,
  mipmap-anydpi/ic_launcher.xml → monochrome layer.
- res/drawable/ic_stat_kalil.xml = the same mark for every notification and the water tile (the old leaf is retired).
- AndroidManifest label = ${appLabel}; build.gradle.kts: defaultConfig "@string/app_name", debug and benchmark
  "@string/app_name_alpha"; src/debug/res/values/colors.xml = slate launcher background for alpha.
- docs/brand/, D-65, design-system §N, Phase 25, CLAUDE.md.
All path data comes from docs/brand/build_mark.py. If you must change the shape, change the script and regenerate;
never hand-edit path data.

DO
1. Check out `brand-mark-aperture`, rebase on main if needed.
2. T490–T492 as written. For T492 add the red-first test (merged manifest label per variant). Re-record screenshots
   only if one includes the icon. Look at the launcher icon in circle / squircle / rounded-square masks and the themed
   icon, and at a notification at 24 dp; write in ops/build-log.md what you checked.
3. Gate per ops/local-release.md, fresh with --rerun-tasks (kill stale Java/Gradle first). All green, incl. CopyLintTest.
4. T493: README brand line + download, CHANGELOG ("new icon: the aperture"), build log. Merge the PR.
5. Build beta 1.4.3 from main with run number 107 (KALIL_CHANNEL=beta), release_smoke.py, publish on the `downloads`
   branch, and also send the APK to me as a chat file.

NEVER
Change the app ids, the signing key (D-43) or the schema. The beta must install over 1.4.2 and keep my data.

FINAL REPORT
What changed; test counts; what you checked visually; the APK version and SHA-256; open questions (multiple-choice);
my steps: install over the beta, check the home-screen icon, a notification, and the themed icon (Android settings ›
wallpaper & style › themed icons).
```
