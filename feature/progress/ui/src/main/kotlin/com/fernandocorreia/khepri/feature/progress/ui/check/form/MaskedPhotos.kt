package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBox
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.photo.CopySize
import com.fernandocorreia.khepri.feature.progress.domain.photo.FaceFinder
import com.fernandocorreia.khepri.feature.progress.domain.photo.FacePlace
import com.fernandocorreia.khepri.feature.progress.domain.photo.MaskedPhoto
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopies
import com.fernandocorreia.khepri.feature.progress.ui.check.PhotoFrames
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A chosen photo on its way out. [place] is where a face is hidden in it, null while one is looked for. [image] is
 * [photo] as a copy for sending is made: the same code, and the same box. Null when it could not be made.
 */
data class MaskedFrame(
    val place: FacePlace? = null,
    val photo: MaskedPhoto? = null,
    val image: ImageBitmap? = null,
) {
    val isUnreadable: Boolean
        get() = photo != null && image == null

    /** Whether what is on screen is [wanted], and not how it was before the box moved. */
    fun shows(wanted: MaskedPhoto?): Boolean = image != null && wanted != null && photo == wanted
}

/** What hides a face, and shows the result. */
class FaceHiding @Inject constructor(val finder: FaceFinder, val copies: PhotoCopies, val frames: PhotoFrames)

/**
 * Finds the face in every photo chosen, the back included, and makes the copy that will be sent, again each time its
 * box moves. Until the first copy is there nothing of the photo is shown. Where the box stands survives the process,
 * with the photo it belongs to.
 */
internal class MaskedPhotos(
    private val hiding: FaceHiding,
    private val saved: SavedStateHandle,
    private val scope: CoroutineScope,
) {
    private val held = MutableStateFlow<Map<Pose, MaskedFrame>>(emptyMap())
    val frames: StateFlow<Map<Pose, MaskedFrame>> = held.asStateFlow()

    private val wanted = MutableStateFlow(Wanted(hide = true, CopySize.Keep))
    private val running = mutableMapOf<Pose, Pair<PickedFile, Job>>()

    fun want(hide: Boolean, size: CopySize) {
        wanted.value = Wanted(hide, size)
    }

    /** These are the photos now. One that was replaced is looked at from the start. */
    fun follow(files: Map<Pose, PickedFile>) =
        Pose.entries.forEach { pose ->
            val file = files[pose]
            if (running[pose]?.first == file) return@forEach
            running.remove(pose)?.second?.cancel()
            held.update { it - pose }
            if (file != null) {
                held.update { it + (pose to MaskedFrame()) }
                running[pose] = file to scope.launch { show(pose, file) }
            }
        }

    fun change(pose: Pose, box: FaceBox.() -> FaceBox) {
        val file = running[pose]?.first ?: return
        val place = held.value[pose]?.place ?: return
        put(pose, file, place.copy(box = place.box.box()))
    }

    private suspend fun show(pose: Pose, file: PickedFile) {
        put(pose, file, saved.place(pose, file) ?: hiding.finder.find(file))
        val places = held.mapNotNull { it[pose]?.place }.distinctUntilChanged()
        // One copy at a time, and then the newest place: a finger moves faster than a copy is made.
        combine(places, wanted) { place, wanted -> MaskedPhoto(file, place.box.takeIf { wanted.hide }) to wanted.size }
            .distinctUntilChanged()
            .conflate()
            .collect { (photo, size) ->
                val image = hiding.copies.copy(photo, size)?.let { hiding.frames.frame(it) }
                held.update { all ->
                    val frame = all[pose] ?: return@update all
                    all + (pose to frame.copy(photo = photo, image = image))
                }
            }
    }

    private fun put(pose: Pose, file: PickedFile, place: FacePlace) {
        saved.keep(pose, file, place)
        held.update { all -> all + (pose to (all[pose] ?: MaskedFrame()).copy(place = place)) }
    }

    private data class Wanted(val hide: Boolean, val size: CopySize)
}

private const val NUMBERS = 4

private fun key(pose: Pose) = "check-face-${pose.name}"

private fun SavedStateHandle.keep(pose: Pose, file: PickedFile, place: FacePlace) {
    set(key(pose), file.uri)
    set("${key(pose)}-box", with(place.box) { doubleArrayOf(x, y, width, height) })
    set("${key(pose)}-found", place.isFound)
}

/** Null when the box that was kept belongs to another photo. */
private fun SavedStateHandle.place(pose: Pose, file: PickedFile): FacePlace? {
    val box = get<DoubleArray>("${key(pose)}-box")?.takeIf { it.size == NUMBERS && get<String>(key(pose)) == file.uri }
    return box?.iterator()?.run {
        val at = FaceBox(x = nextDouble(), y = nextDouble(), width = nextDouble(), height = nextDouble())
        FacePlace(at, isFound = get<Boolean>("${key(pose)}-found") == true)
    }
}
