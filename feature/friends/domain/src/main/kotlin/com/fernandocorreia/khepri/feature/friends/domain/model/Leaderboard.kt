package com.fernandocorreia.khepri.feature.friends.domain.model

/** An XP level from [floor] up to [next], null at the top one. */
data class Level(val number: Int, val title: String, val floor: Int, val next: Int?) {
    /** How far [total] is into the level, 0 to 1; null at the top level. */
    fun progress(total: Int): Float? =
        next?.takeIf { it > floor }?.let { ((total - floor).toFloat() / (it - floor)).coerceIn(0f, 1f) }

    /** XP still missing for the next level; null at the top one. */
    fun missing(total: Int): Int? = next?.let { (it - total).coerceAtLeast(0) }
}

/** Your own XP: all of it, and what this week's was [earned] for. */
data class XpSummary(val total: Int, val level: Level, val weekTotal: Int, val earned: List<XpEarned>)

/** [points] for doing [kind] [count] times. The server adds kinds, so it stays its word. */
data class XpEarned(val kind: String, val count: Int, val points: Int)

/** The four boards; [needs] is what followers must be shown for you to be on it. */
enum class Board(val needs: SharedThing) {
    XpWeek(SharedThing.Xp),
    XpAll(SharedThing.Xp),
    Streak(SharedThing.Streaks),
    Workouts(SharedThing.Training),
}

/** You and the friends who share this board's number with you, ranked. [sharing] says whether they see yours. */
data class Leaderboard(val entries: List<BoardEntry>, val sharing: Boolean)

data class BoardEntry(val rank: Int, val person: Person, val me: Boolean, val value: Int, val levelTitle: String?)
