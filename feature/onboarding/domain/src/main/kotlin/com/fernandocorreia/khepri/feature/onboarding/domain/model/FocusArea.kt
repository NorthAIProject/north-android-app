package com.fernandocorreia.khepri.feature.onboarding.domain.model

/** iOS `FocusArea`; [wire] is what the server stores. Sent in declaration order. */
enum class FocusArea(val wire: String) {
    Fitness("fitness"),
    Health("health"),
    Work("work"),
    Learning("learning"),
    Personal("personal"),
}
