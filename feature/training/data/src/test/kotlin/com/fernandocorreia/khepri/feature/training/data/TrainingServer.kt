package com.fernandocorreia.khepri.feature.training.data

import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.model.DaySummaryDto
import com.fernandocorreia.khepri.core.api.model.ExerciseListDto
import com.fernandocorreia.khepri.core.api.model.PlanDetailDto
import com.fernandocorreia.khepri.core.api.model.PlanListDto
import com.fernandocorreia.khepri.core.api.model.PlanSummaryDto
import com.fernandocorreia.khepri.core.api.model.TrainingDayDto
import com.fernandocorreia.khepri.core.api.model.TrainingWeekDto
import com.fernandocorreia.khepri.core.api.model.WeekSessionDto
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.serialization.KSerializer
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest

/** A server with a followed plan `v1`, answering what the test last gave each call. */
internal class TrainingServer : Dispatcher() {
    data class Call(val method: String, val path: String, val body: String)

    val calls = CopyOnWriteArrayList<Call>()
    private val answers = mutableMapOf<String, MockResponse>()
    private val gates = mutableMapOf<String, CountDownLatch>()

    init {
        plans("v1")
        plan(planDto("v1"))
        week(weekDto())
    }

    override fun dispatch(request: RecordedRequest): MockResponse {
        val call = Call(request.method, request.target.removePrefix("/api/v1/"), request.body?.utf8().orEmpty())
        calls += call
        val key = "${call.method} ${call.path}"
        // The answer is fixed when the call arrives, as a server reads its data before the network is slow.
        val answer = synchronized(answers) { answers[key] } ?: error(404, "Nothing for $key")
        gates[key]?.await(WAIT_SECONDS, TimeUnit.SECONDS)
        return answer
    }

    fun answer(call: String, response: MockResponse) = synchronized(answers) { answers[call] = response }

    /** Holds [call] until the latch it returns is counted down. */
    fun hold(call: String) = CountDownLatch(1).also { gates[call] = it }

    fun plans(vararg ids: String) =
        answer("GET training/plans", json(PlanListDto(ids.map(::summaryDto)), PlanListDto.serializer()))

    fun plan(plan: PlanDetailDto) = answer("GET training/plans/${plan.id}", planAnswer(plan))

    fun week(week: TrainingWeekDto) = answer("GET training/week", weekAnswer(week))

    fun sent(call: String) = calls.filter { "${it.method} ${it.path}" == call }

    companion object {
        private const val WAIT_SECONDS = 5L

        fun planAnswer(plan: PlanDetailDto, code: Int = 200) = json(plan, PlanDetailDto.serializer(), code)

        fun weekAnswer(week: TrainingWeekDto) = json(week, TrainingWeekDto.serializer())

        fun listAnswer(list: ExerciseListDto) = json(list, ExerciseListDto.serializer())

        fun error(code: Int, message: String) = json(code, """{"error":{"message":"$message"}}""")

        private fun <T> json(value: T, serializer: KSerializer<T>, code: Int = 200) =
            json(code, ApiJson.default.encodeToString(serializer, value))

        private fun json(code: Int, body: String) =
            MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
    }
}

internal fun planDto(id: String, start: String? = null) =
    PlanDetailDto(
        id = id,
        name = "Plan $id",
        rationale = "",
        weeksTotal = 4,
        days = listOf(TrainingDayDto("Monday", "Full body", emptyList(), completedThisWeek = false, true, start)),
        problems = emptyList(),
        source = "ai",
        createdAt = Instant.parse("2026-10-01T08:00:00Z"),
    )

internal fun summaryDto(id: String) =
    PlanSummaryDto(
        id = id,
        name = "Plan $id",
        weeksTotal = 4,
        days = listOf(DaySummaryDto("Monday", "Full body", 0)),
        source = "ai",
        createdAt = Instant.parse("2026-10-01T08:00:00Z"),
    )

internal fun weekDto(vararg sessions: WeekSessionDto, custom: Boolean = false) =
    TrainingWeekDto(LocalDate.parse("2026-10-05"), custom, TrainingWeekDto.WeekVolume.HOLD, sessions.toList())

internal fun sessionDto(planId: String, weekday: String = "Tuesday", date: String = "2026-10-06") =
    WeekSessionDto(
        weekday = weekday,
        date = LocalDate.parse(date),
        planId = planId,
        planName = "Plan $planId",
        dayIndex = 0,
        focus = "Full body",
        exerciseCount = 0,
        completed = false,
        isNext = false,
    )
