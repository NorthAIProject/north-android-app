package com.fernandocorreia.khepri.feature.settings.domain

import com.fernandocorreia.khepri.feature.settings.domain.model.StravaConnectResult
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaConnectResult.Cancelled
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaConnectResult.Connected
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaConnectResult.Expired
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaConnectResult.Failed
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** iOS `StravaConnectResultTests`, and a link with no result. */
class StravaConnectResultTest {
    @Test
    fun `reads the server's verdict`() {
        val verdicts = listOf("connected", "cancelled", "expired", "nonsense", null)
        assertEquals(listOf(Connected, Cancelled, Expired, Failed, Failed), verdicts.map(StravaConnectResult::of))
    }
}
