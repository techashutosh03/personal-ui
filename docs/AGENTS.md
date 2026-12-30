# AI Coding Agent Instructions

## 1. Project
Name: Glass Launcher
Purpose: Minimal, Material-free Android home screen launcher with glass dock, wallpaper tone adaptation, window-level backdrop blur, and spring-driven app drawer.

## 2. Source of truth
Read the relevant files in `docs/` before any significant change:
`PRD.md`, `DESIGN_SYSTEM.md`, `ARCHITECTURE.md`, `DATABASE.md`, `SECURITY.md`, `CODE_STYLE.md`, `TESTING.md`.

## 3. Always
- Keep zero Material dependencies (use `androidx.compose.foundation`).
- Keep no DI framework.
- Respect `minSdk 28` and guard API 31+ blur/wallpaper hint calls.
- Avoid `QUERY_ALL_PACKAGES` and `MANAGE_EXTERNAL_STORAGE`.
- Reuse `GlassStyle`, `Modifier.glassCard`, `Motion`, and `AppIcon`.
- Apply `unslop` visual craft rules (quiet neutral glass chrome, 4dp grid for new UI work, no neon glows/emojis/hype copy).
- Keep the exact pasted slice intact unless asked to modify/fix it.

## 4. Known follow-ups flagged from the initial slice
- `DockPins.kt` writes to DataStore without surfacing disk write errors; pins key off `component` + `user.hashCode()` (activity rename or cross-restart work-profile hash change can drop a pin).
- `Dock.kt` uses fixed `64.dp` slots (5 icons need ~`344.dp`, which can clip on narrower screens); custom `awaitEachGesture` inside Library cards / `LazyVerticalGrid` needs hardware verification for accidental folder opens or scroll triggers.
- `AppMenu.kt` animates in via `Motion.Menu` but exits instantly without an exit spring.
- `AppCategory.kt` uses keyword heuristics that may misfile some apps (e.g., `"keep"` substring) until manual DataStore overrides are added.
- `DrawerModel.kt` buckets non-Latin labels under `#` (ICU `AlphabeticIndex` would add proper locale buckets); section headers are not sticky.
- `AppDrawer.kt` calls `LazyGridState.requestScrollToItem(0)` (requires Compose Foundation 1.7+ / BOM `2024.09+`).
- `AppLibrary.kt` divides `origin.x / size.width` and `origin.y / size.height` in `TransformOrigin` (safe once full-screen box is laid out, though guarding `coerceAtLeast(1f)` avoids `NaN` on zero-size edge frames).
- `READ_CONTACTS` permanent denial (after two denials) is not yet routed to App Settings.
- `Calculator.kt` evaluates trig functions in radians (`sin(90)` ≠ `1`).
- `SearchOverlay.kt` uses uppercase tracked section headers, text glyphs (`✕`, `↗`, `+`), and `14.dp` row gap (flagged for future `unslop` polish pass).
- `HomePager.kt` uses Compose Foundation 1.7 `HorizontalPager` APIs (`beyondViewportPageCount`, `snapAnimationSpec`); verify widget touch cancellation after `Initial`-pass long-press consume on real hardware.
- `HomeLayout.kt` uses fixed 4×5 grid, nearest-free-cell drops (no reflow), and pipe-delimited keys (app keys containing `|` would fail decode).
- `WidgetController.kt` does not catch `ActivityNotFoundException` on `startAppWidgetConfigureActivityForResult`, and killing the process mid-bind loses the pending ID (harmless orphan ID).
- `BadgeListenerService.kt` does not yet include `requestRebind` or battery-exemption prompting for OEMs that unbind notification listeners; badge counts ignore notification `number` extras.
- `GestureService.kt` (`AccessibilityService`) is suited for personal/sideloaded builds (Android 13+ requires "Allow restricted settings" if sideloaded) and would likely be rejected on Google Play.
- `GestureActions.kt` `expandNotificationsPanel()` is a hidden unsupported API; verify on Android 14/15 devices (gracefully falls back to Spotlight if blocked).
- `HomeScreen.kt` `Pill` uses `14.dp` horizontal / `9.dp` vertical padding; `WidgetPicker.kt` / `AppPickerSheet.kt` / `HomePager.kt` use text glyphs (`✕`, `＋`, `✓`) (flagged for future `unslop` polish pass alongside `SearchOverlay.kt`).
- `AppIcon` in `Dock.kt` can be refactored onto `ui/common/Pressable.kt`.
- Gradle wrapper scripts (`gradlew`, `gradle/wrapper/*`) are not yet generated (root/app `.gradle.kts`, `gradle.properties`, `proguard-rules.pro`, and adaptive `@mipmap/ic_launcher` are scaffolded; open in Android Studio or run `gradle wrapper` once JDK/Android SDK are installed).
- Remember to remove the debug `signingConfig` from `app/build.gradle.kts`'s `release` buildType before shipping outside local testing.
- Verify `window.setBackgroundBlurRadius(...)` renders over the wallpaper on target OEM devices (requires `windowIsTranslucent="true"` and may behave differently if `windowBackground` is fully transparent on some Android builds).

## 5. Before a non-trivial task
Check `docs/` -> check code -> list affected files, dependencies, security/permission changes, and tests -> confirm plan with user.

## 6. After building
When Gradle/JDK/Android SDK are available, run tests and release build (with R8), review diff, and update matching `docs/` files.

## 7. Conflicts
Do not guess or invent requirements. Name the conflict and ask.
