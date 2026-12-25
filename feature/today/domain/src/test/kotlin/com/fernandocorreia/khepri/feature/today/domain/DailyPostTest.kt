package com.fernandocorreia.khepri.feature.today.domain

import com.fernandocorreia.khepri.feature.today.domain.model.DailyPost
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** iOS `DailyPostTests`; its fourth, the calendar day, is the repository's: here the day is a `LocalDate`. */
class DailyPostTest {
    private fun post(body: String = "One.\n\nTwo.\r\n\r\nThree.", kudos: Int = 0, kudoed: Boolean = false) =
        DailyPost("p1", LocalDate.of(2026, 10, 20), "Water before meals", body, aiGenerated = true, kudos, kudoed)

    @Test
    fun `splits the body on blank lines`() {
        assertEquals(listOf("One.", "Two.", "Three."), post().paragraphs)
        assertEquals(listOf("Only one."), post(body = "  \n\nOnly one.\n\n ").paragraphs)
    }

    @Test
    fun `kudos flips once and never goes negative`() {
        val given = post(kudos = 2).withKudos(true)
        assertEquals(3 to true, given.kudos to given.kudoed)
        assertEquals(3, given.withKudos(true).kudos, "giving twice counts once")
        assertEquals(2, given.withKudos(false).kudos)
        assertEquals(0, post(kudos = 0, kudoed = true).withKudos(false).kudos)
    }

    @Test
    fun `the draft names the post`() {
        assertEquals("About today's post, \"Water before meals\": ", post().coachDraft)
    }
}
