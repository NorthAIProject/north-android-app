package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CheckPhotoFiles
import com.fernandocorreia.khepri.feature.progress.domain.usecase.EstimateFromPhotos
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadPhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SaveProgressCheck
import com.fernandocorreia.khepri.feature.progress.ui.check.CheckModelTest
import com.fernandocorreia.khepri.feature.progress.ui.check.FakeFrame
import com.fernandocorreia.khepri.feature.progress.ui.check.noGrace
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NewCheckViewModelTest : CheckModelTest() {
    private val pictures = FakeFormFiles()
    private val captures = FakeCaptures()
    private val files = CheckPhotoFiles(pictures, captures, CoroutineScope(Dispatchers.Unconfined))
    private val saved = SavedStateHandle()
    private var opened: NewCheckViewModel? = null

    /** Made in the test, once its Main is there. */
    private val model
        get() = opened ?: open()

    private val state
        get() = model.state.value

    /** The form as the process that has [saved] opens it: at first, and again after Android ended the last one. */
    private fun open(): NewCheckViewModel =
        NewCheckViewModel(
                NewCheckActions(
                    LoadProgressChecks(repository),
                    LoadPhotoReader(repository),
                    EstimateFromPhotos(repository, noGrace),
                    SaveProgressCheck(repository, bus, writes, noGrace, files),
                    files,
                ),
                frames,
                navigator,
                clock,
                saved,
            )
            .also { opened = it }

    private fun reopen() {
        open()
        watch(model.state)
    }

    private fun send(vararg events: NewCheckEvent) {
        events.forEach { model.onEvent(it) }
        settle()
    }

    private fun choose(pose: Pose, uri: String) = send(NewCheckEvent.PickPhoto(pose), NewCheckEvent.PhotoPicked(uri))

    private fun effect() = runBlocking { model.effects.first() }

    private val addresses
        get() = state.chosen.files.mapValues { it.value.uri }

    @Test
    fun `the newest photo of each pose stands beside the new one`() {
        watch(model.state)
        assertEquals(setOf(Pose.Front, Pose.Side, Pose.Back), state.last?.keys)
        assertEquals(setOf("front-2", "side-2", "back-1"), state.lastFrames.keys)
        assertEquals("Claude", state.reader?.provider)
    }

    @Test
    fun `without the checks or anyone to read photos, numbers can still be saved`() {
        repository.unread = offline
        repository.reader = Outcome.Err(offline)
        watch(model.state)
        assertNull(state.last)
        assertFalse(state.save.canSave)
        send(NewCheckEvent.Type(Measure.Waist, "84,5"))
        assertTrue(state.save.canSave)
        send(NewCheckEvent.Type(Measure.Hips, "9o"))
        assertFalse(state.save.canSave)
        send(NewCheckEvent.Type(Measure.Hips, ""), NewCheckEvent.Save)
        val typed = mapOf(Measure.Waist to "84,5", Measure.Hips to "")
        assertEquals(listOf<Any?>(CheckDraft(typed = typed) to emptyMap<Any, Any>()), repository.sent)
        assertEquals(listOf(Sheet.NewProgressCheck), navigator.closed)
        assertEquals(listOf(DataScope.Profile), bus.emitted)
    }

    @Test
    fun `a photo is chosen, replaced and removed, and its file goes with it`() {
        watch(model.state)
        choose(Pose.Front, "a")
        assertEquals(mapOf(Pose.Front to "file:///a"), addresses)
        assertEquals(FakeFrame("file:///a"), state.chosen.frames[Pose.Front])
        assertTrue(state.save.canSave)
        choose(Pose.Front, "b")
        assertEquals(setOf("file:///b"), pictures.here)
        send(NewCheckEvent.RemovePhoto(Pose.Front))
        assertEquals(Chosen(), state.chosen)
        assertEquals(emptySet<String>(), pictures.here)
    }

    @Test
    fun `a photo that cannot be read says so, and leaves the one there was`() {
        pictures.unreadable += "bad"
        watch(model.state)
        choose(Pose.Side, "a")
        choose(Pose.Side, "bad")
        assertEquals(mapOf(Pose.Side to "file:///a"), addresses)
        assertEquals(mapOf(Pose.Side to PhotoProblem.Unreadable), state.chosen.problems)
        choose(Pose.Side, "b")
        assertEquals(emptyMap<Pose, PhotoProblem>(), state.chosen.problems)
    }

    @Test
    fun `the camera writes where it was told, and its own file goes once it was read`() {
        watch(model.state)
        send(NewCheckEvent.TakePhoto(Pose.Back))
        assertEquals(NewCheckEffect.OpenCamera("capture-1"), effect())
        send(NewCheckEvent.CameraClosed(taken = true))
        assertEquals(mapOf(Pose.Back to "file:///capture-1"), addresses)
        assertEquals(emptySet<String>(), captures.here)
        send(NewCheckEvent.TakePhoto(Pose.Front))
        send(NewCheckEvent.CameraClosed(taken = false))
        assertEquals(setOf(Pose.Back), addresses.keys)
        assertEquals(emptySet<String>(), captures.here)
        send(NewCheckEvent.TakePhoto(Pose.Front))
        send(NewCheckEvent.CameraMissing)
        assertEquals(mapOf(Pose.Front to PhotoProblem.NoCamera), state.chosen.problems)
        captures.isFull = true
        send(NewCheckEvent.TakePhoto(Pose.Side))
        assertEquals(PhotoProblem.Unreadable, state.chosen.problems[Pose.Side])
    }

    @Test
    fun `a photo taken while Android ended the app is there, with all that was put in before`() {
        watch(model.state)
        choose(Pose.Front, "a")
        send(
            NewCheckEvent.Type(Measure.Weight, "81,"),
            NewCheckEvent.Date(LocalDate.of(2026, 11, 1)),
            NewCheckEvent.TakePhoto(Pose.Side),
        )
        reopen()
        send(NewCheckEvent.CameraClosed(taken = true))
        assertEquals(mapOf(Pose.Front to "file:///a", Pose.Side to "file:///capture-1"), addresses)
        assertEquals("81,", state.draft.typed[Measure.Weight])
        assertEquals(LocalDate.of(2026, 11, 1), state.date)
    }

    @Test
    fun `a photo retaken while Android ended the app is the new one`() {
        watch(model.state)
        choose(Pose.Front, "a")
        send(NewCheckEvent.TakePhoto(Pose.Front))
        open()
        // The answer comes before the photo kept from before is read.
        model.onEvent(NewCheckEvent.CameraClosed(taken = true))
        watch(model.state)
        assertEquals(mapOf(Pose.Front to "file:///capture-1"), addresses)
        assertEquals(setOf("file:///capture-1"), pictures.here)
    }

    @Test
    fun `a form closed while a photo is made ready leaves no file, the camera's included`() {
        watch(model.state)
        choose(Pose.Front, "a")
        val slow = CompletableDeferred<Unit>()
        pictures.gates["capture-1"] = slow
        send(NewCheckEvent.TakePhoto(Pose.Side))
        send(NewCheckEvent.CameraClosed(taken = true))
        choose(Pose.Back, "waiting")
        assertTrue(state.isHeld)
        close()
        settle()
        slow.complete(Unit)
        settle()
        assertEquals(emptySet<String>(), pictures.here)
        assertEquals(emptySet<String>(), captures.here)
    }

    @Test
    fun `a form closed before its photo from before was read lets it go`() {
        watch(model.state)
        choose(Pose.Front, "a")
        open()
        close()
        settle()
        assertEquals(emptySet<String>(), pictures.here)
    }

    @Test
    fun `nothing is sent until every photo of a pose is ready`() {
        watch(model.state)
        val slow = CompletableDeferred<Unit>()
        pictures.gates["b"] = slow
        send(NewCheckEvent.PickPhoto(Pose.Front), NewCheckEvent.PhotoPicked("a"), NewCheckEvent.PickPhoto(Pose.Front))
        // Both before either is read.
        model.onEvent(NewCheckEvent.PhotoPicked("a2"))
        model.onEvent(NewCheckEvent.PickPhoto(Pose.Front))
        model.onEvent(NewCheckEvent.PhotoPicked("b"))
        settle()
        assertEquals(mapOf(Pose.Front to "file:///a2"), addresses)
        assertEquals(setOf(Pose.Front), state.chosen.preparing)
        assertFalse(state.save.canSave)
        slow.complete(Unit)
        settle()
        assertEquals(mapOf(Pose.Front to "file:///b"), addresses)
        assertTrue(state.save.canSave)
    }

    @Test
    fun `a chosen photo whose file is gone is asked for again`() {
        watch(model.state)
        choose(Pose.Front, "a")
        frames.broken += "file:///a"
        reopen()
        assertEquals(emptyMap<Pose, String>(), addresses)
        assertEquals(mapOf(Pose.Front to PhotoProblem.Unreadable), state.chosen.problems)
        reopen()
        assertEquals(Chosen(), state.chosen)
    }

    @Test
    fun `today is the account's, left for the server to say until a day is picked`() {
        watch(model.state)
        assertEquals(LocalDate.of(2026, 11, 19), state.date)
        assertNull(state.draft.measuredOn)
        send(NewCheckEvent.Show(FormOverlay.Calendar), NewCheckEvent.Date(LocalDate.of(2026, 11, 2)))
        assertEquals(LocalDate.of(2026, 11, 2), state.draft.measuredOn)
        assertNull(state.overlay)
        // Saved past midnight, it is still the day that was picked.
        send(NewCheckEvent.Date(LocalDate.of(2026, 11, 19)))
        assertEquals(LocalDate.of(2026, 11, 19), state.draft.measuredOn)
    }

    @Test
    fun `an estimate fills what is empty, and nothing is saved meanwhile`() {
        watch(model.state)
        send(NewCheckEvent.Estimate(','))
        choose(Pose.Back, "back")
        assertFalse(state.canEstimate)
        choose(Pose.Front, "front")
        repository.gate = CompletableDeferred()
        send(NewCheckEvent.Estimate(','), NewCheckEvent.Estimate(','), NewCheckEvent.Save)
        assertEquals(1, repository.sent.size)
        assertFalse(state.save.canSave)
        // A number typed while the photos are read is kept.
        send(NewCheckEvent.Type(Measure.Hips, "97"))
        // The photo being read stays until it was.
        send(NewCheckEvent.RemovePhoto(Pose.Front))
        assertEquals(setOf("file:///back", "file:///front"), pictures.here)
        send(NewCheckEvent.Show(FormOverlay.Calendar))
        repository.gate?.complete(Unit)
        settle()
        assertEquals(FormOverlay.Calendar, state.overlay)
        assertEquals("84", state.draft.typed[Measure.Waist])
        assertEquals("97", state.draft.typed[Measure.Hips])
        assertEquals(1 to 1, state.estimate?.let { it.filled to it.kept })
        assertEquals(CheckDraft.Assist(Clarity.Medium, "Loose shirt."), state.draft.assist)
        reopen()
        assertEquals(CheckDraft.Assist(Clarity.Medium, "Loose shirt."), state.draft.assist)
    }

    @Test
    fun `an estimate refused says why and leaves the numbers`() {
        watch(model.state)
        choose(Pose.Front, "front")
        repository.refusal = busy
        send(NewCheckEvent.Estimate('.'))
        assertEquals(busy, state.estimateError)
        assertTrue(state.save.canSave)
        repository.refusal = AppError.SignedOut
        send(NewCheckEvent.Estimate('.'))
        assertNull(state.estimateError)
    }

    @Test
    fun `a refused save keeps the form and its photos, and closing lets them go`() {
        watch(model.state)
        choose(Pose.Front, "a")
        repository.refusal = offline
        send(NewCheckEvent.Save)
        assertEquals(offline, state.save.error)
        assertEquals(setOf("file:///a"), pictures.here)
        assertEquals(emptyList<Any>(), navigator.closed)
        send(NewCheckEvent.Cancel)
        close()
        assertEquals(emptySet<String>(), pictures.here)
    }

    @Test
    fun `a save goes on with its photos when the form goes, and lets them go after`() {
        watch(model.state)
        choose(Pose.Front, "a")
        repository.gate = CompletableDeferred()
        send(NewCheckEvent.Save, NewCheckEvent.Cancel)
        assertEquals(emptyList<Any>(), navigator.closed)
        close()
        assertEquals(setOf("file:///a"), pictures.here)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(emptySet<String>(), pictures.here)
        assertEquals(listOf(DataScope.Profile), bus.emitted)
    }

    /** As navigation does when the sheet leaves the stack. */
    private fun close() = ViewModelStore().apply { put("form", model) }.clear()
}
