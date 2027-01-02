package com.fernandocorreia.khepri.core.navigation

/** The selected tab and every tab's stack, root first. */
public data class TabStacks(val selected: AppTab, val stacks: Map<AppTab, List<Route>>) {
    public fun stack(tab: AppTab): List<Route> = stacks[tab] ?: listOf(Route.TabRoot(tab))

    internal fun with(tab: AppTab, stack: List<Route>, select: Boolean = true): TabStacks =
        TabStacks(if (select) tab else selected, stacks + (tab to stack))

    internal fun without(page: Route): TabStacks = copy(stacks = stacks.mapValues { (_, stack) -> stack - page })

    public companion object {
        public val Roots: TabStacks =
            TabStacks(AppTab.Today, AppTab.entries.associateWith { listOf(Route.TabRoot(it)) })
    }
}

/** The stacks after a command, and the asks it leaves for the screens on them. */
public data class NavPlan(val state: TabStacks, val asks: List<ScreenAsk> = emptyList())

/** Pure: how each command changes the stacks. Follows iOS `AppRouter.open(_:)` and `MorePath`. */
internal object NavPlanner {
    fun plan(state: TabStacks, command: NavCommand, newOpening: () -> String): NavPlan =
        leaveSheets(state.selected, plain(state, command, newOpening))

    /**
     * A tab that is left loses its sheet, except one holding a form or a secret ([Sheet.staysOnItsTab]): it stays on
     * its tab and is back, form and all, when the tab shows again. iOS presents its sheets over the whole tab view, so
     * a link that changes tab there leaves the check-in showing over the new tab; here each tab draws only its own
     * stack, so the check-in waits on its tab instead of being thrown away with what was typed.
     */
    private fun leaveSheets(from: AppTab, plan: NavPlan): NavPlan {
        val next = plan.state
        val stack = next.stack(from)
        if (next.selected == from || stack.last() !is Sheet) return plan
        val kept = stack.dropLastWhile { it is Sheet && !it.staysOnItsTab }
        return plan.copy(state = next.with(from, kept, select = false))
    }

    private fun plain(state: TabStacks, command: NavCommand, newOpening: () -> String): NavPlan =
        when (command) {
            is NavCommand.Open -> open(state, command.destination, newOpening)
            is NavCommand.AskAgain ->
                if (state.stack(AppTab.More).holdsForm()) NavPlan(state) else open(state, command.link, newOpening)
            is NavCommand.Push -> NavPlan(push(state, state.selected, command.route))
            NavCommand.Pop ->
                NavPlan(state.with(state.selected, state.stack(state.selected).let { it.take(maxOf(1, it.size - 1)) }))
            NavCommand.PopToRoot -> NavPlan(state.with(state.selected, root(state.selected)))
            is NavCommand.Close ->
                if (command.route is Route.CrewSpace) NavPlan(state.without(command.route))
                else if (state.stack(state.selected).last() == command.route) plain(state, NavCommand.Pop, newOpening)
                else NavPlan(state)
            is NavCommand.Select ->
                if (command.tab == state.selected) {
                    NavPlan(state.with(command.tab, root(command.tab)), listOf(ScreenAsk.ReloadRoot(command.tab)))
                } else {
                    NavPlan(state.copy(selected = command.tab))
                }
        }

    @Suppress("CyclomaticComplexMethod")
    private fun open(state: TabStacks, destination: AppDestination, newOpening: () -> String): NavPlan =
        when (destination) {
            is AppDestination.Tab -> NavPlan(state.copy(selected = destination.tab))
            // iOS opens its Settings sheet over whatever More shows; here it is pushed on it, over any sheet there.
            AppDestination.Settings -> {
                val stack = state.stack(AppTab.More)
                val opened =
                    if (Route.Settings in stack) stack else stack.dropLastWhile { it is Sheet } + Route.Settings
                NavPlan(state.with(AppTab.More, opened))
            }
            is AppDestination.StravaReturn ->
                NavPlan(overStrava(state), listOf(ScreenAsk.StravaReturned(destination.result)))
            is AppDestination.TrainingDay -> NavPlan(trainingDay(state, destination.day))
            is AppDestination.StartWorkout ->
                NavPlan(trainingDay(state, destination.day), listOf(ScreenAsk.StartWorkout))
            is AppDestination.NextWorkout ->
                NavPlan(
                    state.with(AppTab.Training, root(AppTab.Training)),
                    listOf(ScreenAsk.NextWorkout(destination.start)),
                )
            is AppDestination.PlanWorkout -> {
                val (planId, dayIndex, weekday) = destination
                NavPlan(
                    push(state, state.selected, Route.Workout),
                    listOf(ScreenAsk.BeginWorkout(planId, dayIndex, weekday)),
                )
            }
            AppDestination.Workout -> NavPlan(push(state, state.selected, Route.Workout))
            is AppDestination.Section -> NavPlan(overMore(state, Route.Section(destination.id)))
            is AppDestination.Decision -> NavPlan(more(state, "decisions", Route.Decision(destination.id)))
            is AppDestination.Goal -> NavPlan(more(state, "goals", Route.Goal(destination.id)))
            is AppDestination.Report -> NavPlan(more(state, "reports", Route.Report(destination.id)))
            is AppDestination.CheckIn ->
                NavPlan(overMore(state, Route.Section("check-ins")), listOf(ScreenAsk.CheckInMood(destination.mood)))
            is AppDestination.Invite ->
                NavPlan(overMore(state, Route.Section("friends")), listOf(ScreenAsk.RedeemInvite))
            is AppDestination.CrewJoin ->
                NavPlan(push(overMore(state, Route.Section("crews")), AppTab.More, Sheet.JoinCrew(destination.code)))
            is AppDestination.CrewChannel -> crewChannel(state, destination, newOpening)
            is AppDestination.AskCoach ->
                NavPlan(state.with(AppTab.Coach, root(AppTab.Coach)), listOf(ScreenAsk.CoachDraft(destination.draft)))
            is AppDestination.Conversation ->
                NavPlan(
                    state.with(AppTab.Coach, root(AppTab.Coach) + Route.CoachThread(destination.id)),
                    listOfNotNull(destination.draft?.let { ScreenAsk.ThreadDraft(destination.id, it) }),
                )
            AppDestination.CheckInFlow -> NavPlan(push(state, state.selected, Sheet.CheckInFlow))
            AppDestination.QuickAdd -> NavPlan(push(state, AppTab.Today, Sheet.QuickAdd))
            AppDestination.WeeklyReview -> NavPlan(push(state, state.selected, Sheet.WeeklyReview))
            AppDestination.Horizon -> NavPlan(push(state, state.selected, Sheet.Horizon))
            AppDestination.FirstWeekReview -> NavPlan(push(state, state.selected, Sheet.FirstWeekReview))
            is AppDestination.Exercise -> NavPlan(push(state, state.selected, Sheet.Exercise(destination.slug)))
            is AppDestination.Muscle -> NavPlan(push(state, state.selected, Sheet.Muscle(destination.id)))
        }

    /**
     * Pushes [route] on [tab] and selects it. The same route already on top is not pushed twice, and a sheet replaces a
     * sheet on top: a sheet under a sheet would show as a full page. A sheet asked for again under the page it opened
     * closes that page. There is one workout, so a tab that has its screen shows it, with what is over it.
     */
    private fun push(state: TabStacks, tab: AppTab, route: Route): TabStacks {
        val workout = AppTab.entries.firstOrNull { route == Route.Workout && route in state.stack(it) }
        if (workout != null) return state.copy(selected = workout)
        val stack = state.stack(tab)
        val opened =
            when {
                stack.last() == route -> stack
                route is Sheet && route in stack -> stack.take(stack.lastIndexOf(route) + 1)
                route is Sheet && stack.last() is Sheet -> stack.dropLast(1) + route
                else -> stack + route
            }
        return state.with(tab, opened)
    }

    private fun trainingDay(state: TabStacks, day: Int): TabStacks =
        state.with(AppTab.Training, root(AppTab.Training) + Route.TrainingDay(day))

    /**
     * [route] alone over More's root (a section), unless More already starts there; then nothing moves. iOS
     * `MorePath.opening(section:)`.
     */
    private fun overMore(state: TabStacks, route: Route): TabStacks {
        val stack = state.stack(AppTab.More)
        return state.with(AppTab.More, if (stack.getOrNull(1) == route) stack else root(AppTab.More) + route)
    }

    /**
     * Strava's page on top of More: the one its sign-in left from, or a new one over Settings. The browser opens this
     * link by itself, so it never throws away a form or a secret More holds; the ask then waits for the page.
     */
    private fun overStrava(state: TabStacks): TabStacks {
        val page = Route.SettingsPage(SettingsPageId.Strava)
        val stack = state.stack(AppTab.More)
        val opened =
            when {
                stack.holdsForm() -> stack
                page in stack -> stack.take(stack.lastIndexOf(page) + 1)
                else -> root(AppTab.More) + Route.Settings + page
            }
        return state.with(AppTab.More, opened)
    }

    private fun more(state: TabStacks, section: String, route: Route): TabStacks =
        state.with(AppTab.More, root(AppTab.More) + Route.Section(section) + route)

    /**
     * iOS `CrewLinkLanding`: a link for the crew whose space is on top of More moves that space to the channel; any
     * other replaces the open space, so there is one space and Back goes to the Crews list.
     */
    private fun crewChannel(state: TabStacks, link: AppDestination.CrewChannel, newOpening: () -> String): NavPlan {
        val open = state.stack(AppTab.More).lastOrNull { it !is Sheet } as? Route.CrewSpace
        return if (open?.crewId.equals(link.crewId, ignoreCase = true)) {
            NavPlan(state.copy(selected = AppTab.More), listOf(ScreenAsk.SwitchChannel(link.crewId, link.channelId)))
        } else {
            NavPlan(more(state, "crews", Route.CrewSpace(link.crewId, link.channelId, newOpening(), link.name)))
        }
    }

    private fun root(tab: AppTab): List<Route> = listOf(Route.TabRoot(tab))
}

private fun List<Route>.holdsForm() = (last() as? Sheet)?.staysOnItsTab == true
