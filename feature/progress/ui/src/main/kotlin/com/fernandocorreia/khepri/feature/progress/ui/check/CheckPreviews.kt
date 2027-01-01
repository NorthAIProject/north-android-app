package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.domain.model.BmiBand
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyComposition
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyFat
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckComparison
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPhoto
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.FatConfidence
import com.fernandocorreia.khepri.feature.progress.domain.model.FatSource
import com.fernandocorreia.khepri.feature.progress.domain.model.Lighting
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReading
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.model.Span
import java.time.LocalDate

private fun photo(id: String) = CheckPhoto("https://photos.test/$id.jpg", id)

/** Worked out from a tape and photos that point the same way. */
internal val previewComposition =
    BodyComposition(
        bmi = 25.2,
        bmiBand = BmiBand.Overweight,
        waistToHeight = 0.47,
        tapePct = 17.4,
        bodyFat = BodyFat(Span(15.0, 19.0), FatSource.Hybrid, FatConfidence.ModerateHigh, agrees = true),
        leanKg = Span(66.1, 69.4),
        ffmi = Span(20.4, 21.4),
        targetPct = Span(8.0, 28.0),
    )

internal val previewReading =
    PhotoReading(
        "reading",
        Span(14.0, 19.0),
        Lighting.HarshDownlight,
        cues = listOf("The outline of the upper abdomen shows.", "The waist is narrower than the chest."),
        doubts = listOf("The arms cover part of the side."),
        provider = "Anthropic (Claude)",
    )

internal val previewChecks =
    ProgressChecks(
        checks =
            listOf(
                ProgressCheck(
                    "november",
                    LocalDate.of(2026, 11, 15),
                    mapOf(Measure.Weight to 81.6, Measure.Waist to 84.0, Measure.Hips to 98.5, Measure.Chest to 102.0),
                    photos = mapOf(Pose.Front to photo("front-2"), Pose.Side to photo("side-2")),
                    profile = EquationProfile.Male,
                    pose = PoseState.Relaxed,
                    composition = previewComposition,
                    reading = previewReading,
                    basis = "hybrid claude-haiku",
                ),
                ProgressCheck(
                    "october",
                    LocalDate.of(2026, 10, 18),
                    mapOf(Measure.Weight to 82.4, Measure.Waist to 85.5, Measure.Hips to 98.5),
                    assisted = true,
                    photos =
                        mapOf(
                            Pose.Front to photo("front-1"),
                            Pose.Side to photo("side-1"),
                            Pose.Back to photo("back-1"),
                        ),
                ),
                ProgressCheck(
                    "september",
                    LocalDate.of(2026, 9, 20),
                    mapOf(Measure.Weight to 83.0, Measure.Arm to 36.5),
                    weightCarried = true,
                ),
            ),
        reminder = CheckReminder(Cadence.Monthly, LocalDate.of(2026, 12, 13)),
        comparison =
            CheckComparison(
                LocalDate.of(2026, 10, 18),
                LocalDate.of(2026, 11, 15),
                "The waist looks slightly narrower from the front, and the shoulders sit further back.",
                Clarity.Medium,
                "The light differs between the two days.",
                "Claude",
                stale = false,
            ),
        canCompare = true,
    )

/** Stands in for a photo of a person: a figure of two shapes. */
@Suppress("MagicNumber")
internal fun previewPhoto(back: Color): ImageBitmap =
    ImageBitmap(60, 80).also { image ->
        val canvas = Canvas(image)
        canvas.drawRect(0f, 0f, 60f, 80f, Paint().apply { color = back })
        val figure = Paint().apply { color = Color.White }
        canvas.drawCircle(Offset(30f, 22f), 9f, figure)
        val body = Size(26f, 40f)
        canvas.drawRoundRect(17f, 34f, 17f + body.width, 34f + body.height, 10f, 10f, figure)
    }

/** Drawn when first asked for: a test without Android can use the checks alone. */
@Suppress("MagicNumber")
internal val previewCheckState by lazy {
    ProgressCheckUiState(
        PageState(Loadable.Content(previewChecks)),
        PhotoReader("Claude", own = false),
        gate = PhotoGate(isOpen = true),
        photos =
            listOf("front-2", "side-2", "front-1", "side-1")
                .zip(listOf(0xFF5B7C99, 0xFF6C8FA8, 0xFF8A7A66, 0xFF9C8C74))
                .associate { (id, color) -> id to previewPhoto(Color(color)) },
    )
}
