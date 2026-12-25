package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.InsightsBodyDto
import com.fernandocorreia.khepri.core.api.model.InsightsCoachDto
import com.fernandocorreia.khepri.core.api.model.InsightsGoalDto
import com.fernandocorreia.khepri.core.api.model.InsightsMindDto
import com.fernandocorreia.khepri.core.api.model.InsightsNutritionDto
import com.fernandocorreia.khepri.core.api.model.InsightsProgressDto
import com.fernandocorreia.khepri.core.api.model.InsightsSegmentDto
import com.fernandocorreia.khepri.core.api.model.InsightsSpendDto
import com.fernandocorreia.khepri.core.api.model.InsightsSpendLineDto
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyPage
import com.fernandocorreia.khepri.feature.progress.domain.model.CoachPage
import com.fernandocorreia.khepri.feature.progress.domain.model.DailyGoal
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalProgress
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalsPage
import com.fernandocorreia.khepri.feature.progress.domain.model.HabitRecord
import com.fernandocorreia.khepri.feature.progress.domain.model.MindPage
import com.fernandocorreia.khepri.feature.progress.domain.model.MoodChart
import com.fernandocorreia.khepri.feature.progress.domain.model.NutritionPage
import com.fernandocorreia.khepri.feature.progress.domain.model.ReplyRatings
import com.fernandocorreia.khepri.feature.progress.domain.model.Segment
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepQuality
import com.fernandocorreia.khepri.feature.progress.domain.model.SpendLine
import com.fernandocorreia.khepri.feature.progress.domain.model.SpendPage

internal fun InsightsBodyDto.toBodyPage(): BodyPage =
    BodyPage(
        totalWaterMl = totalWaterML,
        nights = nights,
        avgSleepMinutes = avgSleepMinutes.takeIf { hasSleep },
        quality = if (qualityCount > 0) SleepQuality(avgQuality, qualityCount) else null,
        water = water.onlyWhen(hasWater),
        sleep = sleep.onlyWhen(hasSleep),
        adherence = adherence,
        habits =
            if (hasHabits) habits.map { HabitRecord(it.name, it.kept, it.scheduled, it.streak, it.rate) }
            else emptyList(),
    )

internal fun InsightsMindDto.toMindPage(): MindPage =
    MindPage(
        checkIns = checkInCount,
        avgMood = avgMood.takeIf { hasCheckIns },
        avgEnergy = avgEnergy.takeIf { hasCheckIns },
        journalEntries = journalCount,
        moods = if (hasCheckIns) MoodChart(labels, mood.zerosAsGaps(), energy.zerosAsGaps()) else null,
        journal = journal.onlyWhen(hasJournal),
    )

/** The server sends 0 for a stretch without a check-in. */
private fun List<Int>.zerosAsGaps(): List<Int?> = map { score -> score.takeIf { it > 0 } }

internal fun InsightsProgressDto.toGoalsPage(): GoalsPage =
    GoalsPage(
        active = activeCount,
        avgProgress = avgProgress,
        overdue = overdue,
        streak = streak,
        goals = goals.map { it.toGoalProgress() },
        statuses = statuses.toSegments(),
        updates = notes.onlyWhen(hasNotes),
    )

private fun InsightsGoalDto.toGoalProgress(): GoalProgress =
    GoalProgress(
        id = id,
        title = title,
        progress = progress.takeIf { hasProgress },
        deadline = deadline.takeIf { it.isNotEmpty() },
        isOverdue = overdue,
    )

/** Empty when no part is above zero: there is no whole to draw. */
internal fun List<InsightsSegmentDto>.toSegments(): List<Segment> =
    if (any { it.value > 0 }) map { Segment(it.label, it.value) } else emptyList()

internal fun InsightsNutritionDto.toNutritionPage(): NutritionPage =
    NutritionPage(
        avgCalories = avgCalories.takeIf { it.isNotEmpty() },
        avgProtein = avgProtein.takeIf { it.isNotEmpty() },
        daysLogged = daysLogged,
        entries = propertyEntries,
        goal = if (hasGoal) DailyGoal(goalCalories, goalProtein) else null,
        calories = calories.onlyWhen(hasData),
        macros = if (hasSplit) macros.toSegments() else emptyList(),
        highlights = highlights,
    )

internal fun InsightsCoachDto.toCoachPage(): CoachPage =
    CoachPage(
        yourMessages = yourMessages,
        coachReplies = coachReplies,
        ratings = if (hasRatings) ReplyRatings(helpfulRate, rated) else null,
        isCut = truncated,
        messages = chart.onlyWhen(hasData),
        highlights = highlights,
    )

internal fun InsightsSpendDto.toSpendPage(): SpendPage =
    SpendPage(
        totalCost = totalCost,
        generations = generations,
        totalTokens = totalTokens,
        surfaces = if (hasData) surfaces.map { it.toSpendLine() } else emptyList(),
        models = if (hasData) models.map { it.toSpendLine() } else emptyList(),
    )

private fun InsightsSpendLineDto.toSpendLine(): SpendLine = SpendLine(label, cost, generations, tokens, pct)
