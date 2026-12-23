# Project Itachi — Design System (`DESIGN_SYSTEM.md`)

## Material 3 & Theme Foundation
- Centralized inside `app/src/main/java/com/example/ui/theme/Color.kt`, `Type.kt`, and `Theme.kt` (`ItachiTheme`).
- Dark mode defaults to `true` (high-contrast tactical slate surface hierarchy with crisp accent tokens); light theme is supported via `OwnerProfile.darkTheme`.
- Composables consume `MaterialTheme.colorScheme` and `MaterialTheme.typography` rather than hardcoded hex colors (procedural `Canvas` drawing in `OpticalCore.kt` is the intentional exception).

## Typography (Locally Bundled Google Fonts)
Bundled as `.ttf` assets under `app/src/main/res/font/` (no runtime Downloadable Fonts):
- **Display / Headings:** `space_grotesk`
- **Body / UI Labels:** `plus_jakarta_sans`
- **Monospace (`CODE` cards, IDs, telemetry numbers):** `jetbrains_mono`

## Optical Core (`OpticalCore.kt`)
- Rendered procedurally via Jetpack Compose `Canvas` with smooth animated phase transitions and `reducedMotion` respect:
  - **`ORIGINAL` (Default):** Precision geometric Aperture reticle — safe for public/professional demos.
  - **`THEMED_SHARINGAN` (Opt-in Toggle):** 3-tomoe Sharingan transitioning to a 3-bladed Mangekyo pattern during `DEEP_REASONING` / active execution states.

## 8 Interface Modes (`ItachiModes.kt`)
`MISSION`, `STUDIO`, `SPONSOR`, `FOCUS`, `DEV`, `RESEARCH`, `GUARDIAN`, `CALM` — selectable directly from Mission Home without leaving the workspace.

## 13 Adaptive Visual Cards (`AdaptiveVisualCards.kt`)
`FACT`, `TIMELINE`, `SPONSOR`, `COMPARISON`, `RISK_ALERT`, `CHECKLIST`, `PORTRAIT`, `PRODUCT`, `CODE` (monospace + Copy button), `MAP_ROUTE` (Open Maps Intent button), `METRICS`, `PROGRESS` (horizontal progress indicator), and `MEDIA`.

## Layout, Accessibility & Responsiveness
- **Edge-to-Edge:** `enableEdgeToEdge()` with `Scaffold(contentWindowInsets = WindowInsets.safeDrawing)`.
- **Adaptive Navigation:** `BoxWithConstraints` switches from bottom `NavigationBar` (`< 600.dp`) to side `NavigationRail` (`>= 600.dp`).
- **Touch Targets & Semantics:** Primary interactive controls maintain `48.dp` minimum touch targets, meaningful `contentDescription` values, and `snake_case` `Modifier.testTag(...)` labels.
- **Spacing:** Consistent `8.dp` Material 3 grid with generous card padding and clear visual hierarchy.
