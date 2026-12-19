package com.fernandocorreia.khepri.feature.settings.domain.model

/**
 * The coaching styles Settings offers (iOS `CoachingStyle` without `custom`). The profile stores [wireDetail], the
 * server's English wording, and compares against it: never show it, show the translated text for the preset.
 */
enum class CoachingPreset(val wireDetail: String) {
    Direct("Be direct. Skip pep talks. Challenge me."),
    Supportive("Be warm and encouraging. Celebrate progress."),
    Socratic("Ask questions. Help me think it through.");

    companion object {
        /** The preset whose wording [style] is, or null for a style the person wrote. */
        fun of(style: String): CoachingPreset? = entries.firstOrNull { it.wireDetail == style }
    }
}
