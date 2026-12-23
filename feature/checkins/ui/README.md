# :feature:checkins:ui

The More › Check-ins section (`CheckInsEntries` supplies it through `EntryInstaller.sections`) and the same screen
as `Sheet.CheckInFlow` over the current tab (Today's check-in tile, streak sheet and next step), installed by
`CheckInsEntries.install`: `CheckInScreen(CheckInPresentation)`, `CheckInViewModel`. The sheet has Done in place of
Back (`CheckInEvent.Done`, which closes only the sheet), the pane title "Check-ins" (registered with the entry), and
stays up after a save with the celebration, as iOS, until Done, Back or a swipe; its half-filled form survives process
death and a link to another tab with it, and a sheet back after process death with no form kept closes itself
(`CheckInEffect.NothingKept`). Above it, the streak section (`CheckInStreakSection`: the moment card, the flame, the headline and
rest days in hand), drawn only when the headline has words. With no check-in today, or while editing, the form (`CheckInFormSections`): mood and energy as
`ScalePicker`s, optional stress and sleep quality (`OptionalScale`, with Clear), wins, challenges, notes, tags, the goal
link (`GoalLink`) and Save, kept across process death by `CheckInDraftStore` (the screen's `SavedStateHandle`, dropped
on another day); otherwise today's summary (`CheckInSummary`, `TagChips`, source and edit time) with Edit.
A save runs once however often Save is tapped; a failure keeps the form and shows inline. The save that creates
today's check-in shows `CheckInCelebration` in the streak section (reduce motion respected) and asks for the coach's note once
(`CheckInReplyBubble`: pending bars, then the note, or nothing after 8 s); the note closes the sheet and opens the Coach
tab. A nudge's
mood arrives as `ScreenAsk.CheckInMood`, taken by the section only. The screen reloads on `DataScope.Day` and `Goals`.

Under the headline are the week's dots (`CheckInWeekDots`), and under today's part the days before it
(`EarlierCheckIns`), each with a menu and swipes to edit or delete it. An edit is its own sheet, `Sheet.EditCheckIn(id)`
(`EditCheckInViewModel`, `EditCheckInScreen`), over the same `CheckInFormSections`.

More › Inbox (`InboxScreen`, `InboxViewModel`): the field, and what waits with the coach's suggestion (`InboxRow`),
filed with a swipe or anywhere from its menu; `GoalQuestion` asks which goal.

Spec: `docs/feature-specs/checkins.md`. iOS: `K/khepri/Features/CheckIns/CheckInsScreen.swift`,
`CheckInCelebration.swift`, `CheckInPresentation.swift`, `CheckInsService.swift`.
