package com.fernandocorreia.khepri.feature.wellbeing.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.wellbeing.ui.care.CareScreen
import com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets.HabitScreen
import com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets.ReminderScreen
import com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets.SleepScreen
import com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets.SleepViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** Draws More › Care and the sheets it opens. */
class WellbeingEntries @Inject constructor() : EntryInstaller {
    override fun EntryProviderScope<Route>.install() {
        screen<Sheet.LogSleep>(sheetTitle = R.string.last_night) { route ->
            SleepScreen(hiltViewModel<SleepViewModel, SleepViewModel.Factory> { it.create(route) })
        }
        screen<Sheet.NewHabit>(sheetTitle = R.string.new_habit) { HabitScreen(hiltViewModel()) }
        screen<Sheet.NewReminder>(sheetTitle = R.string.new_reminder) { ReminderScreen(hiltViewModel()) }
    }

    override val sections: Map<String, @Composable () -> Unit> = mapOf(CARE to { CareScreen(hiltViewModel()) })

    private companion object {
        const val CARE = "care"
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class WellbeingEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: WellbeingEntries): EntryInstaller
}
