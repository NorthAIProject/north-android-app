package com.fernandocorreia.khepri.feature.friends.domain.model

/** Somebody else, by what they show to everybody. [handle] is null until they choose one. */
data class Person(val id: String, val name: String, val handle: String?)

/** Your side of Friends: how others find you ([handle], empty until chosen, and [inviteUrl]) and who is connected. */
data class SocialOverview(
    val handle: String,
    val inviteUrl: String,
    /** How many people joined through your links. */
    val joined: Int,
    val following: List<Person>,
    val followers: List<Person>,
    val blocked: List<Person>,
) {
    /** What the server will answer once [change] is made of [person]. */
    fun after(person: Person, change: ConnectionChange): SocialOverview {
        fun List<Person>.without() = filter { it.id != person.id }
        return when (change) {
            ConnectionChange.Unfollow -> copy(following = following.without())
            ConnectionChange.RemoveFollower -> copy(followers = followers.without())
            ConnectionChange.Block ->
                copy(
                    following = following.without(),
                    followers = followers.without(),
                    blocked = blocked.without() + person,
                )
            ConnectionChange.Unblock -> copy(blocked = blocked.without())
        }
    }
}

/** What a connection becomes. */
enum class ConnectionChange {
    Unfollow,
    RemoveFollower,
    Block,
    Unblock,
}

/** What followers can be shown. */
enum class SharedThing {
    Training,
    Streaks,
    Goals,
    Xp,
    Awards,
}

/**
 * What followers see. Null for a thing the server never sent: it does not know it and refuses a save that names it, so
 * it is left out of the save too.
 */
data class Sharing(
    val training: Boolean,
    val streaks: Boolean,
    val goals: Boolean,
    val xp: Boolean? = null,
    val awards: Boolean? = null,
) {
    operator fun get(thing: SharedThing): Boolean? =
        when (thing) {
            SharedThing.Training -> training
            SharedThing.Streaks -> streaks
            SharedThing.Goals -> goals
            SharedThing.Xp -> xp
            SharedThing.Awards -> awards
        }

    fun with(thing: SharedThing, shared: Boolean): Sharing =
        when (thing) {
            SharedThing.Training -> copy(training = shared)
            SharedThing.Streaks -> copy(streaks = shared)
            SharedThing.Goals -> copy(goals = shared)
            SharedThing.Xp -> copy(xp = shared)
            SharedThing.Awards -> copy(awards = shared)
        }
}
