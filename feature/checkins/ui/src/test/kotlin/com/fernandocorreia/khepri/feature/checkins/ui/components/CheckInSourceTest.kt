package com.fernandocorreia.khepri.feature.checkins.ui.components

import com.fernandocorreia.khepri.core.ui.R
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** iOS `CheckInTests.knownSourcesHaveNamesAndTheRestAreGeneric`, plus this app's own source. */
class CheckInSourceTest {
    @Test
    fun `known sources have names and the rest are generic`() {
        assertEquals(R.string.iphone, sourceLabel("ios"))
        assertEquals(R.string.siri, sourceLabel("siri"))
        assertEquals(R.string.widget, sourceLabel("widget"))
        assertEquals(R.string.notification, sourceLabel("notification"))
        assertEquals(R.string.agent, sourceLabel("mcp"))
        assertEquals(R.string.check_in_source_android, sourceLabel("android"))
        assertEquals(R.string.elsewhere, sourceLabel("unknown"))
        assertEquals(R.string.elsewhere, sourceLabel("watch"), "a source added after this build still shows")
    }
}
