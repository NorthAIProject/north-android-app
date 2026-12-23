package com.fernandocorreia.khepri.core.database

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.database.snapshot.CachedSnapshot
import com.fernandocorreia.khepri.core.database.workout.WorkoutSnapshot
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseCleanerTest {
    private val database = testDatabase()
    private val cleaner = DatabaseCleaner(database)
    private val workout = WorkoutSnapshot("a", version = 1, savedAt = Instant.EPOCH, json = "{}")

    @After fun close() = database.close()

    private suspend fun signOut(reason: SignOutReason) {
        database.snapshots().put(CachedSnapshot("a", "today", "{}", Instant.EPOCH))
        database.workouts().put(workout)
        cleaner.afterLogout(reason)
        assertNull(database.snapshots().observe("a", "today").first())
    }

    @Test
    fun `an explicit sign-out empties the database`() = runTest {
        signOut(SignOutReason.Explicit)
        assertNull(database.workouts().read("a"))
    }

    @Test
    fun `a sign-out from a rejected token keeps only the workout under way`() = runTest {
        signOut(SignOutReason.Unauthorized)
        assertEquals(workout, database.workouts().read("a"))
    }
}
