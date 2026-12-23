package com.fernandocorreia.khepri.feature.settings.domain.appearance

/** This phone's choice. [unsentFor] is the account that made it while its server does not have it yet. */
data class StoredAppearance(
    val setting: AppearanceSetting = AppearanceSetting.System,
    val unsentFor: String? = null,
)

/** Where the phone keeps its [StoredAppearance]. It outlives every account, as iOS `UserDefaults`. Never throws. */
interface AppearanceStore {
    /** Following the phone until something is chosen, and when the file cannot be read. */
    suspend fun read(): StoredAppearance

    suspend fun write(stored: StoredAppearance)
}
