package com.fernandocorreia.khepri.core.ui.medal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/**
 * One badge as a coin: a metal rim, a deep face in the colour of its [area] and a white glyph; grey and faded while
 * [locked]. An area this build does not know is slate, and a badge it does not know has no glyph.
 */
@Composable
public fun CoinMedal(badge: String, area: String, size: Dp, modifier: Modifier = Modifier, locked: Boolean = false) {
    val colors = medalColors(area).locked(locked)
    val glyph = remember(badge) { glyphOf(badge) }
    Canvas(modifier.size(size).alpha(if (locked) MedalCatalog.LOCKED_ALPHA else 1f)) {
        inMedalBox {
            coin(circle(MedalCatalog.RIM_RADIUS), colors)
            translate(MedalCatalog.GLYPH_OFFSET, MedalCatalog.GLYPH_OFFSET) {
                scale(MedalCatalog.GLYPH_SCALE, pivot = Offset.Zero) {
                    glyph.forEach { drawPath(it, Color.White, style = GlyphStroke) }
                }
            }
        }
    }
}

/** Draws in the units of [MedalCatalog.BOX], whatever the size. */
internal inline fun DrawScope.inMedalBox(crossinline draw: DrawScope.() -> Unit) {
    scale(size.minDimension / MedalCatalog.BOX, pivot = Offset.Zero) { draw() }
}

/** The rim, lit from its top left, and the face on it. */
internal fun DrawScope.coin(rim: Path, colors: MedalColors) {
    val box = rim.getBounds()
    drawPath(rim, Brush.linearGradient(*colors.shine(), start = box.topLeft, end = box.bottomRight))
    val face = circle(MedalCatalog.FACE_RADIUS)
    drawPath(face, colors.face)
    drawPath(face, MedalCatalog.edge, style = Stroke(MedalCatalog.EDGE_WIDTH))
}

/** A glyph the phone cannot parse is left out: the coin still reads by its colour. */
internal fun glyphOf(badge: String): List<Path> =
    MedalCatalog.glyphs[badge].orEmpty().mapNotNull { data ->
        try {
            // As ExerciseArt: Compose's own parser misplaces a relative move after a "z" on Android 9.
            PathParser.createPathFromPathData(data).asComposePath()
        } catch (expected: RuntimeException) {
            null
        }
    }

private fun circle(radius: Float) =
    Path().apply { addOval(Rect(Offset(MedalCatalog.BOX / 2, MedalCatalog.BOX / 2), radius)) }

private val GlyphStroke = Stroke(MedalCatalog.GLYPH_STROKE, cap = StrokeCap.Round, join = StrokeJoin.Round)

@Preview
@Composable
private fun CoinMedalPreview() {
    KhepriTheme {
        Row {
            CoinMedal("workouts_1", "training", 64.dp)
            CoinMedal("streak_30", "consistency", 64.dp, locked = true)
            CoinMedal("unknown", "unknown", 64.dp)
        }
    }
}
