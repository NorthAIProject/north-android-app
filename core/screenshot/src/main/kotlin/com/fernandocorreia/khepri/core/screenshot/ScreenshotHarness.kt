package com.fernandocorreia.khepri.core.screenshot

import android.annotation.SuppressLint
import android.content.res.Configuration
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.dropbox.differ.SimpleImageComparator
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.ThresholdValidator
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import java.util.Locale

/**
 * Draws one composition in [KhepriTheme] with the [appearance], [fontScale] and [language] it is given, and captures it
 * to `src/test/screenshots/<name>.png` in the module under test. It starts in Light, en and 1.0 and changes from there:
 * a composition that started in Dark drew an empty window, and a second `setContent` in one test drew blank frames. So
 * call [show] once per test, then change the settings or the state the content reads, then [capture].
 */
public class ScreenshotHarness(private val compose: ComposeContentTestRule) {
    public var appearance: Appearance by mutableStateOf(Appearance.Light)
    public var fontScale: Float by mutableFloatStateOf(1f)
    public var language: String by mutableStateOf("en")

    public fun show(content: @Composable () -> Unit) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                InLocale(language) { KhepriTheme(appearance) { content() } }
            }
        }
        compose.waitForIdle()
    }

    public fun capture(name: String) {
        awaitDrawn(name) { compose.onRoot().captureRoboImage(it, roborazziOptions = PROBE) }
        if (isNew(name)) return compose.onRoot().captureRoboImage(newGolden(name), roborazziOptions = PROBE)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    /**
     * Captures every window as the screen shows them, so a bottom sheet or a dialog is drawn with its own chrome
     * (handle, corners, scrim, insets) over the screen below; [capture] sees only the first window.
     */
    @OptIn(ExperimentalRoborazziApi::class)
    public fun captureScreen(name: String) {
        awaitDrawn(name) { captureScreenRoboImage(it, roborazziOptions = PROBE) }
        if (isNew(name)) return captureScreenRoboImage(newGolden(name), roborazziOptions = PROBE)
        captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    private fun isNew(name: String) = !File("src/test/screenshots/$name.png").exists()

    private fun newGolden(name: String) = File("build/outputs/roborazzi/new/$name.png").also { it.parentFile?.mkdirs() }

    /**
     * On a busy machine a window can be captured before its content is drawn: one flat colour, its own background. So
     * the same capture is tried first, with a redraw after each miss, until it shows more than that. It stays empty
     * without one. A screen that never draws fails here, so no run records an empty golden.
     */
    private fun awaitDrawn(name: String, probe: (File) -> Unit) {
        val file = File.createTempFile("probe", ".png")
        try {
            repeat(DRAW_ATTEMPTS) {
                compose.waitForIdle()
                probe(file)
                if (!isFlat(file)) return
                println("ScreenshotHarness: nothing drawn yet, attempt ${it + 1}")
                redraw()
            }
            error("$name: nothing drawn after $DRAW_ATTEMPTS attempts")
        } finally {
            file.delete()
        }
    }

    /** The other theme and back: every colour is drawn again, and nothing is laid out or loses its state. */
    private fun redraw() {
        val wanted = appearance
        appearance = if (wanted == Appearance.Dark) Appearance.Light else Appearance.Dark
        compose.waitForIdle()
        appearance = wanted
        compose.waitForIdle()
    }

    private fun isFlat(file: File): Boolean {
        // Not decodeFile: it reads through Android, where the app's own StrictMode forbids it on the main thread.
        val png = file.readBytes()
        val image = BitmapFactory.decodeByteArray(png, 0, png.size)
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        return pixels.all { it == pixels[0] }
    }

    private companion object {
        const val DRAW_ATTEMPTS = 5

        /** Always writes its file, whether the run records or verifies. */
        @OptIn(ExperimentalRoborazziApi::class) val PROBE = RoborazziOptions(taskType = RoborazziTaskType.Record)

        /**
         * Linux and macOS antialias a curve up to 2 levels in 255 apart per channel (measured on CI), just over
         * Roborazzi's 0.007. Two levels on all four channels are 0.0157; no pixel may differ by more.
         */
        val OPTIONS =
            RoborazziOptions(
                compareOptions =
                    RoborazziOptions.CompareOptions(
                        imageComparator = SimpleImageComparator(maxDistance = 0.016F),
                        resultValidator = ThresholdValidator(0F),
                    )
            )
    }
}

// Screenshot tests only: no app bundle ever ships this locale switch.
@SuppressLint("AppBundleLocaleChanges")
@Composable
private fun InLocale(tag: String, content: @Composable () -> Unit) {
    val base = LocalContext.current
    val configuration = Configuration(LocalConfiguration.current).apply { setLocale(Locale.forLanguageTag(tag)) }
    val localized = base.createConfigurationContext(configuration)
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalConfiguration provides configuration,
        LocalResources provides localized.resources,
        content = content,
    )
}
