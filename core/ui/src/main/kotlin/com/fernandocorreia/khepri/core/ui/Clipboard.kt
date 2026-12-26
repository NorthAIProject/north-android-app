package com.fernandocorreia.khepri.core.ui

import android.content.ClipData
import android.os.PersistableBundle
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard

/**
 * Puts [text] on the clipboard. A [sensitive] one (a token, a key) is marked so the system's copy preview and keyboard
 * suggestions do not show it. The mark is a plain extra, `ClipDescription.EXTRA_IS_SENSITIVE` since API 33, and set on
 * every version: keyboards read it before the system did.
 */
public suspend fun Clipboard.copy(text: String, sensitive: Boolean = false) {
    val clip = ClipData.newPlainText(null, text)
    if (sensitive) clip.description.extras = PersistableBundle().apply { putBoolean(IS_SENSITIVE, true) }
    setClipEntry(ClipEntry(clip))
}

private const val IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
