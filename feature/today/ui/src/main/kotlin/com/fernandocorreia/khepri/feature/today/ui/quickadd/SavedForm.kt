package com.fernandocorreia.khepri.feature.today.ui.quickadd

import androidx.lifecycle.SavedStateHandle
import java.time.LocalDate

private const val WATER = "water"
private const val CAFFEINE = "caffeine"
private const val DRINK = "drink"
private const val SUPPLEMENT = "supplement"
private const val COUNT = "count"
private const val SCREEN_TIME = "screen-time"
private const val TRACKER = "tracker"
private const val LAST_DONE = "last-done"

internal fun SavedStateHandle.keep(form: QuickAddForm) {
    this[WATER] = form.water
    this[CAFFEINE] = form.caffeine
    this[DRINK] = form.drink
    this[SUPPLEMENT] = form.supplement
    this[COUNT] = form.count
    this[SCREEN_TIME] = form.screenTime
    this[TRACKER] = form.tracker
    this[LAST_DONE] = form.lastDone?.toString()
}

internal fun SavedStateHandle.form(): QuickAddForm {
    val fresh = QuickAddForm()
    return QuickAddForm(
        water = this[WATER] ?: fresh.water,
        caffeine = this[CAFFEINE] ?: fresh.caffeine,
        drink = this[DRINK] ?: fresh.drink,
        supplement = this[SUPPLEMENT] ?: fresh.supplement,
        count = this[COUNT] ?: fresh.count,
        screenTime = this[SCREEN_TIME],
        tracker = this[TRACKER] ?: fresh.tracker,
        lastDone = get<String>(LAST_DONE)?.let(LocalDate::parse),
    )
}
