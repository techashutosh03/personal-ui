# Security

## 1. Authentication
Not applicable — local on-device Android launcher with no accounts or backend.

## 2. Authorization & Permissions
Principles: least-privilege public Android APIs only.
- Package visibility: Uses `<queries>` for `MAIN` / `LAUNCHER` intents instead of `QUERY_ALL_PACKAGES`.
- Wallpaper adaptation: Uses `WallpaperManager.getWallpaperColors(...)` instead of reading wallpaper pixels via `MANAGE_EXTERNAL_STORAGE`.
- Contacts search: Requests runtime `READ_CONTACTS` permission only when the user taps "Allow contacts"; `ContactsSource` handles `SecurityException` if revoked mid-query.
- No network permissions requested (web search delegates to the browser via `ACTION_VIEW` intent).
- Future optional features:
  - Double-tap to lock: AccessibilityService (`GLOBAL_ACTION_LOCK_SCREEN`) rather than device-admin `lockNow()`.
  - Notification badges: `NotificationListenerService` (user opt-in in system settings).

## 3. Secrets
- No API keys, tokens, or backend secrets exist in this repository.
- Never commit signing keystores or local `local.properties` paths containing credentials.

## 4. Exported components
- `MainActivity` is `android:exported="true"` as required to handle `android.intent.action.MAIN` + `android.intent.category.HOME` + `android.intent.category.DEFAULT`.
- `EXPAND_STATUS_BAR` (normal permission, no runtime prompt): used only by the wrapped `StatusBarManager.expandNotificationsPanel()` fallback.
- `GestureService` (`AccessibilityService`): `canRetrieveWindowContent="false"`, zero `accessibilityEventTypes`, exists solely for `GLOBAL_ACTION_LOCK_SCREEN` and `GLOBAL_ACTION_NOTIFICATIONS` (user opt-in; note Play Store policy restricts non-accessibility uses of this API).
- `BadgeListenerService` is `android:exported="true"` with `android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"` as required by Android; requires explicit user opt-in in Notification access settings.
- Widget hosting requires no extra `<uses-permission>`; non-system launchers show the system `ACTION_APPWIDGET_BIND` consent dialog.
- `excludeFromRecents="true"`, `stateNotNeeded="true"`, `clearTaskOnLaunch="true"`, `taskAffinity=""`, and `launchMode="singleTask"` match standard Android launcher security/lifecycle conventions.

## 5. Data protection
- Installed app list and icons remain strictly in memory and are never logged or exported.

## 6. Logging
- No runtime logging of installed packages or user activity.

## 7. Checklist
- [x] No `QUERY_ALL_PACKAGES` permission
- [x] No `MANAGE_EXTERNAL_STORAGE` permission
- [x] No `INTERNET` permission
- [x] No secrets committed
- [ ] Review `allowBackup` flag before persisting user preferences
- [ ] Review R8/ProGuard rules once release builds are configured
