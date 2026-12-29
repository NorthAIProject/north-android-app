package com.fernandocorreia.khepri.feature.today.data

import com.fernandocorreia.khepri.core.api.endpoint.FirstWeekApi
import com.fernandocorreia.khepri.core.api.endpoint.InsightsApi
import com.fernandocorreia.khepri.core.api.endpoint.NewsApi
import com.fernandocorreia.khepri.core.api.endpoint.OutreachApi
import com.fernandocorreia.khepri.core.api.endpoint.TodayApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.UsualState
import com.fernandocorreia.khepri.core.network.khepriRetrofit
import com.fernandocorreia.khepri.feature.today.data.repository.TodayCardsRepositoryImpl
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeekReview
import com.fernandocorreia.khepri.feature.today.domain.model.Headline
import com.fernandocorreia.khepri.feature.today.domain.model.LighterDay
import com.fernandocorreia.khepri.feature.today.domain.model.Outreach
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TodayCardsRepositoryTest {
    private val server = MockWebServer().also { it.start() }
    private val retrofit = khepriRetrofit(server.url("/").toString(), OkHttpClient())
    private val repository =
        TodayCardsRepositoryImpl(
            retrofit.create(FirstWeekApi::class.java),
            retrofit.create(OutreachApi::class.java),
            retrofit.create(TodayApi::class.java),
            retrofit.create(InsightsApi::class.java),
            retrofit.create(NewsApi::class.java),
        )

    @AfterEach fun stop() = server.close()

    private fun <T> answered(body: String, code: Int = 200, call: suspend TodayCardsRepositoryImpl.() -> Outcome<T>) =
        runBlocking {
            server.enqueue(
                MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()
            )
            repository.call()
        }

    private fun <T> read(body: String, call: suspend TodayCardsRepositoryImpl.() -> Outcome<T>): T =
        (answered(body, call = call) as Outcome.Ok).value

    private fun request(): String {
        val request = server.takeRequest()
        return "${request.method} ${request.target.removePrefix("/api/v1/")} ${request.body?.utf8().orEmpty()}".trim()
    }

    @Test
    fun `a running week, no week and a finished one`() {
        val active = read(Goldens.text("first_week_active")) { firstWeek() }
        assertEquals(listOf(3, 7, 2), listOf(active.day, active.totalDays, active.doneCount))
        assertEquals("GET first-week", request())
        assertTrue(active.showsCard && active.doneToday)
        assertEquals("Wind down 30 minutes before bed, then log how you slept.", active.action)
        assertEquals(listOf(true, false, true), active.days.take(3).map { it.done })
        assertFalse(read(Goldens.text("first_week_none")) { firstWeek() }.showsCard)
        val finished = read(Goldens.text("first_week_finished")) { firstWeek() }
        assertFalse(finished.showsCard)
        val text = "Five of seven nights logged, and you wound down early on four of them. Keep the 23:00 cut-off."
        assertEquals(FirstWeekReview(text, 5), finished.review)
    }

    @Test
    fun `Done and finish are posts that answer with the week`() {
        assertEquals(3, read(Goldens.text("first_week_active")) { markDayDone() }.day)
        assertEquals("POST first-week/done", request())
        assertEquals("finished", read(Goldens.text("first_week_finished")) { finishWeek() }.status)
        assertEquals("POST first-week/finish", request())
    }

    @Test
    fun `the coach's message, its answer, and a day without one`() {
        val body = "Thursday's Upper B didn't happen. Today is free if you want it, or let it go."
        val id = "55555555-5555-5555-5555-555555555555"
        assertEquals(
            Outreach(id, "missed_session", body, listOf("today", "let_go"), outcome = null),
            read(Goldens.text("outreach_open")) { outreach() },
        )
        assertEquals("GET outreach/today", request())
        assertEquals(
            Outreach(id, "missed_session", body, emptyList(), "Moved: it's on today."),
            read(Goldens.text("outreach_answered")) { answer(id, "today") },
        )
        assertEquals("""POST outreach/$id/actions {"action":"today"}""", request())
        assertNull(read("{}") { outreach() })
    }

    @Test
    fun `a message about recovery says so`() {
        val message = read(Goldens.text("outreach_open").replace("missed_session", "low_recovery")) { outreach() }
        assertTrue(requireNotNull(message).coversRecovery)
        assertFalse(requireNotNull(read(Goldens.text("outreach_open")) { outreach() }).coversRecovery)
    }

    @Test
    fun `the lighter day is offered, chosen and undone`() {
        val offer = read(Goldens.text("today-lighter")) { lighterDay() }
        val reason =
            "Heart rate variability is below your usual: 38ms on Wed 7 Oct, usually 51ms–53ms. " +
                "Resting heart rate is above your usual: 61bpm on Wed 7 Oct, usually 55bpm–57bpm."
        assertEquals(LighterDay(offered = true, "Lower body", reason, lighter = false, byCoach = false), offer)
        assertEquals("GET today/lighter", request())
        val chosen = """{"offered":false,"readiness":{"low":true},"choice":"lighter","source":"coach"}"""
        assertEquals(
            LighterDay(offered = false, session = null, reason = null, lighter = true, byCoach = true),
            read(chosen) { chooseLighter(true) },
        )
        assertEquals("""PUT today/lighter {"choice":"lighter"}""", request())
        val kept = """{"offered":false,"readiness":{"low":true},"choice":"keep","source":"coach"}"""
        val plan = read(kept) { chooseLighter(false) }
        assertFalse(plan.lighter || plan.byCoach)
        assertEquals("""PUT today/lighter {"choice":"keep"}""", request())
    }

    @Test
    fun `recovery with readings, and none without`() {
        val recovery = requireNotNull(read(Goldens.text("insights-recovery")) { recovery() })
        assertEquals("GET insights/recovery", request())
        assertEquals(0 to "Under your usual", recovery.points to recovery.label)
        assertTrue(recovery.isStrained)
        assertEquals(listOf("hrv", "resting-heart-rate", "sleep"), recovery.signals.map { it.key })
        assertEquals(listOf(UsualState.Below, UsualState.Above, UsualState.Below), recovery.signals.map { it.usual })
        val none = Goldens.json("insights-recovery").with("hasData", JsonPrimitive(false)).toString()
        assertNull(read(none) { recovery() })
    }

    @Test
    fun `headlines are links on the web, and none when the news is off`() {
        val news = Goldens.json("news")
        val nap = Headline("Short naps and recovery", "BBC Health", "https://example.com/naps")
        assertEquals(listOf(nap), read(news.toString()) { news() })
        assertEquals("GET news", request())
        assertEquals(emptyList<Headline>(), read(news.with("enabled", JsonPrimitive(false)).toString()) { news() })
        val item = news.getValue("items").jsonArray.first().jsonObject
        val urls = listOf("intent://x#Intent;end", "khepri://today", "not a link", "", "http://example.com/a")
        val mixed = JsonArray(urls.map { item.with("url", JsonPrimitive(it)) })
        assertEquals(
            listOf("http://example.com/a"),
            read(news.with("items", mixed).toString()) { news() }.map { it.url },
        )
    }

    @Test
    fun `an answer given elsewhere first is a conflict, sent once`() {
        val conflict = """{"error":{"code":"conflict","message":"Already answered."}}"""
        val outcome = answered(conflict, code = 409) { answer("o1", "keep") }
        assertEquals("Already answered.", ((outcome as Outcome.Err).error as AppError.Conflict).message)
        assertEquals(1, server.requestCount)
    }
}
