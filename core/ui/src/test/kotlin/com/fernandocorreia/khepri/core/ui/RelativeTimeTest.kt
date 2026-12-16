package com.fernandocorreia.khepri.core.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Duration
import java.time.Instant
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RelativeTimeTest {
    private val now = Instant.parse("2026-12-13T10:00:00Z")

    private fun ago(elapsed: Duration, language: String = "en") =
        relativeTime(now - elapsed, now, Locale.forLanguageTag(language))

    @Test
    fun `the largest whole unit, with yesterday and last week by name`() {
        assertEquals("now", ago(Duration.ofSeconds(59)))
        assertEquals("1 minute ago", ago(Duration.ofSeconds(60)))
        assertEquals("59 minutes ago", ago(Duration.ofMinutes(59)))
        assertEquals("1 hour ago", ago(Duration.ofMinutes(60)))
        assertEquals("23 hours ago", ago(Duration.ofHours(23)))
        assertEquals("yesterday", ago(Duration.ofHours(24)))
        assertEquals("6 days ago", ago(Duration.ofDays(6)))
        assertEquals("last week", ago(Duration.ofDays(7)))
        assertEquals("4 weeks ago", ago(Duration.ofDays(29)))
        assertEquals("last month", ago(Duration.ofDays(30)))
        assertEquals("last year", ago(Duration.ofDays(365)))
    }

    @Test
    fun `it speaks the app's language`() {
        assertEquals("ontem", ago(Duration.ofHours(30), "pt-PT"))
        assertEquals("ayer", ago(Duration.ofHours(30), "es"))
        assertEquals("há 5 minutos", ago(Duration.ofMinutes(5), "pt-BR"))
    }

    @Test
    fun `a server clock that runs ahead reads as now`() {
        assertEquals("now", ago(Duration.ofMinutes(-3)))
    }
}
