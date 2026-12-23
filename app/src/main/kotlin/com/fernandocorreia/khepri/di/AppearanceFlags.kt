package com.fernandocorreia.khepri.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceSetting
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceStore
import com.fernandocorreia.khepri.feature.settings.domain.appearance.StoredAppearance
import java.io.IOException
import kotlinx.coroutines.flow.first

/** iOS's `appearance` defaults, in the device's own file beside the tour's flag. */
class AppearanceFlags(private val dataStore: DataStore<Preferences>) : AppearanceStore {
    override suspend fun read(): StoredAppearance =
        try {
            val prefs = dataStore.data.first()
            StoredAppearance(AppearanceSetting.of(prefs[SETTING]), prefs[UNSENT_FOR])
        } catch (expected: IOException) {
            StoredAppearance()
        }

    override suspend fun write(stored: StoredAppearance) {
        try {
            dataStore.edit { prefs ->
                prefs[SETTING] = stored.setting.wire
                val unsentFor = stored.unsentFor
                if (unsentFor == null) prefs.remove(UNSENT_FOR) else prefs[UNSENT_FOR] = unsentFor
            }
        } catch (expected: IOException) {
            // Unwritable: the choice lasts until the app closes, which is better than a crash.
        }
    }

    private companion object {
        val SETTING = stringPreferencesKey("appearance")
        val UNSENT_FOR = stringPreferencesKey("appearance_unsent_for")
    }
}
