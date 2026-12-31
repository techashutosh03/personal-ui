# Testing

## 1. What must never break
- App list loads off the main thread without ANRs, including work-profile apps.
- Tapping any icon in the dock or drawer launches the expected activity.
- Drawer tracks finger 1:1 on swipe up and settles cleanly with inherited velocity.
- Pulling down from the top of the scrolled app grid dismisses the drawer without trapping scroll.
- Pressing Back or Home returns cleanly to the home screen.
- Fallback scrim activates when cross-window blur is disabled (battery saver, OEM setting, or API < 31).

## 2. Test types (planned)
- Unit tests: `WallpaperColors.isLight()` fallback logic, `AppModel.key` uniqueness, `DrawerState` velocity threshold decisions.
- Instrumented / Compose UI tests: Dock icon press state, drawer open/close via gesture and `BackHandler`.
- Manual device verification (release build with R8):
  - Window-level `setBackgroundBlurRadius` rendering over live and static wallpapers (with `windowIsTranslucent="true"`).
  - Battery saver toggle behavior (live `addCrossWindowBlurEnabledListener` switch to scrim fallback).
  - Light vs dark wallpaper glass tint and system bar icon contrast updates.
  - Install/uninstall/update an app and confirm debounced `LauncherApps.Callback` reload.
  - Work profile badged icons.
  - Spotlight pull-down gesture, direction lock (down then up doesn't open drawer), keyboard rising after `> 0.9f`.
  - Calculator expressions (`12*(3+4)`, `2^10`, `15%`, `sqrt(144)`, `(2+3`) and non-matches (`2048`, `7-zip`).
  - App ranking (`gm` initials, `maps` word start, `chr` prefix).
  - `READ_CONTACTS` runtime prompt, contact tap opening lookup URI, web Go action, Home dismissal hiding keyboard.
  - Edit mode (long-press empty space, not icon/widget), widget picker, bind/configure flow, `✕` removal, persistence across force-stop.
  - Swipe conflict check over scrollable widgets vs empty space (`AndroidView` touch handoff to parent `draggable`).
  - Notification badges (`Enable badges` -> grant access -> red dot on dock + drawer -> clear on dismissal).
  - Provider app update keeping widget ID (showing "Widget unavailable" briefly if `getAppWidgetInfo()` returns `null`).
  - Drawer A–Z rail scrub (haptic tick, bubble position, jump to letter header, fade-out on release, no accidental drawer dismiss).
  - Drawer touch block (dragging on Search pill or tabs must not open Spotlight underneath).
  - Drawer `All Apps` / `Library` spring tab toggle, 2×2 preview icon direct launch, card background expanding `CategoryFolder` from card center, Back closing folder before drawer.
  - Home button resets drawer scroll position and closes open folder; Search pill opens Spotlight and closes drawer.
  - `GestureService` opt-in (`Enable lock gesture`), double-tap empty spot locks and keeps fingerprint/face unlock, double-tap on icon/widget does not lock, single tap in edit mode exits immediately.
  - `Swipe ↓ Alerts` mode (48dp threshold + > 1500 px/s flick, reversal cancels, swipe up still opens drawer, fallback from accessibility -> `expandNotificationsPanel()` -> Spotlight when disabled).
  - `Swipe ↓ Search` mode restores Spotlight and persists across force-stop.
  - Dock pins: long-press drawer/Library icon opens context menu without launching/opening folder, `Add to Dock` animates width, 5 pins shows disabled `"Dock is full"`, `App info` opens system details.
  - Dock reorder: long-press + drag sideways slides neighbours with haptic ticks, vertical drag doesn't trigger drawer/Spotlight, release without moving opens menu (`Remove from Dock`).
  - Dock persistence: order survives force-stop, clearing all pins stays empty with hint, uninstalling a pinned app drops it.
  - Home pages: first launch auto-seeds up to 16 apps onto page 0 (clearing all later stays empty), add apps via `＋ App` sheet and widgets via `＋ Widget`, drag to nearest free cell (ghost preview), edit-mode icon jiggle, widget bottom-end resize handle (ghost preview respects provider bounds & collisions), edge-hover flips pages, drag above grid removes item and deletes widget ID, exit edit mode compacts empty pages.
  - Gesture arbitration: horizontal page swipes never trigger Drawer/Search/Shade; long-press dragging a scrolling widget doesn't scroll it; long-press app without moving opens root context menu; Home press resets to page 0.
  - Settings sheet: open from edit-mode `Settings` pill, switch `Auto` / `Light` / `Dark` and verify glass tint + system bar icon contrast update and persist across force-stop, toggle swipe-down action, open Notification badges & Accessibility settings, dismiss via Back/Home/tap outside.

### Device & refresh-rate QA matrix (release build, ~2 hrs)
- Refresh rates: 60 Hz and 120 Hz. If blur chatters on 120 Hz, lower `WindowBackdropBlur(maxRadius = 24.dp)` or disable blur when `display.refreshRate > 90`.
- Wallpapers: light static, dark static, and live/animated wallpapers (confirm 300 ms debounce prevents glass tint thrashing).
- OS versions: Android 12, 13, 14, and 15 (check `isCrossWindowBlurEnabled`, `setBackgroundBlurRadius`, `expandNotificationsPanel()` fallback, and sideloaded restricted settings flow).
- Frame stats: `adb shell dumpsys gfxinfo com.example.glasslauncher framestats` during drawer swipe, Spotlight pull-down, page flip, and dock reorder.

## 3. Environment status
- Installed locally: `openjdk@17` (`/opt/homebrew/opt/openjdk@17`), `gradle` (`9.9.4`), `android-commandlinetools` (`/opt/homebrew/share/android-commandlinetools`), `platform-tools` (`adb`), `platforms;android-35`, `build-tools;35.0.0`, and auto-installed `build-tools;34.0.0`.
- First release build (`gradle :app:assembleRelease`) succeeded with R8 minification, resource shrinking, and `lintVitalRelease` (output: `app/build/outputs/apk/release/app-release.apk`, `2.2 MB`).

## 4. Critical flows
1. Set Glass Launcher as default HOME app -> Home displays wallpaper and floating dock.
2. Swipe up anywhere -> Blur/scrim ramps smoothly with drawer -> release above 50% or fast upward flick settles open.
3. Scroll grid down -> scroll back to top -> continue dragging down -> drawer drags down and closes on release/flick.
4. Open drawer -> tap app -> target app launches and drawer resets closed.
5. Open drawer -> press system Back or Home -> drawer springs closed.

## 5. Commands (once Gradle & Android SDK are configured)
- Unit tests: `./gradlew test`
- Lint: `./gradlew lint` (fix any `NewApi` or `Permission` warnings)
- Release build (required to evaluate smoothness): `./gradlew assembleRelease`
- Install via adb: `adb install -r app/build/outputs/apk/release/app-release.apk`
- Frame stats: `adb shell dumpsys gfxinfo com.example.glasslauncher framestats`

## 6. Done means
- Imports and build scripts verified with a clean release build (R8 enabled).
- Critical flows checked on a physical device or emulator.
- Known issues in `docs/AGENTS.md` / `docs/PRD.md` updated.
