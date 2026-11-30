# 007 — Merge overlapping logging tools

**Status**: Draft v2, for discussion with the owner. Next: his choices, then the EGM Goldfish review, then tasks.
**Created**: 2026-11-30 · **Release**: v1.6.0 (UI and library-write rules; no schema change)

## Owner direction (2026-11-30, replaces draft v1 "one door")
"Many buttons are fine if each has a purpose and they don't overlap. I feel there is overlap. Merge things, but not
aggressively. For example: why doesn't manual entry have built-in search?"

The v1 proposal (the FAB goes straight to Add food, the sheet goes away) was **rejected as too aggressive**.

## Principle
**P11 One job, one tool.**
- Before adding or removing a button, map the job it does.
- Two tools doing the same job are merged into the better one.
- A tool with its own job stays, even if that means many buttons.
- The same job never runs on different rules in different places.

## Evidence
- `gaps.md` §Round 2 has a code audit: 15 tools, overlaps O-1…O-12 with file:line, and naming inconsistencies.
- `research.md` §5 covers how apps merge manual entry, search, quick add, the library and the AI round trip.
- The owner-facing map is the artifact "קליל — מאחדים חפיפות".

## Proposed merges (each is an owner decision; one Q per merge)

| ID | Merge | Today | Proposed | Evidence |
|---|---|---|---|---|
| M1 | Manual entry + search | The name field is plain text (ManualEntryScreen.kt:156) | The name field suggests foods from his library and the bank as he types; picking one fills the values. In search, the last row is "לא מצאת? הוסף „X“ ידנית", with the name prefilled | FatSecret, Noom; a Yazio complaint |
| M2 | Quick calories + manual entry | An always-on field in Add food, and also a kcal-only manual entry | One tool: manual entry, where kcal alone is valid and the default name is „קלוריות מהירות“. The field leaves Add food | Noom, Yazio, MacroFactor |
| M3 | Four ways to save | `writes.favorite` vs `saveMeal` vs ★ vs "new meal" | One path, „שמור לאוכל שלי“ (`saveMeal` rules); the star only pins. **Fixes O-3:** a manual "save as favorite" overwrote any row with the same name, including bank-linked rows | MacroFactor "Create & Add" |
| M4 | Snap + Paste from Claude | Two buttons in the sheet and in Add food | One Claude button. When a Claude answer is waiting (`ClipDescription` text with no read, or he is returning from Claude), it reads „קבל תשובה מ-Claude“. Share → Kalil stays the main return path | Android copy-paste guide; NN/g on duplicate links |
| M5 | Suggestion lists | Usual now, favorites and recents as 3 lists; the craving sheet uses favorites; the notification uses the most-logged favorite | Two lists: „עכשיו בדרך כלל“ (with „כמו אתמול“), then one „שלך“ list (★ first, then recent), with no duplicates. The craving sheet and the notification use the same usual-now rule | MacroFactor, Cronometer, MFP |
| M6 | Meal chooser | 7 screens, built 3 ways; asked twice in Add food → amount | Chosen once per flow, on its first screen; later steps show it as text. One shared component | — |
| M7 | Barcode not found | "Create from label" or scan again | Create from label, manual entry (barcode attached) or Claude. A found barcode uses the shared amount step | Noom "Yes, let's add it!" |
| M8 | Names | e.g. „האוכל שלי“/„המאכלים שלך“; „הזנה ידנית“/„ידני“/„הוספה ידנית“; three craving wordings | One name each (table in the artifact) | — |

## Unchanged
- The "+" sheet keeps its rows. It loses one row because of M4.
- FAB long-press goes to Claude, and the Today hero card stays.
- Today chips and „כמו אתמול“ stay.
- Barcode, the craving helper, water, weight and workout stay.
- Search, the bank and „אל תציע“ (006) stay.
- No schema or backup change.

## Open questions for the owner (multiple choice, after he reads the artifact)
For each of M1–M7: take it / change it / skip it. M3's bug fix ships regardless, because it is data safety (Q-M3b).

## Clarifications
- 2026-11-30: v1 ("one door") rejected; merge overlaps instead (owner, above).
