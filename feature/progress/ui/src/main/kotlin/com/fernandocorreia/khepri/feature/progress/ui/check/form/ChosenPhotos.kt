package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CheckPhotoFiles
import com.fernandocorreia.khepri.feature.progress.ui.check.FrameSize
import com.fernandocorreia.khepri.feature.progress.ui.check.PhotoFrames
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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

    init {
        Pose.entries.forEach { pose ->
            saved.get<String>(key(pose))?.let { uri ->
                hold(pose) { PickedFile(uri, "photo.jpg", "image/jpeg", UNKNOWN_SIZE) }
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
        if (uri == null) fail(pose, PhotoProblem.Unreadable) else saved[CAPTURE] = uri
        return uri
    }

    fun picked(uri: String) {
        expected()?.let { pose -> hold(pose) { files.prepare(uri) } }
    }

    fun cameraClosed(taken: Boolean) {
        val pose = expected()
        val uri = saved.remove<String>(CAPTURE) ?: return
        if (pose == null || !taken) return files.endCapture(uri)
        hold(pose) { files.prepare(uri).also { files.endCapture(uri) } }
    }

    fun cameraMissing() {
        val pose = expected()
        saved.remove<String>(CAPTURE)?.let(files::endCapture)
        if (pose != null) fail(pose, PhotoProblem.NoCamera)
    }

    fun remove(pose: Pose) {
        val file = mutable.value.files[pose]
        saved.remove<String>(key(pose))
        mutable.update {
            it.copy(files = it.files - pose, frames = it.frames - pose, problems = it.problems - pose)
        }
        if (file != null) files.letGo(listOf(file))
    }

    /** The form is gone, and what was chosen for it with it. */
    fun letGo() {
        files.letGo(mutable.value.files.values)
        saved.remove<String>(CAPTURE)?.let(files::endCapture)
    }

    private fun expected(): Pose? = saved.remove<String>(POSE)?.let(Pose::valueOf)

    /**
     * Makes the photo ready and shows it for [pose], in place of the one there; that one stays when it cannot be read.
     */
    private fun hold(pose: Pose, ready: suspend () -> PickedFile?) {
        mutable.update { it.copy(preparing = it.preparing + pose, problems = it.problems - pose) }
        scope.launch {
            turn.withLock {
                val file = ready()
                val frame = file?.let { frames.frame(it.uri, FrameSize.Form) }
                if (file != null && frame != null) keep(pose, file, frame)
                else {
                    file?.let { files.letGo(listOf(it)) }
                    if (pose !in mutable.value.files) saved.remove<String>(key(pose))
                    fail(pose, PhotoProblem.Unreadable)
                }
                mutable.update { it.copy(preparing = it.preparing - pose) }
            }
        }
    }

    private fun keep(pose: Pose, file: PickedFile, frame: ImageBitmap) {
        val last = mutable.value.files[pose]
        saved[key(pose)] = file.uri
        mutable.update { it.copy(files = it.files + (pose to file), frames = it.frames + (pose to frame)) }
        if (last != null) files.letGo(listOf(last))
    }

    private fun fail(pose: Pose, problem: PhotoProblem) = mutable.update {
        it.copy(problems = it.problems + (pose to problem))
    }

    private companion object {
        const val POSE = "check-pose"
        const val CAPTURE = "check-capture"
        const val UNKNOWN_SIZE = -1L
    }
}

private fun key(pose: Pose) = "check-photo-${pose.name}"
