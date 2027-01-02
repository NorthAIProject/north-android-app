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
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBox
import com.fernandocorreia.khepri.feature.progress.domain.model.NewCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingAnswer
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingSetup
import com.fernandocorreia.khepri.feature.progress.domain.photo.MaskedPhoto
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopies
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopy
import com.fernandocorreia.khepri.feature.progress.domain.repository.ProgressCheckRepository
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CheckPhotoFiles
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CompareProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteCheckPhotos
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.usecase.ReadBodyFat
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

    private val sent = mutableListOf<Map<Pose, String>>()

    /** A copy says what it was made of; a photo called "gone" cannot be read. */
    private val copies = PhotoCopies { photo, size ->
        val hidden = if (photo.hidden == null) "shown" else "hidden"
        PhotoCopy("${photo.file.uri} $hidden ${size.longestSide}".encodeToByteArray()).takeIf {
            photo.file.uri != "gone"
        }
    }

    private val repository =
        object : ProgressCheckRepository {
            override suspend fun checks(most: Int?) = Outcome.Ok(none)

            override suspend fun reader() = Outcome.Ok(null)

            override suspend fun save(check: NewCheck, photos: Map<Pose, PhotoCopy>): Outcome<String> {
                sent += photos.mapValues { it.value.bytes.decodeToString() }
                return failure ?: Outcome.Ok("c1")
            }

            override suspend fun read(setup: ReadingSetup, photos: Map<Pose, PhotoCopy>): Outcome<ReadingAnswer> {
                sent += photos.mapValues { it.value.bytes.decodeToString() }
                return failure ?: Outcome.Ok(ReadingAnswer.Read("r1"))
            }

            override suspend fun compare() = failure ?: Outcome.Ok(Unit)

            override suspend fun delete(id: String) = failure ?: Outcome.Ok(none)

            override suspend fun deletePhotos() = failure ?: Outcome.Ok(none)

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

    private val save = SaveProgressCheck(repository, copies, bus, writes, grace, files)
    private val read = ReadBodyFat(repository, copies, grace)
    private val check = NewCheck(null, emptyMap(), null)
    private val setup = ReadingSetup(null, null, null, PoseState.Relaxed)
    private val box = FaceBox(0.4, 0.1, 0.2, 0.2)

    private fun file(uri: String) = PickedFile(uri, "photo.jpg", "image/jpeg", 1)

    @Test
    fun `photos are let go once they are saved, and kept to try again when they are not`() = runTest {
        val front = file("front")
        val photos = mapOf(Pose.Front to MaskedPhoto(front, box))
        failure = Outcome.Err(AppError.Network(interrupted = false))
        save(check, photos, listOf(front))
        assertEquals(emptyList<String>(), released)
        failure = null
        assertEquals(Outcome.Ok("c1"), save(check, photos, listOf(front)))
        assertEquals(listOf("front"), released)
    }

    @Test
    fun `photos that were only read are let go with the check too, and not sent with it`() = runTest {
        save(check, emptyMap(), listOf(file("front")))
        assertEquals(listOf(emptyMap<Pose, String>()), sent)
        assertEquals(listOf("front"), released)
    }

    @Test
    fun `every photo goes out as a copy with its face hidden, the back too, smaller to be read than to be kept`() =
        runTest {
            val photos =
                mapOf(Pose.Front to MaskedPhoto(file("front"), box), Pose.Back to MaskedPhoto(file("back"), box))
            read(setup, photos)
            save(check, photos, emptyList())
            assertEquals(
                listOf(
                    mapOf(Pose.Front to "front hidden 1024", Pose.Back to "back hidden 1024"),
                    mapOf(Pose.Front to "front hidden 1600", Pose.Back to "back hidden 1600"),
                ),
                sent,
            )
        }

    @Test
    fun `a photo that cannot be read any more stops the whole send`() = runTest {
        val photos = mapOf(Pose.Front to MaskedPhoto(file("front"), null), Pose.Side to MaskedPhoto(file("gone"), null))
        assertEquals(Outcome.Err(AppError.InvalidResponse), read(setup, photos))
        assertEquals(Outcome.Err(AppError.InvalidResponse), save(check, photos, emptyList()))
        assertEquals(emptyList<Map<Pose, String>>(), sent)
    }

    @Test
    fun `a saved or deleted check is told, since other screens show its numbers, and so are deleted photos`() =
        runTest {
            save(check, emptyMap(), emptyList())
            DeleteProgressCheck(repository, bus, writes)("c1")
            DeleteCheckPhotos(repository, bus, writes)()
            assertEquals(List(3) { DataScope.Profile }, bus.emitted)
            failure = Outcome.Err(AppError.Network(interrupted = false))
            save(check, emptyMap(), emptyList())
            DeleteProgressCheck(repository, bus, writes)("c1")
            DeleteCheckPhotos(repository, bus, writes)()
            assertEquals(3, bus.emitted.size)
        }

    @Test
    fun `the reminder, a reading and the comparison are nobody else's to show`() = runTest {
        assertEquals(
            Outcome.Ok(CheckReminder(Cadence.Weekly)),
            SetCheckReminder(repository, writes)(Cadence.Weekly),
        )
        read(setup, emptyMap())
        CompareProgressChecks(repository, writes, grace)()
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `what sends photos or waits on a model goes on when the app is left`() = runTest {
        save(check, emptyMap(), emptyList())
        read(setup, emptyMap())
        CompareProgressChecks(repository, writes, grace)()
        assertEquals(List(3) { GraceNames.PROGRESS_CHECK }, graces)
    }
}
