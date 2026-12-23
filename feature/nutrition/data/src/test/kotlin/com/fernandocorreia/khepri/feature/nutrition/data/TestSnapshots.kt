package com.fernandocorreia.khepri.feature.nutrition.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.database.KhepriDatabase
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.SnapshotCache
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow

/** [AccountSnapshots] of the account "a" over a database in memory. A new [snapshots] is a new process. */
internal class TestSnapshots : AutoCloseable {
    private val signedIn =
        object : SignedInState {
            override val account = MutableStateFlow<String?>("a")
        }
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), KhepriDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    val clock = TestClock()
    private val open = mutableListOf<AccountSnapshots>()
    private val dispatchers =
        object : DispatcherProvider {
            override val main = Dispatchers.Default
            override val io = Dispatchers.Default
            override val default = Dispatchers.Default
        }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun snapshots() =
        AccountSnapshots(
                SnapshotCache(database, ApiJson.default, clock, dispatchers),
                Provider { signedIn },
                scope,
                clock,
            )
            .also { open += it }

    suspend fun signOut() {
        signedIn.account.value = null
        open.forEach { it.afterLogout(SignOutReason.Explicit) }
        signedIn.account.value = "a"
    }

    override fun close() {
        scope.cancel()
        database.close()
    }
}

/** Stands still until it is moved [forward]. */
internal class TestClock : Clock() {
    @Volatile private var now = Instant.parse("2026-10-07T09:00:00Z")

    fun forward(by: Duration) {
        now += by
    }

    override fun instant(): Instant = now

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this
}
