package com.example.glasslauncher

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.example.glasslauncher.data.AppRepository
import com.example.glasslauncher.data.prefs.DockPins
import com.example.glasslauncher.data.prefs.GesturePrefs
import com.example.glasslauncher.data.prefs.HomeLayout
import com.example.glasslauncher.data.prefs.ThemePrefs
import com.example.glasslauncher.ui.LauncherRoot
import com.example.glasslauncher.ui.drawer.DrawerState
import com.example.glasslauncher.ui.glass.GlassDefaults
import com.example.glasslauncher.ui.glass.rememberWallpaperIsLight
import com.example.glasslauncher.ui.menu.AppMenuState
import com.example.glasslauncher.ui.search.ContactsSource
import com.example.glasslauncher.ui.search.SearchState
import com.example.glasslauncher.ui.widgets.WidgetController
import kotlinx.coroutines.flow.MutableSharedFlow

class MainActivity : ComponentActivity() {

    private val repo by lazy { AppRepository(applicationContext) }
    private val widgets by lazy { WidgetController(this) }
    private val gesturePrefs by lazy { GesturePrefs(this) }
    private val themePrefs by lazy { ThemePrefs(applicationContext, lifecycleScope) }
    private val layout by lazy { HomeLayout(applicationContext, lifecycleScope) }
    private val pins by lazy { DockPins(applicationContext, repo.apps, lifecycleScope) }
    private val menu = AppMenuState()
    private val homePressed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false

        repo.start()

        setContent {
            val apps by repo.apps.collectAsState()
            val wallpaperIsLight = rememberWallpaperIsLight()
            val effectiveIsLight = themePrefs.resolveIsLight(wallpaperIsLight)

            val view = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = effectiveIsLight
                    isAppearanceLightNavigationBars = effectiveIsLight
                }
            }

            val glass = remember(effectiveIsLight) { GlassDefaults.style(dark = !effectiveIsLight) }

            val scope = rememberCoroutineScope()
            val drawer = remember { DrawerState(scope) }
            val search = remember {
                SearchState(scope, ContactsSource(applicationContext), repo.apps)
            }
            var settingsOpen by remember { mutableStateOf(false) }
            LaunchedEffect(search) { search.run() }
            LaunchedEffect(Unit) {
                homePressed.collect {
                    drawer.close()
                    search.close()
                    widgets.editing = false
                    widgets.pickerOpen = false
                    settingsOpen = false
                    menu.dismiss()
                }
            }

            LauncherRoot(
                apps = apps,
                glass = glass,
                drawer = drawer,
                search = search,
                widgets = widgets,
                gesturePrefs = gesturePrefs,
                themePrefs = themePrefs,
                layout = layout,
                pins = pins,
                menu = menu,
                settingsOpen = settingsOpen,
                onOpenSettings = { settingsOpen = true },
                onCloseSettings = { settingsOpen = false },
                onAppInfo = repo::showInfo,
                onLaunch = repo::launch,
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

    /** Home pressed while we're already in front: return to the home page. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        layout.resetToFirstPage()
        homePressed.tryEmit(Unit)
    }

    override fun onDestroy() {
        repo.stop()
        super.onDestroy()
    }
}
