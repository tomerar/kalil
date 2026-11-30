#!/usr/bin/env python3
"""Build Kalil's starter food bank (spec 006, FR-B01/FR-B02, D-66).

Reads the hand-curated list `data/food-bank/picks.csv`, pulls each food's
values per 100 g and its household portions from the source databases, and
writes `data/food-bank/bank.csv` plus the owner's review table
`data/food-bank/REVIEW.md`.

Sources (D-66):
  moh  - Israeli National Nutrition Database, Ministry of Health (data.gov.il,
         dataset `nutrition-database`, open licence with credit).
  usda - USDA FoodData Central, SR Legacy (CC0), fallback only.
Never FoodsDictionary.

Run by a developer, never by the build or the app:
  python3 scripts/food_bank/build_bank.py            # download (if needed) + build
  python3 scripts/food_bank/build_bank.py --refresh  # force a fresh download
  python3 scripts/food_bank/build_bank.py --offline  # cache only, no network

Python standard library only. Output is deterministic for a given cache.
"""

from __future__ import annotations

import argparse
import csv
import io
import json
import os
import re
import sys
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "data" / "food-bank"
PICKS = DATA / "picks.csv"
BANK = DATA / "bank.csv"
REVIEW = DATA / "REVIEW.md"
CACHE = Path(__file__).resolve().parent / ".cache"

CKAN = "https://data.gov.il/api/3/action"
MOH_PACKAGE = "nutrition-database"
MOH_FOODS = "c3cb0630-0650-46c1-a068-82d575c094b2"
MOH_UNITS = "98fb46fe-e8de-4067-94d2-b0a8ea4269da"
MOH_UNIT_GRAMS = "755d28c0-75f7-40e1-9c8c-ecdd106f9b2d"
USDA_SR_ZIP = "https://fdc.nal.usda.gov/fdc-datasets/FoodData_Central_sr_legacy_food_csv_2018-04.zip"
USDA_SR_RELEASE = "2018-04"
USER_AGENT = "kalil-food-bank-builder/1.0"

GROUPS = ["fruit-veg", "staples", "protein-dairy", "fats-snacks"]
GROUP_HE = {
    "fruit-veg": "פירות וירקות",
    "staples": "לחמים, דגנים, קטניות ומנות",
    "protein-dairy": "חלבון ומוצרי חלב",
    "fats-snacks": "שומנים, רטבים וחטיפים",
}
MEALS = {"breakfast", "lunch", "dinner", "snack"}
PICK_COLUMNS = ["id", "source", "code", "name_he", "name_en", "group", "meals", "portions", "aliases"]
# Optional in picks.csv (006 A-18): the cold-start order per meal, `breakfast:1|snack:3` (1 = first).
PICK_OPTIONAL = ["cold_rank"]
BANK_COLUMNS = ["id", "name_he", "name_en", "aliases", "group", "meals", "kcal", "protein", "carbs", "fat", "fiber",
                "portions", "source", "code", "source_updated", "cold_rank"]
DENY = DATA / "deny.txt"
IDS = DATA / "ids.txt"

# Validation limits (FR-B01).
MAX_ROWS = 300
MAX_KCAL = 900
MAX_BANK_BYTES = 150 * 1024
# 006 A-18: |kcal - (4P + 4C + 9F + 2·fibre)| <= max(15 %, 20 kcal), with C = carbs without fibre (the Israeli
# database already gives available carbs; USDA's are by difference, so its fibre is taken off). Fibre counts 2 kcal/g
# (EU 1169/2011 Annex XIV), which is what keeps cooked legumes inside the tolerance. The buildSrc generator re-checks it.
ATWATER_REL = 0.15
ATWATER_ABS = 20
FIBER_KCAL = 2
# Brand deny-list (FR-B01: no brand names), one per line in data/food-bank/deny.txt (A-18). Checked against name_he,
# name_en and aliases, here and in the buildSrc generator.
BRANDS = [ln.strip() for ln in DENY.read_text(encoding="utf-8").splitlines()
          if ln.strip() and not ln.startswith("#")] if DENY.exists() else []
# 006 A-16: every portion has an English name too. A Hebrew unit name -> its English name.
UNIT_EN = {
    "יחידה": "piece", "יחידה קטנה מאד": "extra small", "יחידה קטנה": "small", "יחידה בינונית": "medium",
    "יחידה גדולה": "large", "יחידה גדולה מאד": "extra large",
    "מנה": "serving", "מנה קטנה": "small serving", "מנה בינונית": "medium serving", "מנה גדולה": "large serving",
    "כוס": "cup", "כוס קצוץ": "cup, chopped", "כוס קוביות": "cup, diced", "כוס פרוסות": "cup, sliced",
    "כוס מעוך": "cup, mashed", "כף": "tbsp", "כף גדושה": "heaped tbsp", "כף שטוחה": "level tbsp",
    "כפית": "tsp", "כפית גדושה": "heaped tsp",
    "פרוסה": "slice", "פרוסה דקה": "thin slice", "פרוסה בינונית": "medium slice", "פרוסה עבה": "thick slice",
    "גביע": "tub", "חופן": "handful", "פלח": "segment", "אריזה אישית": "single pack", "אריזה גדולה": "large pack",
    "עיגול/כדור": "ball", "עלה": "leaf", "ריבוע/ קוביה": "square", "קובייה": "square", "שורה": "row",
    "קערית לפתן": "small bowl", "פרח": "floret", "גבעול": "stalk", "קופסה": "can", "חפיסה": "bar",
    "פס/מקל": "stick", "רצועה": "strip", "שן": "clove", "לאפה שלמה": "whole laffa", "חצי לאפה": "half laffa",
    "צלחת גדולה": "large plate", "פילה קטן": "small fillet", "פילה בינוני": "medium fillet",
    "פילה גדול": "large fillet", "שקית": "bag",
}

FLOAT_FMT = "{:.1f}"


# --------------------------------------------------------------------------- download / cache

def http_get(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=120) as resp:
        return resp.read()


def ckan(action: str, **params) -> dict:
    query = "&".join(f"{k}={v}" for k, v in params.items())
    payload = json.loads(http_get(f"{CKAN}/{action}?{query}"))
    if not payload.get("success"):
        raise RuntimeError(f"CKAN {action} failed: {payload.get('error')}")
    return payload["result"]


def looks_like_csv(raw: bytes) -> bool:
    head = raw[:200].lstrip(b"\xef\xbb\xbf").lower()
    return bool(head) and not head.startswith((b"<!doctype", b"<html"))


def fetch_moh_resource(resource: dict, out: Path) -> None:
    """Prefer the full CSV file; fall back to paging the datastore API (the CSV
    host is behind a CDN that sometimes refuses scripted downloads)."""
    try:
        raw = http_get(resource["url"])
        if looks_like_csv(raw):
            out.write_bytes(raw)
            print(f"  {out.name}: CSV download ({len(raw)} bytes)")
            return
        print(f"  {out.name}: CSV download refused, using the datastore API")
    except Exception as exc:  # noqa: BLE001 - any failure falls back to the API
        print(f"  {out.name}: CSV download failed ({exc}), using the datastore API")
    rows, fields, offset = [], None, 0
    while True:
        res = ckan("datastore_search", resource_id=resource["id"], limit=5000, offset=offset)
        if fields is None:
            fields = [f["id"] for f in res["fields"] if f["id"] != "_id"]
        rows.extend(res["records"])
        offset += len(res["records"])
        if not res["records"] or offset >= res["total"]:
            break
    buf = io.StringIO()
    w = csv.DictWriter(buf, fieldnames=fields, extrasaction="ignore", lineterminator="\n")
    w.writeheader()
    for r in sorted(rows, key=lambda r: r["_id"]):
        w.writerow({k: ("" if r.get(k) is None else r[k]) for k in fields})
    out.write_text(buf.getvalue(), encoding="utf-8")
    print(f"  {out.name}: {len(rows)} rows from the API")


def download(refresh: bool) -> None:
    CACHE.mkdir(parents=True, exist_ok=True)
    meta_path = CACHE / "meta.json"
    targets = {
        MOH_FOODS: CACHE / "moh_foods.csv",
        MOH_UNITS: CACHE / "moh_units.csv",
        MOH_UNIT_GRAMS: CACHE / "moh_unit_grams.csv",
    }
    if refresh or not all(p.exists() for p in targets.values()) or not meta_path.exists():
        print("Downloading the Israeli National Nutrition Database (data.gov.il)...")
        package = ckan("package_show", id=MOH_PACKAGE)
        resources = {r["id"]: r for r in package["resources"]}
        meta = {}
        for rid, out in targets.items():
            fetch_moh_resource(resources[rid], out)
            meta[rid] = (resources[rid].get("last_modified") or resources[rid].get("created") or "")[:10]
        meta_path.write_text(json.dumps(meta, indent=1, sort_keys=True) + "\n", encoding="utf-8")
    sr = CACHE / "sr_legacy.zip"
    if refresh or not sr.exists():
        print("Downloading USDA FoodData Central SR Legacy...")
        sr.write_bytes(http_get(USDA_SR_ZIP))


# --------------------------------------------------------------------------- loading

def norm_space(s: str) -> str:
    return re.sub(r"\s+", " ", (s or "").strip())


def num(v: str) -> float | None:
    v = (v or "").strip()
    if not v:
        return None
    try:
        return float(v)
    except ValueError:
        return None


def iso_date(raw: str) -> str:
    """'17/01/2021 17:57:43:507' -> '2021-01-17'; '' -> ''."""
    m = re.match(r"(\d{1,2})/(\d{1,2})/(\d{4})", (raw or "").strip())
    return f"{m.group(3)}-{int(m.group(2)):02d}-{int(m.group(1)):02d}" if m else ""


def read_csv(path: Path) -> list[dict]:
    with path.open(encoding="utf-8-sig", newline="") as f:
        return list(csv.DictReader(f))


def load_moh() -> tuple[dict, dict]:
    meta = json.loads((CACHE / "meta.json").read_text(encoding="utf-8"))
    foods_updated = meta.get(MOH_FOODS, "")
    units = {r["smlmida"].strip(): norm_space(r["shmmida"]) for r in read_csv(CACHE / "moh_units.csv")}
    grams: dict[str, dict[str, float]] = {}
    for r in read_csv(CACHE / "moh_unit_grams.csv"):
        name = units.get(r["mida"].strip())
        g = num(r["mishkal"])
        if name and g is not None:
            grams.setdefault(r["mmitzrach"].strip(), {})[name] = g
    foods = {}
    for r in read_csv(CACHE / "moh_foods.csv"):
        code = r["smlmitzrach"].strip()
        foods[code] = {
            "name": norm_space(r["shmmitzrach"]),
            "kcal": num(r["food_energy"]),
            "protein": num(r["protein"]),
            "carbs": num(r["carbohydrates"]),  # available carbs (without fibre)
            "fat": num(r["total_fat"]),
            "fiber": num(r.get("total_dietary_fiber", "")),
            "portions": grams.get(r["Code"].strip(), {}),
            "updated": iso_date(r.get("tarich_idkun", "")) or foods_updated,
            "makor": r.get("makor", "").strip(),
        }
    return foods, units


def load_usda(wanted: set[str]) -> dict:
    nutrients = {"1008": "kcal", "1003": "protein", "1005": "carbs", "1004": "fat", "1079": "fiber"}
    out = {fid: {"portions": {}, "updated": USDA_SR_RELEASE} for fid in wanted}
    if not wanted:
        return out
    with zipfile.ZipFile(CACHE / "sr_legacy.zip") as z:
        prefix = next(n for n in z.namelist() if n.endswith("food.csv")).rsplit("/", 1)[0] + "/"
        with z.open(prefix + "food.csv") as f:
            for r in csv.DictReader(io.TextIOWrapper(f, "utf-8")):
                if r["fdc_id"] in out:
                    out[r["fdc_id"]]["name"] = r["description"]
        with z.open(prefix + "food_nutrient.csv") as f:
            for r in csv.DictReader(io.TextIOWrapper(f, "utf-8")):
                if r["fdc_id"] in out and r["nutrient_id"] in nutrients:
                    out[r["fdc_id"]][nutrients[r["nutrient_id"]]] = num(r["amount"])
    for v in out.values():  # SR Legacy carbs are by difference: take the fibre off (A-18, as the Israeli database)
        if v.get("carbs") is not None and v.get("fiber") is not None:
            v["carbs"] = max(v["carbs"] - v["fiber"], 0.0)
    return out


# --------------------------------------------------------------------------- build

def fmt_num(x: float) -> str:
    s = FLOAT_FMT.format(x)
    return s[:-2] if s.endswith(".0") else s


def parse_portions(spec: str, available: dict[str, float]) -> tuple[list[tuple[str, float, bool]], list[str]]:
    """'יחידה בינונית|כוס=150' -> [(name, grams, hand_written)], errors. A bare name is looked up in the
    source's household-measure table; 'name=grams' is a hand-written portion (required for USDA)."""
    portions, errors = [], []
    for part in [p for p in spec.split("|") if p.strip()]:
        if "=" in part:
            name, g = part.split("=", 1)
            grams = num(g)
            if grams is None:
                errors.append(f"bad grams in portion '{part}'")
                continue
            portions.append((norm_space(name), grams, True))
        else:
            name = norm_space(part)
            if name not in available:
                errors.append(f"portion '{name}' not in source table (has: {', '.join(sorted(available)) or 'none'})")
                continue
            portions.append((name, available[name], False))
    return portions, errors


def atwater(vals: dict, carbs: float, fiber: float) -> float:
    """kcal minus 4P + 4C + 9F + 2·fibre (A-18)."""
    return vals["kcal"] - (4 * vals["protein"] + 4 * carbs + 9 * vals["fat"] + FIBER_KCAL * fiber)


def parse_cold_rank(spec: str) -> tuple[dict[str, int], list[str]]:
    """'breakfast:1|snack:3' -> {'breakfast': 1, 'snack': 3}, errors."""
    ranks, errors = {}, []
    for part in [p for p in (spec or "").split("|") if p.strip()]:
        meal, _, n = part.partition(":")
        if meal not in MEALS or not n.isdigit() or int(n) < 1:
            errors.append(f"bad cold_rank '{part}'")
            continue
        ranks[meal] = int(n)
    return ranks, errors


def portion_cell(portions: list[tuple[str, float, bool]]) -> str:
    """A-16: `he:en:grams|…`, main portion first."""
    return "|".join(f"{n}:{UNIT_EN[n]}:{fmt_num(g)}" for n, g, _ in portions)


def build(picks: list[dict], moh: dict, usda: dict) -> tuple[list[dict], list[str], list[str]]:
    rows, errors, flags = [], [], []
    for p in picks:
        pid = p["id"]
        src = moh.get(p["code"]) if p["source"] == "moh" else usda.get(p["code"]) if p["source"] == "usda" else None
        if src is None or src.get("kcal") is None:
            errors.append(f"{pid}: {p['source']} code {p['code']} not found")
            continue
        portions, perr = parse_portions(p["portions"], src["portions"])
        errors.extend(f"{pid}: {e}" for e in perr)
        errors.extend(f"{pid}: portion '{n}' has no English name in UNIT_EN" for n, _, _ in portions if n not in UNIT_EN)
        portions = [x for x in portions if x[0] in UNIT_EN]
        ranks, rerr = parse_cold_rank(p.get("cold_rank", ""))
        errors.extend(f"{pid}: {e}" for e in rerr)
        meals = set(p["meals"].split("|"))
        errors.extend(f"{pid}: cold_rank for '{m}', which is not in its meals" for m in ranks if m not in meals)
        vals = {k: src.get(k) for k in ("kcal", "protein", "carbs", "fat")}
        for k, v in vals.items():
            if v is None:
                flags.append(f"{pid}: {k} missing in source, set to 0")
                vals[k] = 0.0
        fiber = src.get("fiber") or 0.0
        # A-18: carbs without fibre. Most Israeli rows give available carbs, a few (and every USDA row, handled in
        # load_usda) give carbs by difference. Read the source's carbs both ways and keep the reading whose energy
        # 4P + 4C + 9F + 2·fibre is closer to the source's kcal — only when the plain reading is outside the tolerance.
        net = max(vals["carbs"] - fiber, 0.0)
        tol = max(ATWATER_ABS, ATWATER_REL * vals["kcal"])
        off = abs(atwater(vals, vals["carbs"], fiber))
        if p["source"] == "moh" and fiber and off > tol and abs(atwater(vals, net, fiber)) < off:
            notes_carbs = f"{pid}: carbs {fmt_num(vals['carbs'])} read as by difference, {fmt_num(net)} without fibre"
            flags.append(notes_carbs)
            vals["carbs"] = net
        rows.append({
            "id": pid,
            "name_he": p["name_he"],
            "name_en": p["name_en"],
            "aliases": p["aliases"],
            "group": p["group"],
            "meals": p["meals"],
            "kcal": str(round(vals["kcal"])),
            "protein": fmt_num(vals["protein"]),
            "carbs": fmt_num(vals["carbs"]),
            "fat": fmt_num(vals["fat"]),
            "fiber": fmt_num(fiber),
            "portions": portion_cell(portions),
            "source": p["source"],
            "code": p["code"],
            "source_updated": src["updated"],
            "cold_rank": "|".join(f"{m}:{n}" for m, n in sorted(ranks.items(), key=lambda kv: (kv[1], kv[0]))),
            "_portions": portions,
            "_kcal": vals["kcal"],
            "_src_name": src.get("name", ""),
            "_makor": src.get("makor", ""),
        })
    return rows, errors, flags


def validate(picks: list[dict], rows: list[dict]) -> tuple[list[str], list[tuple[str, str]]]:
    errors: list[str] = []
    flagged: list[tuple[str, str]] = []
    if len(picks) > MAX_ROWS:
        errors.append(f"{len(picks)} rows > {MAX_ROWS}")
    for key in ("id", "name_he"):
        seen: dict[str, str] = {}
        for p in picks:
            v = p[key].strip()
            if v in seen:
                errors.append(f"duplicate {key} '{v}'")
            seen[v] = p["id"]
    for p in picks:
        if not re.fullmatch(r"[a-z0-9]+(-[a-z0-9]+)*", p["id"]):
            errors.append(f"{p['id']}: id must be a lowercase slug")
        if p["source"] not in ("moh", "usda"):
            errors.append(f"{p['id']}: source must be moh or usda")
        if p["group"] not in GROUPS:
            errors.append(f"{p['id']}: unknown group '{p['group']}'")
        meals = set(p["meals"].split("|"))
        if not meals or not meals <= MEALS:
            errors.append(f"{p['id']}: bad meals '{p['meals']}'")
        if not p["name_he"].strip() or not p["name_en"].strip():
            errors.append(f"{p['id']}: name_he and name_en are required")
        text = " ".join([p["name_he"], p["name_en"], p["aliases"]]).lower()
        for b in BRANDS:
            if re.search(rf"(^|[\s|,(/-]){re.escape(b.lower())}($|[\s|,)/-])", text):
                errors.append(f"{p['id']}: brand name '{b}' in names/aliases")
    for r in rows:
        if r["_kcal"] > MAX_KCAL:
            errors.append(f"{r['id']}: {r['kcal']} kcal/100 g > {MAX_KCAL}")
        if not r["_portions"]:
            errors.append(f"{r['id']}: no portion")
        for n, g, _ in r["_portions"]:
            if g <= 0:
                errors.append(f"{r['id']}: portion '{n}' is {g} g")
        p, c, f, fib = float(r["protein"]), float(r["carbs"]), float(r["fat"]), float(r["fiber"])
        est = 4 * p + 4 * c + 9 * f + FIBER_KCAL * fib
        diff = abs(r["_kcal"] - est)
        if diff > max(ATWATER_ABS, ATWATER_REL * r["_kcal"]):
            errors.append(f"{r['id']}: {r['kcal']} kcal/100 g vs {round(est)} from 4P+4C+9F+2·fibre (A-18 tolerance)")
    for m in sorted(MEALS):
        seen_rank: dict[int, str] = {}
        for r in rows:
            for part in [x for x in r["cold_rank"].split("|") if x]:
                meal, n = part.split(":")
                if meal == m:
                    if int(n) in seen_rank:
                        errors.append(f"{r['id']}: cold_rank {m}:{n} also used by {seen_rank[int(n)]}")
                    seen_rank[int(n)] = r["id"]
    return errors, flagged


def check_ids(rows: list[dict]) -> list[str]:
    """A-5: bank ids are append-only and never reused. ids.txt lists every id ever shipped, in order; a line `-id`
    retires one (it may never come back). New ids are appended here, never removed."""
    lines = [ln.strip() for ln in IDS.read_text(encoding="utf-8").splitlines()] if IDS.exists() else []
    lines = [ln for ln in lines if ln and not ln.startswith("#")]
    known = [ln for ln in lines if not ln.startswith("-")]
    retired = {ln[1:] for ln in lines if ln.startswith("-")}
    errors = [f"{r['id']}: retired in ids.txt, never reuse an id" for r in rows if r["id"] in retired]
    if errors:
        return errors
    new = [r["id"] for r in rows if r["id"] not in set(known)]
    if new:
        with IDS.open("a", encoding="utf-8") as out:
            if not IDS.exists() or IDS.stat().st_size == 0:
                out.write("# Kalil food bank ids (006 A-5): append-only. Never edit or remove a line;\n"
                          "# retire an id by appending '-<id>'. Checked by the buildSrc generator.\n")
            out.writelines(f"{i}\n" for i in new)
    return []


# --------------------------------------------------------------------------- output

def write_bank(rows: list[dict]) -> int:
    buf = io.StringIO()
    w = csv.DictWriter(buf, fieldnames=BANK_COLUMNS, extrasaction="ignore", lineterminator="\n")
    w.writeheader()
    w.writerows(rows)
    data = buf.getvalue().encode("utf-8")
    BANK.write_bytes(data)
    return len(data)


def source_label(r: dict) -> str:
    if r["source"] == "usda":
        return "USDA"
    # makor 2/3 = a manufacturer's product; used only where the database has no generic row
    # for a standard Israeli product (milk 3%, cottage 5% ...). The display name stays generic.
    return "משרד הבריאות (מוצר מייצג)" if r["_makor"] in ("2", "3") else "משרד הבריאות"


def write_review(rows: list[dict], flagged: list[tuple[str, str]]) -> None:
    by_id = {r["id"]: r for r in rows}
    used_usda = any(r["source"] == "usda" for r in rows)
    lines = [
        "# בנק המזונות ההתחלתי — טבלה לאישור",
        "",
        "זו רשימת המזונות שיגיעו עם קליל לפני שיש היסטוריה משלך. היא נוצרה אוטומטית מתוך",
        "`picks.csv` (אל תערוך את הקובץ הזה ביד).",
        "",
        "**מה לבדוק:**",
        "- שהשם מוכר לך ונשמע כמו שאתה קורא למזון.",
        "- שהמנה העיקרית הגיונית (למשל \"יחידה בינונית\" של תפוח).",
        "- שהקלוריות למנה נראות סבירות.",
        "- שאין מזון שחסר לך ביום-יום, ושאין מזון מיותר.",
        "",
        "**איך לבקש שינוי:** כתוב לי בצ׳אט את השם ומה לשנות — \"להוסיף: …\", \"להוריד: …\",",
        "\"לשנות שם: … ל…\", \"מנה עיקרית: …\". אני מעדכן את `picks.csv` ומריץ את הסקריפט מחדש.",
        "",
        "\"מוצר מייצג\" = במאגר אין שורה כללית, אז הערכים לקוחים ממוצר נפוץ אחד; השם בקליל נשאר כללי.",
        "✎ = משקל מנה שנקבע ידנית (אין לו מידה במאגר), למשל \"חופן\" של אגוזים = 28 ג׳.",
        "",
        "מקור: מאגר התזונה הלאומי, משרד הבריאות (data.gov.il)"
        + (" · USDA FoodData Central" if used_usda else ""),
        "",
        f"סה״כ {len(rows)} מזונות.",
        "",
    ]
    for g in GROUPS:
        grp = [r for r in rows if r["group"] == g]
        lines += [f"## {GROUP_HE[g]} ({len(grp)})", "",
                  "| שם | מנה עיקרית | קק״ל למנה | קק״ל ל-100 ג׳ | מקור |", "|---|---|---|---|---|"]
        for r in grp:
            name, grams, manual = r["_portions"][0] if r["_portions"] else ("—", 0, False)
            per = round(r["_kcal"] * grams / 100)
            mark = " ✎" if manual else ""
            lines.append(f"| {r['name_he']} | {name} ({fmt_num(grams)} ג׳){mark} | {per} | {r['kcal']} | {source_label(r)} |")
        lines.append("")
    lines += ["## לבדיקה", ""]
    if flagged:
        lines += ["קלוריות שלא מתאימות לחישוב מהרכיבים (מעל 20% וגם מעל 25 קק״ל). בדרך כלל זה סיבים,",
                  "אלכוהול או עיגול במאגר — אבל כדאי להעיף מבט.", "",
                  "| שם | פירוט |", "|---|---|"]
        lines += [f"| {by_id[i]['name_he']} | {why} |" for i, why in flagged]
    else:
        lines.append("אין שורות לבדיקה.")
    lines.append("")
    REVIEW.write_text("\n".join(lines), encoding="utf-8")


# --------------------------------------------------------------------------- main

def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--offline", action="store_true", help="use the cache only; never touch the network")
    ap.add_argument("--refresh", action="store_true", help="re-download the sources even if cached")
    args = ap.parse_args()

    if args.offline:
        missing = [n for n in ("moh_foods.csv", "moh_units.csv", "moh_unit_grams.csv", "meta.json", "sr_legacy.zip")
                   if not (CACHE / n).exists()]
        if missing:
            print(f"--offline: cache is missing {', '.join(missing)} in {CACHE}", file=sys.stderr)
            return 2
    else:
        download(args.refresh)

    picks = read_csv(PICKS)
    bad_cols = [c for c in PICK_COLUMNS if c not in (picks[0].keys() if picks else [])]
    if bad_cols:
        print(f"picks.csv is missing columns: {bad_cols}", file=sys.stderr)
        return 2
    picks = [{k: (p.get(k) or "").strip() for k in PICK_COLUMNS + PICK_OPTIONAL} for p in picks]

    moh, _ = load_moh()
    usda = load_usda({p["code"] for p in picks if p["source"] == "usda"})
    rows, build_errors, notes = build(picks, moh, usda)
    errors, flagged = validate(picks, rows)
    errors = build_errors + errors

    size = 0
    if not errors:
        errors = check_ids(rows)
    if not errors:
        size = write_bank(rows)
        if size > MAX_BANK_BYTES:
            errors.append(f"bank.csv is {size} bytes > {MAX_BANK_BYTES}")
    if not errors:
        write_review(rows, flagged)

    counts = {g: sum(1 for r in rows if r["group"] == g) for g in GROUPS}
    print("\nFood bank summary")
    print(f"  rows: {len(rows)} / picks: {len(picks)} (max {MAX_ROWS})")
    for g in GROUPS:
        print(f"  {g:14s} {counts[g]}")
    print(f"  sources: moh {sum(r['source'] == 'moh' for r in rows)}, usda {sum(r['source'] == 'usda' for r in rows)}")
    if size:
        print(f"  bank.csv: {size} bytes (max {MAX_BANK_BYTES})")
    print(f"  kcal vs 4P+4C+9F flagged: {len(flagged)}")
    for i, why in flagged:
        print(f"    - {i}: {why}")
    for n in notes:
        print(f"  note: {n}")
    if errors:
        print(f"\n{len(errors)} error(s); REVIEW.md not written:", file=sys.stderr)
        for e in errors:
            print(f"  - {e}", file=sys.stderr)
        return 1
    print("  validation: OK (kcal ≤ 900, kcal vs macros (A-18), unique ids and Hebrew names, he+en portions,"
          " portions > 0 g, ≥ 1 portion, no brands, cold ranks, ids.txt, size)")
    print(f"\nWrote {BANK.relative_to(ROOT)} and {REVIEW.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
