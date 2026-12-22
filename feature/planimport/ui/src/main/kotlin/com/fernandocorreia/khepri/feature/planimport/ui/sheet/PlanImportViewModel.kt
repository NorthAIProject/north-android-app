package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.planimport.domain.model.FoundPlan
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealSave
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanReading
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanSource
import com.fernandocorreia.khepri.feature.planimport.domain.model.edited
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.PreviewMealPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.ReadPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.SaveMealPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.SaveWorkoutPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.TakePlanPhoto
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the sheet asks of the server and the phone. */
class PlanImportActions
@Inject
constructor(
    internal val read: ReadPlan,
    internal val photo: TakePlanPhoto,
    internal val saveWorkout: SaveWorkoutPlan,
    internal val previewMeal: PreviewMealPlan,
    internal val saveMeal: SaveMealPlan,
)

/**
 * iOS `PlanImportSheet`, `WorkoutImportSheet` and `MealImportSheet`: pick a file, check each plan it held, save. The
 * drafts live only here, so closing drops them; after process death the sheet starts over, as iOS does. Only a photo
 * being taken is remembered, since the camera app is when Android is likeliest to end the process.
 */
@HiltViewModel(assistedFactory = PlanImportViewModel.Factory::class)
class PlanImportViewModel
@AssistedInject
constructor(
    @Assisted private val route: Sheet.PlanImport,
    private val actions: PlanImportActions,
    private val navigator: Navigator,
    saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(PlanImportUiState())
    val state: StateFlow<PlanImportUiState> = mutable.asStateFlow()

    private val channel = Channel<PlanImportEffect>(Channel.BUFFERED)
    val effects: Flow<PlanImportEffect> = channel.receiveAsFlow()

    /** Read and still to be reviewed, the one on screen first. */
    private var waiting: List<FoundPlan> = emptyList()
    private var unread: String? = null
    private val capture = PendingCapture(actions.photo, saved)
    private val totals =
        MealTotals(
            viewModelScope,
            actions.previewMeal,
            draft = { (mutable.value.page as? ImportPage.Meal)?.draft },
            onTotals = { draft, reason ->
                onPage<ImportPage.Meal> { ImportPage.Meal(draft) }
                mutable.update { it.copy(problem = reason) }
            },
            onFailed = ::fail,
        )

    fun onEvent(event: PlanImportEvent) {
        when (event) {
            is PlanImportEvent.Picked -> read(event.source)
            PlanImportEvent.TakePhoto -> openCamera()
            is PlanImportEvent.CameraClosed -> cameraClosed(event.taken)
            PlanImportEvent.CameraMissing -> {
                cameraClosed(taken = false)
                mutable.update { it.copy(problem = ImportProblem.NoCamera) }
            }
            is PlanImportEvent.EditWorkout ->
                onPage<ImportPage.Workout> { ImportPage.Workout(it.draft.edited(event.edit)) }
            is PlanImportEvent.EditMeal -> {
                onPage<ImportPage.Meal> { ImportPage.Meal(it.draft.edited(event.edit)) }
                totals.edited(event.edit)
            }
            PlanImportEvent.NumberLeft -> totals.numberLeft()
            PlanImportEvent.Save -> save(confirmOverage = false)
            PlanImportEvent.SaveAnyway -> save(confirmOverage = true)
            PlanImportEvent.CloseOverage -> mutable.update { it.copy(overage = null) }
            PlanImportEvent.Close -> if (mutable.value.busy == null) next()
            PlanImportEvent.Back -> back()
            PlanImportEvent.KeepChecking -> mutable.update { it.copy(confirmsDiscard = false) }
            PlanImportEvent.Discard -> navigator.close(route)
        }
    }

    private fun openCamera() {
        viewModelScope.launch {
            val uri = capture.start()
            if (uri == null) fail(ImportProblem.UnreadablePhoto) else channel.send(PlanImportEffect.OpenCamera(uri))
        }
    }

    private fun cameraClosed(taken: Boolean) {
        if (taken) capture.take()?.let { read(PlanSource(it, PlanSource.Kind.Capture)) }
        else viewModelScope.launch { capture.giveUp() }
    }

    private fun read(source: PlanSource) {
        if (mutable.value.isHeld) return
        mutable.update { it.copy(busy = ImportBusy.Reading) }
        viewModelScope.launch {
            val reading = actions.read(source, route.expecting)
            mutable.update { it.copy(busy = null) }
            when (reading) {
                is PlanReading.Found -> {
                    unread = reading.drafts.unread
                    waiting = reading.drafts.plans(route.expecting)
                    review()
                }
                is PlanReading.Unreadable ->
                    fail(if (reading.photo) ImportProblem.UnreadablePhoto else ImportProblem.UnreadableFile)
                PlanReading.TooLarge -> fail(ImportProblem.TooLarge)
                is PlanReading.Failed -> fail(ImportProblem.Failed(reading.error))
            }
        }
    }

    private fun fail(problem: ImportProblem) {
        // The account signed out under it: the screen is going away.
        if ((problem as? ImportProblem.Failed)?.error == AppError.SignedOut) return
        mutable.update { it.copy(problem = problem) }
    }

    /** Shows the first plan waiting, or closes when there is none left. */
    private fun review() {
        totals.cancel()
        val plan = waiting.firstOrNull() ?: return navigator.close(route)
        val found =
            when {
                waiting.size > 1 -> ImportNote.TwoPlans
                plan.kind != route.expecting -> ImportNote.OtherKind(plan.kind)
                else -> null
            }
        mutable.value =
            PlanImportUiState(
                page =
                    when (plan) {
                        is FoundPlan.Workout -> ImportPage.Workout(plan.draft)
                        is FoundPlan.Meal -> ImportPage.Meal(plan.draft)
                    },
                notes = listOfNotNull(found, unread?.let(ImportNote::Unread)),
                isLast = waiting.size == 1,
            )
    }

    /** The plan in hand was saved or passed over: on to the next, if any. */
    private fun next() {
        waiting = waiting.drop(1)
        review()
    }

    private fun back() {
        val now = mutable.value
        when {
            now.busy != null -> Unit
            now.page == ImportPage.Start -> navigator.close(route)
            else -> mutable.update { it.copy(confirmsDiscard = true) }
        }
    }

    private inline fun <reified T : ImportPage> onPage(change: (T) -> ImportPage) {
        mutable.update { now -> (now.page as? T)?.let { now.copy(page = change(it)) } ?: now }
    }

    private fun save(confirmOverage: Boolean) {
        val now = mutable.value
        if (!now.canSave) return
        totals.cancel()
        mutable.update { it.copy(busy = ImportBusy.Saving, overage = null) }
        viewModelScope.launch {
            when (val page = now.page) {
                ImportPage.Start -> Unit
                is ImportPage.Workout -> {
                    val outcome = actions.saveWorkout(page.draft, route.expecting)
                    mutable.update { it.copy(busy = null) }
                    if (outcome is Outcome.Err) fail(ImportProblem.Failed(outcome.error)) else next()
                }
                is ImportPage.Meal -> {
                    val outcome = actions.saveMeal(page.draft, confirmOverage, route.expecting)
                    mutable.update { it.copy(busy = null) }
                    mealSaved(outcome)
                }
            }
        }
    }

    private fun mealSaved(outcome: Outcome<MealSave>) {
        when (outcome) {
            is Outcome.Err -> {
                val problem = ImportProblem.Failed(outcome.error)
                fail(problem)
                if (outcome.error != AppError.SignedOut) totals.ask(reason = problem)
            }
            is Outcome.Ok ->
                when (val save = outcome.value) {
                    MealSave.Saved -> next()
                    is MealSave.Over -> {
                        mutable.update { it.copy(overage = save.overage) }
                        totals.ask()
                    }
                    is MealSave.Refused -> {
                        onPage<ImportPage.Meal> { ImportPage.Meal(save.draft.keepingIds(it.draft)) }
                        fail(ImportProblem.Failed(save.error))
                    }
                }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.PlanImport): PlanImportViewModel
    }
}
