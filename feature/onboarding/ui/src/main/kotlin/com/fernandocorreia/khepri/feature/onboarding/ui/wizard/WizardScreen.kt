package com.fernandocorreia.khepri.feature.onboarding.ui.wizard

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.khepriWash
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.core.ui.rememberHealthAsk
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep
import com.fernandocorreia.khepri.feature.onboarding.ui.R as OnboardingR
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.FocusStep
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.GoalStep
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.HealthStep
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.NotificationsStep
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.StyleStep
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.WelcomeStep
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.rememberNotificationAsk

/** The widest the wizard's column grows on a tablet or in landscape. */
internal const val WIZARD_MAX_WIDTH = 560

/** The step leaving moves a third of the width while the next slides in fully, as a push does. */
private const val LEAVING_SLIDE_DIVISOR = 3

/**
 * iOS `WizardView`: the first-run wizard, six short steps from welcome to the notification primer. While [covered] (the
 * AI consent question is over it) it takes no Back and opens no keyboard.
 */
@Composable
fun WizardScreen(
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    covered: Boolean = false,
    viewModel: WizardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val askNotifications = rememberNotificationAsk { viewModel.onEvent(WizardEvent.NotificationsAnswered) }
    val askHealth = rememberHealthAsk { viewModel.onEvent(WizardEvent.HealthAnswered) }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is WizardEffect.AskHealth -> askHealth(effect.permissions)
            WizardEffect.AskNotifications -> askNotifications()
        }
    }
    WizardContent(state, viewModel::onEvent, onSignOut, modifier, covered)
}

@Composable
internal fun WizardContent(
    state: WizardUiState,
    onEvent: (WizardEvent) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    covered: Boolean = false,
) {
    Surface(
        modifier.fillMaxSize().testTag("wizard-screen"),
        color = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
    ) {
        // Nothing until the draft is read, so a resumed step is the first thing drawn.
        if (!state.loaded) return@Surface
        // A step back inside the wizard. On the first step and once the answers are sent, Back leaves the app; while
        // they are being sent it waits.
        BackHandler(enabled = !covered && (state.canGoBack || state.working)) {
            if (state.canGoBack) onEvent(WizardEvent.Back)
        }
        val focus = LocalFocusManager.current
        LaunchedEffect(covered) { if (covered) focus.clearFocus() }
        Column(
            Modifier.fillMaxSize()
                .khepriWash(420.dp)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TopBar(state, onEvent, onSignOut)
            Steps(state, covered, onEvent)
        }
    }
}

@Composable
private fun TopBar(state: WizardUiState, onEvent: (WizardEvent) -> Unit, onSignOut: () -> Unit) {
    val reduceMotion = LocalReduceMotion.current
    val progress by animateFloatAsState(state.progress)
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.widthIn(max = WIZARD_MAX_WIDTH.dp).fillMaxWidth().padding(horizontal = KhepriTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Hidden, it keeps its place (the bar does not shift) and is not read out, as iOS hides it from VoiceOver.
        val hidden =
            if (state.canGoBack) Modifier.testTag("wizard-back")
            else Modifier.alpha(0f).clearAndSetSemantics { testTag = "wizard-back" }
        IconButton(onClick = { onEvent(WizardEvent.Back) }, enabled = state.canGoBack, modifier = hidden) {
            Icon(
                painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.back),
            )
        }
        LinearProgressIndicator(
            progress = { if (reduceMotion) state.progress else progress },
            color = KhepriTheme.colors.signal,
            trackColor = KhepriTheme.colors.muted,
            modifier = Modifier.weight(1f).testTag("wizard-progress"),
        )
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.testTag("wizard-more")) {
                Icon(painterResource(OnboardingR.drawable.ic_more), contentDescription = stringResource(R.string.more))
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                // A popup is its own window: the activity's resource-id switch does not reach it.
                modifier = Modifier.semantics { testTagsAsResourceId = true },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sign_out), color = KhepriTheme.colors.destructive) },
                    onClick = {
                        menuOpen = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("wizard-sign-out"),
                )
            }
        }
    }
}

@Composable
private fun Steps(state: WizardUiState, covered: Boolean, onEvent: (WizardEvent) -> Unit) {
    val reduceMotion = LocalReduceMotion.current
    val current by rememberUpdatedState(state.step)
    AnimatedContent(
        targetState = state,
        contentKey = { it.step },
        transitionSpec = { stepTransition(forward = targetState.step > initialState.step, reduceMotion) },
    ) { shown ->
        // Each step draws from its own state, and no step takes input until the slide settles: the step coming in is
        // drawn over the one leaving, so a second tap mid-slide would otherwise land on its button.
        val send: (WizardEvent) -> Unit = {
            val settled =
                transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible
            if (settled && shown.step == current) onEvent(it)
        }
        StepContent(shown, autoFocus = !covered, send)
    }
}

@Composable
private fun StepContent(shown: WizardUiState, autoFocus: Boolean, send: (WizardEvent) -> Unit) {
    val next = { send(WizardEvent.Continue(shown.step)) }
    when (shown.step) {
        WizardStep.Welcome -> WelcomeStep(shown.displayName, next)
        WizardStep.FocusAreas ->
            FocusStep(
                picked = shown.draft.focusAreas,
                error = shown.fieldErrors["focus_areas"],
                canContinue = shown.canContinue,
                onToggle = { send(WizardEvent.Toggle(it)) },
                onContinue = next,
            )
        WizardStep.CoachingStyle ->
            StyleStep(
                chosen = shown.draft.coachingStyle,
                customStyle = shown.draft.customStyle,
                error = shown.fieldErrors["coaching_style"],
                canContinue = shown.canContinue,
                onChoose = { send(WizardEvent.Choose(it)) },
                onCustomStyle = { send(WizardEvent.CustomStyle(it)) },
                onContinue = next,
            )
        WizardStep.FirstGoal ->
            GoalStep(
                goal = shown.draft.goal,
                areas = shown.draft.focusAreas,
                fieldError = shown.fieldErrors["goal_title"],
                submitError = shown.submitError?.description(),
                canContinue = shown.canContinue,
                working = shown.working,
                autoFocus = autoFocus,
                onGoal = { send(WizardEvent.Goal(it)) },
                onContinue = next,
            )
        WizardStep.Health -> HealthStep(working = shown.asking, onContinue = next)
        WizardStep.Notifications -> NotificationsStep(working = shown.asking, onContinue = next)
    }
}

/**
 * A step comes in from the end going forward and from the start going back (mirrored right to left); under reduce
 * motion it just appears.
 */
private fun AnimatedContentTransitionScope<WizardUiState>.stepTransition(
    forward: Boolean,
    reduceMotion: Boolean,
): ContentTransform =
    if (reduceMotion) {
        fadeIn(snap()) togetherWith fadeOut(snap())
    } else {
        val towards = if (forward) SlideDirection.Start else SlideDirection.End
        (slideIntoContainer(towards) + fadeIn()) togetherWith
            (slideOutOfContainer(towards, targetOffset = { it / LEAVING_SLIDE_DIVISOR }) + fadeOut())
    }
