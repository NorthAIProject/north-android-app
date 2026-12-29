package com.fernandocorreia.khepri.feature.wellbeing.ui.care

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.AddButton
import com.fernandocorreia.khepri.core.ui.AmountField
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.FieldAndButton
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.busy
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Drink
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Water
import java.time.ZoneId

/** The day's water against its target, two ways to add to it, and the drinks behind it. */
@Composable
internal fun WaterSection(
    water: Water,
    state: CareUiState,
    onEvent: (CareEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedSection(modifier, header = stringResource(R.string.water)) {
        ControlRow {
            Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
                WaterTotal(water)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
                    verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                ) {
                    WATER_PRESETS.forEach { ml ->
                        OutlinedButton(
                            onClick = { onEvent(CareEvent.Drink(ml)) },
                            enabled = state.canDrink,
                            modifier = Modifier.testTag("care-water-$ml"),
                        ) {
                            Text(stringResource(R.string.x_ml_2, ml))
                        }
                    }
                }
            }
        }
        ControlRow { OtherAmount(state, onEvent) }
        RefusalRow(state, CarePart.Water)
        water.drinks.forEach { drink ->
            key(drink.id) { DrinkRow(drink, state.zone, enabled = drink.id !in state.pending, onEvent) }
        }
    }
}

@Composable
private fun WaterTotal(water: Water) {
    val spoken = stringResource(R.string.x_of_x_millilitres, water.totalMl, water.targetMl)
    val filled = water.totalMl.toFloat() / water.targetMl.coerceAtLeast(1)
    Column(
        Modifier.testTag("care-water-total").clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
            itemVerticalAlignment = Alignment.Bottom,
        ) {
            Text(
                wholeNumber(water.totalMl.toDouble()),
                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Light,
            )
            Text(
                stringResource(R.string.of_amount_ml, wholeNumber(water.targetMl.toDouble())),
                style = MaterialTheme.typography.bodyLarge,
                color = KhepriTheme.colors.mutedForeground,
            )
        }
        LinearProgressIndicator(
            progress = { filled.coerceIn(0f, 1f) },
            color = KhepriTheme.colors.dayWater,
            trackColor = KhepriTheme.colors.muted,
            gapSize = 0.dp,
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun OtherAmount(state: CareUiState, onEvent: (CareEvent) -> Unit) {
    FieldAndButton(
        field = { width ->
            AmountField(
                state.amount,
                stringResource(R.string.ml),
                { onEvent(CareEvent.Amount(it)) },
                "care-amount",
                width,
            )
        },
        button = {
            AddButton(
                stringResource(R.string.add),
                { onEvent(CareEvent.DrinkAmount) },
                enabled = state.canDrink && state.amountMl != null,
                tag = "care-amount-add",
            )
        },
    )
}

@Composable
private fun DrinkRow(drink: Drink, zone: ZoneId, enabled: Boolean, onEvent: (CareEvent) -> Unit) {
    val amount = stringResource(R.string.x_ml, drink.ml)
    val undo =
        RowAction(stringResource(R.string.undo), R.drawable.ic_delete, "care-undo-drink", destructive = true) {
            onEvent(CareEvent.UndoDrink(drink.id))
        }
    ActionRow(amount, listOf(undo), "care-drink-${drink.id}", Modifier.busy(!enabled), enabled = enabled) {
        Text(amount, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            timeOfDay(drink.at, zone),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
        )
    }
}

private val WATER_PRESETS = listOf(250, 500)
