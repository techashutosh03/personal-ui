package com.example.glasslauncher.ui.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

/**
 * Owns the AppWidgetHost and the persisted widget list. Lives as long as the Activity.
 * It also holds the two bits of home UI state (edit mode, picker) so MainActivity can
 * reset them when Home is pressed.
 */
@Stable
class WidgetController(private val activity: Activity) {

    private val appContext = activity.applicationContext
    val manager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    val host = AppWidgetHost(appContext, HOST_ID)
    private val prefs = appContext.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    var widgetIds by mutableStateOf(loadIds())
        private set
    var editing by mutableStateOf(false)
    var pickerOpen by mutableStateOf(false)

    /** Widget id allocated but not yet committed (bind dialog / configure screen open). */
    private var pendingId = AppWidgetManager.INVALID_APPWIDGET_ID

    // ---- lifecycle ---------------------------------------------------------------------

    fun startListening() { runCatching { host.startListening() } }
    fun stopListening() { runCatching { host.stopListening() } }

    // ---- add / remove ------------------------------------------------------------------

    fun beginAdd(info: AppWidgetProviderInfo) {
        val id = host.allocateAppWidgetId()
        pendingId = id
        if (manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)) {
            onBound(id)
        } else {
            // Ask the user: "Allow <launcher> to create widgets?"
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            @Suppress("DEPRECATION")
            activity.startActivityForResult(intent, REQ_BIND)
        }
    }

    /** Call from Activity.onActivityResult. Returns true if the result was ours. */
    fun onActivityResult(requestCode: Int, resultCode: Int): Boolean {
        if (requestCode != REQ_BIND && requestCode != REQ_CONFIGURE) return false
        val id = pendingId
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return true
        if (resultCode != Activity.RESULT_OK) {
            pendingId = AppWidgetManager.INVALID_APPWIDGET_ID
            host.deleteAppWidgetId(id)
        } else if (requestCode == REQ_BIND) {
            onBound(id)
        } else {
            commit(id)
        }
        return true
    }

    fun remove(id: Int) {
        host.deleteAppWidgetId(id)
        widgetIds = widgetIds - id
        saveIds()
    }

    private fun onBound(id: Int) {
        pendingId = id
        val info = manager.getAppWidgetInfo(id)
        if (info?.configure != null) {
            host.startAppWidgetConfigureActivityForResult(activity, id, 0, REQ_CONFIGURE, null)
        } else {
            commit(id)
        }
    }

    private fun commit(id: Int) {
        pendingId = AppWidgetManager.INVALID_APPWIDGET_ID
        widgetIds = widgetIds + id
        saveIds()
    }

    // ---- hosting -----------------------------------------------------------------------

    /** Convenience overload used by HomePager (reports widget size itself). */
    fun createHostView(id: Int): AppWidgetHostView? {
        val info = manager.getAppWidgetInfo(id) ?: return null
        return host.createView(activity, id, info)
    }

    /** Creates the view and keeps the provider informed of its real size in dp. */
    @Suppress("DEPRECATION")
    fun createHostView(context: Context, id: Int, info: AppWidgetProviderInfo): AppWidgetHostView {
        val view = host.createView(context, id, info)
        var lastW = -1
        var lastH = -1
        view.addOnLayoutChangeListener { v, left, top, right, bottom, _, _, _, _ ->
            val d = v.resources.displayMetrics.density
            val w = ((right - left) / d).roundToInt()
            val h = ((bottom - top) / d).roundToInt()
            if (w > 0 && h > 0 && (w != lastW || h != lastH)) {
                lastW = w
                lastH = h
                (v as AppWidgetHostView).updateAppWidgetSize(Bundle(), w, h, w, h)
            }
        }
        return view
    }

    // ---- persistence -------------------------------------------------------------------

    private fun loadIds(): List<Int> =
        prefs.getString(KEY_IDS, "").orEmpty().split(',').mapNotNull { it.toIntOrNull() }

    private fun saveIds() {
        prefs.edit().putString(KEY_IDS, widgetIds.joinToString(",")).apply()
    }

    private companion object {
        const val HOST_ID = 0x474C
        const val REQ_BIND = 41
        const val REQ_CONFIGURE = 42
        const val KEY_IDS = "ids"
    }
}
