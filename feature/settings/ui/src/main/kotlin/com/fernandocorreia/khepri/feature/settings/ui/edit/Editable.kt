package com.fernandocorreia.khepri.feature.settings.ui.edit

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome

/**
 * One settings card being edited (iOS `Editable`): the person's copy in [value], the server's in [saved], and the last
 * [error]. A page loads the card, edits its own copy, sends it back and shows what the server stored, or why not.
 *
 * It is `Loadable` and `ActionState` in one because the two move together here: a save replaces what was loaded, a
 * refused save keeps the edit, and a failed reload keeps what is shown.
 */
data class Editable<T>(
    val value: T? = null,
    val saved: T? = null,
    val error: AppError? = null,
    val saving: Boolean = false,
) {
    /** Something to save: the edit differs from what the server has. */
    val hasChanges: Boolean
        get() = value != null && value != saved

    /**
     * A load's answer. A failed reload keeps what is shown and says nothing, unless [announce] (a reload after a change
     * made elsewhere, whose answer the page would otherwise miss); an empty card always fails.
     */
    fun loaded(outcome: Outcome<T>, announce: Boolean = false): Editable<T> =
        when (outcome) {
            is Outcome.Ok -> copy(value = outcome.value, saved = outcome.value, error = null)
            is Outcome.Err -> if (value == null || announce) copy(error = outcome.error) else this
        }

    /** The person's change, before anything loaded a no-op. */
    fun edit(change: (T) -> T): Editable<T> = value?.let { copy(value = change(it)) } ?: this

    /** A save starting: the last reason goes, so the same refusal again is shown and announced again. */
    fun sending(): Editable<T> = copy(saving = true, error = null)

    /**
     * A save's answer for what was [sent]: the server's copy, unless the person changed it while the save ran (then the
     * newer edit stays, still to save); or the edit kept with the reason.
     */
    fun saved(outcome: Outcome<T>, sent: T? = value): Editable<T> =
        when (outcome) {
            is Outcome.Ok ->
                copy(
                    value = if (value == sent) outcome.value else value,
                    saved = outcome.value,
                    error = null,
                    saving = false,
                )
            is Outcome.Err -> copy(error = outcome.error, saving = false)
        }
}
