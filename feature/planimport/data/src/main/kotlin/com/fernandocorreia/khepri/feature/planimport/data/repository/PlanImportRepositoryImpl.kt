package com.fernandocorreia.khepri.feature.planimport.data.repository

import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.endpoint.NutritionApi
import com.fernandocorreia.khepri.core.api.endpoint.TrainingApi
import com.fernandocorreia.khepri.core.api.model.ImportedPlanDto
import com.fernandocorreia.khepri.core.api.model.MacroOverageDto
import com.fernandocorreia.khepri.core.api.model.MealImportCommitDto
import com.fernandocorreia.khepri.core.api.model.MealImportRefusalDto
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.multipart.PickedFileBodies
import com.fernandocorreia.khepri.core.network.multipart.part
import com.fernandocorreia.khepri.feature.planimport.data.remote.PlanUploadApi
import com.fernandocorreia.khepri.feature.planimport.data.remote.toDraft
import com.fernandocorreia.khepri.feature.planimport.data.remote.toDto
import com.fernandocorreia.khepri.feature.planimport.data.remote.toOverage
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealSave
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanDrafts
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutDraft
import com.fernandocorreia.khepri.feature.planimport.domain.repository.PlanImportRepository
import javax.inject.Inject
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response

/** iOS `PlanImportService`. It holds no state: a draft lives only in the sheet that reviews it. */
internal class PlanImportRepositoryImpl
@Inject
constructor(
    private val upload: PlanUploadApi,
    private val training: TrainingApi,
    private val nutrition: NutritionApi,
    private val bodies: PickedFileBodies,
) : PlanImportRepository {
    override suspend fun parse(file: PickedFile, expecting: PlanKind): Outcome<PlanDrafts> =
        apiCall(
            map = { found ->
                // The contract promises at least one; an answer without any is not one the review can show.
                require(found.workout != null || found.meal != null)
                PlanDrafts(found.workout?.toDraft(), found.meal?.toDraft(), found.unread)
            }
        ) {
            upload.parse(expecting.wire, bodies.part(FILE_FIELD, file))
        }

    override suspend fun saveWorkout(draft: WorkoutDraft): Outcome<Unit> =
        apiCall(map = {}) { training.commitWorkoutImport(draft.toDto()) }

    override suspend fun previewMeal(draft: MealDraft): Outcome<MealDraft> =
        apiCall(map = { it.toDraft() }) { nutrition.previewMealImport(draft.toDto()) }

    override suspend fun saveMeal(draft: MealDraft, confirmOverage: Boolean): Outcome<MealSave> {
        var corrected: MealDraft? = null
        val saved =
            apiCall<ImportedPlanDto, MealSave>(map = { MealSave.Saved }) {
                val response = nutrition.commitMealImport(MealImportCommitDto(draft.toDto(), confirmOverage))
                if (response.code() == UNPROCESSABLE) {
                    // The refusal carries the draft beside the error, which is all an AppError keeps.
                    val body = response.errorBody()?.string().orEmpty()
                    corrected = refusedDraft(body)
                    Response.error(UNPROCESSABLE, body.toResponseBody())
                } else {
                    response
                }
            }
        return if (saved is Outcome.Err) saved.error.asSave(corrected) else saved
    }

    private fun AppError.asSave(corrected: MealDraft?): Outcome<MealSave> {
        val over = (this as? AppError.Conflict)?.newerVersionJson?.let(::overage)
        return when {
            over != null -> Outcome.Ok(over)
            corrected != null -> Outcome.Ok(MealSave.Refused(this, corrected))
            else -> Outcome.Err(this)
        }
    }

    private fun overage(body: String): MealSave.Over? = runCatching {
        MealSave.Over(ApiJson.default.decodeFromString<MacroOverageDto>(body).toOverage())
    }
        .getOrNull()

    private fun refusedDraft(body: String): MealDraft? = runCatching {
        ApiJson.default.decodeFromString<MealImportRefusalDto>(body).draft.toDraft()
    }
        .getOrNull()

    private val PlanKind.wire: String
        get() =
            when (this) {
                PlanKind.Workout -> "workout"
                PlanKind.Meal -> "meal"
            }

    private companion object {
        const val FILE_FIELD = "file"
        const val UNPROCESSABLE = 422
    }
}
