package com.fernandocorreia.khepri.feature.planimport.ui.sheet

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanReading
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanSource
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.ReadPlan
import com.fernandocorreia.khepri.feature.planimport.domain.usecase.TakePlanPhoto
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** What the sheet asks of the server and the phone. */
class PlanImportActions
@Inject
constructor(internal val read: ReadPlan, internal val photo: TakePlanPhoto, internal val review: PlanReviewActions)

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
    private val review = PlanReview(viewModelScope, actions.review, route.expecting) { navigator.close(route) }
    val state: StateFlow<PlanImportUiState> = review.state

    private val channel = Channel<PlanImportEffect>(Channel.BUFFERED)
    val effects: Flow<PlanImportEffect> = channel.receiveAsFlow()

    private val capture = PendingCapture(actions.photo, saved)

    fun onEvent(event: PlanImportEvent) {
        when (event) {
            is PlanImportEvent.Picked -> read(event.source)
            PlanImportEvent.TakePhoto -> openCamera()
            is PlanImportEvent.CameraClosed -> cameraClosed(event.taken)
            PlanImportEvent.CameraMissing -> {
                cameraClosed(taken = false)
                review.fail(ImportProblem.NoCamera)
            }
            is PlanReviewEvent -> review.onEvent(event)
        }
    }

    private fun openCamera() {
        viewModelScope.launch {
            val uri = capture.start()
            if (uri == null) review.fail(ImportProblem.UnreadablePhoto)
            else channel.send(PlanImportEffect.OpenCamera(uri))
        }
    }

    private fun cameraClosed(taken: Boolean) {
        if (taken) capture.take()?.let { read(PlanSource(it, PlanSource.Kind.Capture)) }
        else viewModelScope.launch { capture.giveUp() }
    }

    private fun read(source: PlanSource) {
        if (state.value.isHeld) return
        review.busy(ImportBusy.Reading)
        viewModelScope.launch {
            val reading = actions.read(source, route.expecting)
            review.busy(null)
            when (reading) {
                is PlanReading.Found -> review.open(reading.drafts)
                is PlanReading.Unreadable ->
                    review.fail(if (reading.photo) ImportProblem.UnreadablePhoto else ImportProblem.UnreadableFile)
                PlanReading.TooLarge -> review.fail(ImportProblem.TooLarge)
                is PlanReading.Failed -> review.fail(ImportProblem.Failed(reading.error))
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: Sheet.PlanImport): PlanImportViewModel
    }
}
