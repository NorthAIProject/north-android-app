package com.fernandocorreia.khepri.feature.settings.domain.model

/**
 * Bring your own key (`/settings/ai`). [enabled] is false on a server that cannot store a key; [current] is null while
 * the coach runs on Khepri's providers.
 */
data class AiSettings(val enabled: Boolean, val providers: List<AiProvider>, val current: AiCurrent?) {
    /** The provider's label, or its name when this list does not have it. */
    fun label(provider: String): String = providers.firstOrNull { it.name == provider }?.label ?: provider
}

/**
 * A provider a key may be brought for. The hints are placeholders for the key sheet's fields; [note] is one line in the
 * request's language. With [requiresBaseUrl] the person names their own gateway; otherwise the server keeps no base
 * URL.
 */
data class AiProvider(
    val name: String,
    val label: String,
    val baseUrl: String? = null,
    val defaultModel: String? = null,
    val keyHint: String? = null,
    val note: String? = null,
    val requiresBaseUrl: Boolean = false,
)

/**
 * The key in use, shown only by its last characters ([keyHint]). [supportsTools] is null until the server's background
 * check has run; [lastError] is the provider's last refusal, when there was one.
 */
data class AiCurrent(
    val provider: String,
    val keyHint: String,
    val model: String? = null,
    val baseUrl: String? = null,
    val lastError: String? = null,
    val supportsTools: Boolean? = null,
)

/** What the key sheet sends. A blank [model] or [baseUrl] is sent absent, as iOS. */
class AiKey(val provider: String, val apiKey: String, val model: String, val baseUrl: String) {
    override fun toString(): String = "AiKey(provider=$provider, model=$model, baseUrl=$baseUrl)"
}
