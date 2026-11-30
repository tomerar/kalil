# Feature Spec: Food bank and smart reuse (006)

**Status**: Built in v1.5.0 (Goldfish-reviewed; tasks.md Amendments A-1…A-28 refine this text and win where they differ) · **Created**: 2026-11-30 · **Release**: v1.5.0
**Input**: owner request 2026-11-30, from his first days of real use ("I really miss a bank of products and reusing
things… make it smart"); [research.md](./research.md); [gaps.md](./gaps.md).
**Builds on**: 004 (P8 two ways, P9 undo don't ask, P10 tap budgets; My foods, re-log, "כמו אתמול"), 003 (P1–P7),
D-09 (personal food library), D-58 (schema 3 frozen), D-60 (one repo file → generated asset).
**Layout**: like 004/005, the plan goes into tasks.md with its Amendments; there is no separate plan.md.

## Why
He started using Kalil daily and found that **every food costs work**. "תפוח" finds nothing until he has logged an
apple some other way (B-01). Search looks only at what he already logged and ranks by use count only (B-02). Nothing on
screen knows it's morning and he usually has the same breakfast (B-03, B-04).

The leading apps solve this in two layers:
- a curated official core of basic foods (Cronometer, MacroFactor);
- suggestions learned from the user's own history, shown *before typing* and ranked by time of day (MacroFactor's
  Hourly Go-Tos; research §1–§2).

## The principle (owner's rationale, 2026-11-30)
**He does less; Kalil proposes; every entry teaches.**
1. **Kalil proposes first.** Before he types, Kalil shows what he usually eats now. While he types, it finds basic foods
   even if he has never logged them.
2. **He confirms, Kalil never guesses silently.** A suggestion is one tap and can be undone. Nothing is logged unless he
   taps it (Constitution; D-09).
3. **Everything he logs feeds the bank.**
   - A bank food he logs becomes *his* food, with his usual amount.
   - A correction he makes is remembered.
   - A suggestion he doesn't want can be dismissed.

## Goal (one sentence)
From the first day, any basic food is found in Hebrew within 2–3 letters. After a week, the foods he eats at this time
of day are one tap away. Each log makes the next one easier.

## Scope
**In**
- (A) A built-in, read-only **bank** of about 200–300 generic Israeli basics in four groups:
  - fruit and vegetables;
  - staples and bread;
  - protein and dairy;
  - fats, sauces and snacks.
- (B) **Smart search** over his library and the bank.
- (C) **"עכשיו בדרך כלל"** (usual now): suggestions before typing, by time of day, with a cold-start fill from the bank.
- (D) **Repeat a meal**: yesterday's meal, or the last time this meal was eaten, as one row.
- (E) **Learning fixes** so every route feeds the library.
- (F) Credit and source labels.

**Out** (later candidates):
- brands in the bank (packaged foods stay on the barcode path);
- micronutrients;
- online text search;
- recipes from the national database;
- syncing the Claude skill's baseline table from the bank (noted in B-10);
- auto-favorites (research §2: favorites are deliberate).

**No schema change.** Schema 3 stays frozen (D-58). The bank lives outside Room. Promotion and learning use existing
`library_food` columns (`basis`, `servingsJson`, `aliasesJson`, `lastQty`/`lastGrams`, `origin`). New keys are
device-only. Backup goldens stay byte-identical.

## Tap budgets (P10)
| Action | Today | 1.5.0 target |
|---|---|---|
| Log a basic food never logged before (e.g. "תפוח") | not possible without Claude, barcode or manual (≥ 6 fields) | + › type 2–3 letters › tap › **Log** = **3 taps** |
| Log what he usually eats now | meal "+" › find it in Recents › "+" = 2–3 taps | open Add food › "+" on a "usual now" row = **2 taps**; from the Today row = **1 tap** (Q-1) |
| Repeat yesterday's breakfast | "כמו אתמול" chip on the meal card = 1 tap (exists; hard to notice) | also a row in "usual now" = 2 taps from Add food; the card chip stays |

## User stories
- **US-B1 Find any basic food (P1).** Typing "תפ" shows "תפוח" with "1 תפוח בינוני · 80 קק״ל", even if he never logged
  one. Hebrew spelling differences don't matter (final letters, niqqud, ״/׳, a missing space or hyphen). English names
  match too ("apple").
- **US-B2 His foods first (research §2).** Results are grouped as **שלי** (his library: favorites, his foods, saved
  meals, foods he logged) and then **בסיסי** (the bank). A food he already has never appears twice.
- **US-B3 Usual now (P8, P10).** Opening Add food shows up to 6 foods he usually eats around this hour, before he types,
  each with a "+" that logs his usual amount (Undo, P9). In the first week, while there isn't enough history, typical
  bank basics for this meal fill the empty places.
- **US-B4 Repeat a meal (P10).** If he ate this meal yesterday, or on an earlier day, a row "כמו אתמול · 3 פריטים ·
  420 קק״ל" repeats it in one tap.
- **US-B5 The bank learns from him.** Logging a bank food makes it *his* (it shows under שלי, with the portion and amount
  he used). Changing its values in My foods makes his own copy; the bank never changes. Manual entries are remembered
  too.
- **US-B6 Not this, please (craving).** He can remove a food from "usual now" ("אל תציע") without deleting anything,
  for example a snack he wants to stop. Undo is available.
- **US-B7 Know where a number comes from.** A bank food shows its source ("מאגר התזונה הלאומי" / "USDA"). Settings ›
  About credits the sources.

## Functional requirements
- **FR-B01 The bank asset.** One JSON asset generated at build time from **one source file in the repo**
  (`data/food-bank/bank.csv`), using the D-60 pattern: a buildSrc generator, validation and a golden/invariant test.
  - **Fields per row:**
    - a stable `id`;
    - a Hebrew name, an English name and aliases;
    - a `group` (fruit-veg / staples / protein-dairy / fats-snacks);
    - `meals` (the slots it fits, for the cold start);
    - kcal, P, C and F per 100 g;
    - 3–5 portions `{he name, grams}`; (amended by A-28 in tasks.md: 1–5 per food, at least one household unit where one exists);
    - the `source` (`moh:<code>` or `usda:<fdcId>`).
  - **Validation:**
    - at most 300 rows; asset ≤ 200 KB;
    - kcal ≤ 900 per 100 g, and kcal roughly equal to 4P+4C+9F (within tolerance);
    - unique Hebrew names and ids; every portion greater than 0 g;
    - no brand names (a deny-list).
- **FR-B02 Maintenance.** `scripts/food_bank/` holds a maintenance script (run by a developer, never by the build or the
  app). It pulls the chosen rows from the national database and USDA by their codes into `bank.csv`. Adding a food means
  adding one line (a code plus a Hebrew name) and re-running the script. The app makes no network calls for the bank.
- **FR-B03 Owner approval.** Before the bank first ships, the owner gets the list as a readable table (Hebrew name,
  portion, kcal) and approves it once. Later additions are listed in the CHANGELOG.
- **FR-B04 Search** (`:core`, test-first).
  - One in-memory search over his live library plus the bank, with no SQL `LIKE`.
  - **Normalisation:** strip niqqud and ״/׳; map final letters to their regular forms; collapse spaces and hyphens;
    case-fold Latin.
  - **Ranking:** whole word > word prefix > substring. Within the same level, his history comes before the bank.
  - **Groups:** **שלי**, then **בסיסי** with at most 8 rows plus "עוד".
  - **Deduplication:** a bank row is hidden when his library has its link or the same normalised name.
  - **Latency:** under 100 ms with 1,000 library rows plus the bank, measured by a JVM benchmark test.
- **FR-B05 Usual now** (`:core` `UsualNow`, test-first; data from existing `food_item`/`food_entry`, never a new table).
  - Score each food logged in the last 60 days by the sum, over its logs, of `closeness(hour) × recency`:
    - **closeness:** 1 within ±90 min of now, or in the same meal slot, falling to 0 at ±3 h;
    - **recency:** a half-life of 14 days.
  - Show the top 6, excluding dismissed foods. Each row shows the usual amount and its kcal.
  - **Cold start:** with fewer than 7 logging days, empty places are filled from bank rows tagged for the current
    slot, in a fixed, curated order.
- **FR-B06 Repeat a meal.** The first "usual now" row is yesterday's entries for the current slot. If yesterday had
  none, it is the most recent day in the last 7 that did. It uses the existing copy path (`copyOnce`, idempotent) with
  Undo. The "כמו אתמול" chip on the meal card stays.
- **FR-B07 Promotion.** The first log of a bank food creates a `library_food` row:
  - `origin=LEARNED`, `basis=per100g`;
  - the bank's portions in `servingsJson`;
  - the English name and `bank:<id>` in `aliasesJson`;
  - `lastQty`/`lastGrams` from this log.

  It happens inside the log transaction, with a Undo delta, like `product()` for barcodes. Later logs go through
  `markUsed`. A bank update in a later app version never overwrites a promoted row; his row is his.
- **FR-B08 Learning fixes** (gaps B-05, B-06).
  - A manual entry learns its item (opt-out: the existing "save as favorite" stays as it is).
  - Claude's `nameEn` is kept as an alias.
  - A value correction in My foods applies to his row only.
  - Out of scope: changing what Undo, delete or copy count as a use (logged in `ops/questions.md`).
- **FR-B09 Dismiss.** "אל תציע" on a "usual now" row hides that food from "usual now" until he next logs it, with Undo
  for 6 s (P9). It is stored in a device-only key and never deletes anything.
- **FR-B10 Rows show what he'll log.** Every Add-food row (his foods and the bank) shows the usual amount and its kcal,
  e.g. "1 תפוח בינוני · 80 קק״ל", not "per serving / per 100 g" (gap B-08).
- **FR-B11 Source and credit.**
  - A bank food's detail shows its source.
  - Settings › About lists: "מאגר התזונה הלאומי, משרד הבריאות (data.gov.il)" and "USDA FoodData Central".
- **FR-B13 Usual now on Today (Q-1).**
  - Under the current meal's card, one compact row shows up to 3 chips from FR-B05: name and kcal, with "+".
  - A tap logs the usual amount into that meal, with Undo for 6 s (P9).
  - The row hides when the meal already has entries, and in Sick or Break mode.
  - It never covers the + button, and it wraps at 200 %.
- **FR-B12 i18n, accessibility, Easy Mode.**
  - Every string in he/en, with "קליל" and „…“ (P7).
  - Rows ≥ 48 dp, with TalkBack labels that read the full row ("תפוח בינוני, 80 קלוריות, הוסף").
  - Screenshots in he/en × light/dark × 100/200 %.

## Success criteria
- **SC-B1 Find.** A fixed list of 40 common queries in Hebrew and English (`qa-flows`) puts the right food in the top 3
  every time, including spelling variants.
- **SC-B2 Suggest.** On a fixture with 3 weeks of history, "usual now" at 08:00 is mostly breakfast foods and at 13:00
  mostly lunch foods. With a fresh install it shows bank basics for the meal.
- **SC-B3 Tap budgets.** UI tests count the actions for each row of the table above, and each is within budget.
- **SC-B4 Data safety.** `FROZEN_V3_SHA256` is green, there is no Migration, backup goldens are byte-identical, and a
  promoted food survives a backup and restore.
- **SC-B5 Quality.** The bank generator's tests pass, the owner has approved the list, the regression tests fail first,
  F34–F36 pass in the seven shapes, and a fresh-context review after the last fix round passes with 0 S1/S2.

## Risks (to add to `docs/risks.md`)
- **R35 Wrong values in the bank.**
  - Prevention: official sources only; the generator's density and macro checks; the owner reviews the list; the source
    is shown on every food.
- **R36 Suggestions push foods he's trying to cut down.**
  - Prevention: "אל תציע"; no auto-favorites; suggestions never log anything by themselves.
- **R37 Stale data.**
  - Prevention: generic foods only (no brands); the source date is kept in the CSV.

## Decisions to record (proposed)
- **D-66 Bank sources.**
  - Main: the Israeli National Nutrition Database (Ministry of Health, data.gov.il, open licence with credit), generic
    foods only.
  - Fallback for gaps: USDA SR Legacy/Foundation (CC0).
  - Never: FoodsDictionary (its terms forbid it) or crowdsourced dumps.
- **D-67 The bank is a read-only bundled asset generated from one repo file** (D-60 pattern).
  - It is not in Room and not in backups.
  - A food becomes his own `library_food` row on its first log.
  - There is no schema change.

## Clarifications
### 2026-11-30 (owner, multiple choice and chat)
- He wants a bank of basic foods and reuse ("make it smart"; the rationale is above).
- Groups: all four (fruit and vegetables, staples and bread, protein and dairy, fats/sauces/snacks).
- Reuse: copy yesterday's meal, and suggestions by time of day.
- Source: "whatever you think is best — free and easy to maintain". After research: the national database, with USDA
  as fallback (D-66). It is free, offline, and maintained as one file.

- **Q-1 → yes:** "usual now" also shows **on Today**, as one row of up to 3 foods under the current meal. A usual food
  is 1 tap from the home screen (FR-B13).
- **Q-2 → yes:** in the first week, with little history, "usual now" fills with bank basics for the meal (FR-B05 cold
  start).
- **Q-3 → approved (2026-11-30, multiple choice):** the owner approved `data/food-bank/REVIEW.md` (246 foods) as listed
  for v1.5.0 (FR-B03, SC-B5). Later additions or fixes are one-row changes in `picks.csv`.

[NEEDS CLARIFICATION: none blocking.]
