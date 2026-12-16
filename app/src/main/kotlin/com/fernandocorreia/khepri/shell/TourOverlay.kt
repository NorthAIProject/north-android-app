package com.fernandocorreia.khepri.shell

import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.core.navigation.tour.LocalTourAnchors
import com.fernandocorreia.khepri.core.navigation.tour.TourAnchors
import com.fernandocorreia.khepri.core.navigation.tour.TourStep
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R

private const val TOUR_FADE_MS = 250
private const val DIM = 0.55f
private const val DIM_HIGH_CONTRAST = 0.8f
private const val CALLOUT_MAX_WIDTH = 560

/** Material's navigation bar height: the callout sits clear of the tab bar, as iOS lifts it 64 points. */
private val TabBarHeight = 80.dp

/**
 * iOS `guidedTourOverlay`: over [content] (the tabs), the tour's dim layer with a cut-out around the step's anchor, and
 * its callout. It draws, and starts the tour, only when nothing covers the tabs and the selected tab is at its root (no
 * sheet, no pushed or full-screen route). While it draws, the tabs take no touch and TalkBack does not reach them, and
 * Back skips the tour. A step selects its tab, unless that tab is already selected: a tap on the selected tab pops it
 * and reloads its root.
 */
@Composable
internal fun GuidedTourHost(
    tour: GuidedTour,
    selected: AppTab,
    atRoot: Boolean,
    covered: Boolean,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val anchors = remember { TourAnchors() }
    val step by tour.current.collectAsStateWithLifecycle()
    val allowed = !covered && atRoot
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    // It starts over Today only: someone already in another tab is not pulled back when the consent read lands late.
    val startable = allowed && selected == AppTab.Today
    LaunchedEffect(startable) { if (startable) tour.startIfNeeded() }
    val shown = step?.takeIf { allowed }
    // Whenever the step on screen and the tab part ways (a step changes, a link selects another tab, the tour comes
    // back over another tab's root), the step's tab wins.
    LaunchedEffect(shown, selected) { shown?.let { if (it.tab != current) select(it.tab) } }
    CompositionLocalProvider(LocalTourAnchors provides anchors) {
        Box(modifier) {
            Box(if (shown != null) Modifier.clearAndSetSemantics {}.blockFocus() else Modifier) { content() }
            val reduceMotion = LocalReduceMotion.current
            AnimatedContent(
                targetState = shown,
                transitionSpec = {
                    val spec = if (reduceMotion) snap<Float>() else tween(TOUR_FADE_MS)
                    // No size animation: the empty state measures 0 by 0, and growing from it would wipe the dim layer
                    // in from a corner.
                    (fadeIn(spec) togetherWith fadeOut(spec)) using null
                },
                // Steps swap in place; only the tour starting and ending fades.
                contentKey = { it != null },
            ) { visible ->
                if (visible != null) {
                    // Composed after the tabs, and again on each tab change, so its Back registers after theirs and
                    // wins: TabHost's Back on Coach or Training would select Today under the callout. Off while it
                    // fades
                    // away, so a Back then reaches the screen that ended it.
                    key(selected) { BackHandler(enabled = shown != null) { tour.skip() } }
                    TourOverlay(visible, anchors, onNext = { tour.advance(visible) }, onSkip = tour::skip)
                }
            }
        }
    }
}

@Composable
private fun TourOverlay(step: TourStep, anchors: TourAnchors, onNext: () -> Unit, onSkip: () -> Unit) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    var height by remember { mutableIntStateOf(0) }
    val dim = if (highContrastText()) DIM_HIGH_CONTRAST else DIM
    // A scrolled-away anchor reports empty bounds: no hole then, rather than a notch in the corner.
    val hole = anchors[step]?.takeIf { !it.isEmpty }?.translate(-origin)
    // The callout keeps clear of the light: below the middle, it moves to the top.
    val onTop = hole != null && height > 0 && hole.center.y > height / 2f
    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned {
                origin = it.positionInWindow()
                height = it.size.height
            }
            .testTag("tour-overlay")
    ) {
        // Takes every touch: the callout's buttons are the only way on, so nobody skips by accident.
        Canvas(Modifier.fillMaxSize().testTag("tour-dim").pointerInput(Unit) {}) {
            val path =
                Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(Offset.Zero, size))
                    hole?.let { addRoundRect(RoundRect(it.inflate(8.dp.toPx()), CornerRadius(10.dp.toPx()))) }
                }
            drawPath(path, Color.Black.copy(alpha = dim))
        }
        TourCallout(
            step,
            onNext,
            onSkip,
            if (onTop) {
                Modifier.align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(KhepriTheme.spacing.lg)
                    .testTag("tour-callout-top")
            } else {
                Modifier.align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(KhepriTheme.spacing.lg)
                    .padding(bottom = TabBarHeight)
            },
        )
    }
}

@Composable
private fun TourCallout(step: TourStep, onNext: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier) {
    val colors = KhepriTheme.colors
    val spacing = KhepriTheme.spacing
    val title = stringResource(step.title())
    val skip = stringResource(R.string.skip_tour)
    val shape = RoundedCornerShape(KhepriTheme.radii.medium)
    Column(
        modifier
            .widthIn(max = CALLOUT_MAX_WIDTH.dp)
            .fillMaxWidth()
            .background(colors.card, shape)
            .border(1.dp, colors.hairline, shape)
            .padding(spacing.lg)
            // A pane TalkBack announces by its title; its Skip action stands in for iOS's escape gesture.
            .semantics {
                paneTitle = title
                isTraversalGroup = true
                customActions = listOf(CustomAccessibilityAction(skip) { onSkip().let { true } })
            }
            .testTag("tour-callout"),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        // The words scroll in a short window (landscape, large text); the buttons always show.
        CalloutText(step, title, Modifier.weight(1f, fill = false))
        CalloutButtons(step, skip, onNext, onSkip)
    }
}

@Composable
private fun CalloutText(step: TourStep, title: String, modifier: Modifier = Modifier) {
    val colors = KhepriTheme.colors
    Column(
        modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
    ) {
        Eyebrow(stringResource(R.string.x_of_x, step.ordinal + 1, TourStep.entries.size), color = colors.signal)
        // Over the scaffold, not in it: nothing provides a content colour here.
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.foreground,
        )
        Text(
            stringResource(step.message()),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedForeground,
        )
    }
}

@Composable
private fun CalloutButtons(step: TourStep, skip: String, onNext: () -> Unit, onSkip: () -> Unit) {
    val colors = KhepriTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(top = KhepriTheme.spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onSkip, modifier = Modifier.weight(1f, fill = false).testTag("tour-skip")) {
            Text(skip, color = colors.mutedForeground)
        }
        ProminentButton(
            text = stringResource(if (step == TourStep.entries.last()) R.string.done else R.string.next),
            onClick = onNext,
            modifier = Modifier.width(IntrinsicSize.Max).testTag("tour-next"),
        )
    }
}

/** Keyboard and switch focus stay out of what the tour covers, as touch and TalkBack do. */
private fun Modifier.blockFocus(): Modifier = focusProperties { onEnter = { cancelFocusChange() } }.focusGroup()

/** Android's high contrast text, the nearest it has to iOS's Reduce Transparency; readable from API 36. */
@Composable
private fun highContrastText(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
            context.getSystemService(AccessibilityManager::class.java)?.isHighContrastTextEnabled == true
    }
}

@StringRes
private fun TourStep.title(): Int =
    when (this) {
        TourStep.Today -> R.string.your_day_at_a_glance
        TourStep.Coach -> R.string.your_coach
        TourStep.Training -> R.string.training
    }

@StringRes
private fun TourStep.message(): Int =
    when (this) {
        TourStep.Today -> R.string.one_next_step_your_streak_and_what_moved
        TourStep.Coach -> R.string.ask_anything_from_how_to_do_a_push_up_to
        TourStep.Training -> R.string.your_plan_each_workout_and_a_reminder
    }
