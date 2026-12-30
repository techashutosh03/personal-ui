# Product Requirements Document

## 1. Overview
Product name: Glass Launcher
In one sentence: A minimal, translucent Android home screen launcher with a floating dock and spring-driven app drawer.
Type: Mobile app (Android home screen launcher)
Platform: Android (minSdk 28, Compose UI without Material library)

## 2. Problem
The problem: Default and third-party Android launchers often ship heavy UI frameworks, large APKs, and sluggish transitions.
Why it matters: A home screen runs constantly and sits on the critical path of every app launch.
How people solve it today: Stock OEM launchers or heavyweight customization launchers.

## 3. Goals
Main goal: Provide a small, fast vertical slice with a glass-styled floating dock and responsive spring-driven app drawer over the system wallpaper.
Other goals:
- Keep APK and startup overhead minimal (no DI framework, no Material library).
- Support wallpaper-aware glass tinting and window-level backdrop blur where the OS allows it.
- Fall back gracefully to a heavier scrim when cross-window blur is unavailable.

## 4. Users
Persona: Android user building a custom minimal home screen
Who they are: Comfortable installing and configuring a custom default launcher (HOME intent) and testing release builds.
What they need: Instant swipe-up app drawer, floating dock, clean icon press feedback, work-profile app visibility.
What frustrates them: Frame drops, opaque or cluttered chrome, unnecessary permissions (`QUERY_ALL_PACKAGES`, `MANAGE_EXTERNAL_STORAGE`).

## 5. User stories
- As a user, I want to launch pinned/top apps from a floating dock so common apps stay reachable at the bottom of the screen.
- As a user, I want to swipe up anywhere on the home screen to pull up the app drawer 1:1 with my finger so browsing apps feels immediate.
- As a user, I want to pull down from the top of the app grid or press Back/Home to return to the home screen.
- As a user, I want work-profile apps included with system badging so all launchable apps live in one drawer.

## 6. Features (Current Vertical Slice)
Feature: Floating dock (DataStore pins & reorder)
What it does: Centered wrap-content frosted bar (1–5 fixed `64.dp` slots, empty hint when cleared) backed by `DockPins` (Jetpack DataStore Preferences). Supports long-press context menu (`Add to Dock` / `Remove from Dock` / `Dock is full` + `App info`) and long-press horizontal drag-reorder with haptic slot ticks.
Flow: Long-press drawer or Library icon -> release does not launch -> glass menu pops anchored to icon -> `Add to Dock` animates dock width. Long-press dock icon -> drag sideways to reorder (neighbours spring aside, vertical drag consumed) -> release without moving opens context menu.
Done when (acceptance criteria):
- Three states preserved: `null` (never customized -> first 4 apps), empty list (cleared -> stays empty with hint), populated list (up to 5).
- Uninstalled apps are skipped on display and pruned on next edit.
- Order persists across force-stop; in-memory state updates optimistically while DataStore writes in background.
- Menu lives at root above drawer and folders; Back, Home, or tap outside dismisses it.

Feature: App drawer (A–Z rail & Library)
What it does: Full-screen drawer with a Search pill (opens Spotlight), spring-animated two-segment toggle (`All Apps` / `Library`), A–Z letter-grouped 4-column grid with a haptic fast-scroll `AlphabetRail` and glass bubble, and a 2-column `Library` of category cards (2×2 preview icons, `+N` overflow tile, expanding `CategoryFolder` springing out from the tapped card).
Flow: Swipe up on home -> drawer follows finger 1:1 -> scrub right-edge rail to jump to letter headers -> toggle to `Library` -> tap a preview icon to launch or tap card chrome to expand folder -> pull down at top of grid, press Back (closes folder first), or press Home (resets scroll + closes folder) to return.
Done when (acceptance criteria):
- Only letters with apps appear; accents are stripped (`Éclair` -> `E`) and non-Latin labels fall under `#`.
- Categories classify via `ApplicationInfo.category` -> `FLAG_IS_GAME` -> package keyword heuristics -> `FLAG_SYSTEM` (`Utilities`) -> `Other`.
- Drawer root blocks touches from falling through to Home/Spotlight while on screen.
- Search pill opens Spotlight and closes the drawer.
- Every close resets scroll positions to index `0` and closes any open folder.

Feature: Wallpaper tone adaptation & Settings sheet
What it does: Listens to `WallpaperManager.OnColorsChangedListener` (300 ms debounced) and adapts glass tint + system bar icon contrast live. A Material-free `SettingsSheet` (reachable via the edit-mode `Settings` pill) lets the user override appearance (`Auto` / `Light` / `Dark` persisted in `ThemePrefs`), toggle swipe-down (`Search` / `Alerts`), open Notification badges & Double-tap lock system settings, and view About.
Done when (acceptance criteria):
- Uses `HINT_SUPPORTS_DARK_TEXT` on API 31+ and `primaryColor.luminance() > 0.6f` on API 28–30 when `ThemePrefs.mode == GlassTheme.Auto`.
- `Light` / `Dark` override persists across force-stop and updates both glass tint and system bar icon contrast.
- Home press and Back dismiss `SettingsSheet`.

Feature: Spotlight search overlay
What it does: Pull-down translucent overlay supporting instant app ranking (exact/prefix/word-start/initials/substring), recursive-descent math calculator, debounced contacts lookup (`READ_CONTACTS`), and web search fallback.
Flow: Swipe down on home -> direction locks to Search -> overlay tracks finger 1:1 over `0.3 * height` -> settles via `Motion.Search` spring -> keyboard rises at `> 0.9f` -> tap result or press Go -> tap outside, drag up, Back, or Home closes and clears query.
Done when (acceptance criteria):
- Direction-locked vertical drag cannot switch between Drawer and Search mid-gesture.
- Plain numbers (`2048`) and non-expressions (`7-zip`) never trigger a calculator card.
- Contacts query runs on `Dispatchers.IO` after 120ms debounce; `collectLatest` cancels stale queries.
- Un-granted `READ_CONTACTS` displays an "Allow contacts" row that triggers the runtime permission launcher registered outside conditional content.
- Window blur and home layer recede follow `max(drawer, search)` progress.

Feature: Home screen pages (4×5 grid, drag & drop)
What it does: Spring-snapping `HorizontalPager` with a 4×5 grid per page hosting apps (1×1) and widgets (any span calculated via `(size + 30) / 70`), persisted in DataStore (`home_layout`). Includes page dots, trailing blank page in edit mode, `TopStrip` (`+ App`, `+ Widget`, swipe toggle, conditional permission pills, `Done`, and drag-to-top `Remove` zone), and `AppPickerSheet`.
Flow: Long-press empty space -> enters edit mode -> add apps or widgets -> long-press and drag items to snap to nearest free cell (edge-hover flips pages, dragging above grid removes) -> exit edit mode compacts empty pages.
Done when (acceptance criteria):
- Container-level `PointerEventPass.Initial` handler survives page flips mid-drag.
- Long-press on an app without moving opens the root context menu; double-tap empty space locks the screen.
- Home press resets pager back to page 0.
- First launch seeds up to 16 apps onto page 0 (persisted via `seeded` flag so clearing the home screen stays empty).
- In edit mode, icons jiggle softly in the draw phase and resizable widgets show a bottom-end resize handle with a live ghost preview outline respecting provider min/max bounds and grid collisions.
- `HomeLayout.sync()` reconciles uninstalled apps and newly added/deleted widgets while keeping un-loaded state intact.

Feature: Notification badges
What it does: `BadgeListenerService` (`NotificationListenerService`) counts active non-ongoing, non-summary, non-foreground notifications per package and user (respecting channel `canShowBadge()`), coalescing bursts over 150ms into `BadgeStore`.
Flow: Enable Notification access via edit mode `Enable badges` pill -> red count bubble appears on matching dock and drawer icons (`99+` cap).
Done when (acceptance criteria):
- `LauncherRoot` never recomposes on badge updates; only the affected icon's `BadgeBubble` recomposes via `derivedStateOf`.

Feature: Home gestures (double-tap lock & swipe-down alerts)
What it does: Double-tapping empty home space locks the screen via `GestureService` (`GLOBAL_ACTION_LOCK_SCREEN`, preserving biometrics). Swipe-down action toggles in the two-row edit bar between `Swipe ↓ Search` (Spotlight) and `Swipe ↓ Alerts` (notification shade via `GLOBAL_ACTION_NOTIFICATIONS` or `StatusBarManager.expandNotificationsPanel()` fallback, or Spotlight if both fail), persisted in `GesturePrefs`.
Flow: Long-press empty home space -> tap `Enable lock gesture` if disconnected -> switch on `Glass Launcher gestures` in Accessibility settings -> double-tap empty home space to lock. Toggle `Swipe ↓ Search` / `Swipe ↓ Alerts` in edit mode -> in Alerts mode, dragging 48dp down or flicking > 1500 px/s opens the shade once per gesture.
Done when (acceptance criteria):
- `GestureService` requests no accessibility events and sets `canRetrieveWindowContent="false"`.
- Outside edit mode, `onDoubleTap` has no `onTap` handler (no tap latency); in edit mode, single tap exits immediately.
- `Swipe ↓ Alerts` falls back from `GLOBAL_ACTION_NOTIFICATIONS` -> `expandNotificationsPanel()` -> `search.open()`.
- `swipeDown` preference survives force-stop.

## 7. Not in this version (non-goals)
- Drag-to-dock from drawer/home or dock↔home dragging.
- iOS-style collision reflow (drops snap to nearest free cell).
- Dynamic grid rows/columns for font-scale changes (fixed 4×5).
- Context menu exit spring animation (currently disappears immediately on dismiss).
- Sticky letter headers in `LazyVerticalGrid`.
- ICU `AlphabeticIndex` bucketing for non-Latin scripts (currently `#`).
- Manual per-app category overrides.
- `requestRebind` / battery-exemption prompt if OEM kills notification listener or accessibility service.
- True continuous squircle corners (currently `RoundedCornerShape`).
- Direct call/message buttons on contact rows or app-settings fallback after permanent permission denial.

## 8. MVP scope
Must have: Manifest HOME intent + `BadgeListenerService` + `GestureService`, wallpaper theme, `AppRepository`, `AppCategory`, `GesturePrefs`, `DockPins`, `HomeLayout`, `GlassCard`, `ControlGlass`, `WindowBlur`, `WallpaperTone`, `HomeScreen`, `HomePager`, `AppPickerSheet`, `FloatingDock`, `BadgeBubble`, `AppMenuHost`, `AppDrawer` (`DrawerModel`, `AlphabetRail`, `AppLibrary`), `SearchOverlay`, `Pressable`, `WidgetController`, `WidgetPicker`, `LauncherRoot`, `MainActivity`.
Nice to have: Route permanently denied `READ_CONTACTS` to App Settings, 4dp grid polish, handle `ActivityNotFoundException` on widget configure launch, ICU `AlphabeticIndex`, surface DataStore write errors, responsive dock slot width on `< 344.dp` screens.
Later: Category overrides, sticky headers, collision reflow, Baseline Profile, squircle `Shape`, degree mode option for trig, split top-third shade vs lower Spotlight gesture, dock↔home dragging.

## 9. Success metrics
- Release build (with R8) shows smooth 1:1 drawer tracking and spring settle on target device.
- Minimal dependency footprint (Compose UI, Foundation, Activity Compose, Core KTX, Lifecycle Runtime KTX).

## 10. Constraints
- Compose `RenderEffect` blurs a composable's own content, not pixels behind it.
- Reading wallpaper pixels requires `MANAGE_EXTERNAL_STORAGE` on Android 13+; avoided by using window-level `setBackgroundBlurRadius`.
- Blurring only the dock region is not possible with public Android APIs.
- Local workspace currently has `adb` but no JDK, Gradle, Android SDK, or Android Studio installed.

## 11. Assumptions
- Code is pasted verbatim from the provided vertical slice; Gradle wrapper/build scripts and launcher mipmap icons will be added when setting up the build environment.

## 12. Open questions
- Should dock cap align on 4 or 5 apps once DataStore pins are added?
- Preferred package name / `applicationId` beyond `com.example.glasslauncher`?

## 13. Definition of done
- [x] Folder structure created matching the blueprint
- [x] Provided manifest, theme, and Kotlin files placed verbatim
- [x] Docs blueprint created in `docs/`
- [ ] Gradle project files + launcher icons added
- [ ] Verified compile and release build on Android device with R8
