package com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets

import com.fernandocorreia.khepri.core.model.AppError

/** Where a form's save is: it can be asked for when [ready], and says why the last one failed. */
data class FormSave(val ready: Boolean, val running: Boolean = false, val error: AppError? = null) {
    val canSave: Boolean
        get() = ready && !running
}
