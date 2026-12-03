package com.fernandocorreia.khepri.feature.checkins.ui.components

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInStreak
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** iOS `CheckInStreakTests`, with iOS's values and copy. */
@RunWith(AndroidJUnit4::class)
class CheckInStreakTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources

    @Test
    fun `the headline says rest days plainly`() {
        assertEquals("1 day in a row", CheckInStreak(days = 1).headline(resources))
        assertEquals(
            "12 days in a row · 1 rest day",
            CheckInStreak(days = 12, best = 12, restsUsed = 1).headline(resources),
        )
        assertEquals(
            "15 days in a row · 2 rest days",
            CheckInStreak(days = 15, best = 15, restsUsed = 2).headline(resources),
        )
    }

    @Test
    fun `a new run names the best one, not the gap`() {
        assertEquals("New run starts today · best 23", CheckInStreak(days = 0, best = 23).headline(resources))
        assertEquals("1 day in a row", CheckInStreak(days = 1, best = 23).headline(resources))
        assertEquals("", CheckInStreak(days = 0, best = 0).headline(resources))
        assertFalse(CheckInStreak.None.hasHeadline)
        assertTrue(CheckInStreak(days = 0, best = 23).hasHeadline)
    }

    @Test
    fun `rest days in hand`() {
        assertNull(CheckInStreak(days = 7, restsHeld = 0).restsLabel(resources))
        assertEquals("1 rest day in hand", CheckInStreak(days = 7, restsHeld = 1).restsLabel(resources))
        assertEquals("2 rest days in hand", CheckInStreak(days = 14, restsHeld = 2).restsLabel(resources))
    }
}
