package com.fernandocorreia.khepri.feature.onboarding.ui.wizard

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep
import com.fernandocorreia.khepri.feature.onboarding.ui.R as OnboardingR
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.FocusStep
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.GoalStep
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.HealthStep
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.NotificationsStep
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.StyleStep
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.WelcomeStep
import com.fernandocorreia.khepri.feature.onboarding.ui.wizard.steps.rememberNotificationAsk

private const val CONTENT_MAX_WIDTH = 560

/** The step leaving moves a third of the width while the next slides in fully, as a push does. */
private const val LEAVING_SLIDE_DIVISOR = 3

/** iOS `WizardView`: the first-run wizard, six short steps from welcome to the notification primer. */
@Composable
fun WizardScreen(onSignOut: () -> Unit, modifier: Modifier = Modifier, viewModel: WizardViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val askNotifications = rememberNotificationAsk { viewModel.onEvent(WizardEvent.NotificationsAnswered) }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            WizardEffect.AskNotifications -> askNotifications()
        }
    }
    WizardContent(state, viewModel::onEvent, onSignOut, modifier)
}

@Composable
internal fun WizardContent(
    state: WizardUiState,
    onEvent: (WizardEvent) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier.fillMaxSize().testTag("wizard-screen"),
        color = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
    ) {
        // Nothing until the draft is read, so a resumed step is the first thing drawn.
        if (!state.loaded) return@Surface
        // A step back inside the wizard; on the first step, and once the answers are sent, Back leaves the app.
        BackHandler(enabled = state.canGoBack) { onEvent(WizardEvent.Back) }
        Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = CONTENT_MAX_WIDTH.dp).fillMaxSize()) {
                TopBar(state, onEvent, onSignOut)
                Steps(state, onEvent)
            }
        }
    }
}

@Composable
private fun TopBar(state: WizardUiState, onEvent: (WizardEvent) -> Unit, onSignOut: () -> Unit) {
    val reduceMotion = LocalReduceMotion.current
    val progress by animateFloatAsState(state.progress)
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = KhepriTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = { onEvent(WizardEvent.Back) },
            enabled = state.canGoBack,
            modifier = Modifier.alpha(if (state.canGoBack) 1f else 0f).testTag("wizard-back"),
        ) {
            Icon(
                painterResource(OnboardingR.drawable.ic_arrow_back),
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
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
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
private fun Steps(state: WizardUiState, onEvent: (WizardEvent) -> Unit) {
    val reduceMotion = LocalReduceMotion.current
    val next = { onEvent(WizardEvent.Continue) }
    AnimatedContent(
        targetState = state.step,
        transitionSpec = { stepTransition(forward = targetState > initialState, reduceMotion) },
    ) { step ->
        when (step) {
            WizardStep.Welcome -> WelcomeStep(state.displayName, next)
            WizardStep.FocusAreas ->
                FocusStep(
                    picked = state.draft.focusAreas,
                    error = state.fieldErrors["focus_areas"],
                    canContinue = state.canContinue,
                    onToggle = { onEvent(WizardEvent.Toggle(it)) },
                    onContinue = next,
                )
            WizardStep.CoachingStyle ->
                StyleStep(
                    chosen = state.draft.coachingStyle,
                    customStyle = state.draft.customStyle,
                    error = state.fieldErrors["coaching_style"],
                    canContinue = state.canContinue,
                    onChoose = { onEvent(WizardEvent.Choose(it)) },
                    onCustomStyle = { onEvent(WizardEvent.CustomStyle(it)) },
                    onContinue = next,
                )
            WizardStep.FirstGoal ->
                GoalStep(
                    goal = state.draft.goal,
                    areas = state.draft.focusAreas,
                    error = state.fieldErrors["goal_title"] ?: state.submitError?.description(),
                    canContinue = state.canContinue,
                    working = state.working,
                    onGoal = { onEvent(WizardEvent.Goal(it)) },
                    onContinue = next,
                )
            WizardStep.Health -> HealthStep(next)
            WizardStep.Notifications -> NotificationsStep(next)
        }
    }
}

/** A step slides in from the end going forward and from the start going back; under reduce motion it just appears. */
private fun stepTransition(forward: Boolean, reduceMotion: Boolean): ContentTransform =
    if (reduceMotion) {
        fadeIn(snap()) togetherWith fadeOut(snap())
    } else {
        val sign = if (forward) 1 else -1
        (slideInHorizontally { sign * it } + fadeIn()) togetherWith
            (slideOutHorizontally { -sign * it / LEAVING_SLIDE_DIVISOR } + fadeOut())
    }

private fun <T> snap() = androidx.compose.animation.core.snap<T>()
