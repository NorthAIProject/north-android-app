package com.fernandocorreia.khepri.feature.friends.ui.leaderboard

import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.BoardEntry
import com.fernandocorreia.khepri.feature.friends.domain.model.Leaderboard
import com.fernandocorreia.khepri.feature.friends.domain.model.Level
import com.fernandocorreia.khepri.feature.friends.domain.model.Person
import com.fernandocorreia.khepri.feature.friends.domain.model.XpEarned
import com.fernandocorreia.khepri.feature.friends.domain.model.XpSummary
import com.fernandocorreia.khepri.feature.friends.ui.components.previewAna
import com.fernandocorreia.khepri.feature.friends.ui.components.previewBo

/** Shared by previews and tests. */
internal val previewXp =
    XpSummary(
        total = 6340,
        level = Level(5, "Committed", floor = 6000, next = 8000),
        weekTotal = 1210,
        earned =
            listOf(
                XpEarned("workout", count = 2, points = 40),
                XpEarned("streak_day", count = 4, points = 20),
                XpEarned("form_check", count = 1, points = 1150),
            ),
    )

internal val previewBoard =
    Leaderboard(
        listOf(
            BoardEntry(1, previewAna, me = false, value = 1450, levelTitle = "Dedicated"),
            BoardEntry(2, Person("me", "Sam", "sam_lifts"), me = true, value = 1210, levelTitle = "Committed"),
            BoardEntry(3, previewBo, me = false, value = 0, levelTitle = null),
        ),
        sharing = true,
    )

internal val previewLeaderboard =
    LeaderboardUiState(PageState(Loadable.Content(previewXp)), boards = mapOf(Board.XpWeek to previewBoard))

/** Nobody else yet, and not shared. */
internal val previewAlone =
    previewLeaderboard.copy(
        selected = Board.Streak,
        boards =
            mapOf(
                Board.Streak to
                    Leaderboard(
                        listOf(BoardEntry(1, Person("me", "Sam", "sam_lifts"), me = true, value = 1, null)),
                        sharing = false,
                    )
            ),
        inviteUrl = "https://kheprios.com/i/k7m2p9qx4r",
    )
