package com.fernandocorreia.khepri.feature.workout.ui.entry

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.workout.domain.model.LiftMath
import com.fernandocorreia.khepri.feature.workout.ui.components.weightUnit
import java.text.NumberFormat
import java.util.Locale

/** What is on the bar: typed, or a plate at a time. */
@Composable
internal fun WeightRow(state: SetEntryUiState, onEvent: (SetEntryEvent) -> Unit, modifier: Modifier = Modifier) {
    val unit = weightUnit(state.imperial)
    val step = upToOneDecimal(state.step, appLocale())
    GroupedRow(modifier) {
        StepButton(R.drawable.ic_remove, stringResource(R.string.take_off_x_x, step, unit), "weight-less") {
            onEvent(SetEntryEvent.StepWeight(up = false))
        }
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WeightField(state, { onEvent(SetEntryEvent.Weight(it)) }, Modifier.weight(1f, fill = false))
            Text(
                unit,
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        StepButton(R.drawable.ic_add, stringResource(R.string.add_x_x, step, unit), "weight-more") {
            onEvent(SetEntryEvent.StepWeight(up = true))
        }
    }
    if (state.isTooHeavy) {
        GroupedRow {
            Text(
                stringResource(
                    R.string.workout_weight_too_heavy,
                    upToOneDecimal(LiftMath.shown(LiftMath.MOST_KG, state.imperial), appLocale()),
                    unit,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.destructive,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun WeightField(state: SetEntryUiState, onType: (String) -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(if (state.imperial) R.string.weight_in_pounds else R.string.weight_in_kilograms)
    val focus = LocalFocusManager.current
    // Read here, not after the `?:` below: a composable call that goes away on the first digit makes the field anew.
    val locale = appLocale()
    val style =
        MaterialTheme.typography.displayMedium.copy(
            color = KhepriTheme.colors.foreground,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    // No weight yet is an empty field: with a 0 in it, a tap in front of that and "20" make 200.
    val text = state.typed ?: if (state.stepped > 0) typedWeight(state.stepped, locale) else ""
    BasicTextField(
        value = text,
        onValueChange = { if (it.length <= MOST_TYPED) onType(it) },
        modifier =
            modifier
                .widthIn(min = 64.dp)
                .width(IntrinsicSize.Min)
                .semantics { contentDescription = label }
                .testTag("set-weight"),
        enabled = state.isLoaded,
        textStyle = style,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        singleLine = true,
        cursorBrush = SolidColor(KhepriTheme.colors.signal),
        decorationBox = { field ->
            Box(contentAlignment = Alignment.Center) {
                if (text.isEmpty()) {
                    Text(
                        typedWeight(0.0, locale),
                        Modifier.clearAndSetSemantics {},
                        style = style.copy(color = KhepriTheme.colors.mutedForeground),
                    )
                }
                field()
            }
        },
    )
}

@Composable
private fun StepButton(@DrawableRes icon: Int, label: String, tag: String, onClick: () -> Unit) {
    FilledTonalIconButton(
        onClick,
        Modifier.testTag(tag),
        colors =
            IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = KhepriTheme.colors.muted,
                contentColor = KhepriTheme.colors.foreground,
            ),
    ) {
        Icon(painterResource(icon), label)
    }
}

/** A weight as it is typed: the language's decimal mark and no grouping, which would read back as one. */
internal fun typedWeight(value: Double, locale: Locale): String =
    NumberFormat.getNumberInstance(locale)
        .apply {
            maximumFractionDigits = 1
            isGroupingUsed = false
        }
        .format(value)

private const val MOST_TYPED = 7
