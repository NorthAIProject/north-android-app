package com.fernandocorreia.khepri.feature.settings.ui.coaching

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingPreset
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveProfile
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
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
 * Settings → Coaching Style (iOS `CoachingSettings`): a preset or the person's own words, and the tone, saved together.
 * A tone this build does not know shows nothing picked and keeps Save off until one is. Unsaved choices survive process
 * death and a reload in the [SavedStateHandle].
 */
@HiltViewModel
class CoachingStyleViewModel
@Inject
constructor(
    private val loadProfile: LoadProfile,
    private val saveProfile: SaveProfile,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(CoachingStyleUiState())
    private var loading: Job? = null

    val state: StateFlow<CoachingStyleUiState> =
        mutable
            .onStart { launchLoad() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutable.value)

    fun onEvent(event: CoachingStyleEvent) {
        when (event) {
            is CoachingStyleEvent.PickPreset -> draft(STYLE, event.preset.wireDetail)
            is CoachingStyleEvent.StyleChanged -> draft(STYLE, event.text)
            is CoachingStyleEvent.PickTone -> draft(TONE, event.tone.name)
            CoachingStyleEvent.Save -> save()
            CoachingStyleEvent.Retry -> launchLoad()
        }
    }

    private fun draft(key: String, text: String) {
        saved[key] = text
        mutable.update { it.copy(profile = it.profile.edit(::withDrafts)) }
    }

    private fun withDrafts(profile: Profile): Profile =
        profile.copy(
            coachingStyle = saved.get<String>(STYLE) ?: profile.coachingStyle,
            coachingTone =
                saved.get<String>(TONE)?.let { name -> CoachingTone.entries.firstOrNull { it.name == name } }
                    ?: profile.coachingTone,
        )

    private fun launchLoad() {
        if (mutable.value.profile.saving) return
        loading?.cancel()
        loading = viewModelScope.launch {
            val outcome = loadProfile()
            mutable.update { state ->
                val loaded = state.profile.loaded(outcome)
                state.copy(profile = if (outcome is Outcome.Ok) loaded.edit(::withDrafts) else loaded)
            }
        }
    }

    private fun save() {
        if (!mutable.value.canSave) return
        val draft = mutable.value.profile.value ?: return
        loading?.cancel()
        mutable.update { it.copy(profile = it.profile.sending()) }
        viewModelScope.launch {
            val outcome = saveProfile(draft)
            if (outcome is Outcome.Ok) {
                saved.remove<String>(STYLE)
                saved.remove<String>(TONE)
            }
            mutable.update { it.copy(profile = it.profile.saved(outcome)) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val STYLE = "coachingStyle"
        const val TONE = "coachingTone"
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
