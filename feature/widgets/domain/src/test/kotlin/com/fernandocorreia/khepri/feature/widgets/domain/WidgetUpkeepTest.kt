package com.fernandocorreia.khepri.feature.widgets.domain

import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetBoard
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetUpkeep
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetUpkeepTest {
    private val session = FakeSession(SessionOutlook.Reading)
    private val bus = FakeDataChangeBus()
    private val board = Board()
    private val upkeep = WidgetUpkeep(session, bus, board)

    @Test
    fun `a sign-out is drawn at once, and so is what a new process finds`() = runTest {
        backgroundScope.launch { upkeep.follow() }
        runCurrent()
        assertEquals(0, board.drawn)
        session.outlook.value = SessionOutlook.SignedOut
        runCurrent()
        assertEquals(1, board.drawn)
        session.outlook.value = SessionOutlook.SignedIn
        runCurrent()
        assertEquals(2, board.drawn)
    }

    @Test
    fun `a change of the training or of the day is read again, and nothing else`() = runTest {
        backgroundScope.launch { upkeep.follow() }
        runCurrent()
        bus.changed(DataScope.Journal)
        runCurrent()
        assertEquals(0, board.refreshes)
        bus.changed(DataScope.Training)
        runCurrent()
        bus.changed(DataScope.Day)
        runCurrent()
        assertEquals(2, board.refreshes)
    }

    @Test
    fun `without a widget nothing is read or drawn`() = runTest {
        board.empty = true
        backgroundScope.launch { upkeep.follow() }
        session.outlook.value = SessionOutlook.SignedIn
        runCurrent()
        bus.changed(DataScope.Day)
        upkeep.refresh()
        runCurrent()
        assertEquals(0 to 0, board.drawn to board.refreshes)
    }

    private class Board : WidgetBoard {
        var empty = false
        var drawn = 0
        var refreshes = 0

        override fun isEmpty() = empty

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
