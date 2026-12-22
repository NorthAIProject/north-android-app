package com.fernandocorreia.khepri.feature.settings.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Streaming

/**
 * `exportAccount`, hand-written: the generated call reads the whole archive, every stored photo included, into memory
 * before it returns.
 */
internal interface ExportApi {
    @Streaming @GET("account/export") suspend fun export(): Response<ResponseBody>
}
