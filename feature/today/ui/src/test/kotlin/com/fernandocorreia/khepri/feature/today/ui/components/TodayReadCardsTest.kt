package com.fernandocorreia.khepri.feature.today.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.today.domain.model.Headline
import com.fernandocorreia.khepri.feature.today.ui.activeGoals
import com.fernandocorreia.khepri.feature.today.ui.lowRecovery
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class TodayReadCardsTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)

    private val opened = mutableListOf<String>()

    private fun news(count: Int, open: (String) -> Unit = { opened += it }) = shots.show {
        val browser =
            object : UriHandler {
                override fun openUri(uri: String) = open(uri)
            }
        CompositionLocalProvider(LocalUriHandler provides browser) {
            NewsCard(List(count) { Headline("Headline $it", "BBC", "https://example.com/$it") })
        }
    }

    @Test
    fun `recovery reads as one sentence`() {
        shots.show { RecoveryCard(lowRecovery.copy(points = 0)) }
        compose.onNodeWithContentDescription("Recovery 0 out of 100, Under your usual").assertExists()
        compose.onNodeWithTag("recovery-hrv").assertTextContains("38ms").assertTextContains("Below your usual")
    }

    @Test
    fun `goals count and show progress, or milestones without it`() {
        shots.show { GoalsCard(activeGoals) }
        compose.onNodeWithText("3 active").assertExists()
        compose
            .onNodeWithTag("goal-g1")
            .assertTextContains("Run 10 km")
            .assertTextContains("Fitness")
            .assertContentDescriptionContains("Progress 0%")
        compose.onNodeWithTag("goal-g2").assertContentDescriptionContains("1 of 4 milestones done")
        // Neither, and an area this build does not know.
        compose.onNodeWithTag("goal-g3").assertTextContains("Family")
    }

    @Test
    fun `no goals says so`() {
        shots.show { GoalsCard(emptyList()) }
        compose.onNodeWithText("No active goals yet.").assertExists()
        compose.onNodeWithText("0 active").assertDoesNotExist()
    }

    @Test
    fun `at most four headlines, and one opens its link`() {
        news(count = 6)
        compose.onAllNodesWithTag("news-headline").assertCountEquals(4)
        compose.onNodeWithText("Headline 2").performClick()
        assertEquals(listOf("https://example.com/2"), opened)
    }

    @Test
    fun `with no browser a headline does nothing`() {
        news(count = 1) { throw IllegalArgumentException("No browser") }
        compose.onNodeWithText("Headline 0").performClick()
        compose.onNodeWithTag("news-card").assertExists()
    }
}
