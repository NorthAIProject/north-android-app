package com.fernandocorreia.khepri.feature.settings.ui.account

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveProfile
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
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
 * Settings → Account (iOS `ProfileSettings`): the name and the time zone, saved together. An unsaved name or zone is
 * kept in the [SavedStateHandle], so it survives process death and a reload, until a save stores it.
 */
@HiltViewModel
class AccountViewModel
@Inject
constructor(
    private val loadProfile: LoadProfile,
    private val saveProfile: SaveProfile,
    private val saved: SavedStateHandle,
    clock: Clock,
) : ViewModel() {
    private val mutable = MutableStateFlow(AccountUiState(deviceZone = clock.zone.id))
    private var loading: Job? = null

    val state: StateFlow<AccountUiState> =
        mutable
            .onStart { launchLoad() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutable.value)

    fun onEvent(event: AccountEvent) {
        when (event) {
            is AccountEvent.NameChanged -> draft(NAME, event.name)
            AccountEvent.UseDeviceZone -> draft(ZONE, mutable.value.deviceZone)
            AccountEvent.Save -> save()
            AccountEvent.Retry -> launchLoad()
        }
    }

    private fun draft(key: String, text: String) {
        saved[key] = text
        mutable.update { it.copy(profile = it.profile.edit(::withDrafts)) }
    }

    private fun withDrafts(profile: Profile): Profile =
        profile.copy(
            displayName = saved.get<String>(NAME) ?: profile.displayName,
            timezone = saved.get<String>(ZONE) ?: profile.timezone,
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
        val draft = mutable.value.profile.value ?: return
        if (mutable.value.profile.saving) return
        loading?.cancel()
        mutable.update { it.copy(profile = it.profile.sending()) }
        viewModelScope.launch {
            val outcome = saveProfile(draft)
            if (outcome is Outcome.Ok) {
                saved.remove<String>(NAME)
                saved.remove<String>(ZONE)
            }
            mutable.update { it.copy(profile = it.profile.saved(outcome)) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val NAME = "name"
        const val ZONE = "timezone"
    }
}

/** The profile card, and this phone's time zone (from the app's clock) to offer when the account's differs. */
data class AccountUiState(val profile: Editable<Profile> = Editable(), val deviceZone: String) {
    val offersDeviceZone: Boolean
        get() = profile.value?.let { it.timezone != deviceZone } ?: false
}

sealed interface AccountEvent {
    data class NameChanged(val name: String) : AccountEvent

    /** "Use This Phone's (zone)". */
    data object UseDeviceZone : AccountEvent

    data object Save : AccountEvent

    /** Try Again after a failed load. */
    data object Retry : AccountEvent
}
