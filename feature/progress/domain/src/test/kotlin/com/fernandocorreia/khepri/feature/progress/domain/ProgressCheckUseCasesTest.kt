package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.GraceNames
import com.fernandocorreia.khepri.core.common.PhotoCaptures
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoEstimate
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.repository.ProgressCheckRepository
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CheckPhotoFiles
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CompareProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.usecase.EstimateFromPhotos
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SaveProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SetCheckReminder
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ProgressCheckUseCasesTest {
    private val none = ProgressChecks(emptyList(), CheckReminder())
    private var failure: Outcome.Err? = null

    private val repository =
        object : ProgressCheckRepository {
            override suspend fun checks() = Outcome.Ok(none)

            override suspend fun reader() = Outcome.Ok(null)

            override suspend fun save(draft: CheckDraft, photos: Map<Pose, PickedFile>) = failure ?: Outcome.Ok(Unit)

            override suspend fun estimate(photos: Map<Pose, PickedFile>) =
                failure ?: Outcome.Ok(PhotoEstimate(emptyMap(), Clarity.Low, ""))

            override suspend fun compare() = failure ?: Outcome.Ok(Unit)

            override suspend fun delete(id: String) = failure ?: Outcome.Ok(none)

            override suspend fun remind(cadence: Cadence?) = failure ?: Outcome.Ok(CheckReminder(cadence))
        }
    private val bus = FakeDataChangeBus()
    private val writes = immediateAccountWrites()
    private val graces = mutableListOf<String>()
    private val grace =
        object : BackgroundGrace {
            override suspend fun <T> run(name: String, work: suspend () -> T): T {
                graces += name
                return work()
            }

            override fun heldSince(since: Instant) = false
        }

    private val released = mutableListOf<String>()
    private val files =
        CheckPhotoFiles(
            object : PickedFiles {
                override suspend fun read(uri: String, photo: Boolean): PickedFile? = null

                override suspend fun release(file: PickedFile) {
                    released += file.uri
                }
            },
            object : PhotoCaptures {
                override suspend fun create(): String? = null

                override suspend fun discard(uri: String) = Unit
            },
            CoroutineScope(Dispatchers.Unconfined),
        )

    @Test
    fun `photos are let go once they are saved, and kept to try again when they are not`() = runTest {
        val photos = mapOf(Pose.Front to PickedFile("file:///front.jpg", "photo.jpg", "image/jpeg", 1))
        failure = Outcome.Err(AppError.Network(interrupted = false))
        SaveProgressCheck(repository, bus, writes, grace, files)(CheckDraft(), photos)
        assertEquals(emptyList<String>(), released)
        failure = null
        SaveProgressCheck(repository, bus, writes, grace, files)(CheckDraft(), photos)
        assertEquals(listOf("file:///front.jpg"), released)
    }

    @Test
    fun `a saved or deleted check is told, since other screens show its numbers`() = runTest {
        SaveProgressCheck(repository, bus, writes, grace, files)(CheckDraft(), emptyMap())
        DeleteProgressCheck(repository, bus, writes)("c1")
        assertEquals(listOf(DataScope.Profile, DataScope.Profile), bus.emitted)
        failure = Outcome.Err(AppError.Network(interrupted = false))
        SaveProgressCheck(repository, bus, writes, grace, files)(CheckDraft(), emptyMap())
        DeleteProgressCheck(repository, bus, writes)("c1")
        assertEquals(2, bus.emitted.size)
    }

    @Test
    fun `the reminder, the estimate and the comparison are nobody else's to show`() = runTest {
        assertEquals(
            Outcome.Ok(CheckReminder(Cadence.Weekly)),
            SetCheckReminder(repository, writes)(Cadence.Weekly),
        )
        EstimateFromPhotos(repository, grace)(emptyMap())
        CompareProgressChecks(repository, writes, grace)()
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `what sends photos or waits on a model goes on when the app is left`() = runTest {
        SaveProgressCheck(repository, bus, writes, grace, files)(CheckDraft(), emptyMap())
        EstimateFromPhotos(repository, grace)(emptyMap())
        CompareProgressChecks(repository, writes, grace)()
        assertEquals(List(3) { GraceNames.PROGRESS_CHECK }, graces)
    }
}
