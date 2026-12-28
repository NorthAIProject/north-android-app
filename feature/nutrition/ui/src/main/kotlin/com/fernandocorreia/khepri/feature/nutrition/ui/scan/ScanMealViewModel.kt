package com.fernandocorreia.khepri.feature.nutrition.ui.scan

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateDraft
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateReader
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateScan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LoadPlateReader
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LogPlate
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ScanPlate
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.TakePlatePhoto
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Why the last photo gave nothing to add. */
enum class ScanProblem {
    Menu,
    NoFood,
    Unreadable,
    NoCamera,
}

/** What goes on, one at a time. */
enum class ScanWork {
    Loading,
    Scanning,
    Adding,
}

/** [reader] is null while it is loaded, and after that when nobody may read photos. */
data class ScanMealUiState(
    val reader: PlateReader? = null,
    val draft: PlateDraft? = null,
    val work: ScanWork? = ScanWork.Loading,
    val problem: ScanProblem? = null,
    val error: AppError? = null,
    /** The choice between the library and the camera is open. */
    val isChoosing: Boolean = false,
) {
    val canAdd: Boolean
        get() = work == null && draft?.plate != null

    /** A plate read, or on its way, is not lost to a swipe. */
    val isHeld: Boolean
        get() = draft != null || work == ScanWork.Scanning || work == ScanWork.Adding

    /** Who reads photos was asked, and nobody does. */
    val isUnavailable: Boolean
        get() = reader == null && work != ScanWork.Loading && error == null
}

sealed interface ScanMealEvent {
    data class Choose(val open: Boolean) : ScanMealEvent

    data object PickPhoto : ScanMealEvent

    data object TakePhoto : ScanMealEvent

    data class PhotoPicked(val uri: String) : ScanMealEvent

    data class CameraClosed(val taken: Boolean) : ScanMealEvent

    data object CameraMissing : ScanMealEvent

    data class Weigh(val key: Int, val typed: String) : ScanMealEvent

    data class Remove(val key: Int) : ScanMealEvent

    data object Add : ScanMealEvent

    data object Retry : ScanMealEvent

    data object Cancel : ScanMealEvent
}

sealed interface ScanMealEffect {
    data object OpenPhotos : ScanMealEffect

    data class OpenCamera(val uri: String) : ScanMealEffect
}

/** What the sheet asks of the server and the phone. */
class ScanMealActions
@Inject
constructor(
    val reader: LoadPlateReader,
    val photo: TakePlatePhoto,
    val scan: ScanPlate,
    val log: LogPlate,
    @AccountScope val account: CoroutineScope,
)

/**
 * iOS `MealScanSheet`: a photo of a plate, what was read off it to correct, and Add. Where the camera writes is
 * remembered while it is in front, when Android is likeliest to end the process.
 */
@HiltViewModel
class ScanMealViewModel
@Inject
constructor(
    private val actions: ScanMealActions,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(ScanMealUiState())
    val state: StateFlow<ScanMealUiState> = mutable.asStateFlow()

    private val channel = Channel<ScanMealEffect>(Channel.BUFFERED)
    val effects: Flow<ScanMealEffect> = channel.receiveAsFlow()

    init {
        load()
    }

    fun onEvent(event: ScanMealEvent) {
        when (event) {
            is ScanMealEvent.Choose -> mutable.update { it.copy(isChoosing = event.open && it.work == null) }
            ScanMealEvent.PickPhoto -> {
                mutable.update { it.copy(isChoosing = false) }
                channel.trySend(ScanMealEffect.OpenPhotos)
            }
            ScanMealEvent.TakePhoto -> openCamera()
            is ScanMealEvent.PhotoPicked -> scan(event.uri)
            is ScanMealEvent.CameraClosed -> cameraClosed(event.taken)
            ScanMealEvent.CameraMissing -> {
                cameraClosed(taken = false)
                mutable.update { it.copy(problem = ScanProblem.NoCamera) }
            }
            is ScanMealEvent.Weigh -> correct { weigh(event.key, event.typed) }
            is ScanMealEvent.Remove -> correct { without(event.key) }
            ScanMealEvent.Add -> add()
            ScanMealEvent.Retry -> load()
            ScanMealEvent.Cancel -> navigator.close(Sheet.ScanMeal)
        }
    }

    private fun load() {
        mutable.update { it.copy(work = it.work ?: ScanWork.Loading, error = null) }
        viewModelScope.launch {
            val answer = actions.reader()
            mutable.update {
                val work = it.work.takeUnless { work -> work == ScanWork.Loading }
                when (answer) {
                    is Outcome.Ok -> it.copy(reader = answer.value, work = work)
                    is Outcome.Err -> it.copy(work = work, error = answer.error.shown())
                }
            }
        }
    }

    private fun correct(change: PlateDraft.() -> PlateDraft) {
        mutable.update { if (it.work == null) it.copy(draft = it.draft?.change()) else it }
    }

    private fun openCamera() {
        mutable.update { it.copy(isChoosing = false) }
        viewModelScope.launch {
            saved.remove<String>(CAPTURE)?.let { actions.photo.giveUp(it) }
            val uri = actions.photo.start()
            if (uri == null) mutable.update { it.copy(problem = ScanProblem.Unreadable) }
            else {
                saved[CAPTURE] = uri
                channel.send(ScanMealEffect.OpenCamera(uri))
            }
        }
    }

    private fun cameraClosed(taken: Boolean) {
        val uri = saved.remove<String>(CAPTURE) ?: return
        if (taken) scan(uri) else actions.account.launch { actions.photo.giveUp(uri) }
    }

    /** A photo that gives no plate leaves the one there was. */
    private fun scan(uri: String) {
        if (mutable.value.work == ScanWork.Scanning || mutable.value.work == ScanWork.Adding) return
        mutable.update { it.copy(work = ScanWork.Scanning, problem = null, error = null) }
        viewModelScope.launch {
            val answer = actions.scan(uri)
            mutable.update {
                val done = it.copy(work = null)
                when (answer) {
                    null -> done.copy(problem = ScanProblem.Unreadable)
                    is Outcome.Err -> done.copy(error = answer.error.shown())
                    is Outcome.Ok ->
                        when (val scan = answer.value) {
                            is PlateScan.Plate ->
                                done.copy(draft = PlateDraft.of(scan.estimate, UUID.randomUUID().toString()))
                            PlateScan.Menu -> done.copy(problem = ScanProblem.Menu)
                            PlateScan.NoFood -> done.copy(problem = ScanProblem.NoFood)
                        }
                }
            }
        }
    }

    private fun add() {
        val form = mutable.value
        val plate = form.draft?.plate?.takeIf { form.canAdd } ?: return
        mutable.update { it.copy(work = ScanWork.Adding, problem = null, error = null) }
        viewModelScope.launch {
            when (val answer = actions.log(plate)) {
                is Outcome.Ok -> navigator.close(Sheet.ScanMeal)
                is Outcome.Err -> mutable.update { it.copy(work = null, error = answer.error.shown()) }
            }
        }
    }

    /** The sheet went with the camera still open on a file nothing will read. */
    override fun onCleared() {
        saved.remove<String>(CAPTURE)?.let { uri -> actions.account.launch { actions.photo.giveUp(uri) } }
    }

    private companion object {
        const val CAPTURE = "scan-capture"
    }
}
