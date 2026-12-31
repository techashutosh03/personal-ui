# Database

## 1. Engine
Database:
- **Jetpack DataStore Preferences** (`name = "dock_pins"`, key `"pins"`): newline-delimited ordered list of `AppModel.key` values. `null` = uncustomized (defaults to first 4 apps), `""` = explicitly empty dock.
- **Jetpack DataStore Preferences** (`name = "home_layout"`, keys `"items"` and `"seeded"`): newline-delimited pipe-encoded records (`A|appKey|page|col|row`, `F|folderId|title|key1,key2,...|page|col|row`, and `W|widgetId|page|col|row|spanX|spanY`), plus boolean `"seeded"` flag so first-run auto-seeding runs once and never re-populates a user-cleared home screen.
- **Jetpack DataStore Preferences** (`name = "launcher_prefs"`, keys `"grid_preset"`, `"icon_shape"`, `"icon_pack"`, `"hidden_apps"`): stores `GridPreset` (`Compact4x5`, `Tall4x6`, `Wide5x5`, `Dense5x6`), `IconShapeOption` (`System`, `Squircle`, `Circle`, `Rounded`), third-party icon pack package name, and newline-delimited hidden app keys.
- **Jetpack DataStore Preferences** (`name = "app_usage"`, key `"stats"`): newline-delimited pipe-encoded offline launch records (`appKey|count|lastLaunchMs`) for zero-permission frequent-app prediction.
- **Jetpack DataStore Preferences** (`name = "theme_prefs"`, key `"glass_theme"`): `GlassTheme` enum name (`Auto` / `Light` / `Dark`, default `Auto`).
- **JSON Backup/Restore (`LauncherBackup`)**: versioned JSON export/import via Android Storage Access Framework (`CreateDocument` / `OpenDocument`) covering theme, swipe-down, grid preset, icon shape, icon pack, hidden apps, dock pins, and home apps/folders.
- **`SharedPreferences`** (`"widgets"`, `MODE_PRIVATE`): comma-separated `AppWidget` IDs (`key = "ids"`).
- **`SharedPreferences`** (`"gestures"`, `MODE_PRIVATE`): `SwipeDownAction` enum name (`key = "swipe_down"`, default `Spotlight`).
App list, badge counts, and service connection state live in memory (`StateFlow`).
Planned: Migrate `"widgets"` and `"gestures"` into DataStore if desired.

## 2. Naming rules
- Data models live in `data/` using Kotlin `data class` conventions (`PascalCase` types, `camelCase` properties).
- Unique item keys follow `"${component.flattenToShortString()}#${user.hashCode()}"`.

## 3. Stored entities (planned)
No persistent tables yet. Planned DataStore preferences (to be finalized before implementation):
- Dock pin order (list of serialized `AppModel.key` / component + user identifiers)
- Layout / grid settings (if requested)

## 4. Current in-memory model
`AppModel`:
- `label: String` — display name from `LauncherActivityInfo`
- `component: ComponentName` — activity target
- `user: UserHandle` — personal or work profile owner
- `icon: ImageBitmap` — badged icon rasterized at `56.dp`
- `category: AppCategory` — derived from `ApplicationInfo.category`, `FLAG_IS_GAME`, package keyword heuristics, or `FLAG_SYSTEM`
- `key: String` — unique stable key for Compose `LazyVerticalGrid` and `key(...)`

## 5. Constraints & validation
- Icons and labels are read directly from the OS `LauncherApps` API.
- Sorting is case-insensitive alphabetical by `label.lowercase()`.

## 6. Sensitive fields
- No credentials, tokens, or personal user records are stored or transmitted.
- `android:allowBackup="true"` is currently set in `AndroidManifest.xml`; revisit before storing sensitive state.

## 7. Changing the schema
When DataStore preferences are introduced, document keys, defaults, and migration behavior here before adding code in `data/prefs/`.
