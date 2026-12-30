package com.fernandocorreia.khepri.feature.progress.ui.fitness

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutWordsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `a time is to the nearest minute, without minutes on the hour`() {
        val times = listOf(38 * 60, 45 * 60 + 40, 46 * 60 + 30, 60 * 60, 59 * 60 + 45, 111 * 60, 0)
        var texts = emptyList<String>()
        compose.setContent { texts = times.map { workoutTime(Duration.ofSeconds(it.toLong())) } }
        compose.waitForIdle()
        assertEquals(listOf("38m", "46m", "46m", "1h", "1h", "1h 51m", "0m"), texts)
    }

    @Test
    fun `a pace is in minutes, however slow`() {
        assertEquals(listOf("6:08", "10:00", "64:17"), listOf(367.7, 599.6, 3_857.0).map(::paceClock))
    }
}
