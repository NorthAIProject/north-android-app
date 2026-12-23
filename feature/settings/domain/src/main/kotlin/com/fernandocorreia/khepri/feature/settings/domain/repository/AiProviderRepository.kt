package com.fernandocorreia.khepri.feature.settings.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.AiKey
import com.fernandocorreia.khepri.feature.settings.domain.model.AiSettings

/** The coach's own key (`/settings/ai`). Live calls only; the key is sent once and never read back. */
interface AiProviderRepository {
    suspend fun aiSettings(): Outcome<AiSettings>

    /** Stores [key] for the coach and answers the settings as they now are. */
    suspend fun saveAiKey(key: AiKey): Outcome<AiSettings>

    /** Back to Khepri's providers. */
    suspend fun removeAiKey(): Outcome<Unit>
}
