package com.fernandocorreia.khepri.core.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** Opens the system's photo picker, and the camera app on an address it may write to. */
public class PhotoLaunchers internal constructor(public val pick: () -> Unit, public val camera: (uri: String) -> Unit)

/**
 * [onPick] gets the photo picked. [onCameraClose] says whether one was taken, and [onCameraMissing] that no app takes
 * any.
 */
@SuppressLint("UseKtx") // core-ktx is not in the catalog; a new dependency needs the owner.
@Composable
public fun rememberPhotoLaunchers(
    onPick: (uri: String) -> Unit,
    onCameraClose: (taken: Boolean) -> Unit,
    onCameraMissing: () -> Unit,
): PhotoLaunchers {
    val picked by rememberUpdatedState(onPick)
    val closed by rememberUpdatedState(onCameraClose)
    val missing by rememberUpdatedState(onCameraMissing)
    val photos = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let { picked(it.toString()) } }
    val camera = rememberLauncherForActivityResult(TakeGrantedPicture()) { closed(it) }
    return remember(photos, camera) {
        PhotoLaunchers(
            pick = { photos.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
            camera = { uri ->
                try {
                    camera.launch(Uri.parse(uri))
                } catch (expected: ActivityNotFoundException) {
                    missing()
                }
            },
        )
    }
}

/** `TakePicture` that says outright that the camera app may write to the address, instead of leaving it implied. */
internal class TakeGrantedPicture : TakePicture() {
    override fun createIntent(context: Context, input: Uri): Intent =
        super.createIntent(context, input).apply {
            clipData = ClipData.newRawUri(null, input)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
}

public fun Context.hasCamera(): Boolean = packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
