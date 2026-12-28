package com.fernandocorreia.khepri.feature.nutrition.ui.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.MealEstimate
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.ActionMenu
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MealEstimateHeader
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.core.ui.SheetSave
import com.fernandocorreia.khepri.core.ui.hasCamera
import com.fernandocorreia.khepri.core.ui.mealEstimateSource
import com.fernandocorreia.khepri.core.ui.rememberPhotoLaunchers
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateDraft
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateReader
import com.fernandocorreia.khepri.feature.nutrition.ui.R as NutritionR
import com.fernandocorreia.khepri.feature.nutrition.ui.components.kcalText

/** A swipe or a tap outside does not close a plate already read. Back leaves it, as Cancel does. */
@Composable
fun ScanMealScreen(viewModel: ScanMealViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val launchers =
        rememberPhotoLaunchers(
            onPick = { viewModel.onEvent(ScanMealEvent.PhotoPicked(it)) },
            onCameraClose = { viewModel.onEvent(ScanMealEvent.CameraClosed(it)) },
            onCameraMissing = { viewModel.onEvent(ScanMealEvent.CameraMissing) },
        )
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            ScanMealEffect.OpenPhotos -> launchers.pick()
            is ScanMealEffect.OpenCamera -> launchers.camera(effect.uri)
        }
    }
    HoldSheet(state.isHeld, onBack = { viewModel.onEvent(ScanMealEvent.Cancel) })
    val context = LocalContext.current
    val hasCamera = remember(context) { context.hasCamera() }
    ScanMealContent(state, viewModel::onEvent, hasCamera, modifier)
}

@Composable
internal fun ScanMealContent(
    state: ScanMealUiState,
    onEvent: (ScanMealEvent) -> Unit,
    hasCamera: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().imePadding().testTag("scan-meal")) {
        SheetHeader(
            stringResource(R.string.scan_meal),
            onCancel = { onEvent(ScanMealEvent.Cancel) },
            canCancel = state.work != ScanWork.Adding,
            confirm = {
                SheetSave(
                    saving = state.work == ScanWork.Adding,
                    enabled = state.canAdd,
                    onSave = { onEvent(ScanMealEvent.Add) },
                    label = stringResource(R.string.add_to_today),
                    modifier = Modifier.testTag("scan-meal-add"),
                )
            },
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            state.error?.let { error ->
                val retry = { onEvent(ScanMealEvent.Retry) }.takeIf { state.reader == null }
                ErrorLine(error, "scan-meal-error", onRetry = retry)
            }
            state.draft?.let { Plate(it, isEditable = state.work == null, onEvent) }
            when {
                state.work == ScanWork.Loading ->
                    CircularProgressIndicator(
                        Modifier.align(Alignment.CenterHorizontally),
                        color = KhepriTheme.colors.signal,
                    )
                state.reader != null -> PhotoSection(state.reader, state, onEvent, hasCamera)
                state.isUnavailable ->
                    Text(
                        stringResource(R.string.photos_of_food_cant_be_read_right_now),
                        style = MaterialTheme.typography.bodyLarge,
                    )
            }
        }
    }
}

@Composable
private fun Plate(draft: PlateDraft, isEditable: Boolean, onEvent: (ScanMealEvent) -> Unit) {
    GroupedSection(footer = mealEstimateSource(draft.confidence, draft.notes)) {
        GroupedRow(Modifier.testTag("scan-meal-plate").semantics { liveRegion = LiveRegionMode.Polite }) {
            MealEstimateHeader(draft.name, draft.totals)
        }
    }
    GroupedSection(
        header = stringResource(R.string.on_the_plate),
        footer = stringResource(R.string.meal_scan_weight_hint),
    ) {
        draft.lines.forEach { line -> key(line.key) { FoodRow(line, isEditable, onEvent) } }
    }
}

@Composable
private fun FoodRow(line: PlateDraft.Line, isEditable: Boolean, onEvent: (ScanMealEvent) -> Unit) {
    val food = line.food
    val name = line.estimated.name
    val spoken = stringResource(R.string.weight_of_x, name)
    ControlRow {
        Row(
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    food?.let { kcalText(it.macros.calories) } ?: "–",
                    style = MaterialTheme.typography.bodySmall,
                    color = KhepriTheme.colors.mutedForeground,
                )
            }
            KhepriTextField(
                value = line.typed,
                onValueChange = { onEvent(ScanMealEvent.Weigh(line.key, it)) },
                label = stringResource(R.string.g),
                enabled = isEditable,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                isWrong = food == null,
                modifier =
                    Modifier.width(FIELD_WIDTH)
                        .semantics { contentDescription = spoken }
                        .testTag("scan-meal-grams-${line.key}"),
            )
            IconButton(
                onClick = { onEvent(ScanMealEvent.Remove(line.key)) },
                enabled = isEditable,
                modifier = Modifier.testTag("scan-meal-remove-${line.key}"),
            ) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    stringResource(R.string.meal_scan_remove, name),
                    tint = KhepriTheme.colors.mutedForeground,
                )
            }
        }
    }
}

/** Names who gets the photo before one is sent. */
@Composable
private fun PhotoSection(
    reader: PlateReader,
    state: ScanMealUiState,
    onEvent: (ScanMealEvent) -> Unit,
    hasCamera: Boolean,
) {
    val sends =
        if (reader.own) R.string.sends_the_photo_to_x_on_your_own_key_to else R.string.sends_the_photo_to_x_to_estimate
    val asks =
        when {
            state.work == ScanWork.Scanning -> R.string.reading_the_photo
            state.draft == null -> R.string.choose_a_photo
            else -> R.string.use_another_photo
        }
    GroupedSection(footer = stringResource(sends, reader.provider)) {
        state.problem?.let { problem ->
            GroupedRow(Modifier.testTag("scan-meal-problem").semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(stringResource(problem.text), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Box {
            NavigationRow(
                stringResource(asks),
                onClick = { onEvent(ScanMealEvent.Choose(open = true)) },
                icon = painterResource(NutritionR.drawable.ic_camera),
                chevron = false,
                tint = KhepriTheme.colors.signal,
                enabled = state.work == null,
                modifier = Modifier.testTag("scan-meal-photo"),
            )
            ActionMenu(
                state.isChoosing,
                listOfNotNull(
                    RowAction(stringResource(R.string.take_photo), NutritionR.drawable.ic_camera, "scan-meal-camera") {
                            onEvent(ScanMealEvent.TakePhoto)
                        }
                        .takeIf { hasCamera },
                    RowAction(
                        stringResource(R.string.photo_library),
                        NutritionR.drawable.ic_photo,
                        "scan-meal-library",
                    ) {
                        onEvent(ScanMealEvent.PickPhoto)
                    },
                ),
                onDismiss = { onEvent(ScanMealEvent.Choose(open = false)) },
            )
        }
    }
}

private val ScanProblem.text: Int
    get() =
        when (this) {
            ScanProblem.Menu -> R.string.that_looks_like_a_menu_or_a_recipe_take
            ScanProblem.NoFood -> R.string.no_food_was_found_in_that_photo_try
            ScanProblem.Unreadable -> R.string.that_photo_couldnt_be_read
            ScanProblem.NoCamera -> R.string.plan_import_no_camera
        }

private val FIELD_WIDTH = 96.dp

@Preview
@Composable
private fun ScanMealPreview() {
    KhepriTheme { ScanMealContent(previewScan, onEvent = {}, hasCamera = true) }
}

internal val previewPlate =
    MealEstimate(
        name = "Salmon bowl",
        foods =
            listOf(
                MealEstimate.Food("Salmon", 140.0, PlanMacros(287.0, proteinG = 29.0, carbG = 0.0, fatG = 19.0)),
                MealEstimate.Food("Rice, cooked", 180.0, PlanMacros(228.5, proteinG = 5.0, carbG = 51.0, fatG = 0.5)),
                MealEstimate.Food("Oil, added", 8.0, PlanMacros(72.0, proteinG = 0.0, carbG = 0.0, fatG = 8.0)),
            ),
        totals = PlanMacros(587.5, proteinG = 34.0, carbG = 51.0, fatG = 27.5),
        confidence = MealEstimate.Confidence.Medium,
        notes = "The amount of oil is a guess.",
    )

internal val previewScan =
    ScanMealUiState(
        reader = PlateReader("Anthropic (Claude)", own = false),
        draft = PlateDraft.of(previewPlate, "1f0e3dad-9990-4b2b-8a4e-3f2f7c0f7a11"),
        work = null,
    )
