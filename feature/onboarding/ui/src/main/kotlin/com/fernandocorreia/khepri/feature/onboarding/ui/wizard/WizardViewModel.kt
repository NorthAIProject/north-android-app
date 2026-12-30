package com.fernandocorreia.khepri.feature.onboarding.ui.wizard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthConnection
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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * iOS `WizardModel`. The draft and the profile are read once, when the wizard opens. Every change is saved, in order,
 * by one writer, so a quit resumes where it stopped.
 */
@HiltViewModel
class WizardViewModel
@Inject
constructor(
    private val gateway: OnboardingGateway,
    load: LoadWizardDraft,
    private val save: SaveWizardDraft,
    private val submit: SubmitOnboarding,
    private val finish: FinishOnboarding,
    private val health: HealthConnection,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {
    private val profile = gateway.onboardingProfile()
    private val mutable =
        MutableStateFlow(WizardUiState(displayName = profile?.displayName?.takeIf { it.isNotBlank() }))
    val state: StateFlow<WizardUiState> = mutable.asStateFlow()

    private val effectChannel = Channel<WizardEffect>(Channel.BUFFERED)
    val effects: Flow<WizardEffect> = effectChannel.receiveAsFlow()

    /** The newest draft to write. Conflated: a burst of edits writes the last one, never an older one after it. */
    private val unsaved = MutableStateFlow<WizardDraft?>(null)
    private var writer: Job? = null

    /** A permission was answered before the draft was read (the activity was recreated while the system asked). */
    @Volatile private var earlyAnswer: WizardStep? = null

    init {
        // No profile: the phase is already leaving onboarding (a sign-out began); draw nothing.
        if (profile != null) {
            viewModelScope.launch(dispatchers.io) {
                val draft = opening(profile.userId, load(profile.userId))
                // Before `loaded` is published: no event can arrive before there is a writer to wait for.
                writer = launch {
                    unsaved.filterNotNull().collect { withContext(NonCancellable) { save(profile.userId, it) } }
                }
                mutable.update { it.copy(loaded = true, draft = draft) }
                // Checked after `loaded` is published, so an answer arriving now is either seen here or taken normally.
                if (earlyAnswer == draft.step) answered(draft.step, profile.userId)
            }
        }
    }

    /**
     * Where the wizard opens. The server has the answers (saved earlier in this process): at the primers. A submitted
     * draft the server does not have: the account was sent back, so it starts over.
     */
    private suspend fun opening(userId: String, stored: WizardDraft?): WizardDraft =
        when {
            gateway.answersKept(userId) ->
                stored?.takeIf { it.submitted } ?: WizardDraft(step = WizardStep.Health, submitted = true)
            stored?.submitted == true -> WizardDraft().also { save(userId, it) }
            else -> stored ?: WizardDraft()
        }

    fun onEvent(event: WizardEvent) {
        if (profile == null) return
        // Set before `loaded` is read, as the opening reads them the other way round: one of the two sees the answer.
        when (event) {
            WizardEvent.HealthAnswered -> earlyAnswer = WizardStep.Health
            WizardEvent.NotificationsAnswered -> earlyAnswer = WizardStep.Notifications
            else -> Unit
        }
        if (!mutable.value.loaded) return
        when (event) {
            is WizardEvent.Continue -> if (event.step == mutable.value.step) proceed(profile.userId)
            WizardEvent.Back ->
                if (mutable.value.canGoBack) mutable.value.draft.previous?.let { edit("") { d -> d.copy(step = it) } }
            is WizardEvent.Toggle -> edit("focus_areas") { it.copy(focusAreas = it.focusAreas.toggled(event.area)) }
            is WizardEvent.Choose -> edit("coaching_style") { it.copy(coachingStyle = event.style) }
            is WizardEvent.CustomStyle -> edit("coaching_style") { it.copy(customStyle = event.text) }
            is WizardEvent.Goal -> edit("goal_title") { it.copy(goal = event.text) }
            WizardEvent.HealthAnswered -> answered(WizardStep.Health, profile.userId)
            WizardEvent.NotificationsAnswered -> answered(WizardStep.Notifications, profile.userId)
        }
    }

    private fun answered(step: WizardStep, userId: String) {
        if (!claim(step)) return
        viewModelScope.launch {
            if (step == WizardStep.Health) {
                // Goes on even if the answer could not be kept: Settings asks for the same.
                health.answeredInOnboarding(userId)
                mutable.update { it.copy(working = false) }
                edit("") { it.copy(step = WizardStep.Notifications) }
            } else finishWizard(userId)
        }
    }

    private fun proceed(userId: String) {
        val state = mutable.value
        if (!state.canContinue) return
        when {
            state.step == WizardStep.FirstGoal && !state.draft.submitted -> send(userId, state.draft)
            state.step == WizardStep.Health && health.availability == HealthAvailability.Available ->
                ask { WizardEffect.AskHealth(health.askInOnboarding()) }
            state.step == WizardStep.Notifications -> ask { WizardEffect.AskNotifications }
            else -> state.draft.next?.let { next -> edit("") { it.copy(step = next) } }
        }
    }

    /** Once per answer: a second tap while the system's screen opens does not ask again. */
    private fun ask(question: suspend () -> WizardEffect) {
        if (mutable.value.asking) return
        mutable.update { it.copy(asking = true) }
        viewModelScope.launch { effectChannel.send(question()) }
    }

    /** One answer goes on from [step]: the opening (on IO) and the event (on Main) may both get here. */
    private fun claim(step: WizardStep): Boolean {
        var claimed = false
        mutable.update {
            claimed = !it.working && it.step == step
            it.copy(asking = false, working = it.working || claimed)
        }
        return claimed
    }

    private fun send(userId: String, draft: WizardDraft) {
        mutable.update { it.copy(working = true, fieldErrors = emptyMap(), submitError = null) }
        viewModelScope.launch {
            when (val result = submit(userId, draft)) {
                is Outcome.Ok -> {
                    mutable.update {
                        it.copy(working = false, draft = it.draft.copy(step = WizardStep.Health, submitted = true))
                    }
                    persist()
                }
                is Outcome.Err -> refused(result.error)
            }
        }
    }

    private fun refused(error: AppError) {
        // Sign-out is under way (or about to be, for a 401): the wizard is leaving, so nothing to show or save.
        if (error == AppError.SignedOut || error is AppError.Unauthorized) {
            mutable.update { it.copy(working = false) }
            return
        }
        mutable.update { state ->
            val fields = (error as? AppError.FieldValidation)?.fields.orEmpty()
            val step = fields.keys.mapNotNull(WizardStep::forField).minOrNull()
            state.copy(
                working = false,
                fieldErrors = fields,
                // A refusal naming no field this wizard asks for still has to say something.
                submitError = error.takeIf { step == null },
                draft = step?.let { state.draft.copy(step = it) } ?: state.draft,
            )
        }
        persist()
    }

    private suspend fun finishWizard(userId: String) {
        // The last write lands before the draft is cleared, never after it.
        writer?.cancelAndJoin()
        finish(userId)
        // Still here: the session dropped the call (it left onboarding some other way); let the person try again.
        if (gateway.onboardingProfile()?.userId == userId) mutable.update { it.copy(working = false) }
    }

    /** Applies [change], clears the error of the field it answers, and saves the draft. */
    private fun edit(field: String, change: (WizardDraft) -> WizardDraft) {
        mutable.update { it.copy(draft = change(it.draft), fieldErrors = it.fieldErrors - field) }
        persist()
    }

    private fun persist() {
        unsaved.value = mutable.value.draft
    }
}

/** Picked areas keep their order: a new one goes last. */
private fun List<FocusArea>.toggled(area: FocusArea): List<FocusArea> = if (area in this) this - area else this + area
