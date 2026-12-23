package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.lifecycle.SavedStateHandle
import java.time.Clock
import java.time.LocalDate

/** The form as it was left: what was typed, and whether it edits today's filed check-in. */
internal data class KeptForm(val draft: CheckInDraft, val editing: Boolean)

/**
 * Keeps today's half-filled form in the screen's [SavedStateHandle], which the tab's store saves with the back stack,
 * so the form survives process death (`adb shell am kill`). Each write stamps the day; a form kept on another day is
 * dropped, so yesterday's answers are never filed as today's.
 */
internal class CheckInDraftStore(private val saved: SavedStateHandle, private val clock: Clock) {
    private val fields = SavedDraft(saved)

    /**
     * True when the screen was up before process death: a new screen starts with nothing saved. Marks the screen, so
     * the next process sees it.
     */
    fun revived(): Boolean = saved.contains(OPENED).also { saved[OPENED] = true }

    fun restore(): KeptForm? {
        val day = saved.get<String>(DAY)?.let(LocalDate::parse)
        val draft = if (day == LocalDate.now(clock)) fields.read() else null
        if (draft == null) {
            clear()
            return null
        }
        return KeptForm(draft, editing = saved[EDITING] ?: false)
    }

    fun keep(form: KeptForm) {
        saved[DAY] = LocalDate.now(clock).toString()
        saved[EDITING] = form.editing
        fields.keep(form.draft)
    }

    fun clear() {
        saved.remove<String>(DAY)
        saved.remove<Boolean>(EDITING)
        fields.clear()
    }

    private companion object {
        const val OPENED = "check-in-opened"
        const val DAY = "check-in-draft-day"
        const val EDITING = "check-in-draft-editing"
    }
}

/** The form's fields in a [SavedStateHandle]. */
internal class SavedDraft(private val saved: SavedStateHandle) {
    /** What was typed, or null when nothing was. */
    fun read(): CheckInDraft? {
        val mood = saved.get<Int>(MOOD) ?: return null
        return CheckInDraft(
            mood = mood,
            energy = saved[ENERGY] ?: CheckInDraft.MIDDLE,
            stress = saved[STRESS],
            sleepQuality = saved[SLEEP_QUALITY],
            wins = saved[WINS] ?: "",
            challenges = saved[CHALLENGES] ?: "",
            notes = saved[NOTES] ?: "",
            tags = saved[TAGS] ?: "",
            goalId = saved[GOAL],
        )
    }

    fun keep(draft: CheckInDraft) {
        saved[MOOD] = draft.mood
        saved[ENERGY] = draft.energy
        saved[STRESS] = draft.stress
        saved[SLEEP_QUALITY] = draft.sleepQuality
        saved[WINS] = draft.wins
        saved[CHALLENGES] = draft.challenges
        saved[NOTES] = draft.notes
        saved[TAGS] = draft.tags
        saved[GOAL] = draft.goalId
    }

    fun clear() {
        KEYS.forEach { saved.remove<Any>(it) }
    }

    private companion object {
        const val MOOD = "check-in-draft-mood"
        const val ENERGY = "check-in-draft-energy"
        const val STRESS = "check-in-draft-stress"
        const val SLEEP_QUALITY = "check-in-draft-sleep-quality"
        const val WINS = "check-in-draft-wins"
        const val CHALLENGES = "check-in-draft-challenges"
        const val NOTES = "check-in-draft-notes"
        const val TAGS = "check-in-draft-tags"
        const val GOAL = "check-in-draft-goal"
        val KEYS = listOf(MOOD, ENERGY, STRESS, SLEEP_QUALITY, WINS, CHALLENGES, NOTES, TAGS, GOAL)
    }
}
