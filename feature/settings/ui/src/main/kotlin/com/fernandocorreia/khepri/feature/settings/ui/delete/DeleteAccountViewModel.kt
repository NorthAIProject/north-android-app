package com.fernandocorreia.khepri.feature.settings.ui.delete

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.settings.domain.usecase.DeleteAccount
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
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
 * iOS `DeleteAccountSheet`: deleting is typed, not tapped. The account's email (from the profile card) is the
 * confirmation; Delete stays off until the typed copy matches it, ignoring case and surrounding spaces. On success
 * [DeleteAccount] signs out, which replaces the whole signed-in app; a refusal keeps the sheet with the reason.
 */
@HiltViewModel
class DeleteAccountViewModel
@Inject
constructor(
    private val loadProfile: LoadProfile,
    private val deleteAccount: DeleteAccount,
    private val navigator: Navigator,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(DeleteAccountUiState(typed = saved[TYPED] ?: ""))
    private var loading: Job? = null

    val state: StateFlow<DeleteAccountUiState> =
        mutable
            .onStart { launchLoad() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutable.value)

    fun onEvent(event: DeleteAccountEvent) {
        when (event) {
            is DeleteAccountEvent.Typed -> {
                saved[TYPED] = event.text
                mutable.update { it.copy(typed = event.text, error = null) }
            }
            DeleteAccountEvent.Delete -> delete()
            DeleteAccountEvent.Retry -> launchLoad()
            DeleteAccountEvent.Cancel -> if (!mutable.value.deleting) navigator.close(Sheet.DeleteAccount)
        }
    }

    private fun launchLoad() {
        if (mutable.value.email != null || loading?.isActive == true) return
        mutable.update { it.copy(error = null) }
        loading = viewModelScope.launch {
            when (val outcome = loadProfile()) {
                is Outcome.Ok -> mutable.update { it.copy(email = outcome.value.email) }
                is Outcome.Err -> mutable.update { it.copy(error = outcome.error) }
            }
        }
    }

    private fun delete() {
        val current = mutable.value
        if (!current.canDelete) return
        mutable.update { it.copy(deleting = true, error = null) }
        viewModelScope.launch {
            val outcome = deleteAccount(current.typed.trim())
            if (outcome is Outcome.Err && outcome.error !is AppError.SignedOut) {
                mutable.update { it.copy(deleting = false, error = outcome.error) }
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val TYPED = "delete-account-typed"
    }
}

@Immutable
data class DeleteAccountUiState(
    /** The account's email; null until the profile loads. */
    val email: String? = null,
    val typed: String = "",
    val deleting: Boolean = false,
    /** A failed load (with Try Again) or a refused delete, shown under the field. */
    val error: AppError? = null,
) {
    val matches: Boolean
        get() = email != null && typed.trim().equals(email, ignoreCase = true)

    val canDelete: Boolean
        get() = matches && !deleting

    val canRetry: Boolean
        get() = email == null && error != null && error !is AppError.SignedOut
}

sealed interface DeleteAccountEvent {
    data class Typed(val text: String) : DeleteAccountEvent

    data object Delete : DeleteAccountEvent

    data object Retry : DeleteAccountEvent

    data object Cancel : DeleteAccountEvent
}
