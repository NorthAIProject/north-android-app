package com.fernandocorreia.khepri.feature.wellbeing.domain

import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.MAX_DOCUMENT_BYTES
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.SearchHit
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.KnowledgeRepository
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.AddFile
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.FileAdded
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AddFileTest {
    private val sent = mutableListOf<PickedFile>()
    private val repository =
        object : KnowledgeRepository {
            override suspend fun library(): Outcome<Library> = error("not asked")

            override suspend fun search(query: String): Outcome<List<SearchHit>> = error("not asked")

            override suspend fun document(id: String): Outcome<DocumentText> = error("not asked")

            override suspend fun addNote(title: String, body: String): Outcome<Unit> = error("not asked")

            override suspend fun upload(file: PickedFile): Outcome<Unit> {
                sent += file
                return Outcome.Ok(Unit)
            }

            override suspend fun delete(id: String): Outcome<Unit> = error("not asked")

            override suspend fun readAgain(id: String): Outcome<Unit> = error("not asked")

            override suspend fun readAllAgain(): Outcome<Unit> = error("not asked")
        }

    private fun adding(file: PickedFile?): AddFile {
        val files =
            object : PickedFiles {
                override suspend fun read(uri: String, photo: Boolean): PickedFile? = file

                override suspend fun release(file: PickedFile) = Unit
            }
        return AddFile(files, repository, immediateAccountWrites())
    }

    private fun file(size: Long) = PickedFile("content://files/1", "Plan.pdf", "application/pdf", size)

    @Test
    fun `a file over 8 MB is refused before it is sent`() = runTest {
        assertEquals(FileAdded.TooLarge, adding(file(MAX_DOCUMENT_BYTES + 1))("content://files/1"))
        assertEquals(FileAdded.Unreadable, adding(file = null)("content://files/1"))
        assertEquals(emptyList<PickedFile>(), sent)
    }

    @Test
    fun `one of 8 MB, or whose size nobody says, is sent`() = runTest {
        val answered = FileAdded.Answered(Outcome.Ok(Unit))
        assertEquals(answered, adding(file(MAX_DOCUMENT_BYTES))("content://files/1"))
        assertEquals(answered, adding(file(size = -1))("content://files/1"))
        assertEquals(2, sent.size)
    }
}
