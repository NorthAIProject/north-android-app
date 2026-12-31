package com.fernandocorreia.khepri.feature.crews.ui.space

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.ChallengeKind
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMember

/** The owner's challenge before it is set. Without a [kind] there is none, and [target] waits. */
data class ChallengeDraft(val kind: ChallengeKind?, val target: Int) {
    val challenge: Challenge?
        get() = kind?.let { Challenge(it, target) }
}

internal fun Challenge?.toDraft() = ChallengeDraft(this?.kind, this?.target ?: Challenge.USUAL_TARGET)

sealed interface BoardQuestion {
    data class Block(val member: CrewMember) : BoardQuestion

    data object Leave : BoardQuestion
}

/** [name] is what the crew was called where it was opened, until its board is here. */
data class CrewSpaceUiState(
    val name: String,
    val page: PageState<CrewBoard> = PageState(),
    /** Null while the owner has changed nothing. */
    val draft: ChallengeDraft? = null,
    val settingChallenge: Boolean = false,
    val challengeError: AppError? = null,
    /** Members being taken out or blocked, by id. */
    val changing: Set<String> = emptySet(),
    val refused: Map<String, AppError> = emptyMap(),
    val question: BoardQuestion? = null,
    /** Stays true once you have left, while the page closes. */
    val leaving: Boolean = false,
    val leaveError: AppError? = null,
    /** Somebody took you out, or the crew is no more. */
    val isGone: Boolean = false,
) {
    val title: String
        get() = (page.content as? Loadable.Content)?.value?.crew?.name ?: name
}

sealed interface CrewSpaceEvent {
    data class Remove(val member: CrewMember) : CrewSpaceEvent

    data class AskToBlock(val member: CrewMember) : CrewSpaceEvent

    data object AskToLeave : CrewSpaceEvent

    data object Yes : CrewSpaceEvent

    data object No : CrewSpaceEvent

    data class Challenge(val change: (ChallengeDraft) -> ChallengeDraft) : CrewSpaceEvent

    data object SetChallenge : CrewSpaceEvent

    /** A link or a row for the crew already open. */
    data object Reopened : CrewSpaceEvent

    data object Refresh : CrewSpaceEvent

    data object Back : CrewSpaceEvent
}
