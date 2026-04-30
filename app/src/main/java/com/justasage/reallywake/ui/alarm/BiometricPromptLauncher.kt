package com.justasage.reallywake.ui.alarm

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.justasage.reallywake.R

/**
 * Stateless wrapper around [BiometricPrompt]. Picks the strongest authenticator
 * the device supports, falling back from BIOMETRIC_STRONG to BIOMETRIC_WEAK to
 * DEVICE_CREDENTIAL when [allowDeviceCredential] is true.
 *
 * Stays out of the core/rule layer so [BiometricCondition] is testable on the
 * JVM without androidx.biometric on the classpath.
 */
object BiometricPromptLauncher {

    fun show(
        activity: FragmentActivity,
        allowDeviceCredential: Boolean,
        onSuccess: () -> Unit,
        onError: (String?) -> Unit,
    ) {
        val mgr = BiometricManager.from(activity)
        val authenticators = pickAuthenticators(mgr, allowDeviceCredential)
        if (authenticators == 0) {
            onError(activity.getString(R.string.biometric_unavailable))
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errString.toString())
                }
                override fun onAuthenticationFailed() {
                    onError(null) // user just guessed wrong; let them retry without surfacing noise
                }
            },
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.biometric_prompt_title))
            .setSubtitle(activity.getString(R.string.biometric_prompt_subtitle))
            .setAllowedAuthenticators(authenticators)
            .apply {
                // setNegativeButtonText is illegal when DEVICE_CREDENTIAL is allowed.
                if (authenticators and BiometricManager.Authenticators.DEVICE_CREDENTIAL == 0) {
                    setNegativeButtonText(activity.getString(android.R.string.cancel))
                }
            }
            .build()
        prompt.authenticate(info)
    }

    private fun pickAuthenticators(mgr: BiometricManager, allowDeviceCredential: Boolean): Int {
        val strong = BiometricManager.Authenticators.BIOMETRIC_STRONG
        val weak = BiometricManager.Authenticators.BIOMETRIC_WEAK
        val cred = BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return when {
            mgr.canAuthenticate(strong) == BiometricManager.BIOMETRIC_SUCCESS ->
                if (allowDeviceCredential) strong or cred else strong
            mgr.canAuthenticate(weak) == BiometricManager.BIOMETRIC_SUCCESS ->
                if (allowDeviceCredential) weak or cred else weak
            allowDeviceCredential && mgr.canAuthenticate(cred) == BiometricManager.BIOMETRIC_SUCCESS -> cred
            else -> 0
        }
    }
}
