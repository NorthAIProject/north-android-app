package com.fernandocorreia.khepri.feature.settings.ui.delete

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.SignOutAction
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.usecase.DeleteAccount
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.settings.ui.FakeSettingsRepository
import com.fernandocorreia.khepri.feature.settings.ui.RecordingNavigator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class DeleteAccountViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension()

    private val repository = FakeSettingsRepository()
    private val navigator = RecordingNavigator()
    private val watching = CoroutineScope(SupervisorJob())
    private var signOuts = 0
    private var saved = SavedStateHandle()

    private fun build() =
        DeleteAccountViewModel(
                LoadProfile(repository),
                DeleteAccount(repository, immediateAccountWrites(), SignOutAction { signOuts++ }),
                navigator,
                saved,
            )
            .also { model -> watching.launch(main.dispatcher) { model.state.collect {} } }

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `Delete waits for the account's email, matched ignoring case and surrounding spaces`() {
        val model = build()
        assertEquals("ana@example.com", model.state.value.email)
        model.onEvent(DeleteAccountEvent.Typed("ana@example.co"))
        assertFalse(model.state.value.canDelete)
        model.onEvent(DeleteAccountEvent.Delete)
        assertEquals(emptyList<Any>(), repository.sent)
        model.onEvent(DeleteAccountEvent.Typed(" ANA@Example.com "))
        assertTrue(model.state.value.canDelete)
    }

    @Test
    fun `a deleted account signs out, sending the email as typed without its spaces`() {
        val model = build()
        model.onEvent(DeleteAccountEvent.Typed("Ana@example.com "))
        model.onEvent(DeleteAccountEvent.Delete)
        assertEquals(listOf<Any>("delete:Ana@example.com"), repository.sent)
        assertEquals(1, signOuts)
    }

    @Test
    fun `a refused delete keeps the sheet, says why and does not sign out`() {
        val model = build()
        val refused = AppError.Refused("email_mismatch", "That is not your email.")
        repository.saveFailure = Outcome.Err(refused)
        model.onEvent(DeleteAccountEvent.Typed("ana@example.com"))
        model.onEvent(DeleteAccountEvent.Delete)
        assertEquals(refused, model.state.value.error)
        assertFalse(model.state.value.deleting)
        assertEquals(0, signOuts)
        assertEquals(emptyList<String>(), navigator.calls)
    }

    @Test
    fun `a delete cut short by its own sign-out keeps the button busy`() {
        val model = build()
        repository.saveFailure = Outcome.Err(AppError.SignedOut)
        model.onEvent(DeleteAccountEvent.Typed("ana@example.com"))
        model.onEvent(DeleteAccountEvent.Delete)
        assertTrue(model.state.value.deleting)
        assertNull(model.state.value.error)
    }

    @Test
    fun `while it deletes, a second tap and Cancel do nothing`() {
        val model = build()
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        model.onEvent(DeleteAccountEvent.Typed("ana@example.com"))
        model.onEvent(DeleteAccountEvent.Delete)
        model.onEvent(DeleteAccountEvent.Delete)
        model.onEvent(DeleteAccountEvent.Cancel)
        assertTrue(model.state.value.deleting)
        gate.complete(Unit)
        assertEquals(1, repository.sent.size)
        assertEquals(emptyList<String>(), navigator.calls)
        assertEquals(1, signOuts)
    }

    @Test
    fun `Cancel closes the sheet`() {
        build().onEvent(DeleteAccountEvent.Cancel)
        assertEquals(listOf("close"), navigator.calls)
    }

    @Test
    fun `what was typed comes back after process death`() {
        build().onEvent(DeleteAccountEvent.Typed("ana@"))
        val again = build()
        assertEquals("ana@", again.state.value.typed)
    }

    @Test
    fun `an email that never loaded offers Try Again, which loads it`() {
        repository.failure = Outcome.Err(AppError.Network(interrupted = false))
        val model = build()
        assertTrue(model.state.value.canRetry)
        repository.failure = null
        model.onEvent(DeleteAccountEvent.Retry)
        assertEquals("ana@example.com", model.state.value.email)
        assertFalse(model.state.value.canRetry)
    }
}
