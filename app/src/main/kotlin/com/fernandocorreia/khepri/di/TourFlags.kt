package com.fernandocorreia.khepri.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.fernandocorreia.khepri.core.navigation.tour.TourFlagStore
import java.io.IOException
import kotlinx.coroutines.flow.first

/** The tour's finished flag, in the device's own file: not cleared at sign-out (iOS keeps it in `UserDefaults`). */
class TourFlags(private val dataStore: DataStore<Preferences>) : TourFlagStore {
    override suspend fun finished(): Boolean =
        try {
            dataStore.data.first()[key] ?: false
        } catch (expected: IOException) {
            false
        }

    override suspend fun setFinished(value: Boolean) {
        try {
            dataStore.edit { it[key] = value }
        } catch (expected: IOException) {
            // Unwritable: the tour shows again at the next launch, which is better than a crash.
        }
    }

    private companion object {
        val key = booleanPreferencesKey("guided_tour_finished")
    }
}
