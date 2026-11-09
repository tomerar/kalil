# Builder prompt — v1.3.0: recognition in Claude, logging in Kalil

```
Pull main. New direction (D-52): food recognition happens in the owner's Claude app with the skill
skills/kalil-meal/SKILL.md; Kalil only imports and confirms. Read: skills/kalil-meal/ (SKILL.md +
README.md), specs/001-mvp-core/contracts/claude-meal-share.md, specs/003-easy-mode/spec.md (P1–P7),
docs/decisions.md D-52.

Do specs/003-easy-mode/tasks.md Phase 20, T350–T357, in order. Skip Phase 19b/19c.
- T350 test-first in :core; the SKILL.md examples are your fixtures.
- Kalil must be dead simple: Share → Kalil → review → Confirm. Clipboard fallback. "צלם ב-Claude" first in
  the logging sheet. Every failure says what happened and offers הזנה ידנית.
- Remove Gemini and in-app photo analysis completely (code, settings, onboarding step, key storage),
  keeping all existing data and backup compatibility.
- Real-touch UI tests, Hebrew, seven QA shapes incl. first-time; independent re-audit 0 S1/S2.
Actions is still unavailable: fresh local gate (--rerun-tasks), merge with the GitHub tool, build beta
locally per ops/local-release.md (next run number), send me kalil-beta.apk here. Don't stop to ask;
log assumptions in ops/questions.md.
```
