package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CheckPhotoFiles
import com.fernandocorreia.khepri.feature.progress.domain.usecase.EstimateFromPhotos
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadPhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SaveProgressCheck
import com.fernandocorreia.khepri.feature.progress.ui.check.FrameSize
import com.fernandocorreia.khepri.feature.progress.ui.check.PhotoFrames
import com.fernandocorreia.khepri.feature.progress.ui.check.ShownPhotos
import com.fernandocorreia.khepri.feature.progress.ui.page.STOP_TIMEOUT_MS
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the form asks of the server and the phone. */
class NewCheckActions
@Inject
constructor(
    val checks: LoadProgressChecks,
    val reader: LoadPhotoReader,
    val estimate: EstimateFromPhotos,
    val save: SaveProgressCheck,
    val files: CheckPhotoFiles,
)

/**
 * iOS `NewProgressCheckSheet`: photos and numbers save together, and either alone is a check. What was typed and chosen
 * comes back after process death. The days are the account's: the server refuses a date after its own today.
 */
@HiltViewModel
class NewCheckViewModel
@Inject
constructor(
    private val actions: NewCheckActions,
    frames: PhotoFrames,
    private val navigator: Navigator,
    @AccountClock private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val photos = ChosenPhotos(actions.files, frames, saved, viewModelScope)
    private val last = ShownPhotos(frames, FrameSize.Form, viewModelScope)
    private val own = MutableStateFlow(NewCheckUiState(LocalDate.now(clock), saved.draft()))
    val state: StateFlow<NewCheckUiState> =
        combine(own, photos.chosen, last.photos) { own, chosen, last ->
                own.copy(today = LocalDate.now(clock), chosen = chosen, lastFrames = last)
            }
            .onStart { launchLoad() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    private val channel = Channel<NewCheckEffect>(Channel.BUFFERED)
    val effects: Flow<NewCheckEffect> = channel.receiveAsFlow()

    fun onEvent(event: NewCheckEvent) {
        if (own.value.work == FormWork.Saving) return
        when (event) {
            is NewCheckEvent.Show -> own.update { it.copy(overlay = event.overlay) }
            is NewCheckEvent.PickPhoto,
            is NewCheckEvent.TakePhoto,
            is NewCheckEvent.RemovePhoto -> choose(event)
            is NewCheckEvent.PhotoPicked -> photos.picked(event.uri)
            is NewCheckEvent.CameraClosed -> photos.cameraClosed(event.taken)
            NewCheckEvent.CameraMissing -> photos.cameraMissing()
            // Today is left for the server to say.
            is NewCheckEvent.Date -> edit { copy(measuredOn = event.date.takeIf { it != LocalDate.now(clock) }) }
            is NewCheckEvent.Type -> edit { with(event.measure, event.text) }
            is NewCheckEvent.Estimate -> estimate(event.decimalMark)
            NewCheckEvent.Save -> save()
            NewCheckEvent.Cancel -> navigator.close(Sheet.NewProgressCheck)
        }
    }

    /** The last photos to stand beside, and who could read the new ones. The form does without either. */
    private fun launchLoad() {
        viewModelScope.launch {
            val answer = actions.checks()
            if (answer is Outcome.Ok) {
                val photos = answer.value.lastPhotos
                own.update { it.copy(last = photos) }
                last.ask(photos.values)
            }
        }
        viewModelScope.launch {
            val answer = actions.reader()
            if (answer is Outcome.Ok) own.update { it.copy(reader = answer.value) }
        }
    }

    private fun choose(event: NewCheckEvent) {
        own.update { it.copy(overlay = null) }
        // A photo an estimate is reading stays.
        if (own.value.work != null) return
        when (event) {
            is NewCheckEvent.PickPhoto -> {
                photos.expect(event.pose)
                channel.trySend(NewCheckEffect.OpenPhotos)
            }
            is NewCheckEvent.TakePhoto ->
                viewModelScope.launch {
                    photos.startCapture(event.pose)?.let { channel.send(NewCheckEffect.OpenCamera(it)) }
                }
            is NewCheckEvent.RemovePhoto -> photos.remove(event.pose)
            else -> Unit
        }
    }

    private fun edit(change: CheckDraft.() -> CheckDraft) {
        own.update { it.copy(draft = it.draft.change(), overlay = null) }
        saved.keep(own.value.draft)
    }

    private fun estimate(decimalMark: Char) {
        val form = own.value.copy(chosen = photos.chosen.value)
        if (!form.canEstimate) return
        own.update { it.copy(work = FormWork.Estimating, estimate = null, estimateError = null) }
        viewModelScope.launch {
            when (val answer = actions.estimate(form.chosen.files)) {
                is Outcome.Ok -> {
                    val applied = own.value.draft.apply(answer.value, decimalMark)
                    edit { applied.draft }
                    own.update { it.copy(work = null, estimate = applied) }
                }
                is Outcome.Err -> own.update { it.copy(work = null, estimateError = answer.error.shown()) }
            }
        }
    }

    private fun save() {
        val form = own.value.copy(chosen = photos.chosen.value)
        if (!form.save.canSave) return
        own.update { it.copy(work = FormWork.Saving, error = null) }
        viewModelScope.launch {
            when (val answer = actions.save(form.draft, form.chosen.files)) {
                is Outcome.Ok -> navigator.close(Sheet.NewProgressCheck)
                is Outcome.Err -> own.update { it.copy(work = null, error = answer.error.shown()) }
            }
        }
    }

    /** A save goes on without the form, and lets the photos go itself. */
    override fun onCleared() {
        if (own.value.work != FormWork.Saving) photos.letGo()
    }
}
