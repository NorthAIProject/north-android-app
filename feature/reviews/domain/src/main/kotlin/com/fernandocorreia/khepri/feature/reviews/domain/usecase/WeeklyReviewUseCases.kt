package com.fernandocorreia.khepri.feature.reviews.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekDraft
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeeklyReview
import com.fernandocorreia.khepri.feature.reviews.domain.repository.WeeklyReviewRepository
import javax.inject.Inject

class LoadWeeklyReview @Inject constructor(private val repository: WeeklyReviewRepository) {
    suspend operator fun invoke(): Outcome<WeeklyReview> = repository.review()
}

/** Ends the review. The goals take the order chosen and the plan's sets follow the volume. */
class SaveWeek
@Inject
constructor(
    private val repository: WeeklyReviewRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(draft: WeekDraft): Outcome<Unit> = writes.run {
        repository.save(draft).also {
            if (it is Outcome.Ok) {
                bus.changed(DataScope.Goals)
                bus.changed(DataScope.Training)
            }
        }
    }
}
