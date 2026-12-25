package com.fernandocorreia.khepri.feature.reviews.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.reviews.domain.model.Recap
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapAudience
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapRange
import com.fernandocorreia.khepri.feature.reviews.domain.repository.RecapRepository
import javax.inject.Inject

class LoadRecap @Inject constructor(private val repository: RecapRepository) {
    suspend operator fun invoke(range: RecapRange): Outcome<Recap> = repository.recap(range)
}

class PostRecap
@Inject
constructor(
    private val repository: RecapRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(range: RecapRange, shareTraining: Boolean): Outcome<RecapAudience> = writes.run {
        repository.post(range, shareTraining).also { if (it is Outcome.Ok) bus.changed(DataScope.Social) }
    }
}
