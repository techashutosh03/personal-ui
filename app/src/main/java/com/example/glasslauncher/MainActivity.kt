package com.example.glasslauncher

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.example.glasslauncher.data.AppRepository
import com.example.glasslauncher.data.BiometricAuth
import com.example.glasslauncher.data.prefs.DockPins
import com.example.glasslauncher.data.prefs.FocusModePrefs
import com.example.glasslauncher.data.prefs.GesturePrefs
import com.example.glasslauncher.data.prefs.HomeLayout
import com.example.glasslauncher.data.prefs.LauncherPrefs
import com.example.glasslauncher.data.prefs.ThemePrefs
import com.example.glasslauncher.data.prefs.UsagePrefs
import com.example.glasslauncher.services.GestureService
import com.example.glasslauncher.ui.LauncherRoot
import com.example.glasslauncher.ui.drawer.DrawerState
import com.example.glasslauncher.ui.glass.AmbientTone
import com.example.glasslauncher.ui.glass.GlassDefaults
import com.example.glasslauncher.ui.glass.rememberWallpaperIsLight
import com.example.glasslauncher.ui.menu.AppMenuState
import com.example.glasslauncher.ui.search.ContactsSource
import com.example.glasslauncher.ui.search.SearchState
import com.example.glasslauncher.ui.shade.ShadeState
import com.example.glasslauncher.ui.widgets.WidgetController
import kotlinx.coroutines.flow.MutableSharedFlow

class MainActivity : ComponentActivity() {

    private val repo by lazy { AppRepository(applicationContext) }
    private val widgets by lazy { WidgetController(this) }
    private val gesturePrefs by lazy { GesturePrefs(this) }
    private val themePrefs by lazy { ThemePrefs(applicationContext, lifecycleScope) }
    private val focusModePrefs by lazy { FocusModePrefs(applicationContext, lifecycleScope) }
    private val launcherPrefs by lazy { LauncherPrefs(applicationContext, lifecycleScope) }
    private val usagePrefs by lazy { UsagePrefs(applicationContext, lifecycleScope) }
    private val layout by lazy { HomeLayout(applicationContext, lifecycleScope) }
    private val pins by lazy { DockPins(applicationContext, repo.apps, lifecycleScope) }
    private val menu = AppMenuState()
    private val homePressed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val pendingShadeTab = MutableSharedFlow<Int>(extraBufferCapacity = 2)
    private var volumePulseTick by mutableIntStateOf(0)
    private var volumePulseUp by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false

        repo.start()
        handleShadeIntent(intent)

        setContent {
            val apps by repo.apps.collectAsState()
            val wallpaperIsLight = rememberWallpaperIsLight()
            val effectiveIsLight = themePrefs.resolveIsLight(wallpaperIsLight)

            val view = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = effectiveIsLight
                    isAppearanceLightNavigationBars = effectiveIsLight
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.statusBars())
                }
            }

            val glass = remember(effectiveIsLight) {
                val base = GlassDefaults.style(dark = !effectiveIsLight)
                base.copy(tint = AmbientTone.glassTint(dark = !effectiveIsLight))
            }

            val scope = rememberCoroutineScope()
            val drawer = remember { DrawerState(scope) }
            val search = remember {
                SearchState(scope, ContactsSource(applicationContext), repo.apps, usagePrefs, launcherPrefs)
            }
            val shade = remember { ShadeState(scope) }
            var settingsOpen by remember { mutableStateOf(false) }
            var standByOpen by remember { mutableStateOf(false) }
            val iconPacks = remember(apps) { repo.installedIconPacks() }

            LaunchedEffect(launcherPrefs.gridPreset, layout.loaded) {
                layout.setGrid(launcherPrefs.gridPreset.cols, launcherPrefs.gridPreset.rows)
            }
            LaunchedEffect(launcherPrefs.iconPackPackage) {
                repo.setIconPack(launcherPrefs.iconPackPackage)
            }
            LaunchedEffect(search) { search.run() }
            LaunchedEffect(Unit) {
                homePressed.collect {
                    drawer.close()
                    search.close()
                    shade.close()
                    widgets.editing = false
                    widgets.pickerOpen = false
                    settingsOpen = false
                    standByOpen = false
                    menu.dismiss()
                }
            }
            LaunchedEffect(Unit) {
                pendingShadeTab.collect { tab ->
                    drawer.close()
                    search.close()
                    settingsOpen = false
                    menu.dismiss()
                    shade.open(tab = tab)
                }
            }
            LaunchedEffect(Unit) {
                GestureService.shadeRequests.collect { tab ->
                    drawer.close()
                    search.close()
                    settingsOpen = false
                    menu.dismiss()
                    shade.open(tab = tab)
                }
            }

            LauncherRoot(
                apps = apps,
                iconPacks = iconPacks,
                glass = glass,
                drawer = drawer,
                search = search,
                shade = shade,
                widgets = widgets,
                gesturePrefs = gesturePrefs,
                themePrefs = themePrefs,
                focusModePrefs = focusModePrefs,
                launcherPrefs = launcherPrefs,
                usagePrefs = usagePrefs,
                layout = layout,
                pins = pins,
                menu = menu,
                settingsOpen = settingsOpen,
                standByOpen = standByOpen,
                volumePulseTick = volumePulseTick,
                volumePulseUp = volumePulseUp,
                onOpenSettings = { settingsOpen = true },
                onCloseSettings = { settingsOpen = false },
                onOpenStandBy = { standByOpen = true },
                onCloseStandBy = { standByOpen = false },
                onAppInfo = repo::showInfo,
                onLaunch = { app ->
                    if (launcherPrefs.isLocked(app.key)) {
                        BiometricAuth.authenticate(
                            activity = this@MainActivity,
                            title = "Unlock ${app.label}",
                            subtitle = "Verify your identity to open",
                            onSuccess = {
                                usagePrefs.recordLaunch(app.key)
                                repo.launch(app)
                            },
                        )
                    } else {
                        usagePrefs.recordLaunch(app.key)
                        repo.launch(app)
                    }
                },
            )
        }
    }

    // Widgets only update while the host is listening.
    override fun onStart() {
        super.onStart()
        widgets.startListening()
    }

    override fun onStop() {
        widgets.stopListening()
        super.onStop()
    }

    // AppWidgetHost's configure flow reports back through the classic callback.
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        widgets.onActivityResult(requestCode, resultCode)
    }

    /** Home pressed while we're already in front: return to the home page, or open requested shade tab. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!handleShadeIntent(intent)) {
            layout.resetToFirstPage()
            homePressed.tryEmit(Unit)
        }
    }

    private fun handleShadeIntent(intent: Intent?): Boolean {
        val tab = intent?.getIntExtra(GestureService.EXTRA_OPEN_SHADE_TAB, -1) ?: -1
        if (tab == 0 || tab == 1) {
            intent?.removeExtra(GestureService.EXTRA_OPEN_SHADE_TAB)
            pendingShadeTab.tryEmit(tab)
            return true
        }
        return false
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            volumePulseUp = (keyCode == KeyEvent.KEYCODE_VOLUME_UP)
            volumePulseTick++
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        repo.stop()
        super.onDestroy()
    }
}
