package com.fernandocorreia.khepri.feature.progress.ui.fitness

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.catalogWords
import com.fernandocorreia.khepri.core.ui.groupedText
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.CalorieGoal
import com.fernandocorreia.khepri.feature.progress.domain.model.FitnessBody
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import com.fernandocorreia.khepri.feature.progress.ui.components.BlockContent
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.RefreshError
import kotlin.math.roundToInt

/** The name of a card, a quiet [detail] and what it opens. */
@Composable
internal fun CardHeader(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    action: String? = null,
    onAction: () -> Unit = {},
    tag: String = "",
) {
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        FlowRow(Modifier.weight(1f), Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Eyebrow(title, Modifier.semantics { heading() })
            detail?.let { QuietText(it) }
        }
        action?.let {
            TextButton(
                onAction,
                Modifier.heightIn(min = 48.dp).testTag(tag),
                contentPadding = PaddingValues(start = 12.dp),
            ) {
                Text(it, color = KhepriTheme.colors.signalText)
            }
        }
    }
}

/** Why there is nothing from the phone. */
@Composable
internal fun HealthConnectCard(text: String, modifier: Modifier = Modifier) {
    SurfaceCard(modifier.testTag("fitness-nothing")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Eyebrow(stringResource(R.string.health_connect), Modifier.semantics { heading() })
            BodyText(text, quiet = true)
        }
    }
}

/** iOS `WeightGoalCard`. Unlike there, a weight that did not load is not called missing. */
@Composable
internal fun WeightAndGoal(
    body: StatsBlock<FitnessBody>,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SurfaceCard(modifier.testTag("fitness-body")) {
        CardHeader(
            stringResource(R.string.weight),
            action = stringResource(R.string.log_weight),
            onAction = onOpen,
            tag = "fitness-log-weight",
        )
        body.refreshError?.let { RefreshError(it, "fitness-body") }
        BlockContent(body, "fitness-body", onRetry) { known ->
            Column {
                val weight = known.weightKg
                if (weight == null) Missing(stringResource(R.string.no_weight_logged_yet))
                else BigValue(stringResource(R.string.x_kg, upToOneDecimal(weight, appLocale())))
                HorizontalDivider(Modifier.padding(top = 14.dp, bottom = 6.dp), color = KhepriTheme.colors.hairline)
                Goal(known.goal, onOpen)
            }
        }
    }
}

@Composable
private fun ColumnScope.Goal(goal: CalorieGoal?, onOpen: () -> Unit) {
    CardHeader(
        stringResource(R.string.goal),
        action = stringResource(if (goal == null) R.string.set_goal else R.string.change),
        onAction = onOpen,
        tag = "fitness-goal",
    )
    if (goal == null) {
        Missing(stringResource(R.string.no_active_weight_goal))
        return
    }
    Text(goalName(goal.kind), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    BodyText(
        groupedText(R.string.x_kcal_a_day_x_g_protein, goal.calories.roundToInt(), goal.proteinG.roundToInt()),
        quiet = true,
    )
}

/** The calculator's three goals; one this build does not know shows as itself, tidied. */
@Composable
private fun goalName(kind: String): String =
    when (kind) {
        "cutting" -> stringResource(R.string.cutting)
        "maintenance" -> stringResource(R.string.maintenance)
        "bulking" -> stringResource(R.string.bulking)
        else -> catalogWords(kind)
    }

@Composable
private fun Missing(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = KhepriTheme.colors.mutedForeground)
}

@Composable
internal fun BigValue(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier,
        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.SemiBold,
    )
}
