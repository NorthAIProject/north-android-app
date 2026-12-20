package com.fernandocorreia.khepri.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.fernandocorreia.khepri.core.common.review.ReviewRecord
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReviewFlagsTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun `a fresh file is switched on and empty, and every field survives a write`() = runTest {
        val file = File(folder.root, "device.preferences_pb")
        val flags = ReviewFlags(PreferenceDataStoreFactory.create(scope = backgroundScope) { file })
        assertEquals(ReviewRecord(), flags.record.first())
        val full =
            ReviewRecord(
                enabled = false,
                firstSeenAt = Instant.ofEpochMilli(1_800_000_000_123),
                successCount = 2,
                lastCountedDay = LocalDate.of(2027, 1, 15),
                lastPromptAt = Instant.ofEpochMilli(1_800_100_000_000),
                milestones = setOf("firstWorkout"),
            )
        assertEquals(full, flags.update { full })
        assertEquals(full, flags.record.first())
        assertEquals(ReviewRecord(enabled = false), flags.update { ReviewRecord(enabled = false) })
        assertEquals(ReviewRecord(enabled = false), flags.record.first())
    }

    @Test
    fun `an unreadable file reads as switched off, an unwritable one answers null, and neither throws`() = runTest {
        val broken =
            ReviewFlags(
                object : DataStore<Preferences> {
                    override val data: Flow<Preferences> = flow { throw IOException("disk") }

                    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                        throw IOException("disk")
                }
            )
        assertEquals(listOf(ReviewRecord(enabled = false)), broken.record.toList())
        assertNull(broken.update { it.copy(successCount = 1) })
    }
}
