package com.fernandocorreia.khepri.feature.onboarding.domain.model

/** iOS `CoachingStyle`; [wire] is the preset the server maps to its own text. */
enum class CoachingStyle(val wire: String) {
    Direct("direct"),
    Supportive("supportive"),
    Socratic("socratic"),
    Custom("custom"),
}
