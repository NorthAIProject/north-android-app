package com.fernandocorreia.khepri.feature.crews.ui.space

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewSpace
import com.fernandocorreia.khepri.feature.crews.domain.model.NotifyLevel
import com.fernandocorreia.khepri.feature.crews.domain.usecase.SetCrewNotify
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What a crew may notify you about, before it is saved. */
data class NotifyForm(
    val level: NotifyLevel,
    val mute: Mute,
    val mutes: List<Mute>,
    val isSaving: Boolean = false,
    val error: AppError? = null,
)

/** The form over the page; null while it is closed. */
internal class NotifySettings(
    private val crewId: String,
    private val setNotify: SetCrewNotify,
    private val clock: Clock,
) {
    private val mutable = MutableStateFlow<NotifyForm?>(null)
    val form: StateFlow<NotifyForm?> = mutable.asStateFlow()

    fun open(space: CrewSpace) {
        val now = clock.instant()
        mutable.value =
            NotifyForm(space.notify, Mute.initial(space.mutedUntil, now), Mute.choices(space.mutedUntil, now))
    }

    fun edit(change: (NotifyForm) -> NotifyForm) = mutable.update { it?.let(change) }

    fun close() {
        mutable.value = null
    }

    /** Closes the form once it is saved, and tells [onSaved] what holds now. */
    suspend fun save(onSaved: (NotifyLevel, mutedUntil: Instant?) -> Unit) {
        val form = form.value?.takeUnless { it.isSaving } ?: return
        mutable.value = form.copy(isSaving = true, error = null)
        val until = form.mute.until(clock.instant())
        when (val answer = setNotify(crewId, form.level, until)) {
            is Outcome.Ok -> {
                onSaved(form.level, until)
                close()
            }
            is Outcome.Err -> mutable.update { it?.copy(isSaving = false, error = answer.error.shown()) }
        }
    }
}
