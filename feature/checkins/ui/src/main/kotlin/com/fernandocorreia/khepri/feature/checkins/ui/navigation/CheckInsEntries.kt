package com.fernandocorreia.khepri.feature.checkins.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.checkins.ui.today.CheckInPresentation
import com.fernandocorreia.khepri.feature.checkins.ui.today.CheckInScreen
import com.fernandocorreia.khepri.feature.checkins.ui.today.CheckInViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/**
 * Draws More › Check-ins, the section `khepri://check-ins` and a check-in nudge open, and `Sheet.CheckInFlow`, the
 * check-in over the current tab that Today opens. [model] gives each its entry's ViewModel; tests pass their own.
 */
class CheckInsEntries internal constructor(private val model: @Composable () -> CheckInViewModel) : EntryInstaller {
    @Inject constructor() : this({ hiltViewModel() })

    override fun EntryProviderScope<Route>.install() {
        screen<Sheet.CheckInFlow>(sheetTitle = R.string.check_ins) {
            CheckInScreen(CheckInPresentation.Sheet, viewModel = model())
        }
    }

    override val sections: Map<String, @Composable () -> Unit> =
        mapOf(SECTION to { CheckInScreen(CheckInPresentation.Section, viewModel = model()) })

    private companion object {
        const val SECTION = "check-ins"
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class CheckInsEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: CheckInsEntries): EntryInstaller
}
