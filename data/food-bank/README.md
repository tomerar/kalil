# Kalil starter food bank (spec 006)

A small, read-only list of generic Israeli everyday foods that ships with the app
(`specs/006-food-bank/spec.md`, FR-B01–FR-B03, FR-B11, D-66, D-67). It is the cold-start
answer before you have your own history.

| File | What it is | Edit by hand? |
|---|---|---|
| `picks.csv` | The curated list: which foods, their Hebrew names, groups, meals, portions, aliases | **Yes**, this is the only source file |
| `bank.csv` | Generated: values per 100 g and portions in grams. The app's asset is built from this file | No |
| `REVIEW.md` | Generated: the maintainer's review table in Hebrew (FR-B03) | No |
| `ids.txt` | Every bank id ever shipped, append-only (A-5). The script appends new ids; retire one by appending `-<id>` | Append only |
| `deny.txt` | The brand deny-list, one name per line (A-18) | Yes |
| `../../scripts/food_bank/build_bank.py` | The maintenance script that turns `picks.csv` into `bank.csv` + `REVIEW.md` | n/a |

The script is run by a developer, never by the build or the app. The app makes no network
calls for the bank.

## Add or change a food

1. Find the food's code.
   - **Israeli database (preferred):** the `smlmitzrach` code of a generic row, from the foods
     table on data.gov.il. You can search it with the datastore API, for example
     `https://data.gov.il/api/3/action/datastore_search?resource_id=c3cb0630-0650-46c1-a068-82d575c094b2&q=קישוא`.
     Prefer rows with `makor` 1, 4, 6 or 7 (generic, recipe or analysed). Rows with `makor` 2 or 3
     are a manufacturer's product. Use one only when no generic row exists for a standard
     Israeli product (milk 3%, cottage 5%, white cheese 5%, bread) and keep the display name generic.
   - **USDA (fallback only)** for basics the Israeli database lacks: the SR Legacy `fdc_id`.
2. Add one line to `picks.csv`:

   ```
   id,source,code,name_he,name_en,group,meals,portions,aliases,cold_rank
   zucchini,moh,75128000,קישוא,Zucchini,fruit-veg,lunch|dinner,יחידה בינונית|יחידה קטנה,קישואים,
   ```

   | Column | Rule |
   |---|---|
   | `id` | Stable lowercase slug (`a-z`, `0-9`, `-`). Never rename it once shipped |
   | `source` | `moh` or `usda` |
   | `code` | `smlmitzrach` for `moh`, `fdc_id` for `usda` |
   | `name_he` | A short, clean display name ("תפוח", not the database's long name). No brands |
   | `name_en` | A short English name. No brands |
   | `group` | `fruit-veg`, `staples`, `protein-dairy` or `fats-snacks` |
   | `meals` | A subset of `breakfast\|lunch\|dinner\|snack` |
   | `portions` | 1–5 portions separated by `\|`. The **first is the main portion**. A bare Hebrew unit name (`יחידה בינונית`, `כוס`, `כף`, `פרוסה`) is looked up in that food's rows of the Israeli grams-per-unit table. `name=grams` is a hand-set portion: required for USDA foods, and allowed for a common measure the table lacks (for example `חופן=28` for nuts). Hand-set portions are marked ✎ in `REVIEW.md` |
   | `aliases` | Extra Hebrew or English synonyms and spelling variants, separated by `\|` |
   | `cold_rank` | Optional (A-18): the order "usual now" offers it on a fresh install, per meal, e.g. `breakfast:1\|snack:3` (1 = first). Only for meals in `meals`; one food per rank per meal |

   Every portion name needs an English name in the script's `UNIT_EN` map (A-16); a new unit name means adding it there.

3. Run the script and read its summary:

   ```
   python3 scripts/food_bank/build_bank.py            # downloads into scripts/food_bank/.cache on first run
   python3 scripts/food_bank/build_bank.py --offline  # cache only, no network
   python3 scripts/food_bank/build_bank.py --refresh  # re-download the sources
   ```

4. Commit `picks.csv`, `bank.csv` and `REVIEW.md` together. After the bank first ships, list
   added or changed foods in the CHANGELOG (FR-B03).

The script uses the Python standard library only. Its output is deterministic for a given cache.
The cache (`scripts/food_bank/.cache/`) is gitignored. The Israeli CSV files sit behind a CDN
that sometimes refuses scripted downloads; the script then pages the data.gov.il datastore API
instead and writes the same CSV columns.

## Validation

The script stops with an error, and `REVIEW.md` is not written, when any of these fails:

- at most 300 foods;
- every code exists in its source, and every bare portion name exists in that food's rows;
- unique `id`s and unique Hebrew names; `id` is a slug; `group` and `meals` use the allowed values;
- no brand name in `name_he`, `name_en` or `aliases` (`deny.txt`);
- kcal ≤ 900 per 100 g;
- kcal per 100 g matches 4·protein + 4·carbs + 9·fat + 2·fibre within max(15 %, 20 kcal) (A-18), with carbs
  without fibre. Most Israeli rows give available carbs; a row whose carbs only fit when read "by difference" (and
  every USDA row) has its fibre taken off, and the script says so in a note;
- every portion has a Hebrew and an English name; cold ranks are valid and unique per meal;
- no id was retired in `ids.txt` (new ids are appended to it);
- at least one portion per food, and every portion > 0 g;
- `bank.csv` < 150 KB.

The app's build (`android/buildSrc`, `generateFoodBank`) checks `bank.csv` again — the same tolerance, he + en for
every name and portion, `ids.txt`, `deny.txt` and the size limits (≤ 300 rows, asset ≤ 200 KB) — and turns it into
the one compact JSON asset the app reads (D-60 pattern, A-17).

## `bank.csv` columns

`id,name_he,name_en,aliases,group,meals,kcal,protein,carbs,fat,fiber,portions,source,code,source_updated,cold_rank`

- `kcal` (integer), `protein`, `carbs` (without fibre), `fat`, `fiber` (grams, one decimal) are **per 100 g**.
- `portions` is `he:en:grams|he:en:grams`, main portion first (A-16).
- `cold_rank` is `meal:n|meal:n` (A-18), as in `picks.csv`.
- `source_updated` is the row's update date in the Israeli database (`tarich_idkun`), or the foods
  file's last-modified date when the row has none. For USDA rows it is the SR Legacy release (`2018-04`). The app
calls it `sourceDate` (A-18).

## Sources, licences and credit

- **Israeli National Nutrition Database** (מאגר התזונה הלאומי), Ministry of Health, published on
  data.gov.il as `nutrition-database`. Licence: data.gov.il open terms, which allow commercial and
  non-commercial use and derived works **as long as the source is credited** and the data is not
  distorted. Provided "as is".
- **USDA FoodData Central**, SR Legacy (April 2018). Public domain (CC0); USDA asks to be credited.
- **Never** FoodsDictionary (its terms forbid copying) or crowdsourced dumps (D-66).

Credit lines (FR-B11; More › About Kalil and each bank food's detail):

> מקור: מאגר התזונה הלאומי, משרד הבריאות (data.gov.il)
>
> USDA FoodData Central
