package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class ChartSemanticsTest {
    @get:Rule val compose = createComposeRule()

    private val chart = Modifier.fillMaxWidth().height(160.dp)

    @Test
    fun `each chart is one element that reads the caller's description`() {
        compose.setContent {
            KhepriTheme {
                Column {
                    MarkedLineChart(sampleLift(), "Estimated max by day", sampleDateLabel, sampleValueLabel, chart)
                    WeekColumns(samplePlanWeeks(), "Planned and done sessions by week", chart)
                    LoadBars(sampleLoadWeeks(), "Working sets by week", sampleValueLabel, chart)
                    DayBars(sampleDays(), "Water by day", chart)
                    PairedBars(
                        PairedBar("Push", 24.0, "24 sets"),
                        PairedBar("Pull", 19.0, "19 sets"),
                        "Push 24, pull 19",
                    )
                }
            }
        }

        listOf(
                "Water by day",
                "Estimated max by day",
                "Planned and done sessions by week",
                "Working sets by week",
                "Push 24, pull 19",
            )
            .forEach { compose.onNodeWithContentDescription(it).assertExists() }
        compose.onAllNodesWithText("Push").assertCountEquals(0)
    }

    @Test
    fun `sets per muscle read a row at a time`() {
        compose.setContent { KhepriTheme { BandBarChart(sampleBandRows()) } }

        sampleBandRows().forEach { compose.onNodeWithContentDescription(it.description).assertExists() }
        compose.onAllNodesWithText("Quads").assertCountEquals(0)
    }

    @Test
    fun `nothing to draw has nothing to read`() {
        compose.setContent {
            KhepriTheme {
                Column {
                    MarkedLineChart(emptyList(), "Estimated max by day", sampleDateLabel, sampleValueLabel, chart)
                    WeekColumns(emptyList(), "Planned and done sessions by week", chart)
                    LoadBars(emptyList(), "Working sets by week", sampleValueLabel, chart)
                }
            }
        }

        listOf("Water by day", "Estimated max by day", "Planned and done sessions by week", "Working sets by week")
            .forEach {
                compose.onNodeWithContentDescription(it).assertDoesNotExist()
            }
    }

    @Test
    fun `weeks with no label still draw`() {
        compose.setContent {
            KhepriTheme {
                Column {
                    LoadBars(
                        sampleLoadWeeks().map { it.copy(label = "") },
                        "Working sets by week",
                        sampleValueLabel,
                        chart,
                    )
                    LoadBars(listOf(WeekLoad(" ", 4.0)), "One week", sampleValueLabel, chart)
                    WeekColumns(samplePlanWeeks().map { it.copy(label = "") }, "Sessions by week", chart)
                }
            }
        }

        listOf("Working sets by week", "One week", "Sessions by week").forEach {
            compose.onNodeWithContentDescription(it).assertExists()
        }
    }

    @Test
    fun `series charts and the donut read the caller's description, and nothing when empty`() {
        compose.setContent {
            KhepriTheme {
                Column {
                    SeriesBars(sampleWeekdays, sampleSteps, "Steps by day", sampleValueLabel, chart)
                    SeriesLines(sampleWeekdays, sampleMood, "Mood by day", sampleValueLabel, chart)
                    DonutChart(listOf(DonutSlice(1.0, Color.Red)), "Activities", chart)
                    SeriesBars(emptyList(), emptyList(), "No bars", sampleValueLabel, chart)
                    SeriesLines(sampleWeekdays, listOf(ChartSeries("Mood", listOf(null))), "No line", sampleValueLabel)
                    DonutChart(listOf(DonutSlice(0.0, Color.Red)), "No parts", chart)
                }
            }
        }

        listOf("Steps by day", "Mood by day", "Activities").forEach {
            compose.onNodeWithContentDescription(it).assertExists()
        }
        listOf("No bars", "No line", "No parts").forEach {
            compose.onNodeWithContentDescription(it).assertDoesNotExist()
        }
        compose.onAllNodesWithText("Mood").assertCountEquals(0)
    }
}
