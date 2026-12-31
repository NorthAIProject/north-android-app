package com.fernandocorreia.khepri.feature.crews.ui.components

import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.ChallengeKind
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewChannel
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMember
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewRole
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewSpace
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageAuthor
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageKind
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageQuote
import com.fernandocorreia.khepri.feature.crews.domain.model.NotifyLevel
import com.fernandocorreia.khepri.feature.crews.domain.model.Reaction
import com.fernandocorreia.khepri.feature.crews.domain.model.ReactionCount
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelUiState
import com.fernandocorreia.khepri.feature.crews.ui.chat.FeedState
import com.fernandocorreia.khepri.feature.crews.ui.space.Reader
import java.time.Instant
import java.time.ZonedDateTime

internal val previewCrew = Crew("c1", "Morning runners", 3, "https://kheprios.com/i/c/q8w3n5k2ht")

internal val previewMe =
    CrewMember("u1", "Rita", isOwner = true, isMe = true, checkedIn = true, workedOut = true, 12, weekProgress = 3)

internal val previewLeo =
    CrewMember("u2", "Leo", isOwner = false, isMe = false, checkedIn = false, workedOut = true, 1, weekProgress = 1)

internal val previewAna =
    CrewMember("u3", "Ana Maria Reis", false, isMe = false, checkedIn = true, workedOut = false, 0, weekProgress = 6)

internal val previewBoard =
    CrewBoard(
        previewCrew,
        listOf(previewMe, previewLeo, previewAna),
        Challenge(ChallengeKind.CheckIns, 5),
        isOwner = true,
    )

internal val previewReader = Reader("u1", ZonedDateTime.parse("2026-10-20T20:30:00Z"))

private fun said(seq: Long, by: MessageAuthor?, body: String, at: String, kind: MessageKind = MessageKind.Text) =
    CrewMessage("m$seq", seq, "general", kind, body, by, sentAt = Instant.parse(at))

private val rita = MessageAuthor("u1", "Rita")
private val leo = MessageAuthor("u2", "Leo")
private val ana = MessageAuthor("u3", "Ana Maria Reis")

/** One of each kind of row. */
internal val previewMessages =
    listOf(
        said(1, null, "Leo joined the crew.", "2026-10-18T07:00:00Z", MessageKind.System),
        said(2, leo, "Who is in for 5k tomorrow at 7? Meet at the fountain.", "2026-10-18T19:04:00Z")
            .copy(
                isPinned = true,
                reactions = listOf(ReactionCount(Reaction.Fire, 2, true), ReactionCount(Reaction.Muscle, 1, false)),
            ),
        said(3, rita, "Me! Make it 6:45 though, @leo.", "2026-10-20T18:10:00Z")
            .copy(
                replyTo = MessageQuote("Leo", "Who is in for 5k tomorrow at 7?", isAvailable = true),
                isEdited = true,
            ),
        said(4, ana, "@rita save me a place", "2026-10-20T18:12:00Z").copy(mentionsMe = true),
        said(5, leo, "", "2026-10-20T18:15:00Z").copy(isDeleted = true),
        said(6, ana, "", "2026-10-20T18:20:00Z", MessageKind.Unknown),
    )

internal val previewSpace =
    CrewSpace(
        previewCrew,
        CrewRole.Owner,
        NotifyLevel.All,
        mutedUntil = null,
        listOf(CrewChannel("general", "general", isDefault = true), CrewChannel("legs", "leg-day", false, 3, 1)),
    )

internal val previewChat =
    ChannelUiState(
        "general",
        FeedState(previewMessages, hasOlder = true, isLoaded = true, reached = previewMessages.last().seq),
    )
