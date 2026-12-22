package com.fernandocorreia.khepri.feature.planimport.domain.model

/** 10 MB, the server's limit for a plan. */
const val MAX_PLAN_BYTES: Long = 10_485_760

/** What the person picked to import: a content [uri]. */
data class PlanSource(val uri: String, val kind: Kind) {
    enum class Kind {
        File,
        Photo,

        /** Taken now, at an address from `PhotoCaptures`: deleted once read. */
        Capture,
    }
}
