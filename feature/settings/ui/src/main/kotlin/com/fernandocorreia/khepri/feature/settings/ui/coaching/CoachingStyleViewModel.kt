package com.fernandocorreia.khepri.feature.settings.ui.coaching

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingPreset
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveProfile
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditableCard
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/**
 * Settings → Coaching Style (iOS `CoachingSettings`): a preset or the person's own words, and the tone, saved together.
 * A tone this build does not know shows nothing picked and keeps Save off until one is. Unsaved choices survive process
 * death and a reload in the [SavedStateHandle].
 */
@HiltViewModel
class CoachingStyleViewModel
@Inject
constructor(loadProfile: LoadProfile, private val saveProfile: SaveProfile, private val saved: SavedStateHandle) :
    ViewModel() {
    private val card = EditableCard(viewModelScope, { loadProfile() }, ::withDrafts)

    val state: StateFlow<CoachingStyleUiState> =
        card.state
            .map(::CoachingStyleUiState)
            .onStart { card.load() }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                CoachingStyleUiState(card.state.value),
            )

    fun onEvent(event: CoachingStyleEvent) {
        when (event) {
            is CoachingStyleEvent.PickPreset -> draft(STYLE, event.preset.wireDetail)
            is CoachingStyleEvent.StyleChanged -> draft(STYLE, event.text)
            is CoachingStyleEvent.PickTone -> draft(TONE, event.tone.name)
            CoachingStyleEvent.Save -> save()
            CoachingStyleEvent.Retry -> card.load()
        }
    }

    private fun save() {
        if (!CoachingStyleUiState(card.state.value).canSave) return
        card.save({ saveProfile(it) }) { sent, _ ->
            if (saved.get<String>(STYLE) == sent.coachingStyle) saved.remove<String>(STYLE)
            if (saved.get<String>(TONE) == sent.coachingTone.name) saved.remove<String>(TONE)
        }
    }

    private fun draft(key: String, text: String) {
        saved[key] = text
        card.edit(::withDrafts)
    }

    private fun withDrafts(profile: Profile): Profile =
        profile.copy(
            coachingStyle = saved.get<String>(STYLE) ?: profile.coachingStyle,
            coachingTone =
                saved.get<String>(TONE)?.let { name -> CoachingTone.entries.firstOrNull { it.name == name } }
                    ?: profile.coachingTone,
        )

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val STYLE = "coaching-style"
        const val TONE = "coaching-tone"
    }
}

data class CoachingStyleUiState(val profile: Editable<Profile> = Editable()) {
    /** The preset the style is, or null for the person's own words. */
    val preset: CoachingPreset?
        get() = profile.value?.let { CoachingPreset.of(it.coachingStyle) }

    /** What the free text field shows: only words the person wrote, never a preset's English wording. */
    val ownWords: String
        get() = profile.value?.coachingStyle?.takeIf { preset == null }.orEmpty()

    /** A tone this build does not know is never sent back: Save waits until one is picked. */
    val needsTone: Boolean
        get() = profile.value?.coachingTone == CoachingTone.Unknown

    val canSave: Boolean
        get() = profile.hasChanges && !needsTone && !profile.saving
}

sealed interface CoachingStyleEvent {
    data class PickPreset(val preset: CoachingPreset) : CoachingStyleEvent

    /** Typed in "Or describe it in your own words". */
    data class StyleChanged(val text: String) : CoachingStyleEvent

    data class PickTone(val tone: CoachingTone) : CoachingStyleEvent

    data object Save : CoachingStyleEvent

    data object Retry : CoachingStyleEvent
}
