package com.fernandocorreia.khepri.core.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MessageFieldTest {
    @get:Rule val compose = createComposeRule()

    private var text by mutableStateOf("")

    private fun show() = compose.setContent {
        KhepriTheme { MessageField(text, { text = it }, "Message", capped = { it.take(MOST) }) }
    }

    private val field
        get() = compose.onNodeWithTag("composer")

    private fun cursor() = field.fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]

    @Test
    fun `a message put there to edit is written on from its end`() {
        show()
        compose.runOnIdle { text = "5k at 7" }
        compose.waitForIdle()
        assertEquals(TextRange(7), cursor())
        field.performTextInput("?")
        assertEquals("5k at 7?", text)
    }

    @Test
    fun `what is typed in the middle stays there`() {
        show()
        field.performTextInput("5k 7")
        field.performTextInputSelection(TextRange(3))
        field.performTextInput("at ")
        assertEquals("5k at 7", text)
        assertEquals(TextRange(6), cursor())
    }

    @Test
    fun `too much is cut, and sending empties it`() {
        show()
        field.performTextInput("x".repeat(MOST + 5))
        assertEquals(MOST, text.length)
        compose.runOnIdle { text = "" }
        compose.waitForIdle()
        assertEquals(TextRange(0), cursor())
    }

    private companion object {
        const val MOST = 20
    }
}
