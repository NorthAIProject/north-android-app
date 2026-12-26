package com.fernandocorreia.khepri.core.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Takes what a [PictureFrame] draws as a picture. */
public class PictureTaker internal constructor(internal val layer: GraphicsLayer) {
    /** The picture as a PNG; null before the frame has been drawn, or when it cannot be. */
    public suspend fun png(): ByteArray? {
        if (layer.size == IntSize.Zero) return null
        val drawn = layer.toImageBitmap().asAndroidBitmap()
        return withContext(Dispatchers.Default) {
            // On the phone the layer comes back as a hardware bitmap, which is read before it is written.
            val picture = drawn.copy(Bitmap.Config.ARGB_8888, false) ?: return@withContext null
            val png = ByteArrayOutputStream()
            if (picture.compress(Bitmap.CompressFormat.PNG, BEST, png)) png.toByteArray() else null
        }
    }

    private companion object {
        const val BEST = 100
    }
}

@Composable
public fun rememberPictureTaker(): PictureTaker {
    val layer = rememberGraphicsLayer()
    return remember(layer) { PictureTaker(layer) }
}

/**
 * Draws [content] at [size] for [taker] alone (iOS `ImageRenderer`): it takes no room, is never on screen and TalkBack
 * does not find it. A dp is [scale] pixels and text its plain size on every phone, so every shared picture looks the
 * same.
 */
@Composable
public fun PictureFrame(
    taker: PictureTaker,
    size: DpSize,
    scale: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalDensity provides Density(scale.toFloat(), fontScale = 1f)) {
        Box(
            modifier
                .layout { measurable, _ ->
                    val card = measurable.measure(Constraints.fixed(size.width.roundToPx(), size.height.roundToPx()))
                    layout(0, 0) { card.place(0, 0) }
                }
                .drawWithContent {
                    taker.layer.record(IntSize(this.size.width.toInt(), this.size.height.toInt())) {
                        this@drawWithContent.drawContent()
                    }
                }
                .clearAndSetSemantics {}
        ) {
            content()
        }
    }
}
