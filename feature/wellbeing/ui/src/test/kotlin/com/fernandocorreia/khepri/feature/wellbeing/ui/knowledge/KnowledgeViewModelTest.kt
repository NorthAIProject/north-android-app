package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentStatus
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.LibraryCounts
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.MAX_DOCUMENT_BYTES
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.AddFile
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.DeleteDocument
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.LibraryWrites
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.LoadLibrary
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.ReadLibraryAgain
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.SearchLibrary
import com.fernandocorreia.khepri.feature.wellbeing.ui.FakeKnowledge
import com.fernandocorreia.khepri.feature.wellbeing.ui.ModelTest
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class KnowledgeViewModelTest : ModelTest() {
    private val repository = FakeKnowledge().apply { library = allRead }
    private val saved = SavedStateHandle()
    private var picked: PickedFile? = PickedFile("content://files/1", "Plan.md", "application/octet-stream", 10)
    private val files =
        object : PickedFiles {
            override suspend fun read(uri: String, photo: Boolean): PickedFile? = picked

            override suspend fun release(file: PickedFile) = Unit
        }

    private fun model(): KnowledgeViewModel {
        val writes = LibraryWrites(bus, immediateAccountWrites())
        val actions =
            LibraryActions(
                LoadLibrary(repository),
                SearchLibrary(repository),
                AddFile(files, repository, writes),
                DeleteDocument(repository, writes),
                ReadLibraryAgain(repository, writes),
            )
        return KnowledgeViewModel(actions, navigator, clock, bus, saved)
    }

    private fun shown() = model().also { watch(it.state) }

    private val KnowledgeViewModel.ids: List<String>
        get() = (state.value.page.content as Loadable.Content).value.documents.map { it.id }

    @Test
    fun `an answer to an older search is dropped`() {
        val model = shown()
        repository.searchGates["kn"] = CompletableDeferred()
        model.onEvent(KnowledgeEvent.Search("kn"))
        advance(DEBOUNCE)
        model.onEvent(KnowledgeEvent.Search("knee "))
        repository.searchGates.getValue("kn").complete(Unit)
        advance(DEBOUNCE)
        assertEquals(listOf("kn", "knee"), repository.searches)
        assertEquals("knee", model.state.value.search.found?.single()?.title)
    }

    @Test
    fun `letters typed quickly make one search, and clearing them none`() {
        val model = shown()
        listOf("k", "kn", "kne").forEach { model.onEvent(KnowledgeEvent.Search(it)) }
        advance(DEBOUNCE)
        model.onEvent(KnowledgeEvent.Search("knee"))
        model.onEvent(KnowledgeEvent.Search(""))
        advance(DEBOUNCE)
        assertEquals(listOf("kne"), repository.searches)
        assertEquals(LibrarySearch(), model.state.value.search)
    }

    @Test
    fun `a search survives process death`() {
        shown().onEvent(KnowledgeEvent.Search("knee"))
        val again = shown()
        assertEquals("knee", again.state.value.search.query)
        assertEquals(1, again.state.value.search.found?.size)
    }

    @Test
    fun `a removed document leaves the list, also when it was gone already or an older read still has it`() {
        val model = shown()
        repository.readGate = CompletableDeferred()
        model.onEvent(KnowledgeEvent.Refresh)
        advance()
        repository.refusal = AppError.NotFound(null)
        model.onEvent(KnowledgeEvent.Delete("plan"))
        model.onEvent(KnowledgeEvent.Delete("plan"))
        advance()
        assertEquals(listOf("delete plan"), repository.asked)
        assertFalse("plan" in model.ids)
        assertNull(model.state.value.problem)

        repository.library = allRead.without("plan")
        repository.readGate?.complete(Unit)
        advance()
        assertFalse("plan" in model.ids)
        assertTrue(model.state.value.removing.isEmpty())
    }

    @Test
    fun `a refused removal keeps the document and says why`() {
        val model = shown()
        repository.refusal = offline
        model.onEvent(KnowledgeEvent.Delete("plan"))
        advance()
        assertTrue("plan" in model.ids)
        assertEquals(KnowledgeProblem.Refused(offline), model.state.value.problem)
    }

    @Test
    fun `the library is read again while a document is being read, and not for ever`() {
        repository.library = previewLibrary
        val model = shown()
        assertEquals(1, repository.reads)
        advance(PERIOD)
        assertEquals(2, repository.reads)
        repository.library = allRead
        advance(PERIOD)
        advance(TEN_MINUTES)
        assertEquals(3, repository.reads)

        repository.library = previewLibrary
        model.onEvent(KnowledgeEvent.Refresh)
        advance()
        advance(TEN_MINUTES)
        assertEquals(4 + TRIES, repository.reads)
    }

    @Test
    fun `a pull follows a document again after it was given up on`() {
        repository.library = previewLibrary
        val model = shown()
        advance(TEN_MINUTES)
        assertEquals(1 + TRIES, repository.reads)
        model.onEvent(KnowledgeEvent.Refresh)
        advance()
        advance(TEN_MINUTES)
        assertEquals(2 * (1 + TRIES), repository.reads)
    }

    @Test
    fun `a document found gone when it was opened has left the list on the way back`() {
        val model = shown()
        model.onEvent(KnowledgeEvent.Shown)
        advance()
        assertEquals(1, repository.reads)
        model.onEvent(KnowledgeEvent.Open("plan", "Knee plan"))
        repository.library = allRead.without("plan")
        model.onEvent(KnowledgeEvent.Shown)
        advance()
        assertFalse("plan" in model.ids)
        assertEquals(2, repository.reads)
    }

    @Test
    fun `nothing is read again once the screen is gone`() {
        repository.library = previewLibrary
        val screen = watch(model().state)
        screen.cancel()
        advance(TEN_MINUTES)
        assertTrue(repository.reads <= 2)
    }

    @Test
    fun `reading everything again is asked once, and followed though no document says it is pending`() {
        val model = shown()
        model.onEvent(KnowledgeEvent.ReadAllAgain)
        model.onEvent(KnowledgeEvent.ReadAllAgain)
        advance()
        assertEquals(listOf("read all"), repository.asked)
        assertTrue(model.state.value.queued)
        val before = repository.reads
        advance(PERIOD)
        assertEquals(before + 1, repository.reads)
        advance(TEN_MINUTES)
        assertEquals(before + TRIES, repository.reads)
        assertFalse(model.state.value.queued)
    }

    @Test
    fun `an upload is sent once, and shows while it is`() {
        val model = shown()
        repository.uploadGate = CompletableDeferred()
        model.onEvent(KnowledgeEvent.Picked("content://files/1"))
        advance()
        model.onEvent(KnowledgeEvent.Picked("content://files/1"))
        advance()
        assertTrue(model.state.value.uploading)
        repository.uploadGate?.complete(Unit)
        advance()
        assertEquals(listOf("upload Plan.md"), repository.asked)
        assertFalse(model.state.value.uploading)
        assertEquals(listOf(DataScope.Knowledge), bus.emitted)
    }

    @Test
    fun `a file that cannot be sent says why, until something else is asked for`() {
        val model = shown()
        picked = picked?.copy(size = MAX_DOCUMENT_BYTES + 1)
        model.onEvent(KnowledgeEvent.Picked("content://files/1"))
        advance()
        assertEquals(KnowledgeProblem.TooLarge, model.state.value.problem)
        picked = null
        model.onEvent(KnowledgeEvent.Picked("content://files/1"))
        advance()
        assertEquals(KnowledgeProblem.Unreadable, model.state.value.problem)
        model.onEvent(KnowledgeEvent.Refresh)
        advance()
        assertNull(model.state.value.problem)
        assertEquals(emptyList<String>(), repository.asked)
    }

    private companion object {
        const val DEBOUNCE = 301L
        const val PERIOD = 5_001L
        const val TEN_MINUTES = 600_000L
        const val TRIES = 24
        val allRead =
            Library(
                previewLibrary.documents.map { it.copy(status = DocumentStatus.Ready) },
                LibraryCounts(ready = 3, pending = 0, failed = 0),
            )
    }
}
