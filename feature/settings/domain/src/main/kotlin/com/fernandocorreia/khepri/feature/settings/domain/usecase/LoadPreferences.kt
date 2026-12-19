package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository
import javax.inject.Inject

class LoadPreferences @Inject constructor(private val repository: SettingsRepository) {
    suspend operator fun invoke(): Outcome<Preferences> = repository.preferences()
}
