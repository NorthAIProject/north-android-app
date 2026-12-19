package com.fernandocorreia.khepri.feature.settings.ui.settings

import com.fernandocorreia.khepri.core.common.AppVersion
import com.fernandocorreia.khepri.core.common.SignOutAction
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.core.navigation.tour.TourStep
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.settings.ui.FakeSettingsRepository
import com.fernandocorreia.khepri.feature.settings.ui.FakeTourFlags
import com.fernandocorreia.khepri.feature.settings.ui.sampleProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class SettingsViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeSettingsRepository()
    private val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())
    private var signOuts = 0
    private val tour by lazy {
        GuidedTour(FakeTourFlags(), CoroutineScope(watching.coroutineContext + main.dispatcher))
    }

    private val model by lazy {
        SettingsViewModel(LoadProfile(repository), SignOutAction { signOuts++ }, tour, bus, AppVersion("1.2.0", 42))
            .also { model -> watching.launch(main.dispatcher) { model.state.collect {} } }
    }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `the account line shows the name and email, and the version reads as iOS's`() {
        model
        settle()
        assertEquals(AccountLine("Ana", "ana@example.com"), model.state.value.account)
        assertEquals("1.2.0 (42)", model.state.value.version)
    }

    @Test
    fun `a profile that does not load leaves the row reading Account`() {
        repository.failure = Outcome.Err(AppError.Network(interrupted = false))
        model
        settle()
        assertNull(model.state.value.account)
    }

    @Test
    fun `a rename saved on the account page shows when the root comes back`() {
        model
        settle()
        repository.profile = sampleProfile.copy(displayName = "Ana M")
        bus.changed(DataScope.Profile)
        settle()
        assertEquals("Ana M", model.state.value.account?.name)
        bus.changed(DataScope.Day)
        settle()
        assertEquals(2, repository.profileLoads)
    }

    @Test
    fun `sign out and show me around reach the app`() {
        model
        settle()
        model.onEvent(SettingsEvent.SignOut)
        model.onEvent(SettingsEvent.ShowMeAround)
        settle()
        assertEquals(1, signOuts)
        assertEquals(TourStep.entries.first(), tour.current.value)
    }
}
