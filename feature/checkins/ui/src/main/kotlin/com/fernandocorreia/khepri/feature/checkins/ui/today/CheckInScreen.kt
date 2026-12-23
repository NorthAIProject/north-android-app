package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.core.ui.perform
import com.fernandocorreia.khepri.core.ui.sectionTopBarColors
import com.fernandocorreia.khepri.feature.checkins.ui.components.CheckInReplyBubble
import com.fernandocorreia.khepri.feature.checkins.ui.components.CheckInStreakSection
import com.fernandocorreia.khepri.feature.checkins.ui.components.CheckInSummary
import com.fernandocorreia.khepri.feature.checkins.ui.earlier.EarlierCheckIns

/**
 * Today's check-in: the streak, then today's check-in, filed or to fill in. As More › Check-ins
 * (`Route.Section("check-ins")`) a nudge's or a link's mood arrives as `ScreenAsk.CheckInMood` and presets the form
 * (the sheet leaves those asks to the section, where `AppDestination.CheckIn` lands); as the sheet
 * (`Sheet.CheckInFlow`) it stays up after a save with the celebration, as iOS, until Done, Back or a swipe, and closes
 * itself when it comes back after process death with no form to show.
 */
@Composable
fun CheckInScreen(
    presentation: CheckInPresentation,
    modifier: Modifier = Modifier,
    viewModel: CheckInViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    if (presentation == CheckInPresentation.Section) {
        ConsumeAsks(pick = { (it as? ScreenAsk.CheckInMood)?.mood }) { viewModel.onEvent(CheckInEvent.PresetMood(it)) }
    }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is CheckInEffect.Play -> view.perform(effect.haptic)
            CheckInEffect.NothingKept ->
                if (presentation == CheckInPresentation.Sheet) viewModel.onEvent(CheckInEvent.Done)
        }
    }
    CheckInContent(state, viewModel::onEvent, modifier, presentation)
}

/**
 * The sheet is named to TalkBack as it opens by its scene (the pane title `CheckInsEntries` registers); the section is
 * announced by its title.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckInContent(
    state: CheckInUiState,
    onEvent: (CheckInEvent) -> Unit,
    modifier: Modifier = Modifier,
    presentation: CheckInPresentation = CheckInPresentation.Section,
) {
    val title = stringResource(R.string.check_ins)
    val role =
        when (presentation) {
            CheckInPresentation.Section -> Modifier.testTag("check-ins-screen")
            CheckInPresentation.Sheet -> Modifier.testTag("check-in-sheet")
        }
    Surface(
        modifier.fillMaxSize().then(role),
        color = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
    ) {
        Column {
            CheckInTopBar(title, presentation, onEvent)
            when (val page = state.page) {
                Loadable.Loading ->
                    Box(Modifier.fillMaxSize().testTag("check-ins-loading"), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = KhepriTheme.colors.signal)
                    }
                is Loadable.Failed ->
                    ErrorState(
                        page.error,
                        onRetry = { onEvent(CheckInEvent.Refresh) },
                        title = stringResource(R.string.check_ins_did_not_load),
                    )
                is Loadable.Content ->
                    PullToRefreshBox(
                        isRefreshing = page.refreshing,
                        onRefresh = { onEvent(CheckInEvent.Refresh) },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        CheckInColumn(state, onEvent)
                    }
            }
        }
    }
}

@Composable
private fun CheckInColumn(state: CheckInUiState, onEvent: (CheckInEvent) -> Unit) {
    val spacing = KhepriTheme.spacing
    val scroll = rememberScrollState()
    ReturnToTopOnceFiled(state.showsForm, scroll)
    Column(
        Modifier.fillMaxSize()
            .imePadding()
            .testTag("check-ins-scroll")
            .verticalScroll(scroll)
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.sm, bottom = spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
    ) {
        state.error?.let {
            Text(
                it.description(),
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.destructive,
                modifier = Modifier.testTag("check-ins-load-error"),
            )
        }
        if (state.streak.hasHeadline) CheckInStreakSection(state.streak, state.celebration?.moment)
        if (state.celebration != null && state.reply != ReplyState.None) {
            CheckInReplyBubble((state.reply as? ReplyState.Shown)?.reply, onOpen = { onEvent(CheckInEvent.OpenCoach) })
        }
        val today = state.today
        if (today == null || state.editing) {
            CheckInFormSections(state.form(stringResource(R.string.today)), onEvent)
        } else {
            SurfaceCard(Modifier.testTag("check-in-today"), contentPadding = spacing.lg) {
                CheckInSummary(today, state.zone)
                TextButton(
                    onClick = { onEvent(CheckInEvent.Edit) },
                    contentPadding = PaddingValues(vertical = spacing.sm),
                    modifier = Modifier.padding(top = spacing.xs).testTag("check-in-edit"),
                ) {
                    Text(stringResource(R.string.edit_todays_check_in), color = KhepriTheme.colors.signal)
                }
            }
        }
        if (state.earlier.isNotEmpty()) {
            EarlierCheckIns(
                state.earlier,
                state.deleting,
                state.zone,
                onEdit = { onEvent(CheckInEvent.EditEarlier(it)) },
                onDelete = { onEvent(CheckInEvent.DeleteEarlier(it)) },
            )
        }
    }
}

/**
 * Save is at the foot of the form, and what a save earns is at the top of the page. With earlier days under the form
 * the page stays long enough to keep its place, so once the form gives way to what was filed it goes back up.
 */
@Composable
private fun ReturnToTopOnceFiled(showsForm: Boolean, scroll: ScrollState) {
    val reduceMotion = LocalReduceMotion.current
    var hadForm by remember { mutableStateOf(showsForm) }
    LaunchedEffect(showsForm) {
        val filed = hadForm && !showsForm
        hadForm = showsForm
        if (filed) if (reduceMotion) scroll.scrollTo(0) else scroll.animateScrollTo(0)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CheckInTopBar(title: String, presentation: CheckInPresentation, onEvent: (CheckInEvent) -> Unit) {
    when (presentation) {
        CheckInPresentation.Section -> SectionTopBar(title, onBack = { onEvent(CheckInEvent.Back) })
        CheckInPresentation.Sheet ->
            TopAppBar(
                title = { Text(title) },
                actions = {
                    TextButton(onClick = { onEvent(CheckInEvent.Done) }, modifier = Modifier.testTag("check-in-done")) {
                        Text(
                            stringResource(R.string.done),
                            color = KhepriTheme.colors.signal,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
                windowInsets = WindowInsets(0),
                colors = sectionTopBarColors(),
            )
    }
}
