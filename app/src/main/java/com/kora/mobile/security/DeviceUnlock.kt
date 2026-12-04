package com.kora.mobile.security

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Android allows a strong biometric together with the phone's own lock only from Android 11. Older phones accept
 * the same pair with the weak class, which is what their prompt supports.
 */
internal fun authenticatorsFor(sdk: Int): Int =
    (if (sdk >= Build.VERSION_CODES.R) BIOMETRIC_STRONG else BIOMETRIC_WEAK) or DEVICE_CREDENTIAL

/** True when this phone has a fingerprint, face or screen lock set, so the prompt can be answered. */
fun deviceCanUnlock(context: Context): Boolean =
    BiometricManager.from(context).canAuthenticate(authenticatorsFor(Build.VERSION.SDK_INT)) ==
        BiometricManager.BIOMETRIC_SUCCESS

/** The activity behind a composition context, or null when it is not a [FragmentActivity]. */
internal tailrec fun Context.fragmentActivity(): FragmentActivity? =
    when (this) {
        is FragmentActivity -> this
        is ContextWrapper -> baseContext.fragmentActivity()
        else -> null
    }

/**
 * Shows the system prompt (fingerprint or face, with the phone lock as fallback). Android answers the prompt; the
 * app receives only success or not, and reads or stores no biometric data. A single wrong attempt keeps the prompt
 * open; [onNotUnlocked] is called when it closes without success (cancelled, locked out, error).
 */
internal fun showUnlockPrompt(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    onUnlocked: () -> Unit,
    onNotUnlocked: () -> Unit,
) {
    val callback =
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onUnlocked()

            override fun onAuthenticationError(
                errorCode: Int,
                errString: CharSequence,
            ) = onNotUnlocked()
        }
    val info =
        BiometricPrompt.PromptInfo
            .Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(authenticatorsFor(Build.VERSION.SDK_INT))
            .build()
    BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback).authenticate(info)
}
