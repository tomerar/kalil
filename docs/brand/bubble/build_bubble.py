#!/usr/bin/env python3
"""Kalil bubble (1.9.3 brand, owner-approved concept B1). Generates every SVG from the
construction sheet proportions (all relative to the bubble diameter D). Edit numbers here, never the SVGs."""
import math, pathlib
OUT = pathlib.Path(__file__).parent
INK, CREAM_BG, MINT, BUBBLE, HL, GLOW = "#0F3B30", "#F4EFE3", "#9BE3C3", "#F4E2C4", "#FFFBF2", "#FFF2B8"
# construction sheet (fractions of D)
EYE_D, EYE_SP, EYE_Y = .12, .36, .48
SMILE_W, SMILE_T, SMILE_Y = .20, .06, .56
HL_W, HL_H, HL_OFF = .28, .18, .10
GAP, SH_W, SH_H, SH_OP = .12, .52, .12, .14

def f(v): return f"{v:.2f}".rstrip("0").rstrip(".")

def face(cx, cy, D, mood, col=INK):
    top = cy - D / 2
    ey = top + EYE_Y * D; er = EYE_D * D / 2; dx = EYE_SP * D / 2; t = SMILE_T * D
    sy = top + SMILE_Y * D; sw = SMILE_W * D / 2
    L, R = cx - dx, cx + dx
    dot = lambda x, y, r=er: f'<circle cx="{f(x)}" cy="{f(y)}" r="{f(r)}" fill="{col}"/>'
    arc = lambda x, y, w, h, up=True: (f'<path d="M{f(x-w)} {f(y)} Q{f(x)} {f(y-h if up else y+h)} {f(x+w)} {f(y)}" '
                                       f'fill="none" stroke="{col}" stroke-width="{f(t)}" stroke-linecap="round"/>')
    smile = arc(cx, sy, sw, sw * .9, up=False)
    happy_eyes = arc(L, ey + er * .4, er * 1.3, er * 1.6) + arc(R, ey + er * .4, er * 1.3, er * 1.6)
    closed = arc(L, ey, er * 1.3, er * 1.2, up=False) + arc(R, ey, er * 1.3, er * 1.2, up=False)
    eyes = dot(L, ey) + dot(R, ey)
    if mood == "hello": return eyes + smile
    if mood == "logging": return happy_eyes + arc(cx, sy, sw * .8, sw * .7, up=False)
    if mood == "nicejob":
        return happy_eyes + f'<path d="M{f(cx-sw)} {f(sy-t*.4)} Q{f(cx)} {f(sy-t*.4)} {f(cx+sw)} {f(sy-t*.4)} Q{f(cx)} {f(sy+sw*2.2)} {f(cx-sw)} {f(sy-t*.4)}Z" fill="{col}"/>'
    if mood == "nudge": return eyes + dot(cx, sy + t * .3, er * .55)
    if mood == "empty": return dot(L, ey, er * .8) + dot(R, ey, er * .8)
    if mood == "closed": return closed + arc(cx, sy, sw * .8, sw * .7, up=False)
    if mood == "glow": return happy_eyes + smile
    if mood == "sleep": return closed + dot(cx, sy + t * .2, er * .35)
    if mood == "welcome": return happy_eyes + smile
    if mood == "thinking": return dot(L + er * .4, ey - er * .6) + dot(R + er * .4, ey - er * .6) + arc(cx + sw * .3, sy, sw * .6, 0.01)
    if mood == "oops": return eyes + f'<ellipse cx="{f(cx)}" cy="{f(sy+t*.4)}" rx="{f(er*.75)}" ry="{f(er*.9)}" fill="{col}"/>'
    if mood == "safe": return closed + smile
    return ""

def bubble(cx, cy, D, mood="hello", shadow=True, highlight=True, glow=False):
    s = []
    if glow:
        s.append(f'<circle cx="{f(cx)}" cy="{f(cy)}" r="{f(D*.72)}" fill="{GLOW}" opacity=".55"/>')
        s.append(f'<circle cx="{f(cx)}" cy="{f(cy)}" r="{f(D*.6)}" fill="{GLOW}" opacity=".6"/>')
    if shadow:
        shy = cy + D / 2 + GAP * D + SH_H * D / 2
        s.append(f'<ellipse cx="{f(cx)}" cy="{f(shy)}" rx="{f(SH_W*D/2)}" ry="{f(SH_H*D/2)}" fill="{INK}" opacity="{SH_OP}"/>')
    s.append(f'<circle cx="{f(cx)}" cy="{f(cy)}" r="{f(D/2)}" fill="{BUBBLE}"/>')
    if highlight:
        hx = cx - D / 2 + HL_OFF * D + HL_W * D / 2; hy = cy - D / 2 + HL_OFF * D + HL_H * D / 2 + D * .04
        s.append(f'<ellipse cx="{f(hx)}" cy="{f(hy)}" rx="{f(HL_W*D/2)}" ry="{f(HL_H*D/2)}" fill="{HL}" transform="rotate(-32 {f(hx)} {f(hy)})"/>')
    s.append(face(cx, cy, D, mood))
    return "".join(s)

def block(D):  # bubble + gap + shadow, centred on the 108 canvas
    h = D * (1 + GAP + SH_H); top = 54 - h / 2
    return top + D / 2

D_ICON = 46
CY = block(D_ICON)

def svg(body, vb="0 0 108 108", w=108, h=108):
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{vb}" width="{w}" height="{h}">{body}</svg>\n'

def write(name, body, **k): (OUT / name).write_text(svg(body, **k))

# adaptive icon: background + foreground layers, full icon, monochrome, dark
write("icon-background.svg", f'<rect width="108" height="108" fill="{INK}"/>')
write("icon-foreground.svg", bubble(54, CY, D_ICON, "hello"))
write("icon-full.svg", f'<rect width="108" height="108" rx="24" fill="{INK}"/>' + bubble(54, CY, D_ICON, "hello"))
write("icon-dark.svg", f'<rect width="108" height="108" rx="24" fill="#0A1C17"/>' + bubble(54, CY, D_ICON, "hello"))
# monochrome: one colour, the face cut out (themed icons tint it)
top = CY - D_ICON / 2
mono = (f'<mask id="mk"><rect width="108" height="108" fill="#fff"/>{face(54, CY, D_ICON, "hello", "#000")}</mask>'
        f'<circle cx="54" cy="{f(CY)}" r="{f(D_ICON/2)}" fill="#000" mask="url(#mk)"/>'
        f'<ellipse cx="54" cy="{f(CY + D_ICON/2 + GAP*D_ICON + SH_H*D_ICON/2)}" rx="{f(SH_W*D_ICON/2)}" ry="{f(SH_H*D_ICON/2)}" fill="#000" opacity=".5"/>')
write("icon-monochrome.svg", mono)
# notification / status-bar glyph: 24 viewBox, white, no shadow
Dn = 20
write("ic-stat.svg", f'<mask id="mk"><rect width="24" height="24" fill="#fff"/>{face(12, 12, Dn, "hello", "#000")}</mask>'
      f'<circle cx="12" cy="12" r="{Dn/2}" fill="#fff" mask="url(#mk)"/>', vb="0 0 24 24", w=24, h=24)
# moods
MOODS = ["hello", "logging", "nicejob", "nudge", "empty", "closed", "glow", "sleep", "welcome", "thinking", "oops", "safe"]
for m in MOODS:
    write(f"mood-{m}.svg", bubble(54, 50, 56, m, glow=(m == "glow")))
# splash (Android 12+: icon with background, 240dp, content inside a 160dp circle)
write("splash-icon.svg", bubble(54, CY, D_ICON, "hello"))
print("ok", len(list(OUT.glob('*.svg'))), "svgs; icon bubble D =", D_ICON, "centre y =", round(CY, 2))
