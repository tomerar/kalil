# Kalil brand mark (D-65, 2026-11-12) — retired in 1.9.3

**Archived (013 T649, D-99):** the Kalil bubble replaced this mark (`docs/brand/bubble/`, design-system §Q). These
files are kept for history only; no app resource uses them.

![preview](kalil-mark-preview.png)

**The mark.** Six rounded aperture blades, alternating cream and mint, around a coral centre, on brand green. It reads
as a camera aperture, i.e. "snap your food", which is Kalil's core action (D-52, D-60). The owner chose it from five
generator concepts (`concept-generator.png` is the one he picked). The architect redrew it as clean geometry because the
generator's blades were uneven and spilled out of Android's safe zone.

| Element | Value |
|---|---|
| Background | brand green `#2F8F6B` (`kalil_launcher_background`); alpha builds use slate `#3E4C47` (`src/debug/res`) |
| Blades | cream `#F6F9F7` and mint `#BFE8D2`, alternating; 6 blades, 60° apart, first blade at the top |
| Centre | coral `#E8875A`, radius 8 on the 108 canvas (the same warm accent as the calorie ring) |
| Geometry | 108×108 adaptive canvas, mark radius 31.5 (inside the 66 dp safe circle, radius 33), blade lines tangent to r = 10.5, gap 1.9, corner radius 1.7 |
| Monochrome | same shapes, one colour (Android 13+ themed icons tint it) |
| Status bar / QS tile | same mark scaled to 22/24 dp, white (`ic_stat_kalil`) |

**Rules**
- One mark everywhere: launcher, themed icon, notifications, the water tile. No second symbol (the old leaf is retired).
- No text in the icon. Never add a gradient, shadow or 3D effect.
- The daily app (beta, later release) is called "קליל" / "Kalil" on the home screen. Alpha and benchmark builds are
  "קליל (אלפא)" with the slate background, so two installed copies are never confused (manifest placeholder `appLabel`).
- To change the mark, edit `build_mark.py`, re-run it, and copy the three XML files. Never hand-edit the path data.

**Files:** `kalil-mark.svg` (master, 108 viewBox), `kalil-mark-preview.png`, `build_mark.py` (generator),
`concept-generator.png` (the original concept).
