package com.fernandocorreia.khepri.feature.training.ui.library

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.feature.training.domain.usecase.ObserveLibrary
import com.fernandocorreia.khepri.feature.training.domain.usecase.RefreshLibrary
import com.fernandocorreia.khepri.feature.training.domain.usecase.SearchExercises
import com.fernandocorreia.khepri.feature.training.ui.FakeExerciseCatalog
import com.fernandocorreia.khepri.feature.training.ui.FakeExerciseFinder
import com.fernandocorreia.khepri.feature.training.ui.FakeLibraryRepository
import com.fernandocorreia.khepri.feature.training.ui.FakeNavigator
import com.fernandocorreia.khepri.feature.training.ui.listing
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class LibraryViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val finder = FakeExerciseFinder()
    private val library = FakeLibraryRepository()
    private val navigator = FakeNavigator()
    private val saved = SavedStateHandle()
    private val watching = CoroutineScope(SupervisorJob())
    private val offline = AppError.Network(interrupted = false)
    private val whole = listOf(listing("push-up", "Push-Up"), listing("squat", "Squat"))
    private lateinit var model: LibraryViewModel

    private val state
        get() = model.state.value

    private fun advance(ms: Long) {
        main.dispatcher.scheduler.advanceTimeBy(ms)
        main.dispatcher.scheduler.runCurrent()
    }

    private fun open(target: LibraryTarget = LibraryTarget(Route.ExerciseLibrary())) {
        model =
            LibraryViewModel(
                target,
                ObserveLibrary(library),
                RefreshLibrary(library),
                SearchExercises(finder),
                navigator,
                Clock.fixed(Instant.EPOCH, ZoneOffset.UTC),
                saved,
                FakeExerciseCatalog(),
            )
        watching.launch(main.dispatcher) { model.state.collect {} }
        advance(1)
    }

    @AfterEach fun stopWatching() = watching.cancel()

    @Test
    fun `it opens on the page kept from last time, and says when that is old`() {
        library.page.held.value = Cached(whole, Instant.EPOCH)
        library.page.gate = CompletableDeferred()
        open()
        assertEquals(whole, state.listed)
        assertNull(state.stale)
        library.page.gate?.complete(Unit)
        advance(1)
        assertEquals(whole, state.listed)
        assertNotNull(state.stale)
        assertNull(state.error)
        assertEquals(emptyList<String>(), finder.asked)
    }

    @Test
    fun `with nothing kept a failure is the page, and trying again loads it`() {
        open()
        assertNull(state.listed)
        assertEquals(offline, state.error)
        library.page.answer = Outcome.Ok(whole)
        model.onEvent(LibraryEvent.Retry)
        advance(1)
        assertEquals(whole, state.listed)
        assertNull(state.error)
    }

    @Test
    fun `typing asks once it stops, and the list stays until the answer`() {
        library.page.answer = Outcome.Ok(whole)
        open()
        model.onEvent(LibraryEvent.Search("r"))
        advance(100)
        model.onEvent(LibraryEvent.Search("ro"))
        advance(249)
        assertEquals(emptyList<String>(), finder.asked)
        assertEquals(whole, state.listed)
        advance(2)
        assertEquals(listOf("search ro"), finder.asked)
        assertEquals(listOf("row"), state.listed?.map { it.slug })
        model.onEvent(LibraryEvent.Search(""))
        advance(1)
        assertEquals(whole, state.listed)
    }

    @Test
    fun `a muscle opens it filtered, and all of them is a choice that is kept`() {
        library.page.answer = Outcome.Ok(whole)
        val route = Sheet.Muscle("quads")
        open(LibraryTarget(route))
        assertEquals(listOf("search  quads"), finder.asked)
        assertEquals("quads", state.muscle)
        model.onEvent(LibraryEvent.Filter(null))
        advance(1)
        assertEquals(whole, state.listed)
        open(LibraryTarget(route))
        assertNull(state.muscle)
        model.onEvent(LibraryEvent.Open("squat"))
        model.onEvent(LibraryEvent.Close)
        assertEquals(listOf<Route>(Sheet.Exercise("squat")), navigator.pushed)
        assertEquals(listOf<Route>(route), navigator.closed)
    }

    @Test
    fun `a search that fails keeps what was listed and says why`() {
        library.page.answer = Outcome.Ok(whole)
        open()
        finder.found = Outcome.Err(offline)
        model.onEvent(LibraryEvent.Filter("chest"))
        advance(1)
        assertEquals(whole, state.listed)
        assertEquals(offline, state.error)
    }
}
