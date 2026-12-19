package com.fernandocorreia.khepri.feature.settings.ui.more

import android.content.Context
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.AppDestination
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MoreScreenTest {
    @get:Rule val compose = createComposeRule()

    private val opened = mutableListOf<AppDestination>()

    private fun show(crewUnread: Int = 0) = compose.setContent {
        KhepriTheme { MoreScreen(onOpen = { opened += it }, crewUnread = crewUnread) }
    }

    @Test
    fun `every row opens where iOS's does, sections by their web names`() {
        show()
        MoreGroups.flatMap { it.rows }
            .forEach { row ->
                compose.onNodeWithTag("more-row-${row.id}").performScrollTo().assertHasClickAction().performClick()
            }
        assertEquals(
            listOf(AppDestination.WeeklyReview, AppDestination.Horizon) +
                listOf(
                        "daily",
                        "goals",
                        "check-ins",
                        "progress-check",
                        "reports",
                        "memories",
                        "knowledge",
                        "awards",
                        "friends",
                        "crews",
                        "inbox",
                        "nutrition",
                        "care",
                        "mind",
                        "decisions",
                    )
                    .map { AppDestination.Section(it) } +
                AppDestination.Settings,
            opened,
        )
    }

    @Test
    fun `TalkBack reads each row as one button with its title`() {
        show()
        MoreGroups.flatMap { it.rows }
            .forEach { row ->
                compose
                    .onNodeWithTag("more-row-${row.id}")
                    .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
                    .assert(hasText(ApplicationProvider.getApplicationContext<Context>().getString(row.title)))
            }
    }

    @Test
    fun `the crews row reads its unread count as part of the row, and no other row has one`() {
        show(crewUnread = 3)
        compose
            .onNodeWithTag("more-row-crews")
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Unread: 3"))
        compose
            .onNodeWithTag("more-row-friends")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }

    @Test
    fun `no unread crews draws no badge`() {
        show(crewUnread = 0)
        compose
            .onNodeWithTag("more-row-crews")
            .performScrollTo()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }
}
