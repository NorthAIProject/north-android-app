package com.fernandocorreia.khepri.demo

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.FitnessReader
import com.fernandocorreia.khepri.core.common.FitnessSpan
import com.fernandocorreia.khepri.core.model.Outcome
import dagger.hilt.android.testing.HiltTestApplication
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class DemoFitnessSourceTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-30T12:00:00Z"), ZoneOffset.UTC)
    private val source = DemoFitnessSource(clock)

    @Before @After fun off() = run { DemoHealth.isOn = false }

    private fun launch(change: Intent.() -> Unit) {
        val intent = Intent(ApplicationProvider.getApplicationContext(), Activity::class.java).apply(change)
        Robolectric.buildActivity(Activity::class.java, intent).create()
    }

    @Test
    fun `only a launch that asks for it has made-up movement`() {
        Robolectric.buildContentProvider(DemoHealthProvider::class.java).create()
        launch {}
        assertFalse(source.isAvailable)
        launch { putExtra("demo-health", true) }
        assertTrue(source.isAvailable)
    }

    @Test
    fun `the build starts the provider that sees the launch, and only for itself`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val provider = context.packageManager.getProviderInfo(ComponentName(context, DemoHealthProvider::class.java), 0)
        assertFalse(provider.exported)
        assertTrue(provider.enabled)
    }

    @Test
    fun `it covers the two weeks before today`() = runTest {
        val reading = (FitnessReader(source, clock).read(FitnessSpan.All) as Outcome.Ok).value
        assertEquals(14, reading.snapshot.steps.size)
        assertEquals(TODAY, reading.snapshot.steps.last().day)
        assertEquals(6_840.0, reading.snapshot.steps.last().value, 0.0)
        val week = reading.week(TODAY, DayOfWeek.MONDAY)
        assertEquals(27_420.0, week.steps, 0.0)
        assertEquals(1, week.workouts)
        assertEquals(38, week.activeMinutes)
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 12, 30)
    }
}
