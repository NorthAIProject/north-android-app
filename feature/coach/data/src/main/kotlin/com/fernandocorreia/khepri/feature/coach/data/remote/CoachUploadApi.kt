package com.fernandocorreia.khepri.feature.coach.data.remote

import com.fernandocorreia.khepri.core.api.model.ChatAttachmentDto
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

/**
 * `uploadChatAttachment`, hand-written: multipart operations are excluded from the generated client. Its path is in the
 * operation index, so the default client gives it the long read timeout.
 */
internal interface CoachUploadApi {
    @Multipart
    @POST("conversations/{id}/attachments")
    suspend fun upload(@Path("id") id: String, @Part file: MultipartBody.Part): Response<ChatAttachmentDto>
}
