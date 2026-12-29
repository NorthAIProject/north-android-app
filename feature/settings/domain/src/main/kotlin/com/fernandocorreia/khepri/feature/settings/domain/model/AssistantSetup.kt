package com.fernandocorreia.khepri.feature.settings.domain.model

/**
 * What a person needs to connect an AI assistant over MCP (iOS `AssistantSetup`): the connector URL, and the message
 * for an assistant that builds the connector itself. The message never holds a key, real or placeholder: the assistant
 * asks for it through its own secure credential prompt, so the message is safe to share off the phone.
 */
data class AssistantSetup(val connectorUrl: String, val message: String) {
    /** What "Send setup to my computer" shares: the message alone, never a key. */
    val shareText: String
        get() = message

    companion object {
        /** Prefers the server's message and falls back to the shared template for a server without one. */
        fun of(connectorUrl: String, serverMessage: String? = null): AssistantSetup =
            AssistantSetup(connectorUrl, serverMessage?.takeIf { it.isNotEmpty() } ?: message(connectorUrl))

        /**
         * The connector template word for word, as north-client's `connections.museMessage` writes it. English in every
         * language: the assistant is its reader.
         */
        fun message(connectorUrl: String): String =
            listOf(
                    "Create a custom connector named Rumosol. " +
                        "It is a remote MCP server using streamable HTTP at $connectorUrl.",
                    "It needs the header \"Authorization: Bearer <key>\".",
                    "Ask me for the key through your secure credential prompt, not in this chat.",
                    "Then list its tools to check that it works.",
                )
                .joinToString(" ")

        /** The guide opened from Settings says it came from the app. */
        const val GUIDE_URL: String = "https://kheprios.com/connect?from=app"
    }
}
