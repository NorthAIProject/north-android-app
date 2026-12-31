package com.fernandocorreia.khepri.feature.crews.ui.components

import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.ChallengeKind
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMember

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
