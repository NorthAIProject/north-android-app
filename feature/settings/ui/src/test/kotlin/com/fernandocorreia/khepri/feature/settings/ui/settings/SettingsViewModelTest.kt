package com.fernandocorreia.khepri.feature.settings.ui.settings

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.AppVersion
import com.fernandocorreia.khepri.core.common.SignOutAction
import com.fernandocorreia.khepri.core.common.review.ReviewPrompter
import com.fernandocorreia.khepri.core.common.review.ReviewRecord
import com.fernandocorreia.khepri.core.common.review.ReviewStore
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.core.navigation.tour.TourStep
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.FakeReviewStore
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceSetting
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.settings.ui.FakeExportRepository
import com.fernandocorreia.khepri.feature.settings.ui.FakeSettingsRepository
import com.fernandocorreia.khepri.feature.settings.ui.FakeTourFlags
import com.fernandocorreia.khepri.feature.settings.ui.RecordingNavigator
import com.fernandocorreia.khepri.feature.settings.ui.appearanceChoice
import com.fernandocorreia.khepri.feature.settings.ui.exportAccount
import com.fernandocorreia.khepri.feature.settings.ui.sampleProfile
import java.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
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

    private val navigator = RecordingNavigator()
    private val reviews = FakeReviewStore()
    private val exports = FakeExportRepository()
    private var saved = SavedStateHandle()

    private fun build(
        prompter: ReviewPrompter = ReviewPrompter(reviews, Clock.systemUTC(), CoroutineScope(Dispatchers.Unconfined))
    ) =
        SettingsViewModel(
                LoadProfile(repository),
                SignOutAction { signOuts++ },
                tour,
                navigator,
                prompter,
                appearanceChoice(repository),
                exportAccount(exports),
                saved,
                bus,
                AppVersion("1.2.0", 42),
            )
            .also { model -> watching.launch(main.dispatcher) { model.state.collect {} } }

    private val model by lazy { build() }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `an export runs once at a time, then says it is saved`() {
        val gate = CompletableDeferred<Unit>()
        exports.gate = gate
        model.onEvent(SettingsEvent.Export("content://a"))
        settle()
        model.onEvent(SettingsEvent.Export("content://b"))
        settle()
        assertEquals(ExportState.Running, model.state.value.export)
        assertEquals(listOf("content://a"), exports.destinations)
        gate.complete(Unit)
        settle()
        assertEquals(ExportState.Saved, model.state.value.export)
    }

    @Test
    fun `an export that failed says why and can be tried again`() {
        exports.outcome = Outcome.Err(AppError.Storage)
        model.onEvent(SettingsEvent.Export("content://a"))
        settle()
        assertEquals(ExportState.Failed(AppError.Storage), model.state.value.export)
        exports.outcome = Outcome.Ok(Unit)
        model.onEvent(SettingsEvent.Export("content://a"))
        settle()
        assertEquals(ExportState.Saved, model.state.value.export)
    }

    @Test
    fun `an export ended by sign-out says nothing`() {
        exports.outcome = Outcome.Err(AppError.SignedOut)
        model.onEvent(SettingsEvent.Export("content://a"))
        settle()
        assertEquals(ExportState.Idle, model.state.value.export)
    }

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
    fun `sign out asks first, and a cancel signs nobody out`() {
        model.onEvent(SettingsEvent.AskSignOut)
        settle()
        assertEquals(true, model.state.value.confirmingSignOut)
        model.onEvent(SettingsEvent.CancelSignOut)
        settle()
        assertEquals(false, model.state.value.confirmingSignOut)
        assertEquals(0, signOuts)
        model.onEvent(SettingsEvent.AskSignOut)
        model.onEvent(SettingsEvent.SignOut)
        settle()
        assertEquals(1, signOuts)
        assertEquals(false, model.state.value.confirmingSignOut)
    }

    @Test
    fun `an open sign-out confirmation survives process death`() {
        model.onEvent(SettingsEvent.AskSignOut)
        saved = SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) })
        val restored = build()
        settle()
        assertEquals(true, restored.state.value.confirmingSignOut)
    }

    @Test
    fun `show me around restarts the tour and leaves Settings for More's root`() {
        model
        settle()
        model.onEvent(SettingsEvent.ShowMeAround)
        settle()
        assertEquals(TourStep.entries.first(), tour.current.value)
        assertEquals(listOf("popToRoot"), navigator.calls)
    }

    @Test
    fun `the rating switch shows this device's choice and keeps a change`() {
        reviews.stored.value = ReviewRecord(enabled = false)
        model
        settle()
        assertEquals(false, model.state.value.askToRate)
        model.onEvent(SettingsEvent.AskToRate(true))
        settle()
        assertEquals(true, model.state.value.askToRate)
        assertEquals(true, reviews.stored.value.enabled)
    }

    @Test
    fun `an appearance picked from the menu shows at once and is saved to the account`() {
        model
        settle()
        assertEquals(AppearanceState(AppearanceSetting.System), model.state.value.appearance)
        model.onEvent(SettingsEvent.OpenAppearance)
        settle()
        assertEquals(true, model.state.value.appearance.open)
        repository.gate = CompletableDeferred()
        model.onEvent(SettingsEvent.ChooseAppearance(AppearanceSetting.Dark))
        settle()
        assertEquals(AppearanceState(AppearanceSetting.Dark), model.state.value.appearance)
        assertEquals(listOf<Any>(AppearanceSetting.Dark), repository.sent)
    }

    @Test
    fun `an appearance the account did not take stays chosen and says why, until a save works`() {
        val offline = AppError.Network(interrupted = false)
        repository.saveFailure = Outcome.Err(offline)
        model
        settle()
        model.onEvent(SettingsEvent.ChooseAppearance(AppearanceSetting.Light))
        settle()
        assertEquals(AppearanceState(AppearanceSetting.Light, error = offline), model.state.value.appearance)
        repository.saveFailure = null
        model.onEvent(SettingsEvent.ChooseAppearance(AppearanceSetting.Light))
        settle()
        assertEquals(AppearanceState(AppearanceSetting.Light), model.state.value.appearance)
    }

    @Test
    fun `an appearance save cut short by a sign-out says nothing`() {
        repository.saveFailure = Outcome.Err(AppError.SignedOut)
        model
        settle()
        model.onEvent(SettingsEvent.ChooseAppearance(AppearanceSetting.Light))
        settle()
        assertNull(model.state.value.appearance.error)
    }

    @Test
    fun `the rating switch is unknown until read, and a write that fails leaves the stored choice`() {
        val unread =
            ReviewPrompter(
                object : ReviewStore {
                    override val record = MutableStateFlow(ReviewRecord(enabled = false))

                    override suspend fun update(change: (ReviewRecord) -> ReviewRecord): ReviewRecord? = null
                },
                Clock.systemUTC(),
                CoroutineScope(Dispatchers.Unconfined),
            )
        val model = build(unread)
        assertNull(SettingsUiState(version = "").askToRate)
        settle()
        assertEquals(false, model.state.value.askToRate)
        model.onEvent(SettingsEvent.AskToRate(true))
        settle()
        assertEquals(false, model.state.value.askToRate)
    }
}
