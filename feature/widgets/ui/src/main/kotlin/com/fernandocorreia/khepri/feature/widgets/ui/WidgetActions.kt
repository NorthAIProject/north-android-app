package com.fernandocorreia.khepri.feature.widgets.ui

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.fernandocorreia.khepri.feature.widgets.domain.model.QuickChoice
import java.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The choice a button stands for, by its name. */
internal val CHOICE = ActionParameters.Key<String>("choice")

internal class LogGlassTap : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        tap(context) { logGlass()() }
}

internal class PickMoodTap : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        tap(context) { pickMood()(parameters.choice())?.let(board()::lapseMood) }
}

internal class FileCheckInTap : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        tap(context) { fileCheckIn()(parameters.choice()) }
}

internal class BackToMoodTap : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        tap(context) { letGoOfMood()() }
}

private fun ActionParameters.choice() = QuickChoice.valueOf(getOrDefault(CHOICE, QuickChoice.Middle.name))

/**
 * Runs [work], drawing that it runs and what came of it. Android may give a tap's receiver only ten seconds before it
 * takes the app for hung, so a server slower than that is waited for outside it. Android can stop the process then,
 * with the buttons drawn as off: the refresh is what wakes it.
 */
private suspend fun tap(context: Context, work: suspend WidgetParts.() -> Unit) {
    val parts = widgetParts(context)
    val running =
        parts.scope().launch {
            val saving = launch { parts.board().redraw() }
            parts.work()
            saving.join()
            parts.board().redraw()
            if (parts.taps().state.value.isFailure) parts.board().refreshSoon(UNSAVED_IS_READ)
        }
    withTimeoutOrNull(RECEIVER_LIMIT) { running.join() } ?: parts.board().refreshSoon()
}

/**
 * The server can have saved it, with only the answer lost: the numbers then show it, before a second tap does it twice.
 * Not at once, because what is read takes the place of "That did not save".
 */
private val UNSAVED_IS_READ = Duration.ofSeconds(15)

private val RECEIVER_LIMIT = 8.seconds
