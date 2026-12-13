package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.coach.domain.model.ApprovalCall
import com.fernandocorreia.khepri.feature.coach.domain.model.PickedFile
import com.fernandocorreia.khepri.feature.coach.domain.model.Role
import com.fernandocorreia.khepri.feature.coach.domain.model.ToolApproval
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import com.fernandocorreia.khepri.feature.coach.domain.usecase.DecideApproval
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LoadConversation
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LookUpExercise
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ObserveThread
import com.fernandocorreia.khepri.feature.coach.domain.usecase.RateMessage
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ReadPickedFile
import com.fernandocorreia.khepri.feature.coach.domain.usecase.RefreshConversations
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ReplyToCoach
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ResumeReply
import com.fernandocorreia.khepri.feature.coach.domain.usecase.StartConversation
import com.fernandocorreia.khepri.feature.coach.domain.usecase.UploadAttachment
import com.fernandocorreia.khepri.feature.coach.ui.FakeCoachRepository
import com.fernandocorreia.khepri.feature.coach.ui.FakeExerciseCatalog
import com.fernandocorreia.khepri.feature.coach.ui.FakeGrace
import com.fernandocorreia.khepri.feature.coach.ui.FakePickedFiles
import com.fernandocorreia.khepri.feature.coach.ui.MovableClock
import com.fernandocorreia.khepri.feature.coach.ui.list.NewChats
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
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
    protected var collector: Job? = null
    protected lateinit var model: ThreadViewModel

    /** What the screen shows once queued work has run (time does not move). */
    protected val state
        get() = main.dispatcher.scheduler.runCurrent().let { model.state.value }

    protected val watching = CoroutineScope(SupervisorJob())

    @AfterEach fun stopWatching() = watching.cancel()

    /** Opens the thread as the screen does: by collecting its state. */
    protected fun open(repository: CoachRepository = coach, handle: SavedStateHandle = saved): ThreadViewModel {
        val writes = immediateAccountWrites()
        model =
            ThreadViewModel(
                "c1",
                ObserveThread(repository),
                LoadConversation(repository),
                ReplyToCoach(repository),
                ResumeReply(repository, bus),
                DecideApproval(repository, bus, writes),
                RateMessage(repository, writes),
                UploadAttachment(repository, picked, writes),
                ReadPickedFile(picked),
                LookUpExercise(catalog),
                NewChats(StartConversation(repository, writes), RefreshConversations(repository)),
                grace,
                clock,
                handle,
            )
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

    protected val pdf = PickedFile("content://picked/1", "dieta.pdf", "application/pdf", size = 4)
}
