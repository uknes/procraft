package io.github.artcraftandroid.procraft.gallery.privatevault

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

/** Android authenticates without revealing the device PIN, password or biometric data. */
internal object VaultAuthentication {
    fun activity(context: Context): Activity? {
        var current = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            val next = current.baseContext
            if (next === current) break
            current = next
        }
        return current as? Activity
    }

    fun available(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return keyguard?.isDeviceSecure == true
    }

    fun request(context: Context, title: String, result: (Boolean, String?) -> Unit): CancellationSignal? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !available(context)) {
            result(false, "Set a device screen lock on Android 11 or newer to use the vault.")
            return null
        }
        val activity = activity(context)
        if (activity == null) {
            result(false, "Cannot open Android authentication.")
            return null
        }
        val signal = CancellationSignal()
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setSubtitle("Use your fingerprint or device screen lock")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(signal, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(authenticationResult: BiometricPrompt.AuthenticationResult) = result(true, null)
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = result(false, errString.toString())
        })
        return signal
    }
}
