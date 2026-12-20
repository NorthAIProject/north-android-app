package com.fernandocorreia.khepri.core.ui

import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard

/**
 * Puts [text] on the clipboard. A [sensitive] one (a token, a key) is marked so the system's copy preview and keyboard
 * suggestions do not show it (API 33 and up).
 */
public suspend fun Clipboard.copy(text: String, sensitive: Boolean = false) {
    val clip = ClipData.newPlainText(null, text)
    if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    setClipEntry(ClipEntry(clip))
}

/** The system share sheet for [text] (iOS `ShareLink`). */
public fun Context.shareText(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
