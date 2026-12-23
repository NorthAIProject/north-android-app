package com.fernandocorreia.khepri.feature.workout.ui.entry

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WeightRowTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `a first weight is typed in one go`() {
        var state by mutableStateOf(SetEntryUiState("Goblet squat", isLoaded = true))
        compose.setContent {
            KhepriTheme {
                SetEntryContent(state, { if (it is SetEntryEvent.Weight) state = state.copy(typed = it.typed) })
            }
        }
        val field = compose.onNodeWithTag("set-weight")
        field.performClick()
        for (digit in listOf("2", "0")) {
            field.performTextInput(digit)
            field.assertIsFocused()
        }
        field.assertTextEquals("20")
    }
}
