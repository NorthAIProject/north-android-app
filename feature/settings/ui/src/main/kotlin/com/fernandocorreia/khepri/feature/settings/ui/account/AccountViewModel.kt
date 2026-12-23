package com.fernandocorreia.khepri.feature.settings.ui.account

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveProfile
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditableCard
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Settings → Account (iOS `ProfileSettings`): the name and the time zone, saved together. An unsaved name or zone is
 * kept in the [SavedStateHandle], so it survives process death and a reload, until a save stores it. The card reloads
 * when the profile changes elsewhere (a tone picked in Coaching Style), keeping those edits.
 */
@HiltViewModel
class AccountViewModel
@Inject
constructor(
    loadProfile: LoadProfile,
    private val saveProfile: SaveProfile,
    private val saved: SavedStateHandle,
    private val clock: Clock,
    bus: DataChangeBus,
) : ViewModel() {
    private val card = EditableCard(viewModelScope, { loadProfile() }, ::withDrafts)
    private val deviceZone = MutableStateFlow(clock.zone.id)

    val state: StateFlow<AccountUiState> =
        combine(card.state, deviceZone, ::AccountUiState)
            .onStart {
                deviceZone.value = clock.zone.id
                card.load()
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                AccountUiState(card.state.value, deviceZone.value),
            )

    init {
        viewModelScope.launch { bus.reloads(DataScope.Profile).collect { card.load(announce = true) } }
    }

    fun onEvent(event: AccountEvent) {
        when (event) {
            is AccountEvent.NameChanged -> draft(NAME, event.name)
            AccountEvent.UseDeviceZone -> draft(ZONE, deviceZone.value)
            AccountEvent.Save ->
                card.save({ saveProfile(it) }) { sent ->
                    if (saved.get<String>(NAME) == sent.displayName) saved.remove<String>(NAME)
                    if (saved.get<String>(ZONE) == sent.timezone) saved.remove<String>(ZONE)
                }
            AccountEvent.Retry -> card.load()
        }
    }

    private fun draft(key: String, text: String) {
        saved[key] = text
        card.edit(::withDrafts)
    }

    private fun withDrafts(profile: Profile): Profile =
        profile.copy(
            displayName = saved.get<String>(NAME) ?: profile.displayName,
            timezone = saved.get<String>(ZONE) ?: profile.timezone,
        )

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val NAME = "account-name"
        const val ZONE = "account-time-zone"
    }
}

/** The profile card, and this phone's time zone (from the app's clock) to offer when the account's differs. */
data class AccountUiState(val profile: Editable<Profile> = Editable(), val deviceZone: String) {
    val offersDeviceZone: Boolean
        get() = profile.value?.let { it.timezone != deviceZone } ?: false

    /**
     * The profile holds a tone this build does not know: no save goes through until one is picked in Coaching Style.
     */
    val needsTone: Boolean
        get() = profile.value?.coachingTone == CoachingTone.Unknown
}

sealed interface AccountEvent {
    data class NameChanged(val name: String) : AccountEvent

    /** "Use This Phone's (zone)". */
    data object UseDeviceZone : AccountEvent

    data object Save : AccountEvent

    /** Try Again after a failed load. */
    data object Retry : AccountEvent
}
