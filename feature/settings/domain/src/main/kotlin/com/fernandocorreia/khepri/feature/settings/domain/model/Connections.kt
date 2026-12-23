package com.fernandocorreia.khepri.feature.settings.domain.model

import java.time.Instant

/** The agents connected over MCP and the URL an assistant that signs in connects to (`/settings/connections`). */
data class AgentConnections(val connections: List<AgentConnection>, val connectorUrl: String)

/** One connected agent. [kindLabel] is the server's name for its kind, used for a kind this build does not know. */
data class AgentConnection(
    val id: String,
    val name: String,
    val kind: AgentKind,
    val kindLabel: String,
    val lastUsedAt: Instant? = null,
)

/** The agent kinds iOS offers when connecting one; [Unknown] reads only, it is never sent. */
enum class AgentKind(val wire: String) {
    ClaudeCode("claude_code"),
    Codex("codex"),
    Hermes("hermes"),
    Other("other"),
    Unknown(""),
}

/**
 * A connection just made, with its token: the only time the token is shown. [config] is the agent's setup snippet,
 * which may hold the token too. [toString] leaves both out.
 */
class CreatedAgent(
    val connection: AgentConnection,
    val token: String,
    val endpoint: String,
    val configLabel: String? = null,
    val config: String? = null,
) {
    override fun toString(): String = "CreatedAgent(connection=$connection, endpoint=$endpoint)"
}

/** One tool call an agent or the coach made (`/settings/activity`). [surface] is `mcp` for an agent. */
data class AgentActivity(
    val id: String,
    val tool: String,
    val surface: String,
    val outcome: ToolOutcome,
    val createdAt: Instant,
)

enum class ToolOutcome {
    Executed,
    Failed,
    Declined,
    Unknown,
}

/** Telegram (`/settings/telegram`): off on a server without a bot. */
data class TelegramSettings(
    val enabled: Boolean,
    val linked: Boolean,
    val botUsername: String? = null,
    val lastSeenAt: Instant? = null,
)

/** A one-time code to send the bot; [deepLink] opens Telegram with it when the server has one. */
data class TelegramCode(val code: String, val deepLink: String? = null)

/** A calendar read through an MCP server (`/settings/calendar`): off on a server that cannot. */
data class CalendarSettings(val enabled: Boolean, val connected: CalendarConnection? = null)

data class CalendarConnection(val endpoint: String, val status: String, val lastError: String? = null)

/** What Connect sends. A blank [token] is sent absent, as iOS. [toString] leaves the token out. */
class CalendarLink(val endpoint: String, val token: String) {
    override fun toString(): String = "CalendarLink(endpoint=$endpoint)"
}
