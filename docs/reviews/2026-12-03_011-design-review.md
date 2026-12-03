# Design critique + accessibility review: 011 calm home mockups (v2)

**Date:** 2026-12-03 · **Subject:** [`specs/011-calm-home/mockups.html`](../../specs/011-calm-home/mockups.html) (10 screens,
he/en, light/dark, 100 % and 160 % text), published at https://claude.ai/artifact/2sjZnHQRSYrQGG274SykwJ ·
**Stage:** refinement before owner approval (T600) · **Method:** Anthropic Design plugin skills `design-critique` and
`accessibility-review` (WCAG 2.1 AA), `frontend-design` for the build. Screens were rendered in Chromium and looked at
in all four variants. Contrast was computed from the tokens (WCAG relative luminance).
**Platform basis:** [design-research.md](../../specs/011-calm-home/design-research.md) (Material 3 Expressive,
conflicts C1–C5).

## Design critique

### Overall impression
Home now reads in two seconds: one number, one next step, four equal doors. The Food diary is dense without being
cramped. The change bar names the change in plain words. The biggest problem found was the floating "+" covering a
card's quick action on home. The owner removed the FAB from home (spec › Clarifications, round 3).

### Usability
| Finding | Severity | Recommendation | Status |
|---|---|---|---|
| The FAB on home covered the end-side pill of the card behind it ("+ אימון"; at large text "+ הוסף" on Food). It also duplicated the Food card's "+ הוסף". | 🔴 Critical | No FAB on home; the Food card opens the same add sheet (P11) | **Fixed** (owner decision, FR-H05) |
| The change bar and the meal tray could stack in the add flow (two bars) | 🟡 Moderate | No nav bar in the add flow; the tray carries the last change (C3) | Fixed in v2 |
| The bar offered Undo + Redo + Changes + ✕ (too many) | 🟡 Moderate | Two text actions + ✕ (C2) | Fixed in v2 |
| "Changed since" had no clear action | 🟡 Moderate | One sentence + „פתח לעריכה“ | Fixed in v2 |
| The Food card summary broke "צהריים —" across lines | 🟢 Minor | Keep each "label value" pair unbreakable (NBSP / `nowrap` span) | Fixed in mockup; rule added to §P |
| At 160 % text the hero ring squeezes the number column | 🟢 Minor | From font scale ≥ 1.5 the hero stacks: ring above, figures below | Rule added to §P |

### Visual hierarchy
- **What draws the eye first:** the remaining-calories number, then the ring. Correct: it is the day's one question.
- **Reading flow:** number → next step (tinted brand container) → area cards (one segmented group) → status line →
  footer. The next step is the only tinted block, so it reads as "do this now" without a filled button.
- **Emphasis:** on home, nothing is filled-primary. On Food, the FAB is the only filled-primary element. The change
  bar is tonal, not inverse, so it doesn't read as an alarm or a snackbar.

### Consistency
| Element | Issue | Recommendation |
|---|---|---|
| Lists | Food rows, add-flow rows, More rows and area cards all use the M3 segmented list (24/20 dp outer, 6 dp inner corners) | Keep: one list language app-wide |
| Kcal text | `#C8742A` (data tone) is used for text in places | Text uses the text tone (see Accessibility) |
| Icons | Placeholder SVGs | Material Symbols Rounded, filled when selected, 24 dp |

### What works well
- The whole flow is understandable without the notes. "Delete" asks nothing, because the bar always answers it.
- The highlighted row after Undo shows the result (Apple HIG and NN/g: show what changed).
- RTL is right: arrows mirror, numbers stay LTR, the FAB sits at bottom-left in Hebrew, and the ring stays clockwise.

### Priority recommendations
1. **No FAB on home.** Done, by owner decision.
2. **Fix the contrast items below before building** (T605, T608, T611 acceptance).
3. **Stack the hero at large text** and keep label/value pairs unbreakable (T611).

## Accessibility audit (WCAG 2.1 AA)

**Summary:** 6 issues · Critical 0 · Major 3 · Minor 3. All have a fix recorded in design-system §P; the builder
verifies them in the screenshot and TalkBack checks of T605, T608, T611 and T614.

### Perceivable
| # | Issue | WCAG | Severity | Recommendation |
|---|---|---|---|---|
| 1 | Field, chip and status-line borders use the divider tone (1.43:1 light, 1.76:1 dark). They are the only edge of an input or chip. | 1.4.11 | 🟡 Major | Interactive outlines use `outline` (light `#74827A` 3.8:1, dark `#8C9A92` 6.3:1); `outlineVariant` only for dividers |
| 2 | Calories as **text** in `#C8742A` = 3.31:1 on the surface | 1.4.3 | 🟡 Major | Text tone for calories: light `#A85B17` (4.75:1); dark `#F2A766` stays (9.2:1). `#C8742A` stays for graphics |
| 3 | Protein text `#7A5AF8` = 4.26:1; water text `#2E86DE` = 3.55:1 | 1.4.3 | 🟡 Major | Text tones: protein `#6346E0` (5.7:1), water `#1F63A8` (as in Part A §B) |
| 4 | Ring arc `#C8742A` vs its track `#F3E4D6` = 2.8:1 | 1.4.11 | 🟢 Minor | Lighter light-theme track `#F8EEE5`, or arc `#B5651F`. The number next to the ring carries the meaning too |
| 5 | Placeholder icons have no names in the mockup | 1.1.1 | 🟢 Minor | In Compose: decorative icons `contentDescription = null`; icon buttons named („היסטוריה“, „שינויים“, „סגור הודעה“) |

### Operable
| # | Issue | WCAG | Severity | Recommendation |
|---|---|---|---|---|
| 6 | Deleting depended on a swipe in 1.8 (G-1); the gesture is gone in 1.9 | 2.5.1 | — | Resolved by design: tap → editor „מחק“, long-press selection, and TalkBack custom actions „ערוך“/„מחק“ on every row |
| — | Touch targets | 2.5.5 | ✅ | All controls ≥ 48 dp (pills 40 dp visual inside 48 dp targets) |
| — | No time limits | 2.2.1 | ✅ | The change bar has no timeout (C4, owner decision) |

### Understandable / Robust
| # | Issue | WCAG | Severity | Recommendation |
|---|---|---|---|---|
| 7 | The bar's sentence must be announced once, not the buttons | 4.1.3 | 🟢 Minor | `liveRegion = Polite` on the sentence node only; never Assertive; focus does not move |

### Color contrast check (tokens, light / dark)
| Element | Foreground | Background | Ratio | Required | Pass? |
|---|---|---|---|---|---|
| Body text | `#14201A` / `#E3ECE7` | `#F6F9F7` / `#101513` | 15.8 / 15.3 | 4.5 | ✅ |
| Secondary text | `#4F5F57` / `#A3B5AB` | `#EEF3F0` / `#161D1A` | 6.0 / 8.0 | 4.5 | ✅ |
| Brand text buttons | `#23704F` / `#7DD3AE` | change bar `#E1E9E4` / `#222B27` | 4.9 / 8.2 | 4.5 | ✅ |
| Delete | `#B3261E` / `#F2B8B5` | sheet `#FFFFFF` / `#1B2320` | 6.5 / 9.4 | 4.5 | ✅ |
| FAB / filled | `#FFFFFF` / `#00391F` | `#23704F` / `#7DD3AE` | 6.0 / 7.4 | 4.5 | ✅ |
| Restored row | `#0B3A25` | `#CDEBDC` | 10.0 | 4.5 | ✅ |
| Calories text (fixed) | `#A85B17` / `#F2A766` | surface | 4.75 / 9.2 | 4.5 | ✅ |
| Input/chip outline (fixed) | `#74827A` / `#8C9A92` | surface | 3.8 / 6.3 | 3.0 | ✅ |

### Screen reader (planned announcements)
| Element | Announced as |
|---|---|
| Area card | „אוכל, 560 קילו-קלוריות, בוקר 410, ביניים 150. פותח את אוכל“ + separate button „הוסף“ |
| Hero | „נשארו 1,070 קילו-קלוריות מתוך 2,100. חלבון 62 מתוך 130 גרם“ (progress semantics on the ring) |
| Change bar | „נמחק: יוגורט 3%, 150 קילו-קלוריות, מביניים“ (polite, once) · buttons „בטל“, „שינויים, 6“, „סגור הודעה“ |
| Food row | „יוגורט 3%, 150 גרם, 150 קילו-קלוריות“ · actions „ערוך“, „מחק“ |
| Tray | „צהריים: 2 פריטים, 450 קילו-קלוריות“ · button „סיום“ |

## Open for the owner (T600)
Approve the ten screens or ask for changes. After approval, the builder treats the mockups + design-system §P as
binding, and every later change goes through the owner.
