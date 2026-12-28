package com.fernandocorreia.khepri.feature.nutrition.data.remote

import com.fernandocorreia.khepri.core.api.model.MealScanDto
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

/** `scanMeal`: multipart operations are not in the generated client. */
internal interface PlateUploadApi {
    @Multipart @POST("nutrition/scans") suspend fun scan(@Part photo: MultipartBody.Part): Response<MealScanDto>
}
