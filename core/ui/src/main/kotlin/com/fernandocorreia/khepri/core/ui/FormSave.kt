package com.fernandocorreia.khepri.core.ui

import com.fernandocorreia.khepri.core.model.AppError

/** Where a form's save is: it can be asked for when [ready], and says why the last one failed. */
public data class FormSave(
    public val ready: Boolean,
    public val running: Boolean = false,
    public val error: AppError? = null,
) {
    public val canSave: Boolean
        get() = ready && !running
}
