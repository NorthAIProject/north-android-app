package com.fernandocorreia.khepri.feature.planimport.domain

import com.fernandocorreia.khepri.feature.planimport.domain.model.ExerciseField
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutEdit
import com.fernandocorreia.khepri.feature.planimport.domain.model.edited
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WorkoutDraftTest {
    private fun WorkoutDraft.first() = days[0].exercises[0]

    private fun WorkoutDraft.typing(field: ExerciseField, text: String) =
        edited(WorkoutEdit.Exercise(first().id, field, text))

    @Test
    fun `a draft is ready with distinct weekdays and a named plan`() {
        assertTrue(workoutDraft("Monday", "Thursday").isReadyToSave)
    }

    @Test
    fun `a blank weekday, plan name or exercise name, or an empty day, is not ready`() {
        assertFalse(workoutDraft("Monday", "").isReadyToSave)
        assertFalse(workoutDraft("Monday", name = "  ").isReadyToSave)
        val draft = workoutDraft("Monday")
        assertFalse(draft.typing(ExerciseField.Name, " ").isReadyToSave)
        assertFalse(draft.edited(WorkoutEdit.RemoveExercise(draft.first().id)).isReadyToSave)
        assertFalse(draft.edited(WorkoutEdit.RemoveDay(draft.days[0].id)).isReadyToSave)
    }

    @Test
    fun `repeated weekdays are named and refused, blank ones are not repeats`() {
        val draft = workoutDraft("Monday", "Monday", "Friday", "", "")
        assertEquals(setOf("Monday"), draft.repeatedWeekdays)
        assertFalse(workoutDraft("Monday", "Monday").isReadyToSave)
        val moved = workoutDraft("Monday", "Monday").let { it.edited(WorkoutEdit.Weekday(it.days[1].id, "Sunday")) }
        assertTrue(moved.isReadyToSave)
    }

    @Test
    fun `an exercise without a set count is flagged`() {
        val draft = workoutDraft("Monday")
        assertFalse(draft.hasMissingSets)
        val cleared = draft.typing(ExerciseField.Sets, "")
        assertNull(cleared.first().sets)
        assertTrue(cleared.hasMissingSets)
    }

    @Test
    fun `numbers keep only digits and blank is not stated`() {
        val draft = workoutDraft("Monday")
        assertEquals(12, draft.typing(ExerciseField.Sets, "1x2").first().sets)
        assertEquals(90, draft.typing(ExerciseField.Rest, "90 s").first().restSeconds)
        assertNull(draft.typing(ExerciseField.Rest, "s").first().restSeconds)
    }

    @Test
    fun `a new name drops the catalog match, the same name keeps it`() {
        val read = workoutDraft("Monday")
        val matched =
            read.copy(days = read.days.map { it.copy(exercises = listOf(it.exercises[0].copy(catalogSlug = "squat"))) })
        assertEquals("squat", matched.typing(ExerciseField.Name, "Squat").first().catalogSlug)
        assertEquals("squat", matched.typing(ExerciseField.Load, "60 kg").first().catalogSlug)
        assertNull(matched.typing(ExerciseField.Name, "Squats").first().catalogSlug)
    }

    @Test
    fun `an edit keeps every row's id`() {
        val draft = workoutDraft("Monday", "Friday")
        val edited = draft.typing(ExerciseField.Notes, "slow").edited(WorkoutEdit.Name("New"))
        assertEquals(draft.days.map { it.id }, edited.days.map { it.id })
        assertEquals(draft.first().id, edited.first().id)
        assertEquals("slow", edited.first().notes)
    }
}
