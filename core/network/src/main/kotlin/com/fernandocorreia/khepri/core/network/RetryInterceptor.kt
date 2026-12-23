package com.fernandocorreia.khepri.core.network

import java.io.IOException
import okhttp3.ConnectionPool
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Retries a GET or HEAD once after a dropped connection, after [pause], on a new connection: Android closes the sockets
 * of an app in the background, so the next idle one in [pool] is likely dead too. Writes, event streams and archives
 * (an export counts against its limit when asked for) are never retried, and an HTTP error status is never retried. The
 * clients also turn off OkHttp's own connection retry.
 */
public class RetryInterceptor(private val pool: ConnectionPool, private val pause: () -> Unit) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val accept = request.header("Accept").orEmpty()
        val retryable = request.method in IDEMPOTENT && SINGLE_USE.none { it in accept }
        if (!retryable) return chain.proceed(request)
        return try {
            chain.proceed(request)
        } catch (e: IOException) {
            if (chain.call().isCanceled()) throw e
            pause()
            pool.evictAll()
            chain.proceed(request)
        }
    }

    public companion object {
        private val IDEMPOTENT = setOf("GET", "HEAD")
        private val SINGLE_USE = listOf("text/event-stream", "application/zip")
        public const val PRODUCTION_PAUSE_MS: Long = 500
    }
}
