package com.fernandocorreia.khepri.feature.coach.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryChange
import com.fernandocorreia.khepri.feature.coach.domain.usecase.ChangeMemory
import com.fernandocorreia.khepri.feature.coach.domain.usecase.DeleteDecision
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LoadDecisions
import com.fernandocorreia.khepri.feature.coach.domain.usecase.LoadMemories
import com.fernandocorreia.khepri.feature.coach.domain.usecase.SaveDecision
import com.fernandocorreia.khepri.feature.coach.ui.decisions.DecisionsEvent
import com.fernandocorreia.khepri.feature.coach.ui.decisions.DecisionsScreen
import com.fernandocorreia.khepri.feature.coach.ui.decisions.DecisionsViewModel
import com.fernandocorreia.khepri.feature.coach.ui.decisions.FakeDecisionRepository
import com.fernandocorreia.khepri.feature.coach.ui.memories.FakeMemoryRepository
import com.fernandocorreia.khepri.feature.coach.ui.memories.MemoriesEvent
import com.fernandocorreia.khepri.feature.coach.ui.memories.MemoriesScreen
import com.fernandocorreia.khepri.feature.coach.ui.memories.MemoriesViewModel
import java.time.Clock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A forget or delete hidden behind Undo, as the screens wire it: Undo keeps it, the snackbar going by itself sends it,
 * and so does leaving the screen.
 */
@RunWith(AndroidJUnit4::class)
class UndoCommitTest {
    @get:Rule val compose = createComposeRule()

    private val memories = FakeMemoryRepository()
    private val decisions = FakeDecisionRepository()
    private val owner =
        object : LifecycleOwner {
            val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
            override val lifecycle: Lifecycle = registry
        }
    private val navigator =
        object : Navigator {
            override fun open(destination: AppDestination) = Unit

            override fun open(link: String) = false

            override fun push(route: Route) = Unit

            override fun pop() = Unit

            override fun close(route: Route) = Unit

            override fun popToRoot() = Unit

            override fun select(tab: AppTab) = Unit
        }

    private fun memoriesModel() =
        MemoriesViewModel(
            LoadMemories(memories),
            ChangeMemory(memories, immediateAccountWrites()),
            navigator,
            SavedStateHandle(),
        )

    private fun decisionsModel(): DecisionsViewModel {
        val bus = FakeDataChangeBus()
        return DecisionsViewModel(
            LoadDecisions(decisions),
            SaveDecision(decisions, immediateAccountWrites(), bus),
            DeleteDecision(decisions, immediateAccountWrites(), bus),
            navigator,
            bus,
            Clock.systemUTC(),
            SavedStateHandle(),
        )
    }

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner, content = content) }
        compose.waitForIdle()
    }

    @Test
    fun `Undo keeps a memory, and a snackbar left to go by itself forgets it`() {
        val model = memoriesModel()
        show { MemoriesScreen(model) }
        compose.runOnIdle { model.onEvent(MemoriesEvent.Forget("m2")) }
        compose.onNodeWithText("Undo").performClick()
        compose.waitForIdle()
        assertTrue(model.state.value.forgotten.isEmpty())
        assertTrue(memories.changes.isEmpty())
        compose.runOnIdle { model.onEvent(MemoriesEvent.Forget("m2")) }
        compose.mainClock.advanceTimeBy(SNACKBAR_GONE_MS)
        compose.waitForIdle()
        assertEquals(listOf<MemoryChange>(MemoryChange.Forget("m2")), memories.changes)
    }

    @Test
    fun `leaving Memories forgets one still waiting on Undo`() {
        val model = memoriesModel()
        show { MemoriesScreen(model) }
        compose.runOnIdle { model.onEvent(MemoriesEvent.Forget("m2")) }
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.CREATED }
        compose.waitForIdle()
        assertEquals(listOf<MemoryChange>(MemoryChange.Forget("m2")), memories.changes)
    }

    @Test
    fun `leaving Decisions deletes one still waiting on Undo`() {
        val model = decisionsModel()
        show { DecisionsScreen(model) }
        compose.runOnIdle { model.onEvent(DecisionsEvent.Delete("d1")) }
        compose.onNodeWithText("Undo").assertExists()
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.CREATED }
        compose.waitForIdle()
        assertEquals(listOf("d1"), decisions.deletes)
    }

    private companion object {
        /** Past `SnackbarDuration.Long` (10 s). */
        const val SNACKBAR_GONE_MS = 11_000L
    }
}
