# Architecture

## 1. Overview
Glass Launcher is a single-module Android app written in Kotlin and Jetpack Compose, structured as MVVM-lite with no dependency injection framework and no Material library.

## 2. Pattern
Pattern: Single-module layered UI + repository (MVVM-lite)
Why: Keeps APK size, method count, and cold-start latency minimal for a home screen launcher.

## 3. Tech stack
- Language: Kotlin
- UI: Jetpack Compose (`androidx.compose.ui:ui`, `androidx.compose.foundation:foundation`) via Compose BOM `2024.09+`
- Platform: Android (`minSdk 28`, `compileSdk 35`, `targetSdk 35`), `activity-compose`, `core-ktx`, `lifecycle-runtime-ktx`, `androidx.datastore:datastore-preferences:1.1.1`, `androidx.profileinstaller:profileinstaller:1.4.1` (with `app/src/main/baseline-prof.txt`)
- System APIs: `LauncherApps`, `WallpaperManager`, `WindowManager` (`setBackgroundBlurRadius` / `isCrossWindowBlurEnabled`), `MediaSessionManager`, `NotificationListenerService`, `AccessibilityService`, `CameraManager`, `AudioManager`, Storage Access Framework (`CreateDocument` / `OpenDocument`)

## 4. Components and their jobs
- `MainActivity`: Edge-to-edge setup (with `isNavigationBarContrastEnforced = false` on API 29+ and live system bar icon contrast from `wallpaperIsLight`), owns `AppRepository` (`start()`/`stop()`), tracks `HOME` `onNewIntent`, composes `LauncherRoot`.
- `data/AppCategory`: Enum (declaration order = Library order) and `classify(packageName, category, flags)` precedence.
- `data/AppModel`: Immutable UI model (`label`, `component`, `user`, `icon`, `category`, derived `key`).
- `data/AppRepository`: Registers `LauncherApps.Callback` (debounced 400ms reload), classifies each app, queries across all user profiles (including work profile), rasterizes icons on `Dispatchers.Default`, exposes `StateFlow<List<AppModel>>`, launches apps.
- `ui/Motion`: Centralized spring specs (`Drawer`, `Search`, `IconPress`, `ContentSize`, `Folder`, `Bubble`, `Reorder`, `Menu`).
- `ui/common/Pressable`: Reusable draw-phase spring press wrapper (`Animatable` + `PressInteraction`).
- `ui/glass/GlassCard`: `GlassStyle`, `GlassDefaults`, and cached `Modifier.glassCard`.
- `ui/glass/WindowBlur`: Live `rememberBlurEnabled()` via `addCrossWindowBlurEnabledListener` and `WindowBackdropBlur` pushing `window.setBackgroundBlurRadius(...)` via `snapshotFlow` (no IPC relayout).
- `ui/glass/WallpaperTone`: `rememberWallpaperIsLight()` listening to `WallpaperManager.OnColorsChangedListener` (300 ms debounced to avoid live-wallpaper tint thrashing).
- `data/prefs/DockPins`: Jetpack DataStore Preferences (`dock_pins`) holding ordered newline-delimited app keys with optimistic in-memory `dock` state (`null` -> first 4 defaults, `[]` -> empty hint, max 5).
- `data/prefs/HomeLayout`: Jetpack DataStore Preferences (`home_layout`) holding serialized 4×5 page items (`HomeApp`, `HomeWidget`), collision checks (`canPlace`, `nearest`, `canResize`), `resizeWidget()`, first-run `seedIfNeeded()`, `sync()`, `compact()`, and `pageResetTick`.
- `data/prefs/ThemePrefs`: Jetpack DataStore Preferences (`theme_prefs`) persisting `GlassTheme` (`Auto` / `Light` / `Dark`) override for glass tint and system bar icon contrast.
- `data/prefs/GesturePrefs`: `SharedPreferences("gestures", MODE_PRIVATE)` storing `SwipeDownAction` (`Spotlight` / `Notifications`).
- `services/BadgeStore`: Process-wide `StateFlow<Map<String, Int>>` badge counts and `StateFlow<Boolean>` connection status.
- `services/BadgeListenerService`: `NotificationListenerService` counting non-ongoing, non-summary, non-foreground notifications (respecting `canShowBadge()`), debounced 150ms.
- `services/GestureService`: Event-free `AccessibilityService` performing `GLOBAL_ACTION_LOCK_SCREEN` and `GLOBAL_ACTION_NOTIFICATIONS`.
- `services/GestureActions`: Facade calling `GestureService` first, then `StatusBarManager.expandNotificationsPanel()` reflection fallback for notifications.
- `ui/glass/ControlGlass`: Darker translucent glass style for pills, picker sheet, and widget placeholders.
- `ui/home/Badge`: `LocalBadgeCounts` (provides `State` object so root never recomposes) and `BadgeBubble`.
- `ui/home/Dock`: Wrap-content `FloatingDock` (`64.dp` slots, `DockDrag` horizontal reorder + haptic ticks, empty hint) and `AppIcon` (single pointer handler for tap, long-press menu, and long-press drag).
- `ui/menu/AppMenu`: `AppMenuState`, `LocalAppMenu`, `rememberAppMenuOpener`, and topmost `AppMenuHost` popup anchored above/below the tapped icon.
- `ui/home/HomePager`: `HorizontalPager` (4×5 cells per page), container-level `PointerEventPass.Initial` gesture handler, `HomeDrag` overlay, edge-hover page flipping, ghost preview, edit-mode draw-phase icon jiggle, badge bubbles, widget host views, and bottom-end widget resize handle (live ghost outline).
- `ui/home/AppPickerSheet`: Bottom glass sheet to place apps onto the current home page's first free cell.
- `ui/home/HomeScreen`: Hosts `TopStrip` (edit pills + drag-to-remove zone), `HomePager`, `PageDots`, dock slot (`FloatingDock`), and `AppPickerSheet`.
- `ui/widgets/`: `WidgetController` (`AppWidgetHost`, `SharedPreferences` ID list, bind/configure flow, `createHostView(id)` overload) and `WidgetPicker` (glass sheet decoding previews on `Dispatchers.Default`). *(Old `WidgetStack.kt` removed.)*
- `ui/drawer/`: `DrawerModel` (`DrawerRow`, `DrawerIndex`, `LibraryGroup`, accent-stripping `buildDrawerIndex`, `buildLibraryGroups`), `AlphabetRail` (haptic fast-scroll + draw-phase glass bubble), `AppLibrary` (2×2 category cards + `CategoryFolder` expanding from tapped card center), and `AppDrawer` (`DrawerState`, touch-blocking root, wired `Search` pill, `DrawerTabs` toggle, scroll/folder reset on close).
- `ui/search/`: `SearchItem` sealed hierarchy, `Calculator` recursive-descent parser, `ContactsSource` (`Dispatchers.IO`), `SearchState` (`AppIndex`, instant + debounced pipeline), `SearchBar` (Material-free `SearchChips` quick actions), `SearchOverlay` (IME-aware overlay, registered permission launcher).
- `data/IconPackLoader`: Discovers ADW/Nova/Go icon packs via `<queries>`, parses `appfilter.xml` off-main-thread, and caches themed bitmaps in an `LruCache`.
- `data/prefs/LauncherPrefs`: Jetpack DataStore Preferences (`launcher_prefs`) storing configurable `GridPreset` (`4×5`, `4×6`, `5×5`, `5×6`), `IconShapeOption` (`System`, `Squircle`, `Circle`, `Rounded`), active icon pack package, and `hiddenKeys`.
- `data/prefs/UsagePrefs`: Jetpack DataStore Preferences (`app_usage`) tracking offline recency-weighted launch counts for zero-permission frequent-app prediction in Spotlight and App Drawer.
- `data/prefs/LauncherBackup`: Versioned JSON serializer (`org.json`) for SAF export/import of settings, dock pins, and home apps/folders.
- `ui/home/HomeFolderOverlay`: Spring-animated glass folder overlay for user-created `HomeFolder` items (inline rename + remove apps).
- `ui/shade/`: In-launcher Glass Notification Shade & Quick Controls (`GlassShade`, `SystemControls`, `ShadeIcons`, and `MediaControls` using `MediaSessionManager`).
- `ui/settings/SettingsSheet`: Material-free glass bottom sheet (4dp grid) with theme mode, home grid preset, icon shape, icon pack switcher, hidden apps manager, swipe-down toggle, notification/accessibility shortcuts, and JSON Backup & Restore.
- `ui/LauncherRoot`: Provides `LocalBadgeCounts` and `LocalAppMenu`, guards vertical `HomeGestures` against consumed child events and horizontal-dominant swipes (`VelocityTracker` on `Main` pass), hosts `HomeScreen` with dock slot, drawer, search, `WidgetPicker`, `SettingsSheet`, and `AppMenuHost`.

## 5. Diagram
```text
System LauncherApps ──► AppRepository (StateFlow<List<AppModel>>)
                                │
WallpaperManager ──► WallpaperTone ──► GlassStyle
                                │
WindowManager (API 31+) ──► WindowBackdropBlur
                                │
MainActivity ──► LauncherRoot ──┼── FloatingDock ──► AppIcon ──► repo.launch()
                                └── AppDrawer (DrawerState) ──► AppIcon
```

## 6. Data flow (drawer gesture)
1. User drags vertically on the home layer (`LauncherRoot`).
2. `DrawerState.dragByPx(dy)` runs `progress.snapTo` with `CoroutineStart.UNDISPATCHED` so progress tracks 1:1 without next-frame dispatch lag.
3. `WindowBackdropBlur` reads `progress` in `snapshotFlow` (max once per frame, skipping equal values) and calls `window.setBackgroundBlurRadius(...)`.
4. `AppDrawer` reads `progress` in `drawBehind` and `graphicsLayer` (no recomposition), while the home layer uses `CompositingStrategy.ModulateAlpha` to avoid allocating an offscreen buffer.
5. On release, `settlePx(velocityY)` launches `Motion.Drawer` spring inheriting finger velocity.
6. Inside the open grid, `DrawerState.nestedScroll` hands leftover pull-down deltas back to `dragByPx`.

## 7. Folder structure
```text
app/src/main/
├── AndroidManifest.xml
├── res/values/themes.xml
└── java/com/example/glasslauncher/
    ├── MainActivity.kt
    ├── data/
    │   ├── AppCategory.kt
    │   ├── AppModel.kt
    │   ├── AppRepository.kt
    │   └── prefs/
    │       ├── DockPins.kt
    │       ├── GesturePrefs.kt
    │       ├── HomeLayout.kt
    │       └── ThemePrefs.kt
    ├── ui/
    │   ├── Motion.kt
    │   ├── LauncherRoot.kt
    │   ├── common/
    │   │   └── Pressable.kt
    │   ├── glass/
    │   │   ├── GlassCard.kt
    │   │   ├── ControlGlass.kt
    │   │   ├── WindowBlur.kt
    │   │   └── WallpaperTone.kt
    │   ├── home/
    │   │   ├── AppPickerSheet.kt
    │   │   ├── Badge.kt
    │   │   ├── Dock.kt
    │   │   ├── HomePager.kt
    │   │   └── HomeScreen.kt
    │   ├── menu/
    │   │   └── AppMenu.kt
    │   ├── drawer/
    │   │   ├── DrawerModel.kt
    │   │   ├── AlphabetRail.kt
    │   │   ├── AppLibrary.kt
    │   │   └── AppDrawer.kt
    │   ├── search/
    │   │   ├── SearchBar.kt
    │   │   ├── SearchItem.kt
    │   │   ├── Calculator.kt
    │   │   ├── ContactsSource.kt
    │   │   ├── SearchState.kt
    │   │   └── SearchOverlay.kt
    │   ├── settings/
    │   │   └── SettingsSheet.kt
    │   └── widgets/
    │       ├── WidgetController.kt
    │       └── WidgetPicker.kt
    └── services/
        ├── BadgeStore.kt
        ├── BadgeListenerService.kt
        ├── GestureService.kt
        └── GestureActions.kt
```

## 8. Dependency rules
- `ui/` receives `AppModel` and callbacks; it never calls `LauncherApps` directly.
- `data/` handles platform app discovery and icon rasterization off the main thread.
- Animation specs live in `ui/Motion.kt`.
- Only `ui/glass/` touches `WallpaperManager` and `WindowManager` blur attributes.

## 9. Key decisions
- **Window-level `setBackgroundBlurRadius` instead of `RenderEffect` or `window.attributes`**: Compose's `RenderEffect` blurs a node's own content, not the wallpaper behind it; reading wallpaper pixels requires `MANAGE_EXTERNAL_STORAGE` on Android 13+. `window.setBackgroundBlurRadius()` (API 31+) runs on the render thread without per-frame IPC relayouts (`updateViewLayout`), paired with `android:windowIsTranslucent="true"` and `android:windowLayoutInDisplayCutoutMode="shortEdges"`.
- **No Material library**: Saves APK size and startup cost; uses `BasicText` from `foundation`.
- **Keep drawer composed off-screen**: Eliminates first-frame composition jank on swipe up.

## 10. Performance and scale
- Icon bitmaps decoded once off main thread on `Dispatchers.Default`; package changes debounce reloads by 400ms.
- `Modifier.glassCard` caches outline and brush via `drawWithCache`.
- `AppIcon` press spring uses `Animatable` + `PressInteraction` (zero recomposition per tap).
- Drawer drag uses `CoroutineStart.UNDISPATCHED`; home layer fade uses `CompositingStrategy.ModulateAlpha`.
- `LauncherRoot` uses `maxOf(drawer.progress.value, search.progress.value)` for both `WindowBackdropBlur` and the receding home layer.
- `AndroidManifest.xml` uses `android:windowSoftInputMode="adjustResize"` so `WindowInsets.ime.union(WindowInsets.navigationBars)` doesn't fight `adjustPan`.
- Judge performance only on a release build with R8 enabled (plus Baseline Profile later).

## 11. When things fail
- Cross-window blur disabled by OEM or battery saver: `rememberBlurEnabled()` returns `false` and drawer scrim increases from `0.28f` to `0.62f`.
- `WallpaperColors` is `null`: defaults to dark glass (`isLight() == false`).
- `Build.VERSION.SDK_INT < 31`: `WindowBackdropBlur` returns immediately (no-op).
