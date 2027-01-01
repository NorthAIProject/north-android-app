package com.fernandocorreia.khepri.feature.widgets.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.database.DatabaseCleaner
import com.fernandocorreia.khepri.core.database.KhepriDatabase
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.SnapshotCache
import com.fernandocorreia.khepri.feature.widgets.data.repository.WidgetRepositoryImpl
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.model.HeldMood
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WidgetRepositoryImplTest {
    private val signedIn =
        object : SignedInState {
            override val account = MutableStateFlow<String?>("a")
        }
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), KhepriDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val clock = Clock.fixed(Instant.parse("2026-09-23T09:00:00Z"), ZoneOffset.UTC)
    private val dispatchers =
        object : DispatcherProvider {
            override val main = Dispatchers.Default
            override val io = Dispatchers.Default
            override val default = Dispatchers.Default
        }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val glance = Glance(LocalDate.of(2026, 9, 23), DayNumbers(6, false, 1250, 2500), null)
    private val mood = HeldMood(4, clock.instant())

    /** A new one is a new process. */
    private fun widgets() =
        WidgetRepositoryImpl(
            AccountSnapshots(SnapshotCache(database, Json, clock, dispatchers), Provider { signedIn }, scope, clock)
        )

    @After
    fun stop() {
        scope.cancel()
        database.close()
    }

    @Test
    fun `the next process draws what the last one read`() = runTest {
        widgets().keep(glance)
        widgets().hold(mood)
        assertEquals(glance, widgets().glance().first())
        assertEquals(mood, widgets().mood().first())
    }

    @Test
    fun `a mood let go is gone, and the day stays`() = runTest {
        val widgets = widgets()
        widgets.keep(glance)
        widgets.hold(mood)
        widgets.hold(null)
        assertNull(widgets.mood().first())
        assertEquals(glance, widgets.glance().first())
    }

    @Test
    fun `a day let go is gone for the next process too, and the mood stays`() = runTest {
        widgets().keep(glance)
        widgets().hold(mood)
        widgets().forgetDay()
        assertNull(widgets().glance().first())
        assertEquals(mood, widgets().mood().first())
    }

    @Test
    fun `nothing is left after a sign-out, nor written by what was still running`() = runTest {
        widgets().keep(glance)
        widgets().hold(mood)
        signedIn.account.value = null
        DatabaseCleaner(database).afterLogout(SignOutReason.Unauthorized)
        widgets().keep(glance)
        signedIn.account.value = "a"
        assertNull(widgets().glance().first())
        assertNull(widgets().mood().first())
    }
}
