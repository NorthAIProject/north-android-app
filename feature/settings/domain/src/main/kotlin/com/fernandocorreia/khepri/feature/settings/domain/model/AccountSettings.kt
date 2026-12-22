package com.fernandocorreia.khepri.feature.settings.domain.model

import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceSetting

/** The settings every device of an account shares. [appearance] is null until the person has chosen one anywhere. */
data class AccountSettings(val locale: String, val appearance: AppearanceSetting?)
