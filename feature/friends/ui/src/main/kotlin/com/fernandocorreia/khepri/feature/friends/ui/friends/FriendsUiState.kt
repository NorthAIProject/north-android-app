package com.fernandocorreia.khepri.feature.friends.ui.friends

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.domain.model.ConnectionChange
import com.fernandocorreia.khepri.feature.friends.domain.model.FeedItem
import com.fernandocorreia.khepri.feature.friends.domain.model.Person
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedThing
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import com.fernandocorreia.khepri.feature.friends.domain.model.SocialOverview
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** [feed] is null while it has never been read, [feedError] says why; [sharing] is null the same way. */
data class FriendsPage(
    val overview: SocialOverview,
    val feed: List<FeedItem>? = null,
    val feedError: AppError? = null,
    val sharing: Sharing? = null,
)

data class FriendsUiState(
    val page: PageState<FriendsPage> = PageState(),
    val now: Instant = Instant.EPOCH,
    val zone: ZoneId = ZoneOffset.UTC,
    /** An invite has just connected you with the friend who sent it. */
    val connected: Boolean = false,
    val handle: LineForm = LineForm(),
    val follow: LineForm = LineForm(),
    val sharingError: AppError? = null,
    /** The people a change is being sent for. */
    val changing: Set<String> = emptySet(),
    /** The moment or the person whose change the server refused, and why. */
    val refused: Map<String, AppError> = emptyMap(),
    /** The award shown large over the page. */
    val opened: Award? = null,
)

sealed interface FriendsEvent {
    data object Leaderboard : FriendsEvent

    data class Profile(val handle: String) : FriendsEvent

    data class Workout(val author: Person, val card: WorkoutCard) : FriendsEvent

    data class Kudos(val item: FeedItem) : FriendsEvent

    data class OpenAward(val award: Award) : FriendsEvent

    data object CloseAward : FriendsEvent

    data class TypeHandle(val text: String) : FriendsEvent

    data object SaveHandle : FriendsEvent

    data class Share(val thing: SharedThing, val on: Boolean) : FriendsEvent

    data class TypeFollow(val text: String) : FriendsEvent

    data object Follow : FriendsEvent

    data class Change(val person: Person, val change: ConnectionChange) : FriendsEvent

    data object RedeemInvite : FriendsEvent

    data object Refresh : FriendsEvent

    data object Back : FriendsEvent
}

sealed interface FriendsEffect {
    /** An invite connected two people. The line that says so is at the top. */
    data object Connected : FriendsEffect
}
