package com.fernandocorreia.khepri.feature.widgets.ui

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import com.fernandocorreia.khepri.core.ui.inAppLanguage
import com.fernandocorreia.khepri.feature.widgets.domain.model.WidgetFace
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.settled
import com.fernandocorreia.khepri.feature.widgets.ui.content.CheckInContent
import com.fernandocorreia.khepri.feature.widgets.ui.content.TodayContent
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** What the two widgets have in common: they show the same day (iOS `TodayProvider`). */
internal abstract class DayWidget : GlanceAppWidget() {
    final override val sizeMode: SizeMode = SizeMode.Exact

    /** Until the content is given, what was drawn last stays. */
    final override suspend fun provideGlance(context: Context, id: GlanceId) {
        val parts = widgetParts(context)
        val faces = parts.faces().observe()
        parts.session().settled(SESSION_LIMIT)
        if (faces.first() == WidgetFace.Unreachable) {
            withTimeoutOrNull(FIRST_READ_LIMIT) { parts.refresh().ifNothingOfToday() }
        }
        val first = faces.first() ?: WidgetFace.Unreachable
        val words = withContext(parts.dispatchers().io) { context.inAppLanguage() }
        val shown = faces.filterNotNull()
        provideContent {
            val face by shown.collectAsState(first)
            Content(face, words)
        }
    }

    @Composable protected abstract fun Content(face: WidgetFace, words: Context)

    private companion object {
        val SESSION_LIMIT = 30.seconds
        val FIRST_READ_LIMIT = 15.seconds
    }
}

/** Home screen: the next session, the streak, and water, with a button that logs a glass in place. */
internal class TodayWidget : DayWidget() {
    @Composable override fun Content(face: WidgetFace, words: Context) = TodayContent(face, words)
}

/** Home screen: today's check-in in two taps, mood then energy, filed in place. */
internal class CheckInWidget : DayWidget() {
    @Composable override fun Content(face: WidgetFace, words: Context) = CheckInContent(face, words)
}

internal class TodayWidgetReceiver : DayWidgetReceiver(TodayWidget())

internal class CheckInWidgetReceiver : DayWidgetReceiver(CheckInWidget())

internal abstract class DayWidgetReceiver(final override val glanceAppWidget: GlanceAppWidget) :
    GlanceAppWidgetReceiver() {
    /** Every 30 minutes, after a restart of the phone, and when one is placed. */
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        widgetParts(context).board().refreshSoon()
    }
}
