package com.fernandocorreia.khepri.feature.crews.ui.board

import com.fernandocorreia.khepri.core.model.AppError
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

data class CrewBoardUiState(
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
)

sealed interface CrewBoardEvent {
    data class Remove(val member: CrewMember) : CrewBoardEvent

    data class AskToBlock(val member: CrewMember) : CrewBoardEvent

    data object AskToLeave : CrewBoardEvent

    data object Yes : CrewBoardEvent

    data object No : CrewBoardEvent

    data class Challenge(val change: (ChallengeDraft) -> ChallengeDraft) : CrewBoardEvent

    data object SetChallenge : CrewBoardEvent

    data object Refresh : CrewBoardEvent
}
