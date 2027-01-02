package com.fernandocorreia.khepri.feature.widgets.ui.background

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.fernandocorreia.khepri.core.common.DayAtAGlance
import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.core.common.GlanceSession
import com.fernandocorreia.khepri.core.common.SessionAtAGlance
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SessionReading
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.model.HeldMood
import com.fernandocorreia.khepri.feature.widgets.domain.repository.WidgetRepository
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.LapseShown
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.RefreshGlance
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetBoard
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetTaps
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlacedWidgetsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val now = Instant.parse("2026-09-23T23:50:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val placed = PlacedWidgets(context, clock)

    @Before
    fun start() =
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )

    private fun waiting(name: String): WorkInfo =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork(name).get().single { !it.state.isFinished }

    @Test
    fun `a refresh waits for a connection, and the last one asked for is the one that runs`() {
        placed.refreshSoon(Duration.ofSeconds(15))
        assertEquals(15_000, waiting("widget-refresh").initialDelayMillis)
        placed.refreshSoon()
        assertEquals(0, waiting("widget-refresh").initialDelayMillis)
        assertEquals(NetworkType.CONNECTED, waiting("widget-refresh").constraints.requiredNetworkType)
    }

    @Test
    fun `the mood lapses and the day ends just after their time, with no connection too`() {
        placed.lapseMood(now + Duration.ofMinutes(5))
        placed.endDay(now + Duration.ofMinutes(10))
        assertEquals(301_000, waiting("widget-mood-lapse").initialDelayMillis)
        assertEquals(601_000, waiting("widget-midnight").initialDelayMillis)
        assertEquals(NetworkType.NOT_REQUIRED, waiting("widget-midnight").constraints.requiredNetworkType)
    }

    @Test
    fun `a day that is over is drawn away and read again, as long as there is a widget`() {
        assertEquals(1 to 0, lapse(LocalDate.of(2026, 9, 23)))
        assertEquals(1 to 1, lapse(LocalDate.of(2026, 9, 22)))
        assertEquals(1 to 0, lapse(LocalDate.of(2026, 9, 22), isEmpty = true))
        assertEquals(1 to 0, lapse(LocalDate.of(2026, 9, 22), outlook = SessionOutlook.SignedOut))
    }

    /** How often the worker drew the widgets, and asked for a refresh. */
    private fun lapse(
        shown: LocalDate,
        isEmpty: Boolean = false,
        outlook: SessionOutlook = SessionOutlook.SignedIn,
    ): Pair<Int, Int> {
        val board = Board(isEmpty)
        val session =
            object : SessionReading {
                override val outlook = MutableStateFlow(outlook)
            }
        val factory =
            object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ): ListenableWorker =
                    LapseWorker(appContext, workerParameters, session, lapseShown(session, Shown(shown)), board)
            }
        val worker = TestListenableWorkerBuilder<LapseWorker>(context).setWorkerFactory(factory).build()
        runBlocking { worker.doWork() }
        return board.drawn to board.refreshes
    }

    private fun lapseShown(session: SessionReading, shown: WidgetRepository): LapseShown {
        val day =
            object : DayAtAGlance {
                override suspend fun read(): Outcome<DayNumbers> = error("a lapse reads nothing")

                override suspend fun logWater(ml: Int): Outcome<Unit> = error("a lapse logs nothing")
            }
        val training =
            object : SessionAtAGlance {
                override suspend fun read(): Outcome<GlanceSession?> = error("a lapse reads nothing")
            }
        return LapseShown(shown, RefreshGlance(day, training, shown, WidgetTaps { session }, clock), clock)
    }

    private class Shown(date: LocalDate) : WidgetRepository {
        private val glance = MutableStateFlow<Glance?>(Glance(date, DayNumbers(6, false, 1250, 2500), null))
        private val mood = MutableStateFlow<HeldMood?>(null)

        override fun glance() = glance

        override suspend fun keep(glance: Glance): Outcome<Unit> = Outcome.Ok(Unit)

        override suspend fun forgetDay() {
            glance.value = null
        }

        override fun mood() = mood

        override suspend fun hold(mood: HeldMood?) = Unit
    }

    private class Board(private val isEmpty: Boolean) : WidgetBoard {
        var drawn = 0
        var refreshes = 0

        override fun isEmpty() = isEmpty

        override suspend fun redraw() {
            drawn++
        }

        override fun refreshSoon(after: Duration) {
            refreshes++
        }

        override fun lapseMood(at: Instant) = Unit

        override fun endDay(at: Instant) = Unit
    }
}
