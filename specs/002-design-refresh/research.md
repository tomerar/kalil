# Research — Kalil Design Refresh ("Kalil 2.0 look")

*Researched 2026-11-08 by the architect. Input for [spec.md](./spec.md). Implement only
after `001-mvp-core` is complete.*

## 1. Where we are today (audit of `main` at v0.3.0)

| Area | Today | Gap |
|---|---|---|
| Theme | Fixed brand scheme generated from seeds, light/dark; `MaterialTheme` (material3 **1.4.0** via BOM 2026.09) | No Expressive theme, no MotionScheme, no dynamic color, no contrast levels, no true-black |
| Components | Custom `CaptureFab`, `KalilRing`, `TripleRings`, `MetricTile`, cards | Hand-rolled where M3 Expressive now has native components (FAB menu, button groups, wavy progress, loading indicator, floating toolbar, flexible app bars) |
| Motion | `KalilMotion.kt`; animation only in rings | No screen transitions, shared elements, staggered lists, number roll, shape morph, predictive-back choreography |
| Haptics | None systematic | No haptic vocabulary |
| Layout | Single-column cards on Today | Uniform card weight; no progressive disclosure levels; hierarchy carried only by order |
| Lock screen / widgets | Glance 1.2 widgets (v0.3.0) | Not on canonical layouts; no Live Updates for fasting |
| Personality | Kind copy | No character, no recap moments, no "life happens" mode |

## 2. Findings

### 2.1 Material 3 Expressive is the direction — and it is measurably more usable
- Google's research program for M3 Expressive: 46 studies, 18,000+ participants. Users
  spotted key UI elements up to **4× faster**, and the usual age gap in finding controls
  disappeared for 45+ users. Expressive designs were also preferred and rated "cooler".
  (design.google research article; Dezeen; 9to5Google)
- What it adds for Compose: `MaterialExpressiveTheme`, `MotionScheme.expressive()`
  (spring-based), 35 `MaterialShapes` with morphing, and components such as
  `FloatingActionButtonMenu`, `ButtonGroup`, `SplitButtonLayout`, `LoadingIndicator`,
  `CircularWavyProgressIndicator`, `HorizontalFloatingToolbar`, `FlexibleBottomAppBar`,
  `Medium/LargeFlexibleTopAppBar`, toggle buttons. (composables.com catalog; ProAndroidDev)
- **Version gate:** material3 **1.4.0 is the stable line and exposes almost none of it**;
  the Expressive APIs live in **1.5.0** (beta02 as of Oct 21, 2026; most APIs left
  experimental from alpha23; `LoadingIndicator` and `MaterialShapes` still opt-in).
  → Adopt when 1.5.0 is stable (Constitution: stable libraries), or explicitly approve
  the beta. (AndroidX release table; m3-expressive skill notes)

### 2.2 Progressive disclosure is how the best health apps feel simple
- Oura's award-winning redesign (2026 Webby: Best UI, Best Visual Design) uses three data
  levels — **at-a-glance** (rings, bars, color cues) → **focused metrics** → **exploratory
  charts** — plus a unified semantic color system that directs attention. (Instrument case study)
- Gentler Streak (Apple Design Award): plain-language daily status instead of jargon,
  simple default views with depth on demand, a **"sick / injured / on a break" status**,
  supportive-not-cheesy copy, familiar platform patterns over custom branding, and small
  hidden "cute surprises"; users especially love widgets and post-workout notifications.
  (Sketch interview)
- Bevel: clean, calm, premium; gradients, subtle animations, clear type; intuitive score
  colors. (screensdesign teardown)

### 2.3 Layout: bento for the dashboard
- Bento grids (varied card sizes on a shared gap/radius system) dominate 2026 dashboards,
  especially in health/fintech; they encode hierarchy in size, not only order. On mobile,
  order cards by importance and keep varied heights so the layout doesn't collapse into a
  monotone list; keep gaps and radii consistent. (Moburst 2026 trends; SaaSFrame guide; Pixso)

### 2.4 Motion & navigation continuity
- Compose shared-element transitions (`SharedTransitionLayout` + `Modifier.sharedElement`)
  work with Navigation 2.8+/Navigation 3 and with **predictive back**, which is on by
  default from Android 15 (manifest `enableOnBackInvokedCallback`). (Android Developers)
- Google's Expressive research also tested which **progress indicators make waiting feel
  shorter** → use wavy/loading indicators for the Gemini analysis wait. (ChromeUnboxed on
  the research post)

### 2.5 Haptics
- Android guidance: "less is more"; prefer crisp, clear haptics over buzzy vibration; use
  **action-oriented `HapticFeedbackConstants`** (e.g., `CONFIRM`, `REJECT`) consistently
  so users learn their meaning; keep haptics in sync with visuals; they respect the
  user's system setting and need no VIBRATE permission. (Android Developers)

### 2.6 Themes & accessibility
- Material color is luminance-based, so generated schemes keep contrast; Android 14+ has
  a system **contrast level** (standard/medium/high) that apps can honor; dynamic color is
  API 31+ with a static fallback; custom brand/semantic colors should be **harmonized** to
  stay balanced with user colors; offer a dynamic-color toggle persisted in DataStore.
  (Material codelab; 9to5Google; Android Developers blog; ProAndroidDev)

### 2.7 Lock screen: Android 16 Live Updates
- `Notification.ProgressStyle` (Android 16) = progress-centric, segmented, with tracker
  and start/end icons; promoted Live Updates stay on the lock screen / AOD. Perfect for the
  **fasting timer** and **eating window**. Requires compileSdk 36 and a fallback on older
  Android. (Android Developers; ProAndroidDev)

### 2.8 Widgets
- Android publishes **canonical widget layouts** (text, toolbar incl. an *Expressive
  Toolbar*, checklist, action list, grids) with Glance reference implementations;
  `SizeMode.Exact`, 48 dp targets, breakpoints. (Android Developers) → Kalil: Expressive
  toolbar (water / camera / weight), checklist (today's habits), text (kcal left).

### 2.9 Delight & gamification — carefully
- Finch shows a companion that grows with real-life care drives strong engagement, but
  critics warn about extrinsic "checkmark" motivation, overwhelming onboarding and
  gamification fatigue. → If Kalil gets a companion, it must be **optional, ambient and
  zero-effort** (never a new chore). (screensdesign; Pratt IxD critique; review analyses)
- Animation tooling: Rive = interactive state machines, small binary files (Duolingo
  characters 15× smaller); Lottie = linear After-Effects playback. → Rive only if we add an
  interactive companion; otherwise Compose-native animation. (Rive; Callstack)

## 3. Sources
- https://design.google/library/expressive-material-design-google-research
- https://www.dezeen.com/2025/05/28/google-ushers-in-age-of-expressive-interfaces-with-material-design-update/
- https://chromeunboxed.com/google-leaks-the-reason-and-process-behind-their-new-material-3-expressive-design-language
- https://composables.com/material-3-expressive
- https://proandroiddev.com/material-3-expressive-design-a-new-era-part-2-6a93483c98b0
- https://developer.android.com/jetpack/androidx/releases/compose
- https://www.skills.sh/talissonvitorino/kmp-ios-skills/m3-expressive
- https://www.instrument.com/work/oura-app
- https://sketch.com/blog/gentler-streak
- https://screensdesign.com/showcase/bevel-health-performance
- https://www.moburst.com/blog/top-mobile-web-design-trends/
- https://www.saasframe.io/blog/designing-bento-grids-that-actually-work-a-2026-practical-guide
- https://developer.android.com/develop/ui/compose/animation/shared-elements/navigation
- https://developer.android.com/develop/ui/views/haptics/haptics-principles
- https://developer.android.com/develop/ui/views/haptics/haptic-feedback
- https://codelabs.developers.google.com/color-contrast-accessibility
- https://android-developers.googleblog.com/2022/05/implementing-dynamic-color-lessons-from.html
- https://developer.android.com/about/versions/16/features/progress-centric-notifications
- https://proandroiddev.com/live-updates-in-android-16-exploring-the-next-evolution-of-notifications-1a5cf5de2068
- https://developer.android.com/design/ui/mobile/guides/widgets/layouts
- https://screensdesign.com/showcase/finch-self-care-pet
- https://ixd.prattsi.org/2025/09/design-critique-finch-ios-app-2/
- https://rive.app/blog/rive-as-a-lottie-alternative

## 4. Independent design review (2026-11-08) — accepted findings
A separate reviewer rendered all mockups and checked them against the spec, the design
system and Android constraints. Accepted and applied (details in spec › Clarifications):
- OnePlus 10T is listed among devices not getting OxygenOS 16 / Android 16 (Gizmochina,
  2025-05-16) → fallback ongoing notification is P1; Live Update is a bonus with explicit
  promotion requirements.
- Bento muscle memory → fixed anchors + single spotlight, re-layout on resume only.
- Data colors must not be harmonized; distinctness (ΔE) test; theme seeds re-chosen.
- Contrast fixes (strong light-theme data tones, no white text on #2E86DE/#E35D6A),
  graphics ≥ 3:1, outlined switches, radio semantics.
- RTL: rings never mirror; bidi-isolated signs; localized compact numbers.
- Motion: value spring without overshoot; CONFIRM on commit; tween tokens; animator-scale 0 =
  instant; haptic API fallback table; per-type rate limits.
- Capture: camera icon; container transform from the FAB (system camera is an external
  activity, so no shared element from it); Confirm disabled while analyzing.
- Scope: removed the unspecified "Save plan" meal-plan idea; Life modes specified as a small,
  tested logic change.
Source: https://www.gizmochina.com/2025/05/16/oneplus-oxygenos-16-android-16-update-ineligible-devices/
