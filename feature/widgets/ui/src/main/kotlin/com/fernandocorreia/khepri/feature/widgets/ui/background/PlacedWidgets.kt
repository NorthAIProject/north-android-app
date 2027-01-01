package com.fernandocorreia.khepri.feature.widgets.ui.background

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetBoard
import com.fernandocorreia.khepri.feature.widgets.ui.CheckInWidget
import com.fernandocorreia.khepri.feature.widgets.ui.CheckInWidgetReceiver
import com.fernandocorreia.khepri.feature.widgets.ui.TodayWidget
import com.fernandocorreia.khepri.feature.widgets.ui.TodayWidgetReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

internal class PlacedWidgets
@Inject
constructor(@ApplicationContext private val context: Context, private val clock: Clock) : WidgetBoard {
    private val work
        get() = WorkManager.getInstance(context)

    override fun isEmpty(): Boolean {
        // Null on a device without a home screen that takes widgets.
        val manager = context.getSystemService(AppWidgetManager::class.java) ?: return true
        return RECEIVERS.all { manager.getAppWidgetIds(ComponentName(context, it)).isEmpty() }
    }

    override suspend fun redraw() {
        TodayWidget().updateAll(context)
        CheckInWidget().updateAll(context)
    }

    override fun refreshSoon() {
        val request =
            OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .build()
        work.enqueueUniqueWork(REFRESH, ExistingWorkPolicy.REPLACE, request)
    }

    override fun lapseMood(at: Instant) {
        val request =
            OneTimeWorkRequestBuilder<MoodLapseWorker>()
                .setInitialDelay(Duration.between(clock.instant(), at).coerceAtLeast(Duration.ZERO))
                .build()
        work.enqueueUniqueWork(LAPSE, ExistingWorkPolicy.REPLACE, request)
    }

    private companion object {
        const val REFRESH = "widget-refresh"
        const val LAPSE = "widget-mood-lapse"
        val RECEIVERS = listOf(TodayWidgetReceiver::class.java, CheckInWidgetReceiver::class.java)
    }
}
