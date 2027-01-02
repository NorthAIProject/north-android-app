package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.ui.graphics.Color
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.FaceBox
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.photo.FacePlace
import com.fernandocorreia.khepri.feature.progress.domain.photo.MaskedPhoto
import com.fernandocorreia.khepri.feature.progress.ui.check.PhotoGate
import com.fernandocorreia.khepri.feature.progress.ui.check.previewChecks
import com.fernandocorreia.khepri.feature.progress.ui.check.previewPhoto
import java.time.LocalDate

/** The numbers of a man whose tape says something, with his height only on file. */
internal val previewNewCheck by lazy {
    NewCheckUiState(
        today = LocalDate.of(2026, 11, 19),
        draft =
            CheckDraft(
                typed = mapOf(Measure.Weight to "81.6", Measure.Waist to "89", Measure.Neck to "38.5"),
                profile = EquationProfile.Male,
            ),
        units = StatsUnits.Metric,
        person = CheckPerson(weightKg = 82.4, heightCm = 180.0),
        reader = Outcome.Ok(PhotoReader("Anthropic (Claude)", own = false, readsBodyFat = true)),
        last = previewChecks.copy(checks = previewChecks.checks.take(1)).lastPhotos,
        lastFrames = mapOf("front-2" to previewPhoto(Color.Gray), "side-2" to previewPhoto(Color.DarkGray)),
        gate = PhotoGate(isOpen = true),
    )
}

/** The second step: a face found on the front photo, none on the side one, and the back not taken. */
@Suppress("MagicNumber")
internal val previewPhotosStep by lazy {
    val front = PickedFile("file:///front.jpg", "photo.jpg", "image/jpeg", -1)
    val side = PickedFile("file:///side.jpg", "photo.jpg", "image/jpeg", -1)
    val found = FacePlace(FaceBox(0.33, 0.14, 0.34, 0.27), isFound = true)
    val guess = FacePlace(FaceBox.guess(60, 80), isFound = false)
    previewNewCheck.copy(
        step = FormStep.Photos,
        chosen = Chosen(files = mapOf(Pose.Front to front, Pose.Side to side)),
        masks =
            mapOf(
                Pose.Front to MaskedFrame(found, MaskedPhoto(front, found.box), previewPhoto(Color.Gray)),
                Pose.Side to MaskedFrame(guess, MaskedPhoto(side, guess.box), previewPhoto(Color.DarkGray)),
            ),
    )
}
