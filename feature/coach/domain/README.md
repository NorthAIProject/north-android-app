# :feature:coach:domain

Models, repository interface, use cases. Pure Kotlin.

`ConversationSummary`, `ConversationDetail` (a page, oldest first, with its `pendingApproval` and `awaitingResume`),
`ChatMessage`, `Attachment`, `ToolApproval`; `CoachEvent`, what a reply stream says (`Working` for a status line, read for liveness only; `Done` always last), and
`CoachStreamException`; `MAX_ATTACHMENT_BYTES` (the file itself is `PickedFile` in `:core:model`, read through `PickedFiles` in `:core:common`); `ReplyRecovery`, the rules for
collecting a reply the app stopped hearing (iOS `ReplyRecovery`). `CoachRepository`; reads `ObserveConversations`,
`RefreshConversations`, `ObserveThread`, `LoadConversation`; writes `StartConversation`, `DeleteConversation`,
`RateMessage`, `UploadAttachment` and `DecideApproval`, which reloads every screen after an Allow (also one cut or
answered 409); streams `ReplyToCoach` and `ResumeReply`, which reloads every screen when the reply after an Allow ends.

Spec: `docs/feature-specs/coach.md`. Ports `Features/Coach/CoachService.swift` and `ReplyRecovery.swift`.
