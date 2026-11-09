# Contract: Claude meal share (`kalil-meal` v1)

The owner photographs food **in the Claude app** (skill `kalil-meal`). Claude answers in Hebrew and
ends with one fenced block tagged `kalil`. The owner taps **Share → Kalil** (or copies; Kalil offers
"לייבא את הארוחה מ-Claude?" when it sees a block on the clipboard). Same item fields and validation
as `ai-food-analysis.md`; nothing is saved until the owner confirms (Constitution II).

```kalil
{
  "kalil": "meal",
  "v": 1,
  "ref": "apples-7k2q",
  "slot": "lunch",
  "time": "13:10",
  "items": [
    { "name": "תפוח Pink Lady", "nameEn": "Pink Lady apple", "qty": 4, "unit": "piece",
      "grams": 720, "kcal": 374, "proteinG": 1.8, "carbsG": 99, "fatG": 1.2, "confidence": 0.8 }
  ],
  "hiddenFatLikely": false,
  "notes": "4 תפוחים בינוניים באריזה"
}
```

| Field | Rule |
|---|---|
| `kalil`, `v` | Must be `"meal"`, `1`. Unknown higher `v` → "update Kalil" message. |
| `ref` | Optional (added 2026-11-09, still `v` 1). Claude's id for one meal in one chat; a correction keeps the same `ref`. |
| `slot` | `breakfast` · `lunch` · `dinner` · `snack` · `null` (app picks by time). |
| `time` | `HH:MM` local or `null` (= now). |
| `items[]` | ≥ 1. `name` (Hebrew), `kcal`, `proteinG`, `carbsG`, `fatG`, `confidence` required; `nameEn`, `qty`, `unit` (`piece`/`g`/`ml`/`cup`/`tbsp`/`slice`/`serving`), `grams` optional. |
| `items[].drink`, `items[].ml` | Optional (added 2026-11-09, still `v` 1). Drink type (`water` `sparkling` `tea` `coffee` `coffee_milk` `milk` `juice` `soda` `diet_soda` `beer` `other`) and volume; Kalil also logs the fluid (004 US-L7). |
| totals | Never sent; the app computes them. |

Parsing (pure `:core`, test-first): take the **last** fenced ```` ```kalil ```` block, else the last JSON
object containing `"kalil":"meal"`; tolerate surrounding text, smart quotes, trailing commas, numbers sent as
strings and the JSON on the tag's line. A broken last block is reported, never replaced by an older one.
Validation = `NutritionValidator` (ai-food-analysis.md › Validation). Several blocks in one share →
the last one wins (Claude's correction).

## Kalil behaviour (004, v1.4.0)
- Imported meals are stored with `source = CLAUDE` and `claudeRef = ref`; they are ordinary entries: the
  edit sheet, move/copy/duplicate, delete, "כמו אתמול" and "שמור כמאכל שלי" all work on them.
- Import of a block whose `ref` matches a meal imported in the last 24 h → the review screen says
  "עדכון לארוחה מ-13:10" and the default action **replaces** that meal's items (one Undo); "הוסף כחדשה" is
  the secondary choice. Without `ref`: identical fingerprint within 24 h → "כבר ייבאת את הארוחה הזו" with
  [פתח אותה] [ייבא שוב].
- `qty`/`unit` are saved (004 migration) and shown ("4 יח׳ · 720 ג׳"); editing the quantity rescales.
- Items with `drink` + `ml` also create a drink in the drinks diary linked to the meal (editing/deleting the
  meal updates the drink).
- Unknown fields are ignored (forward compatible within `v` 1).
