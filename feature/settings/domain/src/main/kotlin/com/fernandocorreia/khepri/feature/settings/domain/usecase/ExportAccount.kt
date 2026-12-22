package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.repository.ExportRepository
import javax.inject.Inject

/** Goes on when Settings is left, so the file picked is not cut short; signing out ends it at the next chunk. */
class ExportAccount @Inject constructor(private val repository: ExportRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(destination: String): Outcome<Unit> = writes.run { repository.export(destination) }
}
