package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoEstimate
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.repository.ProgressCheckRepository
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred

/** The checks as on the server; everything sent is in [sent]. */
class FakeProgressChecks : ProgressCheckRepository {
    var checks: ProgressChecks = previewChecks
    var reader: Outcome<PhotoReader?> = Outcome.Ok(PhotoReader("Claude", own = false))
    var estimate = PhotoEstimate(mapOf(Measure.Waist to 84.0, Measure.Hips to 98.0), Clarity.Medium, "Loose shirt.")
    /** Why a read fails, and why a write is refused. */
    var unread: AppError? = null
    var refusal: AppError? = null
    /** Holds each write before it is made, and a read once the server has answered it. */
    var gate: CompletableDeferred<Unit>? = null
    var readGate: CompletableDeferred<Unit>? = null
    val sent = mutableListOf<Any?>()
    var reads = 0

    override suspend fun checks(): Outcome<ProgressChecks> {
        reads++
        val answer = unread?.let { Outcome.Err(it) } ?: Outcome.Ok(checks)
        readGate?.await()
        return answer
    }

    override suspend fun reader() = reader

    override suspend fun save(draft: CheckDraft, photos: Map<Pose, PickedFile>) = write(draft to photos) {}

    override suspend fun estimate(photos: Map<Pose, PickedFile>) = write(photos) { estimate }

    override suspend fun compare() =
        write("compare") {
            checks = checks.copy(comparison = checks.comparison?.copy(summary = "Compared again."))
        }

    override suspend fun delete(id: String) =
        write("delete $id") { checks.copy(checks = checks.checks.filterNot { it.id == id }).also { checks = it } }

    override suspend fun remind(cadence: Cadence?) =
        write(cadence) { CheckReminder(cadence).also { checks = checks.copy(reminder = it) } }

    private suspend fun <T> write(what: Any?, make: () -> T): Outcome<T> {
        sent += what
        gate?.await()
        return refusal?.let { Outcome.Err(it) } ?: Outcome.Ok(make())
    }
}

/** Answers every address but the [broken] ones; [asked] are all there were. */
class FakeFrames : PhotoFrames {
    val broken = mutableSetOf<String>()
    val asked = mutableListOf<String>()

    override suspend fun frame(address: String, size: FrameSize): ImageBitmap? {
        asked += address
        return if (address in broken) null else FakeFrame(address)
    }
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
