package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.lock.PhotoLockStore
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.NewCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingAnswer
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingSetup
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopy
import com.fernandocorreia.khepri.feature.progress.domain.repository.ProgressCheckRepository
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/** A check as it was sent, and what its photos were copies of. */
data class SentCheck(val check: NewCheck, val photos: Map<Pose, String> = emptyMap())

/** Photos as they were sent to be read. */
data class SentReading(val setup: ReadingSetup, val photos: Map<Pose, String>)

/** The checks as on the server; everything sent is in [sent]. */
class FakeProgressChecks : ProgressCheckRepository {
    var checks: ProgressChecks = previewChecks
    var reader: Outcome<PhotoReader?> = Outcome.Ok(PhotoReader("Claude", own = false, readsBodyFat = true))
    var reading: ReadingAnswer = ReadingAnswer.Read("estimate")
    /** Why a read fails, why a write is refused, and why only a save is. */
    var unread: AppError? = null
    var refusal: AppError? = null
    var unsaved: AppError? = null
    /** Holds each write before it is made, and a read once the server has answered it. */
    var gate: CompletableDeferred<Unit>? = null
    var readGate: CompletableDeferred<Unit>? = null
    val sent = mutableListOf<Any?>()
    var reads = 0
    val askedFor = mutableListOf<Int?>()

    /** How many checks a deletion answers with. */
    var answersWith = Int.MAX_VALUE

    override suspend fun checks(most: Int?): Outcome<ProgressChecks> {
        reads++
        askedFor += most
        val answer = unread?.let { Outcome.Err(it) } ?: Outcome.Ok(checks)
        readGate?.await()
        return answer
    }

    override suspend fun reader() = reader

    override suspend fun save(check: NewCheck, photos: Map<Pose, PhotoCopy>): Outcome<String> {
        val answer = write(SentCheck(check, photos.texts())) { "new" }
        return unsaved?.let { Outcome.Err(it) } ?: answer
    }

    override suspend fun read(setup: ReadingSetup, photos: Map<Pose, PhotoCopy>) =
        write(SentReading(setup, photos.texts())) { reading }

    private fun Map<Pose, PhotoCopy>.texts() = mapValues { (_, copy) -> copy.bytes.decodeToString() }

    override suspend fun compare() =
        write("compare") {
            checks = checks.copy(comparison = checks.comparison?.copy(summary = "Compared again."))
        }

    override suspend fun delete(id: String) =
        write("delete $id") {
            checks.copy(checks = checks.checks.filterNot { it.id == id }).also { checks = it }.newest()
        }

    override suspend fun deletePhotos() =
        write("delete photos") {
            val bare = checks.checks.map { it.copy(photos = emptyMap()) }
            checks.copy(checks = bare, comparison = null, canCompare = false).also { checks = it }.newest()
        }

    private fun ProgressChecks.newest() = copy(checks = checks.take(answersWith))

    override suspend fun remind(cadence: Cadence?) =
        write(cadence) { CheckReminder(cadence).also { checks = checks.copy(reminder = it) } }

    private suspend fun <T> write(what: Any?, make: () -> T): Outcome<T> {
        sent += what
        gate?.await()
        return refusal?.let { Outcome.Err(it) } ?: Outcome.Ok(make())
    }
}

class FakeLockStore(off: Boolean = false) : PhotoLockStore {
    override val isOff = MutableStateFlow(off)

    override suspend fun setOff(off: Boolean) {
        isOff.value = off
    }
}

/** Answers every address but the [broken] ones; [asked] are all there were. A copy looks like what it was made of. */
class FakeFrames : PhotoFrames {
    val broken = mutableSetOf<String>()
    val asked = mutableListOf<String>()

    override suspend fun frame(address: String, size: FrameSize): ImageBitmap? {
        asked += address
        return if (address in broken) null else FakeFrame(address)
    }

    override suspend fun frame(copy: PhotoCopy): ImageBitmap? = FakeFrame(copy.bytes.decodeToString())
}

data class FakeFrame(val address: String) : ImageBitmap {
    override val width = 1
    override val height = 1
    override val colorSpace: ColorSpace = ColorSpaces.Srgb
    override val hasAlpha = false
    override val config = ImageBitmapConfig.Argb8888

    override fun readPixels(
        buffer: IntArray,
        startX: Int,
        startY: Int,
        width: Int,
        height: Int,
        bufferOffset: Int,
        stride: Int,
    ) = Unit

    override fun prepareToDraw() = Unit
}

/** Runs the work as it is: a test never leaves the foreground. */
val noGrace =
    object : BackgroundGrace {
        override suspend fun <T> run(name: String, work: suspend () -> T): T = work()

        override fun heldSince(since: Instant) = false
    }
