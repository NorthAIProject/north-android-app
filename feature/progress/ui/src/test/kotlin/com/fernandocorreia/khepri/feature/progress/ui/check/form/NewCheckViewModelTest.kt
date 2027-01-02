package com.fernandocorreia.khepri.feature.progress.ui.check.form

import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.progress.domain.model.AgeGate
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.NewCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.NumberProblem
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.check.SentCheck
import com.fernandocorreia.khepri.feature.progress.ui.check.SentReading
import com.fernandocorreia.khepri.feature.progress.ui.check.previewChecks
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NewCheckViewModelTest : NewCheckModelTest() {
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
}
