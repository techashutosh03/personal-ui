package com.example.glasslauncher.ui.shade

import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

/**
 * Encapsulates real Android quick-control state and public Settings/Panel openers.
 * Safe on Android 12–15 without privileged permissions.
 */
@Stable
class SystemControls(context: Context) {

    private val appContext = context.applicationContext
    private val audio = appContext.getSystemService(AudioManager::class.java)
    private val connectivity = appContext.getSystemService(ConnectivityManager::class.java)
    private val bluetooth = appContext.getSystemService(BluetoothManager::class.java)
    private val camera = appContext.getSystemService(CameraManager::class.java)
    private val torchCameraId: String? = findTorchCameraId()

    var torchOn by mutableStateOf(false)
        private set
    var wifiActive by mutableStateOf(false)
        private set
    var bluetoothOn by mutableStateOf(false)
        private set
    var autoRotate by mutableStateOf(false)
        private set
    var canWriteSettings by mutableStateOf(false)
        private set
    var brightness by mutableFloatStateOf(0.5f)
        private set
    var volume by mutableFloatStateOf(0.5f)
        private set

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) torchOn = enabled
        }
    }

    fun start() {
        refresh()
        runCatching { camera?.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper())) }
    }

    fun stop() {
        runCatching { camera?.unregisterTorchCallback(torchCallback) }
    }

    fun refresh() {
        canWriteSettings = Settings.System.canWrite(appContext)
        wifiActive = readWifiConnected()
        bluetoothOn = readBluetoothEnabled()
        autoRotate = runCatching {
            Settings.System.getInt(appContext.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        }.getOrDefault(false)
        brightness = runCatching {
            val raw = Settings.System.getInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            (raw / 255f).coerceIn(0f, 1f)
        }.getOrDefault(0.5f)
        volume = readMediaVolume()
    }

    fun toggleFlashlight(): Boolean {
        val id = torchCameraId ?: return false
        return runCatching {
            val next = !torchOn
            camera?.setTorchMode(id, next)
            torchOn = next
            true
        }.getOrDefault(false)
    }

    fun toggleAutoRotate() {
        if (!Settings.System.canWrite(appContext)) {
            openWriteSettings()
            return
        }
        val next = !autoRotate
        runCatching {
            Settings.System.putInt(
                appContext.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                if (next) 1 else 0,
            )
            autoRotate = next
        }
    }

    fun setBrightnessFraction(fraction: Float) {
        val f = fraction.coerceIn(0.02f, 1f)
        if (!Settings.System.canWrite(appContext)) {
            openWriteSettings()
            return
        }
        brightness = f
        runCatching {
            Settings.System.putInt(
                appContext.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            )
            Settings.System.putInt(
                appContext.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                (f * 255f).roundToInt().coerceIn(5, 255),
            )
        }
    }

    fun setMediaVolumeFraction(fraction: Float) {
        val f = fraction.coerceIn(0f, 1f)
        volume = f
        val am = audio ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        runCatching {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, (f * max).roundToInt(), 0)
        }
    }

    fun openInternetPanel() {
        val intent = if (Build.VERSION.SDK_INT >= 29) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        openActivity(intent)
    }

    fun openBluetoothSettings() = openActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

    fun openVolumePanel() {
        val intent = if (Build.VERSION.SDK_INT >= 29) {
            Intent(Settings.Panel.ACTION_VOLUME)
        } else {
            Intent(Settings.ACTION_SOUND_SETTINGS)
        }
        openActivity(intent)
    }

    fun openSystemSettings() = openActivity(Intent(Settings.ACTION_SETTINGS))

    fun openWriteSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${appContext.packageName}"),
        )
        openActivity(intent)
    }

    fun openNotificationAccess() = openActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))

    fun openAccessibilitySettings() = openActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    // Additional quick-settings shortcuts matching the user's Samsung One UI panel (zero root).
    fun openHotspotSettings() = openActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
    fun openLocationSettings() = openActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
    fun openBatterySaverSettings() = openActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
    fun openDisplaySettings() = openActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
    fun openDndSettings() = openActivity(Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS))
    fun openAirplaneSettings() = openActivity(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
    fun openSecuritySettings() = openActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
    fun openSoundSettings() = openActivity(Intent(Settings.ACTION_SOUND_SETTINGS))
    fun openWifiCallingSettings() = openActivity(Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS))
    fun openQuickShareSettings() = openActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    fun openCameraScanner() = openActivity(Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
    fun openBatteryProtection() = openActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))

    private fun openActivity(intent: Intent) {
        try {
            appContext.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
        }
    }

    private fun readMediaVolume(): Float {
        val am = audio ?: return 0.5f
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    private fun readWifiConnected(): Boolean = runCatching {
        val net = connectivity?.activeNetwork ?: return false
        val caps = connectivity.getNetworkCapabilities(net) ?: return false
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }.getOrDefault(false)

    private fun readBluetoothEnabled(): Boolean = runCatching {
        bluetooth?.adapter?.isEnabled == true
    }.getOrDefault(false)

    private fun findTorchCameraId(): String? = runCatching {
        val cm = camera ?: return null
        cm.cameraIdList.firstOrNull { id ->
            val chars = cm.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrNull()
}
