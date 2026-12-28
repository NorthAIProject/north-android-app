package com.fernandocorreia.khepri.feature.friends.domain.model

import java.time.Instant

/** A badge, or the medal of a month's challenge ([monthly]). */
data class Award(
    val id: String,
    val area: String,
    val name: String,
    val description: String,
    val target: Int,
    /** Null on a badge still to earn. */
    val earnedAt: Instant? = null,
    /** Counts toward [target] on a badge still to earn. */
    val progress: Int = 0,
    /** The share of people who hold it, as the server words it: "12%", "<1%". */
    val rarity: String? = null,
    val monthly: MonthlyMedal? = null,
) {
    val isEarned: Boolean
        get() = earnedAt != null

    /** How far along a badge still to earn is, from 0 to 1. */
    val fraction: Float
        get() = if (isEarned || target <= 0) 0f else (progress.toFloat() / target).coerceIn(0f, 1f)
}

/** The [month] (`YYYY-MM`) whose challenge was met. */
data class MonthlyMedal(val month: String, val target: Int)

/** This month's challenge, in the server's words. */
data class MonthlyChallenge(
    val month: String,
    val target: Int,
    val progress: Int,
    val met: Boolean,
    val title: String,
    val goal: String,
    val progressText: String,
) {
    val fraction: Float
        get() = (progress.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
}

/** Your awards. [handle] is null until you choose one. */
data class Awards(
    val earned: List<Award>,
    val locked: List<Award>,
    val challenge: MonthlyChallenge?,
    val handle: String?,
) {
    val newest: List<Award>
        get() = earned.newestFirst()

    val nearest: List<Award>
        get() = locked.sortedByDescending { it.fraction }

    /** Medals are not badges, and are not counted with them. */
    val badgesEarned: Int
        get() = earned.count { it.monthly == null }

    val badges: Int
        get() = badgesEarned + locked.size

    val latestBadges: List<Award>
        get() = newest.filter { it.monthly == null }.take(LATEST)

    private companion object {
        const val LATEST = 3
    }
}

/** Your awards, and which of them no device has celebrated. */
data class AwardsPage(val awards: Awards, private val unseen: Set<String>) {
    fun isNew(award: Award): Boolean = award.id in unseen
}

/** Somebody's awards by handle. [shared] is false, and [earned] empty, when they keep them to themselves. */
data class PersonAwards(val name: String, val shared: Boolean, val earned: List<Award>) {
    val newest: List<Award>
        get() = earned.newestFirst()
}

/** Kept private and none yet read differently. */
sealed interface SharedAwards {
    data object Hidden : SharedAwards

    data object None : SharedAwards

    data class Held(val earned: List<Award>) : SharedAwards {
        val newest: List<Award>
            get() = earned.newestFirst()
    }
}

/** Where a profile's "See All" for awards leads. */
enum class AwardsLink {
    /** Your awards screen, which also lists what is still to earn. */
    Mine,
    Theirs,
}

private fun List<Award>.newestFirst() = sortedByDescending { it.earnedAt ?: Instant.MIN }
