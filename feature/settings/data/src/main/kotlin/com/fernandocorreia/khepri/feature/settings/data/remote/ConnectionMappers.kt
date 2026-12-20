package com.fernandocorreia.khepri.feature.settings.data.remote

import com.fernandocorreia.khepri.core.api.model.CalendarRequestDto
import com.fernandocorreia.khepri.core.api.model.CalendarSettingsDto
import com.fernandocorreia.khepri.core.api.model.ConnectionDto
import com.fernandocorreia.khepri.core.api.model.ConnectionListDto
import com.fernandocorreia.khepri.core.api.model.CreateConnectionRequestDto
import com.fernandocorreia.khepri.core.api.model.CreatedConnectionDto
import com.fernandocorreia.khepri.core.api.model.ExecutionDto
import com.fernandocorreia.khepri.core.api.model.TelegramCodeDto
import com.fernandocorreia.khepri.core.api.model.TelegramSettingsDto
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentActivity
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentConnection
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentConnections
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentKind
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarConnection
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarLink
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.CreatedAgent
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramCode
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.ToolOutcome

internal fun ConnectionListDto.toAgentConnections(): AgentConnections =
    AgentConnections(connections.map { it.toAgentConnection() }, connectorUrl)

internal fun ConnectionDto.toAgentConnection(): AgentConnection =
    AgentConnection(
        id = id,
        name = name,
        kind =
            when (kind) {
                ConnectionDto.Kind.CLAUDE_CODE -> AgentKind.ClaudeCode
                ConnectionDto.Kind.CODEX -> AgentKind.Codex
                ConnectionDto.Kind.HERMES -> AgentKind.Hermes
                ConnectionDto.Kind.OTHER -> AgentKind.Other
                ConnectionDto.Kind.UNKNOWN -> AgentKind.Unknown
            },
        kindLabel = kindLabel,
        lastUsedAt = lastUsedAt,
    )

internal fun CreatedConnectionDto.toCreatedAgent(): CreatedAgent =
    CreatedAgent(
        connection = connection.toAgentConnection(),
        token = token,
        endpoint = setup.url,
        configLabel = setup.configLabel,
        config = setup.config,
    )

/** Null for [AgentKind.Unknown], which is never sent. */
internal fun AgentKind.toRequestKind(): CreateConnectionRequestDto.Kind? =
    when (this) {
        AgentKind.ClaudeCode -> CreateConnectionRequestDto.Kind.CLAUDE_CODE
        AgentKind.Codex -> CreateConnectionRequestDto.Kind.CODEX
        AgentKind.Hermes -> CreateConnectionRequestDto.Kind.HERMES
        AgentKind.Other -> CreateConnectionRequestDto.Kind.OTHER
        AgentKind.Unknown -> null
    }

internal fun ExecutionDto.toAgentActivity(): AgentActivity =
    AgentActivity(
        id = id,
        tool = tool,
        surface = surface,
        outcome =
            when (outcome) {
                ExecutionDto.Outcome.EXECUTED -> ToolOutcome.Executed
                ExecutionDto.Outcome.FAILED -> ToolOutcome.Failed
                ExecutionDto.Outcome.DECLINED -> ToolOutcome.Declined
                ExecutionDto.Outcome.UNKNOWN -> ToolOutcome.Unknown
            },
        createdAt = createdAt,
    )

internal fun TelegramSettingsDto.toTelegramSettings(): TelegramSettings =
    TelegramSettings(enabled = enabled, linked = linked, botUsername = botUsername, lastSeenAt = lastSeenAt)

internal fun TelegramCodeDto.toTelegramCode(): TelegramCode = TelegramCode(code, deepLink)

internal fun CalendarSettingsDto.toCalendarSettings(): CalendarSettings =
    CalendarSettings(
        enabled = enabled,
        connected = connected?.let { CalendarConnection(it.endpoint, it.status, it.lastError) },
    )

/** A blank token goes absent, as iOS sends it. */
internal fun CalendarLink.toRequest(): CalendarRequestDto = CalendarRequestDto(endpoint, token.ifEmpty { null })
