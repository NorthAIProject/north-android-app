package com.fernandocorreia.khepri.feature.onboarding.ui.wizard

import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthConnection
import com.fernandocorreia.khepri.core.common.HealthLink
import com.fernandocorreia.khepri.core.common.OnboardingGateway
import com.fernandocorreia.khepri.core.model.AccountProfile
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep
import com.fernandocorreia.khepri.feature.onboarding.domain.repository.OnboardingRepository
import com.fernandocorreia.khepri.feature.onboarding.domain.usecase.FinishOnboarding
import com.fernandocorreia.khepri.feature.onboarding.domain.usecase.LoadWizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.usecase.SaveWizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.usecase.SubmitOnboarding
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class WizardViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension()

    private class FakeRepository : OnboardingRepository {
        val drafts = mutableMapOf<String, WizardDraft>()
        val saves = mutableListOf<WizardDraft>()
        val submits = mutableListOf<WizardDraft>()
        var answer: Outcome<Unit> = Outcome.Ok(Unit)
        var submitGate: CompletableDeferred<Unit>? = null
        var draftGate: CompletableDeferred<Unit>? = null
        var saveGate: CompletableDeferred<Unit>? = null

        override suspend fun draft(userId: String): WizardDraft? {
            draftGate?.await()
            return drafts[userId]
        }

        override suspend fun saveDraft(userId: String, draft: WizardDraft) {
            saveGate?.await()
            saves += draft
            drafts[userId] = draft
        }

        override suspend fun clearDraft(userId: String) {
            drafts.remove(userId)
        }

        override suspend fun submit(draft: WizardDraft): Outcome<Unit> {
            submits += draft
            submitGate?.await()
            return answer
        }
    }

    /** As the session: answers kept after [answersSaved]; [onboardingDone] leaves onboarding unless [dropsDone]. */
    private class FakeGateway(var profile: AccountProfile? = AccountProfile("u1", "Alex")) : OnboardingGateway {
        val journal = mutableListOf<String>()
        var dropsDone = false

        override fun onboardingProfile(): AccountProfile? = profile

        override fun answersKept(userId: String): Boolean = profile?.userId == userId && "saved:$userId" in journal

        override suspend fun answersSaved(userId: String) {
            journal += "saved:$userId"
        }

        override suspend fun onboardingDone(userId: String) {
            if (dropsDone) return
            journal += "done:$userId"
            profile = null
        }
    }

    /** No Health Connect, unless a test says so: the health step then only leads on. */
    private class Phone : HealthConnection {
        override var availability = HealthAvailability.Unavailable
        override val link = flowOf(HealthLink())
        var answer: Outcome<Unit> = Outcome.Ok(Unit)
        var gate: CompletableDeferred<Unit>? = null
        val answered = mutableListOf<String>()

        override fun wanted() = error("askInOnboarding says it")

        override suspend fun askInOnboarding() = setOf("steps", "sleep")

        override suspend fun answeredInOnboarding(userId: String): Outcome<Unit> {
            answered += userId
            gate?.await()
            return answer
        }

        override suspend fun access() = error("not the wizard's to call")

        override suspend fun answered(switchOn: Boolean) = error("nobody is signed in yet")

        override suspend fun sync() = error("nobody is signed in yet")

        override fun refresh() = error("nobody is signed in yet")

        override suspend fun stop() = error("not the wizard's to call")

        override suspend fun stopAndDelete() = error("not the wizard's to call")
    }

    private val repository = FakeRepository()
    private val gateway = FakeGateway()
    private val health = Phone()
    private val effects = mutableListOf<WizardEffect>()
    private val watching = CoroutineScope(SupervisorJob())

    @AfterEach fun stopWatching() = watching.cancel()

    /** Built inside each test, after the extension has set Main. */
    private fun model(io: CoroutineDispatcher = main.dispatcher): WizardViewModel =
        WizardViewModel(
                gateway,
                LoadWizardDraft(repository),
                SaveWizardDraft(repository),
                SubmitOnboarding(repository, FakeDataChangeBus(), gateway, immediateAccountWrites()),
                FinishOnboarding(repository, gateway),
                health,
                object : DispatcherProvider {
                    override val main: CoroutineDispatcher = this@WizardViewModelTest.main.dispatcher
                    override val io: CoroutineDispatcher = io
                    override val default: CoroutineDispatcher = io
                },
            )
            .also { model -> watching.launch(main.dispatcher) { model.effects.collect { effects += it } } }

    private fun WizardViewModel.next() = onEvent(WizardEvent.Continue(state.value.step))

    private fun WizardViewModel.atGoal(): WizardViewModel = apply {
        next()
        onEvent(WizardEvent.Toggle(FocusArea.Fitness))
        next()
        onEvent(WizardEvent.Choose(CoachingStyle.Direct))
        next()
        onEvent(WizardEvent.Goal("Run a half marathon"))
    }

    @Test
    fun `each step waits for its answer`() {
        val model = model()
        model.next()
        assertEquals(WizardStep.FocusAreas, model.state.value.step)
        assertFalse(model.state.value.canContinue)
        model.next()
        assertEquals(WizardStep.FocusAreas, model.state.value.step)

        model.onEvent(WizardEvent.Toggle(FocusArea.Fitness))
        model.next()
        assertEquals(WizardStep.CoachingStyle, model.state.value.step)

        model.onEvent(WizardEvent.Choose(CoachingStyle.Custom))
        model.onEvent(WizardEvent.CustomStyle("short"))
        assertFalse(model.state.value.canContinue)
        model.onEvent(WizardEvent.CustomStyle("blunt, but ask first"))
        assertTrue(model.state.value.canContinue)
    }

    @Test
    fun `leaving the goal step sends the answers once`() {
        val model = model().atGoal()
        model.next()
        assertEquals(WizardStep.Health, model.state.value.step)
        assertEquals(1, repository.submits.size)
        assertEquals(listOf(FocusArea.Fitness), repository.submits.single().focusAreas)
        assertEquals("Run a half marathon", repository.submits.single().goal)
        assertFalse(model.state.value.canGoBack, "the answers are with the server")
        assertEquals(listOf("saved:u1"), gateway.journal)
        assertEquals(WizardStep.Health, repository.drafts["u1"]?.step)
        assertEquals(true, repository.drafts["u1"]?.submitted)

        model.next()
        assertEquals(WizardStep.Notifications, model.state.value.step)
        assertTrue(model.state.value.canGoBack)
        model.next()
        assertEquals(listOf<WizardEffect>(WizardEffect.AskNotifications), effects)
        model.onEvent(WizardEvent.NotificationsAnswered)
        assertEquals(listOf("saved:u1", "done:u1"), gateway.journal)
        assertNull(repository.drafts["u1"])
        assertEquals(1, repository.submits.size)
    }

    @Test
    fun `a server field error returns to its step`() {
        repository.answer =
            Outcome.Err(
                AppError.FieldValidation("Check the fields.", mapOf("focus_areas" to "Pick at least one focus area."))
            )
        val model = model().atGoal()
        model.next()
        assertEquals(WizardStep.FocusAreas, model.state.value.step)
        assertEquals("Pick at least one focus area.", model.state.value.fieldErrors["focus_areas"])
        assertNull(model.state.value.submitError, "a field error says it all")

        assertEquals(WizardStep.FocusAreas, repository.drafts["u1"]?.step, "a relaunch returns there too")

        model.onEvent(WizardEvent.Toggle(FocusArea.Health))
        assertEquals(emptyMap<String, String>(), model.state.value.fieldErrors)
    }

    @Test
    fun `several field errors go to the first step, and each clears with its own answer`() {
        repository.answer =
            Outcome.Err(
                AppError.FieldValidation(
                    "Check the fields.",
                    mapOf("goal_title" to "Make it shorter.", "focus_areas" to "Pick at least one focus area."),
                )
            )
        val model = model().atGoal()
        model.next()
        assertEquals(WizardStep.FocusAreas, model.state.value.step)
        model.onEvent(WizardEvent.Toggle(FocusArea.Health))
        assertEquals(mapOf("goal_title" to "Make it shorter."), model.state.value.fieldErrors)
        model.next()
        model.next()
        assertEquals(WizardStep.FirstGoal, model.state.value.step)
        assertEquals("Make it shorter.", model.state.value.fieldErrors["goal_title"])
    }

    @Test
    fun `a refusal naming no field of the wizard still says something`() {
        val error = AppError.FieldValidation("Check the fields.", mapOf("timezone" to "Unknown zone."))
        repository.answer = Outcome.Err(error)
        val model = model().atGoal()
        model.next()
        assertEquals(WizardStep.FirstGoal, model.state.value.step)
        assertEquals(error, model.state.value.submitError)
    }

    @Test
    fun `quitting halfway resumes where it stopped`() {
        val first = model()
        first.next()
        first.onEvent(WizardEvent.Toggle(FocusArea.Learning))
        first.next()

        val relaunched = model()
        assertEquals(WizardStep.CoachingStyle, relaunched.state.value.step)
        assertEquals(listOf(FocusArea.Learning), relaunched.state.value.draft.focusAreas)
    }

    @Test
    fun `continue while working does nothing`() {
        repository.submitGate = CompletableDeferred()
        val model = model().atGoal()
        model.next()
        assertTrue(model.state.value.working)
        assertFalse(model.state.value.canContinue)
        val saved = repository.saves.size
        model.next()
        model.onEvent(WizardEvent.Back)
        assertEquals(WizardStep.FirstGoal, model.state.value.step)
        assertEquals(saved, repository.saves.size)
        repository.submitGate?.complete(Unit)
        assertEquals(1, repository.submits.size)
        assertEquals(WizardStep.Health, model.state.value.step)
    }

    @Test
    fun `a failed submit stays on the goal step and can be tried again`() {
        val error = AppError.Network(interrupted = false)
        repository.answer = Outcome.Err(error)
        val model = model().atGoal()
        model.next()
        assertEquals(WizardStep.FirstGoal, model.state.value.step)
        assertEquals(error, model.state.value.submitError)
        assertFalse(model.state.value.working)
        assertTrue(model.state.value.canContinue)
        assertEquals(emptyList<String>(), gateway.journal)

        repository.answer = Outcome.Ok(Unit)
        model.next()
        assertNull(model.state.value.submitError)
        assertEquals(WizardStep.Health, model.state.value.step)
    }

    @Test
    fun `a submit ended by sign-out shows and saves nothing`() {
        for (error in listOf(AppError.SignedOut, AppError.Unauthorized("Sign in again."))) {
            repository.answer = Outcome.Err(error)
            val model = model().atGoal()
            val saved = repository.saves.size
            model.next()
            assertNull(model.state.value.submitError, error.toString())
            assertFalse(model.state.value.working)
            assertEquals(WizardStep.FirstGoal, model.state.value.step)
            assertEquals(saved, repository.saves.size)
            repository.drafts.clear()
        }
    }

    @Test
    fun `a wizard opened again after the answers were sent resumes at the primers`() {
        model().atGoal().next()
        val again = model()
        assertEquals(WizardStep.Health, again.state.value.step)
        assertTrue(again.state.value.draft.submitted)
        assertEquals(1, repository.submits.size)

        repository.drafts.clear()
        val noDraft = model()
        assertEquals(WizardDraft(step = WizardStep.Health, submitted = true), noDraft.state.value.draft)
    }

    @Test
    fun `a submitted draft the server sent back starts over`() {
        repository.drafts["u1"] =
            WizardDraft(step = WizardStep.Health, focusAreas = listOf(FocusArea.Work), submitted = true)
        val model = model()
        assertEquals(WizardDraft(), model.state.value.draft)
        assertEquals(WizardDraft(), repository.drafts["u1"])
    }

    @Test
    fun `nothing is drawn before the draft is read`() {
        repository.drafts["u1"] = WizardDraft(step = WizardStep.FirstGoal)
        repository.draftGate = CompletableDeferred()
        val model = model()
        assertFalse(model.state.value.loaded)
        model.next()
        model.onEvent(WizardEvent.Toggle(FocusArea.Work))
        model.onEvent(WizardEvent.Goal("Ship it"))
        repository.draftGate?.complete(Unit)
        assertTrue(model.state.value.loaded)
        assertEquals(WizardDraft(step = WizardStep.FirstGoal), model.state.value.draft)
        assertEquals(emptyList<WizardDraft>(), repository.saves, "an early edit must not save over the stored draft")
    }

    @Test
    fun `the welcome uses the profile's name`() {
        assertEquals("Alex", model().state.value.displayName)
        gateway.profile = AccountProfile("u1", "  ")
        assertNull(model().state.value.displayName)
    }

    @Test
    fun `with no profile nothing is drawn or sent`() {
        gateway.profile = null
        val model = model()
        model.next()
        assertFalse(model.state.value.loaded)
        assertEquals(emptyList<WizardDraft>(), repository.saves)
    }

    @Test
    fun `a continue meant for an earlier step is dropped`() {
        val model = model()
        model.next()
        model.onEvent(WizardEvent.Toggle(FocusArea.Work))
        model.onEvent(WizardEvent.Continue(WizardStep.Welcome))
        assertEquals(WizardStep.FocusAreas, model.state.value.step)
    }

    @Test
    fun `continue waits while the notification question is open`() {
        val model = model().atGoal()
        model.next()
        model.next()
        model.next()
        assertTrue(model.state.value.asking)
        assertFalse(model.state.value.canContinue)
        model.onEvent(WizardEvent.NotificationsAnswered)
        assertFalse(model.state.value.asking)
    }

    @Test
    fun `an answer that arrives before the draft is read still finishes`() {
        gateway.journal += "saved:u1"
        repository.drafts["u1"] = WizardDraft(step = WizardStep.Notifications, submitted = true)
        repository.draftGate = CompletableDeferred()
        val model = model()
        model.onEvent(WizardEvent.NotificationsAnswered)
        repository.draftGate?.complete(Unit)
        assertEquals(listOf("saved:u1", "done:u1"), gateway.journal)
        assertTrue(model.state.value.loaded)
    }

    private fun atHealth() {
        repository.drafts["u1"] = WizardDraft(step = WizardStep.Health, submitted = true)
        gateway.journal += "saved:u1"
        health.availability = HealthAvailability.Available
    }

    @Test
    fun `the health step asks once, keeps the answer for its account, and goes on`() {
        atHealth()
        val model = model()
        model.next()
        model.next()
        assertEquals(listOf<WizardEffect>(WizardEffect.AskHealth(setOf("steps", "sleep"))), effects)
        assertTrue(model.state.value.asking)
        assertEquals(WizardStep.Health, model.state.value.step)
        health.gate = CompletableDeferred()
        model.onEvent(WizardEvent.HealthAnswered)
        model.onEvent(WizardEvent.HealthAnswered)
        assertEquals(WizardStep.Health, model.state.value.step)
        health.gate?.complete(Unit)
        assertEquals(listOf("u1"), health.answered)
        assertEquals(WizardStep.Notifications, model.state.value.step)
        assertTrue(model.state.value.canContinue)
        assertEquals(WizardStep.Notifications, repository.drafts["u1"]?.step)
    }

    @Test
    fun `an answer that could not be kept does not stop the wizard`() {
        atHealth()
        health.answer = Outcome.Err(AppError.Storage)
        val model = model()
        model.next()
        model.onEvent(WizardEvent.HealthAnswered)
        assertEquals(WizardStep.Notifications, model.state.value.step)
    }

    @Test
    fun `without Health Connect the health step only leads on`() {
        HealthAvailability.entries.minus(HealthAvailability.Available).forEach {
            atHealth()
            health.availability = it
            val model = model()
            model.next()
            assertEquals(WizardStep.Notifications, model.state.value.step)
        }
        assertTrue(effects.isEmpty() && health.answered.isEmpty())
    }

    @Test
    fun `a health answer that arrives before the draft is read still counts, and finishes nothing`() {
        atHealth()
        repository.draftGate = CompletableDeferred()
        val model = model()
        model.onEvent(WizardEvent.HealthAnswered)
        repository.draftGate?.complete(Unit)
        assertEquals(listOf("u1"), health.answered)
        assertEquals(WizardStep.Notifications, model.state.value.step)
        assertFalse("done:u1" in gateway.journal)
    }

    @Test
    fun `areas keep the order they were picked in`() {
        val model = model()
        model.next()
        model.onEvent(WizardEvent.Toggle(FocusArea.Work))
        model.onEvent(WizardEvent.Toggle(FocusArea.Fitness))
        model.onEvent(WizardEvent.Toggle(FocusArea.Health))
        model.onEvent(WizardEvent.Toggle(FocusArea.Fitness))
        assertEquals(listOf(FocusArea.Work, FocusArea.Health), model.state.value.draft.focusAreas)
    }

    @Test
    fun `every change is saved`() {
        val model = model()
        model.next()
        model.onEvent(WizardEvent.Toggle(FocusArea.Personal))
        assertEquals(
            WizardDraft(step = WizardStep.FocusAreas, focusAreas = listOf(FocusArea.Personal)),
            repository.saves.last(),
        )
        assertEquals(2, repository.saves.size)
    }

    @Test
    fun `finishing happens once, from the last step only`() {
        val model = model()
        model.onEvent(WizardEvent.NotificationsAnswered)
        assertEquals(emptyList<String>(), gateway.journal)

        model.atGoal().next()
        model.next()
        model.next()
        model.next()
        assertEquals(listOf<WizardEffect>(WizardEffect.AskNotifications), effects, "a second tap does not ask again")
        model.onEvent(WizardEvent.NotificationsAnswered)
        model.onEvent(WizardEvent.NotificationsAnswered)
        assertEquals(listOf("saved:u1", "done:u1"), gateway.journal)
    }

    @Test
    fun `a finish the session dropped can be tried again`() {
        gateway.dropsDone = true
        val model = model().atGoal()
        model.next()
        model.next()
        model.next()
        model.onEvent(WizardEvent.NotificationsAnswered)
        assertFalse(model.state.value.working)
        assertTrue(model.state.value.canContinue)
    }

    @Test
    fun `edits while a save is writing land in order, the newest last`() {
        val io = StandardTestDispatcher(main.dispatcher.scheduler)
        val model = model(io)
        io.scheduler.runCurrent()
        repository.saveGate = CompletableDeferred()
        model.next()
        io.scheduler.runCurrent()
        model.onEvent(WizardEvent.Toggle(FocusArea.Work))
        model.onEvent(WizardEvent.Toggle(FocusArea.Learning))
        repository.saveGate?.complete(Unit)
        io.scheduler.runCurrent()
        assertEquals(
            WizardDraft(step = WizardStep.FocusAreas, focusAreas = listOf(FocusArea.Work, FocusArea.Learning)),
            repository.drafts["u1"],
        )
        assertEquals(2, repository.saves.size, "the edit in between was overtaken, never written after the last")
    }

    @Test
    fun `a submit with a save still writing ends with the submitted draft on disk`() {
        val io = StandardTestDispatcher(main.dispatcher.scheduler)
        val model = model(io)
        io.scheduler.runCurrent()
        model.atGoal()
        repository.saveGate = CompletableDeferred()
        io.scheduler.runCurrent()
        model.next()
        repository.saveGate?.complete(Unit)
        io.scheduler.runCurrent()
        assertEquals(WizardStep.Health, repository.drafts["u1"]?.step)
        assertEquals(true, repository.drafts["u1"]?.submitted)
    }
}
