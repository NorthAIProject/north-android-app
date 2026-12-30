package com.fernandocorreia.khepri.core.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController

/**
 * Opens Health Connect's own permission screen for a set of permissions, and tells [onAnswer] when the person is back.
 * What they allowed is not handed over: `HealthConnection` asks Health Connect, which is right even when they changed
 * it elsewhere. After two refusals Android shows nothing and answers at once.
 */
@Composable
public fun rememberHealthAsk(onAnswer: () -> Unit): (Set<String>) -> Unit {
    val answered by rememberUpdatedState(onAnswer)
    val launcher =
        rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { answered() }
    return remember(launcher) {
        { permissions ->
            try {
                launcher.launch(permissions)
            } catch (expected: ActivityNotFoundException) {
                // Health Connect was removed while the screen was open. The answer finds nothing allowed.
                answered()
            }
        }
    }
}

/** Opens Health Connect, where the person sees and changes what each app reads. */
@Composable
public fun rememberHealthSettings(): () -> Unit {
    val context = LocalContext.current
    return remember(context) { { context.openFirst(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) } }
}

/** Opens Health Connect's page in the Play Store, or on the web on a phone without the store. */
@Composable
public fun rememberHealthInstall(): () -> Unit {
    val context = LocalContext.current
    return remember(context) {
        {
            context.openFirst(
                Intent(Intent.ACTION_VIEW, "market://details?id=$HEALTH_CONNECT".toUri()).setPackage(PLAY_STORE),
                Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$HEALTH_CONNECT".toUri()),
            )
        }
    }
}

/** Opens the first of [intents] some app on the phone takes; none of them, nothing. */
private fun Context.openFirst(vararg intents: Intent) {
    intents.firstOrNull {
        try {
            startActivity(it)
            true
        } catch (expected: ActivityNotFoundException) {
            false
        }
    }
}

private const val HEALTH_CONNECT = "com.google.android.apps.healthdata"
private const val PLAY_STORE = "com.android.vending"
