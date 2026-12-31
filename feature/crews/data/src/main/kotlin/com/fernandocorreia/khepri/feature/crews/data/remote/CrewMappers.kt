package com.fernandocorreia.khepri.feature.crews.data.remote

import com.fernandocorreia.khepri.core.api.model.CrewBoardDto
import com.fernandocorreia.khepri.core.api.model.CrewChallengeDto
import com.fernandocorreia.khepri.core.api.model.CrewDto
import com.fernandocorreia.khepri.core.api.model.CrewMemberDto
import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.ChallengeKind
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMember

internal fun CrewDto.toCrew() = Crew(id, name, memberCount, joinUrl)

internal fun CrewBoardDto.toBoard() =
    CrewBoard(
        crew = Crew(id, name, memberCount, joinUrl),
        members = members.map { it.toMember() },
        challenge = challenge?.toChallenge(),
        isOwner = isOwner,
    )

private fun CrewMemberDto.toMember() =
    CrewMember(id, displayName, owner, me, checkedIn, workedOut, streak, weekProgress)

/** A kind this version does not know shows as no challenge, rather than losing the board. */
private fun CrewChallengeDto.toChallenge(): Challenge? {
    val known =
        when (kind) {
            CrewChallengeDto.Kind.CHECKINS -> ChallengeKind.CheckIns
            CrewChallengeDto.Kind.WORKOUTS -> ChallengeKind.Workouts
            CrewChallengeDto.Kind.UNKNOWN -> null
        }
    return known?.let { Challenge(it, target) }
}

internal fun Challenge.toDto() =
    CrewChallengeDto(
        kind =
            when (kind) {
                ChallengeKind.CheckIns -> CrewChallengeDto.Kind.CHECKINS
                ChallengeKind.Workouts -> CrewChallengeDto.Kind.WORKOUTS
            },
        target = target,
    )
