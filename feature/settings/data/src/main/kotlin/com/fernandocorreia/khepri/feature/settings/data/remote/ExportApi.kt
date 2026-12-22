package com.fernandocorreia.khepri.feature.settings.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Streaming

/**
 * `exportAccount`, hand-written: the generated call reads the whole archive, every stored photo included, into memory
 * before it returns. Its Accept also keeps it from being retried: each request counts against the export limit.
 */
internal interface ExportApi {
    @Headers("Accept: application/zip") @Streaming @GET("account/export") suspend fun export(): Response<ResponseBody>
}
