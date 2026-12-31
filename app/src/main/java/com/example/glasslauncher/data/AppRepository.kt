package com.example.glasslauncher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.os.UserHandle
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class AppRepository(private val context: Context) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val iconPacks = IconPackLoader(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var reloadJob: Job? = null
    @Volatile private var activeIconPack: String? = null

    private val _apps = MutableStateFlow<List<AppModel>>(emptyList())
    val apps: StateFlow<List<AppModel>> = _apps

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: UserHandle) = scheduleReload()
        override fun onPackageChanged(packageName: String, user: UserHandle) = scheduleReload()
        override fun onPackageRemoved(packageName: String, user: UserHandle) = scheduleReload()
        override fun onPackagesAvailable(
            packageNames: Array<out String>, user: UserHandle, replacing: Boolean,
        ) = scheduleReload()
        override fun onPackagesUnavailable(
            packageNames: Array<out String>, user: UserHandle, replacing: Boolean,
        ) = scheduleReload()
    }

    fun start() {
        launcherApps.registerCallback(callback)
        scheduleReload(delayMs = 0)
    }

    fun stop() {
        launcherApps.unregisterCallback(callback)
        scope.cancel()
    }

    private fun scheduleReload(delayMs: Long = 400) {
        reloadJob?.cancel()
        reloadJob = scope.launch { delay(delayMs); reload() }
    }

    fun setIconPack(packageName: String?) {
        val clean = packageName?.takeIf { it.isNotBlank() }
        if (activeIconPack == clean) return
        activeIconPack = clean
        scheduleReload(delayMs = 0)
    }

    fun installedIconPacks(): List<IconPackInfo> = iconPacks.listInstalledPacks()

    private suspend fun reload() = withContext(Dispatchers.Default) {
        val iconPx = (56 * context.resources.displayMetrics.density).roundToInt()
        iconPacks.prepare(activeIconPack)
        _apps.value = launcherApps.profiles
            .flatMap { user ->
                launcherApps.getActivityList(null, user).map { info ->
                    val ai = info.applicationInfo
                    val themed = iconPacks.loadIcon(info.componentName, iconPx)?.asImageBitmap()
                    val icon = themed ?: info.getBadgedIcon(0).toBitmap(iconPx, iconPx).asImageBitmap()
                    AppModel(
                        label = info.label.toString(),
                        component = info.componentName,
                        user = user,
                        icon = icon,
                        category = AppCategory.classify(info.componentName.packageName, ai.category, ai.flags),
                    )
                }
            }
            .sortedBy { it.label.lowercase() }
    }

    fun launch(app: AppModel) {
        launcherApps.startMainActivity(app.component, app.user, null, null)
    }

    fun showInfo(app: AppModel) {
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
    }
}
