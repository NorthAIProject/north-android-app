package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.feature.progress.domain.model.AgeGate
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.LiveFigures
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.NumberProblem
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingSetup
import com.fernandocorreia.khepri.feature.progress.domain.model.Span
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.layout
import com.fernandocorreia.khepri.feature.progress.domain.model.liveFigures
import com.fernandocorreia.khepri.feature.progress.domain.model.setup
import com.fernandocorreia.khepri.feature.progress.domain.model.tapeRange
import com.fernandocorreia.khepri.feature.progress.domain.model.weightAt
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CheckFormTest {
    private val vectors: List<JsonObject> =
        Json.parseToJsonElement(requireNotNull(javaClass.getResource("/composition_vectors.json")).readText())
            .jsonArray
            .map { it.jsonObject }

    @Test
    fun `the live line gives the server's answers, typed in kilograms and centimetres`() {
        assertTrue(vectors.size > 3)
        vectors.forEach { vector ->
            val live = vector.typed(StatsUnits.Metric).live()
            val want = vector.getValue("want").jsonObject
            val name = vector.text("name")
            assertEquals(want.number("bmi"), live.bmi?.rounded(1), name)
            assertEquals(want.number("waistToHeight"), live.waistToHeight?.rounded(2), name)
            assertEquals(want.number("tapePct"), live.tapePct?.rounded(1), name)
        }
    }

    @Test
    fun `the live line gives the server's answers typed in pounds and inches, as near as a tenth of an inch is`() {
        vectors.forEach { vector ->
            val live = vector.typed(StatsUnits.Imperial).live()
            val want = vector.getValue("want").jsonObject
            val name = vector.text("name")
            near(want.number("bmi"), live.bmi, 0.15, "$name: BMI")
            near(want.number("waistToHeight"), live.waistToHeight, 0.01, "$name: waist to height")
            near(want.number("tapePct"), live.tapePct, 1.0, "$name: tape")
        }
    }

    @Test
    fun `either decimal mark reads, blank is not measured, and words are refused`() {
        val draft =
            CheckDraft(
                typed =
                    mapOf(
                        Measure.Waist to "82,5",
                        Measure.Hips to " 98.4 ",
                        Measure.Chest to "",
                        Measure.Thigh to "55,",
                        Measure.Arm to "abc",
                    )
            )
        val read = draft.read(StatsUnits.Metric)
        assertEquals(mapOf(Measure.Waist to 82.5, Measure.Hips to 98.4, Measure.Thigh to 55.0), read.values)
        assertEquals(mapOf(Measure.Arm to NumberProblem.NotANumber), read.problems)
    }

    @Test
    fun `what Kotlin would read as a number and a person would not is not one`() {
        for (text in listOf("80d", "8e1", "1.2.3", "NaN", ".", "-", "-80", "8 2")) {
            val read = CheckDraft().with(Measure.Weight, text).read(StatsUnits.Metric)
            assertEquals(mapOf(Measure.Weight to NumberProblem.NotANumber), read.problems, text)
        }
    }

    @Test
    fun `the bounds refuse what the server would and name numbers it would take, in either unit`() {
        for (units in StatsUnits.entries) {
            for (measure in EquationProfile.Female.layout.all) {
                val bounds = measure.bounds(units)
                for (typed in listOf(bounds.first, bounds.last)) {
                    assertEquals(setOf(measure), female(measure, typed, units).values.keys, "$measure $typed $units")
                }
                for (typed in listOf(bounds.first - 2, bounds.last + 2)) {
                    assertEquals(
                        mapOf(measure to NumberProblem.OutOfBounds),
                        female(measure, typed, units).problems,
                        "$measure $typed $units",
                    )
                }
            }
        }
    }

    private fun female(measure: Measure, typed: Int, units: StatsUnits) =
        CheckDraft(typed = mapOf(measure to typed.toString()), profile = EquationProfile.Female).read(units)

    @Test
    fun `a number is sent in metric, to a tenth`() {
        val draft =
            CheckDraft(
                typed = mapOf(Measure.Weight to "213.8", Measure.Waist to "35", Measure.Neck to "15.6"),
                profile = EquationProfile.Male,
            )
        assertEquals(
            mapOf(Measure.Weight to 97.0, Measure.Waist to 88.9, Measure.Neck to 39.6),
            draft.read(StatsUnits.Imperial).values,
        )
    }

    @Test
    fun `a field the chosen equation hides is not read`() {
        val draft =
            CheckDraft(
                typed =
                    mapOf(
                        Measure.Waist to "76",
                        Measure.NarrowWaist to "70",
                        Measure.Hips to "96",
                        Measure.Neck to "x",
                    ),
                profile = EquationProfile.Skip,
            )
        val read = draft.read(StatsUnits.Metric)
        assertEquals(mapOf(Measure.Waist to 76.0, Measure.Hips to 96.0), read.values)
        assertTrue(read.problems.isEmpty())
    }

    @Test
    fun `chest and hips are always offered, whatever the equation`() {
        for (profile in EquationProfile.entries + null) {
            assertTrue(profile.layout.all.containsAll(listOf(Measure.Chest, Measure.Hips)), "$profile")
        }
    }

    @Test
    fun `the weight and height on file stand in until they are typed`() {
        val person = CheckPerson(weightKg = 97.0, heightCm = 182.0)
        assertEquals(29.3, liveFigures(emptyMap(), null, person).bmi?.rounded(1))
        assertEquals(24.2, liveFigures(mapOf(Measure.Weight to 80.0), null, person).bmi?.rounded(1))
        assertTrue(liveFigures(mapOf(Measure.Weight to 80.0), null, CheckPerson()).isEmpty)
    }

    @Test
    fun `nobody who is not known to be an adult gets a tape estimate`() {
        val numbers =
            mapOf(
                Measure.Weight to 97.0,
                Measure.Height to 182.0,
                Measure.Waist to 89.0,
                Measure.Neck to 39.5,
            )
        assertEquals(17.7, liveFigures(numbers, EquationProfile.Male, CheckPerson()).tapePct?.rounded(1))
        for (gate in AgeGate.entries) {
            val live = liveFigures(numbers, EquationProfile.Male, CheckPerson(ageGate = gate))
            assertNull(live.tapePct)
            assertEquals(29.3, live.bmi?.rounded(1))
        }
    }

    @Test
    fun `a neck wider than the waist, or the navel waist for a woman, gives no answer`() {
        val narrow = mapOf(Measure.Height to 180.0, Measure.Waist to 40.0, Measure.Neck to 45.0)
        assertNull(liveFigures(narrow, EquationProfile.Male, CheckPerson()).tapePct)
        val navel = mapOf(Measure.Height to 165.0, Measure.Waist to 76.0, Measure.Hips to 96.0, Measure.Neck to 33.0)
        assertNull(liveFigures(navel, EquationProfile.Female, CheckPerson()).tapePct)
    }

    @Test
    fun `a tape estimate stands for a range`() {
        assertEquals(14..21, tapeRange(17.7, EquationProfile.Male).whole)
        assertEquals(21..29, tapeRange(24.9, EquationProfile.Female).whole)
        assertEquals(3.0, tapeRange(5.0, EquationProfile.Male).low)
    }

    @Test
    fun `what goes with the photos has the body on file and no tape`() {
        val numbers =
            CheckDraft(
                    typed = mapOf(Measure.Weight to "97", Measure.Waist to "89", Measure.Neck to "39.5"),
                    profile = EquationProfile.Male,
                )
                .read(StatsUnits.Metric)
        assertEquals(
            ReadingSetup(182.0, 97.0, EquationProfile.Male, PoseState.Flexed),
            numbers.setup(EquationProfile.Male, PoseState.Flexed, CheckPerson(weightKg = 90.0, heightCm = 182.0)),
        )
    }

    @Test
    fun `a weight at another body fat keeps the lean mass`() {
        val at = Span(76.0, 80.0).weightAt(20)
        assertEquals(95.0, at.low, 0.001)
        assertEquals(100.0, at.high, 0.001)
        assertFalse(at.low > at.high)
    }

    /** The example as someone would type it, a tenth at a time. */
    private fun JsonObject.typed(units: StatsUnits): Pair<CheckDraft, StatsUnits> {
        val places = if (units == StatsUnits.Metric) 3 else 1
        val typed = FIELDS.mapNotNull { (key, measure) ->
            number(key)?.let { measure to measure.shown(it, units).rounded(places).toString() }
        }
        val profile = EquationProfile.entries.firstOrNull { it.name.equals(text("equationProfile"), ignoreCase = true) }
        val gate = if ("unavailable" in getValue("want").jsonObject) AgeGate.BirthDate else null
        person = CheckPerson(ageGate = gate)
        return CheckDraft(typed = typed.toMap(), profile = profile) to units
    }

    private var person = CheckPerson()

    private fun Pair<CheckDraft, StatsUnits>.live(): LiveFigures =
        liveFigures(first.read(second).values, first.profile, person)

    private fun JsonObject.number(key: String): Double? = this[key]?.jsonPrimitive?.doubleOrNull

    private fun JsonObject.text(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull

    private fun Double.rounded(places: Int): Double =
        BigDecimal.valueOf(this).setScale(places, RoundingMode.HALF_UP).toDouble()

    private fun near(want: Double?, got: Double?, by: Double, name: String) {
        if (want == null) assertNull(got, name) else assertEquals(want, requireNotNull(got) { name }, by, name)
    }

    private companion object {
        val FIELDS =
            listOf(
                "heightCm" to Measure.Height,
                "weightKg" to Measure.Weight,
                "waistCm" to Measure.Waist,
                "waistNarrowCm" to Measure.NarrowWaist,
                "neckCm" to Measure.Neck,
                "hipsCm" to Measure.Hips,
            )
    }
}
