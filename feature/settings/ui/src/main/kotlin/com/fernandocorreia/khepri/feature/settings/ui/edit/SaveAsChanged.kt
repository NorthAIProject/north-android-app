package com.fernandocorreia.khepri.feature.settings.ui.edit

import com.fernandocorreia.khepri.core.model.Outcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A card that saves as it changes (Units, each diet), with no Save button. A change shows at once; one save runs at a
 * time and sends the latest copy, so two quick changes are never sent out of order or lost (iOS builds each save from a
 * copy the previous one has not updated yet). A refused save puts back what the server has, with the reason.
 */
internal class SaveAsChanged<T>(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<Editable<T>>,
    private val send: suspend (T) -> Outcome<T>,
) {
    private var running: Job? = null
    private var again = false

    fun change(change: (T) -> T) {
        if (state.value.value == null) return
        state.update { it.edit(change).copy(error = null) }
        if (running?.isActive == true) {
            again = true
            return
        }
        running = scope.launch {
            do {
                again = false
                val draft = state.value.value ?: return@launch
                state.update { it.sending() }
                when (val outcome = send(draft)) {
                    is Outcome.Ok ->
                        state.update {
                            // A newer change waits to be sent: keep showing it.
                            if (again) it.copy(saved = outcome.value, saving = false) else it.saved(outcome)
                        }
                    is Outcome.Err -> {
                        again = false
                        state.update { it.saved(outcome).copy(value = it.saved) }
                    }
                }
            } while (again)
        }
    }
}
