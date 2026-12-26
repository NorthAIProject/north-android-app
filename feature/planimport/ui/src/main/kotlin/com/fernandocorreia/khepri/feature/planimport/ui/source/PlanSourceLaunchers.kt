package com.fernandocorreia.khepri.feature.planimport.ui.source

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.fernandocorreia.khepri.core.ui.rememberPhotoLaunchers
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

@Composable
internal fun rememberPlanSourceLaunchers(onEvent: (PlanImportEvent) -> Unit): PlanSourceLaunchers {
    val send by rememberUpdatedState(onEvent)
    val files =
        rememberLauncherForActivityResult(OpenDocument()) { uri ->
            uri?.let { send(PlanImportEvent.Picked(PlanSource(it.toString(), PlanSource.Kind.File))) }
        }
    val photos =
        rememberPhotoLaunchers(
            onPick = { send(PlanImportEvent.Picked(PlanSource(it, PlanSource.Kind.Photo))) },
            onCameraClose = { send(PlanImportEvent.CameraClosed(it)) },
            onCameraMissing = { send(PlanImportEvent.CameraMissing) },
        )
    return remember(files, photos) {
        PlanSourceLaunchers(
            pick = { kind ->
                when (kind) {
                    PlanSource.Kind.File -> files.launch(PLAN_TYPES)
                    PlanSource.Kind.Photo -> photos.pick()
                    PlanSource.Kind.Capture -> send(PlanImportEvent.TakePhoto)
                }
            },
            camera = photos.camera,
        )
    }
}
