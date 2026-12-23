package com.fernandocorreia.khepri.feature.checkins.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInForm
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInReply
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn

/** The check-ins, live: nothing is cached or held. */
interface CheckInRepository {
    /** Today's check-in, or null before one is filed, with the earlier days and the streak. */
    suspend fun checkIns(): Outcome<CheckIns>

    /** Files or overwrites today's check-in from this app. */
    suspend fun saveToday(form: CheckInForm): Outcome<SavedCheckIn>

    /** Overwrites an earlier day's check-in. */
    suspend fun update(id: String, form: CheckInForm): Outcome<SavedCheckIn>

    suspend fun delete(id: String): Outcome<Unit>

    /** The coach's note on today's check-in; null when there is none to show, also when AI is not allowed. */
    suspend fun reply(): Outcome<CheckInReply?>

    /** Active goals, in the server's order. */
    suspend fun goals(): Outcome<List<GoalOption>>
}
