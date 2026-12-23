package com.fernandocorreia.khepri.feature.training.domain.usecase

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityHistory
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.domain.model.WeekRequest
import com.fernandocorreia.khepri.feature.training.domain.model.WeekSuggestion
import com.fernandocorreia.khepri.feature.training.domain.repository.ActivityRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.IntakeRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.TrainingRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.WeekRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ObserveTraining @Inject constructor(private val repository: TrainingRepository) {
    operator fun invoke(): Flow<Cached<Training>?> = repository.observe()
}

class RefreshTraining @Inject constructor(private val repository: TrainingRepository) {
    suspend operator fun invoke(): Outcome<Unit> = repository.refresh()
}

/** Reads another saved plan whole, for a session the week takes from it. */
class LoadPlan @Inject constructor(private val repository: TrainingRepository) {
    suspend operator fun invoke(planId: String): Outcome<Unit> = repository.loadPlan(planId)
}

/** The week an editor starts from: this one as every screen shows it, or the next, which only the editor reads. */
class LoadWeek @Inject constructor(private val training: TrainingRepository, private val weeks: WeekRepository) {
    suspend operator fun invoke(next: Boolean): Outcome<Week> = if (next) weeks.nextWeek() else shown() ?: read()

    /** The plan was read but its week was not, so both are read again. */
    private suspend fun read(): Outcome<Week> =
        when (val answer = training.refresh()) {
            is Outcome.Ok -> shown() ?: Outcome.Err(AppError.InvalidResponse)
            is Outcome.Err -> answer
        }

    private suspend fun shown(): Outcome<Week>? = training.observe().first()?.value?.week?.let { Outcome.Ok(it) }
}

/** What a change of the week would make, without saving it. */
class SuggestWeek @Inject constructor(private val weeks: WeekRepository) {
    suspend operator fun invoke(request: WeekRequest, next: Boolean): Outcome<WeekSuggestion> =
        weeks.suggest(request, next)
}

/** The answers the last plan was built from, to start the next form with; null when there are none. */
class LoadIntake @Inject constructor(private val repository: IntakeRepository) {
    suspend operator fun invoke(): Outcome<TrainingIntake?> = repository.latest()
}

/** The latest activities, and the kinds there are to log. */
class ObserveActivity @Inject constructor(private val repository: ActivityRepository) {
    operator fun invoke(): Flow<Cached<ActivityHistory>?> = repository.observe()
}

class RefreshActivity @Inject constructor(private val repository: ActivityRepository) {
    suspend operator fun invoke(): Outcome<Unit> = repository.refresh()
}
