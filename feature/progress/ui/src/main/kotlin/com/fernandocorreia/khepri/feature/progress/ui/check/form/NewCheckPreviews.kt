package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.ui.graphics.Color
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.ui.check.previewChecks
import com.fernandocorreia.khepri.feature.progress.ui.check.previewPhoto
import java.time.LocalDate

/** Front chosen beside the last ones, and the numbers an estimate gave under a weight that was typed. */
@Suppress("MagicNumber")
internal val previewNewCheck by lazy {
    val draft =
        CheckDraft(
            typed = mapOf(Measure.Weight to "81.6", Measure.Waist to "84", Measure.Hips to "98.5"),
            assist = CheckDraft.Assist(Clarity.Medium, "The shirt hides the chest."),
        )
    NewCheckUiState(
        today = LocalDate.of(2026, 11, 19),
        draft = draft,
        last = previewChecks.copy(checks = previewChecks.checks.take(1)).lastPhotos,
        lastFrames = mapOf("front-2" to previewPhoto(Color(0xFF5B7C99)), "side-2" to previewPhoto(Color(0xFF6C8FA8))),
        chosen =
            Chosen(
                files = mapOf(Pose.Front to PickedFile("file:///front.jpg", "photo.jpg", "image/jpeg", -1)),
                frames = mapOf(Pose.Front to previewPhoto(Color(0xFF7A6C99))),
            ),
        reader = PhotoReader("Claude", own = false),
        estimate = CheckDraft.Applied(draft, Clarity.Medium, "The shirt hides the chest.", filled = 2, kept = 0),
    )
}
