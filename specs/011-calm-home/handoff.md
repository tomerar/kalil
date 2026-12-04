# Handoff spec: calm home, safe changes (011) → v1.9.0

The builder's one-page reference for **how it looks and moves** (Anthropic `design-handoff` format). The full
behaviour is in [ux-flows.md](./ux-flows.md), the strings in [copy.md](./copy.md), the components in
`docs/design-system.md` §P, the look in [mockups.html](./mockups.html) (approved in T600), and the checks in
`docs/reviews/2026-12-03_011-design-review.md`. If this page and §P disagree, §P wins and this page is fixed.

## Overview
Home summarizes (hero, next step, area cards, status line, footer). Areas edit (Food diary, Water, Weight, Movement,
Medication). Every change shows in a docked change bar and in the changes sheet, and can be undone. Phone first,
360–412 dp, portrait; landscape scrolls.

## Layout
- **Grid:** 16 dp side margins, 12 dp vertical rhythm between blocks, 3 dp gaps inside a segmented group, 8 dp grid.
- **Home order:** top bar 56 → hero (ring 132 dp) → next step → area group → status line → backup banner (if any) →
  footer. Bottom padding = bottom stack + 16 dp. **No FAB on home** (FR-H05).
- **Food order:** top bar (🕒 📅) → day header pill (48) → meal sections (header + rows + „+ הוסף ל…“) → dinner chips →
  totals footer. FAB 56 dp at bottom-end, 16 dp from the edge, above the bottom stack.
- **Bottom stack (Scaffold `bottomBar`):** `Column { ChangeBar?; ShortNavigationBar (64) }`, ≤ 120 dp + gesture inset. In
  the add flow: `MealTray` only.
- **≥ 600 dp:** the area group becomes 2 columns; Food stays one column, max width 640 dp, centred.

## Design tokens used
| Token | Light | Dark | Usage |
|---|---|---|---|
| `surface` | `#F6F9F7` | `#101513` | Screen ground |
| `surfaceContainerLow` | `#EEF3F0` | `#161D1A` | Area cards, rows, nav bar |
| `surfaceContainerHigh(est)` | `#E1E9E4` | `#222B27` | Change bar, search field |
| `surfaceContainerLowest` | `#FFFFFF` | `#1B2320` | Sheets |
| `onSurface` / `onSurfaceVariant` | `#14201A` / `#4F5F57` | `#E3ECE7` / `#A3B5AB` | Text / secondary text |
| `primary` / `onPrimary` | `#23704F` / `#FFFFFF` | `#7DD3AE` / `#00391F` | FAB, „סיום“, „שמור“, text buttons |
| `primaryContainer` | `#CDEBDC` | `#1E4A36` | Next-step card, restored-row highlight |
| `secondaryContainer` | `#DCE7E0` | `#2A3A32` | Tonal pills, selected nav pill, meal tray |
| `outline` / `outlineVariant` | `#74827A` / `#C9D5CE` | `#8C9A92` / `#36423C` | Input/chip edges / dividers |
| `error` | `#B3261E` | `#F2B8B5` | „מחק“ |
| Calories text / graphic / track | `#A85B17` / `#C8742A` / `#F8EEE5` | `#F2A766` / `#F2A766` / `#3E2A18` | kcal numbers / ring arc / ring track |
| Water text / graphic | `#1F63A8` / `#2E86DE` | `#7DB8F5` / `#62A8F0` | ml, cups / inner ring |
| Protein text | `#6346E0` | `#B4A0FF` | Protein line |
| Shapes | — | — | Cards and groups 24 dp outer / 6 dp inner; meal groups 20 dp; sheets 28 dp top; FAB 16 dp; pills full |
| Type (Rubik) | — | — | Hero number `displaySmall` 600 tabular · top bar `titleLarge` · card title `titleSmall` · body `bodyMedium` · meta `bodySmall` · nav `labelMedium` |

## Components
| Component | Variant | Key props | Notes |
|---|---|---|---|
| `AreaCard` | filled, segmented | `title, summary, tint, quickAction, onOpen` | Whole card opens the area; pill = `FilledTonalButton` 40 dp in a 48 dp target |
| `NextActionHero` (1.8) | tonal container | unchanged rules | Its button becomes tonal (C5) |
| `ChangeBar` | docked | `ChangeBarState` (§6.3 of ux-flows) | Not a Snackbar (C1); 2 text actions + ✕ (C2); no timeout (C4) |
| `MealTray` | docked | `slot, count, kcal, lastChange` | Replaces the nav bar in the add flow (C3) |
| `ChangesSheet` | `ModalBottomSheet` | `day, filter, area?` | Predictive back built in |
| `ShortNavigationBar` | 4 items, EqualWeight | Today, Food, Progress, More | Labels always on; a dot badge on More only |
| `EntryRow` (1.8) | no swipe | `onClick → editor`, `onLongClick → selection` | Custom actions „ערוך“, „מחק“ |
| `ItemEditor` (007) | sheet | + „מחק“ | Text button in `error`, no dialog |

## States and interactions
| Element | State | Behaviour |
|---|---|---|
| Area card | pressed | Ripple on the card; the pill has its own ripple |
| Area card | past day | Pill hidden; the card opens the area on that day |
| Food row | tap / long-press | Editor sheet / selection mode; horizontal drag does nothing |
| Day header | swipe or ‹ › | Previous / next day (future disabled at 30 % alpha) |
| Add row "+" | tap | Saves at once; "+" → ✓ for 1 s, `Confirm` haptic; the tray updates |
| Change bar | after a change | Slides up; the sentence is read once (polite) |
| Change bar | „בטל“ | Row restored, scrolled into view, 2 s highlight; the effect verb („מחק שוב“, „הוסף שוב“) replaces „בטל“ |
| Change bar | changed since | `info` icon in the calorie text tone; the only action is „פתח לעריכה“ |
| Change bar | write failed | „לא נשמר — נסה שוב“ + „נסה שוב“ |
| Changes sheet row | reverted original | Secondary text „בוטל ב-HH:MM“, no strike-through, no button |

## Animation / motion (`MotionScheme.standard()`)
| Element | Trigger | Animation | Duration / spec | Off with "remove animations" |
|---|---|---|---|---|
| Change bar | show | slide up 16 dp + fade | `standard` spatial, ~200 ms | fade only |
| Change bar | hide | fade | effects default, ~150 ms | instant |
| Restored / added row | revert, tray "+" | `primaryContainer` tint 40 % → 0 | 2 s linear | static tint for 2 s |
| Deleted row | delete | height collapse + fade | ~200 ms | instant |
| Area card → area | open | shared element on the title | `emphasized`, 300 ms | crossfade |
| Add "+" | tap | icon morph + → ✓ | 150 ms, back after 1 s | instant swap |
| Sheets | open / back | M3 sheet defaults, predictive back | platform | platform |

## Edge cases
- **Empty day:** each meal shows „עוד לא נרשם“ and its „+ הוסף“; home's Food card reads „עוד לא נרשם“.
- **Long names:** rows ellipsize the name after 1 line (the editor shows the full name); sentences in the bar and the
  sheet wrap to 2 lines and never ellipsize.
- **Many changes:** the sheet virtualizes; 600 groups scroll at 60 fps (T606).
- **Restore:** the sheet shows one info row; the bar is hidden.
- **Medication module off:** no Medication card, no `MED` rows, no Medication entry in More (P13).
- **Large text (200 %):** the hero stacks, pills wrap under the summary, and the bar's actions wrap to a second row.
- **Hebrew + English data:** names and numbers are bidi-isolated (P7).

## Accessibility notes
- **Focus order:** top bar → hero → next step → cards (card, then its pill) → status line → footer → bottom stack
  (bar sentence, actions, ✕) → nav.
- **Names:** the strings in copy.md (`a11y_*`, `change_close`); decorative icons are `null`.
- **Live region:** the change bar sentence only, polite. **Custom actions** on every Food and drink row.
- **Contrast:** the review table; outlines 3:1 and text 4.5:1 in both themes.
