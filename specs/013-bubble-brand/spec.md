# Spec: the Kalil bubble — one look, everywhere (013) → v1.9.3

**Status:** Draft — concept approved by the owner (B1, 2026-12-05); open points below are assumed (recommended
option) until the owner confirms. Build only after 1.9.2 ships. Visual only: **no schema, backup, calculation or flow
change.** Assets: `docs/brand/bubble/` (README + generator + SVGs).

## Why
The owner: the name and the picture bother him most, and the app looks less professional than it now works.
Research 2026-12-05: the category is all apples, leaves, flames, green/orange and cute AI names; new non-judgmental
brands move to characters (Yazio's Yeti, Reset). Kalil keeps its name (it *is* the goal) and gets an ownable mark.

## Principle P16 — calm brand, colourful data
The brand uses ink green, cream and mint only. Every other colour belongs to data (calories, macros, water, fasting,
movement) and stays as it is (design-system Part A). The bubble is a companion, never a judge.

## Functional requirements
- **FR-B01 Launcher icon:** adaptive icon from `icon-background.svg` + `icon-foreground.svg`, `<monochrome>` from
  `icon-monochrome.svg` (Android 13+ themed icons). Converted to vector drawables (no PNG). Alpha builds keep a
  distinct background (slate, as D-65) and the label „קליל (אלפא)“.
- **FR-B02 Notification + QS tile + widget glyph:** `ic-stat.svg` (24 dp, white, alpha only) replaces `ic_stat_kalil`.
- **FR-B03 Splash (Android 12+ SplashScreen API):** ink background, `splash-icon.svg`; an AnimatedVectorDrawable
  ≤ 1,000 ms: the bubble rises off its shadow, one small bounce, one blink. Reduce-motion → static.
- **FR-B04 Bubble component:** one Compose `KalilBubble(mood, size)` drawing the moods from the same numbers as
  `build_bubble.py` (a `:core`-free UI constant table; a test compares it with the README table). Idle float
  (±2 % D, 3 s), night glow pulse (after 21:00), blink every ~6 s; all off under reduce-motion; never animates when
  off-screen.
- **FR-B05 Where the bubble appears:** empty states (Food, Weight, Changes, Progress first week), the close-day
  confirmation (`closed`), „יפה מאוד“ moments that already exist (`nicejob`), first run (`welcome`), loading of the
  Claude import (`thinking`), errors and the corrupt-data/restore screens (`oops`, `safe`), home at night (`glow`,
  small, corner). **Never:** next to a calorie or weight number, on medication screens (P13), two on one screen, any
  sad/angry face. Each placement replaces an existing icon or illustration — no new screen, no new message.
- **FR-B06 Colour tokens:** theme „קליל“ (default) seed becomes ink `#0F3B30` with cream surface `#F4EFE3` and mint
  accent `#9BE3C3`; dark surface `#0B1714`. Contrast AA checked for every role; data colours unchanged (their
  separation test must stay green). Forest/Ocean/Sunset/Mono themes unchanged.
- **FR-B07 Wordmark:** „קליל“ / "Kalil" set in Rubik ExtraBold (already bundled) — About screen, first run, PDF
  visit summary header, README. No new font.
- **FR-B08 Consistency pass:** one audit of every screen against the tokens (buttons, cards, icons, spacing,
  corner radii) → fixes only where a screen differs from design-system §P; screenshot goldens updated.
- **FR-B09 Retire D-65:** the aperture mark files move to `docs/brand/archive/`; nothing in the app references them.
- **FR-B10 What's new:** one line in the update card: „לקליל יש פנים חדשות. כל השאר נשאר כמו שהיה.“

## Out (ponytail)
Play Store graphics (Kalil ships on GitHub, D-92) · Lottie or any animation library (Compose + AVD only) · a
mascot name · new illustrations beyond the bubble's moods · renaming the app, the package or the repo.

## Success criteria
- SC-B1 Icon readable at 48 dp and 24 dp; themed icon works on Android 13+.
- SC-B2 With reduce-motion on, nothing moves.
- SC-B3 No bubble within 48 dp of a calorie/weight number (screenshot check list).
- SC-B4 All screenshot goldens regenerated; contrast tests green in light/dark for all themes.

## Clarifications
### 2026-12-05 (owner)
- Keep the name Kalil; tagline „קליל. ושבע.“; concept B1 (face + lifted bubble) from ChatGPT Image; redraw as vectors.
### Assumed, to confirm (asked 2026-12-05, not answered yet)
1. The default theme's primary moves to the brand ink green (recommended) — alternative: keep `#2F8F6B`.
2. The bubble has no name of its own (recommended).
3. Everything ships together in 1.9.3 (recommended) — not the icon early in 1.9.2.
