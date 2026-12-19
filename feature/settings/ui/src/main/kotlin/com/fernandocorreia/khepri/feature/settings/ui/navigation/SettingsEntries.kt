package com.fernandocorreia.khepri.feature.settings.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.feature.settings.ui.more.MoreScreen
import com.fernandocorreia.khepri.feature.settings.ui.settings.SettingsScreen
import com.fernandocorreia.khepri.feature.settings.ui.settings.SettingsViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/**
 * Draws the More tab's root and Settings, pushed on More (`Route.Settings`). The sections More lists are drawn by their
 * own features. [settings] gives Settings' entry its ViewModel; tests pass their own.
 */
class SettingsEntries
internal constructor(private val navigator: Navigator, private val settings: @Composable () -> SettingsViewModel) :
    EntryInstaller {
    @Inject constructor(navigator: Navigator) : this(navigator, { hiltViewModel() })

    override val roots: Map<AppTab, @Composable () -> Unit> =
        mapOf(AppTab.More to { MoreScreen(onOpen = navigator::open) })

    override fun EntryProviderScope<Route>.install() {
        screen<Route.Settings> {
            SettingsScreen(
                onOpen = navigator::push,
                onBack = navigator::pop,
                // iOS closes its Settings sheet: here, back to More's root, under the tour.
                onShowMeAround = navigator::popToRoot,
                viewModel = settings(),
            )
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class SettingsEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: SettingsEntries): EntryInstaller
}
