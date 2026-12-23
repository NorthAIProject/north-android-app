package com.fernandocorreia.khepri.feature.training.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.database.KhepriDatabase
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.SnapshotCache
import java.time.Clock
import java.time.Instant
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
    private val clock = Clock.fixed(Instant.parse("2026-10-07T09:00:00Z"), ZoneOffset.UTC)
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

    override fun close() {
        scope.cancel()
        database.close()
    }
}
