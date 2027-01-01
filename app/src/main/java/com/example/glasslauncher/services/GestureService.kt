package com.example.glasslauncher.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.example.glasslauncher.MainActivity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

/**
 * Performs system-wide actions on the launcher's behalf:
 * - Double-tap screen lock (GLOBAL_ACTION_LOCK_SCREEN)
 * - Optional stock notification shade fallback
 * - Transparent top-edge notch pull-down strips:
 *     Left of notch  -> Glass Notification Panel (tab = 0)
 *     Right of notch -> Glass Control Panel (tab = 1)
 *
 * No accessibility events are requested and canRetrieveWindowContent stays false.
 */
class GestureService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var leftNotchStrip: View? = null
    private var rightNotchStrip: View? = null

    override fun onServiceConnected() {
        instance = this
        _connected.value = true
        installNotchStrips()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        release()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    private fun release() {
        removeNotchStrips()
        if (instance === this) instance = null
        _connected.value = false
    }

    private fun installNotchStrips() {
        removeNotchStrips()
        val wm = getSystemService(WindowManager::class.java) ?: return
        windowManager = wm

        val metrics = resources.displayMetrics
        val density = metrics.density
        val screenW = metrics.widthPixels
        val stripHeight = (28 * density).toInt().coerceAtLeast(24)
        val notchGapHalf = (22 * density).toInt()
        val stripWidth = ((screenW / 2) - notchGapHalf).coerceAtLeast(screenW / 3)
        val swipeThresholdPx = 18 * density

        val leftView = createStripView(tab = 0, swipeThresholdPx = swipeThresholdPx)
        val rightView = createStripView(tab = 1, swipeThresholdPx = swipeThresholdPx)

        val leftParams = createStripLayoutParams(
            width = stripWidth,
            height = stripHeight,
            gravity = Gravity.TOP or Gravity.START,
        )
        val rightParams = createStripLayoutParams(
            width = stripWidth,
            height = stripHeight,
            gravity = Gravity.TOP or Gravity.END,
        )

        runCatching {
            wm.addView(leftView, leftParams)
            leftNotchStrip = leftView
        }
        runCatching {
            wm.addView(rightView, rightParams)
            rightNotchStrip = rightView
        }
    }

    private fun removeNotchStrips() {
        val wm = windowManager ?: return
        leftNotchStrip?.let { runCatching { wm.removeViewImmediate(it) } }
        rightNotchStrip?.let { runCatching { wm.removeViewImmediate(it) } }
        leftNotchStrip = null
        rightNotchStrip = null
    }

    private fun createStripLayoutParams(
        width: Int,
        height: Int,
        gravity: Int,
    ): WindowManager.LayoutParams = WindowManager.LayoutParams(
        width,
        height,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        this.gravity = gravity
        x = 0
        y = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun createStripView(tab: Int, swipeThresholdPx: Float): View {
        return object : View(this) {
            private var downX = 0f
            private var downY = 0f
            private var fired = false

            override fun onTouchEvent(event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        fired = false
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        if (!fired) {
                            val dy = event.rawY - downY
                            val dx = abs(event.rawX - downX)
                            if (dy >= swipeThresholdPx && dy > dx) {
                                fired = true
                                dispatchOpenShade(tab)
                            }
                        }
                        return true
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        fired = false
                        return true
                    }
                }
                return super.onTouchEvent(event)
            }
        }
    }

    private fun dispatchOpenShade(tab: Int) {
        val emitted = _shadeRequests.tryEmit(tab)
        if (!emitted || _shadeRequests.subscriptionCount.value == 0) {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_OPEN_SHADE_TAB, tab)
            }
            runCatching { startActivity(intent) }
        }
    }

    companion object {
        const val EXTRA_OPEN_SHADE_TAB = "extra_open_shade_tab"

        @Volatile private var instance: GestureService? = null

        private val _connected = MutableStateFlow(false)

        /** True while the user has the service enabled and the system has it bound. */
        val connected: StateFlow<Boolean> = _connected

        private val _shadeRequests = MutableSharedFlow<Int>(extraBufferCapacity = 4)

        /** Emits 0 for Notifications (left of notch), 1 for Controls (right of notch). */
        val shadeRequests: SharedFlow<Int> = _shadeRequests

        fun lockScreen(): Boolean =
            instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) ?: false

        fun openPowerDialog(): Boolean =
            instance?.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG) ?: false

        fun openNotifications(): Boolean =
            instance?.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) ?: false
    }
}
