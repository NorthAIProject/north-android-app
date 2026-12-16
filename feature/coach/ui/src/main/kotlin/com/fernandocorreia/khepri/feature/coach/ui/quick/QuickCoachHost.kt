package com.fernandocorreia.khepri.feature.coach.ui.quick

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.coveredByOverlay

/**
 * The quick coach over [content], the tabs. In their window rather than a dialog: once the orb listens (Phase 4), the
 * finger that opened it is still down. It closes when the person ends up somewhere else (a link, a push).
 */
@Composable
internal fun QuickCoachHost(
    viewModel: QuickCoachViewModel,
    place: Route,
    onOpenChat: (id: String) -> Unit,
    onExercise: (slug: String) -> Unit,
    content: @Composable () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val reduceMotion = LocalReduceMotion.current
    LaunchedEffect(place) { viewModel.onEvent(QuickCoachEvent.Moved(place)) }
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(QuickCoachEvent.Foreground)
        onStopOrDispose { viewModel.onEvent(QuickCoachEvent.Background) }
    }
    Box {
        Box(if (state.open) Modifier.coveredByOverlay() else Modifier) { content() }
        AnimatedContent(
            // Leaves as it was: the visit is already empty by then.
            targetState = state.takeIf { it.open },
            transitionSpec = {
                val enter = if (reduceMotion) fadeIn() else slideInVertically { it / 2 } + fadeIn()
                val exit = if (reduceMotion) fadeOut() else slideOutVertically { it / 2 } + fadeOut()
                (enter togetherWith exit) using null
            },
            contentKey = { it != null },
        ) { visible ->
            if (visible != null) {
                // Registered as it opens, after the tabs', so Back closes it first.
                BackHandler(enabled = state.open) { viewModel.onEvent(QuickCoachEvent.Close) }
                QuickCoachOverlay(
                    visible,
                    viewModel::onEvent,
                    onOpenChat = {
                        viewModel.onEvent(QuickCoachEvent.Close)
                        onOpenChat(it)
                    },
                    onExercise = onExercise,
                )
            }
        }
    }
}
