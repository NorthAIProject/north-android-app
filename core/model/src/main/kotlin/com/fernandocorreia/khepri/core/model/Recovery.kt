package com.fernandocorreia.khepri.core.model

/** Where a day sits against the person's last four weeks. A state this build does not know is left unsaid. */
public enum class UsualState {
    Above,
    Below,
    Usual,
}

/** Today's recovery out of 100, from readings fresh enough to say one. */
public data class Recovery(
    val points: Int,
    val label: String,
    val isStrained: Boolean,
    val signals: List<RecoverySignal>,
)

public data class RecoverySignal(val key: String, val label: String, val latest: String, val usual: UsualState?)
