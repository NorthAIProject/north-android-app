package com.fernandocorreia.khepri.feature.progress.ui.check

import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.FragmentActivity
import com.fernandocorreia.khepri.core.ui.R

/** What the person is asked to prove who they are for. */
enum class UnlockFor {
    Showing,
    SwitchingOff,
}

/**
 * Asks for a fingerprint, a face or the phone's own lock, and hands [onAnswer] what it was for and whether the person
 * is who they say. A phone without a lock has nothing to ask, so the answer is yes at once: the page says that photos
 * cannot be locked there. The question outlives a rotation.
 */
@Composable
internal fun rememberPhotoUnlock(onAnswer: (UnlockFor, Boolean) -> Unit): (UnlockFor) -> Unit {
    val context = LocalContext.current
    val answer by rememberUpdatedState(onAnswer)
    var asked by rememberSaveable { mutableStateOf<UnlockFor?>(null) }
    val prompt =
        remember(context) {
            context.fragmentActivity()?.let { activity ->
                BiometricPrompt(
                    activity,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) =
                            tell(true)

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = tell(false)

                        private fun tell(isProved: Boolean) {
                            asked?.let { answer(it, isProved) }
                            asked = null
                        }
                    },
                )
            }
        }
    val showing = stringResource(R.string.progress_lock_prompt)
    val switchingOff = stringResource(R.string.progress_lock_off_prompt)
    return { reason ->
        when {
            !context.hasScreenLock() -> answer(reason, true)
            prompt == null -> answer(reason, false)
            else -> {
                asked = reason
                prompt.authenticate(question(if (reason == UnlockFor.Showing) showing else switchingOff))
            }
        }
    }
}

private fun question(title: String) =
    BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
        .build()

/** Whether the phone has a PIN, a pattern or a password: without one it has no fingerprint or face either. */
internal fun Context.hasScreenLock(): Boolean = getSystemService(KeyguardManager::class.java).isDeviceSecure

private tailrec fun Context.fragmentActivity(): FragmentActivity? =
    when (this) {
        is FragmentActivity -> this
        is ContextWrapper -> baseContext.fragmentActivity()
        else -> null
    }
