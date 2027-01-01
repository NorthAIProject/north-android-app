package com.fernandocorreia.khepri.feature.settings.domain

import com.fernandocorreia.khepri.core.common.ReminderChoice
import com.fernandocorreia.khepri.core.testing.FakeReminders
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.usecase.ChooseReminders
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChooseRemindersTest {
    private val reminders = FakeReminders()

    /** What was chosen each time the plan was read again. */
    private val read = mutableListOf<ReminderChoice>()
    private val choose = ChooseReminders(reminders, { read += reminders.choice.value }, immediateAccountWrites())

    @Test
    fun `a choice that is on is kept, and then the plan is read again`() = runTest {
        choose(ReminderChoice(enabled = true, leadMinutes = 30))
        assertEquals(listOf(ReminderChoice(enabled = true, leadMinutes = 30)), read)
    }

    @Test
    fun `switched off, it is kept and nothing is read`() = runTest {
        choose(ReminderChoice(enabled = false))
        assertEquals(false, reminders.choice.value.enabled)
        assertEquals(emptyList<ReminderChoice>(), read)
    }
}
