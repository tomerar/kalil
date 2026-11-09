# Skill `kalil-meal` (Claude app side of food logging)

The owner's Claude (claude.ai / Claude app, Max plan) recognizes food; Kalil records it. This skill
makes every answer end with a `kalil` block that Kalil imports (contract:
`specs/001-mvp-core/contracts/claude-meal-share.md`, decision D-52).

## Install / update (owner, once)
- Saved from the skill card in the architect chat, **or** claude.ai › Settings › Capabilities › Skills ›
  upload this folder as a zip. Make sure Skills are enabled; they work in the Claude Android app too.
- To change behaviour, edit `SKILL.md` here (versioned), then update the skill in claude.ai the same way.
- `SKILL.md` is self-contained on purpose (format, baseline table, examples) so the saved skill needs no
  other files.

## Flow
Claude app: photo or text → one Hebrew line + one `kalil` block → **Share → Kalil** (or copy; Kalil
offers to import from the clipboard) → Kalil review screen → owner confirms → saved.

## What we learned from existing skills (2026-11-09)
| Found | Idea we adopted | What we avoided |
|---|---|---|
| ClawCoach Food (OpenClaw/ClawHub) | Confirmation before anything is saved; clarify unidentifiable food instead of guessing; state portion assumptions; a per-food baseline table for consistent estimates; time-based meal slot with override; data separate from coaching voice | Keeping a food log and daily totals inside Claude — Kalil is the single record |
| Photo Calorie Tracker (ClawHub) | — | Hard-coded local paths, no error handling, no confidence or clarification rules, vague portion logic (its own review flags these) |
| Diet / Nutrition / Food Tracker skills; USDA and Open Food Facts MCP servers | Labels and packaged products first | Local databases or servers — not usable from the phone, and Kalil already has Open Food Facts barcode lookup |

What makes ours different: Hebrew answers, Israeli and Thai baseline foods, one clarifying question
with choices only when it changes the result a lot, a strict machine-readable block with a version,
complete re-issued blocks on corrections, and no record-keeping in Claude.

## Until Kalil 1.4
Kalil 1.3 ignores `ref`, `drink` and `ml`. A correction you share again is added as a **second** meal, so delete
the first one in Kalil. Drinks from Claude count as food only, so log water and coffee in Kalil.

## Versions
- 2026-11-09 a: first version (v 1 block).
- 2026-11-09 b: optional `ref` (corrections update the same meal in Kalil) and drink fields `drink` + `ml`
  (still `v` 1; older Kalil ignores them). Update the saved skill when this file changes.
- 2026-11-09 c: refs get 6 fresh random characters; example refs start with `ex-` (Kalil ignores them, so a
  copied example can never overwrite a real meal); drink type `coffee_milk` (latte, cappuccino). Still `v` 1.

## Fixtures
The examples at the end of `SKILL.md` are the parser fixtures for `ClaudeMealParser` (T350):
packaged fruit, plated meal with assumption, question-then-block, correction, and (no block) not food.
