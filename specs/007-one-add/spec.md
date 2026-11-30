# 007 — Merge overlapping logging tools

**Status**: Draft v3 (deep pass, owner-facing summary = artifact "קליל — מאחדים חפיפות" v4). Next: owner Q-1…Q-4, then full spec (FRs, tap budgets), the EGM Goldfish review, tasks, QA flows.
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

## Draft v3 refinements (2026-11-30, after the owner asked for a deeper pass that loses no function and adds options)
- **M1:** the name field is an autocomplete. It starts at 2 characters and shows ≤ 5 suggestions, his foods first, then
  the bank. Picking one fills the values from the usual portion and switches the amount to portion chips, with a
  "מתוך: שלך/בסיסי" line. Edits change this entry only (A-14 learn rules). Typing without picking works as today.
  **New:** a multi-item meal built from library foods.
- **M2:** a number-only query gives the row „רשום N קק״ל" (2 taps instead of 4). Manual entry accepts kcal alone, and
  the name is optional (default „קלוריות מהירות"). The search placeholder becomes „חפש מזון או הקלד קלוריות".
  **New:** a quick entry can have an optional name and a „שמור לאוכל שלי" follow-up.
- **M3:** two verbs. „שמור לאוכל שלי" (create, one writer) and ★ (pin only). Manual's switch becomes the checkbox
  „גם לשמור לאוכל שלי". On a name clash Kalil asks „עדכן / שמור כחדש". This is the one confirm, because it guards
  stored values. The O-3 bug fix is proposed as hotfix **1.5.1**.
- **M4:** a split button „📷 צלם ב-Claude | הדבק". „הדבק" is highlighted when he returned from Claude ≤ 30 min ago and
  `ClipDescription` has text (the clip is not read). It is not a self-switching button: Android can't know what was
  copied without reading it.
- **M5:** one usual-now rule everywhere (Add food, Today chips, the craving sheet filtered by kcal left, the
  notification). The lists before typing are „עכשיו בדרך כלל" + one „שלך" (★ first, then recent, no duplicates).
  **New:** filter chips while typing: הכל · שלי · ארוחות ומתכונים · בסיסי. My foods stays the place to manage.
- **M6:** one MealPicker component, shown on the flow's first screen only, as one row of 4 meals with the clock's meal
  preselected (no „לפי השעה"). Later steps show „לארוחת צהריים ▾", which reopens it. The Edit sheet keeps „אחר".
- **M7:** a found barcode uses the shared amount step with the source „ברקוד". Not found or offline offers „צור
  מהתווית" / „הזנה ידנית" / „צלם את התווית ב-Claude", with the barcode attached when the food is saved.
- **M8 (new):** one ItemEditor (the O-9 merge) for manual entry, the Edit sheet, Claude review and recipe parts, all
  with the M1 autocomplete. **New:** swap a recognised item for his saved food. The problem screen's „הזנה ידנית" opens
  the right meal (O-10).
- **Names:** one each (artifact table).
- **Rejected:**
  - the one-door FAB;
  - removing manual entry;
  - a self-switching Claude button;
  - folding My foods into Add;
  - the ▾ header label as the main chooser.

## Owner questions for this round
- Q-1: the Claude split button (recommended), or keep two rows?
- Q-2: the meal picker as one row of 4 (recommended), or a ▾ label?
- Q-3: on a name clash ask „עדכן / שמור כחדש" (recommended), or always save as new?
- Q-4: the O-3 bug as hotfix 1.5.1 now (recommended), or with 1.6.0?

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
- 2026-11-30, draft v3 approved as the direction (owner: "נהדר זה הכיוון"). His multiple-choice answers:
  - **Q-1:** the Claude split button „📷 צלם ב-Claude | הדבק" (M4).
  - **Q-2:** the meal picker is one row of 4 on the flow's first screen, and „לארוחת X ▾" after that (M6).
  - **Q-3:** on a name clash ask „עדכן אותו / שמור כחדש" (M3).
  - **Q-4:** the O-3 favorite-overwrite bug is fixed **with 1.6.0**, not as a 1.5.1 hotfix.
