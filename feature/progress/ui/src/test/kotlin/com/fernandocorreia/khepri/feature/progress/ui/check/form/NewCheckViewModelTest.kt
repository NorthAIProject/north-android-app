package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.fernandocorreia.khepri.core.common.AiSharing
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.progress.domain.model.AgeGate
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.NewCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.NumberProblem
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoRefusal
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingAnswer
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingSetup
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.photo.CopySize
import com.fernandocorreia.khepri.feature.progress.domain.photo.FacePlace
import com.fernandocorreia.khepri.feature.progress.domain.photo.MaskedPhoto
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CheckPhotoFiles
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadCheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadPhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.ReadBodyFat
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SaveProgressCheck
import com.fernandocorreia.khepri.feature.progress.ui.check.CheckModelTest
import com.fernandocorreia.khepri.feature.progress.ui.check.FakeFrame
import com.fernandocorreia.khepri.feature.progress.ui.check.SentCheck
import com.fernandocorreia.khepri.feature.progress.ui.check.SentReading
import com.fernandocorreia.khepri.feature.progress.ui.check.noGrace
import com.fernandocorreia.khepri.feature.progress.ui.check.previewChecks
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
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
    private val copies = FakeCopies()
    private val faces = FakeFaces()
    private val files = CheckPhotoFiles(pictures, captures, CoroutineScope(Dispatchers.Unconfined))
    private val declined = MutableStateFlow(false)
    private var person: Outcome<CheckPerson> = Outcome.Ok(CheckPerson(80.0, 180.0, EquationProfile.Male))
    private val saved = SavedStateHandle()
    private var opened: NewCheckViewModel? = null

    /** Made in the test, once its Main is there. */
    private val model
        get() = opened ?: open()

    private val state
        get() = model.state.value

    /** The form as the process that has [saved] opens it: at first, and again after Android ended the last one. */
    private fun open(): NewCheckViewModel {
        val sharing =
            object : AiSharing {
                override val declined = this@NewCheckViewModelTest.declined
            }
        val sources =
            NewCheckSources(
                LoadProgressChecks(repository),
                LoadCheckPerson { person },
                LoadPhotoReader(repository),
                units,
                sharing,
            )
        val send =
            SendCheck(
                ReadBodyFat(repository, copies, noGrace),
                SaveProgressCheck(repository, copies, bus, writes, noGrace, files),
            )
        val photos = NewCheckPhotos(files, FaceHiding(faces, copies, frames), kept)
        return NewCheckViewModel(sources, photos, send, navigator, clock, saved).also { opened = it }
    }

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
    fun `today is the account's, left for the server to say until a day is picked`() {
        watch(model.state)
        assertEquals(LocalDate.of(2026, 11, 19), state.date)
        assertNull(state.draft.measuredOn)
        send(NewCheckEvent.Show(FormOverlay.Calendar), NewCheckEvent.Date(LocalDate.of(2026, 11, 2)))
        assertEquals(LocalDate.of(2026, 11, 2), state.draft.measuredOn)
        assertNull(state.overlay)
        send(NewCheckEvent.Date(LocalDate.of(2026, 11, 19)))
        assertNull(state.draft.measuredOn)
    }

    @Test
    fun `the equation is the one of the last check, then the one on file, and never over a choice`() {
        repository.checks = previewChecks.copy(checks = previewChecks.checks.map { it.copy(profile = null) })
        watch(model.state)
        assertEquals(EquationProfile.Male, state.draft.profile)
        send(NewCheckEvent.Equation(EquationProfile.Female))
        reopen()
        assertEquals(EquationProfile.Female, state.draft.profile)
    }

    @Test
    fun `numbers are checked on the way to the photos, and each says what is wrong until it is typed again`() {
        watch(model.state)
        send(NewCheckEvent.Type(Measure.Waist, "8o"), NewCheckEvent.Type(Measure.Arm, "900"))
        assertEquals(emptyMap<Measure, FieldProblem>(), state.fields)
        send(NewCheckEvent.Go(FormStep.Photos))
        assertEquals(FormStep.Numbers, state.step)
        val wrong =
            mapOf(
                Measure.Waist to FieldProblem.Typed(NumberProblem.NotANumber),
                Measure.Arm to FieldProblem.Typed(NumberProblem.OutOfBounds),
            )
        assertEquals(wrong, state.fields)
        // The arm is among the ones folded away.
        assertTrue(state.isMoreOpen)
        send(NewCheckEvent.Type(Measure.Waist, "84"))
        assertEquals(setOf(Measure.Arm), state.fields.keys)
        send(NewCheckEvent.Type(Measure.Arm, ""), NewCheckEvent.Go(FormStep.Photos))
        assertEquals(FormStep.Photos, state.step)
        send(NewCheckEvent.Back)
        assertEquals(FormStep.Numbers, state.step)
        // Leaving would lose the waist, so it is asked first.
        send(NewCheckEvent.Back)
        assertEquals(FormOverlay.Discard, state.overlay)
        assertEquals(emptyList<Route>(), navigator.closed)
        send(NewCheckEvent.Show(null))
        assertEquals("84", state.draft.typed[Measure.Waist])
        send(NewCheckEvent.Cancel, NewCheckEvent.Discard)
        assertEquals(listOf<Route>(Sheet.NewProgressCheck), navigator.closed)
    }

    @Test
    fun `a form with nothing in it closes without a question`() {
        watch(model.state)
        send(NewCheckEvent.Back)
        assertEquals(listOf<Route>(Sheet.NewProgressCheck), navigator.closed)
    }

    @Test
    fun `no number is asked for or sent before the account's units are known`() {
        units.imperial.value = null
        units.next = null
        watch(model.state)
        assertNull(state.units)
        assertTrue(state.hasNoUnits)
        units.next = true
        send(NewCheckEvent.AskUnits)
        assertEquals(StatsUnits.Imperial, state.units)
        assertFalse(state.hasNoUnits)
        send(NewCheckEvent.Type(Measure.Weight, "180"))
        // Restored, the units are there before anything is asked: pounds are never saved as kilograms.
        open()
        assertEquals(StatsUnits.Imperial, state.units)
        send(NewCheckEvent.Save(Finish.NumbersOnly))
        assertEquals(mapOf(Measure.Weight to 81.6), (repository.sent.single() as SentCheck).check.values)
    }

    @Test
    fun `a check is saved once, however often it is tapped while the form closes`() {
        watch(model.state)
        typeTape()
        send(NewCheckEvent.Save(Finish.NumbersOnly), NewCheckEvent.Save(Finish.NumbersOnly))
        send(NewCheckEvent.Save(Finish.NumbersOnly), NewCheckEvent.Back, NewCheckEvent.Cancel)
        assertEquals(1, repository.sent.size)
        assertEquals(1, navigator.closed.size)
        assertEquals(1, navigator.pushed.size)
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
    fun `a height on file counts in the line under the form, and is not sent as typed`() {
        watch(model.state)
        send(NewCheckEvent.Type(Measure.Weight, "81"))
        assertEquals(25.0, state.live.bmi ?: 0.0, 0.01)
        send(NewCheckEvent.Save(Finish.NumbersOnly))
        val check = NewCheck(null, mapOf(Measure.Weight to 81.0), EquationProfile.Male)
        assertEquals(listOf<Any?>(SentCheck(check)), repository.sent)
        assertEquals(listOf<Route>(Sheet.NewProgressCheck), navigator.closed)
        assertEquals(listOf<Route>(Route.ProgressCheckResult("new")), navigator.pushed)
        assertEquals(listOf(DataScope.Profile), bus.emitted)
    }

    @Test
    fun `pounds and inches are the account's, and stay what they were typed in`() {
        units.imperial.value = true
        watch(model.state)
        send(NewCheckEvent.Type(Measure.Waist, "33,5"))
        units.imperial.value = false
        reopen()
        assertEquals(StatsUnits.Imperial, state.units)
        send(NewCheckEvent.Save(Finish.NumbersOnly))
        assertEquals(mapOf(Measure.Waist to 85.1), (repository.sent.single() as SentCheck).check.values)
    }

    @Test
    fun `an estimate reads the photos with their faces hidden, without the tape, and keeps none of them`() {
        watch(model.state)
        typeTape()
        choose(Pose.Front, "a")
        choose(Pose.Back, "b")
        send(NewCheckEvent.Save(Finish.WithEstimate))
        val read =
            SentReading(
                ReadingSetup(180.0, 81.0, EquationProfile.Male, PoseState.Relaxed),
                mapOf(Pose.Front to hidden("a", CopySize.Read), Pose.Back to hidden("b", CopySize.Read)),
            )
        val check =
            NewCheck(
                null,
                mapOf(Measure.Weight to 81.0, Measure.Waist to 84.0),
                EquationProfile.Male,
                PoseState.Relaxed,
                readingId = "estimate",
            )
        assertEquals(listOf<Any?>(read, SentCheck(check)), repository.sent)
        assertEquals(emptySet<String>(), pictures.here)
    }

    @Test
    fun `photos are kept only when asked, and without an estimate when that is what was asked`() {
        watch(model.state)
        choose(Pose.Side, "a")
        assertFalse(state.can(Finish.WithPhotos))
        send(NewCheckEvent.Choose(PhotoChoices(PoseState.Flexed, keep = true)))
        send(NewCheckEvent.Save(Finish.WithPhotos))
        val check = NewCheck(null, emptyMap(), EquationProfile.Male, PoseState.Flexed)
        assertEquals(listOf<Any?>(SentCheck(check, mapOf(Pose.Side to hidden("a", CopySize.Keep)))), repository.sent)
    }

    @Test
    fun `numbers saved alone say nothing of how someone stood, whatever photos there are`() {
        watch(model.state)
        typeTape()
        choose(Pose.Front, "a")
        send(NewCheckEvent.Choose(PhotoChoices(keep = true)), NewCheckEvent.Save(Finish.NumbersOnly))
        val sent = repository.sent.single() as SentCheck
        assertNull(sent.check.pose)
        assertEquals(emptyMap<Pose, String>(), sent.photos)
    }

    @Test
    fun `where nothing reads photos they are kept, and nobody asks`() {
        repository.reader = Outcome.Ok(PhotoReader("Claude", own = false, readsBodyFat = false))
        watch(model.state)
        choose(Pose.Front, "a")
        assertNull(state.reading)
        assertFalse(state.needsSharing)
        assertFalse(state.can(Finish.WithEstimate))
        send(NewCheckEvent.Save(Finish.WithPhotos))
        val sent = repository.sent.single() as SentCheck
        assertEquals(mapOf(Pose.Front to hidden("a", CopySize.Keep)), sent.photos)
        assertEquals(PoseState.Relaxed, sent.check.pose)
    }

    @Test
    fun `until it is known who reads photos none is kept, and it can be asked again`() {
        repository.reader = Outcome.Err(offline)
        watch(model.state)
        typeTape()
        choose(Pose.Front, "a")
        assertEquals(Outcome.Err(offline), state.reader)
        assertFalse(state.can(Finish.WithPhotos))
        assertTrue(state.can(Finish.NumbersOnly))
        repository.reader = Outcome.Ok(PhotoReader("Claude", own = false, readsBodyFat = true))
        send(NewCheckEvent.AskReader)
        assertTrue(state.can(Finish.WithEstimate))
    }

    @Test
    fun `an age that could not be learned has no photo read or kept, and can be asked for again`() {
        person = Outcome.Err(offline)
        watch(model.state)
        typeTape()
        choose(Pose.Front, "a")
        assertEquals(Outcome.Err(offline), state.reader)
        assertNull(state.live.tapePct)
        assertFalse(state.can(Finish.WithEstimate))
        assertFalse(state.can(Finish.WithPhotos))
        person = Outcome.Ok(CheckPerson(80.0, 180.0, EquationProfile.Male))
        send(NewCheckEvent.AskReader)
        assertTrue(state.can(Finish.WithEstimate))
    }

    @Test
    fun `with AI data sharing off nothing is read, and the way to switch it on is there`() {
        declined.value = true
        watch(model.state)
        choose(Pose.Front, "a")
        assertTrue(state.needsSharing)
        assertFalse(state.can(Finish.WithEstimate))
        send(NewCheckEvent.OpenSharing)
        assertEquals(listOf<Route>(Route.AiDataSharing), navigator.pushed)
        declined.value = false
        settle()
        assertTrue(state.can(Finish.WithEstimate))
    }

    @Test
    fun `under 18 or without a birth date there is no body fat, by tape or by photo`() {
        AgeGate.entries.forEach { gate ->
            person = Outcome.Ok(CheckPerson(60.0, 170.0, EquationProfile.Male, gate))
            reopen()
            send(NewCheckEvent.Type(Measure.Waist, "80"), NewCheckEvent.Type(Measure.Neck, "36"))
            choose(Pose.Front, "a")
            assertNull(state.live.tapePct)
            assertNull(state.reading)
            assertFalse(state.can(Finish.WithEstimate))
        }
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

    @Test
    fun `while photos are read or saved nothing of them changes`() {
        watch(model.state)
        choose(Pose.Front, "a")
        repository.gate = CompletableDeferred()
        send(NewCheckEvent.Save(Finish.WithEstimate))
        assertEquals(FormWork.Reading, state.work)
        val before = state
        val changes =
            arrayOf(
                NewCheckEvent.MoveBox(Pose.Front, 0.1, 0.1),
                NewCheckEvent.SizeBox(Pose.Front, 2.0),
                NewCheckEvent.RemovePhoto(Pose.Front),
                NewCheckEvent.PickPhoto(Pose.Side),
                NewCheckEvent.PhotoPicked("b"),
                NewCheckEvent.Choose(PhotoChoices(PoseState.Flexed, hideFace = false, keep = true)),
                NewCheckEvent.Type(Measure.Waist, "99"),
                NewCheckEvent.Go(FormStep.Numbers),
                NewCheckEvent.Save(Finish.WithEstimate),
            )
        send(*changes)
        assertEquals(before, state)
        assertEquals(1, repository.sent.size)
        // Read, and now held back while it is saved.
        val reading = repository.gate
        repository.gate = CompletableDeferred()
        reading?.complete(Unit)
        settle()
        assertEquals(FormWork.Saving, state.work)
        val saving = state
        send(*changes, NewCheckEvent.Back, NewCheckEvent.Cancel)
        assertEquals(saving, state)
        assertEquals(2, repository.sent.size)
        assertEquals(emptyList<Route>(), navigator.closed)
    }

    @Test
    fun `Cancel stops a reading too, and asks before the photos are lost`() {
        watch(model.state)
        choose(Pose.Front, "a")
        repository.gate = CompletableDeferred()
        send(NewCheckEvent.Save(Finish.WithEstimate))
        send(NewCheckEvent.Cancel)
        assertNull(state.work)
        assertEquals(FormOverlay.Discard, state.overlay)
        assertEquals(emptyList<Route>(), navigator.closed)
        send(NewCheckEvent.Discard)
        assertEquals(listOf<Route>(Sheet.NewProgressCheck), navigator.closed)
    }

    @Test
    fun `Back stops a reading and leaves the form as it was`() {
        watch(model.state)
        choose(Pose.Front, "a")
        repository.gate = CompletableDeferred()
        send(NewCheckEvent.Save(Finish.WithEstimate))
        send(NewCheckEvent.Back)
        assertNull(state.work)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(1, repository.sent.size)
        assertEquals(setOf("file:///a"), pictures.here)
        assertEquals(emptyList<Route>(), navigator.closed)
    }

    @Test
    fun `a save that fails is tried again with the same estimate, and the photos are read once`() {
        watch(model.state)
        typeTape()
        choose(Pose.Front, "a")
        estimateThenFail()
        assertEquals(FormProblem.Failed(offline), state.problem)
        assertEquals(setOf("file:///a"), pictures.here)
        repository.unsaved = null
        send(NewCheckEvent.Save(Finish.WithEstimate))
        assertEquals(1, repository.sent.filterIsInstance<SentReading>().size)
        assertEquals(listOf("estimate", "estimate"), sentChecks().map { it.check.readingId })
        assertEquals(listOf<Route>(Route.ProgressCheckResult("new")), navigator.pushed)
    }

    @Test
    fun `a tape measured again keeps the estimate, and anything the photos were read with has them read again`() {
        watch(model.state)
        typeTape()
        choose(Pose.Front, "a")
        estimateThenFail()
        send(NewCheckEvent.Type(Measure.Waist, "85"), NewCheckEvent.Save(Finish.WithEstimate))
        assertEquals(1, repository.sent.filterIsInstance<SentReading>().size)
        send(NewCheckEvent.MoveBox(Pose.Front, 0.125, 0.0))
        send(NewCheckEvent.Save(Finish.WithEstimate))
        assertEquals(2, repository.sent.filterIsInstance<SentReading>().size)
        send(NewCheckEvent.Type(Measure.Weight, "82"), NewCheckEvent.Save(Finish.WithEstimate))
        assertEquals(3, repository.sent.filterIsInstance<SentReading>().size)
    }

    @Test
    fun `an estimate the server no longer has is forgotten`() {
        watch(model.state)
        choose(Pose.Front, "a")
        estimateThenFail(AppError.FieldValidation("m", mapOf("photo_estimate_id" to "Estimate again.")))
        val problem = (state.problem as FormProblem.Failed).error as AppError.FieldValidation
        assertEquals("Estimate again.", problem.message)
        repository.unsaved = null
        send(NewCheckEvent.Save(Finish.WithEstimate))
        assertEquals(2, repository.sent.filterIsInstance<SentReading>().size)
    }

    @Test
    fun `the process ends on the second step, and everything is as it was`() {
        faces.faceless += "file:///b"
        watch(model.state)
        typeTape()
        send(NewCheckEvent.Go(FormStep.Photos))
        choose(Pose.Front, "a")
        choose(Pose.Side, "b")
        send(
            NewCheckEvent.MoveBox(Pose.Side, 0.0, 0.25),
            NewCheckEvent.Choose(PhotoChoices(PoseState.Flexed, keep = true)),
        )
        estimateThenFail()
        val before = state
        val looked = faces.asked.size
        reopen()
        assertEquals(FormStep.Photos, state.step)
        assertEquals(before.draft, state.draft)
        assertEquals(before.choices, state.choices)
        assertEquals(before.masks.mapValues { it.value.place }, state.masks.mapValues { it.value.place })
        assertEquals(before.masks.mapValues { it.value.image }, state.masks.mapValues { it.value.image })
        assertEquals(looked, faces.asked.size)
        repository.unsaved = null
        send(NewCheckEvent.Save(Finish.WithEstimate))
        assertEquals(1, repository.sent.filterIsInstance<SentReading>().size)
        assertEquals("estimate", sentChecks().last().check.readingId)
        assertEquals(setOf(Pose.Front, Pose.Side), sentChecks().last().photos.keys)
    }

    @Test
    fun `refused photos say why, save nothing, and can be taken again or left out`() {
        val answer = ReadingAnswer.Refused(setOf(PhotoRefusal.TooDark), listOf("Face a window."))
        repository.reading = answer
        watch(model.state)
        typeTape()
        choose(Pose.Front, "a")
        send(NewCheckEvent.Save(Finish.WithEstimate))
        assertEquals(FormProblem.Refused(answer), state.problem)
        assertEquals(emptyList<SentCheck>(), sentChecks())
        send(NewCheckEvent.Retake)
        assertNull(state.problem)
        assertEquals(Chosen(), state.chosen)
        assertEquals(emptySet<String>(), pictures.here)
        send(NewCheckEvent.Save(Finish.NumbersOnly))
        assertEquals(1, sentChecks().size)
    }

    @Test
    fun `photos are read for today alone`() {
        watch(model.state)
        choose(Pose.Front, "a")
        send(NewCheckEvent.Date(LocalDate.of(2026, 11, 18)), NewCheckEvent.Save(Finish.WithEstimate))
        assertEquals(FormProblem.ReadToday, state.problem)
        assertEquals(emptyList<Any?>(), repository.sent)
        send(NewCheckEvent.Date(LocalDate.of(2026, 11, 19)), NewCheckEvent.Save(Finish.WithEstimate))
        assertEquals(1, sentChecks().size)
    }

    @Test
    fun `a reading that fails says what the person can act on, and otherwise only that it failed`() {
        watch(model.state)
        choose(Pose.Front, "a")
        val quota = AppError.Server(429, "That is all for today.", null)
        val consent = AppError.Refused("ai_consent_required", "Allow AI data sharing first.")
        val said =
            listOf(offline, quota, consent).map { it to FormProblem.Failed(it) } +
                listOf(busy to FormProblem.ReadFailed, AppError.SignedOut to null)
        said.forEach { (error, problem) ->
            repository.refusal = error
            send(NewCheckEvent.Save(Finish.WithEstimate))
            assertEquals(problem, state.problem)
            assertNull(state.work)
        }
    }

    @Test
    fun `a number the server would not take is said under it`() {
        watch(model.state)
        send(NewCheckEvent.Type(Measure.Hips, "98"), NewCheckEvent.Go(FormStep.Photos))
        repository.refusal = AppError.FieldValidation("m", mapOf("hips_cm" to "Too wide.", "measured_on" to "Not yet."))
        send(NewCheckEvent.Save(Finish.NumbersOnly))
        assertEquals(FormStep.Numbers, state.step)
        assertEquals(mapOf<Measure, FieldProblem>(Measure.Hips to FieldProblem.Said("Too wide.")), state.fields)
        assertEquals("Not yet.", state.dateProblem)
        assertNull(state.problem)
    }

    @Test
    fun `a refused save keeps the form and its photos, and closing lets them go`() {
        watch(model.state)
        choose(Pose.Front, "a")
        send(NewCheckEvent.Choose(PhotoChoices(keep = true)))
        repository.refusal = offline
        send(NewCheckEvent.Save(Finish.WithPhotos))
        assertEquals(FormProblem.Failed(offline), state.problem)
        assertEquals(setOf("file:///a"), pictures.here)
        assertEquals(emptyList<Route>(), navigator.closed)
        send(NewCheckEvent.Cancel, NewCheckEvent.Discard)
        close()
        assertEquals(emptySet<String>(), pictures.here)
    }

    @Test
    fun `a save goes on with its photos when the form goes, and lets them go after`() {
        watch(model.state)
        choose(Pose.Front, "a")
        send(NewCheckEvent.Choose(PhotoChoices(keep = true)))
        repository.gate = CompletableDeferred()
        send(NewCheckEvent.Save(Finish.WithPhotos), NewCheckEvent.Cancel)
        assertEquals(emptyList<Route>(), navigator.closed)
        close()
        assertEquals(setOf("file:///a"), pictures.here)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(emptySet<String>(), pictures.here)
        assertEquals(listOf(DataScope.Profile), bus.emitted)
    }

    private fun typeTape() = send(NewCheckEvent.Type(Measure.Weight, "81"), NewCheckEvent.Type(Measure.Waist, "84"))

    /** The photos are read, and then the save does not get through. */
    private fun estimateThenFail(error: AppError = offline) {
        repository.unsaved = error
        send(NewCheckEvent.Save(Finish.WithEstimate))
    }

    private fun sentChecks() = repository.sent.filterIsInstance<SentCheck>()

    private fun file(name: String) = PickedFile("file:///$name", "photo.jpg", "image/jpeg", 1)

    private fun hidden(name: String, size: CopySize) = FakeCopies.textOf(MaskedPhoto(file(name), FakeFaces.FACE), size)

    /** As navigation does when the sheet leaves the stack. */
    private fun close() = ViewModelStore().apply { put("form", model) }.clear()
}
