package com.fernandocorreia.khepri.feature.widgets.ui.content

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** The sizes from [size] down to [least], which is a size on the screen whatever the text size setting. */
private fun Context.sizes(size: TextUnit, least: Dp): Sequence<Float> {
    val floor = least.value * resources.displayMetrics.density - ROUNDING
    return generateSequence(size.value) { it - STEP }.takeWhile { it > 0 && pixels(it) >= floor }
}

private fun Context.pixels(sp: Float) =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics)

/** The largest size from [size] down to [least] at which [text] takes [lines] of [room] and no word is broken. */
internal fun Context.fitting(text: String, size: TextUnit, room: Dp, lines: Int, least: Dp): TextUnit? {
    val width = (room.value * resources.displayMetrics.density).toInt()
    if (width <= 0) return null
    val paint = TextPaint().apply { typeface = widest }
    return sizes(size, least)
        .firstOrNull { sp ->
            paint.textSize = pixels(sp)
            text.split(' ').all { paint.measureText(it) <= width } &&
                StaticLayout.Builder.obtain(text, 0, text.length, paint, width).build().lineCount <= lines
        }
        ?.sp
}

/** As [fitting], or [least] when even that is too large: the end is then cut off. */
internal fun Context.shrunk(text: String, size: TextUnit, room: Dp, lines: Int, least: Dp): TextUnit =
    fitting(text, size, room, lines, least) ?: sizes(size, least).lastOrNull()?.sp ?: size

/** Before Android 12 Glance draws medium text bold. */
private val widest: Typeface
    get() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Typeface.create("sans-serif-medium", Typeface.NORMAL)
        else Typeface.DEFAULT_BOLD

private const val STEP = 0.5f
private const val ROUNDING = 0.01f
