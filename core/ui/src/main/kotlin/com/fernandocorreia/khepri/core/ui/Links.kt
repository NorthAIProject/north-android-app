package com.fernandocorreia.khepri.core.ui

import android.content.ActivityNotFoundException
import androidx.compose.ui.platform.UriHandler

/**
 * Opens [uri] in the browser. With no browser on the phone the tap does nothing: Compose's handler reports that as an
 * `IllegalArgumentException` in current versions and as a bare `ActivityNotFoundException` in older ones.
 */
public fun UriHandler.openOrIgnore(uri: String) {
    try {
        openUri(uri)
    } catch (expected: IllegalArgumentException) {
        // No app can open it.
    } catch (expected: ActivityNotFoundException) {
        // No app can open it.
    }
}
