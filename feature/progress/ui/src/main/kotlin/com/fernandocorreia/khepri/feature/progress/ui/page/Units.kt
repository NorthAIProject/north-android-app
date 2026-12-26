package com.fernandocorreia.khepri.feature.progress.ui.page

import com.fernandocorreia.khepri.core.common.AccountUnits
import kotlinx.coroutines.flow.first

/** Asks the server only while nobody has: a page restored after process death is the first screen to need them. */
internal suspend fun AccountUnits.know() {
    if (imperial.first() == null) refresh()
}
