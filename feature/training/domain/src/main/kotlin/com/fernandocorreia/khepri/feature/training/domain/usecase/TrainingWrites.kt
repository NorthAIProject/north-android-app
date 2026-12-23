package com.fernandocorreia.khepri.feature.training.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.GraceNames
import com.fernandocorreia.khepri.core.common.review.ReviewPrompter
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityLog
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake
import com.fernandocorreia.khepri.feature.training.domain.model.WeekRequest
import com.fernandocorreia.khepri.feature.training.domain.repository.ActivityRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.IntakeRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.TrainingRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.WeekRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Changes the followed plan. A change that was not sent announces nothing. */
class EditPlan
@Inject
constructor(
    private val repository: TrainingRepository,
    private val writes: AccountWrites,
    private val bus: DataChangeBus,
) {
    suspend operator fun invoke(version: String, change: PlanEdit): Outcome<Boolean> = writes.run {
        repository.edit(version, change).also { if (it == Outcome.Ok(true)) bus.changed(DataScope.Training) }
    }
}

class FollowPlan
@Inject
constructor(
    private val repository: TrainingRepository,
    private val writes: AccountWrites,
    private val bus: DataChangeBus,
) {
    suspend operator fun invoke(planId: String): Outcome<Unit> = writes.run {
        repository.follow(planId).also { if (it is Outcome.Ok) bus.changed(DataScope.Training) }
    }
}

/** Builds a plan and follows it. It goes on when the sheet closes or the app is put away for a while. */
class CreatePlan
@Inject
constructor(
    private val repository: IntakeRepository,
    private val writes: AccountWrites,
    private val grace: BackgroundGrace,
    private val bus: DataChangeBus,
) {
    suspend operator fun invoke(intake: TrainingIntake): Outcome<Unit> = writes.run {
        grace
            .run(GraceNames.PLAN_CREATE) { repository.create(intake) }
            .also { if (it is Outcome.Ok) bus.changed(DataScope.Training) }
    }
}

/** Saves which days this week or the next trains. */
class SaveWeek
@Inject
constructor(
    private val repository: WeekRepository,
    private val writes: AccountWrites,
    private val bus: DataChangeBus,
) {
    suspend operator fun invoke(request: WeekRequest, next: Boolean): Outcome<Unit> = writes.run {
        repository.save(request, next).also { if (it is Outcome.Ok) bus.changed(DataScope.Training) }
    }
}

/** Puts a week back to the plan's usual one. */
class ResetWeek
@Inject
constructor(
    private val repository: WeekRepository,
    private val writes: AccountWrites,
    private val bus: DataChangeBus,
) {
    suspend operator fun invoke(next: Boolean): Outcome<Unit> = writes.run {
        repository.reset(next).also { if (it is Outcome.Ok) bus.changed(DataScope.Training) }
    }
}

/**
 * Marks a day of the week as trained without a workout, then reads training again so the day already shows completed
 * when the sheet closes. A day that has not come, or is done, answers [AppError.InvalidResponse].
 */
class MarkDone
@Inject
constructor(
    private val activities: ActivityRepository,
    private val training: TrainingRepository,
    private val writes: AccountWrites,
    @AccountClock private val clock: Clock,
    private val bus: DataChangeBus,
) {
    suspend operator fun invoke(date: LocalDate, minutes: Int): Outcome<Unit> = writes.run {
        val session = training.observe().first()?.value?.week?.sessions?.firstOrNull { it.date == date }
        val activity = session?.asDone(minutes, clock)
        if (activity == null) {
            Outcome.Err(AppError.InvalidResponse)
        } else {
            activities.log(activity).also {
                if (it is Outcome.Ok) {
                    training.refresh()
                    bus.changed(DataScope.Training)
                }
            }
        }
    }
}

/** Records an activity after the fact, which also counts towards asking for a review. */
class LogActivity
@Inject
constructor(
    private val activities: ActivityRepository,
    private val writes: AccountWrites,
    private val reviews: ReviewPrompter,
    private val bus: DataChangeBus,
) {
    suspend operator fun invoke(activity: ActivityLog): Outcome<Unit> = writes.run {
        activities.log(activity).also {
            if (it is Outcome.Ok) {
                bus.changed(DataScope.Training)
                reviews.recordSuccess()
            }
        }
    }
}
