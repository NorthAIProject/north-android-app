package com.fernandocorreia.khepri.feature.today.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.DayApi
import com.fernandocorreia.khepri.core.api.endpoint.FastingApi
import com.fernandocorreia.khepri.core.api.endpoint.TodayApi
import com.fernandocorreia.khepri.core.api.model.DayResponseDto
import com.fernandocorreia.khepri.core.api.model.FastStartInputDto
import com.fernandocorreia.khepri.core.api.model.TodayResponseDto
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.Prune
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.today.data.local.CacheKeys
import com.fernandocorreia.khepri.feature.today.data.remote.forCache
import com.fernandocorreia.khepri.feature.today.data.remote.toDay
import com.fernandocorreia.khepri.feature.today.data.remote.toToday
import com.fernandocorreia.khepri.feature.today.data.remote.toTrends
import com.fernandocorreia.khepri.feature.today.domain.model.Day
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrends
import com.fernandocorreia.khepri.feature.today.domain.model.Today
import com.fernandocorreia.khepri.feature.today.domain.repository.TodayRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/**
 * iOS `TodayStore` and `DayStore`, cache first, on [AccountSnapshots]: a refresh outlives the screen, and one answered
 * after a sign-out or an account switch writes nothing, on disk or in memory.
 */
internal class TodayRepositoryImpl
@Inject
constructor(
    private val todayApi: TodayApi,
    private val dayApi: DayApi,
    private val fastingApi: FastingApi,
    private val snapshots: AccountSnapshots,
    private val clock: Clock,
) : TodayRepository {
    override fun observeToday(): Flow<Cached<Today>?> = snapshots.observe(CacheKeys.TODAY)

    /**
     * Today and yesterday are written to disk, without sleep stages and blocks; every fetched day, with them, is held
     * in memory, so the sleep card draws its hypnogram until sign-out or process death. `isToday` is worked out on
     * read: a stored day stops being today at midnight.
     */
    override fun observeDay(date: LocalDate): Flow<Cached<Day>?> =
        snapshots.observe(CacheKeys.day(date)) { it.copy(isToday = date == today) }

    override suspend fun refreshToday(): Outcome<Unit> =
        snapshots.refresh(
            CacheKeys.TODAY,
            fetch = { apiCall(map = { it.also(TodayResponseDto::toToday) }) { todayApi.getToday() } },
        )

    override suspend fun refreshDay(date: LocalDate): Outcome<Unit> {
        val kept = CacheKeys.keptDays(clock)
        return snapshots.refresh(
            CacheKeys.day(date),
            // Today goes without a date, as on iOS: the server picks the day in the profile's time zone.
            fetch = {
                apiCall(map = { it.also(DayResponseDto::toDay) }) { dayApi.getDay(date.takeIf { it != today }) }
            },
            toDisk = { response -> response.forCache().takeIf { date in kept } },
            prune = Prune(CacheKeys.DAY_PREFIX, kept.map { CacheKeys.day(it).key }.toSet()),
            hold = true,
        )
    }

    override suspend fun startFast(hours: Int): Outcome<Unit> =
        apiCall(map = {}) { fastingApi.startFast(FastStartInputDto(targetHours = hours)) }

    override suspend fun stopFast(): Outcome<Unit> = apiCall(map = {}) { fastingApi.stopFast() }

    /** Live only, as iOS `DayService.trends`: never written to disk or held in memory. */
    override suspend fun trends(): Outcome<DayTrends> = apiCall(map = { it.toTrends() }) { dayApi.getDayTrends() }

    private val today: LocalDate
        get() = LocalDate.now(clock)
}
