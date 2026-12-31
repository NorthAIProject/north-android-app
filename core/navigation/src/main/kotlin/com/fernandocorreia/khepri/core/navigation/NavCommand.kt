package com.fernandocorreia.khepri.core.navigation

/** What `Navigator` queues for `NavigationState`. */
public sealed interface NavCommand {
    public data class Open(val destination: AppDestination) : NavCommand

    /**
     * The question a crew's link left unanswered. Nobody tapped anything just now, so it never takes the place of a
     * form or a secret that More holds: it then waits for the next time.
     */
    public data class AskAgain(val link: AppDestination.CrewJoin) : NavCommand

    public data class Push(val route: Route) : NavCommand

    /** Back inside the selected tab; does nothing at its root. */
    public data object Pop : NavCommand

    public data object PopToRoot : NavCommand

    /**
     * Pops [route] if it is the selected tab's top screen, and does nothing otherwise: a sheet's Done tapped twice, or
     * Done then Back, closes the sheet once and never the screen under it. A crew's space is one opening of its own, so
     * it goes wherever it sits: you can leave a crew from another tab by the time the server answers.
     */
    public data class Close(val route: Route) : NavCommand

    /** A tab bar tap. On the selected tab it pops to the root and asks the root to reload. */
    public data class Select(val tab: AppTab) : NavCommand
}

/**
 * A one-shot ask for a screen that a command put on a stack, as the iOS router's flags. The screen consumes it with
 * `NavigationState.consume`. Asks are not saved across process death.
 */
public sealed interface ScreenAsk {
    /** For the `TrainingDay` on top of Training: start its workout. */
    public data object StartWorkout : ScreenAsk

    /** For Training's root: open the plan's next session once the plan loads, and start it when [start]. */
    public data class NextWorkout(val start: Boolean) : ScreenAsk

    /** For the workout's screen: start this plan day, unless a workout is under way. */
    public data class BeginWorkout(val planId: String, val dayIndex: Int, val weekday: String) : ScreenAsk

    /** For the check-ins section: today's check-in with [mood] chosen. */
    public data class CheckInMood(val mood: Int) : ScreenAsk

    /** For Coach's root: a new conversation with [draft] in the composer. */
    public data class CoachDraft(val draft: String) : ScreenAsk

    /** The open thread [conversationId]: put [draft] in the composer, unsent. */
    public data class ThreadDraft(val conversationId: String, val draft: String) : ScreenAsk

    /** For Friends: an invite link was kept in `PendingLinks`; redeem it. */
    public data object RedeemInvite : ScreenAsk

    /** For the open space of [crewId]: move to [channelId] (its default when null) and to Chat. */
    public data class SwitchChannel(val crewId: String, val channelId: String?) : ScreenAsk

    /** For Strava's page: its sign-in in the browser came back with [result], the server's verdict as sent. */
    public data class StravaReturned(val result: String?) : ScreenAsk

    /** For [tab]'s root: the tab was re-selected; reload. */
    public data class ReloadRoot(val tab: AppTab) : ScreenAsk
}

/** A [ScreenAsk] with an id, so the same ask twice is two asks. */
public data class ScreenRequest(val id: Long, val ask: ScreenAsk)
