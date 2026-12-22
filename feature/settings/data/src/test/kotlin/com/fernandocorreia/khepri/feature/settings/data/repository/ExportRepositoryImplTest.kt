package com.fernandocorreia.khepri.feature.settings.data.repository

import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.settings.data.remote.ExportApi
import com.fernandocorreia.khepri.feature.settings.data.remote.ExportDocuments
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ExportRepositoryImplTest {
    private val server = MockWebServer()
    private val documents = FakeDocuments()
    private val zip = Random(1).nextBytes(300_000)
    private lateinit var repository: ExportRepositoryImpl

    @BeforeEach
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        val api = khepriRetrofit(server.url("/").toString(), client).create(ExportApi::class.java)
        repository = ExportRepositoryImpl(api, documents, OnIo)
    }

    @AfterEach fun stop() = server.close()

    private fun archive() =
        MockResponse.Builder().addHeader("Content-Type", "application/zip").body(Buffer().write(zip))

    @Test
    fun `the archive is written to the document picked, byte for byte`() = runBlocking {
        server.enqueue(archive().build())
        assertEquals(Outcome.Ok(Unit), repository.export(PICKED))
        val request = server.takeRequest()
        assertEquals("/api/v1/account/export", request.url.encodedPath)
        assertEquals("application/zip", request.headers["Accept"], "or the export is retried")
        assertArrayEquals(zip, documents.written[PICKED]?.toByteArray())
    }

    @Test
    fun `a refusal gives the server's reason and takes the empty document away`() = runBlocking {
        val body = """{"error":{"message":"You have exported your data a few times just now."}}"""
        server.enqueue(MockResponse.Builder().code(429).body(body).build())
        val error = (repository.export(PICKED) as Outcome.Err).error
        assertEquals(429, (error as AppError.Server).status)
        assertEquals("You have exported your data a few times just now.", error.message)
        assertEquals(listOf(PICKED), documents.deleted)
    }

    @Test
    fun `a refusal leaves an earlier export where it was`() = runBlocking {
        documents.written[PICKED] = ByteArrayOutputStream().apply { write(zip) }
        server.enqueue(MockResponse.Builder().code(429).body("{}").build())
        assertEquals(429, ((repository.export(PICKED) as Outcome.Err).error as AppError.Server).status)
        assertEquals(emptyList<String>(), documents.deleted)
        assertArrayEquals(zip, documents.written[PICKED]?.toByteArray())
    }

    @Test
    fun `an earlier export half replaced goes, it is no archive any more`() = runBlocking {
        documents.written[PICKED] = ByteArrayOutputStream().apply { write(zip) }
        server.enqueue(archive().onResponseBody(SocketEffect.ShutdownConnection).build())
        assertEquals(Outcome.Err(AppError.Network(interrupted = true)), repository.export(PICKED))
        assertEquals(listOf(PICKED), documents.deleted)
    }

    @Test
    fun `a download that breaks off leaves no half archive`() = runBlocking {
        server.enqueue(archive().onResponseBody(SocketEffect.ShutdownConnection).build())
        assertEquals(Outcome.Err(AppError.Network(interrupted = true)), repository.export(PICKED))
        assertEquals(listOf(PICKED), documents.deleted)
    }

    @Test
    fun `a phone that cannot write it says so`() = runBlocking {
        documents.failure = IOException("full")
        server.enqueue(archive().build())
        assertEquals(Outcome.Err(AppError.Storage), repository.export(PICKED))
        assertEquals(listOf(PICKED), documents.deleted)
    }

    @Test
    fun `an export cut short by sign-out leaves no half archive`() = runBlocking {
        documents.onWrite = { export?.cancel() }
        server.enqueue(archive().build())
        export = launch(Dispatchers.IO) { repository.export(PICKED) }
        export?.join()
        assertEquals(listOf(PICKED), documents.deleted)
        assertNull(documents.written[PICKED]?.takeIf { it.size() == zip.size })
    }

    private var export: Job? = null

    private companion object {
        const val PICKED = "content://documents/khepri-export.zip"
    }
}

/** Every write fails with [failure] when set; [onWrite] runs before each. */
private class FakeDocuments : ExportDocuments {
    val written = mutableMapOf<String, ByteArrayOutputStream>()
    val deleted = mutableListOf<String>()
    var failure: IOException? = null
    var onWrite: () -> Unit = {}

    override fun isEmpty(uri: String) = (written[uri]?.size() ?: 0) == 0

    override fun open(uri: String): OutputStream {
        val file = ByteArrayOutputStream().also { written[uri] = it }
        return object : OutputStream() {
            override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

            override fun write(bytes: ByteArray, off: Int, len: Int) {
                failure?.let { throw it }
                onWrite()
                file.write(bytes, off, len)
            }
        }
    }

    override fun delete(uri: String) {
        deleted += uri
    }
}

private object OnIo : DispatcherProvider {
    override val main = Dispatchers.IO
    override val io = Dispatchers.IO
    override val default = Dispatchers.IO
}
