package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.domain.model.DaySleep
import java.time.Duration

/** The order the sleep sheet lists stages in. */
internal val STAGE_ORDER: List<String> = listOf(DEEP, REM, CORE, AWAKE)

/** The hypnogram row a stage sits on: awake on top, deep (and a stage this build does not know) at the bottom. */
internal fun stageRow(stage: String): Int =
    when (stage) {
        AWAKE -> 0
        REM -> 1
        CORE -> 2
        else -> STAGE_ROWS - 1
    }

/** A stage's name; a stage this build does not know is named awake, as iOS. */
@StringRes
internal fun stageName(stage: String): Int =
    when (stage) {
        DEEP -> R.string.deep
        REM -> R.string.rem
        CORE -> R.string.core
        else -> R.string.awake
    }

@Composable
@ReadOnlyComposable
internal fun stageColor(stage: String): Color {
    val colors = KhepriTheme.colors
    return when (stage) {
        DEEP -> colors.daySleep
        REM -> colors.dayStand
        CORE -> colors.dayWater
        else -> colors.dayMove
    }
}

/** One hypnogram bar: [start] and [width] are shares of the night, 0..1. */
internal data class HypnogramBlock(val stage: String, val row: Int, val start: Double, val width: Double)

/**
 * iOS `DayMath.hypnogram`: the night's blocks spread across its first start to its last end. Empty for a manual log.
 */
internal fun hypnogram(sleep: DaySleep): List<HypnogramBlock> {
    val start = sleep.blocks.minOfOrNull { it.start }
    val end = sleep.blocks.maxOfOrNull { it.end }
    val total = if (start != null && end != null) Duration.between(start, end).toMillis().toDouble() else 0.0
    if (start == null || total <= 0) return emptyList()
    return sleep.blocks.map { block ->
        HypnogramBlock(
            stage = block.stage,
            row = stageRow(block.stage),
            start = Duration.between(start, block.start).toMillis() / total,
            width = Duration.between(block.start, block.end).toMillis() / total,
        )
    }
}

internal const val STAGE_ROWS = 4
private const val DEEP = "deep"
private const val REM = "rem"
private const val CORE = "core"
private const val AWAKE = "awake"
