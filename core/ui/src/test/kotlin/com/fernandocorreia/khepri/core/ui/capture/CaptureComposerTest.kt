package com.fernandocorreia.khepri.core.ui.capture

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CaptureComposerTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `a review puts the keyboard away, however fast it is`() {
        val events = mutableListOf<CaptureEvent>()
        compose.setContent {
            KhepriTheme {
                Column {
                    // Without touch, focus that is cleared goes to the first thing that takes it.
                    Box(Modifier.size(1.dp).focusable())
                    CaptureComposer("Two eggs…", CaptureUiState("200 g rice"), onEvent = { events += it })
                }
            }
        }
        compose.onNodeWithTag("capture-text").performSemanticsAction(SemanticsActions.RequestFocus)
        compose.onNodeWithTag("capture-text").assertIsFocused()
        compose.onNodeWithTag("capture-review").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("capture-text").assertIsNotFocused()
        assertEquals(listOf<CaptureEvent>(CaptureEvent.Review), events)
    }
}
