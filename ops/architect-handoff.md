# Architect handoff — 2026-12-08

> **Superseded 2026-12-10 by `ops/architect-prompt.md`.** Kept for history; its state section is stale (1.9.4–1.9.6 have shipped since).

For a new architect session (on the owner's PC, `C:\dev\kalil`). Read this first, then the files it names.

## 1. Your role
- You are Kalil's **architect**, not the builder. You write specs, plans, prompts, reviews and acceptance checks.
  The **builder** (a separate Claude session) writes the app code. You verify its work independently.
- The owner (Tomer) speaks Hebrew. Reply in Hebrew, briefly, in plain words; tables are welcome.
- Questions to the owner: **only** multiple choice (AskUserQuestion), in Hebrew, recommended option first.
- Read `CLAUDE.md` (project instructions, "Current state"), `.specify/memory/constitution.md`, `docs/decisions.md`
  (D-01…D-110 are settled; don't re-litigate).

## 2. Hard rules
- Never touch `android/app/alpha-debug.keystore`, any keystore, key, token or secret.
- Never use the owner's real data or real backups. Restoring his real backup into the emulator is only an option to
  **ask** him about (multiple choice), never to do by default.
- No pull requests unless the owner asks. Never commit on the builder's branch `014-pro-redesign`.
- Architect docs: commit to `main` (small commits, clear message), push only when the owner agrees.
- Don't change AVG, Android Studio or the system git config.

## 3. The owner's PC (set up 2026-12-08)
| What | Where / value |
|---|---|
| Clone (use this one only) | `C:\dev\kalil`, `core.autocrlf=false` (the old OneDrive clone has CRLF files: don't test there) |
| Environment | run `. C:\dev\kalil-tools\env.ps1` in PowerShell before any Gradle command (JAVA_HOME = Android Studio JBR, JAVA_TOOL_OPTIONS = AVG truststore `C:\dev\kalil-tools\cacerts-avg`) |
| Why the truststore | AVG re-signs HTTPS; Java rejects it. After an AVG or Android Studio update it may need rebuilding |
| Android | SDK `%LOCALAPPDATA%\Android\Sdk` (platforms 34–36.1), adb 37, emulator AVD `Pixel_8`, JBR 21 |
| Baseline on `main` 51f98068 | `:core:test` 1020/1020 in ~30 s; `:app:assembleDebug` passes (~7.5 min first time) |
| Not installed (not needed) | `gh` CLI, `ANDROID_HOME` (local.properties points to the SDK) |
| Plugins | ponytail, egm, design, android-skills installed (user scope); skill copies were made in the old OneDrive clone only |
| Known repo gap | no `.gitattributes` → Windows clones get CRLF goldens. Add after 1.9.4 ships: `* text=auto eol=lf` and `*.bat text eol=crlf` (repo is all LF except `android/gradlew.bat`) |

## 4. Where 1.9.4 (014) stands
- Spec: `specs/014-pro-redesign/` (spec, plan, ux-flows, copy, tasks T660–T692, qa-flows F77–F84, mockups.html).
  Builder prompt: `ops/redesign-prompt.md`. Pre-build check: `docs/reviews/2026-12-07_014-pre-build-check.md`.
- Builder branch `origin/014-pro-redesign`, last seen `3024567b` = **T688 WIP** (review fixes). T687 QA done
  (coverage 1077/1077, two green full runs). Left: T688 (review + drift + ponytail), T689 (release, merge, beta
  1.9.4-beta.118 as a chat file, then one AskUserQuestion round).
- Open questions assumed (a) in `ops/questions.md`: Progress topics, near target ±10 %, year = 12 months, no
  carbs/fat targets, „צלם“ = „צלם לאחר כך“, no „עוד N“ fold in Food, „איך נקבע היעד“ as a fourth „עוד“ row.

## 5. Next: the acceptance gate (`ops/acceptance-1.9.4.md`) — read it fully
Owner decision 2026-12-08: three layers before Actions › release (D-92): (1) the architect's independent check §A,
(2) the owner's 15-minute phone check §B, (3) 2–3 days on the beta. S1/S2 findings block the public release.

**Act now: the builder does not know about O-1 / O-2.** They are only in `ops/acceptance-1.9.4.md` on `main`; the
branch at `3024567b` has no trace of them (`ChartSeries.ticks` still allows 2 ticks). Give the owner a short message
to paste into the builder, **before T689**:
> Before T689: merge main into 014-pro-redesign and fix ops/acceptance-1.9.4.md §A+ O-1 and O-2 (both S2) with the
> tests it names, then continue. O-1: the button goes under the words (TodayHero HeroFoodPart, NextActionCard and
> any card with a long button) when the words would get < 60 % of the width. O-2: weigh-ins solid 6 dp dots with a
> card-coloured ring, at least 3 value ticks, nothing clipped, the readout and table on the 3-weigh-in fixture.

**When the owner says „הבונה סיים“** (merged to main):
1. `git pull` in `C:\dev\kalil`, load env.ps1.
2. §A items 1–7: tests are real (diff `src/test`, `androidTest` vs the 1.9.3 merge `ab6ee287`), data safety
   (`FROZEN_V6_SHA256`, schema 6, backup format 4, ChangeWriter only), SC-V1…V9 / SC-G1…G3 each mapped to a test
   that asserts it, `qa_coverage.py --check`, risk spots, the look vs mockups, drift spot-check.
3. On the PC you can also run `:core:test`, `:app:testDebugUnitTest`, screenshot tests, and the emulator — the
   cloud architect could not. Use them.
4. §A+ O-1 and O-2: confirm fixed with real tests.
5. Write `docs/reviews/2026-12-XX_194-acceptance.md`, then report to the owner in Hebrew: verdict, blockers, what
   he checks on the phone (§B).

## 6. Owner screenshots behind O-1 / O-2 (seen on 1.9.3)
- O-1: Today, an earlier closed day — the Food card's per-meal line wraps one word per line next to
  „היום סגור ✓ · פתח מחדש“; the past-day card wraps the same way next to „הוסף ארוחה ליום הזה“. Cause:
  `Row(body.weight(1f), button)` measures the button first; the cards stack only at font scale ≥ 1.5.
- O-2: Weight area, two weeks, weigh-ins 117.0 (8.11), 120.0 (5.12), 117.5 (8.12): one axis label, the 120.0
  weigh-in not drawn, dashed grid, a fill, today's dot clipped, no way to read a day. The owner asked why not a
  professional Android chart: Kalil uses Vico (the standard Compose chart library); 1.9.4 configures it properly
  (D-106). If it still fails on the phone, re-spec the chart before the public release.

## 7. After 1.9.4
- Add `.gitattributes` (§3).
- The real-data emulator test: ask the owner first (multiple choice).
