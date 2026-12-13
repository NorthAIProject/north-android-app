package com.fernandocorreia.khepri.feature.coach.ui.header

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR

/** What the header's leading circle button is: the list on the Coach tab, Back on a thread. */
enum class HeaderLeading(@param:DrawableRes val icon: Int, @param:StringRes val label: Int) {
    Conversations(CoachR.drawable.ic_list, R.string.conversations),
    Back(CoachR.drawable.ic_arrow_back, R.string.back),
}
