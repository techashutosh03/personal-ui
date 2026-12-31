# Glass Launcher — Feature Guide & Documentation

Every feature in this guide runs **100% on stock, non-rooted Android** (including Samsung Galaxy A15 5G / One UI), keeps **full Google Play Store & Play Integrity compatibility**, uses **zero Material library bloat**, and preserves the **2.4 MB** R8-minified release footprint.

> **Excluded by design (root / custom ROM required):** Full OS `SurfaceFlinger` blur overrides, privileged `Launcher3` Quickstep Recents, `LMOFreeform` OS floating windows, `FaceUnlock`, `GameSpace` kernel hooks, and `Seedvault` full-system backup were intentionally **not** added because they require unlocking the bootloader or flashing a custom ROM (which trips Samsung Knox and breaks banking apps).

---

## 1. Custom Glass Status Bar, Notification Shade & Quick Controls

- **Files:** `ui/home/GlassStatusBar.kt`, `ui/shade/GlassShade.kt`, `ui/shade/SystemControls.kt`, `ui/shade/ShadeIcons.kt`, `services/BadgeListenerService.kt`, `services/BadgeStore.kt`
- **How to use:**
  1. On the home screen, the stock status bar is replaced by two frosted glass pills below the camera cutout: tap the **top-left pill** (clock + notification count) for **Notifications**, or the **top-right pill** (Wi-Fi + battery % + sliders) for **Quick Controls**.
  2. You can also **swipe down on the left half** of the home screen for **Glass Notifications**, or **swipe down on the right half** for **Glass Quick Controls** (enabled by default; toggleable in **Settings** -> **Swipe down on home**).
  3. Switch between **Notifications** (tap to open, swipe horizontally or tap **✕** to dismiss, tap **Clear all** to clear dismissible alerts) and **Controls** (Internet panel, Bluetooth settings, Flashlight toggle, Auto-rotate toggle, Sound panel, Lock screen, Brightness slider, Media volume slider).
  4. Tap the top-right stock-shade button (or **Open Samsung shade**) whenever you want One UI's system shade.
- **What it performs:** Reads active notifications via `NotificationListenerService`, controls flashlight via `CameraManager.setTorchMode`, adjusts media volume via `AudioManager`, adjusts brightness and auto-rotate via `Settings.System` (when **Modify system settings** is granted), and locks the screen via `GestureService`.

---

## 2. Live Media Playback Controls

- **Files:** `ui/shade/MediaControls.kt`, `ui/shade/GlassShade.kt`
- **How to use:**
  1. Make sure **Notification badges & media** is enabled in **Settings** (one-time Android Notification Access toggle).
  2. Play music, podcasts, or video in any app (Spotify, YouTube Music, etc.) and swipe down to open the **Glass Shade**.
  3. A **Now Playing** glass card appears automatically at the top of both **Notifications** and **Controls**. Tap **Previous / Play-Pause / Next**, or tap the album art/title to jump straight into the media app.
- **What it performs:** Subscribes to `MediaSessionManager.getActiveSessions(...)` using your existing `BadgeListenerService` token (**zero new permissions**), rendering live album art, track title, artist, and play/pause state in real time.

---

## 3. User-Created Home Screen Folders (Drag-to-Combine)

- **Files:** `data/prefs/HomeLayout.kt`, `ui/home/HomePager.kt`, `ui/home/HomeFolderOverlay.kt`, `ui/home/HomeScreen.kt`
- **How to use:**
  1. **Create a folder:** Long-press any app icon on the home screen and drag it directly on top of another app icon. When the glass highlight ring appears, release to combine both apps into a 2×2 preview folder.
  2. **Add more apps:** Drag any other home app onto an existing folder.
  3. **Open & rename:** Tap a folder to expand it with a spring animation. Tap the folder title at the top to rename it inline.
  4. **Remove apps:** Tap **Edit** inside an open folder, then tap any app's red **−** badge to remove it. Removing down to 1 app automatically unwraps the folder back into a normal app icon.
- **What it performs:** Stores `HomeFolder` records (`F|id|title|keys|page|col|row`) in DataStore, reconciles uninstalled apps automatically on launch, and keeps all home pages compacted when exiting edit mode.

---

## 4. Configurable Home Grid Size (`4×5`, `4×6`, `5×5`, `5×6`)

- **Files:** `data/prefs/LauncherPrefs.kt`, `data/prefs/HomeLayout.kt`, `ui/home/HomePager.kt`, `ui/settings/SettingsSheet.kt`
- **How to use:**
  1. Long-press empty home space -> tap **Settings**.
  2. Under **Home grid**, select `4×5`, `4×6`, `5×5`, or `5×6`.
- **What it performs:** Updates the home pager grid dimensions immediately and persists the choice in DataStore. If you shrink the grid (e.g., from `5×6` to `4×5`), any out-of-bounds apps, folders, or widgets are safely reflowed into the nearest free cells so nothing is lost.

---

## 5. Offline Frequent-Apps Prediction (Zero-Permission)

- **Files:** `data/prefs/UsagePrefs.kt`, `ui/search/SearchState.kt`, `ui/drawer/AppDrawer.kt`, `MainActivity.kt`
- **How to use:**
  1. Use Glass Launcher normally — every app you launch is tracked locally on-device.
  2. Open **Spotlight** (swipe down when set to Search, or tap the drawer's **Search** bar): your top 5 predicted apps appear immediately before you even type.
  3. Swipe up to open the **App Drawer**: your top 4 predicted apps appear in a **Frequent** row above the A–Z list.
- **What it performs:** Maintains a tiny DataStore launch counter with a 7-day exponential recency boost (`count * (1 + 2 * exp(-age / 7d))`). Runs 100% offline with **no `PACKAGE_USAGE_STATS` permission** and **zero background polling**.

---

## 6. Hidden Apps Management

- **Files:** `data/prefs/LauncherPrefs.kt`, `ui/menu/AppMenu.kt`, `ui/drawer/AppDrawer.kt`, `ui/settings/SettingsSheet.kt`
- **How to use:**
  1. **Hide an app:** Long-press any app in the App Drawer, Home screen, or Dock -> tap **Hide from drawer**.
  2. **Unhide an app:** Open **Settings** -> **Hidden apps** -> tap **Manage** -> tap **Unhide** next to any app (or search for it in Spotlight).
- **What it performs:** Persists hidden app keys in DataStore and filters them out of `All Apps`, `Library`, and the `Frequent` rows while keeping the apps installed and launchable via Spotlight search.

---

## 7. Third-Party Icon Packs & Custom Icon Shapes

- **Files:** `data/IconPackLoader.kt`, `data/AppRepository.kt`, `data/prefs/LauncherPrefs.kt`, `ui/home/Dock.kt`, `ui/home/HomePager.kt`, `AndroidManifest.xml`
- **How to use:**
  1. **Icon Shape:** Open **Settings** -> **Icon shape** -> pick **System**, **Squircle**, **Circle**, or **Rounded**. All icons across Home, Folders, and Dock clip cleanly to the chosen shape.
  2. **Icon Pack:** Install any standard Play Store icon pack (ADW / Nova / Go compatible). Open **Settings** -> **Icon pack** -> tap **Cycle** to switch between System icons and any installed pack.
- **What it performs:** Discovers installed icon packs via `<queries>` intents (no `QUERY_ALL_PACKAGES`), parses `appfilter.xml` off the main thread on `Dispatchers.Default`, and caches themed bitmaps in an `LruCache` so scrolling and swiping stay 120Hz-smooth.

---

## 8. JSON Backup & Restore (Storage Access Framework)

- **Files:** `data/prefs/LauncherBackup.kt`, `ui/settings/SettingsSheet.kt`
- **How to use:**
  1. Open **Settings** -> scroll to **Backup & restore**.
  2. Tap **Export JSON** to save `glass-launcher-backup.json` anywhere on your phone or Google Drive.
  3. Tap **Import JSON** and pick a saved backup file to restore your settings, theme, grid size, icon shape, icon pack, hidden apps, dock pins, and home screen apps/folders.
- **What it performs:** Uses Android's built-in `org.json` and Storage Access Framework (`CreateDocument` / `OpenDocument`) — **zero storage permissions** and **zero extra dependencies**. *(Note: Android system widgets cannot be transferred across reinstalls because `AppWidgetId`s are host-instance specific, so existing live widgets are preserved while apps and folders restore.)*

---

## 9. ART Baseline Profile (`androidx.profileinstaller`)

- **Files:** `app/src/main/baseline-prof.txt`, `app/build.gradle.kts`
- **How to use:** Automatic — no user setup required.
- **What it performs:** Compiles hot startup, HomePager, Dock, AppDrawer, Spotlight, and GlassShade classes/methods into a binary ART profile inside the APK so Android ahead-of-time (AOT) compiles them at install time, eliminating first-swipe JIT frame drops on mid-range SoCs like the Galaxy A15 5G.
