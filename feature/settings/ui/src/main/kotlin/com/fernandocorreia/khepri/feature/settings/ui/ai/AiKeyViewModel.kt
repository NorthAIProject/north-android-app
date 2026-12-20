package com.fernandocorreia.khepri.feature.settings.ui.ai

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.settings.domain.model.AiKey
import com.fernandocorreia.khepri.feature.settings.domain.model.AiProvider
import com.fernandocorreia.khepri.feature.settings.domain.model.AiSettings
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadAiSettings
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveAiKey
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `AIKeySheet`: a provider, the key, an optional model, and the gateway's base URL for a provider that needs one.
 * Opens on the provider and model in use (or the first provider). Save is off until a provider and a key are given (and
 * the base URL where it is required); a refusal keeps the sheet with the reason, a success closes it.
 *
 * The key is held in this ViewModel only: never in `SavedStateHandle`, so it is never written into the saved state, and
 * the sheet is not restored after process death.
 */
@HiltViewModel
class AiKeyViewModel
@Inject
constructor(
    private val loadAiSettings: LoadAiSettings,
    private val saveAiKey: SaveAiKey,
    private val navigator: Navigator,
) : ViewModel() {
    private val mutable = MutableStateFlow(AiKeyUiState())
    private var loading: Job? = null

    val state: StateFlow<AiKeyUiState> =
        mutable
            .onStart { launchLoad() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutable.value)

    fun onEvent(event: AiKeyEvent) {
        when (event) {
            is AiKeyEvent.Pick -> mutable.update { it.copy(provider = event.provider, error = null) }
            is AiKeyEvent.KeyTyped -> mutable.update { it.copy(apiKey = event.text, error = null) }
            is AiKeyEvent.ModelTyped -> mutable.update { it.copy(model = event.text, error = null) }
            is AiKeyEvent.BaseUrlTyped -> mutable.update { it.copy(baseUrl = event.text, error = null) }
            AiKeyEvent.Save -> save()
            AiKeyEvent.Retry -> launchLoad()
            AiKeyEvent.Cancel -> if (!mutable.value.saving) navigator.close(Sheet.AiKey)
        }
    }

    private fun launchLoad() {
        if (mutable.value.settings != null || loading?.isActive == true) return
        mutable.update { it.copy(error = null) }
        loading = viewModelScope.launch {
            when (val outcome = loadAiSettings()) {
                is Outcome.Ok -> mutable.update { it.opened(outcome.value) }
                is Outcome.Err -> mutable.update { it.copy(error = outcome.error) }
            }
        }
    }

    private fun save() {
        val form = mutable.value
        if (!form.canSave) return
        mutable.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val baseUrl = if (form.chosen?.requiresBaseUrl == true) form.baseUrl else ""
            when (val outcome = saveAiKey(AiKey(form.provider, form.apiKey, form.model, baseUrl))) {
                is Outcome.Ok -> navigator.close(Sheet.AiKey)
                is Outcome.Err -> mutable.update { it.copy(saving = false, error = outcome.error) }
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** The key sheet's form. [toString] leaves the key out, so a log or a crash report never carries it. */
@Immutable
data class AiKeyUiState(
    /** Null until loaded. */
    val settings: AiSettings? = null,
    val provider: String = "",
    val apiKey: String = "",
    val model: String = "",
    val baseUrl: String = "",
    val saving: Boolean = false,
    /** A failed load (with Try Again) or a refused save. */
    val error: AppError? = null,
) {
    val chosen: AiProvider?
        get() = settings?.providers?.firstOrNull { it.name == provider }

    val canSave: Boolean
        get() {
            val chosen = chosen ?: return false
            return !saving && apiKey.isNotEmpty() && (!chosen.requiresBaseUrl || baseUrl.isNotBlank())
        }

    val canRetry: Boolean
        get() = settings == null && error != null && error !is AppError.SignedOut

    /** As iOS's sheet opens: the provider, model and base URL in use, else the first provider. */
    fun opened(loaded: AiSettings): AiKeyUiState =
        copy(
            settings = loaded,
            provider = loaded.current?.provider ?: loaded.providers.firstOrNull()?.name.orEmpty(),
            model = loaded.current?.model.orEmpty(),
            baseUrl = loaded.current?.baseUrl.orEmpty(),
        )

    override fun toString(): String =
        "AiKeyUiState(provider=$provider, model=$model, baseUrl=$baseUrl, keyTyped=${apiKey.isNotEmpty()}, " +
            "saving=$saving, error=$error)"
}

sealed interface AiKeyEvent {
    data class Pick(val provider: String) : AiKeyEvent

    /** [toString] leaves the key out. */
    class KeyTyped(val text: String) : AiKeyEvent {
        override fun toString(): String = "KeyTyped"
    }

    data class ModelTyped(val text: String) : AiKeyEvent

    data class BaseUrlTyped(val text: String) : AiKeyEvent

    data object Save : AiKeyEvent

    data object Retry : AiKeyEvent

    data object Cancel : AiKeyEvent
}
