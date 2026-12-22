package com.fernandocorreia.khepri.feature.settings.data.repository

import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.settings.data.remote.ExportApi
import com.fernandocorreia.khepri.feature.settings.data.remote.ExportDocuments
import com.fernandocorreia.khepri.feature.settings.domain.repository.ExportRepository
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody

internal class ExportRepositoryImpl
@Inject
constructor(
    private val api: ExportApi,
    private val documents: ExportDocuments,
    private val dispatchers: DispatcherProvider,
) : ExportRepository {
    override suspend fun export(destination: String): Outcome<Unit> =
        withContext(dispatchers.io) {
            var saved = false
            // The picker makes a new document before anything is asked of the server, or hands back one that was there.
            var ours = documents.isEmpty(destination)
            try {
                when (val answer = apiCall { api.export() }) {
                    is Outcome.Err -> answer
                    is Outcome.Ok -> save(answer.value, destination) { ours = true }.also { saved = it is Outcome.Ok }
                }
            } finally {
                if (!saved && ours) documents.delete(destination)
            }
        }

    /** [opened] runs once the document holds nothing but this export. */
    private suspend fun save(body: ResponseBody, destination: String, opened: () -> Unit): Outcome<Unit> = body.use {
        try {
            documents.open(destination).use { file ->
                opened()
                copy(it.byteStream(), file)
            }
        } catch (expected: IOException) {
            Outcome.Err(AppError.Storage)
        }
    }

    /** A break in the download is the network's; anything the file throws is left to the caller. */
    private suspend fun copy(from: InputStream, to: OutputStream): Outcome<Unit> {
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            currentCoroutineContext().ensureActive()
            val read =
                try {
                    from.read(buffer)
                } catch (expected: IOException) {
                    return Outcome.Err(AppError.Network(interrupted = true))
                }
            if (read < 0) return Outcome.Ok(Unit)
            to.write(buffer, 0, read)
        }
    }

    private companion object {
        const val BUFFER_BYTES = 64 * 1024
    }
}
