# Contract: Claude meal share (`kalil-meal` v1)

The owner photographs food **in the Claude app**. Since 1.4.1 (D-60) Claude knows the format from Kalil's
bundled instructions (generated from `skills/kalil-meal/SKILL.md`; Snap copies them, he pastes them at the start of a
new chat or once into a Claude Project); the `kalil-meal` skill is an optional alternative on a computer. Text with
the instructions' **header line** — a line of its own matching `^KALIL-INSTRUCTIONS v[0-9a-f]{8}$` — is never a
meal: the parser returns NoBlock. (Amended 2026-11-11, V1-02 / V2-03: before, any text containing the word
`KALIL-INSTRUCTIONS` was NoBlock; an answer that mentions the word in prose now parses.) Claude
answers in Hebrew and ends with one fenced block tagged `kalil`. The owner taps **Share → Kalil** (or copies; Kalil offers
"העתקת ארוחה מ-Claude — להוסיף אותה?" when it sees a block on the clipboard). Validation is below
(it replaces the superseded `ai-food-analysis.md`); nothing is saved until the owner confirms (Constitution II).

```kalil
{
  "kalil": "meal",
  "v": 1,
  "ref": "apples-k7q2xz",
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
| `ref` | Optional (added 2026-11-09, still `v` 1). Claude's id for one meal in one chat: a food word + `-` + 6 fresh random letters/digits (skill version c); a correction keeps the same `ref`. Refs starting with `ex-` are the skill's examples and are treated as absent (D-59). |
| `slot` | `breakfast` · `lunch` · `dinner` · `snack` · `null` (app picks). For `null` the app uses, in order: the meal he chose in Kalil before going to Claude (Add food chip, meal card, reminder; remembered for 3 h) → the meal window at the meal's time → `SNACK` (`ClaudeMealViewModel`, `claude/ClaudeMeals.kt`). |
| `time` | `HH:MM` local or `null` (= now). A time up to 15 min ahead of now is clock skew and counts as now; further ahead it means **yesterday** (ate 23:40, shared 00:30). The review then says "yesterday" in words and offers "it was now" (`core/claude/ClaudeMealTime.kt`). |
| `items[]` | ≥ 1. `name` (Hebrew), `kcal`, `proteinG`, `carbsG`, `fatG`, `confidence` required; `nameEn`, `qty`, `unit` (`piece`/`g`/`ml`/`cup`/`tbsp`/`slice`/`serving`), `grams` optional. |
| `items[].drink`, `items[].ml` | Optional (added 2026-11-09, still `v` 1). Drink code `water` `sparkling` `tea` `coffee` `coffee_milk` `milk` `juice` `soda` `diet_soda` `beer` `other` (unknown → `other`) and volume in ml; Kalil also logs the fluid (004 US-L7). |
| `hiddenFatLikely` | Optional bool: Claude already included fat it assumed (e.g. "הנחתי כף שמן"). |
| totals | Never sent; the app computes them. |

Parsing (pure `:core`, test-first): take the **last** fenced ```` ```kalil ```` block, else the last JSON
object containing `"kalil":"meal"`; tolerate surrounding text, smart quotes, trailing commas, numbers sent as
strings and the JSON on the tag's line. A broken last block is reported, never replaced by an older one.
Several blocks in one share → the last one wins (Claude's correction). Unknown fields are ignored (forward
compatible within `v` 1).

## Validation (deterministic, `NutritionValidator` in `:core`; moved from `ai-food-analysis.md`, DD-09)

| Rule | On failure |
|---|---|
| Valid JSON & all required fields | Reject → plain message with the next step (try again in Claude, or enter manually) |
| `items` empty | "No food in the block" |
| Name not blank; numbers finite; P, C, F ≥ 0 | Drop item, show warning |
| 0 ≤ kcal ≤ 2,500 per item; grams ≤ 2,000 | Drop item, show warning |
| `confidence` in 0..1 | Drop item, show warning |
| \|kcal − (4P + 4C + 9F)\| ≤ 25% of kcal (checked only when P + C + F > 0, so black coffee passes) | Keep, mark low confidence |
| confidence < 0.5, or missing (1.4: treated as LOW) | Highlight item for review |
| `unit` not in the list | 1.4: shown as `serving` |

Nothing is persisted until the owner taps Confirm (Constitution II).

## Kalil behaviour (1.3 vs 1.4)

| Topic | 1.3.x | 1.4.0 (004, G9–G13) |
|---|---|---|
| Stored as | `source = TEXT`, no ref; `qty`/`unit`/`drink`/`ml` dropped | `source = CLAUDE`, `claudeRef`, `claudeFingerprint`, `importedAt`, items keep `qty`/`unit`/`ml`. 1.3 meals stay `TEXT` with no ref; no backfill (B13). |
| Duplicate check | Fingerprint of the whole object in a DataStore set | Fingerprint on the entry row (below) |
| Corrected re-share (same `ref`) | Logged as a second meal (DR-21; the skill README says to delete the first) | Update-by-ref (below) |
| Drinks | Dropped; "כוס מים" becomes a 0-kcal food entry (DR-22) | A drinks-diary row (below) |

### Fingerprint (G9)
- SHA-256 of the block **without its `ref`** (first 16 hex chars; T420b): the same meal under a new ref is a possible
  duplicate, and a 1.3 block (no ref) keeps the fingerprint it had, so the legacy set still matches.
- Stored on the entry row (non-unique index). Duplicate ⇔ `claudeFingerprint = ? AND deletedAt IS NULL AND
  createdAt > now − 24 h`, checked inside the same transaction as log + learn.
- A duplicate shows "כבר ייבאת את הארוחה הזו" with [פתח אותה] [ייבא שוב]; "ייבא שוב" still writes the fingerprint.
- Copy, duplicate and "כמו אתמול" write `claudeFingerprint = NULL` and `claudeRef = NULL`.
- The legacy `CLAUDE_IMPORTED` DataStore set is still read for 24 h after the upgrade, then deleted.
- The clipboard banner counts a block as imported if a live entry has its fingerprint (last 24 h) or it is in
  the legacy set.

### Update by ref (G10, D-59, B19)
- An `ex-` ref is treated as absent. A match is a **live** entry with the same `claudeRef` and `createdAt >
  now − 24 h`. A deleted match → import as new and say so.
- Item names are normalised before comparing: trim, lowercase, collapse whitespace, strip niqqud and
  punctuation.
- Default action:
  - **Replace** only when the ref matches, the item-name sets overlap (Jaccard ≥ 0.5) **and** the entry was not
    edited after import (`updatedAt ≤ importedAt`).
  - Edited after import → "שינית את הארוחה — להחליף את השינויים שלך?", default **Keep mine**.
  - Otherwise the default is **add as new**, with "לעדכן את הארוחה מ-13:10?" as the second button.
- The review screen always shows a one-line diff, kcal before → after; if the meal was moved to another day,
  the diff names that day.
- Replace keeps the entry id; a null `slot`/`time` keeps the existing value, explicit values win. It replaces
  the items, reverses the previous library-learn deltas, learns the new items and posts **one** `Replaced`
  Undo.

### Drinks (G12, G13)
- An item with `drink` + `ml` creates a `water_entry` (drinks-diary row) with `foodItemId` set. Claude's kcal
  win (no catalog kcal is added). The item owns the drink: editing its ml or deleting the item updates or
  soft-deletes the drink, in one transaction.
- A pure-water item (`drink: water`) creates the drinks-diary row only, no food entry (DR-22).
- Possible duplicate: a drink of the same type already logged within ±30 min → default "כבר רשום בשתייה — לקשר?".
- Every drink counts 100 % toward the fluid goal; a linked food entry counts as food for fasting (above the
  `fastBreakKcal` threshold).

### Other
- Imported meals are ordinary entries: the edit sheet, move/copy/duplicate, delete, "כמו אתמול" and "שמור
  כמאכל שלי" all work on them. `qty`/`unit` are shown ("4 יח׳ · 720 ג׳"); editing the quantity rescales.
- `hiddenFatLikely: true` → the review shows "השמן כבר כלול בהערכה" and preselects no hidden-fat chip (DR-23).

### What 1.4 does (T420b, as built)
- **Import:** `FoodRepository.log(LogRequest(source = CLAUDE, claudeRef, fingerprint, learn = true))` — one
  NonCancellable transaction: entry, items (`qty`/`unit` from Claude's count, `ml` for drink items), drinks-diary rows,
  library learn, fast recompute. `importedAt = updatedAt` at import. Today shows the **Claude** badge (C-13, DR-B01) and
  Claude's count with the grams ("4 יחידות · 720 ג׳"). Tap budget: Share → Kalil, then **Confirm = 1 tap** in Kalil.
- **Re-share, same ref** (`FoodRepository.claudeMatch(ref)`: newest live entry with that ref, `createdAt > now − 24 h`):
  - same fingerprint → "הארוחה כבר מעודכנת" (UNCHANGED), Close only; nothing is written.
  - otherwise the review shows the diff line ("היה 380 → עכשיו 190 קק״ל"; "ב-<date>: …" when the meal sits on another
    day) and two radio rows, the default first: Replace → [עדכן את הארוחה] / [הוסף כארוחה חדשה]; add as new →
    [הוסף כארוחה חדשה] / [לעדכן את הארוחה מ-13:10?]; edited after import → "שינית את הארוחה — להחליף את השינויים
    שלך?" [השאר את שלי] / [החלף]. Confirm says what it does ("עדכן · 190 קק״ל", "השאר את הארוחה שלי"); **Keep mine
    writes nothing**. Update = 1 tap.
  - Replace = `FoodRepository.replaceClaude(ClaudeReplace)`, only over the version the review loaded (else Changed →
    the new numbers are shown and Keep mine becomes the default; deleted meanwhile → added as new, and said). The
    earlier learns are reversed by name (`LibraryWrites.forget`: one use less; a learned food nobody uses is removed;
    the owner's own foods are never touched), then the new items are learned. Undo = `UndoEvent.Replaced`.
  - Add as new keeps the ref on the new entry; the newest live one is what the next correction matches.
- **Drinks:** an item with `drink` + `ml` gets a `water_entry` with `foodItemId` = the item **and** `foodEntryId` = its
  entry (so it follows the meal's delete, restore, move and copy). Every write of the meal re-syncs its drinks: a drink
  lives exactly while its item does, with the item's ml (an amount change rescales the ml by the count, or by the
  weight). Deleting the drink in the drinks diary removes only its item (the whole meal when it was the only one);
  editing it there rescales its item by the ml ratio (Claude's values, never catalog kcal). "Move the item" keeps the
  item's id, so its drink goes along and comes back on Undo.
- **"לקשר?"**: a live hand-logged drink of the same code within ±30 min of the meal, not owned by an item
  (`FoodRepository.linkableDrink`), is offered; default **link**: the item takes over that row (and its drinks-diary
  food, if any, is soft-deleted so the calories count once); Undo of the import puts both back. "זה משקה נוסף" logs a
  second row. Not offered on a correction (the meal already has its drinks).
- **Water only** (every item is `water` with ml): one drinks-diary row with the total ml, no food entry; with a linked
  hand-logged water, nothing new is written.
- Not in 1.4: a water-only block has no ref/fingerprint row, so its correction or a re-share is not recognised; the
  duplicate screen offers [ייבא שוב] / [סגור] (no "פתח אותה").

## 008 amendment — the Claude round (FR-E27, FR-E28, A-3, D-77; still `v` 1)
- **Refs Kalil issues.** „שלח הכל ל-Claude“ gives each pending photo (PENDING/FAILED, its file present, A-14) a ref
  `photo-` + 6 random `[a-z0-9]` in its `claudeRef` (a photo keeps the round ref it already has). The text he hands
  Claude (clipboard first, D-60) is the bundled instructions when his Project isn't set up, one line per photo
  `1 · ארוחת צהריים · 13:10 · ref photo-k7q2xz`, then „ענה בבלוק kalil נפרד לכל תמונה, עם ה-ref שלה“. The photos
  go one at a time (`ACTION_SEND`, that photo's line as text), or all in one `ACTION_SEND_MULTIPLE` with
  „שליחה מרובה“ on (Settings › מתקדם, OFF by default until M-ROUND).
- **Several blocks in one share.** Blocks are grouped by `ref`; the **last block per ref wins**. Blocks whose ref is
  the `claudeRef` of a live PENDING/FAILED entry with a photo are matched **first, with no 24 h window**: a review
  queue „תמונה 1 מתוך N“ with that photo on top; Confirm writes Claude's items onto **that** entry (`aiStatus =
  CONFIRMED`, `source = CLAUDE`, photo kept, `importedAt` = the write, the block's fingerprint), so a later correction
  with the same ref follows **Update by ref** above. Nothing is written before Confirm; Undo puts the pending photo
  back (no import marks).
- **Update by ref ignores pending entries:** `claudeMatch` never offers "Replace" for a PENDING/FAILED entry.
- **Every other block** follows the 1.6 rule (the last one is the meal), after the photo queue.
- **One pending photo, no ref.** A non-ref import whose meal and day hold exactly one pending photo offers a checked
  box „זו התמונה מ-13:10 — השלם אותה“: on → it completes that entry instead of adding a second meal.
- `skills/kalil-meal/SKILL.md` rule 8: a message that lists refs → one block per photo with that ref, in order (the
  instructions header version changes with it).
