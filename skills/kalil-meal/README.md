# Skill `kalil-meal` (Claude app side of food logging)

The owner's Claude (claude.ai / Claude app, Max plan) recognizes food; Kalil records it. This skill
makes every answer end with a `kalil` block that Kalil imports (contract:
`specs/001-mvp-core/contracts/claude-meal-share.md`, decisions D-52, D-60).

## Main route since Kalil 1.4.1 (D-60): the bundled instructions
`SKILL.md` is the single source. At build time Kalil generates `kalil-instructions.txt` from the parts between
`<!-- compact:start -->` / `<!-- compact:end -->` (format, fields, rules, one example; ≤ 6,000 characters; first line
`KALIL-INSTRUCTIONS v<sha8>`, which Kalil never imports). "Snap in Claude" copies it and opens Claude: he pastes it at
the start of a new chat with the photo — or once into a Claude Project's instructions (Kalil › One-time setup,
easier on a computer). The skill below is optional, for those who already use Claude skills on a computer.
Generator, golden file and tests: `android/buildSrc` (a SKILL.md edit = a golden update in the same PR).

## Install / update (optional, on a computer)
- Saved from the skill card in the architect chat, **or** claude.ai › Settings › Capabilities › Skills ›
  upload this folder as a zip. Make sure Skills are enabled.
- To change behaviour, edit `SKILL.md` here (versioned), then update the skill in claude.ai the same way.
- `SKILL.md` is self-contained on purpose (format, baseline table, examples) so the saved skill needs no
  other files.

## Flow
Kalil › Snap (copies the instructions) → Claude app: paste + photo or text → one Hebrew line + one `kalil` block → **Share → Kalil** (or copy; Kalil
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

## Older Kalil (≤ 1.3)
Kalil 1.3 ignores `ref`, `drink` and `ml` (1.4 reads them). Kalil ≤ 1.4.0 has no bundled instructions: it relies on
the skill, and would offer the instructions' own example as a meal if they are on the clipboard — update Kalil.

## Versions
- 2026-11-09 a: first version (v 1 block).
- 2026-11-09 b: optional `ref` (corrections update the same meal in Kalil) and drink fields `drink` + `ml`
  (still `v` 1; older Kalil ignores them). Update the saved skill when this file changes.
- 2026-11-09 c: refs get 6 fresh random characters; example refs start with `ex-` (Kalil ignores them, so a
  copied example can never overwrite a real meal); drink type `coffee_milk` (latte, cappuccino). Still `v` 1.
- 2026-11-11 d (Kalil 1.4.1, D-60): compact markers for the bundled instructions; one line for a pasted start of a
  chat; the baseline table moved under step 3 (outside the compact parts). Still `v` 1.

## Fixtures
The examples at the end of `SKILL.md` are the parser fixtures for `ClaudeMealParser` (T350):
packaged fruit, plated meal with assumption, question-then-block, correction, and (no block) not food.
