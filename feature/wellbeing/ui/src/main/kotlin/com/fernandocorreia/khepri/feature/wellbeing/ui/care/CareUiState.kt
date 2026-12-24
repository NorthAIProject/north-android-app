package com.fernandocorreia.khepri.feature.wellbeing.ui.care

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import java.time.ZoneId
import java.time.ZoneOffset

data class CareUiState(
    val page: PageState<Care> = PageState(),
    /** The other amount of water, as it is typed. */
    val amount: String = "",
    /** What is being changed: [WATER] for a drink being added, or the id of a row. */
    val pending: Set<String> = emptySet(),
    val refusal: CareRefusal? = null,
    val zone: ZoneId = ZoneOffset.UTC,
) {
    val canDrink: Boolean
        get() = WATER !in pending

    val amountMl: Int?
        get() = amount.trim().toIntOrNull()?.takeIf { it in DRINK_ML }

    companion object {
        const val WATER = "water"
        private val DRINK_ML = 1..5000
    }
}

/** Why the last change was not made, shown in the [part] of the page it was made in. */
data class CareRefusal(val part: CarePart, val error: AppError)

enum class CarePart {
    Water,
    Habits,
    Reminders,
}

sealed interface CareEvent {
    data class Drink(val ml: Int) : CareEvent

    data class Amount(val text: String) : CareEvent

    data object DrinkAmount : CareEvent

    data class UndoDrink(val id: String) : CareEvent

    data object LogNight : CareEvent

    data class MarkHabit(val id: String, val done: Boolean) : CareEvent

    data class DeleteHabit(val id: String) : CareEvent

    data object AddHabit : CareEvent

    data class SwitchReminder(val id: String, val on: Boolean) : CareEvent

    data class DeleteReminder(val id: String) : CareEvent

    data object AddReminder : CareEvent

    data object Refresh : CareEvent

    data object Back : CareEvent
}
