package com.fernandocorreia.khepri.feature.planimport.ui.source

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanSource
import com.fernandocorreia.khepri.feature.planimport.ui.sheet.PlanImportEvent

/** What the server reads a plan from: PDF, Word, text, CSV or TSV, Excel, JSON, or a photo picked as a file. */
private val PLAN_TYPES =
    arrayOf(
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.ms-excel",
        "text/csv",
        "text/comma-separated-values",
        "text/tab-separated-values",
        "text/plain",
        "text/markdown",
        "application/json",
        "image/*",
    )

/** Opens the system's pickers and the camera app; what they give back becomes an event. */
internal class PlanSourceLaunchers(val pick: (PlanSource.Kind) -> Unit, val camera: (uri: String) -> Unit)

@SuppressLint("UseKtx") // core-ktx is not in the catalog; a new dependency needs the owner.
@Composable
internal fun rememberPlanSourceLaunchers(onEvent: (PlanImportEvent) -> Unit): PlanSourceLaunchers {
    val send by rememberUpdatedState(onEvent)
    val files =
        rememberLauncherForActivityResult(OpenDocument()) { uri ->
            uri?.let { send(PlanImportEvent.Picked(PlanSource(it.toString(), PlanSource.Kind.File))) }
        }
    val photos =
        rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
            uri?.let { send(PlanImportEvent.Picked(PlanSource(it.toString(), PlanSource.Kind.Photo))) }
        }
    val camera = rememberLauncherForActivityResult(TakeGrantedPicture()) { send(PlanImportEvent.CameraClosed(it)) }
    return remember(files, photos, camera) {
        PlanSourceLaunchers(
            pick = { kind ->
                when (kind) {
                    PlanSource.Kind.File -> files.launch(PLAN_TYPES)
                    PlanSource.Kind.Photo -> photos.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                    PlanSource.Kind.Capture -> send(PlanImportEvent.TakePhoto)
                }
            },
            camera = { uri ->
                try {
                    camera.launch(Uri.parse(uri))
                } catch (expected: ActivityNotFoundException) {
                    send(PlanImportEvent.CameraMissing)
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

internal fun Context.hasCamera(): Boolean = packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
