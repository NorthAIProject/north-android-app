package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.Diet
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository
import javax.inject.Inject

/** Meal suggestions follow the diets. */
class SaveDiets
@Inject
constructor(
    private val repository: SettingsRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(ids: List<String>): Outcome<List<Diet>> = writes.run {
        repository.saveDiets(ids).also { if (it is Outcome.Ok) bus.changed(DataScope.Nutrition) }
    }
}
