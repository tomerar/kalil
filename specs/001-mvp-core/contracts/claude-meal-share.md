# Contract: Claude meal share (`kalil-meal` v1)

The owner photographs food **in the Claude app** (skill `kalil-meal`). Claude answers in Hebrew and
ends with one fenced block tagged `kalil`. The owner taps **Share → Kalil** (or copies; Kalil offers
"לייבא את הארוחה מ-Claude?" when it sees a block on the clipboard). Same item fields and validation
as `ai-food-analysis.md`; nothing is saved until the owner confirms (Constitution II).

```kalil
{
  "kalil": "meal",
  "v": 1,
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
| `slot` | `breakfast` · `lunch` · `dinner` · `snack` · `null` (app picks by time). |
| `time` | `HH:MM` local or `null` (= now). |
| `items[]` | ≥ 1. `name` (Hebrew), `kcal`, `proteinG`, `carbsG`, `fatG`, `confidence` required; `nameEn`, `qty`, `unit` (`piece`/`g`/`ml`/`cup`/`tbsp`/`slice`/`serving`), `grams` optional. |
| totals | Never sent; the app computes them. |

Parsing (pure `:core`, test-first): take the **last** fenced ```` ```kalil ```` block, else the last JSON
object containing `"kalil":"meal"`; tolerate surrounding text, smart quotes, trailing commas, numbers sent as
strings and the JSON on the tag's line. A broken last block is reported, never replaced by an older one.
Validation = `NutritionValidator` (ai-food-analysis.md › Validation). Several blocks in one share →
the last one wins (Claude's correction).
