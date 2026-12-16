package com.fernandocorreia.khepri.feature.coach.domain.model

import java.time.Instant

/** A choice written down: what was chosen between, why, and later how it turned out. iOS `Decision`. */
data class Decision(
    val id: String,
    val title: String,
    val options: String,
    val rationale: String,
    val outcome: String,
    val decidedAt: Instant,
    val held: DecisionHeld?,
)

/** "Did it hold?" once looked back on; null before. */
enum class DecisionHeld {
    Yes,
    Partly,
    No,
}

/** How the calls held up among the ones looked back on. */
data class DecisionCalibration(val yes: Int, val partly: Int, val no: Int) {
    val revisited: Int
        get() = yes + partly + no
}

/** The list with its calibration, which is left out when it did not load (as iOS does). */
data class DecisionLog(val decisions: List<Decision>, val calibration: DecisionCalibration?)

/** What the form sends. An edit sends [held] back as it is: the server clears it when it is absent. */
data class DecisionDraft(
    val title: String = "",
    val options: String = "",
    val rationale: String = "",
    val outcome: String = "",
    val held: DecisionHeld? = null,
) {
    val canSave: Boolean
        get() = title.isNotBlank()

    companion object {
        fun of(decision: Decision) =
            DecisionDraft(decision.title, decision.options, decision.rationale, decision.outcome, decision.held)
    }
}
