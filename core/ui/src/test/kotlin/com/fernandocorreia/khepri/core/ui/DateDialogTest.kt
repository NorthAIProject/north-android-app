package com.fernandocorreia.khepri.core.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class DateDialogTest {
    @get:Rule val compose = createComposeRule()

    private val picked = mutableListOf<LocalDate>()
    private val today = LocalDate.of(2026, 10, 15)

    private fun show(date: LocalDate, latest: LocalDate, earliest: LocalDate? = null) = compose.setContent {
        KhepriTheme {
            if (earliest == null) DateDialog(date, latest, onDismiss = {}, onPick = { picked += it })
            else DateDialog(date, latest, onDismiss = {}, onPick = { picked += it }, earliest = earliest)
        }
    }

    private fun day(text: String) = compose.onNodeWithText(text, substring = true)

    private fun ok() = compose.onNodeWithTag("date-dialog-ok")

    @Test
    fun `a day that has passed opens at the first there is, and is not one to confirm`() {
        show(LocalDate.of(2024, 9, 1), latest = today.plusYears(20), earliest = today)
        ok().assertIsNotEnabled()
        day("October 14, 2026").assertIsNotEnabled()
        day("October 20, 2026").assertIsEnabled().performClick()
        ok().performClick()
        assertEquals(listOf(LocalDate.of(2026, 10, 20)), picked)
    }

    @Test
    fun `a calendar of days behind ends at the last`() {
        show(today, latest = today)
        day("October 16, 2026").assertIsNotEnabled()
        day("October 1, 2026").performClick()
        ok().performClick()
        assertEquals(listOf(LocalDate.of(2026, 10, 1)), picked)
    }
}
