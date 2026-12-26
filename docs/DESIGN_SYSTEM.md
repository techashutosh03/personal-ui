# Design System

## 1. Direction
Style: Translucent glass over live system wallpaper
Mood: Quiet, tactile, responsive
Principles:
- Keep chrome minimal and grounded in the wallpaper tone; let app icons carry color.
- Avoid Material defaults; use only Compose `foundation` (`BasicText`) and custom `glassCard` surfaces.
- Animate strictly in the draw phase (`graphicsLayer`, `drawBehind`) to prevent recomposition during gestures.

## 2. Brand
Name: Glass Launcher
Logo rules: Uses `@mipmap/ic_launcher` (to be supplied with Android resources).
Voice: Short, plain labels (`Search`, app names). No marketing copy or emoji labels.

## 3. Colours
Glass styling adapts dynamically to wallpaper luminance (`GlassDefaults.style(dark)`):

Dark glass (`dark = true`, for dark/busy wallpapers):
- Tint: `#000000` at 20% alpha
- Border: `#FFFFFF` at 10% alpha
- Top highlight: `#FFFFFF` at 22% alpha

Light glass (`dark = false`, for light wallpapers):
- Tint: `#FFFFFF` at 16% alpha
- Border: `#FFFFFF` at 30% alpha
- Top highlight: `#FFFFFF` at 60% alpha

`ControlGlass` (`ui/glass/ControlGlass.kt`, for pills, picker sheet, remove/unavailable chrome):
- Tint: `#000000` at 42% alpha (picker sheet overrides to 55% alpha)
- Border: `#FFFFFF` at 14% alpha
- Top highlight: `#FFFFFF` at 28% alpha
- Corner radius: `20.dp` (picker sheet overrides to `24.dp`)

Badge bubble:
- Fill: `#FF3B30` (`CircleShape`, `20.dp` min size, `1.dp` white 35% border)

Scrim (app drawer backdrop):
- Blur enabled: `#000000` up to 28% alpha
- Blur disabled fallback: `#000000` up to 62% alpha

Text:
- Drawer app label: `#FFFFFF` with soft drop shadow (`#000000` at 50% alpha, offset `0, 1`, blur radius `4f`)
- Search placeholder: `#FFFFFF` at 70% alpha

*(Note: When refining light-wallpaper support, ensure label/placeholder text and system bar icons maintain accessible >= 4.5:1 contrast.)*

## 4. Typography
Font: System default sans-serif (via `BasicText` / `TextStyle`)
- Drawer search placeholder: `16.sp`, regular
- Drawer app label: `12.sp`, centered, single line with ellipsis
- Search overlay: Input `17.sp`, placeholder `17.sp`, row title `16.sp`, calc result `24.sp`, subtitle `13.sp`, section header `11.sp` (`letterSpacing = 0.8.sp`, uppercase — flagged for future polish)

## 5. Spacing
Base unit: `4.dp`
Current slice values:
- Screen horizontal padding: `16.dp`
- Dock outer padding: `16.dp` horizontal, `12.dp` vertical
- Dock height: `84.dp` *(note: with `56.dp` icons, consider `88.dp` in a future polish pass to align internal padding strictly to `16.dp` on the 4dp grid)*
- Drawer search bar height: `48.dp`, `12.dp` top/bottom spacing
- App grid vertical spacing: `20.dp`
- Icon-to-label gap: `6.dp` *(consider `8.dp` in a future 4dp grid polish pass)*
- Label horizontal padding: `4.dp`

## 6. Corners and depth
- Dock / default `GlassStyle` corner radius: `20.dp` (`RoundedCornerShape`; true continuous squircle `Shape` deferred)
- Search bar corner radius: `16.dp`
- Border: `1.dp` visible inner edge (`2.dp` stroke clipped to shape) with vertical gradient highlight (`0.0f` highlight -> `0.35f` border -> `1.0f` border at 50% alpha)
- Depth: Translucent surface tint, inner light-source edge stroke, and window-level `setBackgroundBlurRadius` (max `32.dp`) — no neon glows or colored shadows.

## 7. Components
- `FloatingDock`: Full-width row inside `navigationBarsPadding()`, up to 5 icons, evenly spaced.
- `AppIcon`: `56.dp` badged adaptive-masked icon bitmap with zero-recomposition `Animatable` spring press scale (`0.88f` pressed, `1f` idle).
- `Search` pill (placeholder): `48.dp` tall `glassCard` with `16.dp` corner radius and horizontal padding.

## 8. States
- Closed drawer: Composed off-screen (`translationY = size.height`), receives no touches.
- Dragging drawer: Progress tracks finger 1:1; home layer scales down slightly (`1 - 0.06 * p`) and fades out (`1 - p`).
- Pressed icon: Scales smoothly to `0.88f` with `Motion.IconPress`.
- Blur unavailable: Falls back to `0.62f` black scrim.

## 9. Icons
Source: System `LauncherActivityInfo.getBadgedIcon(0)` rasterized once off the main thread to `56.dp` bitmap.
UI icons: None in current slice (future icons should use a single consistent vector set).

## 10. Motion
All springs centralized in `ui/Motion.kt`:
- `Motion.Drawer`: `spring(dampingRatio = 0.86f, stiffness = 380f)`
- `Motion.Search`: `spring(dampingRatio = 0.82f, stiffness = 420f)`
- `Motion.IconPress`: `spring(dampingRatio = 0.6f, stiffness = 500f)`
- `Motion.ContentSize`: `spring<IntSize>(dampingRatio = 0.9f, stiffness = 500f)`
- `Motion.Folder`: `spring(dampingRatio = 0.78f, stiffness = 360f)`
- `Motion.Bubble`: `spring(dampingRatio = 0.7f, stiffness = 700f)`
- `Motion.Reorder`: `spring(dampingRatio = 0.8f, stiffness = 500f)`
- `Motion.Menu`: `spring(dampingRatio = 0.75f, stiffness = 600f)`

## 11. Accessibility
- Every `AppIcon` sets `contentDescription = app.label`.
- `BackHandler` closes the drawer when open/opening.
- System bar icons dynamically match wallpaper luminance (`isAppearanceLightStatusBars` / `isAppearanceLightNavigationBars`), with `isNavigationBarContrastEnforced = false` on API 29+.
- Future: Add dark-text contrast mode on light wallpapers for drawer labels/search text and semantic roles on interactive search bar.
