#!/usr/bin/env python3
"""T641 (013, plan §1, A-29, A-31): export the approved Kalil bubble art into the app's resources.

Inputs (never edited — re-export from them only; D-99):
  docs/brand/bubble/chatgpt/icon-foreground.png   1024², adaptive foreground (108 dp canvas)
  docs/brand/bubble/chatgpt/icon-foreground-blink.png   1024², the same with closed eyes (T644 cold-start blink)
  docs/brand/bubble/chatgpt/icon-background.png   1024², ink gradient #1E5A4A → #0F3B30
  docs/brand/bubble/chatgpt/icon-monochrome.png   1024², black + alpha (themed icon)
  docs/brand/bubble/chatgpt/ic-stat.png           1024², white + alpha (notification glyph)
  docs/brand/bubble/chatgpt/moods/draft_{01,02,03,06,08,09,10,12}.png      1254²
  docs/brand/bubble/chatgpt/companions/{14,16,18,19,20,21,22,23,24,26,27,28,29,31}.png   1024²
  Not exported (A-29): companions/25.png (REMINDERS, not placed), companions/30.png (the suitcase; BREAK uses the
  SLEEPY art, A-21), moods/draft_05.png and draft_07.png.

Outputs (committed; android/app/src/…):
  main/res/mipmap-<density>/ic_launcher_{foreground,background,monochrome}.webp   108 dp, WebP lossless
  main/res/mipmap-<density>/ic_launcher_foreground_blink.webp   108 dp, lossless: the blink frame of the cold-start
                                                            overlay (T644, FR-B03, A-14), same scale as the foreground
  debug/res/mipmap-<density>/ic_launcher_background.webp   the alpha's slate gradient #56645F → #3E4C47 (D-65 slate)
  main/res/drawable-<density>/ic_stat_{kalil,plain}.webp   24 dp, white + alpha, WebP lossless; "plain" = face holes
                                                            filled (alpha flood fill from outside; P13, A-31)
  main/res/drawable-nodpi/bubble_<kind>.webp               480 px (LARGE 160 dp × 3), WebP q90 + lossless alpha;
                                                            moods scaled by 0.94 around the centre
  scripts/export_bubble.lock.json                          SHA-256 of every input and output (checked by
                                                            app/src/test/…/brand/T641BubbleAssetsTest.kt)

Usage (from anywhere; Pillow with WebP):
  python3 android/scripts/export_bubble.py           write the outputs + the lock file, print the size budget
  python3 android/scripts/export_bubble.py --check   re-export into a temp dir and fail if any committed file differs
The script fails if the outputs exceed the 1.5 MB budget (SC-B5).
"""
from __future__ import annotations

import hashlib
import io
import json
import pathlib
import sys
from collections import deque

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
SRC = ROOT / "docs/brand/bubble/chatgpt"
APP = ROOT / "android/app/src"
LOCK = ROOT / "android/scripts/export_bubble.lock.json"
BUDGET_BYTES = 1_500_000  # SC-B5: the APK grows by ≤ 1.5 MB

DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
LAUNCHER_DP = 108
STAT_DP = 24
BUBBLE_PX = 480  # LARGE 160 dp × 3; SMALL/MEDIUM downscale at runtime from the same file
MOOD_SCALE = 0.94  # the mood drafts sit 6 % over the safe radius (plan §1)
BUBBLE_QUALITY = 90

# plan §2 as amended: A-21 (BREAK = the SLEEPY art, so it reuses bubble_sleepy), A-29 (REMINDERS not placed).
MOODS = {
    "welcome": "moods/draft_02.png",
    "morning": "moods/draft_03.png",
    "nice_job": "moods/draft_01.png",
    "nudge": "moods/draft_08.png",
    "oops": "moods/draft_06.png",
    "closed": "moods/draft_09.png",
    "glow": "moods/draft_10.png",
    "sleepy": "moods/draft_12.png",
}
COMPANIONS = {
    "thinking": "companions/14.png",
    "safe": "companions/16.png",
    "food": "companions/18.png",
    "water": "companions/19.png",
    "weight": "companions/20.png",
    "movement": "companions/21.png",
    "progress": "companions/22.png",
    "fasting": "companions/23.png",
    "photo": "companions/24.png",
    "backup": "companions/26.png",
    "watch": "companions/27.png",
    "craving": "companions/28.png",
    "sick_day": "companions/29.png",
    "settings": "companions/31.png",
}

# The alpha (debug) launcher background: the same gradient, desaturated to slate (plan §1, D-65 slate #3E4C47).
INK_TOP, INK_BOTTOM = (0x1E, 0x5A, 0x4A), (0x0F, 0x3B, 0x30)
SLATE_TOP, SLATE_BOTTOM = (0x56, 0x64, 0x5F), (0x3E, 0x4C, 0x47)


def load(rel: str) -> Image.Image:
    return Image.open(SRC / rel).convert("RGBA")


def webp_lossless(img: Image.Image) -> bytes:
    buf = io.BytesIO()
    img.save(buf, "WEBP", lossless=True, quality=100, method=6, exact=False)
    return buf.getvalue()


def webp_lossy(img: Image.Image) -> bytes:
    buf = io.BytesIO()
    img.save(buf, "WEBP", quality=BUBBLE_QUALITY, alpha_quality=100, method=6, exact=False)
    return buf.getvalue()


def resized(img: Image.Image, px: int) -> Image.Image:
    return img.resize((px, px), Image.Resampling.LANCZOS)  # Pillow resamples RGBA premultiplied


def white_alpha(img: Image.Image) -> Image.Image:
    out = Image.new("RGBA", img.size, (255, 255, 255, 0))
    out.putalpha(img.getchannel("A"))
    return out


def fill_holes(img: Image.Image) -> Image.Image:
    """The plain glyph: every transparent pixel not reachable from the border (the eyes, the smile) becomes opaque."""
    alpha = img.getchannel("A")
    w, h = alpha.size
    a = alpha.load()
    outside = bytearray(w * h)
    queue = deque((x, y) for x in range(w) for y in (0, h - 1))
    queue.extend((x, y) for y in range(h) for x in (0, w - 1))
    while queue:
        x, y = queue.popleft()
        i = y * w + x
        if outside[i] or a[x, y] >= 128:
            continue
        outside[i] = 1
        for nx, ny in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
            if 0 <= nx < w and 0 <= ny < h and not outside[ny * w + nx]:
                queue.append((nx, ny))
    filled = Image.new("L", alpha.size)
    filled.putdata([a[i % w, i // w] if outside[i] else 255 for i in range(w * h)])
    out = Image.new("RGBA", img.size, (255, 255, 255, 0))
    out.putalpha(filled)
    return out


def slate(img: Image.Image) -> Image.Image:
    """Map each pixel's place on the ink gradient (by its green channel) onto the slate gradient."""
    span = INK_TOP[1] - INK_BOTTOM[1]
    green = img.convert("RGBA").getchannel("G")

    def lut(c: int) -> list[int]:
        t = [min(1.0, max(0.0, (g - INK_BOTTOM[1]) / span)) for g in range(256)]
        return [round(SLATE_BOTTOM[c] + (SLATE_TOP[c] - SLATE_BOTTOM[c]) * v) for v in t]

    channels = [green.point(lut(c)) for c in range(3)]
    return Image.merge("RGBA", (*channels, Image.new("L", img.size, 255)))


def mood(img: Image.Image) -> Image.Image:
    inner = round(BUBBLE_PX * MOOD_SCALE)
    canvas = Image.new("RGBA", (BUBBLE_PX, BUBBLE_PX), (0, 0, 0, 0))
    off = (BUBBLE_PX - inner) // 2
    canvas.alpha_composite(resized(img, inner), (off, off))
    return canvas


def render() -> dict[str, bytes]:
    """Every output, keyed by its path under android/app/src."""
    out: dict[str, bytes] = {}
    fg, bg, mono = load("icon-foreground.png"), load("icon-background.png"), load("icon-monochrome.png")
    blink = load("icon-foreground-blink.png")
    stat = load("ic-stat.png")
    mono_white, stat_white, plain = white_alpha(mono), white_alpha(stat), fill_holes(white_alpha(stat))
    bg_slate = slate(bg)
    for d, k in DENSITIES.items():
        lp = round(LAUNCHER_DP * k)
        out[f"main/res/mipmap-{d}/ic_launcher_foreground.webp"] = webp_lossless(resized(fg, lp))
        out[f"main/res/mipmap-{d}/ic_launcher_foreground_blink.webp"] = webp_lossless(resized(blink, lp))
        out[f"main/res/mipmap-{d}/ic_launcher_background.webp"] = webp_lossless(resized(bg, lp))
        out[f"main/res/mipmap-{d}/ic_launcher_monochrome.webp"] = webp_lossless(resized(mono_white, lp))
        out[f"debug/res/mipmap-{d}/ic_launcher_background.webp"] = webp_lossless(resized(bg_slate, lp))
        sp = round(STAT_DP * k)
        out[f"main/res/drawable-{d}/ic_stat_kalil.webp"] = webp_lossless(white_alpha(resized(stat_white, sp)))
        out[f"main/res/drawable-{d}/ic_stat_plain.webp"] = webp_lossless(white_alpha(resized(plain, sp)))
    for kind, rel in MOODS.items():
        out[f"main/res/drawable-nodpi/bubble_{kind}.webp"] = webp_lossy(mood(load(rel)))
    for kind, rel in COMPANIONS.items():
        out[f"main/res/drawable-nodpi/bubble_{kind}.webp"] = webp_lossy(resized(load(rel), BUBBLE_PX))
    return out


def inputs() -> list[str]:
    fixed = ["icon-foreground.png", "icon-foreground-blink.png", "icon-background.png", "icon-monochrome.png"]
    fixed.append("ic-stat.png")
    return fixed + list(MOODS.values()) + list(COMPANIONS.values())


def sha(b: bytes) -> str:
    return hashlib.sha256(b).hexdigest()


def lock(out: dict[str, bytes]) -> str:
    data = {
        "generator": "android/scripts/export_bubble.py (T641, T644)",
        "inputs": {f"docs/brand/bubble/chatgpt/{r}": sha((SRC / r).read_bytes()) for r in inputs()},
        "outputs": {f"android/app/src/{p}": {"bytes": len(b), "sha256": sha(b)} for p, b in sorted(out.items())},
        "total_bytes": sum(len(b) for b in out.values()),
    }
    return json.dumps(data, indent=1, ensure_ascii=False) + "\n"


def main() -> int:
    out = render()
    total = sum(len(b) for b in out.values())
    if "--check" in sys.argv:
        bad = [p for p, b in out.items() if not (APP / p).is_file() or (APP / p).read_bytes() != b]
        if not LOCK.is_file() or LOCK.read_text(encoding="utf-8") != lock(out):
            bad.append(str(LOCK.relative_to(ROOT)))
        for p in bad:
            print(f"differs from the script output: {p}")
        print(f"{len(out)} files, {total:,} bytes; {'OK' if not bad else f'{len(bad)} differ'}")
        return 1 if bad else 0
    for p, b in out.items():
        (APP / p).parent.mkdir(parents=True, exist_ok=True)
        (APP / p).write_bytes(b)
    LOCK.write_text(lock(out), encoding="utf-8")
    groups: dict[str, int] = {}
    for p, b in out.items():
        key = "bubbles" if "/bubble_" in p else "launcher" if "ic_launcher" in p else "notification"
        groups[key] = groups.get(key, 0) + len(b)
    for k, v in sorted(groups.items()):
        print(f"{k:13} {v:>9,} bytes")
    print(f"{'total':13} {total:>9,} bytes of {BUDGET_BYTES:,} ({len(out)} files)")
    if total > BUDGET_BYTES:
        print("over the SC-B5 budget", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
