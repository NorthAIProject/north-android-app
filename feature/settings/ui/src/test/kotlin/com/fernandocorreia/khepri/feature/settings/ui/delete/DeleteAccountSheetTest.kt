package com.fernandocorreia.khepri.feature.settings.ui.delete

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.feature.settings.ui.acknowledgements.AcknowledgementsPage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class DeleteAccountSheetTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)
    private val events = mutableListOf<DeleteAccountEvent>()
    private var state by mutableStateOf(DeleteAccountUiState(email = "ana@example.com"))

    private fun show() = shots.show { DeleteAccountContent(state, { events += it }) }

    @Test
    fun `the sheet in every variant`() {
        show()
        shots.capture("delete_account")
        shots.appearance = Appearance.Dark
        shots.capture("delete_account_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("delete_account_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("delete_account_pt_pt")
    }

    @Test
    fun `matched, deleting, refused and an email that never loaded`() {
        state = DeleteAccountUiState(email = "ana@example.com", typed = "ANA@example.com")
        show()
        shots.capture("delete_account_matched")
        state = state.copy(deleting = true)
        shots.capture("delete_account_deleting")
        state = state.copy(deleting = false, error = AppError.Refused("email_mismatch", "That is not your email."))
        shots.capture("delete_account_refused")
        state = DeleteAccountUiState(error = AppError.Network(interrupted = false))
        shots.capture("delete_account_failed")
    }

    @Test
    fun `Delete is off until the email matches, then sends Delete, and the keyboard's Done deletes nothing`() {
        show()
        compose.onNodeWithTag("delete-account-confirm").assertIsNotEnabled()
        state = state.copy(typed = "Ana@Example.com")
        compose.onNodeWithTag("delete-account-email").performImeAction()
        assertEquals(emptyList<DeleteAccountEvent>(), events)
        compose.onNodeWithTag("delete-account-confirm").assertIsEnabled().performClick()
        compose.onNodeWithTag("delete-account-cancel").performClick()
        assertEquals(listOf(DeleteAccountEvent.Delete, DeleteAccountEvent.Cancel), events)
    }

    @Test
    fun `acknowledgements`() {
        shots.show { AcknowledgementsPage(onBack = {}) }
        shots.capture("acknowledgements")
        shots.appearance = Appearance.Dark
        shots.capture("acknowledgements_dark")
        shots.appearance = Appearance.Light
        shots.fontScale = 2f
        shots.capture("acknowledgements_2x")
        shots.fontScale = 1f
        shots.language = "pt-PT"
        shots.capture("acknowledgements_pt_pt")
    }
}
