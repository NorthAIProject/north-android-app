package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaPage
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyPage
import com.fernandocorreia.khepri.feature.progress.domain.model.CardioPage
import com.fernandocorreia.khepri.feature.progress.domain.model.CoachPage
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalsPage
import com.fernandocorreia.khepri.feature.progress.domain.model.MindPage
import com.fernandocorreia.khepri.feature.progress.domain.model.NutritionPage
import com.fernandocorreia.khepri.feature.progress.domain.model.PatternsPage
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepPage
import com.fernandocorreia.khepri.feature.progress.domain.model.SpendPage
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingPage
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockPage
import com.fernandocorreia.khepri.feature.progress.ui.insights.title
import com.fernandocorreia.khepri.feature.progress.ui.page.PushedPage
import com.fernandocorreia.khepri.feature.progress.ui.page.ReloadOnStart

@Composable
fun AreaScreen(viewModel: AreaViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReloadOnStart { viewModel.onEvent(AreaEvent.Reload) }
    AreaContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun AreaContent(state: AreaUiState, onEvent: (AreaEvent) -> Unit, modifier: Modifier = Modifier) {
    PushedPage(
        stringResource(state.area.title),
        onBack = { onEvent(AreaEvent.Back) },
        tag = "area",
        modifier = modifier,
    ) { inner ->
        BlockPage(
            state.page,
            refreshing = state.pulling,
            onRefresh = { onEvent(AreaEvent.Refresh) },
            onRetry = { onEvent(AreaEvent.Retry) },
            tag = "area",
            modifier = inner,
            failedTitle = stringResource(R.string.this_did_not_load),
        ) { page ->
            Page(page, state, onEvent)
        }
    }
}

@Composable
private fun Page(page: AreaPage, state: AreaUiState, onEvent: (AreaEvent) -> Unit) {
    val retryPart = { onEvent(AreaEvent.RetryPart) }
    val open = { route: Route -> onEvent(AreaEvent.Open(route)) }
    when (page) {
        is BodyPage -> BodyArea(page, state.trend, state.range, retryPart)
        is MindPage -> MindArea(page)
        is GoalsPage -> GoalsArea(page)
        is TrainingPage -> TrainingArea(page, state, retryPart, open)
        is NutritionPage -> NutritionArea(page, state.eating.value)
        is CoachPage -> CoachArea(page)
        is SpendPage -> SpendArea(page)
        is SleepPage -> SleepArea(page)
        is CardioPage -> CardioArea(page, state.zone, open)
        is PatternsPage -> PatternsArea(page)
    }
}
