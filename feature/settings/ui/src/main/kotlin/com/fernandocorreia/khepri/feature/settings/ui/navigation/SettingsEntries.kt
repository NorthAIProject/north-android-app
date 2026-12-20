package com.fernandocorreia.khepri.feature.settings.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.SettingsPageId
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.settings.ui.account.AccountPage
import com.fernandocorreia.khepri.feature.settings.ui.acknowledgements.AcknowledgementsPage
import com.fernandocorreia.khepri.feature.settings.ui.ai.AiKeySheet
import com.fernandocorreia.khepri.feature.settings.ui.ai.AiProviderPage
import com.fernandocorreia.khepri.feature.settings.ui.coaching.CoachingStylePage
import com.fernandocorreia.khepri.feature.settings.ui.delete.DeleteAccountSheet
import com.fernandocorreia.khepri.feature.settings.ui.diets.DietsPage
import com.fernandocorreia.khepri.feature.settings.ui.more.MoreScreen
import com.fernandocorreia.khepri.feature.settings.ui.notifications.NotificationsPage
import com.fernandocorreia.khepri.feature.settings.ui.settings.SettingsScreen
import com.fernandocorreia.khepri.feature.settings.ui.settings.SettingsViewModel
import com.fernandocorreia.khepri.feature.settings.ui.units.UnitsPage
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/**
 * Draws the More tab's root, Settings, pushed on More (`Route.Settings`), Settings' own pages, its Delete Account sheet
 * and the AI key sheet. The sections More lists are drawn by their own features. [settings] gives Settings' entry its
 * ViewModel; tests pass their own.
 */
class SettingsEntries
internal constructor(private val navigator: Navigator, private val settings: @Composable () -> SettingsViewModel) :
    EntryInstaller {
    @Inject constructor(navigator: Navigator) : this(navigator, { hiltViewModel() })

    override val roots: Map<AppTab, @Composable () -> Unit> =
        mapOf(AppTab.More to { MoreScreen(onOpen = navigator::open) })

    /** The pages built so far; the rest land on the placeholder through `TabHost`. */
    override val settingsPages: Map<SettingsPageId, @Composable () -> Unit> =
        mapOf(
            SettingsPageId.Account to
                {
                    AccountPage(
                        onOpenCoachingStyle = { navigator.push(Route.SettingsPage(SettingsPageId.CoachingStyle)) },
                        onBack = navigator::pop,
                    )
                },
            SettingsPageId.CoachingStyle to { CoachingStylePage(onBack = navigator::pop) },
            SettingsPageId.AiProvider to { AiProviderPage(onBack = navigator::pop) },
            SettingsPageId.Notifications to { NotificationsPage(onBack = navigator::pop) },
            SettingsPageId.Units to { UnitsPage(onBack = navigator::pop) },
            SettingsPageId.Diets to { DietsPage(onBack = navigator::pop) },
            SettingsPageId.Acknowledgements to { AcknowledgementsPage(onBack = navigator::pop) },
        )

    override fun EntryProviderScope<Route>.install() {
        screen<Route.Settings> {
            SettingsScreen(onOpen = navigator::push, onBack = navigator::pop, viewModel = settings())
        }
        screen<Sheet.DeleteAccount>(sheetTitle = R.string.delete_account) { DeleteAccountSheet() }
        screen<Sheet.AiKey>(sheetTitle = R.string.your_key) { AiKeySheet() }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class SettingsEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: SettingsEntries): EntryInstaller
}
