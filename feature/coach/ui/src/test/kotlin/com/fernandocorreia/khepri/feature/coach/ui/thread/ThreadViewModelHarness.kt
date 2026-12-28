package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fernandocorreia.khepri.core.common.review.ReviewPrompter
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.FakeReviewStore
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.TestDispatcherProvider
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.coach.domain.model.ApprovalCall
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import com.fernandocorreia.khepri.feature.coach.domain.usecase.TakeCoachPhoto
import com.fernandocorreia.khepri.feature.coach.ui.FakeCaptures
import com.fernandocorreia.khepri.feature.coach.ui.FakeCoachRepository
import com.fernandocorreia.khepri.feature.coach.ui.FakeExerciseCatalog
import com.fernandocorreia.khepri.feature.coach.ui.FakeGrace
import com.fernandocorreia.khepri.feature.coach.ui.FakePickedFiles
import com.fernandocorreia.khepri.feature.coach.ui.MovableClock
import com.fernandocorreia.khepri.feature.coach.ui.conversationStores
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.extension.RegisterExtension

/** What the thread's tests share: a scripted coach, a hand-advanced Main, and the screen's way of opening. */
internal abstract class ThreadViewModelHarness {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    protected val clock = MovableClock(Instant.parse("2026-12-13T10:00:00Z"))
    protected val coach = FakeCoachRepository(clock)
    protected val bus = FakeDataChangeBus()
    protected val saved = SavedStateHandle()
    protected val grace = FakeGrace()
    protected val picked = FakePickedFiles()
    protected val catalog = FakeExerciseCatalog()
    protected val effects = mutableListOf<ThreadEffect>()
    protected val reviewed = FakeReviewStore()
    private val reviews = ReviewPrompter(reviewed, clock, CoroutineScope(Dispatchers.Unconfined))
    protected var collector: Job? = null
    protected lateinit var model: ThreadViewModel

    /** What the screen shows once queued work has run (time does not move). */
    protected val state
        get() = main.dispatcher.scheduler.runCurrent().let { model.state.value }

    protected val watching = CoroutineScope(SupervisorJob())

    /** The thread's back stack entry: clearing it is Back. */
    private val owner = ViewModelStore()

    /** Back, as the screen goes: it stops collecting and its entry is cleared. */
    protected fun leave() {
        model.onEvent(ThreadEvent.Background)
        collector?.cancel()
        owner.clear()
        settle()
    }

    /** The account's scope, which sign-out cancels: a thread's store works on a child of it. */
    protected val account = CoroutineScope(SupervisorJob())

    @AfterEach
    fun stopWatching() {
        watching.cancel()
        account.cancel()
    }

    /** Opens the thread as the screen does: by collecting its state. */
    protected fun open(repository: CoachRepository = coach, handle: SavedStateHandle = saved): ThreadViewModel {
        val writes = immediateAccountWrites()
        val stores = conversationStores(repository, clock, bus, writes, picked, catalog, grace, captures)
        val factory = viewModelFactory {
            initializer {
                ThreadViewModel(
                    "c1",
                    stores,
                    TakeCoachPhoto(captures),
                    handle,
                    reviews,
                    account,
                    TestDispatcherProvider(main.dispatcher),
                )
            }
        }
        model = ViewModelProvider.create(owner, factory)[ThreadViewModel::class]
        collector = watching.launch(main.dispatcher) { model.state.collect {} }
        watching.launch(main.dispatcher) { model.effects.collect { effects += it } }
        settle()
        return model
    }

    /** A coach whose thread fetches wait for [gate]. */
    protected fun slowCoach(gate: CompletableDeferred<Unit>) =
        object : CoachRepository by coach {
            override suspend fun conversation(id: String, before: String?) =
                gate.await().let { coach.conversation(id, before) }
        }

    protected val captures = FakeCaptures()

    /** Picks [file] as the document picker would. */
    protected fun attach(file: PickedFile) {
        picked.files[file.uri] = file
        model.onEvent(ThreadEvent.Attach(file.uri, photo = false))
    }

    protected fun settle() = main.dispatcher.scheduler.advanceUntilIdle()

    protected fun send(text: String) {
        model.onEvent(ThreadEvent.ComposerChanged(text))
        model.onEvent(ThreadEvent.Send)
        settle()
    }

    protected fun answers(
        vararg details: Outcome<com.fernandocorreia.khepri.feature.coach.domain.model.ConversationDetail>
    ) = coach.details.addAll(details)

    protected fun ok(vararg messages: com.fernandocorreia.khepri.feature.coach.domain.model.ChatMessage) =
        Outcome.Ok(coach.detail(*messages))

    protected val question = coach.message("u1", Role.User, "How do I do a push-up?")
    protected val cut = AppError.Network(interrupted = true)
    protected val planApproval = ToolApproval("m9", listOf(ApprovalCall("create_workout_plan", "Create a 4-day plan")))

    protected val plateApproval =
        ToolApproval("m7", listOf(ApprovalCall("log_meal_estimate", "Add Salmon bowl to today", previewMeal)))

    protected val pdf = PickedFile("content://picked/1", "dieta.pdf", "application/pdf", size = 4)
}
