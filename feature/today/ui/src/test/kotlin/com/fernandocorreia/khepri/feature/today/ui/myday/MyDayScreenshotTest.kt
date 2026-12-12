package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.ui.day
import com.fernandocorreia.khepri.feature.today.ui.fullDay
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * My Day on its own, so the cards are not below Today's fold. A sheet is a second window the harness cannot capture, so
 * the sheets are drawn as their content on the sheet's colours; `MyDaySectionTest` drives the real sheet.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class MyDayScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private var section by mutableStateOf<Loadable<Day>>(Loadable.Content(fullDay()))
    private var sheet by mutableStateOf(DayCardKind.Fast)
    private var sheetDay by mutableStateOf(fullDay())
    private var sheetState by mutableStateOf(DaySheet(zone = ZoneOffset.UTC))

    private fun showSection() = shots.show {
        Surface(color = KhepriTheme.colors.background, contentColor = KhepriTheme.colors.foreground) {
            Column(
                Modifier.fillMaxSize().testTag("my-day-scroll").verticalScroll(rememberScrollState()).padding(16.dp)
            ) {
                MyDaySection(section, DaySheet(zone = ZoneOffset.UTC), onEvent = {})
            }
        }
    }

    private fun bottom() = compose.onNodeWithTag("my-day-scroll").performScrollToNode(hasTestTag("day-body"))

    private fun top() = compose.onNodeWithTag("my-day-scroll").performScrollToNode(hasTestTag("vitals-strip"))

    @Test
    fun `content in both appearances and large text`() {
        showSection()
        shots.capture("my_day_content_light")
        bottom()
        shots.capture("my_day_content_light_end")
        top()
        shots.appearance = Appearance.Dark
        shots.capture("my_day_content_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 1.3f
        shots.capture("my_day_content_1_3x")
        bottom()
        shots.capture("my_day_content_1_3x_end")
        top()
        shots.fontScale = 2f
        shots.capture("my_day_content_2x")
        bottom()
        shots.capture("my_day_content_2x_end")
    }

    @Test
    fun `content in European Portuguese, with four-digit numbers`() {
        showSection()
        shots.language = "pt-PT"
        shots.capture("my_day_content_pt_pt")
        bottom()
        shots.capture("my_day_content_pt_pt_end")
        top()
        shots.fontScale = 1.3f
        shots.capture("my_day_content_pt_pt_1_3x")
    }

    @Test
    fun `empty, loading and failed`() {
        showSection()
        section = Loadable.Content(day())
        shots.capture("my_day_empty")
        section = Loadable.Loading
        shots.capture("my_day_loading")
        section = Loadable.Failed(AppError.Network(interrupted = false))
        shots.capture("my_day_failed")
    }

    @Test
    fun `each sheet once`() {
        shots.show {
            Surface(color = KhepriTheme.colors.card, contentColor = KhepriTheme.colors.cardForeground) {
                DayCardDetail(sheet, sheetDay, sheetState, onEvent = {}, Modifier.padding(top = 16.dp))
            }
        }
        DayCardKind.entries.forEach { kind ->
            sheet = kind
            shots.capture("my_day_sheet_${kind.tag}")
        }
        sheet = DayCardKind.Fast
        sheetDay = day()
        sheetState = sheetState.copy(fastAction = ActionState.Failed(AppError.Network(interrupted = false)))
        shots.capture("my_day_sheet_fast_start_failed")
        sheetState = sheetState.copy(fastAction = ActionState.Running, startingHours = 16)
        shots.capture("my_day_sheet_fast_starting")
        shots.fontScale = 2f
        shots.capture("my_day_sheet_fast_starting_2x")
        sheetState = sheetState.copy(fastAction = ActionState.Idle, startingHours = null)
        shots.capture("my_day_sheet_fast_start_2x")
        shots.fontScale = 1f
        sheet = DayCardKind.Sleep
        sheetDay = fullDay()
        shots.appearance = Appearance.Dark
        shots.capture("my_day_sheet_sleep_dark")
        shots.appearance = Appearance.Light
        sheetDay = day().copy(sleep = fullDay().sleep?.copy(stages = emptyMap(), blocks = emptyList()))
        shots.capture("my_day_sheet_sleep_manual")
        sheetDay = day().copy(sleep = null)
        shots.capture("my_day_sheet_sleep_empty")
    }
}
