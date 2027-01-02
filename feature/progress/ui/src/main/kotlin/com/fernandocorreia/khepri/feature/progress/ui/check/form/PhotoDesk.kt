package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.photo.CopySize
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CheckPhotoFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** The photos of a new check, from the one chosen to the copy with its face hidden. */
internal class PhotoDesk(
    files: CheckPhotoFiles,
    hiding: FaceHiding,
    saved: SavedStateHandle,
    private val scope: CoroutineScope,
) {
    private val photos = ChosenPhotos(files, hiding.frames, saved, scope)
    private val masks = MaskedPhotos(hiding, saved, scope)
    val chosen = photos.chosen
    val frames = masks.frames

    private val channel = Channel<NewCheckEffect>(Channel.BUFFERED)
    val effects: Flow<NewCheckEffect> = channel.receiveAsFlow()

    init {
        scope.launch { chosen.map { it.files }.distinctUntilChanged().collect { masks.follow(it) } }
    }

    fun onEvent(event: NewCheckEvent.OnPhotos) {
        when (event) {
            is NewCheckEvent.PickPhoto -> {
                photos.expect(event.pose)
                channel.trySend(NewCheckEffect.OpenPhotos)
            }
            is NewCheckEvent.TakePhoto ->
                scope.launch {
                    photos.startCapture(event.pose)?.let { channel.send(NewCheckEffect.OpenCamera(it)) }
                }
            is NewCheckEvent.RemovePhoto -> photos.remove(event.pose)
            is NewCheckEvent.PhotoPicked -> photos.picked(event.uri)
            is NewCheckEvent.CameraClosed -> photos.cameraClosed(event.taken)
            NewCheckEvent.CameraMissing -> photos.cameraMissing()
            is NewCheckEvent.MoveBox -> masks.change(event.pose) { moved(event.dx, event.dy) }
            is NewCheckEvent.SizeBox -> masks.change(event.pose) { sized(event.factor) }
            NewCheckEvent.Retake -> Pose.entries.forEach(photos::remove)
        }
    }

    /** What the copies are for, and whether a face is hidden in them. */
    fun want(hide: Boolean, size: CopySize) = masks.want(hide, size)

    fun letGo() = photos.letGo()
}
