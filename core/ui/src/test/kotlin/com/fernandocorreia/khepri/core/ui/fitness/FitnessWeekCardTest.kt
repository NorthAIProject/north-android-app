package com.fernandocorreia.khepri.core.ui.fitness

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.DailyAmount
import com.fernandocorreia.khepri.core.model.FitnessSnapshot
import com.fernandocorreia.khepri.core.model.FitnessWorkout
import com.fernandocorreia.khepri.core.model.WorkoutKind
import com.fernandocorreia.khepri.core.model.week
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h1700dp-xhdpi")
class FitnessWeekCardTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val wednesday = LocalDate.of(2026, 9, 23)
    private val run =
        FitnessWorkout("run", WorkoutKind.Run, wednesday.atTime(7, 0).toInstant(ZoneOffset.UTC), Duration.ofMinutes(38))
    private val week =
        FitnessSnapshot(
                steps =
                    listOf(6_840.0, 0.0, 11_460.0).mapIndexed { i, steps ->
                        DailyAmount(LocalDate.of(2026, 9, 21 + i), steps)
                    },
                distanceKm = listOf(DailyAmount(wednesday, 13.5)),
                workouts = listOf(run),
            )
            .week(wednesday, ZoneOffset.UTC, DayOfWeek.MONDAY)
    private val nothing = FitnessSnapshot().week(wednesday, ZoneOffset.UTC, DayOfWeek.MONDAY)

    @Test
    fun `the week, small on Today, and with nothing in it`() {
        shots.show {
            Surface(color = KhepriTheme.colors.background) {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp)) {
                    FitnessWeekCard(week)
                    FitnessWeekCard(week, onOpen = {})
                    FitnessWeekCard(nothing)
                }
            }
        }
        shots.capture("fitness_week")
        shots.appearance = Appearance.Dark
        shots.capture("fitness_week_dark")
        shots.appearance = Appearance.Light
        shots.language = "pt-PT"
        shots.capture("fitness_week_pt_pt")
        shots.language = "en"
        shots.fontScale = 2f
        shots.capture("fitness_week_2x")
    }

    @Test
    fun `the bars are one sentence, without the days to come`() {
        shots.show { FitnessWeekCard(week) }
        compose
            .onNodeWithContentDescription(
                "Monday 6,840 steps; Tuesday 0 steps; Wednesday 11,460 steps, workout",
                useUnmergedTree = true,
            )
            .assertExists()
        compose.onNodeWithTag("fitness-week").assertHasNoClickAction()
    }

    @Test
    fun `the small one opens, and is read as one button with its totals`() {
        var opened = 0
        shots.show { FitnessWeekCard(week, onOpen = { opened++ }) }
        val whole = compose.onNodeWithTag("fitness-week").fetchSemanticsNode()
        assertEquals(emptyList<Any>(), whole.children)
        assertEquals(
            listOf("18.3k", "steps", "38", "min active", "13.5", "km"),
            whole.config[SemanticsProperties.Text].map { it.text }.drop(1),
        )
        compose.onNodeWithTag("fitness-week").assertHasClickAction().performClick()
        assertEquals(1, opened)
    }
}
