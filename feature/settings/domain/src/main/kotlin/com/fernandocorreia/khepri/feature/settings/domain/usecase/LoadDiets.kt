package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.Diet
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository
import javax.inject.Inject

class LoadDiets @Inject constructor(private val repository: SettingsRepository) {
    suspend operator fun invoke(): Outcome<List<Diet>> = repository.diets()
}
