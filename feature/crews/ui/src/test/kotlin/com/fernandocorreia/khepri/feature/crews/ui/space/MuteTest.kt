package com.fernandocorreia.khepri.feature.crews.ui.space

import java.time.Duration
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** iOS `CrewNotifySheetTests`. */
class MuteTest {
    private val now = Instant.ofEpochSecond(1_800_000_000)

    @Test
    fun `one that is on is the first choice and keeps its end`() {
        val until = now + Duration.ofHours(5)
        assertEquals(Mute.Current(until), Mute.initial(until, now))
        assertEquals(until, Mute.Current(until).until(now))
        assertEquals(
            listOf(Mute.Current(until), Mute.Off, Mute.Hour, Mute.Day, Mute.Week),
            Mute.choices(until, now),
        )
    }

    @Test
    fun `one that is over, or none, starts off`() {
        val past = now - Duration.ofMinutes(1)
        assertEquals(Mute.Off, Mute.initial(past, now))
        assertEquals(Mute.Off, Mute.initial(null, now))
        assertEquals(listOf(Mute.Off, Mute.Hour, Mute.Day, Mute.Week), Mute.choices(past, now))
        assertNull(Mute.Off.until(now))
        assertEquals(now + Duration.ofHours(1), Mute.Hour.until(now))
    }
}
