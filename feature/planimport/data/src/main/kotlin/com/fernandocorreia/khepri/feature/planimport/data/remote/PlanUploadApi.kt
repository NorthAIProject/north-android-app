package com.fernandocorreia.khepri.feature.planimport.data.remote

import com.fernandocorreia.khepri.core.api.model.PlanImportDraftsDto
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

/**
 * `parsePlanImport`, hand-written: multipart operations are excluded from the generated client. Its path is in the
 * operation index, so the default client gives it the long read timeout.
 */
internal interface PlanUploadApi {
    @Multipart
    @POST("plans/import/parse")
    suspend fun parse(@Query("expect") expect: String, @Part file: MultipartBody.Part): Response<PlanImportDraftsDto>
}
