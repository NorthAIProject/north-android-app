package com.fernandocorreia.khepri.feature.settings.ui.account

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.domain.repository.UNKNOWN_VALUE
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveProfile
import com.fernandocorreia.khepri.feature.settings.ui.FakeSettingsRepository
import com.fernandocorreia.khepri.feature.settings.ui.sampleProfile
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class AccountViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeSettingsRepository()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())
    private val saved = SavedStateHandle()

    /** A phone in Tokyo; the account is in Lisbon. */
    private val clock = Clock.fixed(Instant.parse("2026-12-19T10:00:00Z"), ZoneId.of("Asia/Tokyo"))

    private fun build() =
        AccountViewModel(
                LoadProfile(repository),
                SaveProfile(repository, bus, immediateAccountWrites()),
                saved,
                clock,
                bus,
            )
            .also { model -> watching.launch(main.dispatcher) { model.state.collect {} } }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `offers this phone's time zone while the account's differs, and saves it with the name`() {
        val model = build()
        settle()
        assertTrue(model.state.value.offersDeviceZone)
        model.onEvent(AccountEvent.NameChanged("Ana Moreira"))
        settle()
        model.onEvent(AccountEvent.UseDeviceZone)
        settle()
        assertTrue(model.state.value.profile.hasChanges)
        assertFalse(model.state.value.offersDeviceZone)
        model.onEvent(AccountEvent.Save)
        settle()
        assertEquals(sampleProfile.copy(displayName = "Ana Moreira", timezone = "Asia/Tokyo"), repository.profile)
        assertFalse(model.state.value.profile.hasChanges)
        assertEquals(listOf(DataScope.Profile), bus.emitted)
    }

    @Test
    fun `an unsaved name survives process death and a reload, and a save lets it go`() {
        build().also { settle() }.onEvent(AccountEvent.NameChanged("Ana M"))
        settle()
        val restored = build()
        settle()
        assertEquals("Ana M", restored.state.value.profile.value?.displayName)
        assertTrue(restored.state.value.profile.hasChanges)
        restored.onEvent(AccountEvent.Save)
        settle()
        assertEquals(null, saved.get<String>("account-name"))
    }

    @Test
    fun `a tone this build does not know refuses the save and keeps the edit`() {
        repository.profile = sampleProfile.copy(coachingTone = CoachingTone.Unknown)
        val model = build()
        settle()
        model.onEvent(AccountEvent.NameChanged("Ana M"))
        settle()
        model.onEvent(AccountEvent.Save)
        settle()
        val error = model.state.value.profile.error as AppError.FieldValidation
        assertEquals(UNKNOWN_VALUE, error.fields["coachingTone"])
        assertEquals("Ana M", model.state.value.profile.value?.displayName)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `a failed load says why, and Try Again loads`() {
        repository.failure = Outcome.Err(AppError.Network(interrupted = false))
        val model = build()
        settle()
        assertEquals(AppError.Network(interrupted = false), model.state.value.profile.error)
        repository.failure = null
        model.onEvent(AccountEvent.Retry)
        settle()
        assertEquals(sampleProfile, model.state.value.profile.value)
    }

    @Test
    fun `a tone picked in Coaching Style reaches Account, keeping its unsaved name`() {
        repository.profile = sampleProfile.copy(coachingTone = CoachingTone.Unknown)
        val model = build()
        settle()
        assertTrue(model.state.value.needsTone)
        model.onEvent(AccountEvent.NameChanged("Ana M"))
        settle()
        repository.profile = sampleProfile.copy(coachingTone = CoachingTone.Warm)
        bus.changed(DataScope.Profile)
        settle()
        assertFalse(model.state.value.needsTone)
        assertEquals("Ana M", model.state.value.profile.value?.displayName)
    }

    @Test
    fun `a reload after Coaching Style saved that fails says so, and keeps what is shown`() {
        repository.profile = sampleProfile.copy(coachingTone = CoachingTone.Unknown)
        val model = build()
        settle()
        val offline = AppError.Network(interrupted = false)
        repository.failure = Outcome.Err(offline)
        bus.changed(DataScope.Profile)
        settle()
        assertEquals(offline, model.state.value.profile.error)
        assertEquals(CoachingTone.Unknown, model.state.value.profile.value?.coachingTone)
    }

    @Test
    fun `a name typed while the save runs stays, and so does its draft`() {
        val model = build()
        settle()
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        model.onEvent(AccountEvent.NameChanged("Ana M"))
        model.onEvent(AccountEvent.Save)
        settle()
        model.onEvent(AccountEvent.NameChanged("Ana Moreira"))
        gate.complete(Unit)
        settle()
        assertEquals("Ana Moreira", model.state.value.profile.value?.displayName)
        assertEquals("Ana M", repository.profile.displayName)
        assertEquals("Ana Moreira", saved.get<String>("account-name"))
    }
}
