package com.fernandocorreia.khepri.feature.crews.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.endpoint.BlocksApi
import com.fernandocorreia.khepri.core.api.endpoint.CrewsApi
import com.fernandocorreia.khepri.core.api.endpoint.ModerationApi
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SharedFlowDataChangeBus
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.database.KhepriDatabase
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.SnapshotCache
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.core.network.sse.SseClient
import com.fernandocorreia.khepri.feature.crews.data.remote.CrewLiveStream
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewMessagesRepositoryImpl
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewPages
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewSpaceRepositoryImpl
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewUnreadCounts
import com.fernandocorreia.khepri.feature.crews.data.repository.CrewsRepositoryImpl
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals

/** The crews' data layer of the account [ANA], against a stub server and a database in memory. */
abstract class CrewsDataTest {
    protected val server = MockWebServer().apply { start() }
    protected val account = MutableStateFlow<String?>(ANA)
    protected val bus = SharedFlowDataChangeBus()
    private val base = server.url("/").toString()
    private val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
    private val retrofit = khepriRetrofit(base, client)
    private val api = retrofit.create(CrewsApi::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val signedIn =
        object : SignedInState {
            override val account = this@CrewsDataTest.account
        }
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), KhepriDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val clock = Clock.fixed(Instant.parse("2026-10-20T09:00:00Z"), ZoneOffset.UTC)
    private val dispatchers =
        object : DispatcherProvider {
            override val main = Dispatchers.Default
            override val io = Dispatchers.Default
            override val default = Dispatchers.Default
        }
    private val snapshots =
        AccountSnapshots(
            SnapshotCache(database, ApiJson.default, clock, dispatchers),
            Provider { signedIn },
            scope,
            clock,
        )
    internal val unread = CrewUnreadCounts(api, Provider { signedIn }, scope)
    internal val pages = CrewPages(snapshots, unread, bus, scope)
    internal val crews = CrewsRepositoryImpl(api, retrofit.create(BlocksApi::class.java), pages, signedIn)
    internal val space = CrewSpaceRepositoryImpl(api, CrewLiveStream(SseClient(client), base), pages, signedIn)
    internal val messages = CrewMessagesRepositoryImpl(api, retrofit.create(ModerationApi::class.java), pages, unread)

    @After
    fun stop() {
        scope.cancel()
        database.close()
        server.close()
    }

    protected fun answer(body: String, code: Int = 200) =
        server.enqueue(
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
        )

    protected suspend fun change(request: String, write: suspend () -> Outcome<Unit>) {
        server.enqueue(MockResponse.Builder().code(204).build())
        assertEquals(Outcome.Ok(Unit), write())
        assertEquals(request, sent())
    }

    /** The next request as `METHOD path?query body`. */
    protected fun sent(): String =
        requireNotNull(server.takeRequest(SENT_WITHIN_S, TimeUnit.SECONDS)).let { request ->
            val path = request.url.encodedPath + request.url.encodedQuery?.let { "?$it" }.orEmpty()
            listOf(request.method, path, request.body?.utf8().orEmpty()).joinToString(" ").trim()
        }

    /** One of the contract's golden responses. */
    protected fun golden(name: String): String =
        requireNotNull(CrewsDataTest::class.java.getResource("/$name.golden.json")) { name }.readText()

    protected companion object {
        const val CREW = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee"
        const val GENERAL = "cccccccc-cccc-cccc-cccc-cccccccccccc"
        const val ANA = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
        const val LEO = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"
        private const val SENT_WITHIN_S = 5L
    }
}
