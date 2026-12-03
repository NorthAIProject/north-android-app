package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.ErrorState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.core.ui.perform
import com.fernandocorreia.khepri.feature.checkins.ui.R as CheckInsR
import com.fernandocorreia.khepri.feature.checkins.ui.components.CheckInReplyBubble
import com.fernandocorreia.khepri.feature.checkins.ui.components.CheckInStreakSection
import com.fernandocorreia.khepri.feature.checkins.ui.components.CheckInSummary

/**
 * More › Check-ins (`Route.Section("check-ins")`): the streak, then today's check-in, filed or to fill in. A nudge's or
 * a link's mood arrives as `ScreenAsk.CheckInMood` and presets the form. The week dots and the earlier days come in
 * Phase 3.
 */
@Composable
fun CheckInScreen(modifier: Modifier = Modifier, viewModel: CheckInViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    ConsumeAsks(pick = { (it as? ScreenAsk.CheckInMood)?.mood }) { viewModel.onEvent(CheckInEvent.PresetMood(it)) }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is CheckInEffect.Play -> view.perform(effect.haptic)
        }
    }
    CheckInContent(state, viewModel::onEvent, modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckInContent(state: CheckInUiState, onEvent: (CheckInEvent) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxSize().testTag("check-ins-screen"),
        color = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
    ) {
        Column {
            TopAppBar(
                title = { Text(stringResource(R.string.check_ins)) },
                navigationIcon = {
                    IconButton(onClick = { onEvent(CheckInEvent.Back) }) {
                        Icon(painterResource(CheckInsR.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = KhepriTheme.colors.background,
                        titleContentColor = KhepriTheme.colors.foreground,
                        navigationIconContentColor = KhepriTheme.colors.foreground,
                    ),
            )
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
    Column(
        Modifier.fillMaxSize()
            .imePadding()
            .testTag("check-ins-scroll")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.sm, bottom = spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
    ) {
        state.loadError?.let {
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
            CheckInFormSections(state, onEvent)
        } else {
            SurfaceCard(Modifier.testTag("check-in-today"), contentPadding = spacing.lg) {
                CheckInSummary(today)
                TextButton(
                    onClick = { onEvent(CheckInEvent.Edit) },
                    contentPadding = PaddingValues(vertical = spacing.sm),
                    modifier = Modifier.padding(top = spacing.xs).testTag("check-in-edit"),
                ) {
                    Text(stringResource(R.string.edit_todays_check_in), color = KhepriTheme.colors.signal)
                }
            }
        }
    }
}
