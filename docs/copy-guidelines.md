# Kalil Copy Guidelines (EN + HE)

Binding for every user-facing string. Source: design-system §9, Constitution IV.
All strings live in `values/strings.xml` (English, default) **and**
`values-iw/strings.xml` (Hebrew). A unit test enforces key + placeholder parity.

## Voice (both languages)
- Second person, warm, short. Tell the next action, not the verdict.
- Numbers > adjectives: "820 kcal left" beats "You're doing great".
- **No shame, no guilt, no "bad food"**. Over target is information, not failure:
  - EN: "Today went 150 over. Tomorrow we keep going 💪"
  - HE: "היום יצא מעל היעד ב-150. מחר ממשיכים 💪"
- A missed day is data: "No meals logged yesterday — want to add them?" (never "You failed").
- Never use red/danger wording for eating more ("exceeded", "violated", "warning").
- Real errors (sync failed, invalid input) are calm and say how to fix it.

## English
- Sentence case for everything (titles, buttons): "Log favorite", not "Log Favorite".
- Contractions are fine ("you're", "let's"). US spelling. Metric units.
- Buttons are verbs: "Snap", "Confirm", "Add water".

## Hebrew
- Masculine second person (the owner): "צלם", "שתה", "סמן".
- Units: קק״ל, מ״ל, ק״ג, גרם (use gershayim ״ and geresh ׳, not quotes).
- Numbers, times and units stay LTR inside RTL text — wrap with `BidiFormatter`
  (`unicodeWrap`) when a number is inserted into a sentence via a placeholder.

## Mechanics
- Placeholders: positional (`%1$d`, `%2$s`) so word order can differ between languages.
- Plurals: `<plurals>` with `one` / `other` (Hebrew also `two`), never concatenation.
- Units are string resources (`unit_kcal`, `unit_ml`), never literals in code.
- Language names are shown in their own script ("English", "עברית") and are
  `translatable="false"`.

## Notifications
- Title ≤ 40 chars, body ≤ 90 chars, one verb-led action.
- Emoji: at most one, at the start of a notification title only; none in data screens.
