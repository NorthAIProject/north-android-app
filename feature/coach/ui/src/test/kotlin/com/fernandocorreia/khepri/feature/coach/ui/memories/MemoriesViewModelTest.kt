package com.fernandocorreia.khepri.feature.coach.ui.memories

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryChange
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryDraft
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryUse
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ChangeMemory
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LoadMemories
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class MemoriesViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeMemoryRepository()
    private val watching = CoroutineScope(SupervisorJob())
    private val offline = AppError.Network(interrupted = false)
    private var pops = 0
    private val navigator =
        object : Navigator {
            override fun open(destination: AppDestination) = Unit

            override fun open(link: String) = false

            override fun push(route: Route) = Unit

            override fun pop() {
                pops++
            }

            override fun close(route: Route) = Unit

            override fun popToRoot() = Unit

            override fun select(tab: AppTab) = Unit
        }
    private var saved = SavedStateHandle()
    private lateinit var model: MemoriesViewModel

    @BeforeEach
    fun start() {
        model = build()
    }

    private fun build() =
        MemoriesViewModel(
                LoadMemories(repository),
                ChangeMemory(repository, immediateAccountWrites()),
                navigator,
                saved,
            )
            .also { model -> watching.launch(main.dispatcher) { model.state.collect {} } }

    @AfterEach fun stop() = watching.cancel()

    private val state
        get() = main.dispatcher.scheduler.advanceUntilIdle().let { model.state.value }

    private fun send(event: MemoriesEvent) {
        model.onEvent(event)
        main.dispatcher.scheduler.advanceUntilIdle()
    }

    private fun idle() = main.dispatcher.scheduler.advanceUntilIdle()

    private val list
        get() = (state.memories as Loadable.Content).value

    @Test
    fun `it loads live, and an empty screen that fails says so`() {
        assertEquals(sampleMemories(), list)
        repository.loadFailure = offline
        model = build()
        assertEquals(Loadable.Failed(offline), state.memories)
    }

    @Test
    fun `a failed refresh keeps the list and says why above it`() {
        state
        repository.loadFailure = offline
        send(MemoriesEvent.Refresh)
        assertEquals(sampleMemories(), list)
        assertEquals(offline, state.problem)
    }

    @Test
    fun `Keep and Discard settle a proposal, and the list reloads`() {
        state
        send(MemoriesEvent.Keep("p1"))
        assertEquals(listOf<MemoryChange>(MemoryChange.Keep("p1")), repository.changes)
        assertTrue(list.pending.isEmpty())
        assertEquals("p1", list.remembered.first().id)
    }

    @Test
    fun `a memory with a change on its way takes no second one`() {
        state
        repository.changeGate = CompletableDeferred()
        send(MemoriesEvent.Keep("p1"))
        assertEquals(setOf("p1"), state.busy)
        send(MemoriesEvent.Discard("p1"))
        repository.changeGate?.complete(Unit)
        assertEquals(1, repository.changes.size)
        assertEquals(emptySet<String>(), state.busy)
    }

    @Test
    fun `a use is set, and a failed one is said and keeps the list`() {
        state
        send(MemoriesEvent.Use("m2", MemoryUse.Always))
        assertEquals(MemoryUse.Always, list.remembered.first { it.id == "m2" }.use)
        repository.changeFailure = offline
        send(MemoriesEvent.Use("m2", MemoryUse.Never))
        assertEquals(offline, state.problem)
        assertEquals(MemoryUse.Always, list.remembered.first { it.id == "m2" }.use)
    }

    @Test
    fun `a memory changed elsewhere (404) just reloads, with nothing said`() {
        state
        val before = repository.loads
        repository.changeFailure = AppError.NotFound("gone")
        send(MemoriesEvent.Keep("p1"))
        assertNull(state.problem)
        assertTrue(repository.loads > before)
    }

    @Test
    fun `Forget hides it at once, Undo brings it back, and the server hears only of a forget left alone`() {
        state
        send(MemoriesEvent.Forget("m1"))
        assertFalse(state.remembered(list).any { it.id == "m1" })
        send(MemoriesEvent.UndoForget("m1"))
        assertTrue(state.remembered(list).any { it.id == "m1" })
        assertTrue(repository.changes.isEmpty())
        send(MemoriesEvent.Forget("m1"))
        send(MemoriesEvent.CommitForget("m1"))
        assertEquals(listOf<MemoryChange>(MemoryChange.Forget("m1")), repository.changes)
    }

    @Test
    fun `a second Forget settles the first`() {
        state
        send(MemoriesEvent.Forget("m1"))
        send(MemoriesEvent.Forget("m2"))
        assertEquals(listOf<MemoryChange>(MemoryChange.Forget("m1")), repository.changes)
        assertEquals("m2", state.undoable)
    }

    @Test
    fun `a forget the server refuses comes back, with the reason`() {
        state
        repository.changeFailure = offline
        send(MemoriesEvent.Forget("m1"))
        send(MemoriesEvent.CommitForget("m1"))
        assertTrue(state.remembered(list).any { it.id == "m1" })
        assertEquals(offline, state.problem)
    }

    @Test
    fun `Add opens an empty form filed under general, and a save closes it and shows the memory`() {
        state
        send(MemoriesEvent.Add)
        assertEquals(MemoryEditor(id = null, category = "general", content = ""), state.editor)
        assertFalse(state.editor?.canSave ?: true)
        send(MemoriesEvent.EditorChanged("injury", "Right shoulder clicks on overhead press"))
        send(MemoriesEvent.Save)
        assertEquals(
            listOf<MemoryChange>(MemoryChange.Add(MemoryDraft("injury", "Right shoulder clicks on overhead press"))),
            repository.changes,
        )
        assertNull(state.editor)
        assertEquals("new", list.remembered.first().id)
    }

    @Test
    fun `Edit fills the form, and a refused save stays open with the reason`() {
        state
        send(MemoriesEvent.Edit(list.remembered.first()))
        assertEquals("m1", state.editor?.id)
        val refused = AppError.FieldValidation("Request body failed validation", mapOf("content" to "Make it specific"))
        repository.changeFailure = refused
        send(MemoriesEvent.EditorChanged("injury", "Knee"))
        send(MemoriesEvent.Save)
        assertEquals(MemoryEditor("m1", "injury", "Knee", error = refused), state.editor)
    }

    @Test
    fun `the form survives the process, a save in flight does not`() {
        state
        send(MemoriesEvent.Add)
        send(MemoriesEvent.EditorChanged("habit", "Walks the dog every evening"))
        repository.changeGate = CompletableDeferred()
        send(MemoriesEvent.Save)
        model = build()
        assertEquals(MemoryEditor(null, "habit", "Walks the dog every evening"), state.editor)
    }

    @Test
    fun `a memory's own category is offered even when the server no longer lists it`() {
        repository.list = sampleMemories().copy(categories = listOf("general"))
        model = build()
        assertEquals(listOf("general", "legacy"), state.categories("legacy"))
        assertEquals(listOf("general"), state.categories("general"))
    }

    @Test
    fun `a failed change is said until a load goes through, and is not reloaded away`() {
        state
        repository.changeFailure = offline
        val before = repository.loads
        send(MemoriesEvent.Use("m2", MemoryUse.Never))
        assertEquals(offline, state.problem)
        assertEquals(before, repository.loads)
        repository.changeFailure = null
        send(MemoriesEvent.Refresh)
        assertNull(state.problem)
    }

    @Test
    fun `a save that lands after its form was closed leaves the next form alone`() {
        state
        send(MemoriesEvent.Add)
        send(MemoriesEvent.EditorChanged("habit", "Walks the dog every evening"))
        repository.changeGate = CompletableDeferred()
        send(MemoriesEvent.Save)
        send(MemoriesEvent.CloseEditor)
        send(MemoriesEvent.Add)
        send(MemoriesEvent.EditorChanged("injury", "Right shoulder clicks"))
        repository.changeFailure = offline
        repository.changeGate?.complete(Unit)
        idle()
        assertEquals(MemoryEditor(null, "injury", "Right shoulder clicks"), state.editor)
        assertEquals(offline, state.problem)
    }

    @Test
    fun `Back leaves the section`() {
        send(MemoriesEvent.Back)
        assertEquals(1, pops)
    }
}
