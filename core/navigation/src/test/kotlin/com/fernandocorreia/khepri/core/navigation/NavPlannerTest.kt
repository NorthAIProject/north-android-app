package com.fernandocorreia.khepri.core.navigation

import com.fernandocorreia.khepri.core.navigation.AppTab.Coach
import com.fernandocorreia.khepri.core.navigation.AppTab.More
import com.fernandocorreia.khepri.core.navigation.AppTab.Today
import com.fernandocorreia.khepri.core.navigation.AppTab.Training
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NavPlannerTest {
    private var openings = 0

    private fun plan(state: TabStacks, command: NavCommand) = NavPlanner.plan(state, command) { "o${++openings}" }

    private fun open(destination: AppDestination, state: TabStacks = TabStacks.Roots) =
        plan(state, NavCommand.Open(destination))

    private fun root(tab: AppTab) = Route.TabRoot(tab)

    private val crew = "66666666-6666-6666-6666-666666666666"

    @Test
    fun `a goal or a report selects More and builds the stack with its parents`() {
        val plan = open(AppDestination.Goal("g1"))
        assertEquals(More, plan.state.selected)
        assertEquals(listOf(root(More), Route.Section("goals"), Route.Goal("g1")), plan.state.stack(More))
        val report = open(AppDestination.Report("r1")).state
        assertEquals(listOf(root(More), Route.Section("reports"), Route.Report("r1")), report.stack(More))
        assertEquals(listOf(root(Today)), plan.state.stack(Today))
    }

    @Test
    fun `a tab keeps its stack`() {
        val deep = open(AppDestination.Goal("g1")).state.copy(selected = Today)
        val plan = open(AppDestination.Tab(More), deep)
        assertEquals(More, plan.state.selected)
        assertEquals(deep.stack(More), plan.state.stack(More))
    }

    @Test
    fun `Quick Add opens over Today, from any tab`() {
        val plan = open(AppDestination.QuickAdd, TabStacks.Roots.copy(selected = Training))
        assertEquals(Today, plan.state.selected)
        assertEquals(listOf(root(Today), Sheet.QuickAdd), plan.state.stack(Today))
    }

    @Test
    fun `the check-in flow is a sheet on the current tab`() {
        val onTraining = TabStacks.Roots.copy(selected = Training)
        val plan = open(AppDestination.CheckInFlow, onTraining)
        assertEquals(Training, plan.state.selected)
        assertEquals(listOf(root(Training), Sheet.CheckInFlow), plan.state.stack(Training))
    }

    @Test
    fun `a link that leaves a tab takes the tab's sheet with it`() {
        val sheetOnToday = open(AppDestination.Horizon).state
        val plan = open(AppDestination.Goal("g1"), sheetOnToday)
        assertEquals(More, plan.state.selected)
        assertEquals(listOf(root(Today)), plan.state.stack(Today))
        assertEquals(
            listOf(root(Today)),
            NavPlanner.plan(sheetOnToday, NavCommand.Select(More)) { "o" }.state.stack(Today),
        )
    }

    @Test
    fun `a link that leaves a tab keeps the check-in sheet, which holds a form, on that tab`() {
        val checkIn = open(AppDestination.CheckInFlow).state
        val plan = open(AppDestination.CheckIn(2), checkIn)
        assertEquals(More, plan.state.selected)
        assertEquals(listOf(root(Today), Sheet.CheckInFlow), plan.state.stack(Today))
        val back = plan(plan.state, NavCommand.Select(Today)).state
        assertEquals(listOf(root(Today), Sheet.CheckInFlow), back.stack(Today))
        assertEquals(checkIn.stack(Today), plan(checkIn, NavCommand.Open(AppDestination.Tab(Coach))).state.stack(Today))
    }

    @Test
    fun `a link that leaves a tab keeps a sheet holding a secret there, though it does not survive process death`() {
        listOf(Sheet.NewAgent("codex"), Sheet.AiKey).forEach { sheet ->
            val open = TabStacks.Roots.with(More, listOf(root(More), sheet))
            assertEquals(open.stack(More), open(AppDestination.AskCoach("Hi"), open).state.stack(More))
            assertFalse(sheet.survivesProcessDeath)
        }
    }

    @Test
    fun `close pops only the route it names, once, and only on the selected tab`() {
        val section = open(AppDestination.Section("check-ins")).state
        val sheetOverSection = open(AppDestination.CheckInFlow, section).state
        val closed = plan(sheetOverSection, NavCommand.Close(Sheet.CheckInFlow)).state
        assertEquals(section.stack(More), closed.stack(More))
        assertEquals(closed, plan(closed, NavCommand.Close(Sheet.CheckInFlow)).state)
        val elsewhere = sheetOverSection.copy(selected = Today)
        assertEquals(elsewhere, plan(elsewhere, NavCommand.Close(Sheet.CheckInFlow)).state)
    }

    @Test
    fun `the same sheet is not stacked twice and a new sheet replaces the one on top`() {
        val once = open(AppDestination.Exercise("push-up")).state
        assertEquals(once, open(AppDestination.Exercise("push-up"), once).state)
        val replaced = open(AppDestination.WeeklyReview, once).state
        assertEquals(listOf(root(Today), Sheet.WeeklyReview), replaced.stack(Today))
    }

    @Test
    fun `back from Strava's sign-in, its page is on top of More with the result asked of it`() {
        val page = Route.SettingsPage(SettingsPageId.Strava)
        val fresh = open(AppDestination.StravaReturn("expired"))
        assertEquals(More, fresh.state.selected)
        assertEquals(listOf(root(More), Route.Settings, page), fresh.state.stack(More))
        assertEquals(listOf(ScreenAsk.StravaReturned("expired")), fresh.asks)
        assertEquals(fresh.state, open(AppDestination.StravaReturn("connected"), fresh.state).state)
        val covered = fresh.state.with(More, fresh.state.stack(More) + Sheet.Horizon)
        assertEquals(fresh.state, open(AppDestination.StravaReturn("connected"), covered).state)
    }

    @Test
    fun `back from Strava's sign-in, a token or a key More still shows is kept and the result waits`() {
        val token = open(AppDestination.Settings).state.let { it.with(More, it.stack(More) + Sheet.NewAgent("claude")) }
        val elsewhere = token.copy(selected = Today)
        val plan = open(AppDestination.StravaReturn("expired"), elsewhere)
        assertEquals(token, plan.state)
        assertEquals(listOf(ScreenAsk.StravaReturned("expired")), plan.asks)
    }

    @Test
    fun `settings opens over what More shows, and keeps settings already open`() {
        val plan = open(AppDestination.Settings)
        assertEquals(More, plan.state.selected)
        assertEquals(listOf(root(More), Route.Settings), plan.state.stack(More))
        val inPage = plan.state.with(More, plan.state.stack(More) + Route.SettingsPage(SettingsPageId.Notifications))
        assertEquals(inPage, open(AppDestination.Settings, inPage).state)
        val inCrew = open(AppDestination.CrewChannel(crew, null)).state
        assertEquals(inCrew.stack(More) + Route.Settings, open(AppDestination.Settings, inCrew).state.stack(More))
        val overSheet = inCrew.with(More, inCrew.stack(More) + Sheet.Horizon)
        assertEquals(inCrew.stack(More) + Route.Settings, open(AppDestination.Settings, overSheet).state.stack(More))
    }

    @Test
    fun `a section link keeps what is open inside that section, any other replaces it`() {
        val inCrews = open(AppDestination.CrewChannel(crew, null)).state
        assertEquals(inCrews.stack(More), open(AppDestination.Section("crews"), inCrews).state.stack(More))
        assertEquals(
            listOf(root(More), Route.Section("goals")),
            open(AppDestination.Section("goals"), inCrews).state.stack(More),
        )
    }

    @Test
    fun `a crew link opens the space over Crews, each time a new screen`() {
        val first = open(AppDestination.CrewChannel(crew, "c1"))
        assertEquals(
            listOf(root(More), Route.Section("crews"), Route.CrewSpace(crew, "c1", "o1")),
            first.state.stack(More),
        )
        val other = open(AppDestination.CrewChannel("77777777-7777-7777-7777-777777777777", null), first.state)
        assertEquals(3, other.state.stack(More).size)
        assertNotEquals(first.state.stack(More).last(), other.state.stack(More).last())
    }

    @Test
    fun `a crew opened from a list carries its name`() {
        val plan = open(AppDestination.CrewChannel(crew, null, "Morning runners"))
        assertEquals(Route.CrewSpace(crew, null, "o1", "Morning runners"), plan.state.stack(More).last())
    }

    @Test
    fun `a link for the crew already open asks its space to switch channel, twice is twice`() {
        val open = open(AppDestination.CrewChannel(crew, null)).state.copy(selected = Today)
        val link = AppDestination.CrewChannel(crew.uppercase(), "c2")
        val plan = open(link, open)
        assertEquals(More, plan.state.selected)
        assertEquals(open.stack(More), plan.state.stack(More))
        assertEquals(listOf(ScreenAsk.SwitchChannel(crew.uppercase(), "c2")), plan.asks)
        assertEquals(plan.asks, open(link, plan.state).asks)
    }

    @Test
    fun `one-shot payloads travel as asks, not in saved keys`() {
        val start = open(AppDestination.StartWorkout(3))
        assertEquals(listOf(root(Training), Route.TrainingDay(3)), start.state.stack(Training))
        assertEquals(listOf(ScreenAsk.StartWorkout), start.asks)
        val next = open(AppDestination.NextWorkout(start = true), start.state)
        assertEquals(listOf(root(Training)), next.state.stack(Training))
        assertEquals(listOf(ScreenAsk.NextWorkout(true)), next.asks)
        val mood = open(AppDestination.CheckIn(4))
        assertEquals(listOf(root(More), Route.Section("check-ins")), mood.state.stack(More))
        assertEquals(listOf(ScreenAsk.CheckInMood(4)), mood.asks)
        val draft = open(AppDestination.AskCoach("About today's post: "))
        assertEquals(Coach, draft.state.selected)
        assertEquals(listOf(ScreenAsk.CoachDraft("About today's post: ")), draft.asks)
    }

    @Test
    fun `a workout opens over the tab it was started from and is asked to begin once`() {
        val onTraining = TabStacks.Roots.copy(selected = Training)
        val plan = open(AppDestination.PlanWorkout("p1", 2, "Friday"), onTraining)
        assertEquals(listOf(root(Training), Route.Workout), plan.state.stack(Training))
        assertEquals(listOf(ScreenAsk.BeginWorkout("p1", 2, "Friday")), plan.asks)
        val restored = plan(TabStacks.Roots, NavCommand.Push(Route.Workout))
        assertEquals(listOf(root(Today), Route.Workout), restored.state.stack(Today))
        assertEquals(emptyList<ScreenAsk>(), restored.asks)
    }

    @Test
    fun `there is one workout screen, found where it is with the set being entered`() {
        val entering = listOf(root(Training), Route.Workout, Sheet.SetEntry(3))
        val elsewhere = TabStacks(More, TabStacks.Roots.stacks + (Training to entering))
        listOf(NavCommand.Push(Route.Workout), NavCommand.Open(AppDestination.PlanWorkout("p2", 0, "Monday"))).forEach {
            val plan = plan(elsewhere, it)
            assertEquals(Training, plan.state.selected)
            assertEquals(entering, plan.state.stack(Training))
            assertEquals(listOf(root(More)), plan.state.stack(More))
        }
    }

    @Test
    fun `an invite opens Friends and asks it to redeem`() {
        val invite = open(AppDestination.Invite("abc123xyz9"))
        assertEquals(listOf(root(More), Route.Section("friends")), invite.state.stack(More))
        assertEquals(listOf(ScreenAsk.RedeemInvite), invite.asks)
    }

    @Test
    fun `a crew's join link asks over Crews, once, and leaves an open crew where it was`() {
        val link = AppDestination.CrewJoin("abc123xyz9")
        val question = Sheet.JoinCrew("abc123xyz9")
        val asked = open(link)
        assertEquals(More, asked.state.selected)
        assertEquals(listOf(root(More), Route.Section("crews"), question), asked.state.stack(More))
        assertEquals(asked.state, open(link, asked.state).state)
        val inCrew = open(AppDestination.CrewChannel(crew, null)).state
        assertEquals(inCrew.stack(More) + question, open(link, inCrew).state.stack(More))
        val newer = open(AppDestination.CrewJoin("zzz999aaa1"), asked.state).state
        assertEquals(Sheet.JoinCrew("zzz999aaa1"), newer.stack(More).last())
        assertEquals(asked.state.stack(More).size, newer.stack(More).size)
    }

    @Test
    fun `asked again at launch, a crew's link opens as if tapped, but not over a form More holds`() {
        val link = AppDestination.CrewJoin("abc123xyz9")
        assertEquals(open(link).state, plan(TabStacks.Roots, NavCommand.AskAgain(link)).state)
        val form = TabStacks.Roots.with(More, listOf(root(More), Route.Section("care"), Sheet.CheckInFlow), false)
        assertEquals(form, plan(form, NavCommand.AskAgain(link)).state)
    }

    @Test
    fun `a crew's space closes wherever it sits, and no other opening of it does`() {
        val state = open(AppDestination.CrewChannel(crew, null)).state
        val space = state.stack(More).last()
        val asked = open(AppDestination.CrewJoin("abc123xyz9"), state).state
        assertEquals(
            listOf(root(More), Route.Section("crews"), Sheet.JoinCrew("abc123xyz9")),
            plan(asked, NavCommand.Close(space)).state.stack(More),
        )
        val away = plan(state.copy(selected = Today), NavCommand.Close(space)).state
        assertEquals(Today, away.selected)
        assertEquals(listOf(root(More), Route.Section("crews")), away.stack(More))
        assertEquals(state, plan(state, NavCommand.Close(Route.CrewSpace(crew, null, "other"))).state)
    }

    @Test
    fun `a conversation with a draft asks its thread to show it, and one without asks nothing`() {
        val plan = open(AppDestination.Conversation("t9", "About my knee: "))
        assertEquals(listOf(root(Coach), Route.CoachThread("t9")), plan.state.stack(Coach))
        assertEquals(listOf(ScreenAsk.ThreadDraft("t9", "About my knee: ")), plan.asks)
        assertEquals(emptyList<ScreenAsk>(), open(AppDestination.Conversation("t9")).asks)
    }

    @Test
    fun `a new conversation takes the place of the open one`() {
        val open = open(AppDestination.Conversation("t1")).state
        val plan = open(AppDestination.Conversation("t2"), open)
        assertEquals(listOf(root(Coach), Route.CoachThread("t2")), plan.state.stack(Coach))
    }

    @Test
    fun `a conversation opens full screen and hides the tab bar`() {
        val plan = open(AppDestination.Conversation("t9"))
        assertEquals(listOf(root(Coach), Route.CoachThread("t9")), plan.state.stack(Coach))
        assertTrue(plan.state.stack(Coach).hidesTabBar())
        val sheetOver = open(AppDestination.Exercise("push-up"), plan.state)
        assertTrue(sheetOver.state.stack(Coach).hidesTabBar())
        assertFalse(open(AppDestination.Goal("g")).state.stack(More).hidesTabBar())
    }

    @Test
    fun `a crew hides the tab bar, and Crews under it does not`() {
        val plan = open(AppDestination.CrewChannel(crew, null))
        assertTrue(plan.state.stack(More).hidesTabBar())
        assertFalse(plan(plan.state, NavCommand.Pop).state.stack(More).hidesTabBar())
    }

    @Test
    fun `pop stops at the root, re-select pops to the root and asks for a reload`() {
        val deep = open(AppDestination.Goal("g1")).state
        val popped = plan(deep, NavCommand.Pop).state
        assertEquals(listOf(root(More), Route.Section("goals")), popped.stack(More))
        assertEquals(listOf(root(More)), plan(plan(popped, NavCommand.Pop).state, NavCommand.Pop).state.stack(More))
        val reselect = plan(deep, NavCommand.Select(More))
        assertEquals(listOf(root(More)), reselect.state.stack(More))
        assertEquals(listOf(ScreenAsk.ReloadRoot(More)), reselect.asks)
        val switch = plan(deep, NavCommand.Select(Today))
        assertEquals(deep.stack(More), switch.state.stack(More))
        assertTrue(switch.asks.isEmpty())
    }

    @Test
    fun `content keys are distinct per value and stable`() {
        assertEquals(Route.Goal("a").contentKey(), Route.Goal("a").contentKey())
        assertNotEquals(Route.Goal("a").contentKey(), Route.Decision("a").contentKey())
        assertNotEquals(Route.Section("goals").contentKey(), Route.Section("crews").contentKey())
    }
}
