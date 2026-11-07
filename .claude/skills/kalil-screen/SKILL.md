---
name: kalil-screen
description: Build or change a Kalil Compose screen or component exactly per docs/design-system.md and specs/001-mvp-core/ux-flows.md — UiState/ViewModel pattern, i18n (English default + Hebrew RTL), accessibility, previews and screenshot tests.
---

# Build a Kalil screen / component

1. Read the screen's section in `specs/001-mvp-core/ux-flows.md` (content hierarchy is
   binding) and `docs/design-system.md` (colors, type, spacing, components, motion, copy).
2. Reuse components from `ui/components/` (`KalilRing`, `MetricTile`, `NextActionCard`,
   `ClaudeCard`, …). Create a new component only if the design system lists it or no
   existing one fits — then add it to `ui/components/` with its own preview.
3. Structure: `XxxUiState` (immutable data class) ← `XxxViewModel` (StateFlow, events in)
   → `XxxScreen(state, onEvent)` stateless composable + `XxxRoute` wiring. No business
   logic in composables; numbers come from `:core`.
4. Theme only via `MaterialTheme` tokens and `KalilColors` data-viz colors — no raw hex in
   screens. Spacing on the 8 dp grid. Touch targets ≥ 48 dp.
5. i18n: every string in `values/strings.xml` (English) and `values-iw/strings.xml`
   (Hebrew, masculine forms); plurals via `<plurals>`; numbers/dates via locale-aware
   formatters; units as resources. start/end only; mirror directional icons only.
6. Accessibility: `contentDescription`/semantics for rings and tiles with full sentences;
   logical focus order; works at 200% font scale; no color-only meaning; respects
   reduce-motion.
7. Previews: light, dark, `en` LTR, `he` RTL, 200% font. Add/refresh screenshot tests.
8. States: loading (local data renders instantly; no spinners for network), empty, error
   banner — per ux-flows §12.
