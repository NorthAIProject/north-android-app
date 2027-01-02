package com.fernandocorreia.khepri.feature.progress.domain.photo

import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBox

/** A photo chosen for a check, and the box that hides a face in it; [hidden] is null where nothing is to be hidden. */
data class MaskedPhoto(val file: PickedFile, val hidden: FaceBox?)

/** What a copy is for, and its longest side in pixels: reading needs less than comparing later. */
@Suppress("MagicNumber")
enum class CopySize(val longestSide: Int) {
    Read(1024),
    Keep(1600),
}

/** A JPEG of a chosen photo with its face hidden, in memory only. */
class PhotoCopy(val bytes: ByteArray)

/**
 * Makes the copies that leave the phone. The form shows one made the same way, so a face hidden there is hidden in what
 * is sent. The chosen photo itself never leaves.
 */
fun interface PhotoCopies {
    /** Null when the photo cannot be read any more. */
    suspend fun copy(photo: MaskedPhoto, size: CopySize): PhotoCopy?
}

/** Where to hide a face: over the ones that were found, or a guess when [isFound] is false. */
data class FacePlace(val box: FaceBox, val isFound: Boolean)

/** Looks for faces on the phone; the photo goes nowhere for it. */
fun interface FaceFinder {
    /** Always an answer in a few seconds: a guess when there is no face, or nothing could look. */
    suspend fun find(photo: PickedFile): FacePlace
}
