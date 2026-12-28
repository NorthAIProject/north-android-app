package com.fernandocorreia.khepri.core.ui.medal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.Appearance
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** iOS `MedalsTests`. What the file itself must hold is checked where it is turned into code, in `tools/`. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class MedalsTest {
    @get:Rule val compose = createComposeRule()

    private val shots = ScreenshotHarness(compose)

    /** The area of each badge, as the server's catalogue has it, does not matter here: every colour is shown. */
    private val areas = MedalCatalog.areas.keys.toList()

    @Test
    fun `every badge has its glyph and every area its colours`() {
        shots.show {
            FlowRow(
                Modifier.background(KhepriTheme.colors.background).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MedalCatalog.glyphs.keys.forEachIndexed { index, badge ->
                    CoinMedal(badge, areas[index % areas.size], 60.dp)
                }
            }
        }
        shots.capture("medals")
        shots.appearance = Appearance.Dark
        shots.capture("medals_dark")
    }

    @Test
    fun `locked, unknown and monthly coins`() {
        shots.show {
            FlowRow(
                Modifier.background(KhepriTheme.colors.background).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CoinMedal("workouts_1", "training", 100.dp, locked = true)
                CoinMedal("badge_from_the_future", "telepathy", 100.dp)
                MonthlyCoin("2026-10", target = 12, size = 100.dp)
                MonthlyCoin("2026-10", target = 150, size = 100.dp)
                MonthlyCoin("2026-10", target = 12, size = 100.dp, locked = true)
                Row {
                    MonthlyCoin("2026-10", target = 12, size = 36.dp)
                    MonthlyCoin("nonsense", target = 12, size = 36.dp)
                }
            }
        }
        shots.capture("medals_other")
        shots.appearance = Appearance.Dark
        shots.language = "pt-PT"
        shots.fontScale = 2f
        shots.capture("medals_other_dark_2x_pt_pt")
    }

    @Test
    fun `every glyph parses`() {
        MedalCatalog.glyphs.forEach { (badge, paths) -> assertEquals(badge, paths.size, glyphOf(badge).size) }
        assertTrue(glyphOf("badge_from_the_future").isEmpty())
    }

    @Test
    fun `an unknown area falls back to slate`() {
        assertEquals(MedalCatalog.areas["body"], medalColors("telepathy"))
        assertNotEquals(medalColors("training"), medalColors("telepathy"))
    }

    @Test
    fun `the month is short and in capitals`() {
        fun label(month: String, language: String) = monthLabel(month, Locale.forLanguageTag(language))
        assertEquals("OCT", label("2026-10", "en"))
        assertEquals("OUT", label("2026-10", "pt-PT"))
        assertEquals("OUT", label("2026-10", "pt-BR"))
        assertEquals("SEPT", label("2026-09", "es"))
        assertEquals("JAN", label("2026-01", "en"))
        assertEquals("", label("nonsense", "en"))
        assertEquals("", label("2026-13", "en"))
    }

    @Test
    fun `a target of three figures is smaller`() {
        assertEquals(34f, targetSize(99))
        assertEquals(25.5f, targetSize(100))
    }
}
