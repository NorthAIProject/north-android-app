package com.fernandocorreia.khepri.feature.workout.ui.navigation

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.workout.domain.session.RestAlerts
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutPresence
import com.fernandocorreia.khepri.feature.workout.ui.entry.SetEntryScreen
import com.fernandocorreia.khepri.feature.workout.ui.entry.SetEntryViewModel
import com.fernandocorreia.khepri.feature.workout.ui.outside.RestAlarm
import com.fernandocorreia.khepri.feature.workout.ui.outside.ServicePresence
import com.fernandocorreia.khepri.feature.workout.ui.session.WorkoutScreen
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** Draws the workout under way and the sheet each of its sets is entered in. */
class WorkoutEntries @Inject constructor() : EntryInstaller {
    override fun EntryProviderScope<Route>.install() {
        screen<Route.Workout> { WorkoutScreen(hiltViewModel()) }
        screen<Sheet.SetEntry>(sheetTitle = R.string.log_set) { route ->
            SetEntryScreen(hiltViewModel<SetEntryViewModel, SetEntryViewModel.Factory> { it.create(route) })
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class WorkoutEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: WorkoutEntries): EntryInstaller

    @Binds abstract fun presence(presence: ServicePresence): WorkoutPresence

    @Binds abstract fun alerts(alarm: RestAlarm): RestAlerts
}
