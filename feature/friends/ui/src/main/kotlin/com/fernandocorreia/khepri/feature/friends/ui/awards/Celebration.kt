package com.fernandocorreia.khepri.feature.friends.ui.awards

import android.os.Build
import android.view.View
import android.view.WindowInsetsController
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.component.khepriWash
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.Haptic
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.groupedText
import com.fernandocorreia.khepri.core.ui.perform
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import java.time.ZoneId
import java.time.ZoneOffset

/** Awards just earned, over the whole app, once nothing else in it holds the person ([isFree]). */
@Composable
internal fun CelebrationCover(viewModel: CelebrationViewModel, isFree: Boolean) {
    LifecycleStartEffect(viewModel, isFree) {
        viewModel.onEvent(CelebrationEvent.Free(isFree))
        onStopOrDispose { viewModel.onEvent(CelebrationEvent.Free(false)) }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    CelebrationWindow(state, viewModel::onEvent)
}

/** A window of its own while there is something to celebrate, so it covers sheets and the tab bar. */
@Composable
internal fun CelebrationWindow(state: CelebrationUiState, onEvent: (CelebrationEvent) -> Unit) {
    if (state.awards.isEmpty()) return
    Dialog(
        onDismissRequest = { onEvent(CelebrationEvent.Done) },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BarIconsFollowTheme()
        val title = stringResource(R.string.award_earned)
        Celebration(
            state,
            onEvent,
            Modifier.semantics {
                testTagsAsResourceId = true
                paneTitle = title
            },
        )
    }
}

/** iOS `UnlockCelebrationView`: one page an award, and the two ways on. */
@Composable
internal fun Celebration(
    state: CelebrationUiState,
    onEvent: (CelebrationEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pager = rememberPagerState { state.awards.size }
    Surface(
        modifier.fillMaxSize().testTag("celebration"),
        color = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
    ) {
        Column(Modifier.khepriWash(460.dp).safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            HorizontalPager(
                pager,
                Modifier.weight(1f).testTag("celebration-pages"),
                key = { state.awards[it].id },
            ) { index ->
                val award = state.awards[index]
                AwardPage(
                    award,
                    state.zone,
                    isInFront = pager.currentPage == index,
                    place = if (state.awards.size > 1) index + 1 to state.awards.size else null,
                    onInFront = { onEvent(CelebrationEvent.InFront(award.id)) },
                )
            }
            if (state.awards.size > 1) PageDots(state.awards.size, pager.currentPage)
            Column(
                Modifier.padding(horizontal = KhepriTheme.spacing.xl).padding(bottom = KhepriTheme.spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
            ) {
                ProminentButton(
                    stringResource(R.string.view_on_profile),
                    { onEvent(CelebrationEvent.ViewProfile) },
                    Modifier.testTag("celebration-profile"),
                )
                TextButton({ onEvent(CelebrationEvent.Done) }, Modifier.testTag("celebration-done")) {
                    Text(stringResource(R.string.done), color = KhepriTheme.colors.signal)
                }
            }
        }
    }
}

/** The coin arrives the first time its page is in front, with one haptic, and is still from then on. */
@Composable
private fun AwardPage(
    award: Award,
    zone: ZoneId,
    isInFront: Boolean,
    place: Pair<Int, Int>?,
    onInFront: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var hasArrived by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current
    val inFront by rememberUpdatedState(onInFront)
    LaunchedEffect(isInFront) {
        if (!isInFront) return@LaunchedEffect
        if (!hasArrived) view.perform(Haptic.Success)
        hasArrived = true
        inFront()
    }
    val spoken = place?.let { (page, pages) -> groupedText(R.string.x_of_x, page, pages) }
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = KhepriTheme.spacing.xl, vertical = KhepriTheme.spacing.lg)
            .semantics(mergeDescendants = true) { if (spoken != null) stateDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Eyebrow(stringResource(R.string.award_earned))
        AwardCoin(award, 200.dp, Modifier.padding(vertical = KhepriTheme.spacing.md).turningIn(hasArrived))
        Text(
            award.name,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Quiet(award.description)
        award.earnedAt?.let {
            Text(
                stringResource(R.string.earned_x, abbreviatedDate(it, zone)),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
        award.rarity?.let { Quiet(stringResource(R.string.earned_by_x_of_rumosol_members, it)) }
    }
}

@Composable
private fun Quiet(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.mutedForeground,
        textAlign = TextAlign.Center,
    )
}

/** Springs in with one slow turn about its vertical axis; with Reduce Motion it only fades. */
@Composable
private fun Modifier.turningIn(hasArrived: Boolean): Modifier {
    val reduceMotion = LocalReduceMotion.current
    val turn = remember { Animatable(if (hasArrived) 1f else 0f) }
    LaunchedEffect(hasArrived) {
        if (hasArrived) turn.animateTo(1f, if (reduceMotion) tween(FADE_MS) else spring(TURN_DAMPING, TURN_STIFFNESS))
    }
    return graphicsLayer {
        alpha = turn.value.coerceIn(0f, 1f)
        if (!reduceMotion) {
            val scale = SMALL + (1f - SMALL) * turn.value
            scaleX = scale
            scaleY = scale
            rotationY = FULL_TURN * turn.value
        }
    }
}

/** Said by each page's own "1 of 2". */
@Composable
private fun PageDots(count: Int, current: Int) {
    Row(
        Modifier.padding(vertical = KhepriTheme.spacing.md).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
    ) {
        repeat(count) {
            val color =
                if (it == current) KhepriTheme.colors.signal else KhepriTheme.colors.mutedForeground.copy(alpha = 0.3f)
            Box(Modifier.size(8.dp).background(color, CircleShape))
        }
    }
}

/** A dialog's window does not take the app's bar icons: dark ones on a light page, light ones on a dark page. */
@Composable
private fun BarIconsFollowTheme() {
    val view = LocalView.current
    val isLight = KhepriTheme.colors.background.luminance() > MIDDLE
    SideEffect { view.showDarkBarIcons(isLight) }
}

private fun View.showDarkBarIcons(dark: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val bars =
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        windowInsetsController?.setSystemBarsAppearance(if (dark) bars else 0, bars)
    } else {
        @Suppress("DEPRECATION") // The only way before API 30.
        val bars = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        @Suppress("DEPRECATION")
        systemUiVisibility = if (dark) systemUiVisibility or bars else systemUiVisibility and bars.inv()
    }
}

private const val MIDDLE = 0.5f
private const val SMALL = 0.4f
private const val FULL_TURN = 360f
private const val FADE_MS = 400

// iOS `.spring(duration: 1.6, bounce: 0.25)`: damping 1 - bounce, stiffness (2 * pi / duration) squared.
private const val TURN_DAMPING = 0.75f
private const val TURN_STIFFNESS = 15.4f

@Preview
@Composable
private fun CelebrationPreview() {
    KhepriTheme {
        Celebration(CelebrationUiState(ZoneOffset.UTC, listOf(previewFirstWorkout, previewStreak)), onEvent = {})
    }
}
