# Code Style

## 1. Principles
- Readable, minimal, zero-bloat Kotlin/Compose code.
- No Material dependency; prefer `androidx.compose.foundation` primitives.
- Keep animations in the draw phase (`graphicsLayer`, `drawBehind`, `drawWithCache`) to avoid recomposition during gestures.
- Do not add DI frameworks or unnecessary abstractions.

## 2. Naming
- Packages: `com.example.glasslauncher.<layer>` (`data`, `ui`, `ui.glass`, `ui.home`, `ui.drawer`, `ui.search`, `ui.widgets`, `services`).
- Composables: `PascalCase` (`FloatingDock`, `AppIcon`, `AppDrawer`, `LauncherRoot`, `WindowBackdropBlur`).
- State holders & models: `PascalCase` with `@Immutable` or `@Stable` annotations where appropriate (`AppModel`, `GlassStyle`, `DrawerState`).
- Helpers & remember functions: `camelCase` (`rememberBlurEnabled`, `rememberWallpaperIsLight`, `Modifier.glassCard`).
- Motion specs: centralized properties inside `object Motion`.

## 3. Folders and imports
- Match directory layout to package names under `app/src/main/java/com/example/glasslauncher/`.
- Keep platform-specific APIs (`LauncherApps`, `WallpaperManager`, `WindowManager`) isolated in `data/` or `ui/glass/`.

## 4. Components and functions
- One focused responsibility per file.
- Always key dynamic lists (`key(app.key)` in dock, `key = { it.key }` and `contentType = { "app" }` in `LazyVerticalGrid`).
- Use `remember` and `derivedStateOf` intentionally to prevent wasted work.

## 5. Error handling & version guards
- Guard API 31+ APIs (`isCrossWindowBlurEnabled`, `setBackgroundBlurRadius`, `HINT_SUPPORTS_DARK_TEXT`) behind `Build.VERSION.SDK_INT >= 31`.
- Handle `null` `WallpaperColors` and non-Activity contexts safely.

## 6. Comments
- Explain **why** (e.g., why `2.dp` stroke yields `1.dp` visible edge, why drawer stays composed off-screen, why `setBackgroundBlurRadius` is used instead of `RenderEffect` or `window.attributes`).
- Mark deferred pieces with concise `// Next:` or `// later:` comments.

## 7. Do / Don't
- Do: Reuse `GlassDefaults.style`, `Modifier.glassCard`, `Motion.*`, and `AppIcon`.
- Do: Verify performance on release builds with R8.
- Don't: Add Material dependencies, `QUERY_ALL_PACKAGES`, or `MANAGE_EXTERNAL_STORAGE`.
- Don't: Judge Compose smoothness on debug builds.
