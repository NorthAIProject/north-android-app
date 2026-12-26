package com.fernandocorreia.khepri.feature.friends.ui.friends

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.shown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A line of text being sent. [typed] is null until something is typed. */
data class LineForm(val typed: String? = null, val sending: Boolean = false, val error: AppError? = null)

/**
 * One field and its button. What is typed survives process death under [key] and is cleared once it is sent, unless it
 * changed meanwhile.
 */
internal class LineSender(
    private val scope: CoroutineScope,
    private val saved: SavedStateHandle,
    private val key: String,
    private val deliver: suspend (String) -> Outcome<Unit>,
) {
    private val form = MutableStateFlow(LineForm(saved[key]))
    val state: StateFlow<LineForm> = form.asStateFlow()

    fun type(text: String?) {
        saved[key] = text
        form.update { LineForm(text, sending = it.sending) }
    }

    fun send() {
        val typed = form.value.typed ?: return
        if (form.value.sending) return
        form.update { it.copy(sending = true, error = null) }
        scope.launch {
            val answer = deliver(typed)
            if (answer is Outcome.Ok && form.value.typed == typed) type(null)
            form.update { it.copy(sending = false, error = (answer as? Outcome.Err)?.error?.shown()?.named()) }
        }
    }
}

/** Why the server refused a handle is in the field's own message; the general one only says that it did. */
private fun AppError.named(): AppError =
    (this as? AppError.FieldValidation)?.fields?.get("handle")?.takeIf(String::isNotBlank)?.let { copy(message = it) }
        ?: this
