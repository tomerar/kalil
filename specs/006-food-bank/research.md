# Research: food bank and smart reuse (006)

*Researched 2026-11-30. The question: where should a built-in bank of basic foods come from, how should it rank against
the owner's own history, and which learning rules make every entry he logs improve it, so that he does less work.*

This complements `docs/market-research.md`, `specs/004-logging-power/research.md` (pattern catalog) and
`specs/005-polish-flow/research.md`.

**Confidence:** **H** = official docs, the vendor's own help page, or a primary dataset; **M** = vendor marketing, a
staff forum post, or a reliable secondary source; **L** = a competitor's blog or unverified. Several help centers
(MyFitnessPal, Lose It!, Yazio) returned 403, so those rows rely on search snippets and are marked M.

## 1. Built-in databases in the leading apps

| Finding | Conf. | Source |
|---|---|---|
| **MacroFactor** has a "standard" database of about 1.36 M verified items, about 26,500 of them "micronutrient-complete common foods", drawing "heavily on" NCCDB (Univ. of Minnesota). It cannot fix its older "legacy" database, which another company owns. | H | S1 |
| **Cronometer** labels every entry with its source (USDA, NCCDB, its own curated CRDB, Custom) and can filter to lab-analysed sources only. User submissions are verified before they go public. | H | S4, S5 |
| **MyFitnessPal** is crowdsourced, with a green check on entries it reviewed. Users report "dozens, sometimes hundreds, of nearly identical entries". | M | S6, S7 |
| **Lose It!** takes its generic foods from USDA. It marks popular member uploads as Verified and lets search filter to them. | M | S9 |
| **FatSecret** claims 100 % verified, zero duplicates and 62 country datasets. **Yazio** marks verified foods and admits "older data is gradually being cleaned up". All of this is self-reported. | M | S11, S13 |

**What it means for Kalil.** Every app trusted for accuracy builds on a lab or government core and keeps crowd or brand
data in a separate, labelled layer. Every crowdsourced app has a duplicate problem. Kalil has one user and no crowd, so
it can skip the problem entirely: **a small, curated, read-only official core, plus the owner's own library — nothing
crowdsourced.** Showing the source on each entry, as Cronometer does, is cheap and builds trust.

## 2. Learning from the user

| Finding | Conf. | Source |
|---|---|---|
| **MacroFactor "Hourly Go-Tos"** load *before typing*: the foods most often logged near this hour (a "1 pm" list draws on 12–3 pm, weighted to 1–2 pm), ranked by recency × frequency. "Latest" (the plain recent list) comes after. | H | S15 |
| MacroFactor "will learn to recommend your go-to foods at the times you tend to eat them" and "remembers your most recently used serving". | H | S16 |
| MacroFactor lets him **remove a go-to suggestion** (swipe → trash), for example "to avoid temptation". | H | S17 |
| MacroFactor's **Favorites** are manual, reorderable and remember the serving. Nothing is ever auto-starred. | H | S18 |
| MacroFactor search groups results in this order: **History → Custom → Common → Branded**, with history "always at the top". | H | S15 |
| MyFitnessPal's Recent and Frequent lists fill automatically. Its staff admit they are "a bit constricted", and users say some foods "never show up". | M | S19, S20 |
| Cronometer has no time-of-day suggestions. Users ask (Sept 2025) for "usual foods for that time of day listed first". | M | S22, S23 |
| Lifesum has "Same as Yesterday" per meal. MyNetDiary has "Recent Meals" and "Same Foods in the Meal". | M | S24, S25 |
| Carbon's "Smart Suggestions" start only after **7 active logging days** (a cold-start threshold). | M | S26 |

**What it means for Kalil.** Adopt MacroFactor's three layers:

1. **suggestions before typing**, by hour or meal, scored by recency × frequency;
2. **latest**;
3. **search with his history pinned on top**.

Also remember the last serving and let him dismiss a suggestion. The hour signal comes from the existing `food_entry`
timestamps, so no new data is needed. A **cold-start rule** is needed: until about 7 days of history exist, fill the
empty slots with bank basics for the current meal. "Frequent" is automatic, while "favorite" is a deliberate act.

## 3. Portions and household measures

| Finding | Conf. | Source |
|---|---|---|
| USDA FDC's `food_portion` holds `amount` + unit + `gram_weight`. FNDDS 2021–2023 has 22,046 portion weights. | H | S27, S28 |
| **The Israeli measures table** (`moh_yehidot_mida`) has **108 Hebrew unit names**: יחידה קטנה/בינונית/גדולה, כוס, כף, כף גדושה, כפית, פרוסה דקה/בינונית/עבה, גביע, פיתה, לחמניה, חופן, פלח and more. Its grams-per-unit table (`moh_yehidot_mida_lemitzrachim`) has **19,024 rows** of (food, unit, grams). | H (primary data) | S29, S30 |

**What it means for Kalil.** Store each bank food per 100 g (the existing `basis=per100g`) with 3–5 named portions
`{name, grams}`, which is exactly the existing `servingsJson` shape. The Israeli table already gives these portions **in
Hebrew and in Israeli terms**, so nothing needs translating or inventing.

## 4. Israeli context

| Finding | Conf. | Source |
|---|---|---|
| **The Israeli National Nutrition Database** ("מאגר התזונה הלאומי", the data behind the Ministry's Tzameret software) is on data.gov.il as `nutrition-database`, published by the Ministry of Health. It has 4 CSV files: foods per 100 g, recipes, unit names, and grams per unit per food. | H | S29 |
| The foods file has **4,624 records and 86 fields**: a Hebrew name, an **English name**, energy, protein, fat, carbs, fiber, sodium, about 70 more nutrients, a source code, and dates. | H | S29, S32 |
| **License** `other-open`. data.gov.il terms allow commercial and non-commercial use and derived works, **as long as the source is credited** and the data isn't distorted. It comes "as is". | H | S33 |
| **Staleness:** last updated 2022–2023, and branded rows date from 2018–2021. For generic basics (an egg, a cucumber, rice) this hardly matters; for brands it does. | H | S29, S32 |
| **Open Food Facts Israel** lists about 9,400 packaged products under ODbL. Kalil queries it live per barcode and does not redistribute a database, so share-alike is not triggered. | H | S36, S37 |
| **FoodsDictionary** (foodsdictionary.co.il) terms say the data is "for personal use only" and forbid copying or any commercial use without consent. | H | S38 |

**What it means for Kalil.**
- There **is** an open, Hebrew-first, Israeli source with household measures.
- Its only obligation is a credit line: "מקור: מאגר התזונה הלאומי, משרד הבריאות (data.gov.il)".
- Exclude its old brand rows; packaged products stay on the barcode path.
- **Never** use FoodsDictionary.

## 5. USDA FoodData Central

| Finding | Conf. | Source |
|---|---|---|
| Public domain (CC0). USDA asks to be credited. | H | S39 |
| **SR Legacy**: 7,793 foods, frozen since 2018, with household weights. **Foundation**: analytical, updated twice a year, few portions. **Branded**: US labels only, irrelevant here. | H | S40–S43 |

**What it means for Kalil.** Use USDA only as a **fallback** for gaps in the Israeli database, with the Hebrew name
written by hand. The Israeli database is itself largely derived from USDA, so the values agree in most cases. All
processing happens **in a maintenance script**; the app never downloads anything.

## 6. Pitfalls and the right size

| Finding | Conf. | Source |
|---|---|---|
| Near-duplicates are the top complaint about crowdsourced databases. | M | S7, S10, S13 |
| Even the official Israeli database returns **21 results for "פיתה"**, mostly brand variants. | H | S32 |
| On mobile only 2–4 list items are visible at once. Baymard suggests 15–30 items per list. Choice overload is real, though contested. | M | S45–S47 |
| A small set of foods supplies most of a person's intake: 20 foods ≈ 54 % of energy over 4 weeks, and people repeat meals. | M | S48, S49 |

**What it means for Kalil.** The risk is too much data, not too little. The right shape is:
- **a starter bank of about 200–300 generic Israeli basics**, one row per food, no brands, 3–5 portions each;
- **at most about 8 bank results** in a search before "more";
- **5–8 suggestions** before typing.

## Unverified
1. The exact wording of the MyFitnessPal, Lose It! and Yazio help centers (those pages returned 403).
2. The meaning of the Israeli database's `makor` (source) codes. The structure XLSX probably explains them.
3. Whether the database's ~1,400 recipes give usable per-portion values.
4. Whether data.gov.il will update the dataset again. It says "Quarter", but the last update was 2022–2023.
5. How MacroFactor exactly weights recency against frequency (not published).

## Sources
- S1 MacroFactor — food search database: https://help.macrofactorapp.com/en/articles/46-food-search-database
- S4 Cronometer — accurate databases: https://cronometer.com/features/accurate-databases.html
- S5 Cronometer blog — food search updated: https://cronometer.com/blog/food-search-updated
- S6 MFP community — green check: https://community.myfitnesspal.com/en/discussion/comment/42380816
- S7 MFP community — duplicates: https://community.myfitnesspal.com/en/discussion/10940115/looking-for-advice-easier-way-to-save-specific-foods-to-my-foods-folder
- S9 Lose It! help — incorrect food data: https://loseit.zendesk.com/hc/en-us/articles/49210480663316-Incorrect-Food-Data
- S10 Nutrola (competitor) — Lose It duplicates: https://nutrola.app/en/blog/why-does-lose-it-have-duplicate-foods
- S11 FatSecret Platform API: https://platform.fatsecret.com/api
- S13 Yazio help — check mark: https://help.yazio.com/hc/en-us/articles/360000594558
- S15 MacroFactor — how to log food: https://help.macrofactorapp.com/en/articles/215-how-to-log-food-in-macrofactor
- S16 MacroFactor — new food logger: https://macrofactor.com/new-food-logger/
- S17 MacroFactor — delete from hourly go-tos: https://help.macrofactorapp.com/en/articles/49-delete-a-food-from-your-hourly-go-tos
- S18 MacroFactor — March 2025 (Favorites): https://macrofactor.com/mm-march-2025/
- S19 MFP support — My Foods: https://support.myfitnesspal.com/hc/en-us/articles/360032623471-How-do-I-add-an-item-to-My-Foods
- S20 MFP community — Recent/Frequent: https://community.myfitnesspal.com/en/discussion/comment/48540220
- S22 Cronometer forum — time-based suggestions: https://forums.cronometer.com/discussion/6816/feature-request-time-based-suggestions-in-diary-ai-or-otherwise
- S23 Cronometer forum — recent foods: https://forums.cronometer.com/discussion/4620/most-recent-doesnt-suggest-most-recent-at-all
- S24 Lifesum — Same as Yesterday: https://help.lifesum.com/en/article/find-your-recently-tracked-meals-with-same-as-yesterday-ios-1so21mw/
- S25 MyNetDiary — meals: https://www.mynetdiary.com:3401/help_meals.html
- S26 Carbon — Smart Suggestions: https://help.joincarbon.com/en/articles/16242219-smart-suggestions-log-foods-you-eat-often-without-searching
- S27 FDC data dictionary: https://fdc.nal.usda.gov/portal-data/external/dataDictionary
- S28 FNDDS 2021–2023 factsheet: https://ars.usda.gov/ARSUserFiles/80400530/pdf/fndds/FNDDS_2021_2023_factsheet.pdf
- S29 data.gov.il — nutrition-database: https://data.gov.il/dataset/nutrition-database
- S30 data.gov.il — measure units / grams per unit: https://data.gov.il/api/3/action/datastore_search?resource_id=98fb46fe-e8de-4067-94d2-b0a8ea4269da · https://data.gov.il/api/3/action/datastore_search?resource_id=755d28c0-75f7-40e1-9c8c-ecdd106f9b2d
- S32 data.gov.il — foods table: https://data.gov.il/api/3/action/datastore_search?resource_id=c3cb0630-0650-46c1-a068-82d575c094b2
- S33 data.gov.il — terms of use: https://data.gov.il/he/terms-of-use
- S36 Open Food Facts Israel: https://il.openfoodfacts.org/
- S37 Open Food Facts — ODbL: https://wiki.openfoodfacts.org/ODBL_License
- S38 FoodsDictionary — terms of use: https://www.foodsdictionary.co.il/TermsOfUse.php
- S39 FoodData Central (CC0): https://fdc.nal.usda.gov/
- S40 FDC downloads: https://fdc.nal.usda.gov/download-datasets/
- S41 FDC documentation: https://fdc.nal.usda.gov/data-documentation/
- S42 SR Legacy documentation: https://www.ars.usda.gov/Arsuserfiles/80400525/Data/SR-Legacy/SR-Legacy_Doc.Pdf
- S43 FDC FAQ: https://fdc.nal.usda.gov/faq/
- S45 Baymard — items loaded by default: https://baymard.com/blog/number-of-items-loaded-by-default
- S46 Long et al. — choice overload in recommender systems: https://pubsonline.informs.org/doi/fpi/10.1287/msom.2022.0659
- S47 Kellogg Insight — choice overload: https://insight.kellogg.northwestern.edu/article/what-predicts-consumer-choice-overload
- S48 Contributions of specific foods to intake: https://profiles.wustl.edu/en/publications/contributions-of-specific-foods-to-absolute-intake-and-between-pe/
- S49 Recurrent food choices in food logging: https://pmc.ncbi.nlm.nih.gov/articles/PMC7042609
