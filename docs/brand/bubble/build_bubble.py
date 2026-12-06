#!/usr/bin/env python3
"""Kalil bubble v2 (1.9.3 brand, owner concept B1). Soft depth to match the approved ChatGPT look:
radial-gradient body, soft shine, small cute features, a glowing shadow. Every value is a fraction of the
bubble diameter D. Edit here and re-run; never hand-edit the SVGs. VectorDrawable supports these gradients (API 24+)."""
import pathlib
OUT = pathlib.Path(__file__).parent
INK, INK_DEEP, INK_TOP, MINT = "#0F3B30", "#0A2F25", "#17614A", "#9BE3C3"
BODY = ("#FFFBF3", "#F7E5C4", "#DDBB88")   # light → mid → rim
FACE, GLOW = "#0F3B30", "#FFF0B0"
EYE_D, EYE_SP, EYE_Y = .125, .36, .47
MOUTH_W, MOUTH_Y = .13, .575
GAP, SH_W, SH_H = .13, .62, .13

def f(v): return f"{v:.2f}".rstrip("0").rstrip(".")
uid = [0]
def nid(p): uid[0] += 1; return f"{p}{uid[0]}"

def defs_body(gid):
    return (f'<radialGradient id="{gid}" cx="40%" cy="34%" r="70%">'
            f'<stop offset="0" stop-color="{BODY[0]}"/><stop offset=".55" stop-color="{BODY[1]}"/>'
            f'<stop offset="1" stop-color="{BODY[2]}"/></radialGradient>')

def face(cx, cy, D, mood, col=FACE):
    top = cy - D / 2; ey = top + EYE_Y * D; er = EYE_D * D / 2; dx = EYE_SP * D / 2
    my = top + MOUTH_Y * D; mw = MOUTH_W * D / 2; t = D * .045
    L, R = cx - dx, cx + dx
    dot = lambda x, y, r=er: f'<ellipse cx="{f(x)}" cy="{f(y)}" rx="{f(r)}" ry="{f(r*1.08)}" fill="{col}"/>'
    arc = lambda x, y, w, h, up=True, sw=t: (f'<path d="M{f(x-w)} {f(y)} Q{f(x)} {f(y-h if up else y+h)} {f(x+w)} {f(y)}" '
                                             f'fill="none" stroke="{col}" stroke-width="{f(sw)}" stroke-linecap="round"/>')
    cute = (f'<path d="M{f(cx-mw)} {f(my)} Q{f(cx)} {f(my+mw*1.5)} {f(cx+mw)} {f(my)} Z" fill="{col}"/>')
    smile = arc(cx, my, mw, mw * 1.1, up=False)
    happy = arc(L, ey + er * .5, er * 1.25, er * 1.7) + arc(R, ey + er * .5, er * 1.25, er * 1.7)
    closed = arc(L, ey, er * 1.25, er * 1.2, up=False) + arc(R, ey, er * 1.25, er * 1.2, up=False)
    eyes = dot(L, ey) + dot(R, ey)
    cheeks = (f'<ellipse cx="{f(L-er*.6)}" cy="{f(my-er*.2)}" rx="{f(er*1.2)}" ry="{f(er*.7)}" fill="#F2A98C" opacity=".35"/>'
              f'<ellipse cx="{f(R+er*.6)}" cy="{f(my-er*.2)}" rx="{f(er*1.2)}" ry="{f(er*.7)}" fill="#F2A98C" opacity=".35"/>')
    return {
        "hello": eyes + cute,
        "logging": happy + smile,
        "nicejob": happy + f'<path d="M{f(cx-mw*1.3)} {f(my-t*.3)} Q{f(cx)} {f(my-t*.3)} {f(cx+mw*1.3)} {f(my-t*.3)} Q{f(cx)} {f(my+mw*2.6)} {f(cx-mw*1.3)} {f(my-t*.3)}Z" fill="{col}"/>' + cheeks,
        "nudge": eyes + dot(cx, my + t * .2, er * .45),
        "empty": dot(L, ey, er * .8) + dot(R, ey, er * .8) + arc(cx, my, mw * .7, 0.01),
        "closed": closed + smile + cheeks,
        "glow": happy + smile,
        "sleep": closed + dot(cx, my + t * .3, er * .3),
        "welcome": happy + cute + cheeks,
        "thinking": dot(L + er * .5, ey - er * .7) + dot(R + er * .5, ey - er * .7) + arc(cx + mw * .4, my, mw * .7, 0.01),
        "oops": eyes + f'<ellipse cx="{f(cx)}" cy="{f(my+t*.4)}" rx="{f(er*.6)}" ry="{f(er*.75)}" fill="{col}"/>',
        "safe": closed + cute + cheeks,
    }[mood]

def bubble(cx, cy, D, mood="hello", on_dark=True, glow=False):
    g, sg, hg, gg = nid("b"), nid("s"), nid("h"), nid("g")
    sh_col = MINT if on_dark else INK
    sh_op = .7 if on_dark else .22
    d = (f'<defs>{defs_body(g)}'
         f'<radialGradient id="{sg}"><stop offset="0" stop-color="{sh_col}" stop-opacity="{sh_op}"/>'
         f'<stop offset="1" stop-color="{sh_col}" stop-opacity="0"/></radialGradient>'
         f'<radialGradient id="{hg}"><stop offset="0" stop-color="#FFFFFF" stop-opacity="1"/><stop offset=".6" stop-color="#FFFFFF" stop-opacity=".85"/>'
         f'<stop offset="1" stop-color="#FFFFFF" stop-opacity="0"/></radialGradient>'
         f'<radialGradient id="{gg}"><stop offset=".45" stop-color="{GLOW}" stop-opacity=".75"/>'
         f'<stop offset="1" stop-color="{GLOW}" stop-opacity="0"/></radialGradient></defs>')
    s = [d]
    if glow: s.append(f'<circle cx="{f(cx)}" cy="{f(cy)}" r="{f(D*.85)}" fill="url(#{gg})"/>')
    shy = cy + D / 2 + GAP * D + SH_H * D / 2
    s.append(f'<ellipse cx="{f(cx)}" cy="{f(shy)}" rx="{f(SH_W*D/2)}" ry="{f(SH_H*D/2)}" fill="url(#{sg})"/>')
    s.append(f'<circle cx="{f(cx)}" cy="{f(cy)}" r="{f(D/2)}" fill="url(#{g})"/>')
    # soft shine (top-left) + small sparkle
    hx, hy = cx - D * .17, cy - D * .22
    s.append(f'<ellipse cx="{f(hx)}" cy="{f(hy)}" rx="{f(D*.22)}" ry="{f(D*.13)}" fill="url(#{hg})" transform="rotate(-28 {f(hx)} {f(hy)})"/>')
    s.append(f'<circle cx="{f(cx+D*.2)}" cy="{f(cy-D*.27)}" r="{f(D*.035)}" fill="#FFFFFF" opacity=".7"/>')
    s.append(face(cx, cy, D, mood))
    return "".join(s)

D_ICON = 56
CY = 54 - D_ICON * (1 + GAP + SH_H) / 2 + D_ICON / 2

def tile(dark=False):
    g = nid("t")
    top, bot = ("#0E2A22", "#06160F") if dark else (INK_TOP, INK_DEEP)
    return (f'<defs><radialGradient id="{g}" cx="50%" cy="25%" r="85%"><stop offset="0" stop-color="{top}"/>'
            f'<stop offset="1" stop-color="{bot}"/></radialGradient></defs>')

def svg(body, vb="0 0 108 108", w=108, h=108):
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{vb}" width="{w}" height="{h}">{body}</svg>\n'
def write(name, body, **k): (OUT / name).write_text(svg(body, **k))

t = tile(); tid = f"t{uid[0]}"
write("icon-background.svg", t + f'<rect width="108" height="108" fill="url(#{tid})"/>')
write("icon-foreground.svg", bubble(54, CY, D_ICON))
t = tile(); tid = f"t{uid[0]}"
write("icon-full.svg", t + f'<rect width="108" height="108" rx="24" fill="url(#{tid})"/>' + bubble(54, CY, D_ICON))
t = tile(True); tid = f"t{uid[0]}"
write("icon-dark.svg", t + f'<rect width="108" height="108" rx="24" fill="url(#{tid})"/>' + bubble(54, CY, D_ICON))
mono = (f'<mask id="mk"><rect width="108" height="108" fill="#fff"/>{face(54, CY, D_ICON, "hello", "#000")}</mask>'
        f'<circle cx="54" cy="{f(CY)}" r="{f(D_ICON/2)}" fill="#000" mask="url(#mk)"/>'
        f'<ellipse cx="54" cy="{f(CY + D_ICON/2 + GAP*D_ICON + SH_H*D_ICON/2)}" rx="{f(SH_W*D_ICON/2.6)}" ry="{f(SH_H*D_ICON/2.6)}" fill="#000" opacity=".45"/>')
write("icon-monochrome.svg", mono)
write("ic-stat.svg", f'<mask id="ms"><rect width="24" height="24" fill="#fff"/>{face(12, 12, 20, "hello", "#000")}</mask>'
      f'<circle cx="12" cy="12" r="10" fill="#fff" mask="url(#ms)"/>', vb="0 0 24 24", w=24, h=24)
for m in ["hello", "logging", "nicejob", "nudge", "empty", "closed", "glow", "sleep", "welcome", "thinking", "oops", "safe"]:
    write(f"mood-{m}.svg", bubble(54, 48, 54, m, on_dark=False, glow=(m == "glow")))
    write(f"mood-{m}-dark.svg", bubble(54, 48, 54, m, on_dark=True, glow=(m == "glow")))
write("splash-icon.svg", bubble(54, CY, D_ICON))
print("ok", len(list(OUT.glob('*.svg'))), "svgs")
