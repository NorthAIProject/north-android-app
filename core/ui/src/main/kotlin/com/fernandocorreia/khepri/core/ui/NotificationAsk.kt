package com.fernandocorreia.khepri.core.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri

/**
 * Asks for `POST_NOTIFICATIONS` and calls [onAnswer] once the person has answered, whatever the answer. Below API 33,
 * or with the permission already granted, there is nothing to ask and it answers at once.
 */
@Composable
public fun rememberNotificationAsk(onAnswer: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val answered by rememberUpdatedState(onAnswer)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { answered() }
    return remember(context, launcher) {
        { if (context.mayNotify()) answered() else launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
}

/**
 * For a person who wants notifications and has them off: the system's question while it still asks, and else the app's
 * page in the system's settings. After two refusals Android shows nothing and refuses by itself.
 */
@Composable
public fun rememberNotificationAllow(): () -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var couldExplain by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            // Somebody who has just refused is left alone.
            if (!granted && !couldExplain && activity?.explains() != true) context.openNotificationSettings()
        }
    return remember(context, activity, launcher) {
        {
            couldExplain = activity?.explains() == true
            if (context.mayNotify()) context.openNotificationSettings()
            else launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** Opens the system's page where the person lets this app set exact alarms. Before Android 12 there is none. */
@Composable
public fun rememberExactAlarmSettings(): () -> Unit {
    val context = LocalContext.current
    return remember(context) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.openIfThere(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri())
                )
            }
        }
    }
}

/** Whether the permission is there. Notifications can still be off: they are switched apart from it. */
private fun Context.mayNotify(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

/** Android's sign that it was refused once and would ask again. */
private fun Activity.explains(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)

private fun Context.openNotificationSettings() =
    openIfThere(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))

private fun Context.openIfThere(intent: Intent) {
    try {
        startActivity(intent)
    } catch (expected: ActivityNotFoundException) {
        // A phone without the page.
    }
}
