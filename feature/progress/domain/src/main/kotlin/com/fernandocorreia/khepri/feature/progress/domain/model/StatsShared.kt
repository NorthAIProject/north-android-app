package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate

/**
 * Whether a block has enough behind it to say something. The server's `state` is an open string: only `needs_data` is
 * [NeedsData], and a value this build does not know is [Other], which draws as [Ready] does.
 */
enum class StatsState {
    Ready,
    NeedsData,
    Other;

    /** True only when the server said what is missing; an unknown state is drawn. */
    val isShort: Boolean
        get() = this == NeedsData
}

/** One thing a block is missing, in the server's words: [have] of [want]. */
data class StatsNeed(val code: String, val have: Int, val want: Int, val text: String)

/**
 * The units a response's sentences are written in. Its numbers are always kilograms and centimetres, so a chart
 * converts with the units of the response it draws. Anything but `imperial` is [Metric].
 */
enum class StatsUnits {
    Metric,
    Imperial,
}

/** The window a strength or body request asks for, ending today in the person's zone. */
enum class StatsRange {
    Week,
    Month,
    Quarter,
    Year,
}

/** A day the plan changed, in the server's words. */
data class PlanRevision(val date: LocalDate, val kind: RevisionKind, val text: String)

/** [Other] is a kind from a later server: it is still marked and named by its text. */
enum class RevisionKind {
    Generated,
    Edited,
    Switched,
    Other,
}
