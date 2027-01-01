package com.fernandocorreia.khepri.core.navigation

import androidx.navigation3.runtime.NavKey
import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.model.PlanKind
import kotlinx.serialization.Serializable

/**
 * A screen on a tab's back stack. Saved across process death, so it names only what the screen shows; one-shot asks
 * (start the workout, preset the mood, a draft for the coach) travel as [ScreenAsk] instead.
 */
@Serializable
public sealed interface Route : NavKey {
    @Serializable public data class TabRoot(val tab: AppTab) : Route

    /** One of More's sections by its web name. */
    @Serializable public data class Section(val id: String) : Route

    @Serializable public data class Decision(val id: String) : Route

    @Serializable public data class Goal(val id: String) : Route

    /** One of the coach's reports, over Reports. */
    @Serializable public data class Report(val id: String) : Route

    /**
     * One crew's space over Crews. [opening] is new for every opening, so the same crew opened again is a new screen.
     * [name], when it is known, heads the page before anything loads. Without the tab bar, as iOS under a chat.
     */
    @Serializable
    public data class CrewSpace(
        val crewId: String,
        val channelId: String?,
        val opening: String,
        val name: String = "",
    ) : FullScreen

    /** You and your friends ranked, and your own XP, over Friends. */
    @Serializable public data object Leaderboard : Route

    /** Anybody's profile, your own too. */
    @Serializable public data class Profile(val handle: String) : Route

    /** All the workouts of a profile. */
    @Serializable public data class ProfileWorkouts(val handle: String, val name: String) : Route

    /** All the awards of a profile. [name] heads the page before anything loads. */
    @Serializable public data class ProfileAwards(val handle: String, val name: String) : Route

    /** One workout of a profile. [title] and [author] head the page before anything loads. */
    @Serializable
    public data class ProfileWorkout(val handle: String, val id: String, val title: String, val author: String) : Route

    /** A day of the followed plan, by its place in it. */
    @Serializable public data class TrainingDay(val day: Int) : Route

    /** A session of the week: a day of any saved plan, trained on [weekday] (the server's English name). */
    @Serializable public data class PlanSession(val planId: String, val dayIndex: Int, val weekday: String) : Route

    /** The exercise library, opened on one [muscle] of the catalog or on all of them. */
    @Serializable public data class ExerciseLibrary(val muscle: String? = null) : Route

    /** What the last week of training worked. */
    @Serializable public data object Muscles : Route

    @Serializable public data object ActivityHistory : Route

    /**
     * Settings, pushed on More. iOS presents it as a sheet with its own stack; here its pages are routes, because a
     * sheet shows only the top entry and some pages belong to other features.
     */
    @Serializable public data object Settings : Route

    /** One of Settings' own pages. */
    @Serializable public data class SettingsPage(val page: SettingsPageId) : Route

    /** Settings → AI Data Sharing, drawn by the auth feature beside the consent question. */
    @Serializable public data object AiDataSharing : Route

    /** Settings → Body & Goal, drawn by nutrition. */
    @Serializable public data object BodyAndGoal : Route

    /** One meal plan. [name] titles the page before anything loads. */
    @Serializable public data class MealPlan(val id: String, val name: String) : Route

    /** One document of the library the coach searches. [title] titles the page before anything loads. */
    @Serializable public data class KnowledgeDocument(val id: String, val title: String) : Route

    /** Movement from the phone's health store, from the week card on Today. */
    @Serializable public data object Fitness : Route

    /** What one saved progress check came to. */
    @Serializable public data class ProgressCheckResult(val id: String) : Route

    /** The progress checks' numbers over time, and the person's scans. */
    @Serializable public data object ProgressTrends : Route

    /** Training Stats, over Progress. */
    @Serializable public data object TrainingStats : Route

    /** One area of Progress in depth, over the window named by its [range] key. */
    @Serializable public data class InsightsPage(val area: InsightsArea, val range: String) : Route

    /** What was logged in the window named by [range], newest first. */
    @Serializable public data class InsightsTimeline(val range: String) : Route

    /** One metric over the window named by [range]. */
    @Serializable public data class InsightMetric(val key: String, val range: String) : Route

    /** Every area's score, week by week. */
    @Serializable public data object InsightsAreas : Route

    /** How steadily somebody shows up, over twelve weeks. */
    @Serializable public data object Consistency : Route

    /** One activity's last twelve months, over Cardio. */
    @Serializable public data class ActivityYear(val name: String) : Route

    /** One exercise over the window named by [range]. [name] titles the page before anything loads. */
    @Serializable public data class LiftedExercise(val key: String, val name: String, val range: String) : Route

    /**
     * One lift's history over Training Stats. [name] titles the page before anything loads. [linksToHorizon] is false
     * when [HorizonLift] opened it, so the two do not stack up on each other.
     */
    @Serializable
    public data class LiftStats(val key: String, val name: String, val linksToHorizon: Boolean = true) : Route

    /**
     * One lift behind its forecast, over Horizon or [LiftStats]. [name] titles the page before anything loads.
     * [linksToStats] is false when [LiftStats] opened it.
     */
    @Serializable
    public data class HorizonLift(val key: String, val name: String, val linksToStats: Boolean = true) : Route

    @Serializable public data class CoachThread(val conversationId: String) : FullScreen

    /**
     * The guided workout under way; there is one at most. Restored after process death, so it starts nothing: opening
     * `AppDestination.PlanWorkout` does, with [ScreenAsk.BeginWorkout].
     */
    @Serializable public data object Workout : FullScreen
}

/** The pages `:feature:settings` draws under [Route.SettingsPage]. */
@Serializable
public enum class SettingsPageId {
    Account,
    CoachingStyle,
    AiProvider,
    Assistants,
    AssistantActivity,
    Telegram,
    Calendar,
    HealthConnect,
    Strava,
    Language,
    Notifications,
    Units,
    Diets,
    Acknowledgements,
}

/** A route that hides the tab bar. */
@Serializable public sealed interface FullScreen : Route

/** A route shown as a bottom sheet over the screen below it. Back and swipe-down dismiss it. */
@Serializable
public sealed interface Sheet : Route {
    /**
     * Kept with its stack across process death, as Android restores a dialog with what was typed in it. Only a sheet
     * holding a form says so; iOS restores no sheet, and the others may act on opening.
     */
    public val survivesProcessDeath: Boolean
        get() = false

    /**
     * Kept on its tab when a link selects another. A sheet holding a form is; so is one holding a secret, which is
     * never saved and so does not survive process death.
     */
    public val staysOnItsTab: Boolean
        get() = survivesProcessDeath

    /** Today's check-in over the current tab; its half-filled form survives process death. */
    @Serializable
    public data object CheckInFlow : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** An earlier day's check-in, changed. */
    @Serializable
    public data class EditCheckIn(val id: String) : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /**
     * Import a plan from a file or a photo. [expecting] is only the kind the screen under it is about, tried first. Any
     * screen opens it with `Navigator.push`. It holds the draft under review, so a link that changes tab leaves it be.
     */
    @Serializable
    public data class PlanImport(val expecting: PlanKind) : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** The questions a new training plan is built from. */
    @Serializable
    public data object NewPlan : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** Chooses an exercise for a plan day: one more, or one in place of the exercise at [index]. */
    @Serializable public data class ExercisePicker(val planId: String, val day: Int, val index: Int? = null) : Sheet

    /** The sets, reps and rest of one exercise of a plan day. */
    @Serializable
    public data class Prescription(val planId: String, val day: Int, val index: Int) : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /**
     * The set in hand of the workout under way, entered before it counts. [logged] sets were logged before it, so the
     * sheet of a set that is in cannot log it again.
     */
    @Serializable
    public data class SetEntry(val logged: Int) : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** Marks this week's session on [date] (ISO) as trained without a workout. */
    @Serializable
    public data class MarkDone(val date: String) : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** An activity recorded after the fact; the form survives process death. */
    @Serializable
    public data object LogActivity : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** Anything of the day in one or two taps; what is typed survives process death. */
    @Serializable
    public data object QuickAdd : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** Today's soreness, target weight and blood pressure; what is typed survives process death. */
    @Serializable
    public data object Body : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** The coach's notes that something needs the person, from the bell on Today. */
    @Serializable public data object Nudges : Sheet

    /** What was eaten today: a sentence, which survives process death, a food by weight, or a meal of a plan. */
    @Serializable
    public data object LogFood : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** A photo of a plate, corrected and added to today. Its camera may end the process, and it comes back to it. */
    @Serializable
    public data object ScanMeal : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** A food of the person's own; the form survives process death. */
    @Serializable
    public data object NewIngredient : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /**
     * Last night's sleep, as it was logged ([minutes] and the rest) or a new one. The server replaces the whole night,
     * so the sheet sends back what its form does not show. [readOn] is the day here, as ISO writes it, when the night
     * was read: past it, that was another night.
     */
    @Serializable
    public data class LogSleep(
        val minutes: Int? = null,
        val quality: Int? = null,
        val bedtime: String? = null,
        val wakeTime: String? = null,
        val notes: String? = null,
        val readOn: String? = null,
    ) : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** A habit to keep on some days of the week; the form survives process death. */
    @Serializable
    public data object NewHabit : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** A nudge at a time of day; the form survives process death. */
    @Serializable
    public data object NewReminder : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** A journal entry; what is being written survives process death. */
    @Serializable
    public data object WriteJournal : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** A note for the library the coach searches; what is being written survives process death. */
    @Serializable
    public data object WriteNote : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /**
     * A new goal, or the one with this [id] as its page shows it. [due] is a day as ISO writes it. The form survives
     * process death.
     */
    @Serializable
    public data class GoalForm(
        val id: String? = null,
        val title: String = "",
        val motivation: String = "",
        val success: String = "",
        val category: String = "personal",
        val due: String? = null,
    ) : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** A check of photos, weight and measurements; the form, with the photos chosen for it, survives process death. */
    @Serializable
    public data object NewProgressCheck : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** What happened with a goal; what is being written survives process death. */
    @Serializable
    public data class GoalNote(val goalId: String) : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** A milestone's name and day ([due], as ISO writes it); the form survives process death. */
    @Serializable
    public data class EditMilestone(
        val goalId: String,
        val milestoneId: String,
        val title: String,
        val due: String? = null,
    ) : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** A new meal plan, made from the daily target; the form survives process death. */
    @Serializable
    public data object NewMealPlan : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** Adds a food by weight to one option of a plan's meal. */
    @Serializable public data class MealPortion(val planId: String, val mealId: String) : Sheet

    /** Adds to one option of a plan's meal what a sentence says; the sentence survives process death. */
    @Serializable
    public data class SpeakMeal(val planId: String, val mealId: String) : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** A meal plan built by the coach, to review and save; the answers survive process death. */
    @Serializable
    public data object BuildMealPlan : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** What one day of an advanced plan asks for itself. */
    @Serializable
    public data class MealDayTarget(val planId: String, val dayId: String) : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** A meal plan's name and carbs. */
    @Serializable
    public data class MealPlanSettings(val planId: String) : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** Which days this week or the next trains. */
    @Serializable public data object WeekEditor : Sheet

    /** The week that happened and the plan for the next; what is chosen survives process death. */
    @Serializable
    public data object WeeklyReview : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** The last 7 or 30 days, from Today's card. */
    @Serializable public data object Recap : Sheet

    @Serializable public data object Horizon : Sheet

    @Serializable public data object FirstWeekReview : Sheet

    @Serializable public data class Exercise(val slug: String) : Sheet

    @Serializable public data class Muscle(val id: String) : Sheet

    /**
     * Whether to join the crew behind a link's [code]. Not restored after process death: the code stays on disk until
     * it is answered, and asks again.
     */
    @Serializable public data class JoinCrew(val code: String) : Sheet

    /** Settings' Delete Account: the typed confirmation survives process death. */
    @Serializable
    public data object DeleteAccount : Sheet {
        override val survivesProcessDeath: Boolean
            get() = true
    }

    /** Settings' "Your Key": not restored after process death, since the key it holds is never saved. */
    @Serializable
    public data object AiKey : Sheet {
        override val staysOnItsTab: Boolean
            get() = true
    }

    /**
     * Settings' Connect an Agent, opened on the agent [kind] its button chose (the server's wire name), then the token,
     * shown once. Not restored after process death: the token is never saved.
     */
    @Serializable
    public data class NewAgent(val kind: String) : Sheet {
        override val staysOnItsTab: Boolean
            get() = true
    }
}

/**
 * The key a [Route]'s entry is stored under, for its saved state and its ViewModels. Installers register entries with
 * [screen], which uses it, so `NavigationState` can clear exactly what a replaced entry left behind.
 */
public fun Route.contentKey(): String = toString()

/** Decided by the top entry that is not a sheet, so a sheet over a full-screen flow keeps the tab bar hidden. */
public fun List<Route>.hidesTabBar(): Boolean = lastOrNull { it !is Sheet } is FullScreen
