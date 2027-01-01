package com.fernandocorreia.khepri.feature.crews.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.crews.ui.board.CrewBoardViewModel
import com.fernandocorreia.khepri.feature.crews.ui.join.JoinCrewSheet
import com.fernandocorreia.khepri.feature.crews.ui.join.JoinCrewViewModel
import com.fernandocorreia.khepri.feature.crews.ui.list.CrewsScreen
import com.fernandocorreia.khepri.feature.crews.ui.list.CrewsViewModel
import com.fernandocorreia.khepri.feature.crews.ui.space.CrewSpaceScreen
import com.fernandocorreia.khepri.feature.crews.ui.space.CrewSpaceViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** Where each screen's ViewModel comes from: Hilt in the app, by hand in the navigation test. */
class CrewsPages
internal constructor(
    internal val crews: @Composable () -> CrewsViewModel,
    internal val space: @Composable (Route.CrewSpace) -> CrewSpaceViewModel,
    internal val board: @Composable (Route.CrewSpace) -> CrewBoardViewModel,
    internal val join: @Composable (Sheet.JoinCrew) -> JoinCrewViewModel,
) {
    @Inject
    constructor() :
        this(
            crews = { hiltViewModel() },
            space = { route -> hiltViewModel<CrewSpaceViewModel, CrewSpaceViewModel.Factory> { it.create(route) } },
            board = { route -> hiltViewModel<CrewBoardViewModel, CrewBoardViewModel.Factory> { it.create(route) } },
            join = { route -> hiltViewModel<JoinCrewViewModel, JoinCrewViewModel.Factory> { it.create(route) } },
        )
}

class CrewsEntries @Inject constructor(private val pages: CrewsPages) : EntryInstaller {
    override fun EntryProviderScope<Route>.install() {
        screen<Route.CrewSpace> { CrewSpaceScreen(it.crewId, pages.space(it), pages.board(it)) }
        screen<Sheet.JoinCrew>(sheetTitle = R.string.join_a_crew) { JoinCrewSheet(pages.join(it)) }
    }

    override val sections: Map<String, @Composable () -> Unit> = mapOf("crews" to { CrewsScreen(pages.crews()) })
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class CrewsEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: CrewsEntries): EntryInstaller
}
