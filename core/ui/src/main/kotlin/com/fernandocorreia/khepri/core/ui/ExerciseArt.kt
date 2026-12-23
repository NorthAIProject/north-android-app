package com.fernandocorreia.khepri.core.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import kotlinx.coroutines.delay

/**
 * The movement drawn natively from the catalog's path data, its poses played as a loop. Still, on the first pose, when
 * [playing] is false or the phone removes animations; a plain figure when there is nothing to draw. Square.
 */
@Composable
public fun ExerciseArt(art: ExerciseArtwork?, modifier: Modifier = Modifier, playing: Boolean = true) {
    val poses = remember(art) { art?.poses().orEmpty() }
    val color = KhepriTheme.colors.signal
    if (art == null || poses.isEmpty()) {
        Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
            Icon(
                painterResource(R.drawable.ic_fitness),
                contentDescription = null,
                tint = color,
                modifier = Modifier.fillMaxSize(PLAIN_FIGURE).size(PLAIN_FIGURE_MAX.dp),
            )
        }
        return
    }
    val moves = playing && !LocalReduceMotion.current && poses.size > 1
    var shown by remember(poses, moves) { mutableIntStateOf(0) }
    LaunchedEffect(poses, moves) {
        while (moves) {
            delay(BEAT_MS)
            shown = (shown + 1) % poses.size
        }
    }
    // A short fade reads as a step between poses; a long one leaves two ghosted poses on screen.
    Crossfade(shown, modifier.aspectRatio(1f), animationSpec = tween(FADE_MS)) { index ->
        Canvas(Modifier.fillMaxSize()) {
            scale(size.minDimension / art.size, pivot = Offset.Zero) { drawPath(poses[index], color) }
        }
    }
}

/** A frame that does not parse is left out: two good poses still show the movement. */
internal fun ExerciseArtwork.poses(): List<Path> =
    if (size <= 0) emptyList()
    else
        frames
            .mapNotNull { data ->
                try {
                    // Not Compose's parser: on Android 9 it counts a relative move after a "z" from the last point
                    // drawn, not from the shape's start, and most drawings come out with lines missing.
                    PathParser.createPathFromPathData(data).asComposePath().apply { fillType = PathFillType.EvenOdd }
                } catch (expected: RuntimeException) {
                    null
                }
            }
            .filterNot { it.isEmpty }

/** Each pose holds this long, as on iOS and the web. */
internal const val BEAT_MS = 900L
private const val FADE_MS = 120
private const val PLAIN_FIGURE = 0.5f
private const val PLAIN_FIGURE_MAX = 96

@Preview
@Composable
private fun ExerciseArtPreview() {
    KhepriTheme {
        ExerciseArt(ExerciseArtwork(24, listOf("M12 2L22 22H2Z"), credit = ""), Modifier.size(96.dp), playing = false)
    }
}
