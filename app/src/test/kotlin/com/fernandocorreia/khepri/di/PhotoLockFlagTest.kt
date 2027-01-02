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

class PhotoLockFlagTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun `the lock is on until it is switched off, and can be switched on again`() = runTest {
        val flag =
            PhotoLockFlag(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    File(folder.root, "device.preferences_pb")
                }
            )
        assertFalse(flag.isOff.first())
        flag.setOff(true)
        assertTrue(flag.isOff.first())
        flag.setOff(false)
        assertFalse(flag.isOff.first())
    }

    @Test
    fun `an unreadable or unwritable file leaves the photos locked and never throws`() = runTest {
        val broken =
            PhotoLockFlag(
                object : DataStore<Preferences> {
                    override val data: Flow<Preferences> = flow { throw IOException("disk") }

                    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                        throw IOException("disk")
                }
            )
        assertEquals(listOf(false), broken.isOff.toList())
        broken.setOff(true)
    }
}
