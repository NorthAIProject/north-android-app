package com.fernandocorreia.khepri.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TourFlagsTest {
    @get:Rule val folder = TemporaryFolder()

    private fun TestScope.flags() =
        TourFlags(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { File(folder.root, "device.preferences_pb") }
        )

    @Test
    fun `not finished until set, then as last set`() = runTest {
        val flags = flags()
        assertFalse(flags.finished())
        flags.setFinished(true)
        assertTrue(flags.finished())
        flags.setFinished(false)
        assertFalse(flags.finished())
    }

    @Test
    fun `an unreadable or unwritable file reads as not finished and never throws`() = runTest {
        val broken =
            TourFlags(
                object : DataStore<Preferences> {
                    override val data: Flow<Preferences> = flow { throw IOException("disk") }

                    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                        throw IOException("disk")
                }
            )
        assertFalse(broken.finished())
        broken.setFinished(true)
    }
}
