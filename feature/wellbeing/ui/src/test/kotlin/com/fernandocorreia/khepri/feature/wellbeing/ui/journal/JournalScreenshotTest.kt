package com.fernandocorreia.khepri.feature.wellbeing.ui.journal

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Journal
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.MoodTrend
import com.fernandocorreia.khepri.feature.wellbeing.ui.WellbeingShots
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class JournalScreenshotTest : WellbeingShots() {
    private var state by mutableStateOf(JournalUiState(PageState(Loadable.Content(previewJournal))))
    private var entry by mutableStateOf(WriteEntryUiState("Hard week, but the long run felt good.", withMood = true))
    private val events = mutableListOf<JournalEvent>()

    private fun showJournal() = show { JournalContent(state, onEvent = { events += it }) }

    @Test
    fun `a journal`() {
        showJournal()
        everyVariant("journal")
        tap("journal-write")
        assertEquals(listOf<JournalEvent>(JournalEvent.Write), events)
    }

    @Test
    fun `nothing written, waiting and failed`() {
        state = JournalUiState(PageState(Loadable.Content(Journal(emptyList(), MoodTrend(0.0, 0.0, checkIns = 0)))))
        showJournal()
        shots.capture("journal_empty")
        state = JournalUiState(PageState(Loadable.Loading))
        shots.capture("journal_loading")
        state = JournalUiState(PageState(Loadable.Failed(offline)))
        shots.capture("journal_failed")
    }

    @Test
    fun `the entry sheet`() {
        show { Surface(color = KhepriTheme.colors.background) { WriteEntryContent(entry, onEvent = {}) } }
        shots.capture("entry")
        large("entry_2x_pt_pt")
        entry = WriteEntryUiState()
        shots.capture("entry_empty")
    }
}
