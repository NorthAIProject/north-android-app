package com.fernandocorreia.khepri.feature.progress.ui.goals

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.feature.progress.domain.model.Goal
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalChange
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDraft
import com.fernandocorreia.khepri.feature.progress.domain.repository.GoalRepository
import com.fernandocorreia.khepri.feature.progress.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.progress.ui.goals.detail.previewGoal
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.extension.RegisterExtension

/** Milestones and the status change as on the server; everything sent is in [sent]. */
class FakeGoals : GoalRepository {
    var goals: List<Goal> = previewGoals
    var detail: GoalDetail = previewGoal
    /** Why a read fails, and why a write is refused. */
    var unread: AppError? = null
    var refusal: AppError? = null
    /** Holds each write before it is made, and a read once the server has answered it. */
    var gate: CompletableDeferred<Unit>? = null
    var readGate: CompletableDeferred<Unit>? = null
    val sent = mutableListOf<Any>()
    var reads = 0

    override suspend fun goals(): Outcome<List<Goal>> = read { goals }

    override suspend fun goal(id: String): Outcome<GoalDetail> = read { detail }

    private suspend fun <T> read(what: () -> T): Outcome<T> {
        reads++
        val answer = unread?.let { Outcome.Err(it) } ?: Outcome.Ok(what())
        readGate?.await()
        return answer
    }

    override suspend fun create(draft: GoalDraft) = write(draft)

    override suspend fun update(id: String, draft: GoalDraft) = write(id to draft)

    override suspend fun change(id: String, change: GoalChange) =
        write(change) {
            detail =
                when (change) {
                    is GoalChange.SetStatus -> detail.copy(goal = detail.goal.copy(status = change.status))
                    is GoalChange.MarkMilestone ->
                        detail.copy(
                            milestones =
                                detail.milestones.map { if (it.id == change.id) it.copy(done = change.done) else it }
                        )
                    is GoalChange.DeleteMilestone ->
                        detail.copy(milestones = detail.milestones.filterNot { it.id == change.id })
                    else -> detail
                }
        }

    override suspend fun delete(id: String) = write("delete $id") { unread = AppError.NotFound(null) }

    private suspend fun write(what: Any, make: () -> Unit = {}): Outcome<Unit> {
        sent += what
        gate?.await()
        refusal?.let {
            return Outcome.Err(it)
        }
        make()
        return Outcome.Ok(Unit)
    }
}

/** Plain tests on a hand-advanced Main. It is late in the evening in Lima, and already the next day in UTC. */
abstract class GoalModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    protected val clock: Clock = Clock.fixed(Instant.parse("2026-10-15T02:00:00Z"), ZoneId.of("America/Lima"))
    protected val offline = AppError.Network(interrupted = false)
    protected val refused = AppError.FieldValidation("That date has already passed.", emptyMap())
    protected val repository = FakeGoals()
    protected val navigator = FakeNavigator()
    protected val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())

    /** Reads [state] as a screen does, until the test ends. */
    protected fun watch(state: StateFlow<*>) {
        watching.launch(main.dispatcher) { state.collect {} }
        settle()
    }

    protected fun settle() = main.dispatcher.scheduler.runCurrent()

    @AfterEach fun stopWatching() = watching.cancel()
}
