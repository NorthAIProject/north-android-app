# Phase 3, Lane A: Coach Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Coach tab, a streamed conversation with approvals, attachments and reply recovery, the coach orb and quick coach overlay (typed), memories and decisions, at iOS parity.

**Architecture:** `:feature:coach` (domain, data, ui) per `docs/feature-template.md`. The streamed reply is `SseClient` decoded into `CoachEvent`; the thread's ViewModel ports `ConversationStore` and `ReplyRecovery` one to one. Memories and decisions live in the same module as More sections.

**Tech Stack:** Kotlin, Compose, Hilt, Retrofit (generated `ConversationsApi`, `MemoriesApi`, `DecisionsApi`), OkHttp SSE (`SseClient`), Room through `AccountSnapshots`, Maestro.

**Spec:** `docs/feature-specs/coach.md` (and the Swift files it lists, which are the specification), `docs/plans/phase-3-feature-lanes.md` Lane A, `docs/design.md` sections on clients and long calls.

Branch `feat/phase-3-lane-a-coach`, cut from `8b02279` (Lane F head, PR #4 not yet merged); its draft PR targets `feat/phase-3-lane-f-onboarding` and is rebased onto the base branch once PR #4 merges. Lane F owns the shared files until then; this lane changes them only after that merge, or in its own commits that rebase cleanly.

## Owner gates

1. **Markdown in replies.** iOS renders a reply's inline markdown (bold, italic, links, code; `MarkdownAndMemoryTests`). No markdown library is in the catalog. Default, needing no approval: a small inline-only parser in `:core:ui` (`InlineMarkdown.kt`) that builds an `AnnotatedString`, tested with the iOS cases. A library instead needs the owner's yes (CLAUDE.md: new dependencies are vetted and approved).
2. **No foreground service for replies.** Lane A item 5 allowed "expedited work or a short foreground service". This plan uses neither: the server keeps writing after the app hangs up, and iOS's recovery (poll every 2 s, 30 attempts, resume when `awaitingResume`) collects it on return. A foreground service would add a permission and a notification; ask the owner before adding one if device runs show replies lost.

## Facts checked against the code (2026-12-13)

- Already built: `SseClient.events(Request): Flow<SseEvent(name, data)>`, failing with `SseException(AppError)`, on `@StreamingClient` (300 s read timeout, never retried); `UriRequestBody` for multipart; `LongCallInterceptor` gives 300 s to operations the spec index marks long (`decideToolCalls`, `uploadChatAttachment`).
- Generated: `ConversationsApi` (`listConversations`, `startConversation`, `getConversation(id, before)`, `deleteConversation`, `decideToolCalls`, `rateMessage`, `getCoachStats`), `MemoriesApi` (8), `DecisionsApi` (6), and the DTOs `ReplyRequestDto(text, mediaId, begin)`, `ReplyTokenEventDto`, `ReplyExercisesEventDto`, `ApprovalDto(messageId, calls: List<ApprovalCallDto(name, summary, watch)>)`, `ReplyStatusEventDto`, `ReplyErrorEventDto`, `ReplyDoneEventDto(messageId?)`, `ConversationDetailDto`, `ChatAttachmentDto`.
- Hand-written (excluded from generation): `replyInConversation` (`POST /conversations/{id}/reply`, body `ReplyRequestDto`), `resumeConversation` (`POST /conversations/{id}/resume`, no body; 409 when nothing is owed), `uploadChatAttachment` (multipart field `file`, up to 8 MB, 201 `ChatAttachment`; 413 too large). Bodies use the generated DTOs: never a hand-added field.
- Events: `token {text}`, `exercises {slugs}`, `approval Approval`, `status {line}` (ignored), `error {message}`, `done {messageId?}` always last. Refusals before the stream (409, 422 ended reflection, 429 quota) are JSON errors.
- `getConversation`: the newest page, oldest first; `nextBefore` for older pages; `pendingApproval` and `awaitingResume` describe the end of the thread on any page.
- `ChatAttachment.kind` is an open string: anything but `image` is a file. `ConversationSummary.kind` is `chat` or `reflection`.
- Any coach tool not marked read-only (`IsReadOnly`, `north-client internal/coach/confirm.go:244`), for example `log_water` (`internal/agent/logging.go:47`), stops the turn for approval. The backend's OpenAI-compatible adapter accumulates streamed `tool_calls` deltas by index (`internal/ai/openaicompat/client.go:200`).
- Routes exist: `Route.CoachThread(conversationId)` (full screen, tab bar hidden), `AppDestination.Conversation(id)`, `AppDestination.AskCoach(draft)` → `ScreenAsk.CoachDraft`, `AppDestination.Decision(id)` → More section `decisions`, `AppDestination.Exercise(slug)` → `Sheet.Exercise` (drawn by Lane B; until then the sheet's placeholder).

## Fixed interfaces

```kotlin
// :feature:coach:domain
enum class ConversationKind { Chat, Reflection }
data class ConversationSummary(val id: String, val title: String, val kind: ConversationKind, val ended: Boolean, val updatedAt: Instant)
enum class Role { User, Coach }
data class Attachment(val mediaId: String, val isImage: Boolean, val mimeType: String, val name: String)
data class ChatMessage(val id: String, val role: Role, val text: String, val attachments: List<Attachment>,
    val exercises: List<String>, val helpful: Boolean?, val createdAt: Instant)
data class ApprovalCall(val name: String, val summary: String)
data class ToolApproval(val messageId: String, val calls: List<ApprovalCall>)
data class ConversationDetail(val conversation: ConversationSummary, val messages: List<ChatMessage>,
    val nextBefore: String?, val pendingApproval: ToolApproval?, val awaitingResume: Boolean)
sealed interface CoachEvent {
    data class Token(val text: String) : CoachEvent
    data class Exercises(val slugs: List<String>) : CoachEvent
    data class Approval(val approval: ToolApproval) : CoachEvent
    data class Failed(val message: String) : CoachEvent
    data class Done(val messageId: String?) : CoachEvent
}
interface CoachRepository {
    val conversations: Flow<List<ConversationSummary>?>          // cached list, null before the first answer
    suspend fun refreshConversations(): Outcome<Unit>
    suspend fun start(kind: ConversationKind): Outcome<ConversationSummary>
    suspend fun conversation(id: String, before: String? = null): Outcome<ConversationDetail>
    suspend fun delete(id: String): Outcome<Unit>
    fun reply(id: String, text: String, mediaId: String?): Flow<CoachEvent>   // fails with CoachStreamException(AppError)
    fun resume(id: String): Flow<CoachEvent>
    suspend fun decide(id: String, messageId: String, approve: Boolean): Outcome<Unit>
    suspend fun rate(id: String, messageId: String, helpful: Boolean?): Outcome<ChatMessage>
    suspend fun upload(id: String, file: PickedFile): Outcome<Attachment>
}
data class PickedFile(val uri: String, val name: String, val mimeType: String, val size: Long)
object ReplyRecovery { const val POLL_MS = 2_000L; const val ATTEMPTS = 30; val IN_FLIGHT_WINDOW: Duration = 10.minutes
    fun replyInFlight(detail: ConversationDetail, now: Instant): Boolean
    fun stillOwed(detail: ConversationDetail, waitingOnTools: Boolean): Boolean
    fun isInterruption(error: AppError, stoppedByPerson: Boolean): Boolean }
const val MAX_ATTACHMENT_BYTES = 8L * 1024 * 1024
class CoachStreamException(val error: AppError, cause: Throwable? = null) : Exception(cause)   // a reply or resume flow's failure
enum class AttachmentError { TooLarge, Unavailable, Unreadable, Refused }   // over 8 MB; 404/405 ("Attachments aren't available yet."); picker could not read; server refused (422/413)

// :feature:coach:ui, thread
sealed interface ThreadPhase { data object Loading : ThreadPhase; data object Ready : ThreadPhase; data object Replying : ThreadPhase; data class Failed(val error: AppError) : ThreadPhase }
data class DisplayMessage(val id: String, val role: Role, val text: String, val exercises: List<String> = emptyList(),
    val attachments: List<Attachment> = emptyList(), val helpful: Boolean? = null, val streaming: Boolean = false, val stored: Boolean = true)
data class ThreadUiState(val title: String, val phase: ThreadPhase, val messages: List<DisplayMessage>, val pendingApproval: ToolApproval?,
    val deciding: Boolean, val replyError: String?, val replyNote: Boolean, val ended: Boolean, val awaitingReply: Boolean,
    val attachment: Attachment?, val uploadingName: String?, val attachmentError: AttachmentError?, val composer: String)
```

## Global Constraints

- Everything in `CLAUDE.md` and `docs/feature-template.md`; ui never reaches data, `:core:api`, `:core:network` or `:core:session`.
- Copy is iOS's through `tools/convert_strings.py`; Android-only copy in `tools/strings-android.json` in en, es, pt-PT, pt-BR. No em dashes (iOS's "reply will appear here when it's ready — pull to refresh" keeps the converter's replacement).
- Every write (`start`, `delete`, `decide`, `rate`, `upload`, memories, decisions) runs through `AccountWrites` and emits its `DataScope`; an approved `decide` and the end of a reply after it emit the scopes the tools touch (`DataScope.All` when unknown, as iOS's `dataChanged()`).
- A reply stream is never retried; a person's Stop cancels it and is never recovered.
- New code follows `CLAUDE.md` literally (owner has not ruled on the two open questions): composables below screen level hold no state; nothing new on `@ApplicationScope`.
- Tests never use a real API key; device flows run against `maestro/stub-ai.py`.

## Review Focus

1. A reply cut by the app going to the background (Android freezes cached apps within seconds): shown as the coach still working, then collected on return, never as a failure. Test in Task 2: `a reply cut in the background is collected on return`.
2. Allow tapped twice while a new plan is written (minutes): one `decideToolCalls`; a 409 or a cut connection waits for the tools and resumes. Task 2: `allowing while the tools run is not an error`.
3. Sign-out mid-reply: the stream stops and nothing of the old account's thread reaches the next account (ViewModel under the tab stack is dropped at sign-out; the list cache is cleared by its `SignOutCleaner`). Task 1: `a list answer landing after sign-out is dropped`.
4. Process death mid-reply: reopening the thread waits for the reply (`replyInFlight`, last word the person's and under 10 minutes old). Task 2: `opening a conversation with a reply on its way waits for it`.
5. An attachment over 8 MB, of a type the server refuses, or on a server without the route (404/405): an inline reason under the composer, never a failed screen. Task 3 screenshot `thread_attachment_error` and Task 2 test `an upload refused as not found says attachments are not available yet`.

---

### Task 0: Scripted AI stub and seeds

**Files:** Modify `maestro/stub-ai.py`, `maestro/new-account.py`, `maestro/README.md`.

- [ ] **Step 1:** `stub-ai.py` picks a script from the last user message (lower case), keeping today's note for everything else (`daily-loop` must not change):
  - contains `water`: stream a `tool_calls` delta for `log_water` (arguments from `internal/agent/logging.go:47`, e.g. 250 ml) in two fragments, `finish_reason: tool_calls`. When the request already holds a `tool` message, stream "Logged 250 ml of water." instead.
  - contains `squat`: stream "Try goblet squats." in three token chunks; the backend sends `exercises` for slugs it recognises (check the pinned code for how slugs are chosen; if the model must name them, include the slug format it expects).
  - contains `slow`: stream one chunk, sleep 20 s, then the rest (for Stop and backgrounding).
  - contains `fail`: answer 500 (the backend's `error` event).
- [ ] **Step 2:** `new-account.py`: `--declined` (answer Decline to AI data sharing), `--conversation` (one chat with two messages through the API, read back), `--reflection` (a reflection conversation), `--memories` (one proposed, one pinned memory via `MemoriesApi` routes), `--decision` (one decision). Each read back via GET, as the others.
- [ ] **Step 3:** Verify against the local backend: `curl` a reply for each keyword through `/conversations/{id}/reply` and see `token`, `approval`, the 20 s stall and `error`. Note the results in the README.
- [ ] **Step 4:** Commit, push, open the draft PR (base `feat/phase-3-lane-f-onboarding`).

### Task 1: Coach domain and data

**Files:** `feature/coach/domain/...` (models above, `CoachRepository`, `ReplyRecovery`), `feature/coach/data/...` (`CoachRepositoryImpl`, `CoachEventDecoder`, `CoachStreams` building the reply/resume `Request` from `@ApiBaseUrl`, upload, mappers, Hilt module, `SignOutCleaner` for the list cache), tests beside them.

**Interfaces:** Produces `CoachRepository`, `CoachEvent`, `ReplyRecovery`, `CoachStreamException(error: AppError)`.

- [ ] **Step 1: Tests first** (`CoachEventDecoderTest`, `CoachRepositoryImplTest` on MockWebServer with goldens where the contract has them):
  - `each event decodes by its name, status is skipped, an unknown event is skipped, done ends the flow`
  - `a reply posts ReplyRequestDto with text and mediaId, Accept text/event-stream, and is never retried`
  - `a 422 before the stream fails with FieldValidation, a 429 with RateLimited`
  - `resume posts no body; a 409 fails with Conflict`
  - `upload sends multipart field file with the file's name and type; 413 is TooLarge`
  - `the list is cached: stored list shows before the network answers`
  - `a list answer landing after sign-out is dropped` (AccountSnapshots)
  - `ReplyRecovery`: port `replyInFlight` / `stillOwed` cases from `CoachRecoveryTests` (old unanswered question not waited on; pending approval waits only on tools).
- [ ] **Step 2:** Run, see them fail; implement; run, see them pass.
- [ ] **Step 3:** Commit, push, CI.

### Task 2: Thread ViewModel (port `ConversationStore`)

**Files:** `feature/coach/ui/.../thread/ThreadViewModel.kt`, `ThreadEvent.kt`, `ThreadUiState.kt`; test `ThreadViewModelTest.kt`.

**Interfaces:** Consumes Task 1. `ThreadEvent`: `Send`, `ComposerChanged(text)`, `Stop`, `Decide(approve)`, `Rate(messageId, helpful)`, `Attach(PickedFile)`, `AttachFailed(reason)`, `RemoveAttachment`, `Refresh`, `Foreground`, `LoadOlder`. Effect: `DataChanged`.

- [ ] **Step 1: Port the iOS tests by name** (`CoachRecoveryTests` all 11, the thread cases of `CoachTests`), with a fake repository and a test clock, as plain tests (CLAUDE.md trap on `stateIn`): `an interrupted reply is collected from the server`, `a reply cut in the background is collected on return`, `a system-cancelled reply is collected`, `a reply still not there after a while says so gently` (30 attempts at 2 s, then `replyNote`), `pulling to refresh after giving up shows the reply`, `an interrupted reply that awaits resume is resumed`, `an interrupted allow waits for the tools then resumes`, `allowing while the tools run is not an error`, `opening a conversation with a reply on its way waits for it`, `an old unanswered question is not waited on`, `a reply stopped by the person is not recovered`, `a reply streams into one message that becomes the stored one`, `a turn that stops to ask leaves no empty bubble`, plus `an upload refused as not found says attachments are not available yet`, `a file over 8 MB is refused before upload`, `tapping the current rating clears it; a failed rating restores it`.
- [ ] **Step 2:** Implement as iOS does: the reply collects on `viewModelScope`; `Foreground` (from `LifecycleResumeEffect`) runs `recoverIfNeeded`, and polling stops while in the background (`Lifecycle` state, injected for tests). Rotation keeps the ViewModel and the stream.
- [ ] **Step 3:** Run, pass. Commit, push, CI.

### Task 3: Thread screen

**Files:** `feature/coach/ui/.../thread/ThreadScreen.kt`, `MessageBubble.kt`, `ApprovalCard.kt`, `Composer.kt`, `AttachmentChip.kt`, `ExerciseCards.kt`; `core/ui/.../InlineMarkdown.kt` (owner gate 1); `EntryInstaller` registration of `Route.CoachThread`; screenshot test; strings.

- [ ] **Step 1:** Port `ConversationView.swift`, `ChatAttachmentViews.swift`, `ExerciseViews.swift` (cards call `Navigator.open(AppDestination.Exercise(slug))`; no exercise sheet here). Composer: text, attach (Photo Picker `PickVisualMedia` for photos; `OpenDocument` with the MIME types for pdf, docx, xlsx, csv, txt, json), send, Stop while replying. Approval card (`ConversationView.swift:297`): "Your coach wants to", each call's summary, Not Now and Allow (a spinner labelled "Allowing" while `deciding`; both disabled then). Thumbs on stored coach messages. Ended reflection: composer replaced by iOS's ended note. Pull to refresh. Older page on scroll to top.
- [ ] **Step 2:** `InlineMarkdownTest` from `MarkdownAndMemoryTests` inline cases.
- [ ] **Step 3:** Screenshots (light, dark, 2.0, pt-PT): `thread_streaming`, `thread_approval`, `thread_attachment_error`, `thread_ended`, `thread_failed`, `thread_note`.
- [ ] **Step 4:** Gate, commit, push, CI, Fable review of Tasks 1-3, fix.

### Task 4: Coach tab

**Files:** `feature/coach/ui/.../list/CoachScreen.kt`, `CoachViewModel.kt`, `CoachHeader.kt` (ring: idle, listening, working, celebrating, from `CoachHeader.swift` and `CoachActivity.swift`), `AiOffView.kt`; tab root through `EntryInstaller.roots`; tests and screenshots.

- [ ] **Step 1:** Tests: `the list shows stored conversations first`, `swipe delete removes at once and deletes on the server`, `New and Reflect start a conversation and open it`, `a CoachDraft ask opens a new conversation with the draft in the composer, unsent`, `declined consent shows AI is off and nothing loads`.
- [ ] **Step 2:** Implement from `CoachScreen.swift`. Mark the header with `Modifier.tourAnchor(TourStep.Coach)` (Lane F leftover). Read how iOS uses onboarding's `threadId` (`K/.../Onboarding/Wizard/WizardModel.swift`) and mirror it (Lane F leftover).
- [ ] **Step 3:** Screenshots: `coach_list`, `coach_empty`, `coach_loading`, `coach_failed`, `coach_ai_off`. Commit, push, CI.

### Task 5: Coach orb and quick coach (typed)

**Files:** `feature/coach/ui/.../quick/CoachOrb.kt`, `QuickCoachOverlay.kt`, `QuickCoachViewModel.kt` (port `QuickCoachSession.swift`, typed input only); Today's slot for the orb; tests.

- [ ] **Step 1:** Port the non-voice cases of `QuickCoachTests` (reply card grows, approval inside the card, "Open in chat" opens `AppDestination.Conversation`, a failed reply says so).
- [ ] **Step 2:** Orb on Today: tap opens Coach; hold opens the overlay with a text field (dictation is Phase 4). Hidden while the guided tour runs (Lane F leftover, `K/.../TodayScreen.swift:59`) and when consent is declined.
- [ ] **Step 3:** Screenshots `quick_coach_reply`, `quick_coach_approval`. Commit, push, CI.

### Task 6: Memories

**Files:** `feature/coach/ui/.../memories/*`, data additions; More section registration (`EntryInstaller.sections`); tests, screenshots.

- [ ] **Step 1:** From `MemoriesScreen.swift`: proposals to keep or discard; pinned, normal and excluded groups; edit; forget (destructive); add. Tests per action on the ViewModel; screenshots for each state.
- [ ] **Step 2:** Commit, push, CI.

### Task 7: Decisions

**Files:** `feature/coach/ui/.../decisions/*`, data additions; section `decisions` and `Route.Decision(id)`; tests, screenshots.

- [ ] **Step 1:** From `DecisionsScreen.swift`: list, new decision sheet, outcome "Did it hold?", a single decision opened by link (`AppDestination.Decision`), calibration. Tests and screenshots.
- [ ] **Step 2:** Commit, push, CI, Fable review of Tasks 4-7, fix.

### Task 8: Flows, parity, docs

- [ ] **Step 1:** Maestro flows (stub keywords from Task 0): `coach-chat` (send, tokens appear, Stop on `slow`, exercise card opens the sheet, thumbs), `coach-approval` (`water`: Allow logs water and the reply follows; a second account: Not Now), `coach-attach` (a photo and a txt; the 8 MB refusal via a seeded large file in Downloads), `ask-coach` (Today's "Ask the coach" opens a draft, unsent), `ai-off` (`--declined`: Coach shows AI is off, no orb), `memories`, `decisions`. Every existing flow still passes. All on `debug` and `minified`.
- [ ] **Step 2:** Tick the rows the flows prove; leave with reasons: "Header ring states" and "Ended reflection thread" (`S`), "Reply interrupted by backgrounding is recovered" (`D`: note the emulator run), the Phase 4 voice rows.
- [ ] **Step 3:** `docs/feature-specs/coach.md` "Where Android differs" (no foreground service; typed quick coach until Phase 4; markdown subset), `CLAUDE.md` if a rule changed, lanes plan Lane A marked.
- [ ] **Step 4:** Commit, push, CI, Fable review of the whole lane, fix.

## Not done in this lane

Dictation and spoken replies (Phase 4). The exercise sheet itself (Lane B). Coach style and tone settings (Lane D). Hiding the tab bar on other full-screen flows (each owner lane).

## Done when

- Every Lane A row in `docs/parity-checklist.md` is ticked or left open with a reason; every flow passes on `debug` and `minified`.
- `./gradlew check` and CI are green; each Fable review's findings are fixed.
