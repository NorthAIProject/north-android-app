@file:Suppress("MagicNumber")

package com.fernandocorreia.khepri.feature.progress.ui.check.result

import androidx.compose.ui.graphics.Color
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.ui.check.PhotoGate
import com.fernandocorreia.khepri.feature.progress.ui.check.previewChecks
import com.fernandocorreia.khepri.feature.progress.ui.check.previewPhoto

/** The newest check beside the one before it, its photos open. */
internal val previewResult by lazy {
    CheckResultUiState(
        PageState(Loadable.Content(ShownCheck(previewChecks.checks[0], previewChecks.checks[1]))),
        photos = mapOf("front-2" to previewPhoto(Color(0xFF5B7C99)), "side-2" to previewPhoto(Color(0xFF6C8FA8))),
        gate = PhotoGate(isOpen = true),
    )
}
