package com.fernandocorreia.khepri.core.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.browser.auth.AuthTabIntent
import androidx.browser.customtabs.CustomTabsClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri

/**
 * Opens another service's sign-in page in an Auth Tab (iOS `webAuthenticationSession`), and hands [onReturn] the
 * `khepri://` address the page ends on. The tab closes itself there.
 *
 * The page goes to the default browser by name, so another app that claims the address (the service's own) cannot take
 * it. When that browser has no Custom Tabs, the phone picks who opens it.
 *
 * A browser without Auth Tab shows a Custom Tab instead, and then the address arrives as an ordinary link
 * (`DeepLinkParser`), not here: a caller handles both. Closing either tab is an answer, not an error, so [onReturn]
 * hears nothing. With no browser on the phone the tap does nothing, as any other link, and the opener returns false.
 */
@Composable
public fun rememberSignInTab(onReturn: (Uri) -> Unit): (url: String) -> Boolean {
    val launcher =
        rememberLauncherForActivityResult(AuthTabIntent.AuthenticateUserResultContract()) { result ->
            if (result.resultCode == AuthTabIntent.RESULT_OK) result.resultUri?.let(onReturn)
        }
    val context = LocalContext.current
    return remember(launcher, context) {
        { url ->
            try {
                val tab = AuthTabIntent.Builder().build()
                tab.intent.setPackage(CustomTabsClient.getPackageName(context, null))
                tab.launch(launcher, url.toUri(), RETURN_SCHEME)
                true
            } catch (expected: ActivityNotFoundException) {
                false
            }
        }
    }
}

private const val RETURN_SCHEME = "khepri"
