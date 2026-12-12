package com.fernandocorreia.khepri.feature.onboarding.ui.wizard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.OnboardingGateway
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep
import com.fernandocorreia.khepri.feature.onboarding.domain.usecase.FinishOnboarding
import com.fernandocorreia.khepri.feature.onboarding.domain.usecase.LoadWizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.usecase.SaveWizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.usecase.SubmitOnboarding
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * iOS `WizardModel`. The draft and the profile are read once, when the wizard opens: after the answers are saved a
 * re-read would find a submitted draft and start over. Every change is saved, so a quit resumes where it stopped.
 */
@HiltViewModel
class WizardViewModel
@Inject
constructor(
    gateway: OnboardingGateway,
    load: LoadWizardDraft,
    private val save: SaveWizardDraft,
    private val submit: SubmitOnboarding,
    private val finish: FinishOnboarding,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {
    private val profile = gateway.onboardingProfile()
    private val mutable =
        MutableStateFlow(WizardUiState(displayName = profile?.displayName?.takeIf { it.isNotBlank() }))
    val state: StateFlow<WizardUiState> = mutable.asStateFlow()

    private val effectChannel = Channel<WizardEffect>(Channel.BUFFERED)
    val effects: Flow<WizardEffect> = effectChannel.receiveAsFlow()

    private var saving: Job? = null

    init {
        // No profile: the phase is already leaving onboarding (a sign-out began); draw nothing.
        if (profile != null) {
            viewModelScope.launch(dispatchers.io) {
                val stored = load(profile.userId)
                // A submitted draft while the server still asks for onboarding: the account was sent back.
                val draft = stored?.takeUnless { it.submitted } ?: WizardDraft()
                if (stored != null && stored.submitted) save(profile.userId, draft)
                mutable.update { it.copy(loaded = true, draft = draft) }
            }
        }
    }

    fun onEvent(event: WizardEvent) {
        if (!mutable.value.loaded || profile == null) return
        when (event) {
            WizardEvent.Continue -> proceed(profile.userId)
            WizardEvent.Back ->
                if (mutable.value.canGoBack) mutable.value.draft.previous?.let { edit("") { d -> d.copy(step = it) } }
            is WizardEvent.Toggle -> edit("focus_areas") { it.copy(focusAreas = it.focusAreas.toggled(event.area)) }
            is WizardEvent.Choose -> edit("coaching_style") { it.copy(coachingStyle = event.style) }
            is WizardEvent.CustomStyle -> edit("coaching_style") { it.copy(customStyle = event.text) }
            is WizardEvent.Goal -> edit("goal_title") { it.copy(goal = event.text) }
            WizardEvent.NotificationsAnswered -> finishWizard(profile.userId)
        }
    }

    private fun proceed(userId: String) {
        val state = mutable.value
        if (!state.canContinue) return
        when {
            state.step == WizardStep.FirstGoal && !state.draft.submitted -> send(userId, state.draft)
            state.step == WizardStep.Notifications -> effectChannel.trySend(WizardEffect.AskNotifications)
            else -> state.draft.next?.let { next -> edit("") { it.copy(step = next) } }
        }
    }

    private fun send(userId: String, draft: WizardDraft) {
        mutable.update { it.copy(working = true, fieldErrors = emptyMap(), submitError = null) }
        viewModelScope.launch {
            when (val result = submit(userId, draft)) {
                is Outcome.Ok -> {
                    mutable.update { it.copy(working = false) }
                    edit("") { it.copy(step = WizardStep.Health, submitted = true) }
                }
                is Outcome.Err -> refused(result.error)
            }
        }
    }

    private fun refused(error: AppError) {
        mutable.update { state ->
            val fields = (error as? AppError.FieldValidation)?.fields.orEmpty()
            val step = fields.keys.mapNotNull(WizardStep::forField).minOrNull()
            state.copy(
                working = false,
                fieldErrors = fields,
                submitError = error.takeIf { fields.isEmpty() && it != AppError.SignedOut },
                draft = step?.let { state.draft.copy(step = it) } ?: state.draft,
            )
        }
        persist()
    }

    private fun finishWizard(userId: String) {
        if (mutable.value.working || mutable.value.step != WizardStep.Notifications) return
        mutable.update { it.copy(working = true) }
        viewModelScope.launch { finish(userId) }
    }

    /** Applies [change], clears the error of the field it answers, and saves the draft. */
    private fun edit(field: String, change: (WizardDraft) -> WizardDraft) {
        mutable.update { it.copy(draft = change(it.draft), fieldErrors = it.fieldErrors - field) }
        persist()
    }

    private fun persist() {
        val userId = profile?.userId ?: return
        val draft = mutable.value.draft
        saving?.cancel()
        saving = viewModelScope.launch(dispatchers.io) { save(userId, draft) }
    }
}

/** Picked areas keep their order: a new one goes last. */
private fun List<FocusArea>.toggled(area: FocusArea): List<FocusArea> = if (area in this) this - area else this + area
