package com.fernandocorreia.khepri.feature.wellbeing.data.remote

import com.fernandocorreia.khepri.core.api.model.KnowledgeDocumentDto
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

/** `uploadKnowledge`, hand-written: multipart operations are excluded from the generated client. */
internal interface KnowledgeUploadApi {
    @Multipart
    @POST("knowledge/uploads")
    suspend fun upload(@Part file: MultipartBody.Part): Response<KnowledgeDocumentDto>
}
