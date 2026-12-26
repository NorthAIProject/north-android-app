package com.fernandocorreia.khepri.core.model

import java.time.LocalDate

/**
 * Which of training, food and a check-in a day had, not how much of each: forty sets count the same as one meal (iOS
 * `RecapDay.areas`).
 */
public data class AreaDay(val date: LocalDate, val trained: Boolean, val ate: Boolean, val checkedIn: Boolean) {
    /** 0 to 3. */
    public val areas: Int = listOf(trained, ate, checkedIn).count { it }
}
