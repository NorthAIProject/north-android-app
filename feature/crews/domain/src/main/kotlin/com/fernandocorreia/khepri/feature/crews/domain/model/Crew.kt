package com.fernandocorreia.khepri.feature.crews.domain.model

/** A small group who keep each other going. Anyone with [joinUrl] can join. */
data class Crew(val id: String, val name: String, val members: Int, val joinUrl: String)

/** What a crew counts each week. */
enum class ChallengeKind {
    CheckIns,
    Workouts,
}

/** So many of [kind] each, Monday to Sunday. */
data class Challenge(val kind: ChallengeKind, val target: Int) {
    companion object {
        val TARGETS: IntRange = 1..7
        const val USUAL_TARGET: Int = 3
    }
}

/** One of a crew today. [weekProgress] counts toward the challenge, in the member's own week. */
data class CrewMember(
    val id: String,
    val name: String,
    val isOwner: Boolean,
    val isMe: Boolean,
    val checkedIn: Boolean,
    val workedOut: Boolean,
    val streak: Int,
    val weekProgress: Int,
)

/** A crew as one of its members sees it. [isOwner] is the viewer's. */
data class CrewBoard(
    val crew: Crew,
    val members: List<CrewMember>,
    val challenge: Challenge?,
    val isOwner: Boolean,
) {
    val me: CrewMember?
        get() = members.firstOrNull(CrewMember::isMe)
}

/** The crew behind a join link, and whether you are in it already. */
data class CrewInvite(val crew: Crew, val isMember: Boolean)

/** A crew's name as the server takes it: at most 40 characters, whatever they are made of. */
object CrewName {
    private const val MAX = 40

    fun capped(typed: String): String =
        if (typed.codePointCount(0, typed.length) <= MAX) typed
        else typed.substring(0, typed.offsetByCodePoints(0, MAX))
}
