package com.fernandocorreia.khepri.feature.settings.ui.more

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.settings.ui.R as SettingsR

/** One row of More: its title, its icon, and where it leads. [id] names it in test tags (`more-row-<id>`). */
internal data class MoreRow(
    val id: String,
    @StringRes val title: Int,
    @DrawableRes val icon: Int,
    val destination: AppDestination,
)

/** A group of rows under an optional header. */
internal data class MoreGroup(@StringRes val header: Int?, val rows: List<MoreRow>)

private fun section(id: String, @StringRes title: Int, @DrawableRes icon: Int) =
    MoreRow(id, title, icon, AppDestination.Section(id))

/**
 * iOS `MoreScreen`: Plan the Week and Horizon (sheets over whatever is showing), the web app's sections under Growth
 * and Life by their web names, then Settings.
 */
internal val MoreGroups: List<MoreGroup> =
    listOf(
        MoreGroup(
            header = null,
            rows =
                listOf(
                    MoreRow(
                        "plan-week",
                        R.string.plan_the_week,
                        SettingsR.drawable.ic_plan_week,
                        AppDestination.WeeklyReview,
                    ),
                    MoreRow("horizon", R.string.horizon, SettingsR.drawable.ic_horizon, AppDestination.Horizon),
                ),
        ),
        MoreGroup(
            header = R.string.growth,
            rows =
                listOf(
                    section("daily", R.string.daily_post, SettingsR.drawable.ic_daily_post),
                    section("goals", R.string.goals, SettingsR.drawable.ic_goals),
                    section("check-ins", R.string.check_ins, SettingsR.drawable.ic_check_ins),
                    section("progress-check", R.string.progress_check, SettingsR.drawable.ic_progress_check),
                    section("reports", R.string.reports, SettingsR.drawable.ic_reports),
                    section("memories", R.string.memories, SettingsR.drawable.ic_memories),
                    section("knowledge", R.string.knowledge, SettingsR.drawable.ic_knowledge),
                    section("awards", R.string.awards, SettingsR.drawable.ic_awards),
                    section("friends", R.string.friends, SettingsR.drawable.ic_friends),
                    section(CREWS, R.string.crews, SettingsR.drawable.ic_crews),
                    section("inbox", R.string.inbox, SettingsR.drawable.ic_inbox),
                ),
        ),
        MoreGroup(
            header = R.string.life,
            rows =
                listOf(
                    section("nutrition", R.string.nutrition, SettingsR.drawable.ic_nutrition),
                    section("care", R.string.care, SettingsR.drawable.ic_care),
                    section("mind", R.string.mind, SettingsR.drawable.ic_mind),
                    section("decisions", R.string.decisions, SettingsR.drawable.ic_decisions),
                ),
        ),
        MoreGroup(
            header = null,
            rows =
                listOf(MoreRow("settings", R.string.settings, SettingsR.drawable.ic_settings, AppDestination.Settings)),
        ),
    )

/** The row that carries the crews' unread badge. */
internal const val CREWS = "crews"
