package com.fernandocorreia.khepri.feature.nutrition.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.NutritionApi
import com.fernandocorreia.khepri.core.api.model.FoodLogDto
import com.fernandocorreia.khepri.core.api.model.LogMealRequestDto
import com.fernandocorreia.khepri.core.api.model.PortionRequestDto
import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.dates
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toDto
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toLog
import com.fernandocorreia.khepri.feature.nutrition.domain.model.FoodLog
import com.fernandocorreia.khepri.feature.nutrition.domain.model.LoggedPlate
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.FoodLogRepository
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import retrofit2.Response

@Singleton
internal class FoodLogRepositoryImpl
@Inject
constructor(private val api: NutritionApi, snapshots: AccountSnapshots, @AccountClock private val clock: Clock) :
    FoodLogRepository {
    private val page = MemoryPage(snapshots, Snapshot("food_log", FoodLogDto.serializer(), FoodLogDto::toLog))

    /** Only the log of the day it is, so yesterday's is gone at midnight, read again or not. */
    override fun observe(): Flow<Cached<FoodLog>?> =
        combine(page.observe(), clock.dates()) { read, today -> read?.takeIf { it.fetchedAt.day() == today } }

    override suspend fun refresh(): Outcome<Unit> = page.read { log { api.getFoodLog() } }

    override suspend fun logIngredient(ingredientId: String, grams: Double): Outcome<Unit> = write {
        api.logFood(PortionRequestDto(ingredientId, grams))
    }

    override suspend fun logMeal(mealId: String): Outcome<Unit> = write { api.logPlanMeal(LogMealRequestDto(mealId)) }

    override suspend fun logPlate(plate: LoggedPlate): Outcome<Unit> = write { api.logMealEstimate(plate.toDto()) }

    override suspend fun delete(entryId: String): Outcome<Unit> = write { api.deleteFoodLogEntry(entryId) }

    private suspend fun write(call: suspend () -> Response<FoodLogDto>): Outcome<Unit> =
        when (val answer = log(call)) {
            is Outcome.Ok -> Outcome.Ok(page.show(answer.value))
            is Outcome.Err -> answer
        }

    private suspend fun log(call: suspend () -> Response<FoodLogDto>): Outcome<FoodLogDto> =
        apiCall(map = { it.also(FoodLogDto::toLog) }, call)

    private fun Instant.day() = atZone(clock.zone).toLocalDate()
}
