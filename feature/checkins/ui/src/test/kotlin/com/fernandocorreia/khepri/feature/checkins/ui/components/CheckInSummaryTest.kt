package com.fernandocorreia.khepri.feature.checkins.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.checkins.ui.filed
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** When the check-in was filed and edited reads in the zone it is given, in the language's own short time (iOS). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class CheckInSummaryTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)

    private fun clock24Hour() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")
    }

    @Test
    fun `times read in the clock's zone, not the device's`() {
        clock24Hour()
        // Filed 07:30 UTC and edited 20:15 UTC: 16:30 and 05:15 the next morning in Tokyo.
        shots.show { CheckInSummary(filed, ZoneId.of("Asia/Tokyo")) }
        compose.onNodeWithText("16:30 · iPhone · edited 05:15").assertExists()
    }

    @Test
    fun `the time follows the language's short style, as iOS writes it`() {
        clock24Hour()
        shots.show { CheckInSummary(filed, ZoneOffset.UTC) }
        compose.onNodeWithText("07:30 · iPhone · edited 20:15").assertExists()
        shots.language = "es"
        compose.onNodeWithText("7:30", substring = true).assertExists()
        compose.onNodeWithText("07:30", substring = true).assertDoesNotExist()
    }
}
