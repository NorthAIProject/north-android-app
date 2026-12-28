package com.fernandocorreia.khepri.feature.friends.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.feature.friends.ui.awards.AwardsCardViewModel
import com.fernandocorreia.khepri.feature.friends.ui.awards.AwardsScreen
import com.fernandocorreia.khepri.feature.friends.ui.awards.AwardsViewModel
import com.fernandocorreia.khepri.feature.friends.ui.awards.CelebrationCover
import com.fernandocorreia.khepri.feature.friends.ui.awards.CelebrationViewModel
import com.fernandocorreia.khepri.feature.friends.ui.awards.PersonAwardsScreen
import com.fernandocorreia.khepri.feature.friends.ui.awards.PersonAwardsViewModel
import com.fernandocorreia.khepri.feature.friends.ui.awards.ProgressAwards
import com.fernandocorreia.khepri.feature.friends.ui.friends.FriendsScreen
import com.fernandocorreia.khepri.feature.friends.ui.friends.FriendsViewModel
import com.fernandocorreia.khepri.feature.friends.ui.leaderboard.LeaderboardScreen
import com.fernandocorreia.khepri.feature.friends.ui.leaderboard.LeaderboardViewModel
import com.fernandocorreia.khepri.feature.friends.ui.profile.ProfileScreen
import com.fernandocorreia.khepri.feature.friends.ui.profile.ProfileViewModel
import com.fernandocorreia.khepri.feature.friends.ui.workout.ProfileWorkoutScreen
import com.fernandocorreia.khepri.feature.friends.ui.workout.ProfileWorkoutViewModel
import com.fernandocorreia.khepri.feature.friends.ui.workout.ProfileWorkoutsScreen
import com.fernandocorreia.khepri.feature.friends.ui.workout.ProfileWorkoutsViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** Where each screen's ViewModel comes from: Hilt in the app, by hand in the navigation test. */
class FriendsPages
internal constructor(
    internal val friends: @Composable () -> FriendsViewModel,
    internal val leaderboard: @Composable () -> LeaderboardViewModel,
    internal val profile: @Composable (Route.Profile) -> ProfileViewModel,
    internal val workouts: @Composable (Route.ProfileWorkouts) -> ProfileWorkoutsViewModel,
    internal val workout: @Composable (Route.ProfileWorkout) -> ProfileWorkoutViewModel,
    internal val awards: @Composable () -> AwardsViewModel,
    internal val card: @Composable () -> AwardsCardViewModel,
    internal val celebration: @Composable () -> CelebrationViewModel,
    internal val theirAwards: @Composable (Route.ProfileAwards) -> PersonAwardsViewModel,
) {
    @Inject
    constructor() :
        this(
            friends = { hiltViewModel() },
            leaderboard = { hiltViewModel() },
            profile = { route -> hiltViewModel<ProfileViewModel, ProfileViewModel.Factory> { it.create(route) } },
            workouts = { route ->
                hiltViewModel<ProfileWorkoutsViewModel, ProfileWorkoutsViewModel.Factory> { it.create(route) }
            },
            workout = { route ->
                hiltViewModel<ProfileWorkoutViewModel, ProfileWorkoutViewModel.Factory> { it.create(route) }
            },
            awards = { hiltViewModel() },
            card = { hiltViewModel() },
            celebration = { hiltViewModel() },
            theirAwards = { route ->
                hiltViewModel<PersonAwardsViewModel, PersonAwardsViewModel.Factory> { it.create(route) }
            },
        )
}

class FriendsEntries @Inject constructor(private val pages: FriendsPages) : EntryInstaller {
    override fun EntryProviderScope<Route>.install() {
        screen<Route.Leaderboard> { LeaderboardScreen(pages.leaderboard()) }
        screen<Route.Profile> { ProfileScreen(pages.profile(it)) }
        screen<Route.ProfileWorkouts> { ProfileWorkoutsScreen(pages.workouts(it)) }
        screen<Route.ProfileWorkout> { ProfileWorkoutScreen(pages.workout(it)) }
        screen<Route.ProfileAwards> { PersonAwardsScreen(pages.theirAwards(it)) }
    }

    override val sections: Map<String, @Composable () -> Unit> =
        mapOf("friends" to { FriendsScreen(pages.friends()) }, "awards" to { AwardsScreen(pages.awards()) })

    override val headers: Map<AppTab, @Composable () -> Unit> =
        mapOf(AppTab.Progress to { ProgressAwards(pages.card()) })

    override val cover: @Composable (Boolean) -> Unit = { isFree -> CelebrationCover(pages.celebration(), isFree) }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class FriendsEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: FriendsEntries): EntryInstaller

    @Binds @IntoSet abstract fun inviteBeingSent(invite: InviteBeingSent): SignOutCleaner
}
