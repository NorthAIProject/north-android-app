package com.fernandocorreia.khepri.feature.settings.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.NotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.repository.SettingsRepository
import javax.inject.Inject

/** No other screen shows these; the page keeps the server's copy. */
class SaveNotificationSettings
@Inject
constructor(private val repository: SettingsRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(settings: NotificationSettings): Outcome<NotificationSettings> = writes.run {
        repository.saveNotifications(settings)
    }
}
