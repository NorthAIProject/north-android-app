# :feature:checkins:ui

The More › Check-ins section (`CheckInsEntries` supplies it through `EntryInstaller.sections`): `CheckInScreen`,
`CheckInViewModel`. With no check-in today, or while editing, the form (`CheckInFormSections`): mood and energy as
`ScalePicker`s, optional stress and sleep quality (`OptionalScale`, with Clear), wins, challenges, notes, tags, the goal
link (`GoalLink`) and Save; otherwise today's summary (`CheckInSummary`, `TagChips`, source and edit time) with Edit.
A save runs once however often Save is tapped; a failure keeps the form and shows inline. The save that creates
today's check-in shows `CheckInCelebration` (reduce motion respected) and asks for the coach's note once
(`CheckInReplyBubble`: pending bars, then the note, or nothing after 8 s); the note opens the Coach tab. A nudge's
mood arrives as `ScreenAsk.CheckInMood`. The streak, week dots and Earlier list come in Phase 3.

Spec: `docs/feature-specs/checkins.md`. iOS: `K/khepri/Features/CheckIns/CheckInsScreen.swift`,
`CheckInCelebration.swift`, `CheckInPresentation.swift`, `CheckInsService.swift`.
