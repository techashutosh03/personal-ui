package com.example.glasslauncher.data

import android.app.Activity
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

/**
 * Zero-dependency biometric authentication using Android's native BiometricPrompt (API 28+).
 * Used to unlock locked/hidden apps via Fingerprint or Face unlock without storing any secrets.
 */
object BiometricAuth {
    fun authenticate(
        activity: Activity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailure: () -> Unit = {},
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onSuccess()
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val cancelSignal = CancellationSignal()
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButton("Cancel", executor) { _, _ -> onFailure() }
            .build()

        runCatching {
            prompt.authenticate(
                cancelSignal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onFailure()
                    }
                },
            )
        }.onFailure {
            // If no biometric hardware/enrollment exists, gracefully allow access.
            onSuccess()
        }
    }
}
