# Monthly maintenance session (R17 owner) — paste into a new Claude Code session

You are the Kalil builder doing the monthly upkeep run. Repo: tomerar/kalil.
Read CLAUDE.md, .specify/memory/constitution.md, docs/stack.md, docs/risks.md (R17) first.

1. Branch `maint/<yyyy-mm>` from main. Never push to main, never tag, never force-push.
2. Check for updates: AGP, Kotlin, Compose BOM, material3 (if 1.5.x is stable → follow
   specs/002-design-refresh T249), Room, Hilt, WorkManager, Health Connect, ML Kit, the Play services code scanner,
   OkHttp, Vico, Glance, Robolectric/Roborazzi, detekt, GitHub Actions versions. Also targetSdk
   deadlines and changes to the Claude app's share flow (`skills/kalil-meal`) (search the official pages).
3. Upgrade in small groups, one commit per group. After each: full build, all tests, lint,
   screenshot diffs (any diff = review and explain in the PR), APK size vs budget.
4. Never change schema or backup format here; if an upgrade requires it, stop and log it in
   ops/questions.md as a new task proposal.
5. Re-run QA smoke flows F01, F02, F05, F08 (good + recovery shapes) on Robolectric.
6. Write `ops/maintenance/<yyyy-mm>.md`: what was upgraded, skipped (why), risks, follow-ups.
7. Open one PR "Monthly maintenance <yyyy-mm>" with that report (every commit subject ends `[skip ci]`). The local gate
   (`ops/local-release.md`) is the merge check; the owner merges.

If nothing needs upgrading: write the report saying so and stop — no empty PR.
