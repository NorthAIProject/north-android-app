package com.fernandocorreia.khepri.feature.wellbeing.domain

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.MAX_DOCUMENT_BYTES
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.SearchHit
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.KnowledgeRepository
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.AddFile
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.FileAdded
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.LibraryWrites
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AddFileTest {
    private val sent = mutableListOf<PickedFile>()
    private val released = mutableListOf<PickedFile>()
    private val bus = FakeDataChangeBus()
    private var gate: CompletableDeferred<Unit>? = null
    private val repository =
        object : KnowledgeRepository {
            override suspend fun library(): Outcome<Library> = error("not asked")

            override suspend fun search(query: String): Outcome<List<SearchHit>> = error("not asked")

            override suspend fun document(id: String): Outcome<DocumentText> = error("not asked")

            override suspend fun addNote(title: String, body: String): Outcome<Unit> = error("not asked")

            override suspend fun upload(file: PickedFile): Outcome<Unit> {
                sent += file
                gate?.await()
                return Outcome.Ok(Unit)
            }

            override suspend fun delete(id: String): Outcome<Unit> = error("not asked")

            override suspend fun readAgain(id: String): Outcome<Unit> = error("not asked")

            override suspend fun readAllAgain(): Outcome<Unit> = error("not asked")
        }

    private fun adding(file: PickedFile?, writes: AccountWrites = immediateAccountWrites()): AddFile {
        val files =
            object : PickedFiles {
                override suspend fun read(uri: String, photo: Boolean): PickedFile? = file

                override suspend fun release(file: PickedFile) {
                    released += file
                }
            }
        return AddFile(files, repository, LibraryWrites(bus, writes))
    }

    private fun file(size: Long) = PickedFile("content://files/1", "Plan.pdf", "application/pdf", size)

    @Test
    fun `a file over 8 MB is refused before it is sent`() = runTest {
        assertEquals(FileAdded.TooLarge, adding(file(MAX_DOCUMENT_BYTES + 1))("content://files/1"))
        assertEquals(FileAdded.Unreadable, adding(file = null)("content://files/1"))
        assertEquals(emptyList<PickedFile>(), sent)
        assertEquals(1, released.size)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `one of 8 MB, or whose size nobody says, is sent`() = runTest {
        val answered = FileAdded.Answered(Outcome.Ok(Unit))
        assertEquals(answered, adding(file(MAX_DOCUMENT_BYTES))("content://files/1"))
        assertEquals(answered, adding(file(size = -1))("content://files/1"))
        assertEquals(sent, released)
        assertEquals(listOf(DataScope.Knowledge, DataScope.Knowledge), bus.emitted)
    }

    @Test
    fun `a name without an ending the server knows gets one from the file's type`() = runTest {
        listOf(
                "Knee plan" to "application/pdf",
                "Notes v1.2" to "text/plain",
                "Plan.MD" to "text/plain",
                "Page.html" to "text/html",
                "Plan" to "application/octet-stream",
            )
            .forEach { (name, type) -> adding(PickedFile("content://files/1", name, type, 1))("content://files/1") }
        assertEquals(
            listOf("Knee plan.pdf", "Notes v1.2.txt", "Plan.MD", "Page.html", "Plan"),
            sent.map { it.name },
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a file still being sent when the screen goes is let go only after`() = runTest {
        val sending = CompletableDeferred<Unit>().also { gate = it }
        val add = adding(file(1), AccountWrites(backgroundScope))
        val screen = launch { add("content://files/1") }
        runCurrent()
        screen.cancel()
        runCurrent()
        assertEquals(1, sent.size)
        assertEquals(emptyList<PickedFile>(), released)

        sending.complete(Unit)
        runCurrent()
        assertEquals(sent, released)
        assertEquals(listOf(DataScope.Knowledge), bus.emitted)
    }
}
