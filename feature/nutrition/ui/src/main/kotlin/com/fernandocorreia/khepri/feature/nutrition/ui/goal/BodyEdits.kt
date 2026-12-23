package com.fernandocorreia.khepri.feature.nutrition.ui.goal

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.feature.nutrition.domain.model.Measurements
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the person changed of their measurements, over [stored]: kept through process death, and gone once saved. What
 * they left alone is sent as the server has it, not as it reads in pounds.
 */
internal class BodyEdits(private val saved: SavedStateHandle, private val today: () -> LocalDate) {
    private val mutable = MutableStateFlow(0)

    /** Changes whenever an edit does. */
    val changes: StateFlow<Int> = mutable.asStateFlow()

    var weight: Double?
        get() = saved[WEIGHT]
        set(value) = put(WEIGHT, value)

    var height: Double?
        get() = saved[HEIGHT]
        set(value) = put(HEIGHT, value)

    var born: LocalDate?
        get() = saved.get<String>(BORN)?.let(LocalDate::parse)
        set(value) = put(BORN, value?.toString())

    var sex: String?
        get() = saved[SEX]
        set(value) = put(SEX, value)

    fun form(stored: Measurements?, imperial: Boolean): BodyForm {
        val base = stored ?: usual()
        return BodyForm(
            weight = if (WEIGHT in saved) weight else base.weightKg.shownWeight(imperial),
            height = if (HEIGHT in saved) height else base.heightCm.shownHeight(imperial),
            born = born ?: base.born,
            sex = sex ?: base.sex,
            imperial = imperial,
            isChanged = stored == null || KEYS.any { it in saved },
        )
    }

    /** What [form] comes to in metric. */
    fun measurements(form: BodyForm, stored: Measurements?): Measurements {
        val base = stored ?: usual()
        val kg = weight?.let { if (form.imperial) it / POUNDS_PER_KG else it }
        val cm = height?.let { if (form.imperial) it * CM_PER_INCH else it }
        return Measurements(kg ?: base.weightKg, cm ?: base.heightCm, form.born, form.sex)
    }

    fun forget() {
        KEYS.forEach { saved.remove<Any>(it) }
        mutable.value++
    }

    private fun put(key: String, value: Any?) {
        saved[key] = value
        mutable.value++
    }

    /** What the form starts at before anything was saved (iOS). */
    private fun usual() = Measurements(USUAL_KG, USUAL_CM, today().minusYears(USUAL_YEARS), sex = Measurements.FEMALE)

    private fun Double.shownWeight(imperial: Boolean) =
        if (imperial) (this * POUNDS_PER_KG).roundToInt().toDouble() else toOneDecimal()

    private fun Double.shownHeight(imperial: Boolean) =
        if (imperial) (this / CM_PER_INCH).roundToInt().toDouble() else toOneDecimal()

    private fun Double.toOneDecimal() = (this * TENTHS).roundToInt() / TENTHS

    private companion object {
        const val WEIGHT = "weight"
        const val HEIGHT = "height"
        const val BORN = "born"
        const val SEX = "sex"
        val KEYS = listOf(WEIGHT, HEIGHT, BORN, SEX)
        const val POUNDS_PER_KG = 2.20462
        const val CM_PER_INCH = 2.54
        const val TENTHS = 10.0
        const val USUAL_KG = 70.0
        const val USUAL_CM = 170.0
        const val USUAL_YEARS = 30L
    }
}
