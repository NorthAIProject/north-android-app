package com.fernandocorreia.khepri.core.ui

import android.graphics.BitmapFactory
import android.graphics.Color as Pixel
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h480dp-mdpi")
class PictureTakerTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `a picture has its own size and text size, whatever the phone's`() {
        lateinit var taker: PictureTaker
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                Box(Modifier.fillMaxSize()) {
                    taker = rememberPictureTaker()
                    PictureFrame(taker, ShareCardSize, SHARE_CARD_SCALE) {
                        Box(Modifier.fillMaxSize().background(Color.Red).testTag("frame")) {
                            // A tenth of the width in text units: a tenth of the picture while a sp is a dp.
                            val tenth = with(LocalDensity.current) { 36.sp.toDp() }
                            Box(Modifier.align(Alignment.TopStart).size(tenth).background(Color.Blue))
                        }
                    }
                }
            }
        }
        // A test draws only when it is looked at.
        compose.onRoot().captureToImage()
        val png = requireNotNull(runBlocking { taker.png() })
        val picture = BitmapFactory.decodeByteArray(png, 0, png.size)
        assertEquals(1080 to 1350, picture.width to picture.height)
        assertEquals(Pixel.BLUE, picture.getPixel(107, 107))
        assertEquals(Pixel.RED, picture.getPixel(109, 109))
        assertEquals(Pixel.RED, picture.getPixel(1079, 1349))
        compose.onAllNodesWithTag("frame").assertCountEquals(0)
    }
}
