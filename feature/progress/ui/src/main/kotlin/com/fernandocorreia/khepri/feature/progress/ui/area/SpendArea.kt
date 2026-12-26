package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.SpendLine
import com.fernandocorreia.khepri.feature.progress.domain.model.SpendPage
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.Figure
import com.fernandocorreia.khepri.feature.progress.ui.components.FigureGrid
import com.fernandocorreia.khepri.feature.progress.ui.components.Meter
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.compactText

@Composable
internal fun SpendArea(page: SpendPage) {
    GroupedSection {
        FigureGrid(
            listOf(
                Figure(stringResource(R.string.cost), page.totalCost),
                Figure(stringResource(R.string.generations), wholeNumber(page.generations.toDouble())),
                Figure(stringResource(R.string.tokens), compactText(page.totalTokens)),
            )
        )
    }
    if (page.surfaces.isEmpty() && page.models.isEmpty()) {
        GroupedSection(Modifier.testTag("area-empty")) {
            GroupedRow { BodyText(stringResource(R.string.nothing_generated_in_this_window), quiet = true) }
        }
    } else {
        Lines(stringResource(R.string.where), page.surfaces)
        Lines(stringResource(R.string.models), page.models)
    }
}

@Composable
private fun Lines(title: String, lines: List<SpendLine>) {
    if (lines.isEmpty()) return
    GroupedSection(header = title) {
        lines.forEach { line ->
            GroupedRow {
                Column(Modifier.weight(1f), Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                    Meter(line.label, line.cost, line.pct / PERCENT)
                    QuietText(
                        stringResource(R.string.x_generations_x_tokens, line.generations, compactText(line.tokens))
                    )
                }
            }
        }
    }
}

private const val PERCENT = 100.0
