package com.fernandocorreia.khepri.feature.widgets.ui

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.annotation.LayoutRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.core.common.GlanceSession
import com.fernandocorreia.khepri.core.screenshot.captureView
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.model.TapState
import com.fernandocorreia.khepri.feature.widgets.domain.model.WidgetFace
import com.fernandocorreia.khepri.feature.widgets.ui.content.CheckInContent
import com.fernandocorreia.khepri.feature.widgets.ui.content.TodayContent
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The widgets as a launcher draws them, two cells high: each picture is one column of them. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class WidgetScreenshotTest {
    private val activity =
        Robolectric.buildActivity(Activity::class.java).create().get().also {
            it.setTheme(android.R.style.Theme_DeviceDefault_NoActionBar)
        }

    private val planned = GlanceSession.Planned("Upper body", DayOfWeek.MONDAY, LocalTime.of(7, 30), isToday = true)
    private val glance = Glance(LocalDate.of(2026, 9, 21), DayNumbers(6, false, 1250, 2500), planned)
    private val day = WidgetFace.Day(glance)
    private val later =
        day.copy(glance.copy(session = planned.copy("Lower body and a longer name", DayOfWeek.WEDNESDAY, null, false)))
    private val done =
        day.copy(
            Glance(
                glance.date,
                DayNumbers(1, true, 2750, 2500),
                GlanceSession.Done("Upper A", Duration.ofMinutes(52)),
            )
        )

    private class Look(val night: Boolean = false, val fontScale: Float = 1f, val language: String = "en")

    private fun words(look: Look): Context {
        val configuration = Configuration(activity.resources.configuration)
        configuration.fontScale = look.fontScale
        configuration.setLocale(Locale.forLanguageTag(look.language))
        val night = if (look.night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        configuration.uiMode = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or night
        return ContextThemeWrapper(activity, android.R.style.Theme_DeviceDefault_DayNight).apply {
            applyOverrideConfiguration(configuration)
        }
    }

    /** [faces] under one another, each in the room a launcher would give it. */
    private fun draw(name: String, look: Look, faces: List<Pair<DpSize, @Composable (Context) -> Unit>>) {
        val context = words(look)
        val dp = context.resources.displayMetrics.density
        val sheet = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        sheet.setBackgroundColor(if (look.night) Color.BLACK else Color.LTGRAY)
        for ((size, content) in faces) {
            val cell = FrameLayout(context)
            val views = runBlocking {
                GlanceRemoteViews().compose(context, size) { content(context) }.remoteViews
            }
            cell.addView(views.apply(context, cell))
            val margin = (8 * dp).toInt()
            val place = LinearLayout.LayoutParams((size.width.value * dp).toInt(), (size.height.value * dp).toInt())
            place.setMargins(margin, margin, margin, margin)
            sheet.addView(cell, place)
        }
        capture(sheet, name)
    }

    private fun capture(sheet: LinearLayout, name: String) {
        activity.setContentView(sheet, LinearLayout.LayoutParams(WRAP, WRAP))
        val any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        sheet.measure(any, any)
        sheet.layout(0, 0, sheet.measuredWidth, sheet.measuredHeight)
        captureView(sheet, name)
    }

    private fun today(face: WidgetFace): @Composable (Context) -> Unit = { TodayContent(face, it) }

    private fun checkIn(face: WidgetFace): @Composable (Context) -> Unit = { CheckInContent(face, it) }

    private val small = DpSize(SMALL_WIDTH.dp, HEIGHT.dp)
    private val medium = DpSize(MEDIUM_WIDTH.dp, HEIGHT.dp)

    private val lowSmall = DpSize(SMALL_WIDTH.dp, LOW_HEIGHT.dp)
    private val lowMedium = DpSize(LEAST_MEDIUM_WIDTH.dp, LOW_HEIGHT.dp)

    private fun lows() =
        listOf(
            lowSmall to today(day),
            lowMedium to today(day),
            lowMedium to today(day.copy(tap = TapState.GlassNotSaved)),
            lowSmall to checkIn(day.copy(mood = 4)),
            lowMedium to checkIn(day.copy(mood = 4, tap = TapState.CheckInNotSaved)),
            lowSmall to checkIn(done),
        )

    @Test fun `as low as they go`() = draw("low", Look(), lows())

    @Test
    fun `as low as they go, large in Portuguese`() =
        draw("low_2x_pt_pt", Look(fontScale = 2f, language = "pt-PT"), lows())

    private fun todays() = listOf(small to today(day), medium to today(day), medium to today(done))

    private fun checkIns() =
        listOf(
            small to checkIn(day),
            small to checkIn(day.copy(mood = 4)),
            medium to checkIn(day.copy(mood = 4)),
            small to checkIn(done),
        )

    @Test fun `today, light`() = draw("today", Look(), todays())

    @Test fun `today, dark`() = draw("today_dark", Look(night = true), todays())

    @Test
    fun `today, large in Portuguese`() = draw("today_2x_pt_pt", Look(fontScale = 2f, language = "pt-PT"), todays())

    @Test
    fun `today without a plan, later, while it saves and when it did not`() =
        draw(
            "today_states",
            Look(),
            listOf(
                small to today(day.copy(glance.copy(session = null))),
                small to today(day.copy(glance.copy(session = null, isSessionKnown = false))),
                small to today(done.copy(done.glance.copy(session = GlanceSession.Done("Push", Duration.ofHours(1))))),
                medium to today(later.copy(tap = TapState.Saving)),
                medium to today(later.copy(tap = TapState.GlassNotSaved)),
            ),
        )

    @Test fun `check-in, light`() = draw("check_in", Look(), checkIns())

    @Test fun `check-in, dark`() = draw("check_in_dark", Look(night = true), checkIns())

    @Test
    fun `check-in, large in Portuguese`() =
        draw("check_in_2x_pt_pt", Look(fontScale = 2f, language = "pt-PT"), checkIns())

    @Test
    fun `check-in in Portuguese, while it saves and when it did not`() =
        draw(
            "check_in_states",
            Look(language = "pt-PT"),
            listOf(
                small to checkIn(day),
                small to checkIn(day.copy(mood = 4, tap = TapState.CheckInNotSaved)),
                medium to checkIn(day.copy(mood = 4, tap = TapState.Saving)),
            ),
        )

    @Test
    fun `nobody signed in, and nothing of today`() =
        draw(
            "messages",
            Look(),
            listOf(small to today(WidgetFace.SignIn), medium to checkIn(WidgetFace.Unreachable)),
        )

    private fun pickers(name: String, look: Look) {
        val context = words(look)
        val dp = context.resources.displayMetrics.density
        val sheet = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        sheet.setBackgroundColor(if (look.night) Color.BLACK else Color.LTGRAY)
        fun add(@LayoutRes layout: Int, width: Int) {
            val cell = FrameLayout(context)
            LayoutInflater.from(context).inflate(layout, cell, true)
            val place = LinearLayout.LayoutParams((width * dp).toInt(), (HEIGHT * dp).toInt())
            place.setMargins(MARGIN, MARGIN, MARGIN, MARGIN)
            sheet.addView(cell, place)
        }
        add(R.layout.today_widget_preview, MEDIUM_WIDTH)
        add(R.layout.check_in_widget_preview, SMALL_WIDTH)
        capture(sheet, name)
    }

    @Test fun `the picker's pictures`() = pickers("picker", Look())

    @Test fun `the picker's pictures, dark`() = pickers("picker_dark", Look(night = true))

    private companion object {
        const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
        const val SMALL_WIDTH = 160
        const val MEDIUM_WIDTH = 330
        const val HEIGHT = 160
        const val LOW_HEIGHT = 110
        const val LEAST_MEDIUM_WIDTH = 250
        const val MARGIN = 16
    }
}
