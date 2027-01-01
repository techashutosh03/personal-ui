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

---

## 10. Vertical Bento Control Center, Tactile Rotary Focus Dial & Floating Now Bar (`v1.2.0`)

- **Files:** `ui/shade/GlassShade.kt`, `ui/shade/RotaryDialCard.kt`, `ui/home/NowBarPill.kt`, `ui/drawer/AppDrawer.kt`
- **How to use:**
  1. **Vertical Bento Control Center:** Swipe down on the **right half** of the home screen (or tap the top-right Glass Status Bar pill). Drag the two tall **Brightness** and **Media Volume** vertical pills up/down with your thumb, control playback from the compact left-side media card, or tap any of the 8 circular quick-toggle buttons (`Torch`, `Rotate`, `Sound`, `Lock`, `Timer`, `Launcher`, `Settings`, `One UI`).
  2. **Tactile Rotary Focus Timer Dial:** Inside Controls, tap the circular **Timer** toggle to reveal the radial dial. Drag around the ring (with haptic ticks per minute) or use `−` / `+` to set 1–60 minutes, then tap **Start** to watch the rolling odometer countdown.
  3. **Floating Now Bar (Above the Dock):** Sits cleanly above the floating dock on the home screen. Shows live **Now Playing** track + Play/Pause when audio is playing, active **Focus Timer** countdown when running, or **Today Brief** (date + notification count). Swipe sideways on the pill to switch modes.
  4. **Modern App Drawer Header:** Swipe up to see the bold **All apps** / **Library** header with a quick **Search** pill on the right.
- **What it performs:** Shares a single hoisted `MediaControllerState` and `FocusTimerState` across the home screen and control center with zero extra permissions, zero Material dependency, and 120Hz draw-phase responsiveness.


---

## 11. Liquid Glass, Hardware UI & Biometric App Lock (`v1.3.0`)

Every feasible non-root item from the 20-point OS wishlist is now live with **zero extra Gradle dependencies** (native Android APIs only):

- **Gyroscope-Lit Glass Rim (`ui/glass/GyroHighlight.kt`):** Tilting the phone subtly shifts a diagonal specular highlight across the Dock and detached Search bubble using `TYPE_GRAVITY` / `TYPE_ACCELEROMETER` (auto-pauses when not visible).
- **Uniform Icon Finishes (`data/prefs/LauncherPrefs.kt`, `ui/settings/SettingsSheet.kt`):** Switch every app icon across Home, Dock, and Drawer together between **Default**, **Dark**, **Tinted**, and **Clear** glass finishes.
- **Detached Round Glass Search Bubble (`ui/home/HomeScreen.kt`):** Floating circular Search button sitting right next to your thumb at the bottom right beside the Dock.
- **Dynamic Island / Live Activity Pill (`ui/home/DynamicIslandPill.kt`):** Appears in the center of `GlassStatusBar` whenever a Focus Timer is running or Media is playing; tap to jump straight into controls.
- **Volume-Button Bezel Press Feedback (`ui/common/BezelFeedback.kt`, `MainActivity.kt`):** Pressing Volume Up / Down inside the launcher pushes a subtle dark curve inward from the right screen edge beside the physical button.
- **StandBy Bedside Mode (`ui/standby/StandByOverlay.kt`):** Launch from **Settings → StandBy bedside clock** for a full-screen OLED black desk clock with date, battery %, and live Timer / Media chips.
- **Biometric App Lock (`data/BiometricAuth.kt`, `ui/menu/AppMenu.kt`):** Long-press any app → **Lock with biometrics** to protect it behind native Android Fingerprint / Face unlock (`BiometricPrompt`, zero dependencies).
- **Tap-to-Scroll-Top (`ui/drawer/AppDrawer.kt`):** Tap the **All apps** / **Library** drawer header to jump smoothly back to the top.
- **Micro-Haptics (`ui/common/Haptics.kt`):** Standardized tick, impact, confirm, and reject haptics ready across controls.

> **Kept out (OS / Root-only on non-rooted Android):** Replacing the system Keyguard lock screen (`#5`), overriding hardware power-button bezels inside third-party apps (`#13`), and replacing system-wide share sheets/photo pickers across all apps (`#20`) require root or a custom ROM.

---

## 12. Luxury Motion, Focus Modes, Command Palette & Quiet Digest (`v1.4.0`)

- **Spatial Parallax Depth (`HomeScreen.kt`):** Home apps and widgets subtly float forward on a 120Hz `graphicsLayer` depth plane driven by phone tilt (`LocalTilt`).
- **Live Ambient Time-of-Day Glass Tone (`ui/glass/AmbientTone.kt`):** Glass tint shifts quietly between **Dawn** (cool slate), **Day** (clean neutral), **Sunset** (subtle warm bronze), and **Night** (deep obsidian graphite).
- **Spotlight Command Palette (`SearchItem.kt`, `SearchState.kt`, `SearchOverlay.kt`):** Type instant commands directly in Spotlight:
  - `lock` · `torch` · `wifi` · `timer 15` (starts rotary dial) · `standby`
  - `default` · `dark` · `tinted` · `clear` (switches icon finish)
  - `work` · `personal` · `gym` · `sleep` (switches Focus Mode)
- **Focus Modes (`data/prefs/FocusMode.kt`):** One-tap cycle in **Control Center** or **Settings → Focus mode** (`All`, `Work`, `Personal`, `Gym`, `Sleep`) — updates icon finish and quiets non-priority notifications inside the Glass Shade.
- **Smart Quiet Notification Digest (`ui/shade/GlassShade.kt`):** Priority human messages (calls/SMS/messaging/email/calendar) float to the top; other apps collapse into a calm expandable **"Low priority (N)"** glass row (100% on-device, zero AI).
- **One-Thumb Radial Rotary App Dial (`ui/home/RadialAppDial.kt`):** **Long-press the bottom-right Search bubble** to fan out your top 6 frequent apps in a quarter-circle arc right under your thumb.
- **Auto-StandBy Charging Trigger (`LauncherRoot.kt`):** Automatically opens **OLED StandBy Bedside Clock** when charging sideways (landscape).
- **Monochrome Live Waveform Micro-Bar (`ui/common/WaveformBars.kt`):** Clean 4-bar animated equalizer inside **Dynamic Island** and **Now Bar** while media is playing.
- **Double-Tap Screen Off & On:**
  - **Screen Off:** Double-tap empty home space (`GestureService` → `GLOBAL_ACTION_LOCK_SCREEN`).
  - **StandBy Dim/Bright:** Double-tap inside **StandBy** to toggle between dim bedside mode and active mode.
  - **Screen On (true hardware wake):** Use **Settings → Double-tap to turn on screen** to enable Samsung's built-in wake gesture (non-root Android cannot wake a deep-sleeping screen from a launcher app).

---

## 13. Android Luxury Edition — Obsidian Navy & Champagne Gold (`v1.5.0`)

Redesigned all four core screens around a unified, grounded **Obsidian Navy (`#0B0E16` → `#141925`) + Champagne Gold (`#D9BC96`)** design system (`ui/glass/LuxuryTheme.kt`), zero neon glows, zero purple gradients:

1. **Lock / StandBy Screen (`ui/standby/StandByOverlay.kt`):** Oversized champagne-gold clock framed by concentric orbital rings, live frosted notification preview cards with gold hairline borders, bottom fingerprint emblem, and quick Camera / Dismiss buttons.
2. **Home Screen (`ui/home/LuxuryHeroRow.kt`, `HomeScreen.kt`, `Dock.kt`, `GlassStatusBar.kt`):** Top obsidian-gold Search bar pill, **2-column Bento Hero Row** (Glass Media Player + Live Month Calendar highlighting today in champagne gold), new **`IconFinish.Gold`** default monochrome gold icon finish, and gold-bordered floating Dock.
3. **Notification Shade (`ui/shade/GlassShade.kt`):** Top row of **4 circular champagne-gold quick toggles** (`Wi-Fi`, `Bluetooth`, `Rotate`, `Torch`), gold-bordered notification cards with Quiet Digest, and a bottom **Media Card with live champagne-gold waveform visualizer**.
4. **Control Panel (`ui/shade/GlassShade.kt`):** **2×3 Obsidian & Gold rounded pill toggles** (`Wi-Fi`, `Bluetooth`, `Flashlight`, `Auto-rotate`, `Luxury Focus`, `Focus Timer`), **two wide horizontal champagne-gold sliders** (Brightness & Media Volume), expandable **Rotary Focus Timer**, and a bottom **Quick Hub** card.

---

## 14. Luxury Edition Expansion — AOD, Volume HUD, Power Menu & Adaptive Blur (`v2.0.0`)

- **Always-On Display (AOD) (`ui/standby/AodOverlay.kt`):** Pure `#000000` OLED black display with thin champagne-gold outline ring, clock, date, battery %, tiny notification dots, and subtle pixel-shift anti-burn-in drift. Open via **Settings → Always-On Display (AOD)**.
- **Floating Vertical Edge Volume HUD (`ui/common/VolumeHudOverlay.kt`):** Liquid-fill champagne-gold vertical glass bar sliding in from the right screen edge whenever physical Volume Up/Down is pressed inside the launcher.
- **In-Screen Power Menu (`ui/shade/PowerMenuOverlay.kt`, `services/GestureService.kt`):** Tactile obsidian-gold pills for **Lock screen**, **System power menu** (`GLOBAL_ACTION_POWER_DIALOG`), **StandBy bedside clock**, and **Always-On Display (AOD)**. Open via **Settings → Power & Display Menu**.
- **Obsidian & Gold Settings Sheet (`ui/settings/SettingsSheet.kt`):** Reimagined with gold hairline glass cards, champagne-gold active segments/buttons, and high-contrast warm ivory typography.
- **Adaptive Blur Performance Toggle (`data/prefs/LauncherPrefs.kt`, `LauncherRoot.kt`):** Toggle live cross-window blur on/off from **Settings → Adaptive Blur** for maximum 120Hz smoothness and battery life on mid-range hardware.
- **App Drawer Bottom Search Pill (`ui/drawer/AppDrawer.kt`):** Floating one-handed obsidian-gold search bar anchored at the bottom of the App Drawer.
