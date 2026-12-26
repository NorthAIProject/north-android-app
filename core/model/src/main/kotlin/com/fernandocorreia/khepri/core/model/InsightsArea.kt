package com.fernandocorreia.khepri.core.model

/** A page behind the Progress tab. The first five are the areas the server scores, by the same [key]. */
public enum class InsightsArea(public val key: String) {
    Body("body"),
    Mind("mind"),
    Progress("progress"),
    Training("training"),
    Nutrition("nutrition"),
    Sleep("sleep"),
    Cardio("cardio"),
    Patterns("patterns"),
    Coach("coach"),
    Spend("spend");

    public companion object {
        /** The page a score opens; null for an area this build has none for. */
        public fun of(key: String): InsightsArea? = entries.firstOrNull { it.key == key }
    }
}
