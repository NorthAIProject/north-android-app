package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.Instant

/** One area of the Progress tab in depth. A null chart is a window with nothing logged. */
sealed interface AreaPage

data class BodyPage(
    val totalWaterMl: Int,
    val nights: Int,
    val avgSleepMinutes: Double?,
    val quality: SleepQuality?,
    val water: LabelledChart?,
    val sleep: LabelledChart?,
    /** The share of the habits' days that were kept, out of 100. */
    val adherence: Int,
    val habits: List<HabitRecord>,
) : AreaPage

/** Out of 5, over the [nights] that were rated. */
data class SleepQuality(val average: Double, val nights: Int)

data class HabitRecord(val name: String, val kept: Int, val scheduled: Int, val streak: Int, val pct: Int)

data class MindPage(
    val checkIns: Int,
    val avgMood: Double?,
    val avgEnergy: Double?,
    val journalEntries: Int,
    val moods: MoodChart?,
    val journal: LabelledChart?,
) : AreaPage

/** From 1 to 5; a stretch without a check-in is null, never a zero. */
data class MoodChart(val labels: List<String>, val mood: List<Int?>, val energy: List<Int?>)

data class GoalsPage(
    val active: Int,
    val avgProgress: Int,
    val overdue: Int,
    val streak: Int,
    val goals: List<GoalProgress>,
    val statuses: List<Segment>,
    val updates: LabelledChart?,
) : AreaPage

/** [progress] is out of 100, null for a goal with nothing to measure. [deadline] is in the server's words. */
data class GoalProgress(
    val id: String,
    val title: String,
    val progress: Int?,
    val deadline: String?,
    val isOverdue: Boolean,
)

/** One part of a whole. */
data class Segment(val label: String, val value: Int)

data class TrainingPage(
    val sessionCount: Int,
    val totalTime: String,
    val calories: Double,
    val change: Change?,
    val plan: PlanProgress?,
    val lastWorkout: LastWorkout?,
    val burn: LabelledChart?,
    val kinds: List<Segment>,
    val sessions: List<TrainedSession>,
) : AreaPage

/** The plan's days this week. [windowSentence] is null when the window had none planned. */
data class PlanProgress(
    val sentence: String,
    val done: Int,
    val planned: Int,
    val days: List<PlannedDay>,
    val windowSentence: String?,
)

data class PlannedDay(val weekday: String, val focus: String, val isDone: Boolean, val isToday: Boolean)

/** The last guided workout; [weekday] and [focus] are null for one outside the plan. */
data class LastWorkout(
    val weekday: String?,
    val focus: String?,
    val sentence: String,
    val exercises: List<ExerciseVolume>,
)

data class ExerciseVolume(val name: String, val volumeKg: Double, val previousVolumeKg: Double?)

data class TrainedSession(val name: String, val at: Instant, val duration: String)

data class NutritionPage(
    val avgCalories: String?,
    val avgProtein: String?,
    val daysLogged: Int,
    val entries: Int,
    val goal: DailyGoal?,
    val calories: LabelledChart?,
    val macros: List<Segment>,
    val highlights: List<String>,
) : AreaPage

/** In the server's words, units included. */
data class DailyGoal(val calories: String, val protein: String)

data class CoachPage(
    val yourMessages: Int,
    val coachReplies: Int,
    val ratings: ReplyRatings?,
    /** Only the most recent messages were counted. */
    val isCut: Boolean,
    val messages: LabelledChart?,
    val highlights: List<String>,
) : AreaPage

data class ReplyRatings(val helpfulPct: Int, val rated: Int)

data class SpendPage(
    val totalCost: String,
    val generations: Int,
    val totalTokens: Int,
    val surfaces: List<SpendLine>,
    val models: List<SpendLine>,
) : AreaPage

data class SpendLine(val label: String, val cost: String, val generations: Int, val tokens: Int, val pct: Int)
