package com.fernandocorreia.khepri.feature.training.ui.exercise

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.training.ui.FakeExerciseCatalog
import com.fernandocorreia.khepri.feature.training.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.training.ui.pushUp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class ExerciseViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val catalog = FakeExerciseCatalog()
    private val navigator = FakeNavigator()
    private val watching = CoroutineScope(SupervisorJob())
    private val recent = mutableListOf<String>()
    private val model by lazy {
        ExerciseViewModel(Sheet.Exercise("push-up"), catalog, navigator) { slug, name -> recent += "$slug $name" }
    }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun watch() {
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
    }

    private fun send(event: ExerciseEvent) {
        model.onEvent(event)
        settle()
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `the exercise opens playing, and a tap stops and starts it`() {
        watch()
        assertEquals(ExerciseUiState(Loadable.Content(pushUp), playing = true), model.state.value)
        send(ExerciseEvent.TogglePlaying)
        assertFalse(model.state.value.playing)
        send(ExerciseEvent.TogglePlaying)
        assertEquals(ExerciseUiState(Loadable.Content(pushUp), playing = true), model.state.value)
    }

    @Test
    fun `one that did not load says so and is asked for again`() {
        val offline = AppError.Network(interrupted = false)
        catalog.answer = Outcome.Err(offline)
        watch()
        assertEquals(Loadable.Failed(offline), model.state.value.exercise)
        assertEquals(emptyList<String>(), recent)
        catalog.answer = Outcome.Ok(pushUp)
        send(ExerciseEvent.Reload)
        assertEquals(Loadable.Content(pushUp), model.state.value.exercise)
        send(ExerciseEvent.Reload)
        assertEquals(listOf("push-up", "push-up"), catalog.asked)
        assertEquals(listOf("push-up ${pushUp.name}"), recent)
    }

    @Test
    fun `Done closes the sheet it is on`() {
        send(ExerciseEvent.Done)
        assertEquals(listOf(Sheet.Exercise("push-up")), navigator.closed)
    }
}
