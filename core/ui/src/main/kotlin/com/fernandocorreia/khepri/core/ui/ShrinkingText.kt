package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/**
 * Text that shrinks to fit [maxLines] instead of clipping, down to [minShrink]'s share of [style]'s size. The colour
 * comes from [color] or, unset, the surrounding content colour, so it reads in dark mode.
 */
@Composable
public fun ShrinkingText(
    text: AnnotatedString,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = FontWeight.SemiBold,
    textAlign: TextAlign? = null,
    minShrink: Float = MIN_SHRINK,
    maxLines: Int = 1,
) {
    val size = style.fontSize.takeIf(TextUnit::isSpecified) ?: DEFAULT_SIZE
    Text(
        text,
        modifier = modifier,
        color = color,
        style = style,
        fontWeight = fontWeight,
        maxLines = maxLines,
        softWrap = maxLines > 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign ?: TextAlign.Unspecified,
        autoSize = TextAutoSize.StepBased(minFontSize = size * minShrink, maxFontSize = size, stepSize = 1.sp),
    )
}

@Composable
public fun ShrinkingText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = FontWeight.SemiBold,
    textAlign: TextAlign? = null,
    minShrink: Float = MIN_SHRINK,
    maxLines: Int = 1,
) {
    ShrinkingText(AnnotatedString(text), style, modifier, color, fontWeight, textAlign, minShrink, maxLines)
}

private const val MIN_SHRINK = 0.6f
private val DEFAULT_SIZE = 16.sp
