# Contract: AI Food Analysis

> **Superseded (D-52, 1.3.0).** Kalil no longer calls any AI provider; food recognition runs in the owner's
> Claude app and arrives as a `kalil` block. The current contract, including the **Validation** table, is
> [`claude-meal-share.md`](./claude-meal-share.md). This file is kept for history only.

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

## Validation
Moved to [`claude-meal-share.md` › Validation](./claude-meal-share.md) (DD-09).

## Rate limiting & queue
- Client limiter: 4 requests/min, 60/day (configurable).
- HTTP 429/5xx → entry stays `PENDING`; WorkManager retries with exponential backoff,
  network-required constraint; owner notified when proposal is ready.
