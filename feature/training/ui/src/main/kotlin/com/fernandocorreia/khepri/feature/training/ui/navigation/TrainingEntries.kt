package com.fernandocorreia.khepri.feature.training.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.training.ui.activity.HistoryScreen
import com.fernandocorreia.khepri.feature.training.ui.activity.LogActivityScreen
import com.fernandocorreia.khepri.feature.training.ui.day.DayScreen
import com.fernandocorreia.khepri.feature.training.ui.day.DayTarget
import com.fernandocorreia.khepri.feature.training.ui.day.DayViewModel
import com.fernandocorreia.khepri.feature.training.ui.exercise.ExerciseScreen
import com.fernandocorreia.khepri.feature.training.ui.exercise.ExerciseViewModel
import com.fernandocorreia.khepri.feature.training.ui.intake.IntakeScreen
import com.fernandocorreia.khepri.feature.training.ui.library.LibraryScreen
import com.fernandocorreia.khepri.feature.training.ui.library.LibraryTarget
import com.fernandocorreia.khepri.feature.training.ui.library.LibraryViewModel
import com.fernandocorreia.khepri.feature.training.ui.markdone.MarkDoneScreen
import com.fernandocorreia.khepri.feature.training.ui.markdone.MarkDoneViewModel
import com.fernandocorreia.khepri.feature.training.ui.muscles.MusclesScreen
import com.fernandocorreia.khepri.feature.training.ui.picker.PickerScreen
import com.fernandocorreia.khepri.feature.training.ui.picker.PickerViewModel
import com.fernandocorreia.khepri.feature.training.ui.prescription.PrescriptionScreen
import com.fernandocorreia.khepri.feature.training.ui.prescription.PrescriptionViewModel
import com.fernandocorreia.khepri.feature.training.ui.root.TrainingScreen
import com.fernandocorreia.khepri.feature.training.ui.week.WeekEditorScreen
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** Draws the Training tab, its days and their sheets, and the exercise sheet any feature opens. */
class TrainingEntries @Inject constructor() : EntryInstaller {
    override val roots: Map<AppTab, @Composable () -> Unit> =
        mapOf(AppTab.Training to { TrainingScreen(hiltViewModel()) })

    override fun EntryProviderScope<Route>.install() {
        screen<Route.TrainingDay> { DayScreen(dayViewModel(DayTarget(it))) }
        screen<Route.PlanSession> { DayScreen(dayViewModel(DayTarget(it))) }
        screen<Route.ExerciseLibrary> { LibraryScreen(libraryViewModel(LibraryTarget(it))) }
        screen<Route.Muscles> { MusclesScreen(hiltViewModel()) }
        screen<Route.ActivityHistory> { HistoryScreen(hiltViewModel()) }
        screen<Sheet.Muscle>(sheetTitle = R.string.library) { LibraryScreen(libraryViewModel(LibraryTarget(it))) }
        screen<Sheet.LogActivity>(sheetTitle = R.string.log_activity) { LogActivityScreen(hiltViewModel()) }
        screen<Sheet.ExercisePicker>(sheetTitle = R.string.exercises) { route ->
            PickerScreen(hiltViewModel<PickerViewModel, PickerViewModel.Factory> { it.create(route) })
        }
        screen<Sheet.Prescription>(sheetTitle = R.string.change_sets_reps) { route ->
            PrescriptionScreen(hiltViewModel<PrescriptionViewModel, PrescriptionViewModel.Factory> { it.create(route) })
        }
        screen<Sheet.MarkDone>(sheetTitle = R.string.mark_as_done) { route ->
            MarkDoneScreen(hiltViewModel<MarkDoneViewModel, MarkDoneViewModel.Factory> { it.create(route) })
        }
        screen<Sheet.NewPlan>(sheetTitle = R.string.new_plan) { IntakeScreen(hiltViewModel()) }
        screen<Sheet.WeekEditor>(sheetTitle = R.string.change_this_week) { WeekEditorScreen(hiltViewModel()) }
        screen<Sheet.Exercise>(sheetTitle = R.string.exercise) { route ->
            ExerciseScreen(hiltViewModel<ExerciseViewModel, ExerciseViewModel.Factory> { it.create(route) })
        }
    }
}

@Composable
private fun dayViewModel(target: DayTarget): DayViewModel =
    hiltViewModel<DayViewModel, DayViewModel.Factory> { it.create(target) }

@Composable
private fun libraryViewModel(target: LibraryTarget): LibraryViewModel =
    hiltViewModel<LibraryViewModel, LibraryViewModel.Factory> { it.create(target) }

@Module
@InstallIn(SingletonComponent::class)
internal abstract class TrainingEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: TrainingEntries): EntryInstaller
}
