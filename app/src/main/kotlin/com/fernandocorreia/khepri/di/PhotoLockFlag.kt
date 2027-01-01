package com.fernandocorreia.khepri.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.fernandocorreia.khepri.feature.progress.domain.lock.PhotoLockStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Whether the lock on kept progress photos was switched off, in the device's own file beside the tour's flag. */
class PhotoLockFlag(private val dataStore: DataStore<Preferences>) : PhotoLockStore {
    override val isOff: Flow<Boolean> =
        dataStore.data
            .map { it[key] == true }
            // Unreadable: the photos stay locked.
            .catch { if (it is IOException) emit(false) else throw it }
            .distinctUntilChanged()

    override suspend fun setOff(off: Boolean) {
        try {
            dataStore.edit { it[key] = off }
        } catch (expected: IOException) {
            // Unwritable: the lock stays as it was, which is better than a crash.
        }
    }

    private companion object {
        val key = booleanPreferencesKey("progress_photos_unlocked")
    }
}
