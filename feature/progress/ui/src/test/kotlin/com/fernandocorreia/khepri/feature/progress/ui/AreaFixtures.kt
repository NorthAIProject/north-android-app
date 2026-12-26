package com.fernandocorreia.khepri.feature.progress.ui

import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityHabit
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityShare
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityYear
import com.fernandocorreia.khepri.feature.progress.domain.model.BestUnit
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyPage
import com.fernandocorreia.khepri.feature.progress.domain.model.CardioPage
import com.fernandocorreia.khepri.feature.progress.domain.model.CardioSession
import com.fernandocorreia.khepri.feature.progress.domain.model.Change
import com.fernandocorreia.khepri.feature.progress.domain.model.CoachPage
import com.fernandocorreia.khepri.feature.progress.domain.model.DailyGoal
import com.fernandocorreia.khepri.feature.progress.domain.model.DatedAmount
import com.fernandocorreia.khepri.feature.progress.domain.model.DayGroup
import com.fernandocorreia.khepri.feature.progress.domain.model.EatingHabits
import com.fernandocorreia.khepri.feature.progress.domain.model.EatingSlot
import com.fernandocorreia.khepri.feature.progress.domain.model.ExerciseVolume
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalProgress
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalsPage
import com.fernandocorreia.khepri.feature.progress.domain.model.HabitRecord
import com.fernandocorreia.khepri.feature.progress.domain.model.LabelledChart
import com.fernandocorreia.khepri.feature.progress.domain.model.LabelledSeries
import com.fernandocorreia.khepri.feature.progress.domain.model.LastWorkout
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftRecord
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftedExercise
import com.fernandocorreia.khepri.feature.progress.domain.model.Lifting
import com.fernandocorreia.khepri.feature.progress.domain.model.LoggedFood
import com.fernandocorreia.khepri.feature.progress.domain.model.MindPage
import com.fernandocorreia.khepri.feature.progress.domain.model.MoodChart
import com.fernandocorreia.khepri.feature.progress.domain.model.MuscleSets
import com.fernandocorreia.khepri.feature.progress.domain.model.Night
import com.fernandocorreia.khepri.feature.progress.domain.model.NutritionPage
import com.fernandocorreia.khepri.feature.progress.domain.model.PatternFinding
import com.fernandocorreia.khepri.feature.progress.domain.model.PatternsPage
import com.fernandocorreia.khepri.feature.progress.domain.model.PersonalBest
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanProgress
import com.fernandocorreia.khepri.feature.progress.domain.model.PlannedDay
import com.fernandocorreia.khepri.feature.progress.domain.model.Rate
import com.fernandocorreia.khepri.feature.progress.domain.model.ReplyRatings
import com.fernandocorreia.khepri.feature.progress.domain.model.RunTotals
import com.fernandocorreia.khepri.feature.progress.domain.model.Segment
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepPage
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepQuality
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepSchedule
import com.fernandocorreia.khepri.feature.progress.domain.model.SleepStage
import com.fernandocorreia.khepri.feature.progress.domain.model.SpendLine
import com.fernandocorreia.khepri.feature.progress.domain.model.SpendPage
import com.fernandocorreia.khepri.feature.progress.domain.model.StageShare
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainedSession
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingPage
import java.time.Instant
import java.time.LocalDate

private val DAYS = listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri")

private fun chart(label: String, vararg values: Double) =
    LabelledChart(DAYS, listOf(LabelledSeries(label, values.toList())))

private fun amounts(first: String, stepDays: Long, vararg values: Double) = values.mapIndexed { index, value ->
    DatedAmount(LocalDate.parse(first).plusDays(stepDays * index), value)
}

fun bodyPage() =
    BodyPage(
        totalWaterMl = 11_200,
        nights = 6,
        avgSleepMinutes = 438.0,
        quality = SleepQuality(3.5, 4),
        water = chart("Water", 1800.0, 1500.0, 2100.0, 0.0, 1900.0, 2000.0, 1900.0),
        sleep = chart("Sleep", 7.2, 6.8, 0.0, 7.9, 7.4, 6.9, 7.6),
        adherence = 81,
        habits = listOf(HabitRecord("Stretch", 6, 7, 4, 86), HabitRecord("Read for twenty minutes", 5, 7, 0, 71)),
    )

fun mindPage() =
    MindPage(
        checkIns = 5,
        avgMood = 3.8,
        avgEnergy = 3.2,
        journalEntries = 2,
        moods = MoodChart(DAYS, listOf(4, 3, null, 4, 5, null, 3), listOf(3, 3, null, 2, 4, null, 4)),
        journal = chart("Entries", 0.0, 1.0, 0.0, 0.0, 1.0, 0.0, 0.0),
    )

fun goalsPage() =
    GoalsPage(
        active = 3,
        avgProgress = 47,
        overdue = 1,
        streak = 12,
        goals =
            listOf(
                GoalProgress("g1", "Squat 140 kg", 72, "31 Dec", false),
                GoalProgress("g2", "Run a half marathon under two hours", 35, "2 Nov", true),
                GoalProgress("g3", "Read more", null, null, false),
            ),
        statuses = listOf(Segment("Active", 3), Segment("Done", 5), Segment("Paused", 1)),
        updates = chart("Updates", 1.0, 0.0, 2.0, 0.0, 0.0, 1.0, 0.0),
    )

fun trainingPage() =
    TrainingPage(
        sessionCount = 4,
        totalTime = "3h 12m",
        calories = 1840.0,
        change = Change(1, 14.0),
        plan =
            PlanProgress(
                "Two of three done.",
                2,
                3,
                listOf(
                    PlannedDay("Monday", "Push", isDone = true, isToday = false),
                    PlannedDay("Wednesday", "Pull", isDone = true, isToday = false),
                    PlannedDay("Friday", "Legs and core", isDone = false, isToday = true),
                ),
                "9 of 12 planned sessions done in the last 30 days.",
            ),
        lastWorkout =
            LastWorkout(
                "Wednesday",
                "Pull",
                "52 minutes, 14 sets, 4,120 kg.",
                listOf(
                    ExerciseVolume("Deadlift", 2100.0, 1900.0),
                    ExerciseVolume("Barbell Row", 1420.0, 1500.0),
                    ExerciseVolume("Pull-up", 0.0, null),
                    ExerciseVolume("Face Pull", 600.0, null),
                ),
            ),
        burn = chart("kcal", 420.0, 0.0, 510.0, 0.0, 380.0, 0.0, 530.0),
        kinds = listOf(Segment("Strength", 3), Segment("Running", 1)),
        sessions =
            listOf(
                TrainedSession("Pull day", Instant.parse("2026-11-18T18:10:00Z"), "52m"),
                TrainedSession("Easy run", Instant.parse("2026-11-17T07:05:00Z"), "38m"),
            ),
    )

fun lifting() =
    Lifting(
        volumeKg = 12_640.0,
        priorVolumeKg = 11_100.0,
        sets = 48,
        workouts = 3,
        reps = 402,
        records = listOf(LiftRecord("Barbell Squat", LocalDate.parse("2026-11-16"), 120.0, 5, 2.5)),
        weekly = amounts("2026-10-26", 7, 9800.0, 11_400.0, 11_100.0, 12_640.0),
        exercises =
            listOf(
                lifted(),
                lifted().copy(key = "dip", name = "Dip", bestWeightKg = 0.0, bestE1rmKg = 0.0, trend = emptyList()),
            ),
        muscles = listOf(MuscleSets("quads", 16), MuscleSets("upper_back", 12), MuscleSets("chest", 7)),
    )

fun lifted() =
    LiftedExercise(
        key = "barbell-squat",
        name = "Barbell Squat",
        sets = 16,
        reps = 82,
        volumeKg = 8200.0,
        bestWeightKg = 120.0,
        bestE1rmKg = 137.5,
        lastOn = LocalDate.parse("2026-11-16"),
        trend = amounts("2026-10-26", 7, 131.0, 133.5, 132.0, 137.5),
    )

fun nutritionPage() =
    NutritionPage(
        avgCalories = "2,140 kcal",
        avgProtein = "142 g",
        daysLogged = 6,
        entries = 21,
        goal = DailyGoal("2,200 kcal", "150 g"),
        calories = chart("Calories", 2100.0, 2350.0, 1980.0, 0.0, 2200.0, 2050.0, 2160.0),
        macros = listOf(Segment("Protein", 852), Segment("Carbs", 1290), Segment("Fat", 402)),
        highlights = listOf("Protein was on target on 4 of 6 days."),
    )

fun eating() =
    EatingHabits(
        daysLogged = 6,
        goalKcal = 2200.0,
        onTargetDays = 4,
        goalProteinG = 150.0,
        proteinDays = 3,
        proteinPerKg = 1.8,
        lateDays = 1,
        slots =
            listOf(
                EatingSlot("morning", 0.18),
                EatingSlot("midday", 0.34),
                EatingSlot("afternoon", 0.1),
                EatingSlot("evening", 0.33),
                EatingSlot("late", 0.05),
            ),
        topFoods = listOf(LoggedFood("Oats with banana", 5, 412.0), LoggedFood("Chicken and rice", 3, 640.0)),
        weekdayKcal = 2080.0,
        weekendKcal = 2290.0,
    )

fun coachPage() =
    CoachPage(
        yourMessages = 18,
        coachReplies = 21,
        ratings = ReplyRatings(helpfulPct = 80, rated = 5),
        isCut = true,
        messages =
            LabelledChart(
                DAYS,
                listOf(
                    LabelledSeries("You", listOf(2.0, 0.0, 5.0, 3.0, 4.0, 1.0, 3.0)),
                    LabelledSeries("Coach", listOf(3.0, 0.0, 6.0, 3.0, 4.0, 1.0, 4.0)),
                ),
            ),
        highlights = listOf("Most asked about: training."),
    )

fun spendPage() =
    SpendPage(
        totalCost = "\$0.42",
        generations = 64,
        totalTokens = 128_400,
        surfaces =
            listOf(SpendLine("Coach", "\$0.31", 41, 96_200, 74), SpendLine("Meal scan", "\$0.11", 23, 32_200, 26)),
        models = listOf(SpendLine("claude-haiku-5-5", "\$0.42", 64, 128_400, 100)),
    )

fun sleepPage() =
    SleepPage(
        nights =
            listOf(432, 408, 494, 444, 482, 510, 456).mapIndexed { index, minutes ->
                Night(LocalDate.parse("2026-11-14").plusDays(index.toLong()), minutes)
            },
        targetMinutes = 480,
        avgMinutes = 461,
        debtMinutes = 134,
        nightsOnTarget = 3,
        schedule = SleepSchedule("23:10", "06:55", 35, 22),
        weekdayAvgMinutes = 455,
        weekendAvgMinutes = 478,
        stages =
            listOf(
                StageShare(SleepStage.Deep, 0.17),
                StageShare(SleepStage.Rem, 0.23),
                StageShare(SleepStage.Core, 0.6),
            ),
    )

fun cardioPage() =
    CardioPage(
        sessions = 7,
        minutes = 312,
        distanceKm = 41.3,
        kcal = 2860.0,
        kinds =
            listOf(
                ActivityShare("Running", 4, 172, 29.1, Rate.Pace(354.0)),
                ActivityShare("Cycling", 1, 65, 12.2, Rate.Speed(24.3)),
                ActivityShare("Rowing", 2, 75, 0.0, null),
            ),
        weekly = amounts("2026-10-26", 7, 8.2, 11.4, 9.6, 12.1),
        runs = RunTotals(4, 29.1, 12.0, 354.0, 318.0, 1572.0),
        restingHeartRate = amounts("2026-11-14", 1, 54.0, 53.0, 55.0, 52.0, 52.0, 51.0),
        hrv = amounts("2026-11-14", 1, 48.0, 55.0, 51.0, 58.0, 60.0),
        vo2Max = amounts("2026-11-14", 1, 44.2),
        recent =
            listOf(
                CardioSession("Running", Instant.parse("2026-11-17T07:05:00Z"), 38, 6.4, 356.0),
                CardioSession("Rowing", Instant.parse("2026-11-15T17:40:00Z"), 40, null, null),
            ),
    )

fun patternsPage() =
    PatternsPage(
        days = 90,
        findings =
            listOf(
                PatternFinding(
                    "caffeine-sleep",
                    "Late caffeine, shorter nights",
                    "You slept less after caffeine past 14:00.",
                    "min",
                    DayGroup("After late caffeine", 402.0, 11),
                    DayGroup("Other nights", 451.0, 46),
                ),
                PatternFinding(
                    "training-mood",
                    "Better mood on training days",
                    "Your mood was higher on days you trained.",
                    " / 5",
                    DayGroup("Training days", 4.1, 21),
                    DayGroup("Rest days", 3.4, 30),
                ),
            ),
    )

fun activityYear() =
    ActivityYear(
        name = "Running",
        sessions = 86,
        minutes = 3720,
        distanceKm = 612.4,
        rate = Rate.Pace(364.0),
        isBySpeed = false,
        avgHeartRate = 148.0,
        climbedMetres = 3120.0,
        indoor = 6,
        outdoor = 80,
        monthly = months(402.0, 395.0, 398.0, 381.0, 376.0, 370.0, 372.0, 361.0, 358.0, 351.0, 354.0, 348.0),
        efficiency = months(0.98, 1.0, 0.99, 1.02, 1.04, 1.05, 1.05, 1.08, 1.1, 1.11, 1.1, 1.13),
        bests =
            listOf(
                PersonalBest("Fastest 5K", 1572.0, BestUnit.Seconds, LocalDate.parse("2026-10-04")),
                PersonalBest("Longest", 21.3, BestUnit.Kilometres, LocalDate.parse("2026-09-13")),
                PersonalBest("Most climbed", 412.0, BestUnit.Metres, LocalDate.parse("2026-08-02")),
                PersonalBest("Longest time", 118.0, BestUnit.Minutes, LocalDate.parse("2026-09-13")),
            ),
        habit = ActivityHabit("Tuesday", 7),
    )

private fun months(vararg values: Double) = values.mapIndexed { index, value ->
    DatedAmount(LocalDate.parse("2025-12-01").plusMonths(index.toLong()), value)
}
