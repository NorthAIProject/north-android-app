package com.fernandocorreia.khepri.feature.settings.ui.language

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.feature.settings.domain.language.AccountLanguage
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveLanguage
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditableCard
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Settings → Language (iOS `LanguageSettings`): one of four, sent by Save. The app switches once the account holds it,
 * which recreates the activity; the pick waits in the [SavedStateHandle] until then.
 */
@HiltViewModel
class LanguageViewModel
@Inject
constructor(
    loadProfile: LoadProfile,
    private val saveLanguage: SaveLanguage,
    private val saved: SavedStateHandle,
    bus: DataChangeBus,
) : ViewModel() {
    private val card = EditableCard(viewModelScope, { loadProfile() }, ::withPick)

    val state: StateFlow<Editable<Profile>> =
        card.state
            .onStart { card.load() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), card.state.value)

    init {
        viewModelScope.launch { bus.reloads(DataScope.Profile).collect { card.load(announce = true) } }
    }

    fun onEvent(event: LanguageEvent) {
        when (event) {
            is LanguageEvent.Pick -> {
                saved[PICK] = event.language.tag
                card.edit(::withPick)
            }
            LanguageEvent.Save ->
                card.save({ saveLanguage(it) }) { sent ->
                    if (saved.get<String>(PICK) == sent.locale) saved.remove<String>(PICK)
                }
            LanguageEvent.Retry -> card.load()
        }
    }

    private fun withPick(profile: Profile): Profile = profile.copy(locale = saved.get<String>(PICK) ?: profile.locale)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val PICK = "language-pick"
    }
}

sealed interface LanguageEvent {
    data class Pick(val language: AccountLanguage) : LanguageEvent

    data object Save : LanguageEvent

    /** Try Again after a failed load. */
    data object Retry : LanguageEvent
}
