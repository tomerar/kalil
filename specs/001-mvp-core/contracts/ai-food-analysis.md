# Contract: AI Food Analysis

Provider-agnostic. `GeminiProvider` (default) and any future provider MUST satisfy it.

## Request (built by app code)

- Input: one JPEG (≤ 1024 px long side) **or** free text, plus:
  - `locale`: "he-IL"
  - `mealSlot`, local time
  - `libraryHints`: up to 30 of the owner's foods `{name, servingGrams, kcal, P, C, F}`
- System instructions (summary): identify each food item; estimate grams; use library
  hints when a match is likely; Israeli/Middle-Eastern dishes are common; return **only**
  JSON matching the schema; when unsure, lower `confidence` rather than guess silently;
  flag likely hidden fats in `hiddenFatLikely`.
- Use the provider's structured-output / JSON-schema mode when available.

## Response schema

```json
{
  "items": [
    {
      "name": "שקשוקה",
      "nameEn": "shakshuka",
      "grams": 300,
      "kcal": 330,
      "proteinG": 18,
      "carbsG": 14,
      "fatG": 22,
      "confidence": 0.7,
      "matchedLibraryId": null
    }
  ],
  "hiddenFatLikely": true,
  "notFood": false,
  "notes": "Possibly fried in oil"
}
```

## Validation (deterministic, in app)

| Rule | On failure |
|---|---|
| Valid JSON & all required fields | Reject → "Couldn't analyze, enter manually / retry" |
| `notFood == true` or `items` empty | Show "No food detected" |
| 0 ≤ kcal ≤ 2,500 per item; grams ≤ 2,000 | Drop item, show warning |
| \|kcal − (4P + 4C + 9F)\| ≤ 25% of kcal | Keep, mark low confidence |
| confidence < 0.5 | Highlight item for review |

Nothing is persisted as CONFIRMED until the owner taps Confirm (Constitution II).

## Rate limiting & queue
- Client limiter: 4 requests/min, 60/day (configurable).
- HTTP 429/5xx → entry stays `PENDING`; WorkManager retries with exponential backoff,
  network-required constraint; owner notified when proposal is ready.
