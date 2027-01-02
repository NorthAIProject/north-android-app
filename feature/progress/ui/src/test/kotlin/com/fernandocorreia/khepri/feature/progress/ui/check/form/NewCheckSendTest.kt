package com.fernandocorreia.khepri.feature.progress.ui.check.form

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.NewCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoRefusal
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingAnswer
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingSetup
import com.fernandocorreia.khepri.feature.progress.domain.photo.CopySize
import com.fernandocorreia.khepri.feature.progress.ui.check.SentCheck
import com.fernandocorreia.khepri.feature.progress.ui.check.SentReading
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class NewCheckSendTest : NewCheckModelTest() {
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
}
