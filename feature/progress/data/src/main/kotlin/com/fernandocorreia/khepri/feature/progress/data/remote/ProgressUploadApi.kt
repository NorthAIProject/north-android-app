package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.BodyFatResultDto
import com.fernandocorreia.khepri.core.api.model.ProgressCheckCreatedDto
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

/** `createProgressCheck` and `estimateBodyFat`: multipart operations are not in the generated client. */
internal interface ProgressUploadApi {
    @Multipart
    @POST("progress/checks")
    suspend fun create(@Part parts: List<MultipartBody.Part>): Response<ProgressCheckCreatedDto>

    @Multipart
    @POST("progress/checks/body-fat")
    suspend fun read(@Part parts: List<MultipartBody.Part>): Response<BodyFatResultDto>
}
