package com.fernandocorreia.khepri.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.fernandocorreia.khepri.core.common.OrbHint
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** iOS `quickCoach.hasHeld`, in the device's own file beside the tour's flag. */
class OrbFlag(private val dataStore: DataStore<Preferences>) : OrbHint {
    override val shown: Flow<Boolean> =
        dataStore.data
            .map { it[key] != true }
            .catch { if (it is IOException) emit(false) else throw it }
            .distinctUntilChanged()

    override suspend fun held() {
        try {
            dataStore.edit { it[key] = true }
        } catch (expected: IOException) {
            // Unwritable: the hint stays, which is better than a crash.
        }
    }

    private companion object {
        val key = booleanPreferencesKey("coach_orb_held")
    }
}
