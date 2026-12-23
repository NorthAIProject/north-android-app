package com.fernandocorreia.khepri.feature.settings.data.repository

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.endpoint.SettingsApi
import com.fernandocorreia.khepri.core.common.DefaultDispatcherProvider
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.database.KhepriDatabase
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.SnapshotCache
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Headers
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StoredUnitsTest {
    private val server = MockWebServer()
    private val signedIn =
        object : SignedInState {
            override val account = MutableStateFlow<String?>("a")
        }
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), KhepriDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Before fun start() = server.start()

    @After
    fun stop() {
        scope.cancel()
        server.close()
        database.close()
    }

    /** Another one is another process. */
    private fun units(): StoredUnits {
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        val cache = SnapshotCache(database, ApiJson.default, clock, DefaultDispatcherProvider())
        return StoredUnits(
            khepriRetrofit(server.url("/").toString(), client).create(SettingsApi::class.java),
            AccountSnapshots(cache, Provider { signedIn }, scope, clock),
        )
    }

    @Test
    fun `the units are known after the server said them once, with no connection too`() = runTest {
        assertNull(units().imperial.first())
        val body = """{"unitsSystem":"imperial","defaultGoal":"","defaultMacroSplit":""}"""
        server.enqueue(MockResponse(200, Headers.headersOf("Content-Type", "application/json"), body))
        units().refresh()
        assertEquals(true, units().imperial.first())
        server.enqueue(MockResponse(500, Headers.headersOf(), ""))
        val offline = units()
        offline.refresh()
        assertEquals(true, offline.imperial.first())
    }
}
