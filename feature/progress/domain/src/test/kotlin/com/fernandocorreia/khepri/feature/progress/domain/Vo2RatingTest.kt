package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.feature.progress.domain.model.FitnessBody
import com.fernandocorreia.khepri.feature.progress.domain.model.Vo2Rating
import com.fernandocorreia.khepri.feature.progress.domain.model.age
import com.fernandocorreia.khepri.feature.progress.domain.model.vo2Rating
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class Vo2RatingTest {
    @Test
    fun `the bands follow age and sex, as on iOS`() {
        assertEquals(Vo2Rating.Fair, vo2Rating(41.9, age = 25, sex = "male"))
        assertEquals(Vo2Rating.Good, vo2Rating(41.9, age = 45, sex = "male"))
        assertEquals(Vo2Rating.Excellent, vo2Rating(41.9, age = 25, sex = "female"))
        assertEquals(Vo2Rating.Poor, vo2Rating(20.0, age = 70, sex = "female"))
    }

    @Test
    fun `without age and sex it is rated by the middle`() {
        assertEquals(Vo2Rating.Poor, vo2Rating(32.9, age = null, sex = null))
        assertEquals(Vo2Rating.Fair, vo2Rating(36.0, age = null, sex = null))
        assertEquals(Vo2Rating.Excellent, vo2Rating(42.0, age = null, sex = null))
    }

    @Test
    fun `a band starts on its birthday and on its bound`() {
        val body = FitnessBody(born = LocalDate.of(1996, 12, 30))
        assertEquals(29, body.age(LocalDate.of(2026, 12, 29)))
        assertEquals(30, body.age(LocalDate.of(2026, 12, 30)))
        assertNull(FitnessBody().age(LocalDate.of(2026, 12, 30)))
        assertEquals(Vo2Rating.Poor, vo2Rating(37.0, age = 29, sex = "male"))
        assertEquals(Vo2Rating.Fair, vo2Rating(37.0, age = 30, sex = "male"))
        assertEquals(Vo2Rating.Good, vo2Rating(32.0, age = 60, sex = "Male"))
    }
}
