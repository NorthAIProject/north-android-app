package com.fernandocorreia.khepri.feature.progress.ui.insights

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock

@Composable
private fun Preview(state: InsightsUiState) {
    KhepriTheme { InsightsContent(state, onEvent = {}) }
}

@Preview @Composable private fun LoadingPreview() = Preview(InsightsUiState())

@Preview(heightDp = 1600) @Composable private fun ContentPreview() = Preview(previewInsights())

@Preview
@Composable
private fun EmptyPreview() {
    val content = previewInsights()
    val nothing = content.summary.value?.copy(scores = emptyList(), pinned = emptyList(), judged = 0, isEmpty = true)
    Preview(InsightsUiState(summary = nothing?.let { StatsBlock(Loadable.Content(it)) } ?: StatsBlock()))
}

@Preview
@Composable
private fun FailedPreview() =
    Preview(InsightsUiState(summary = StatsBlock(Loadable.Failed(AppError.Network(interrupted = false)))))
