package com.fernandocorreia.khepri.core.ui.capture

import com.fernandocorreia.khepri.core.common.CaptureGateway
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.CaptureItem
import com.fernandocorreia.khepri.core.model.CaptureOutcome
import com.fernandocorreia.khepri.core.model.CaptureReading
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.shown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A sentence on its way to being logged. [chosen] are places in the reading rather than items, because two identical
 * readings ("250 ml", "250 ml") are two drinks.
 */
public data class CaptureUiState(
    public val text: String = "",
    public val reading: CaptureReading? = null,
    public val chosen: Set<Int> = emptySet(),
    public val step: CaptureStep? = null,
    public val error: AppError? = null,
    /** What the last log saved. */
    public val result: CaptureOutcome? = null,
) {
    public val items: List<CaptureItem>
        get() = reading?.items.orEmpty()

    public val canReview: Boolean
        get() = step == null && text.isNotBlank()

    public val canLog: Boolean
        get() = step == null && chosen.isNotEmpty()

    public fun canChoose(row: Int): Boolean = step == null && row in items.indices && items[row].problem == null
}

/** What the server is busy with. */
public enum class CaptureStep {
    Reading,
    Logging,
}

public sealed interface CaptureEvent {
    public data class Text(public val text: String) : CaptureEvent

    /** Has the sentence read, or read again. */
    public data object Review : CaptureEvent

    /** Keeps or drops one of the items read. */
    public data class Choose(public val row: Int, public val on: Boolean) : CaptureEvent

    /** Saves the chosen items. Ignored while they are being saved, so a double tap logs once. */
    public data object Log : CaptureEvent
}

/**
 * iOS `CaptureDraft`: the sentence, what the model read in it, and what the person kept of that. Everything that can be
 * saved starts chosen, as the reading is mostly right; an item with a problem never is. A screen's ViewModel holds one
 * on its [scope]. [onLogged] hears what was saved, when anything was.
 */
public class CaptureDraft(
    private val gateway: CaptureGateway,
    private val scope: CoroutineScope,
    typed: String = "",
    private val onLogged: (CaptureOutcome) -> Unit,
) {
    private val mutable = MutableStateFlow(CaptureUiState(typed))
    public val state: StateFlow<CaptureUiState> = mutable.asStateFlow()

    public fun onEvent(event: CaptureEvent) {
        if (mutable.value.step != null) return
        when (event) {
            is CaptureEvent.Text -> mutable.update { it.copy(text = event.text) }
            CaptureEvent.Review -> review()
            is CaptureEvent.Choose -> choose(event.row, event.on)
            CaptureEvent.Log -> log()
        }
    }

    private fun choose(row: Int, on: Boolean) {
        mutable.update {
            when {
                !it.canChoose(row) -> it
                on -> it.copy(chosen = it.chosen + row)
                else -> it.copy(chosen = it.chosen - row)
            }
        }
    }

    /** A reading that fails leaves the one before it. */
    private fun review() {
        val asked = mutable.value
        if (!asked.canReview) return
        mutable.value = asked.copy(step = CaptureStep.Reading, error = null, result = null)
        scope.launch {
            val answer = gateway.parse(asked.text.trim())
            mutable.update {
                when (answer) {
                    is Outcome.Ok -> it.copy(reading = answer.value, chosen = answer.value.writable(), step = null)
                    is Outcome.Err -> it.copy(step = null, error = answer.error.shown())
                }
            }
        }
    }

    /** Starts over for the next sentence once something was saved; with nothing saved, all of it stays to try again. */
    private fun log() {
        val asked = mutable.value
        val reading = asked.reading
        if (reading == null || !asked.canLog) return
        mutable.value = asked.copy(step = CaptureStep.Logging, error = null)
        scope.launch {
            when (val answer = gateway.commit(reading, asked.chosen.sorted())) {
                is Outcome.Ok -> {
                    val isSaved = answer.value.written > 0
                    mutable.update {
                        (if (isSaved) CaptureUiState() else it.copy(step = null)).copy(result = answer.value)
                    }
                    if (isSaved) onLogged(answer.value)
                }
                is Outcome.Err -> mutable.update { it.copy(step = null, error = answer.error.shown()) }
            }
        }
    }

    private fun CaptureReading.writable(): Set<Int> = items.indices.filter { items[it].problem == null }.toSet()
}
