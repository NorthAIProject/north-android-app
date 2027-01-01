package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.PlannedSessions
import com.fernandocorreia.khepri.core.common.ReminderChoice
import com.fernandocorreia.khepri.core.common.WorkoutReminders
import com.fernandocorreia.khepri.core.model.Outcome
import javax.inject.Inject

/**
 * Keeps the choice on this phone, where the alarms are. One that is on also has the plan read again, as on iOS: a
 * person who has not opened Training yet has nothing to be reminded of.
 */
class ChooseReminders
@Inject
constructor(
    private val reminders: WorkoutReminders,
    private val sessions: PlannedSessions,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(choice: ReminderChoice): Outcome<Unit> = writes.run {
        reminders.choose(choice)
        if (choice.enabled) sessions.refresh()
        Outcome.Ok(Unit)
    }
}
