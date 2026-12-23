package com.fernandocorreia.khepri.feature.nutrition.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.CalculatorApi
import com.fernandocorreia.khepri.core.api.model.CalculatorDto
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toBodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.data.remote.toDto
import com.fernandocorreia.khepri.feature.nutrition.domain.model.BodyAndGoal
import com.fernandocorreia.khepri.feature.nutrition.domain.model.GoalChoice
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Measurements
import com.fernandocorreia.khepri.feature.nutrition.domain.repository.BodyAndGoalRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import retrofit2.Response

@Singleton
internal class BodyAndGoalRepositoryImpl
@Inject
constructor(private val api: CalculatorApi, snapshots: AccountSnapshots) : BodyAndGoalRepository {
    private val page =
        MemoryPage(snapshots, Snapshot("calculator", CalculatorDto.serializer(), CalculatorDto::toBodyAndGoal))

    override fun observe(): Flow<Cached<BodyAndGoal>?> = page.observe()

    override suspend fun refresh(): Outcome<Unit> = page.read { ask { api.getCalculator() } }

    override suspend fun save(measurements: Measurements): Outcome<Unit> = write {
        api.recordBiometrics(measurements.toDto())
    }

    override suspend fun workOut(choice: GoalChoice): Outcome<Unit> = write { api.generateMacroGoal(choice.toDto()) }

    private suspend fun write(call: suspend () -> Response<CalculatorDto>): Outcome<Unit> =
        when (val answer = ask(call)) {
            is Outcome.Ok -> Outcome.Ok(page.show(answer.value))
            is Outcome.Err -> answer
        }

    private suspend fun ask(call: suspend () -> Response<CalculatorDto>): Outcome<CalculatorDto> =
        apiCall(map = { it.also(CalculatorDto::toBodyAndGoal) }, call)
}
