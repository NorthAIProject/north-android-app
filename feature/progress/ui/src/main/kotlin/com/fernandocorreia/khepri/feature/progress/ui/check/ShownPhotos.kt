package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.ui.graphics.ImageBitmap
import com.fernandocorreia.khepri.feature.progress.domain.lock.PhotoLock
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPhoto
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The lock on kept photos as a screen shows it. [hasFailed] says that the last try to open it did not. */
data class PhotoGate(val isOn: Boolean = true, val isOpen: Boolean = false, val hasFailed: Boolean = false)

/** What reads and guards the photos kept with checks. */
class KeptPhotos @Inject constructor(val frames: PhotoFrames, val lock: PhotoLock)

/**
 * The saved photos one screen shows, by `mediaId`. They are private, so they live here only, and go with the screen's
 * [scope]. Behind a closed [PhotoLock] none is read at all: what was asked for waits, and comes when it opens. When it
 * closes, the ones here go. The ones asked for longest ago make room for the newest.
 */
internal class ShownPhotos(
    private val kept: KeptPhotos,
    private val size: FrameSize,
    private val scope: CoroutineScope,
) {
    private val held = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    val photos: StateFlow<Map<String, ImageBitmap>> = held.asStateFlow()

    private val failed = MutableStateFlow(false)
    val gate: Flow<PhotoGate> =
        combine(kept.lock.state, failed) { lock, failed -> PhotoGate(lock.isOn, lock.isOpen, failed && !lock.isOpen) }

    /** Everything asked for, the newest last. */
    private val wanted = linkedMapOf<String, CheckPhoto>()
    private val reading = mutableMapOf<String, Job>()
    private var isOpen = false

    init {
        scope.launch {
            kept.lock.state.map { it.isOpen }.distinctUntilChanged().collect { if (it) open() else close() }
        }
    }

    /** Reads the [photos] that are not here or on their way; one that failed is tried again. */
    fun ask(photos: Collection<CheckPhoto>) {
        photos.forEach { photo ->
            wanted.remove(photo.mediaId)
            wanted[photo.mediaId] = photo
        }
        while (wanted.size > MOST) wanted.remove(wanted.keys.first())
        if (isOpen) photos.forEach(::read)
    }

    /** The photos there are now, with links that work: the ones asked for that never came are tried again. */
    fun refresh(all: Collection<CheckPhoto>) {
        val ids = all.map { it.mediaId }.toSet()
        (reading.keys - ids).forEach { reading.remove(it)?.cancel() }
        wanted.keys.retainAll(ids)
        held.update { photos -> photos.filterKeys { it in ids } }
        ask(all.filter { it.mediaId in wanted && it.mediaId !in held.value })
    }

    /** The answer to the phone's question who this is. */
    fun answered(done: Boolean) {
        failed.value = !done
        if (done) kept.lock.open()
    }

    private fun read(photo: CheckPhoto) {
        val id = photo.mediaId
        val shown = held.value[id]
        if (shown != null) held.update { it - id + (id to shown) }
        if (shown != null || reading[id]?.isActive == true) return
        reading[id] = scope.launch {
            val frame = (if (kept.lock.allows()) kept.frames.frame(photo.url, size) else null) ?: return@launch
            held.update { photos -> (photos + (id to frame)).newest() }
        }
    }

    private fun open() {
        isOpen = true
        failed.value = false
        wanted.values.toList().forEach(::read)
    }

    private fun close() {
        isOpen = false
        reading.values.forEach { it.cancel() }
        reading.clear()
        held.value = emptyMap()
    }

    private fun Map<String, ImageBitmap>.newest() = if (size > MOST) this - keys.first() else this

    private companion object {
        /** About 20 MB of thumbnails: some twenty checks. */
        const val MOST = 60
    }
}
