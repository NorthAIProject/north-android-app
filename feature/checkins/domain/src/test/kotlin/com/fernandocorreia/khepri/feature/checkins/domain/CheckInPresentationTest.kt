package com.fernandocorreia.khepri.feature.checkins.domain

import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInDayState
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInTags
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import java.time.Instant
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `CheckInPresentationTests`, with iOS's values. */
class CheckInPresentationTest {
    @Test
    fun `tags are trimmed, deduplicated and kept in order`() {
        assertEquals(listOf("travel", "long-run"), CheckInTags.parse(" travel, #long-run ,, Travel,  "))
        assertEquals(emptyList<String>(), CheckInTags.parse(""))
        assertEquals("travel, long-run", CheckInTags.text(listOf("travel", "long-run")))
    }

    @Test
    fun `a save in the same minute is not an edit`() {
        val filed = Instant.ofEpochSecond(1_790_000_000)
        assertFalse(checkIn(filed, filed.plusSeconds(30)).wasEdited)
        assertTrue(checkIn(filed, filed.plusSeconds(3_600)).wasEdited)
    }

    private fun checkIn(created: Instant, updated: Instant) =
        SavedCheckIn(
            id = "c1",
            date = LocalDate.of(2026, 10, 9),
            mood = 4,
            energy = 3,
            stress = null,
            sleepQuality = null,
            wins = "",
            challenges = "",
            notes = "",
            tags = emptyList(),
            relatedGoalId = null,
            relatedGoalTitle = null,
            source = "ios",
            createdAt = created,
            updatedAt = updated,
        )

    @Test
    fun `a state this build does not know reads as none`() {
        assertEquals(CheckInDayState.Checked, CheckInDayState.of("checked"))
        assertEquals(CheckInDayState.Rest, CheckInDayState.of("rest"))
        assertEquals(CheckInDayState.None, CheckInDayState.of("holiday"))
    }
}
