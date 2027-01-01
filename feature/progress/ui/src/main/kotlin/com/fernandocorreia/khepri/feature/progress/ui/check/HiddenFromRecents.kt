package com.fernandocorreia.khepri.feature.progress.ui.check

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import java.util.WeakHashMap

/** How many screens in each activity ask for it: one may open before the last has gone. */
private val askers = WeakHashMap<Activity, Int>()

/**
 * While this is on screen the list of recent apps shows no picture of the app. Before Android 13 the only way is to
 * mark the window secure, which also stops screenshots.
 */
@Composable
internal fun HiddenFromRecents() {
    val context = LocalContext.current
    DisposableEffect(context) {
        val activity = context.activity()
        activity?.ask(1)
        onDispose { activity?.ask(-1) }
    }
}

private fun Activity.ask(change: Int) {
    val before = askers[this] ?: 0
    val now = before + change
    askers[this] = now
    if ((before > 0) != (now > 0)) hideFromRecents(now > 0)
}

private fun Activity.hideFromRecents(hidden: Boolean) {
    when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> setRecentsScreenshotEnabled(!hidden)
        hidden -> window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else -> window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}

private tailrec fun Context.activity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.activity()
        else -> null
    }
