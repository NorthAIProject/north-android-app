package com.fernandocorreia.khepri.feature.settings.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.api.model.PreferencesDto
import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.core.network.apiCall
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class StoredUnits @Inject constructor(private val api: SettingsApi, private val snapshots: AccountSnapshots) :
    AccountUnits {
    override val imperial: Flow<Boolean?> = snapshots.observe(PREFERENCES).map { it?.value }

    override suspend fun refresh() {
        snapshots.refresh(PREFERENCES, fetch = { apiCall(map = { it }) { api.getPreferences() } })
    }

    private companion object {
        val PREFERENCES =
            Snapshot("preferences", PreferencesDto.serializer()) {
                it.unitsSystem == PreferencesDto.UnitsSystem.IMPERIAL
            }
    }
}
