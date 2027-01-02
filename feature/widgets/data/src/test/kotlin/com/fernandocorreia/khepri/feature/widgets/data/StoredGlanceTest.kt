package com.fernandocorreia.khepri.feature.widgets.data

import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.core.common.GlanceSession
import com.fernandocorreia.khepri.feature.widgets.data.local.StoredGlance
import com.fernandocorreia.khepri.feature.widgets.data.local.toGlance
import com.fernandocorreia.khepri.feature.widgets.data.local.toStored
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class StoredGlanceTest {
    private fun afterDisk(session: GlanceSession?, isKnown: Boolean = true): GlanceSession? {
        val glance = Glance(LocalDate.of(2026, 9, 23), DayNumbers(6, true, 1250, 2500), session, isKnown)
        val json = Json.encodeToString(StoredGlance.serializer(), glance.toStored())
        val read = Json.decodeFromString(StoredGlance.serializer(), json).toGlance()
        assertEquals(glance, read)
        return read.session
    }

    @Test
    fun `a day comes back from disk as it was`() {
        afterDisk(null)
        afterDisk(null, isKnown = false)
        afterDisk(GlanceSession.Done("Upper A", Duration.ofMinutes(52)))
        afterDisk(GlanceSession.Done("Upper A", null))
        afterDisk(GlanceSession.Planned("Legs", DayOfWeek.FRIDAY, LocalTime.of(7, 30), isToday = true))
        afterDisk(GlanceSession.Planned("Legs", null, null, isToday = false))
    }
}
