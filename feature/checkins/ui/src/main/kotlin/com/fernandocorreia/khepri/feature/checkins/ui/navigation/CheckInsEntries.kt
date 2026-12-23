package com.fernandocorreia.khepri.feature.checkins.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.checkins.ui.earlier.EditCheckInScreen
import com.fernandocorreia.khepri.feature.checkins.ui.earlier.EditCheckInViewModel
import com.fernandocorreia.khepri.feature.checkins.ui.inbox.InboxScreen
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
 * check-in over the current tab that Today opens; [model] gives each its entry's ViewModel, and tests pass their own.
 * Also an earlier day's sheet, and More › Inbox.
 */
class CheckInsEntries internal constructor(private val model: @Composable () -> CheckInViewModel) : EntryInstaller {
    @Inject constructor() : this({ hiltViewModel() })

    override fun EntryProviderScope<Route>.install() {
        screen<Sheet.CheckInFlow>(sheetTitle = R.string.check_ins) {
            CheckInScreen(CheckInPresentation.Sheet, viewModel = model())
        }
        screen<Sheet.EditCheckIn>(sheetTitle = R.string.edit_check_in) { route ->
            EditCheckInScreen(hiltViewModel<EditCheckInViewModel, EditCheckInViewModel.Factory> { it.create(route) })
        }
    }

    override val sections: Map<String, @Composable () -> Unit> =
        mapOf(
            SECTION to { CheckInScreen(CheckInPresentation.Section, viewModel = model()) },
            INBOX to { InboxScreen(hiltViewModel()) },
        )

    private companion object {
        const val SECTION = "check-ins"
        const val INBOX = "inbox"
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class CheckInsEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: CheckInsEntries): EntryInstaller
}
