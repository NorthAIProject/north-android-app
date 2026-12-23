package com.fernandocorreia.khepri.feature.checkins.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.CheckInsApi
import com.fernandocorreia.khepri.core.api.endpoint.GoalsApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.checkins.data.remote.toCheckIns
import com.fernandocorreia.khepri.feature.checkins.data.remote.toGoalOptions
import com.fernandocorreia.khepri.feature.checkins.data.remote.toReply
import com.fernandocorreia.khepri.feature.checkins.data.remote.toRequest
import com.fernandocorreia.khepri.feature.checkins.data.remote.toSavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInForm
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInReply
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.domain.repository.CheckInRepository
import javax.inject.Inject

/**
 * iOS `CheckInsService` and `GoalsService.goals`, live only: nothing is stored, so there is no account state to clear.
 * Today's check-in, the earlier days and the streak are one answer, `GET /check-ins`.
 */
internal class CheckInRepositoryImpl
@Inject
constructor(private val checkInsApi: CheckInsApi, private val goalsApi: GoalsApi) : CheckInRepository {
    override suspend fun checkIns(): Outcome<CheckIns> =
        apiCall(map = { it.toCheckIns() }) { checkInsApi.listCheckIns() }

    override suspend fun saveToday(form: CheckInForm): Outcome<SavedCheckIn> =
        apiCall(map = { it.toSavedCheckIn() }) { checkInsApi.saveTodayCheckIn(form.toRequest()) }

    override suspend fun update(id: String, form: CheckInForm): Outcome<SavedCheckIn> =
        apiCall(map = { it.toSavedCheckIn() }) { checkInsApi.updateCheckIn(id, form.toRequest()) }

    override suspend fun delete(id: String): Outcome<Unit> = apiCallUnit { checkInsApi.deleteCheckIn(id) }

    /** A declined account is refused with 403 `ai_consent_required`: no note, and nothing to report. */
    override suspend fun reply(): Outcome<CheckInReply?> =
        when (val outcome = apiCall(map = { it.toReply() }) { checkInsApi.replyToTodayCheckIn() }) {
            is Outcome.Ok -> outcome
            is Outcome.Err -> if (outcome.error.isConsentRefusal()) Outcome.Ok(null) else outcome
        }

    override suspend fun goals(): Outcome<List<GoalOption>> =
        apiCall(map = { it.toGoalOptions() }) { goalsApi.listGoals() }

    private fun AppError.isConsentRefusal() = this is AppError.Refused && code == AI_CONSENT_REQUIRED

    private companion object {
        const val AI_CONSENT_REQUIRED = "ai_consent_required"
    }
}
