package com.fernandocorreia.khepri.core.ui.medal

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The face and the rim of a coin. */
@Immutable internal data class MedalColors(val face: Color, val rim: Color)

internal fun medalColors(area: String): MedalColors =
    MedalCatalog.areas[area] ?: MedalCatalog.areas.getValue(MedalCatalog.FALLBACK_AREA)

/** Greyed by the colours themselves: a colour filter over a layer needs a newer Android than ours. */
internal fun MedalColors.locked(locked: Boolean): MedalColors =
    if (locked) MedalColors(face.greyed(), rim.greyed()) else this

private fun Color.greyed(): Color {
    val grey = RED_LIGHT * red + GREEN_LIGHT * green + BLUE_LIGHT * blue
    fun toward(channel: Float) = channel + (grey - channel) * MedalCatalog.LOCKED_GREY
    return Color(toward(red), toward(green), toward(blue), alpha)
}

/** The metal of the rim, from its lit edge. */
internal fun MedalColors.shine(): Array<Pair<Float, Color>> =
    arrayOf(0f to Color.White, RIM_STOP to rim, FACE_STOP to face, 1f to rim)

private const val RIM_STOP = 0.35f
private const val FACE_STOP = 0.7f

/** How bright each channel looks. */
private const val RED_LIGHT = 0.2126f
private const val GREEN_LIGHT = 0.7152f
private const val BLUE_LIGHT = 0.0722f
