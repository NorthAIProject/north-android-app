package com.fernandocorreia.khepri.feature.today.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.today.domain.model.DayAmounts
import com.fernandocorreia.khepri.feature.today.domain.model.DayEntry
import com.fernandocorreia.khepri.feature.today.domain.usecase.LogToDay
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class LogToDayTest {
    private val bus = FakeDataChangeBus()

    @Test
    fun `what went in reloads the day, a refusal does not`() = runTest {
        val refused = Outcome.Err(AppError.Network(interrupted = false))
        assertEquals(refused, LogToDay({ refused }, bus, immediateAccountWrites())(DayEntry.Water(250)))
        assertEquals(emptyList<DataScope>(), bus.emitted)
        LogToDay({ Outcome.Ok(Unit) }, bus, immediateAccountWrites())(DayEntry.Water(250))
        assertEquals(listOf(DataScope.Day), bus.emitted)
    }

    @Test
    fun `an amount reads within its bounds`() {
        assertEquals(330, DayAmounts.typed(" 330 ", DayAmounts.WaterMl))
        assertEquals(250, DayAmounts.typed("٢٥٠", DayAmounts.WaterMl))
        assertEquals(5000, DayAmounts.typed("5000", DayAmounts.WaterMl))
        listOf("", "0", "5001", "-5", "abc", "2.5", "99999999999").forEach {
            assertNull(DayAmounts.typed(it, DayAmounts.WaterMl), it)
        }
    }
}
