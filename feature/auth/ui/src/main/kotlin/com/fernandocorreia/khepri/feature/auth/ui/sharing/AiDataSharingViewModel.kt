package com.fernandocorreia.khepri.feature.auth.ui.sharing

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.auth.domain.model.ConsentChoice
import com.fernandocorreia.khepri.feature.auth.domain.usecase.DecideAiConsent
import com.fernandocorreia.khepri.feature.auth.domain.usecase.LoadAiConsent
import com.fernandocorreia.khepri.feature.auth.domain.usecase.ObserveAiConsent
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Settings → AI Data Sharing (iOS `AIConsentSettings`): the same disclosure as the first-run question and one switch.
 * The answer lives in the consent repository, so the first-run gate and this page never disagree.
 */
@HiltViewModel
class AiDataSharingViewModel
@Inject
constructor(observe: ObserveAiConsent, private val load: LoadAiConsent, private val decide: DecideAiConsent) :
    ViewModel() {
    private data class Work(val saving: Boolean = false, val error: AppError? = null)

    private val consent = observe()
    private val work = MutableStateFlow(Work())
    private var loading: Job? = null

    val state: StateFlow<AiDataSharingUiState> =
        combine(consent, work) { consent, work ->
                AiDataSharingUiState(consent.recipients, consent.choice, work.saving, work.error)
            }
            .onStart { launchLoad() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AiDataSharingUiState())

    fun onEvent(event: AiDataSharingEvent) {
        when (event) {
            is AiDataSharingEvent.Allow -> answer(event.allow)
            AiDataSharingEvent.Retry -> launchLoad()
        }
    }

    private fun launchLoad() {
        if (loading?.isActive == true || work.value.saving) return
        loading = viewModelScope.launch {
            val failed = (load() as? Outcome.Err)?.error
            val known = consent.value.choice != ConsentChoice.Unknown
            if (!work.value.saving) work.value = Work(error = failed.takeUnless { known })
        }
    }

    private fun answer(allow: Boolean) {
        if (work.value.saving || consent.value.choice == ConsentChoice.Unknown) return
        work.value = Work(saving = true)
        viewModelScope.launch {
            val outcome = decide(allow)
            work.value = Work(error = (outcome as? Outcome.Err)?.error)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

@Immutable
data class AiDataSharingUiState(
    val recipients: List<String> = emptyList(),
    val choice: ConsentChoice = ConsentChoice.Unknown,
    val saving: Boolean = false,
    /** The last load or save failed; shown in the footer's place. A sign-out is never shown. */
    val error: AppError? = null,
) {
    val allowed: Boolean
        get() = choice == ConsentChoice.Allowed

    /** iOS disables the switch while saving and while the answer is unknown. */
    val canAnswer: Boolean
        get() = !saving && choice != ConsentChoice.Unknown

    /** Unknown after a failed load: Try Again shows under the error. */
    val canRetry: Boolean
        get() = choice == ConsentChoice.Unknown && error != null && error !is AppError.SignedOut
}

sealed interface AiDataSharingEvent {
    data class Allow(val allow: Boolean) : AiDataSharingEvent

    data object Retry : AiDataSharingEvent
}
