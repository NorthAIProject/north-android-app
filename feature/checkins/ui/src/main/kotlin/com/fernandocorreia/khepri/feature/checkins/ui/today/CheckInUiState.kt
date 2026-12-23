package com.fernandocorreia.khepri.feature.checkins.ui.today

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.Haptic
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInCelebration
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInForm
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInReply
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInStreak
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInTags
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * More › Check-ins (iOS `CheckInsScreen`): today's check-in as a summary, or the form when there is none yet or it is
 * being edited, over the earlier days. [error] is a reload or a delete that failed over content, shown above it.
 * [deleting] are the earlier days on their way out. [celebration] and [reply] belong to the save that created today's
 * check-in, until Edit. [goalMenuOpen] is the goal picker's menu. [zone] is the app clock's: the summary's times read
 * in it, never the device default.
 */
data class CheckInUiState(
    val page: Loadable<CheckInPage> = Loadable.Loading,
    val error: AppError? = null,
    val deleting: Set<String> = emptySet(),
    val editing: Boolean = false,
    val draft: CheckInDraft = CheckInDraft(),
    val save: ActionState = ActionState.Idle,
    val celebration: CheckInCelebration? = null,
    val reply: ReplyState = ReplyState.None,
    val goalMenuOpen: Boolean = false,
    val zone: ZoneId = ZoneOffset.UTC,
) {
    val today: SavedCheckIn?
        get() = (page as? Loadable.Content)?.value?.today

    val earlier: List<SavedCheckIn>
        get() = (page as? Loadable.Content)?.value?.earlier.orEmpty()

    val streak: CheckInStreak
        get() = (page as? Loadable.Content)?.value?.streak ?: CheckInStreak.None

    val showsForm: Boolean
        get() = page is Loadable.Content && (today == null || editing)

    /** The active goals, plus the one today's check-in is about when it is no longer active, so it still reads. */
    val goalOptions: List<GoalOption>
        get() {
            val goals = (page as? Loadable.Content)?.value?.goals.orEmpty()
            return goals.withGoalOf(today?.takeIf { editing })
        }
}

/** What today's form draws, under [title]. */
internal fun CheckInUiState.form(title: String): CheckInFormState =
    CheckInFormState(title, filed = today != null, draft, goalOptions, goalMenuOpen, save)

/** This screen once the earlier check-in [id] is deleted. */
internal fun CheckInUiState.without(id: String): CheckInUiState {
    val content = page as? Loadable.Content ?: return this
    val left = content.value.copy(earlier = earlier.filter { it.id != id })
    return copy(page = content.copy(value = left), deleting = deleting - id)
}

/** These goals, plus the one [checkIn] is about when it is not among them. */
internal fun List<GoalOption>.withGoalOf(checkIn: SavedCheckIn?): List<GoalOption> {
    val id = checkIn?.relatedGoalId
    return if (id == null || any { it.id == id }) this else this + GoalOption(id, checkIn.relatedGoalTitle.orEmpty())
}

data class CheckInPage(
    val today: SavedCheckIn?,
    val goals: List<GoalOption>,
    val streak: CheckInStreak = CheckInStreak.None,
    val earlier: List<SavedCheckIn> = emptyList(),
)

/** The form as typed. Mood and energy start at 3, as iOS; tags are one comma-separated field. */
data class CheckInDraft(
    val mood: Int = MIDDLE,
    val energy: Int = MIDDLE,
    val stress: Int? = null,
    val sleepQuality: Int? = null,
    val wins: String = "",
    val challenges: String = "",
    val notes: String = "",
    val tags: String = "",
    val goalId: String? = null,
) {
    fun toForm(): CheckInForm =
        CheckInForm(
            mood = mood,
            energy = energy,
            stress = stress,
            sleepQuality = sleepQuality,
            tags = CheckInTags.parse(tags),
            relatedGoalId = goalId,
            wins = wins,
            challenges = challenges,
            notes = notes,
        )

    /** This draft with one field changed. */
    fun with(change: CheckInEvent.Field): CheckInDraft =
        when (change) {
            is CheckInEvent.MoodChanged -> copy(mood = change.value)
            is CheckInEvent.EnergyChanged -> copy(energy = change.value)
            is CheckInEvent.StressChanged -> copy(stress = change.value)
            is CheckInEvent.SleepQualityChanged -> copy(sleepQuality = change.value)
            is CheckInEvent.WinsChanged -> copy(wins = change.value)
            is CheckInEvent.ChallengesChanged -> copy(challenges = change.value)
            is CheckInEvent.NotesChanged -> copy(notes = change.value)
            is CheckInEvent.TagsChanged -> copy(tags = change.value)
            is CheckInEvent.GoalChanged -> copy(goalId = change.goalId)
        }

    companion object {
        const val MIDDLE = 3

        /** iOS `CheckInForm.fill()` for an existing check-in. */
        fun of(checkIn: SavedCheckIn): CheckInDraft =
            CheckInDraft(
                mood = checkIn.mood,
                energy = checkIn.energy,
                stress = checkIn.stress,
                sleepQuality = checkIn.sleepQuality,
                wins = checkIn.wins,
                challenges = checkIn.challenges,
                notes = checkIn.notes,
                tags = CheckInTags.text(checkIn.tags),
                goalId = checkIn.relatedGoalId,
            )
    }
}

/** The coach's note under a new check-in: asked for ([Pending]), then shown, or none. */
sealed interface ReplyState {
    data object None : ReplyState

    data object Pending : ReplyState

    data class Shown(val reply: CheckInReply) : ReplyState
}

sealed interface CheckInEffect {
    data class Play(val haptic: Haptic) : CheckInEffect

    /**
     * Back after process death with no form kept for today (it was saved, never touched, or typed on another day): the
     * sheet closes itself instead of coming up unasked; the section stays.
     */
    data object NothingKept : CheckInEffect
}
