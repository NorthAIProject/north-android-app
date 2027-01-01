package com.fernandocorreia.khepri.core.testing

import com.fernandocorreia.khepri.core.common.ReminderChoice
import com.fernandocorreia.khepri.core.common.ReminderSchedule
import com.fernandocorreia.khepri.core.common.WorkoutReminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** Keeps the choice and the schedule it was last given, and for whom. */
public class FakeReminders : WorkoutReminders {
    override val choice: MutableStateFlow<ReminderChoice> = MutableStateFlow(ReminderChoice())
    public val followed: MutableStateFlow<Pair<String, ReminderSchedule>?> = MutableStateFlow(null)

    override suspend fun choose(choice: ReminderChoice) {
        this.choice.value = choice
    }

    override suspend fun follow(account: String, schedule: ReminderSchedule) {
        followed.value = account to schedule
    }

    override suspend fun keepFor(account: String?) {
        if (followed.value?.first != account) followed.value = null
    }

    override suspend fun settle(): Unit = Unit

    /** Nobody waits for a schedule, so a test has to: the first one that is as [wanted]. */
    public suspend fun await(wanted: (ReminderSchedule) -> Boolean = { true }): ReminderSchedule =
        withContext(Dispatchers.Default) {
            withTimeout(PATIENCE_MS) { followed.filterNotNull().map { it.second }.first(wanted) }
        }

    private companion object {
        const val PATIENCE_MS = 5_000L
    }
}
