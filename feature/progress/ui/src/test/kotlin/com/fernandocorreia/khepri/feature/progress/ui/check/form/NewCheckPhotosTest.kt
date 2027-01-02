package com.fernandocorreia.khepri.feature.progress.ui.check.form

import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.photo.CopySize
import com.fernandocorreia.khepri.feature.progress.domain.photo.FacePlace
import com.fernandocorreia.khepri.feature.progress.domain.photo.MaskedPhoto
import com.fernandocorreia.khepri.feature.progress.ui.check.FakeFrame
import com.fernandocorreia.khepri.feature.progress.ui.check.SentReading
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NewCheckPhotosTest : NewCheckModelTest() {
    @Test
    fun `a photo is chosen, replaced and removed, and its file goes with it`() {
        watch(model.state)
        choose(Pose.Front, "a")
        assertEquals(mapOf(Pose.Front to "file:///a"), addresses)
        assertTrue(state.can(Finish.WithEstimate))
        choose(Pose.Front, "b")
        assertEquals(setOf("file:///b"), pictures.here)
        send(NewCheckEvent.RemovePhoto(Pose.Front))
        assertEquals(Chosen(), state.chosen)
        assertEquals(emptyMap<Pose, MaskedFrame>(), state.masks)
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
        assertFalse(state.can(Finish.WithEstimate))
        slow.complete(Unit)
        settle()
        assertEquals(mapOf(Pose.Front to "file:///b"), addresses)
        assertTrue(state.can(Finish.WithEstimate))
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
    fun `the newest photo of each pose stands beside the new one, once the lock is open`() {
        watch(model.state)
        assertEquals(setOf(Pose.Front, Pose.Side, Pose.Back), state.last?.keys)
        assertEquals(emptyList<String>(), frames.asked)
        send(NewCheckEvent.Unlocked(done = true))
        assertEquals(setOf("front-2", "side-2", "back-1"), state.lastFrames.keys)
        assertEquals("Claude", state.reading?.provider)
    }

    @Test
    fun `a photo that is ready only after the numbers were saved is let go with the form`() {
        watch(model.state)
        typeTape()
        val slow = CompletableDeferred<Unit>()
        pictures.gates["late"] = slow
        choose(Pose.Front, "late")
        send(NewCheckEvent.Save(Finish.NumbersOnly))
        slow.complete(Unit)
        settle()
        close()
        settle()
        assertEquals(emptySet<String>(), pictures.here)
    }

    @Test
    fun `nothing of a photo shows until its face was looked for, and then just what is sent`() {
        val looking = CompletableDeferred<Unit>()
        faces.gates["file:///a"] = looking
        watch(model.state)
        choose(Pose.Back, "a")
        assertEquals(MaskedFrame(), state.masks[Pose.Back])
        assertFalse(state.can(Finish.WithPhotos))
        looking.complete(Unit)
        settle()
        assertEquals(FakeFrame(hidden("a", CopySize.Read)), state.masks[Pose.Back]?.image)
        assertEquals(true, state.masks[Pose.Back]?.place?.isFound)
        faces.faceless += "file:///b"
        choose(Pose.Back, "b")
        assertEquals(FacePlace(FakeFaces.GUESS, isFound = false), state.masks[Pose.Back]?.place)
    }

    @Test
    fun `a moved box is in the photo that is seen and in the one that is sent`() {
        watch(model.state)
        choose(Pose.Front, "a")
        send(NewCheckEvent.MoveBox(Pose.Front, 0.25, 0.125))
        val moved = MaskedPhoto(file("a"), FakeFaces.FACE.moved(0.25, 0.125))
        assertEquals(FakeFrame(FakeCopies.textOf(moved, CopySize.Read)), state.masks[Pose.Front]?.image)
        send(NewCheckEvent.Save(Finish.WithEstimate))
        val read = repository.sent.first() as SentReading
        assertEquals(mapOf(Pose.Front to FakeCopies.textOf(moved, CopySize.Read)), read.photos)
    }

    @Test
    fun `a face is left alone only when asked`() {
        watch(model.state)
        choose(Pose.Front, "a")
        send(NewCheckEvent.Choose(PhotoChoices(hideFace = false)))
        send(NewCheckEvent.Save(Finish.WithEstimate))
        val bare = FakeCopies.textOf(MaskedPhoto(file("a"), null), CopySize.Read)
        assertEquals(mapOf(Pose.Front to bare), (repository.sent.first() as SentReading).photos)
    }
}
