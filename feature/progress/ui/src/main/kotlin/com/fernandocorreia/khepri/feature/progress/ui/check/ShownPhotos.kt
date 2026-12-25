package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.ui.graphics.ImageBitmap
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPhoto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The saved photos one screen shows, by `mediaId`. They are private, so they live here only, and go with the screen's
 * [scope]. The ones asked for longest ago make room for the newest.
 */
internal class ShownPhotos(
    private val frames: PhotoFrames,
    private val size: FrameSize,
    private val scope: CoroutineScope,
) {
    private val held = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    val photos: StateFlow<Map<String, ImageBitmap>> = held.asStateFlow()

    private val asked = mutableMapOf<String, Job>()

    /** Reads the [wanted] ones that are not here or on their way; one that failed is tried again. */
    fun ask(wanted: Collection<CheckPhoto>) {
        wanted.forEach { photo ->
            val id = photo.mediaId
            val shown = held.value[id]
            if (shown != null) held.update { it - id + (id to shown) }
            if (shown != null || asked[id]?.isActive == true) return@forEach
            asked[id] = scope.launch {
                val frame = frames.frame(photo.url, size) ?: return@launch
                held.update { photos -> (photos + (id to frame)).newest() }
            }
        }
    }

    /** The photos there are now, with links that work: the ones asked for that never came are tried again. */
    fun refresh(all: Collection<CheckPhoto>) {
        val ids = all.map { it.mediaId }.toSet()
        (asked.keys - ids).forEach { asked.remove(it)?.cancel() }
        held.update { photos -> photos.filterKeys { it in ids } }
        ask(all.filter { it.mediaId in asked && it.mediaId !in held.value })
    }

    private fun Map<String, ImageBitmap>.newest() = if (size > MOST) this - keys.first() else this

    private companion object {
        /** About 20 MB of thumbnails: some twenty checks. */
        const val MOST = 60
    }
}
