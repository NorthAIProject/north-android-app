package com.fernandocorreia.khepri.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OrbFlagTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun `the hint shows until the orb is held once`() = runTest {
        val flag =
            OrbFlag(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    File(folder.root, "device.preferences_pb")
                }
            )
        assertTrue(flag.shown.first())
        flag.held()
        assertFalse(flag.shown.first())
    }

    @Test
    fun `an unreadable or unwritable file shows no hint and never throws`() = runTest {
        val broken =
            OrbFlag(
                object : DataStore<Preferences> {
                    override val data: Flow<Preferences> = flow { throw IOException("disk") }

                    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                        throw IOException("disk")
                }
            )
        assertEquals(listOf(false), broken.shown.toList())
        broken.held()
    }
}
