package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.domain.model.Day

/**
 * iOS `DayCardView`'s frame: the kind's icon and title in its colour, a quiet [meta] on the right, then [content]. The
 * whole card is one button and one accessibility element.
 */
@Composable
internal fun DayCard(
    kind: DayCardKind,
    meta: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    SurfaceCard(
        modifier =
            modifier
                .heightIn(min = CARD_MIN_HEIGHT)
                .semantics(mergeDescendants = true) {}
                .clickable(role = Role.Button, onClick = onClick)
                .testTag("day-card-${kind.tag}"),
        contentPadding = KhepriTheme.spacing.md,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(kind.icon),
                contentDescription = null,
                tint = kind.color,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                stringResource(kind.title),
                style = MaterialTheme.typography.titleSmall,
                color = kind.color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // The title wins the line; the meta shrinks into what is left.
            Spacer(Modifier.width(4.dp))
            ShrinkingText(
                meta,
                MaterialTheme.typography.labelMedium,
                color = KhepriTheme.colors.mutedForeground,
                fontWeight = null,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.size(10.dp))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
    }
}

/** The quiet text at the top right of a card, as iOS `DayCardView.meta`. */
@Composable
internal fun cardMeta(kind: DayCardKind, day: Day): String =
    when (kind) {
        // iOS interpolates the number into "%d kcal" with the language's grouping ("1,750 kcal"); %d here would not.
        DayCardKind.Food -> "${wholeNumber(day.food.calories)} ${stringResource(R.string.kcal)}"
        DayCardKind.Workouts -> day.workouts.count.toString()
        DayCardKind.Sleep -> day.sleep?.quality?.let { outOfFive(it) }.orEmpty()
        DayCardKind.Fast -> day.fast?.let { phaseName(it.phase) }?.let { stringResource(it) }.orEmpty()
        DayCardKind.Streak -> stringResource(R.string.level_x, day.level)
        DayCardKind.Water,
        DayCardKind.Activity,
        DayCardKind.Nutrients -> ""
    }

/**
 * One line that shrinks to fit instead of clipping, down to [MIN_SHRINK]'s share of [style]'s size. The colour comes
 * from [color] or, unset, the surrounding content colour, so it reads in dark mode.
 */
@Composable
internal fun ShrinkingText(
    text: AnnotatedString,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = FontWeight.SemiBold,
    textAlign: TextAlign? = null,
) {
    val size = style.fontSize.takeIf(TextUnit::isSpecified) ?: DEFAULT_SIZE
    Text(
        text,
        modifier = modifier,
        color = color,
        style = style,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign ?: TextAlign.Unspecified,
        autoSize = TextAutoSize.StepBased(minFontSize = size * MIN_SHRINK, maxFontSize = size, stepSize = 1.sp),
    )
}

@Composable
internal fun ShrinkingText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = FontWeight.SemiBold,
    textAlign: TextAlign? = null,
) {
    ShrinkingText(AnnotatedString(text), style, modifier, color, fontWeight, textAlign)
}

private val CARD_MIN_HEIGHT = 150.dp
private const val MIN_SHRINK = 0.6f
private val DEFAULT_SIZE = 16.sp

@Preview
@Composable
private fun DayCardPreview() {
    KhepriTheme {
        DayCard(DayCardKind.Water, meta = "", onClick = {}) {
            ShrinkingText("1,550", MaterialTheme.typography.headlineMedium)
        }
    }
}
