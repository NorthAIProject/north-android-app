package com.fernandocorreia.khepri.feature.coach.data

import android.graphics.Bitmap
import android.net.Uri
import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.endpoint.ConversationsApi
import com.fernandocorreia.khepri.core.api.endpoint.ExercisesApi
import com.fernandocorreia.khepri.core.api.model.ConversationDetailDto
import com.fernandocorreia.khepri.core.api.model.ConversationListDto
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.GraceKeeper
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.database.KhepriDatabase
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.SnapshotCache
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.core.network.sse.SseClient
import com.fernandocorreia.khepri.feature.coach.data.remote.AttachmentBodies
import com.fernandocorreia.khepri.feature.coach.data.remote.CoachStreams
import com.fernandocorreia.khepri.feature.coach.data.remote.CoachUploadApi
import com.fernandocorreia.khepri.feature.coach.data.remote.ContentAttachmentBodies
import com.fernandocorreia.khepri.feature.coach.data.remote.ContentPickedFiles
import com.fernandocorreia.khepri.feature.coach.data.repository.CoachRepositoryImpl
import com.fernandocorreia.khepri.feature.coach.data.repository.RemoteExerciseCatalog
import com.fernandocorreia.khepri.feature.coach.domain.model.Attachment
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachStreamException
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.ExerciseSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.PickedFile
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachRepositoryImplTest {
    private val server = MockWebServer()
    private val account = MutableStateFlow<String?>("a")
    private val signedIn =
        object : SignedInState {
            override val account = this@CoachRepositoryImplTest.account
        }
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), KhepriDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val rows = database.snapshots()
    private val clock = Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC)
    private val dispatchers =
        object : DispatcherProvider {
            override val main = Dispatchers.Default
            override val io = Dispatchers.Default
            override val default = Dispatchers.Default
        }
    private val cache = SnapshotCache(database, ApiJson.default, clock, dispatchers)
    private val accountScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val snapshots by lazy { AccountSnapshots(cache, Provider { signedIn }, accountScope, clock) }
    private lateinit var repository: CoachRepositoryImpl
    private lateinit var exercises: RemoteExerciseCatalog
    private var bodies = AttachmentBodies { _, type -> "%PDF-1.7".toRequestBody(type) }

    private val graced = mutableListOf<String>()
    private val grace =
        GraceKeeper(
            starter = { name ->
                graced += name
                true
            },
            clock = Clock.systemUTC(),
        )

    @Before
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        val base = server.url("/").toString()
        val retrofit = khepriRetrofit(base, client)
        exercises = RemoteExerciseCatalog(retrofit.create(ExercisesApi::class.java))
        repository =
            CoachRepositoryImpl(
                retrofit.create(ConversationsApi::class.java),
                retrofit.create(CoachUploadApi::class.java),
                CoachStreams(SseClient(client), base),
                AttachmentBodies { file, type -> bodies.body(file, type) },
                snapshots,
                grace,
            )
    }

    @After
    fun stop() {
        accountScope.cancel()
        server.close()
        database.close()
    }

    @Test
    fun `the list is cached - the stored list shows before the network answers`() = runTest {
        seedList(listOf("33333333-3333-3333-3333-333333333333"))
        assertEquals(listOf("Push-up form"), repository.conversations.first()?.value?.map { it.title })

        answer(golden("conversations"))
        assertEquals(Outcome.Ok(Unit), repository.refreshConversations())
        val list = repository.conversations.first()?.value
        assertEquals(listOf("Push-up form", "Reflection"), list?.map { it.title })
        assertEquals(listOf(ConversationKind.Chat, ConversationKind.Reflection), list?.map { it.kind })
        assertEquals("/api/v1/conversations", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `a failed refresh keeps the list and says why`() = runTest {
        seedList(listOf("33333333-3333-3333-3333-333333333333"))
        answer("""{"error":{"message":"down"}}""", code = 500)
        assertTrue(repository.refreshConversations() is Outcome.Err)
        val cached = repository.conversations.first()
        assertEquals(1, cached?.value?.size)
        assertEquals(AppError.Server(500, "down", null), cached?.refreshError)
    }

    @Test
    fun `a refreshed list drops stored threads it no longer holds`() = runTest {
        seedThread(KEPT)
        seedThread(GONE)
        answer(golden("conversations"))
        repository.refreshConversations()
        assertNotNull(stored("coach.thread:$KEPT"))
        assertNull(stored("coach.thread:$GONE"))
    }

    @Test
    fun `an opened thread's newest page is cached, an older page is not written`() = runTest {
        answer(golden("conversation"))
        val newest = repository.conversation(KEPT)
        assertEquals("Push-up form", (newest as Outcome.Ok).value.conversation.title)
        assertEquals(listOf("push-up"), newest.value.messages.last().exercises)
        assertEquals(true, newest.value.messages.last().helpful)
        assertEquals(newest.value, repository.thread(KEPT).first()?.value)

        answer(golden("conversation") { JsonObject(it + ("messages" to JsonArray(emptyList()))) })
        assertTrue(repository.conversation(KEPT, before = "cursor-1") is Outcome.Ok)
        assertEquals(newest.value, repository.thread(KEPT).first()?.value)
        server.takeRequest()
        assertEquals("before=cursor-1", server.takeRequest().url.encodedQuery)
    }

    @Test
    fun `a list or thread answer landing after sign-out is dropped`() = runTest {
        // Both answers wait until the account has signed out, however slow the machine.
        val signedOut = CountDownLatch(1)
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    signedOut.await(5, TimeUnit.SECONDS)
                    val name =
                        if (request.url.encodedPath.endsWith("/conversations")) "conversations" else "conversation"
                    return MockResponse.Builder()
                        .addHeader("Content-Type", "application/json")
                        .body(golden(name).toString())
                        .build()
                }
            }
        val list = async(Dispatchers.Default) { repository.refreshConversations() }
        val thread = async(Dispatchers.Default) { repository.conversation(KEPT) }
        awaitRequests(2)
        account.value = null
        snapshots.afterLogout(SignOutReason.Explicit)
        database.clearAllTables()
        account.value = "b"
        signedOut.countDown()
        assertEquals(Outcome.Err(AppError.SignedOut), list.await())
        assertEquals(Outcome.Err(AppError.SignedOut), thread.await())
        assertNull(repository.conversations.first())
        assertNull(repository.thread(KEPT).first())
        assertNull(rows.observe("a", "coach.conversations").first())
    }

    @Test
    fun `a thread the disk refuses still reaches the screen`() = runTest {
        database.useWriterConnection { it.executeSQL("ALTER TABLE snapshots RENAME TO gone") }
        answer(golden("conversation"))
        assertTrue(repository.conversation(KEPT) is Outcome.Ok)
        assertEquals("Push-up form", repository.thread(KEPT).first()?.value?.conversation?.title)
    }

    @Test
    fun `a reply posts its text and attachment, reads the stream by name, and ends at done`() = runTest {
        stream(
            "token" to """{"text":"Try"}""",
            "status" to """{"line":"is looking up exercises"}""",
            "token" to """{"text":" goblet squats."}""",
            "exercises" to """{"slugs":["goblet-squat"]}""",
            "done" to """{"messageId":"m2"}""",
            "token" to """{"text":"after done"}""",
        )
        val events = repository.reply("c1", "How do I squat?", "m5").toList()
        assertEquals(
            listOf(
                CoachEvent.Token("Try"),
                CoachEvent.Working,
                CoachEvent.Token(" goblet squats."),
                CoachEvent.Exercises(listOf("goblet-squat")),
                CoachEvent.Done("m2"),
            ),
            events,
        )
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/conversations/c1/reply", request.url.encodedPath)
        assertEquals("text/event-stream", request.headers["Accept"])
        assertEquals(setOf("text", "mediaId"), body(request).keys)
        assertEquals("""{"text":"How do I squat?","mediaId":"m5"}""", request.body?.utf8())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `an exercise a reply names is looked up live for its card`() = runTest {
        answer(golden("exercise"))
        assertEquals(
            Outcome.Ok(ExerciseSummary("push-up", "Push-Up", listOf("chest"), listOf("triceps", "shoulders"))),
            exercises.exercise("push-up"),
        )
        assertEquals("/api/v1/exercises/push-up", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `each long call holds a grace while it runs and lets it go`() = runTest {
        stream("token" to """{"text":"Hi"}""", "done" to """{"messageId":"m2"}""")
        repository.reply("c1", "Hello", null).collect {
            assertEquals("held while the stream is read", 1, grace.holders.value)
        }
        stream("done" to "{}")
        repository.resume("c1").toList()
        server.enqueue(MockResponse.Builder().code(204).build())
        repository.decide("c1", "m1", approve = true)
        assertEquals(listOf("Coach reply", "Coach reply", "Coach approval"), graced)
        assertEquals(0, grace.holders.value)
    }

    @Test
    fun `a turn that stops to ask ends at done with no message`() = runTest {
        stream(
            "approval" to """{"messageId":"m1","calls":[{"name":"log_water","summary":"Log water"}]}""",
            "done" to "{}",
        )
        val events = repository.reply("c1", "Log water", null).toList()
        assertTrue(events.first() is CoachEvent.Approval)
        assertEquals(CoachEvent.Done(null), events.last())
        assertEquals("""{"text":"Log water"}""", server.takeRequest().body?.utf8())
    }

    @Test
    fun `a refusal before the stream fails with its error`() = runTest {
        answer("""{"error":{"message":"Say something first.","fields":{"text":"Say something first."}}}""", code = 422)
        assertEquals(
            AppError.FieldValidation("Say something first.", mapOf("text" to "Say something first.")),
            streamFailure { repository.reply("c1", "", null).toList() },
        )
        answer("""{"error":{"message":"The coach is busy right now."}}""", code = 503)
        assertEquals(
            AppError.Server(503, "The coach is busy right now.", null),
            streamFailure { repository.reply("c1", "Hi", null).toList() },
        )
        answer("""{"error":{"message":"Slow down."}}""", code = 429)
        assertEquals(
            AppError.Server(429, "Slow down.", null),
            streamFailure { repository.reply("c1", "Hi", null).toList() },
        )
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `a frame the app cannot read fails as an invalid response`() = runTest {
        stream("token" to """{"nope":1}""")
        assertEquals(AppError.InvalidResponse, streamFailure { repository.reply("c1", "Hi", null).toList() })
    }

    @Test
    fun `resume posts no body, and a 409 fails with Conflict`() = runTest {
        stream("token" to """{"text":"Logged."}""", "done" to """{"messageId":"m3"}""")
        assertEquals(CoachEvent.Done("m3"), repository.resume("c1").toList().last())
        val request = server.takeRequest()
        assertEquals("/api/v1/conversations/c1/resume", request.url.encodedPath)
        assertEquals(0L, request.bodySize)

        answer("""{"error":{"message":"This reply has already been written."}}""", code = 409)
        val error = streamFailure { repository.resume("c1").toList() }
        assertTrue(error is AppError.Conflict)
    }

    @Test
    fun `a decision posts approve, a cleared rating sends null`() = runTest {
        answer("", code = 204)
        assertEquals(Outcome.Ok(Unit), repository.decide("c1", "m1", approve = true))
        val decision = server.takeRequest()
        assertEquals("/api/v1/conversations/c1/tools/m1", decision.url.encodedPath)
        assertEquals("""{"approve":true}""", decision.body?.utf8())

        val message = golden("conversation").jsonObject["messages"]?.jsonArray?.last().toString()
        answer(message)
        val rated = repository.rate("c1", "m3", helpful = null)
        assertEquals("""{"helpful":null}""", server.takeRequest().body?.utf8())
        assertEquals(listOf("push-up"), (rated as Outcome.Ok).value.exercises)
    }

    @Test
    fun `starting sends the kind, deleting refreshes the list`() = runTest {
        answer(golden("conversations").jsonObject["conversations"]?.jsonArray?.last().toString(), code = 201)
        val started = repository.start(ConversationKind.Reflection)
        assertEquals(ConversationKind.Reflection, (started as Outcome.Ok).value.kind)
        assertEquals("""{"kind":"reflection"}""", server.takeRequest().body?.utf8())

        answer("", code = 204)
        answer(golden("conversations"))
        assertEquals(Outcome.Ok(Unit), repository.delete(KEPT))
        assertEquals("DELETE", server.takeRequest().method)
        assertEquals("/api/v1/conversations", server.takeRequest().url.encodedPath)
        assertEquals(2, repository.conversations.first()?.value?.size)
    }

    @Test
    fun `upload sends the file in multipart field file with its name and type`() = runTest {
        answer(golden("chat_attachment").toString(), code = 201)
        val sent = repository.upload("c1", PickedFile("content://picked/1", "dieta.pdf", "", size = 8))
        assertEquals(
            Outcome.Ok(Attachment("55555555-5555-5555-5555-555555555555", false, "application/pdf", "dieta.pdf")),
            sent,
        )
        val request = server.takeRequest()
        assertEquals("/api/v1/conversations/c1/attachments", request.url.encodedPath)
        assertTrue(request.headers["Content-Type"].orEmpty().startsWith("multipart/form-data"))
        val body = request.body?.utf8().orEmpty()
        assertTrue(body, body.contains("""Content-Disposition: form-data; name="file"; filename="dieta.pdf""""))
        assertTrue(body, body.contains("Content-Type: application/pdf"))
        assertTrue(body, body.contains("%PDF-1.7"))
    }

    @Test
    fun `a prepared photo goes up whole as photo jpg`() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        bodies = ContentAttachmentBodies(context.contentResolver)
        val picture = File(context.cacheDir, "IMG_0002.png")
        picture.outputStream().use {
            Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        val photos =
            ContentPickedFiles(
                context.contentResolver,
                { File(context.cacheDir, "photos") },
                dispatchers,
                Clock.systemUTC(),
            )
        val photo = requireNotNull(photos.read(Uri.fromFile(picture).toString(), photo = true))
        answer(golden("chat_attachment").toString(), code = 201)
        repository.upload("c1", photo)
        val text = String(server.takeRequest().body?.toByteArray() ?: ByteArray(0), Charsets.ISO_8859_1)
        assertTrue(text, text.contains("""name="file"; filename="photo.jpg""""))
        assertTrue(text, text.contains("Content-Type: image/jpeg"))
        val jpeg = String(File(requireNotNull(Uri.parse(photo.uri).path)).readBytes(), Charsets.ISO_8859_1)
        assertTrue("the whole JPEG goes up", jpeg.length.toLong() == photo.size && text.contains(jpeg))
    }

    @Test
    fun `a document the picker names without an extension goes up with one`() = runTest {
        answer(golden("chat_attachment").toString(), code = 201)
        repository.upload("c1", PickedFile("content://picked/2", "notes", "application/pdf", size = 8))
        val body = server.takeRequest().body?.utf8().orEmpty()
        assertTrue(body, body.contains("""name="file"; filename="notes.pdf""""))
    }

    @Test
    fun `an upload the server finds too large answers 413`() = runTest {
        answer("""{"error":{"message":"That file is larger than 8 MB."}}""", code = 413)
        assertEquals(
            Outcome.Err(AppError.Server(413, "That file is larger than 8 MB.", null)),
            repository.upload("c1", PickedFile("content://picked/1", "big.pdf", "application/pdf", size = 8)),
        )
    }

    private fun answer(body: Any, code: Int = 200, delayMs: Long = 0) =
        server.enqueue(
            MockResponse.Builder()
                .code(code)
                .addHeader("Content-Type", "application/json")
                .body(body.toString())
                .headersDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
        )

    private fun stream(vararg frames: Pair<String, String>) =
        server.enqueue(
            MockResponse.Builder()
                .addHeader("Content-Type", "text/event-stream")
                .body(frames.joinToString("") { (name, data) -> "event: $name\ndata: $data\n\n" })
                .build()
        )

    private suspend fun streamFailure(collect: suspend () -> Unit): AppError =
        try {
            collect()
            fail("the stream did not fail")
            error("unreachable")
        } catch (e: CoachStreamException) {
            e.error
        }

    private fun golden(name: String, edit: (JsonObject) -> JsonObject = { it }): JsonObject {
        val text = requireNotNull(javaClass.getResource("/$name.golden.json")) { name }.readText()
        return edit(ApiJson.default.parseToJsonElement(text).jsonObject)
    }

    private fun body(request: RecordedRequest): JsonObject =
        ApiJson.default.parseToJsonElement(request.body?.utf8().orEmpty()).jsonObject

    private suspend fun seedList(ids: List<String>) {
        val list = ApiJson.default.decodeFromJsonElement(ConversationListDto.serializer(), golden("conversations"))
        val kept = list.copy(conversations = list.conversations.filter { it.id in ids })
        cache.putIf({ true }, "a", "coach.conversations", kept, ConversationListDto.serializer())
    }

    private suspend fun seedThread(id: String) {
        val detail = ApiJson.default.decodeFromJsonElement(ConversationDetailDto.serializer(), golden("conversation"))
        cache.putIf({ true }, "a", "coach.thread:$id", detail, ConversationDetailDto.serializer())
    }

    private suspend fun stored(key: String) = rows.observe("a", key).first()

    private suspend fun awaitRequests(count: Int) =
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (server.requestCount < count) delay(10) } }

    private companion object {
        const val KEPT = "33333333-3333-3333-3333-333333333333"
        const val GONE = "99999999-9999-9999-9999-999999999999"
    }
}
