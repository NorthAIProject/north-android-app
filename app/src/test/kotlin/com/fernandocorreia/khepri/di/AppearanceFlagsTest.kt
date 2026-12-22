package com.fernandocorreia.khepri.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceSetting
import com.fernandocorreia.khepri.feature.settings.domain.appearance.StoredAppearance
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppearanceFlagsTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun `follows the phone until something is chosen, then keeps the choice and who it is unsent for`() = runTest {
        val flags =
            AppearanceFlags(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    File(folder.root, "device.preferences_pb")
                }
            )
        assertEquals(StoredAppearance(), flags.read())
        val unsent = StoredAppearance(AppearanceSetting.Dark, unsentFor = "ana")
        flags.write(unsent)
        assertEquals(unsent, flags.read())
        flags.write(unsent.copy(unsentFor = null))
        assertEquals(StoredAppearance(AppearanceSetting.Dark), flags.read())
    }

    @Test
    fun `an unreadable or unwritable file follows the phone and never throws`() = runTest {
        val broken =
            AppearanceFlags(
                object : DataStore<Preferences> {
                    override val data: Flow<Preferences> = flow { throw IOException("disk") }

                    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                        throw IOException("disk")
                }
            )
        assertEquals(StoredAppearance(), broken.read())
        broken.write(StoredAppearance(AppearanceSetting.Dark))
    }
}
