package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CheckPhotoFiles
import com.fernandocorreia.khepri.feature.progress.ui.check.FrameSize
import com.fernandocorreia.khepri.feature.progress.ui.check.PhotoFrames
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Why a pose has no new photo. */
enum class PhotoProblem {
    Unreadable,
    NoCamera,
}

/** The photos chosen so far: the [files] to send and how they look. */
data class Chosen(
    val files: Map<Pose, PickedFile> = emptyMap(),
    val frames: Map<Pose, ImageBitmap> = emptyMap(),
    val preparing: Set<Pose> = emptySet(),
    val problems: Map<Pose, PhotoProblem> = emptyMap(),
)

/**
 * The photos chosen for a new check, one a pose. The camera app or the picker is in front while one is chosen, and
 * Android may end the process meanwhile: the pose asked for, where the camera writes and the photos already chosen are
 * remembered by address.
 */
internal class ChosenPhotos(
    private val files: CheckPhotoFiles,
    private val frames: PhotoFrames,
    private val saved: SavedStateHandle,
    private val scope: CoroutineScope,
) {
    private val mutable = MutableStateFlow(Chosen())
    val chosen: StateFlow<Chosen> = mutable.asStateFlow()

    /** One photo at a time, in the order they came: one kept from before is not to replace a newer one. */
    private val turn = Mutex()

    /** A pose once for each photo of it being made ready. */
    private val underWay = mutableListOf<Pose>()

    init {
        Pose.entries.forEach { pose ->
            saved.get<String>(key(pose))?.let { uri ->
                hold(pose) { kept(uri) }
            }
        }
    }

    /** The next photo picked or taken is of [pose]. */
    fun expect(pose: Pose) {
        saved[POSE] = pose.name
        mutable.update { it.copy(problems = it.problems - pose) }
    }

    /** Where the camera may write a photo of [pose]; null, and said, when the phone has no room. */
    suspend fun startCapture(pose: Pose): String? {
        expect(pose)
        saved.remove<String>(CAPTURE)?.let(files::endCapture)
        val uri = files.startCapture()
        if (uri == null) mutable.fail(pose, PhotoProblem.Unreadable) else saved[CAPTURE] = uri
        return uri
    }

    fun picked(uri: String) {
        expected()?.let { pose -> hold(pose) { files.prepare(uri) } }
    }

    fun cameraClosed(taken: Boolean) {
        val pose = expected()
        val uri = saved.remove<String>(CAPTURE) ?: return
        if (pose == null || !taken) return files.endCapture(uri)
        hold(pose, { files.endCapture(uri) }) { files.prepare(uri) }
    }

    fun cameraMissing() {
        val pose = expected()
        saved.remove<String>(CAPTURE)?.let(files::endCapture)
        if (pose != null) mutable.fail(pose, PhotoProblem.NoCamera)
    }

    fun remove(pose: Pose) {
        val file = mutable.value.files[pose]
        saved.remove<String>(key(pose))
        mutable.update {
            it.copy(files = it.files - pose, frames = it.frames - pose, problems = it.problems - pose)
        }
        if (file != null) files.letGo(listOf(file))
    }

    /** The form is gone, and what was chosen for it with it, a photo from before that was not read yet too. */
    fun letGo() {
        files.letGo(Pose.entries.mapNotNull { saved.get<String>(key(it)) }.map(::kept))
        saved.remove<String>(CAPTURE)?.let(files::endCapture)
    }

    private fun expected(): Pose? = saved.remove<String>(POSE)?.let(Pose::valueOf)

    /**
     * Makes the photo ready and shows it for [pose], in place of the one there; that one stays when it cannot be read.
     * Begun, it is finished though the form closes meanwhile: only then is it known which file to let go. [after]
     * always runs.
     */
    private fun hold(pose: Pose, after: () -> Unit = {}, ready: suspend () -> PickedFile?) {
        underWay += pose
        mutable.update { it.copy(preparing = underWay.toSet(), problems = it.problems - pose) }
        scope.launch {
            try {
                turn.withLock {
                    withContext(NonCancellable) {
                        val file = ready()
                        val frame = file?.let { frames.frame(it.uri, FrameSize.Form) }
                        if (file != null && frame != null && scope.isActive) keep(pose, file, frame)
                        else drop(pose, file)
                    }
                }
            } finally {
                after()
                underWay -= pose
                mutable.update { it.copy(preparing = underWay.toSet()) }
            }
        }
    }

    private fun drop(pose: Pose, file: PickedFile?) {
        file?.let { files.letGo(listOf(it)) }
        if (pose !in mutable.value.files) saved.remove<String>(key(pose))
        mutable.fail(pose, PhotoProblem.Unreadable)
    }

    private fun keep(pose: Pose, file: PickedFile, frame: ImageBitmap) {
        val last = mutable.value.files[pose]
        saved[key(pose)] = file.uri
        mutable.update { it.copy(files = it.files + (pose to file), frames = it.frames + (pose to frame)) }
        if (last != null) files.letGo(listOf(last))
    }

    private companion object {
        const val POSE = "check-pose"
        const val CAPTURE = "check-capture"
    }
}

private const val UNKNOWN_SIZE = -1L

private fun key(pose: Pose) = "check-photo-${pose.name}"

/** A photo made ready before, by its address. */
private fun kept(uri: String) = PickedFile(uri, "photo.jpg", "image/jpeg", UNKNOWN_SIZE)

private fun MutableStateFlow<Chosen>.fail(pose: Pose, problem: PhotoProblem) = update {
    it.copy(problems = it.problems + (pose to problem))
}
