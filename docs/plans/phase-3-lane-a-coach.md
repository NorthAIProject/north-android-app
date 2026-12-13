# Phase 3, Lane A: Coach Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Coach tab, a streamed conversation with approvals, attachments and reply recovery, the coach orb and quick coach overlay (typed), memories and decisions, at iOS parity.

**Architecture:** `:feature:coach` (domain, data, ui) per `docs/feature-template.md`. The streamed reply is `SseClient` decoded into `CoachEvent`; the thread's ViewModel ports `ConversationStore` and `ReplyRecovery` one to one. Memories and decisions live in the same module as More sections.

**Tech Stack:** Kotlin, Compose, Hilt, Retrofit (generated `ConversationsApi`, `MemoriesApi`, `DecisionsApi`), OkHttp SSE (`SseClient`), Room through `AccountSnapshots`, Maestro.

**Spec:** `docs/feature-specs/coach.md` (and the Swift files it lists, which are the specification), `docs/plans/phase-3-feature-lanes.md` Lane A, `docs/design.md` sections on clients and long calls.

Branch `feat/phase-3-lane-a-coach`, cut from `8b02279` (Lane F head, PR #4 not yet merged); its draft PR targets `feat/phase-3-lane-f-onboarding` and is rebased onto the base branch once PR #4 merges. Lane F owns the shared files until then; this lane changes them only after that merge, or in its own commits that rebase cleanly.

## Owner gates

1. **Markdown in replies.** iOS renders a reply with `AttributedString(markdown:, interpretedSyntax: .inlineOnlyPreservingWhitespace)` (`ConversationView.swift:235`): emphasis, links, code; line breaks kept; no block syntax. No markdown library is in the catalog, so the default needs no approval: an inline-only parser in `:core:ui` (`InlineMarkdown.kt`) building an `AnnotatedString`. A library instead needs the owner's yes. (`MarkdownAndMemoryTests` block cases are report rendering, Lane C.)

No other gate: the background keep-alive is Lane A item 5 of the approved lanes plan ("a short foreground service"), built in Task 2b.

## Facts checked against the code (2026-12-13)

- Already built: `SseClient.events(Request): Flow<SseEvent(name, data)>`, failing with `SseException(AppError)`, on `@StreamingClient` (300 s read timeout, never retried); `UriRequestBody` for multipart; `LongCallInterceptor` gives 300 s to operations the spec index marks long (`decideToolCalls`, `uploadChatAttachment`).
- Generated: `ConversationsApi` (`listConversations`, `startConversation`, `getConversation(id, before)`, `deleteConversation`, `decideToolCalls`, `rateMessage`, `getCoachStats`), `MemoriesApi` (8), `DecisionsApi` (6), and the DTOs `ReplyRequestDto(text, mediaId, begin)`, `ReplyTokenEventDto`, `ReplyExercisesEventDto`, `ApprovalDto(messageId, calls: List<ApprovalCallDto(name, summary, watch)>)`, `ReplyStatusEventDto`, `ReplyErrorEventDto`, `ReplyDoneEventDto(messageId?)`, `ConversationDetailDto`, `ChatAttachmentDto`.
- Hand-written (excluded from generation): `replyInConversation` (`POST /conversations/{id}/reply`, body `ReplyRequestDto`), `resumeConversation` (`POST /conversations/{id}/resume`, no body; 409 when nothing is owed), `uploadChatAttachment` (multipart field `file`, up to 8 MB, 201 `ChatAttachment`; 413 too large). Bodies use the generated DTOs: never a hand-added field.
- Events: `token {text}`, `exercises {slugs}`, `approval Approval`, `status {line}` (ignored), `error {message}`, `done {messageId?}` always last. Refusals before the stream (409, 422 ended reflection, 429 quota) are JSON errors.
- `getConversation`: the newest page, oldest first; `nextBefore` for older pages; `pendingApproval` and `awaitingResume` describe the end of the thread on any page.
- `ChatAttachment.kind` is an open string: anything but `image` is a file. `ConversationSummary.kind` is `chat` or `reflection`.
- Any coach tool not marked read-only (`IsReadOnly`, `north-client internal/coach/confirm.go:244`), for example `log_water` (`internal/agent/logging.go:47`), stops the turn for approval. The backend's OpenAI-compatible adapter accumulates streamed `tool_calls` deltas by index (`internal/ai/openaicompat/client.go:200`).
- iOS never sends `begin` on a reply (no use in `Features/Coach`); `reply()` leaves it null.
- `AppError.Network(interrupted)` is what `SseClient` gives an `IOException` (`interrupted = t.isInterruption()`); `DataScope` has `Day, Training, Nutrition, Social, Goals, Profile` and no `All`.
- iOS opens Memories and Decisions from More (`MoreScreen.swift:199,204`); Android's More list is Lane D, but `khepri://memories` and `khepri://decisions` already parse to their sections (`DeepLinkParser.sections`), which is how flows reach them until then.
- iOS keeps every reply, approval and upload alive in the background with `BackgroundActivity.run` (`Core/Background/BackgroundActivity.swift`, `beginBackgroundTask`), tested by `BackgroundActivityTests` (5 cases). `minSdk` is 28.
- Probed 2026-12-13 (Task 1 review): a reply cut after its first token is stored whole by the server (GET 25 s later has it), so recovery has something to collect. The upload's part type is ignored: a document is taken by its file name's extension alone (`notes` as PDF: 422 "I can read PDF, Word...", field `attachment`, not `file`); a photo by its bytes. The local backend has no S3 credentials, so a stored upload is 500 locally; Task 8 needs a local S3 (SeaweedFS) for an attachment flow.
- Probed 2026-12-13 through the local backend (Task 0): a coach turn reaches the model streamed with 59 tools; titles and notes are unstreamed and offer none. `log_water` takes `amount_ml`; its approval call reads `{"name":"log_water","summary":"Log water\nAmount ml: 250"}`. Exercise cards come from a `get_exercise` call in the turn (`exercises {"slugs":["goblet-squat"]}` after the tokens, with a `status` line first). A provider 500 is a `503` JSON error before any event ("The coach is busy right now..."); a provider stream cut short is stored and ends with `done`, so the `error` event is unit-tested only. Onboarding's `POST /onboarding` itself opens the account's first conversation (its opening message is the onboarding summary).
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
    data object Working : CoachEvent   // a status line: liveness only, nothing shown
    data class Approval(val approval: ToolApproval) : CoachEvent
    data class Failed(val message: String) : CoachEvent
    data class Done(val messageId: String?) : CoachEvent
}
interface CoachRepository {
    val conversations: Flow<Cached<List<ConversationSummary>>?>   // AccountSnapshots key "coach.conversations"
    suspend fun refreshConversations(): Outcome<Unit>
    fun thread(id: String): Flow<Cached<ConversationDetail>?>       // the newest page as last fetched, key "coach.thread.<id>"; written by conversation(id) with before == null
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
    fun isInterruption(error: AppError, stoppedByPerson: Boolean): Boolean   // Network(interrupted = true), or a cancellation the person did not ask for
    const val IDLE_AT_FOREGROUND_MS = 15_000L }   // back in the foreground with no event (status included) for this long: the stream is treated as cut
const val MAX_ATTACHMENT_BYTES = 8L * 1024 * 1024
class CoachStreamException(val error: AppError, cause: Throwable? = null) : Exception(cause)   // a reply or resume flow's failure
// (ui) sealed interface AttachmentProblem { TooLarge; Unavailable; Unreadable; Refused(message: String); Failed(error: AppError) }   // over 8 MB; 404/405 ("Attachments aren't available yet."); picker could not read; server refused (422/413)

// :feature:coach:ui, thread
sealed interface ThreadPhase { data object Loading : ThreadPhase; data object Ready : ThreadPhase; data object Replying : ThreadPhase; data class Failed(val error: AppError) : ThreadPhase }
data class DisplayMessage(val id: String, val role: Role, val text: String, val exercises: List<String> = emptyList(),
    val attachments: List<Attachment> = emptyList(), val helpful: Boolean? = null, val streaming: Boolean = false, val stored: Boolean = true)
data class ThreadUiState(val title: String, val phase: ThreadPhase, val messages: List<DisplayMessage>, val pendingApproval: ToolApproval?,
    val deciding: Boolean, val replyError: String?, val replyNote: Boolean, val ended: Boolean, val awaitingReply: Boolean,
    val attachment: Attachment?, val uploadingName: String?, val attachmentError: AttachmentProblem?, val composer: String)
```

## Global Constraints

- Everything in `CLAUDE.md` and `docs/feature-template.md`; ui never reaches data, `:core:api`, `:core:network` or `:core:session`.
- Copy is iOS's through `tools/convert_strings.py`; Android-only copy in `tools/strings-android.json` in en, es, pt-PT, pt-BR. No em dashes (iOS's "reply will appear here when it's ready — pull to refresh" keeps the converter's replacement).
- Every write (`start`, `delete`, `decide`, `rate`, `upload`, memories, decisions) runs through `AccountWrites`. An approved `decide`, and the end of the reply after it, emit every `DataScope` (`DataScope.entries`): the tools may have touched anything, as iOS's `dataChanged()`.
- A reply stream is never retried; a person's Stop cancels it and is never recovered.
- New code follows `CLAUDE.md` literally (owner has not ruled on the two open questions): composables below screen level hold no state; nothing new on `@ApplicationScope`.
- Tests never use a real API key; device flows run against `maestro/stub-ai.py`.

## Review Focus

1. A reply cut by the app going to the background (Android freezes cached apps within seconds): shown as the coach still working, then collected on return, never as a failure. Test in Task 2: `a reply cut in the background is collected on return`.
2. Allow tapped twice while a new plan is written (minutes): one `decideToolCalls`; a 409 or a cut connection waits for the tools and resumes. Task 2: `allowing while the tools run is not an error`.
3. Sign-out mid-reply: the stream stops and nothing of the old account's thread reaches the next account (ViewModel under the tab stack is dropped at sign-out; the list cache is cleared by its `SignOutCleaner`). Task 1: `a list answer landing after sign-out is dropped`.
4. Process death mid-reply: reopening the thread waits for the reply (`replyInFlight`, last word the person's and under 10 minutes old). Task 2: `opening a conversation with a reply on its way waits for it`.
5. Back in the foreground after Android froze the app mid-reply, with a socket that will not fail for 300 s: the reply is treated as cut and collected, not left spinning. Task 2 test `a stream silent when the app comes back is collected`.
6. An attachment over 8 MB, of a type the server refuses, or on a server without the route (404/405): an inline reason under the composer, never a failed screen. Task 3 screenshot `thread_attachment_error` and Task 2 test `an upload refused as not found says attachments are not available yet`.

---

### Task 0: Scripted AI stub and seeds

**Files:** Modify `maestro/stub-ai.py`, `maestro/new-account.py`, `maestro/README.md`.

- [x] **Step 1: Probe first.** Against the local backend with today's stub, record (curl `/conversations/{id}/reply`) what the backend sends the model for a coach turn (does the request carry `tools`; the system prompt's exercise-slug convention, if any), and what the app receives when the provider answers 500 with a one-provider chain (an `error` event, or a JSON error before the stream). Write the findings into this plan's Facts and adjust Steps 2-3.
- [x] **Step 2:** `stub-ai.py` picks a script from the last user message (lower case); everything else gets today's note (`daily-loop` unchanged):
  - `water`, and only when the request carries `tools`: stream a `tool_calls` delta for `log_water` (arguments per `internal/agent/logging.go:47`) in two fragments, `finish_reason: tool_calls`. When the request holds a `tool` message: if its content starts with the decline notice ("The user declined this."), stream "Okay, I won't log it."; otherwise "Logged 250 ml of water."
  - `slow`: one chunk, a 20 s pause, the rest (Stop, backgrounding).
  - exercise and failure scripts per Step 1's findings.
- [x] **Step 3:** `new-account.py`: `--declined`, `--conversation` (one chat with an exchange), `--reflection`, `--memories` (one proposed, one pinned), `--decision`; each read back via GET.
- [x] **Step 4:** Verify each script end to end with curl through the backend; note it in the README. Commit, push, open the draft PR (base `feat/phase-3-lane-f-onboarding`).

### Task 1: Coach domain and data

**Files:** `feature/coach/domain/...` (models above, `CoachRepository`, `ReplyRecovery`), `feature/coach/data/...` (`CoachRepositoryImpl`, `CoachEventDecoder`, `CoachStreams` building the reply/resume `Request` from `@ApiBaseUrl`, upload, mappers, Hilt module, `SignOutCleaner` for the list cache), tests beside them.

**Interfaces:** Produces `CoachRepository`, `CoachEvent`, `ReplyRecovery`, `CoachStreamException(error: AppError)`.

- [x] **Step 1: Tests first** (`CoachEventDecoderTest`, `CoachRepositoryImplTest` on MockWebServer with goldens where the contract has them):
  - `each event decodes by its name, status is skipped, an unknown event is skipped, done ends the flow`
  - `a reply posts ReplyRequestDto with text and mediaId, Accept text/event-stream, and is never retried`
  - `a 422 before the stream fails with FieldValidation, a 429 with RateLimited`
  - `resume posts no body; a 409 fails with Conflict`
  - `upload sends multipart field file with the file's name and type; 413 is TooLarge`
  - `decodes each frame by name` and `skips events it does not know` (CoachTests:276,282)
  - `a document goes up under its extension's type` (CoachTests:204)
  - `the list is cached: stored list shows before the network answers`
  - `an opened thread's newest page is cached; an older page is not written`
  - `a list or thread answer landing after sign-out is dropped` (AccountSnapshots)
  - `ReplyRecovery`: port `replyInFlight` / `stillOwed` cases from `CoachRecoveryTests` (old unanswered question not waited on; pending approval waits only on tools).
- [x] **Step 2:** Run, see them fail; implement; run, see them pass.
- [ ] **Step 3:** Commit, push, CI.

**Built (2026-12-13), and where it differs from the draft above:**
- Use cases in `:feature:coach:domain` (`usecase/`): reads `ObserveConversations`, `RefreshConversations`, `ObserveThread`, `LoadConversation`; writes through `AccountWrites` `StartConversation`, `DeleteConversation`, `RateMessage`, `UploadAttachment`, `DecideApproval`; streams `ReplyToCoach`, `ResumeReply(id, afterApproval)`. iOS bumps `dataChanges` on an Allow that succeeds, is cut or answers 409, and when the reply after an Allow ends however it ends (`ConversationStore.swift:300,303,353`), so `DecideApproval` and `ResumeReply` emit `DataScope.entries` exactly then; Task 2 passes `afterApproval`.
- There is no `AppError.RateLimited`: a 429 is `Server(429, ...)` and a 413 `Server(413, ...)`. Mapping a failed upload to `AttachmentError` is Task 2's (404/405 to `Unavailable`, 413/422 to `Refused`).
- A file the picker cannot read is caught where it is picked (Task 3 resolves `PickedFile` through the `ContentResolver`); a read failing mid-upload is a network error.
- `uploadType(name, reported)`: the extension first (the server types documents by extension, `media.allowedFileTypes`), then the picker's type, then `application/octet-stream`.
- `delete` refreshes the list after a 204; a list refresh prunes `coach.thread:` rows not in the new list (`Prune` with a key set the fetch fills).
- Tests: `ReplyRecoveryTest` (6), `CoachUseCasesTest` (4), `CoachEventDecoderTest` (5), `CoachRepositoryImplTest` (15). The stream and multipart recipes are now in `docs/feature-template.md`.

### Task 2: Thread ViewModel (port `ConversationStore`)

**Files:** `feature/coach/ui/.../thread/ThreadViewModel.kt`, `ThreadEvent.kt`, `ThreadUiState.kt`; test `ThreadViewModelTest.kt`.

**Interfaces:** Consumes Task 1. `ThreadEvent`: `Send`, `ComposerChanged(text)`, `Stop`, `Decide(approve)`, `Rate(messageId, helpful)`, `Attach(PickedFile)`, `AttachFailed`, `RemoveAttachment`, `Refresh`, `Foreground`, `Background` (from `LifecycleStartEffect`: a permission dialog is not leaving). No `LoadOlder`: iOS's `ConversationStore` loads only the newest page. No `DataChanged` effect: `DecideApproval` and `ResumeReply` emit on the bus. `replyError: ReplyProblem?` (`Said(message)` from an `error` event, `Failed(AppError)`); `attachmentError: AttachmentProblem?` (above; `Refused` carries `fields["file"] ?: fields["attachment"] ?: message`, as iOS `importMessage` shows the server's words).

**The Android-only thread cache, used safely:** `thread(id)` paints the first frame only (first emission, while `Loading`; never collected after, since polling writes it on every fetch). Nothing is decided from the cached page: Allow and the composer stay off (`Loading`) until `conversation()` answers, and `replyInFlight`/`awaitingResume` come from that answer. A failed first load over a cached page is `Ready` with a staleness line, not `Failed`. After a reply ends, the newest page is fetched again (stored for the next open). Idle rule: the last event's time from the injected `Clock`, compared at `Foreground` (no watchdog: a frozen process runs none); `Working` counts as an event. "Removed while uploading" is guarded by a token, not job cancellation (`UploadAttachment` runs through `AccountWrites`).

- [x] **Step 1: Port the iOS tests by name** (`CoachRecoveryTests` all 11, the thread cases of `CoachTests`), with a fake repository and a test clock, as plain tests (CLAUDE.md trap on `stateIn`): `an interrupted reply is collected from the server`, `a reply cut in the background is collected on return`, `a system-cancelled reply is collected`, `a reply still not there after a while says so gently` (30 attempts at 2 s, then `replyNote`), `pulling to refresh after giving up shows the reply`, `an interrupted reply that awaits resume is resumed`, `an interrupted allow waits for the tools then resumes`, `allowing while the tools run is not an error`, `opening a conversation with a reply on its way waits for it`, `an old unanswered question is not waited on`, `a reply stopped by the person is not recovered`, and from `CoachTests`: `a reply streams into one message that becomes the stored one`, `a turn that stops to ask leaves no empty bubble`, `a second tap while allowing sends nothing`, `a failed allow keeps the question to try again`, `a failed reply shows its reason and keeps the question`, `rating the same way twice clears it`, `a message carries the attachment then lets it go`, `a removed attachment is not sent`, `removing a file still uploading drops it`, `a refused file says why and sends nothing`, `an old server without uploads says so instead of not found`, `a file over the limit is not uploaded`. Plus `a stream silent when the app comes back is collected` (Review Focus 5), `a status line keeps the stream alive`, `the thread shows its cached page before the network answers`, `a cached approval cannot be answered before the thread loads`, `a reply that ends stores the newest page again`, `a failed load over a cached page keeps it with a staleness line`.
- [x] **Step 2:** Implement as iOS does: the reply collects on `viewModelScope`; `Foreground` (from `LifecycleStartEffect`) first cuts a stream that has been silent for `IDLE_AT_FOREGROUND_MS` (as an interruption, owing a reply), then runs `recoverIfNeeded`; polling stops while in the background (`Background` event). Rotation keeps the ViewModel and the stream.
- [x] **Step 3:** Run, pass. Commit, push, CI.

Built (2026-12-13): 36 tests. State is `onStart { open or refresh }.stateIn(WhileSubscribed(5 s))` (CLAUDE.md): the first subscriber loads, a later one refreshes. A refresh answer is dropped once a reply has started. A failed load over the stored page clears its approval. The idle cut needs the stream silent for 15 s *and* 15 s away (`Background` to `Foreground`), so a rotation or a picker during a quiet tool round does not cut it. Fable review of Tasks 1-2 (2026-12-13), fixed: a refresh answer asked before a reply, decision or recovery is dropped (generation count), a stream closed without `done` is collected, a Stop is never reported as a failure, signing out ends a recovery without the note, 413 is `TooLarge`, a pull clears the note only past its guard, one post-reply fetch at a time; core `isInterruption` no longer counts a refused or unroutable connection (iOS `cannotConnectToHost`), and keeps an unresolvable host (Android's offline, iOS `notConnectedToInternet`); the stub joins a photo turn's text parts and gives each tool call its own id. 41 tests. Accepted: the idle cut can still cut a healthy stream whose model goes quiet 15 s while the app is away 15 s unfrozen (the server sends no heartbeat); recovery then collects it, or after 60 s gives the note and a pull shows it. A removed upload is ignored, not cancelled (it runs on `AccountWrites`), so the server keeps an orphan file. The conversations prune can drop the cache row of a thread started while the list was in flight (cache only). Not covered: a Decide in flight while the app was frozen keeps its spinner until the long call's timeout (300 s); iOS has the same, and Task 2b's grace keeps the call alive. The `ui` module's buildHealth is ignored in the root `build.gradle.kts` until the screen uses what `khepri.feature.ui` adds; remove that with Task 3. Not yet carried: `onReplyProgress` (voice, Phase 4).

### Task 2b: Background grace (iOS `BackgroundActivity`)

**Files:** `core/common/.../BackgroundGrace.kt` (interface), `app/.../background/ReplyGraceService.kt` (a `shortService` foreground service), manifest (`FOREGROUND_SERVICE`, the service with `foregroundServiceType="shortService"`), the notification channel and copy in `tools/strings-android.json`; `CoachRepositoryImpl` wraps reply, resume, decide and upload; tests.

**Interfaces:** `interface BackgroundGrace { suspend fun <T> run(name: String, work: suspend () -> T): T }`, a no-op below API 34.

- [ ] **Step 1:** Port `BackgroundActivityTests` by name with a fake service starter: `a finished request ends its grace once`, `a failed request ends its grace once`, `a cancelled request ends its grace once`, `expiry ends the grace and the request does not end it again` (`onTimeout` of a short service, about 3 min), `no grace granted means nothing to end` (below 34, or start refused).
- [ ] **Step 2:** Implement: while any graced work runs, the service is started (it holds a quiet ongoing notification, "Your coach is replying"); it stops when the last work ends. The service starts only while the app is in the foreground (Android forbids a later start), so a grace begins with the work, not at backgrounding. Record in the coach spec's "Where Android differs": the notification, and nothing below API 34 (Android does not freeze cached apps by default there).
- [ ] **Step 3:** Gate, commit, push, CI.

### Task 3: Thread screen

**Files:** `feature/coach/ui/.../thread/ThreadScreen.kt`, `MessageBubble.kt`, `ApprovalCard.kt`, `Composer.kt`, `AttachmentChip.kt`, `ExerciseCards.kt`; `core/ui/.../InlineMarkdown.kt` (owner gate 1); `EntryInstaller` registration of `Route.CoachThread`; screenshot test; strings.

- [ ] **Step 1:** Port `ConversationView.swift`, `ChatAttachmentViews.swift`, `ExerciseViews.swift` (cards call `Navigator.open(AppDestination.Exercise(slug))`; no exercise sheet here). Composer: text, attach (Photo Picker `PickVisualMedia` for photos; `OpenDocument` with the MIME types for pdf, docx, xlsx, csv, txt, json), send, Stop while replying. Approval card (`ConversationView.swift:297`): "Your coach wants to", each call's summary, Not Now and Allow (a spinner labelled "Allowing" while `deciding`; both disabled then). Thumbs on stored coach messages. Ended reflection: composer replaced by iOS's ended note. Pull to refresh (no older pages: iOS loads only the newest). Remove the `:feature:coach:ui` buildHealth exclusion from the root `build.gradle.kts`.
- [ ] **Step 2:** `InlineMarkdownTest` from `MarkdownAndMemoryTests` inline cases.
- [ ] **Step 3:** Screenshots (light, dark, 2.0, pt-PT): `thread_streaming`, `thread_approval`, `thread_attachment_error`, `thread_ended`, `thread_failed`, `thread_note`.
- [ ] **Step 4:** Gate, commit, push, CI, Fable review of Tasks 1-3, fix.

**Tasks 4 to 7 are outlines. Before starting each, expand it in this file from the Swift it names (read in full), with test names and states, and have the advisor check the expansion.**

### Task 4: Coach tab

**Files:** `feature/coach/ui/.../list/CoachScreen.kt`, `CoachViewModel.kt`, `CoachHeader.kt` (ring: idle, listening, working, celebrating, from `CoachHeader.swift` and `CoachActivity.swift`), `AiOffView.kt`; tab root through `EntryInstaller.roots`; tests and screenshots.

- [ ] **Step 1:** Tests, with the header's from `CoachTests` (`each state has its mood and status`, `a reply being written outranks everything else`, `only a reply that finishes by itself earns done`, `the store drives the header from thinking to writing`): `the list shows stored conversations first`, `swipe delete removes at once and deletes on the server`, `New and Reflect start a conversation and open it`, `a CoachDraft ask opens a new conversation with the draft in the composer, unsent`, `declined consent shows AI is off and nothing loads`.
- [ ] **Step 2:** Implement from `CoachScreen.swift`. Mark the header with `Modifier.tourAnchor(TourStep.Coach)` (Lane F leftover). Read how iOS uses onboarding's `threadId` (`K/.../Onboarding/Wizard/WizardModel.swift`) and mirror it (Lane F leftover).
- [ ] **Step 3:** Screenshots: `coach_list`, `coach_empty`, `coach_loading`, `coach_failed`, `coach_ai_off`. Commit, push, CI.

### Task 5: Coach orb and quick coach (typed)

**Files:** `feature/coach/ui/.../quick/CoachOrb.kt`, `QuickCoachOverlay.kt`, `QuickCoachViewModel.kt` (port `QuickCoachSession.swift`, typed input only); Today's slot for the orb; tests.

- [ ] **Step 1:** Port the typed cases of `QuickCoachTests`: `a typed question is not read aloud`, `a follow-up stays in the same chat`, `a new visit is a new chat`, `a failed start keeps the words`, `a second send while the first is starting sends once`; plus "Open in chat" opens `AppDestination.Conversation`. The speech cases are Phase 4.
- [ ] **Step 2:** Orb on Today: tap opens Coach; hold opens the overlay with a text field (dictation is Phase 4). Hidden while the guided tour runs (Lane F leftover, `K/.../TodayScreen.swift:59`) and when consent is declined.
- [ ] **Step 3:** Screenshots `quick_coach_reply`, `quick_coach_approval`. Commit, push, CI.

### Task 6: Memories

**Files:** `feature/coach/ui/.../memories/*`, data additions; More section registration (`EntryInstaller.sections`); tests, screenshots.

- [ ] **Step 1:** Port `pinnedIsAlwaysAndExcludedIsNever` (MarkdownAndMemoryTests:129). From `MemoriesScreen.swift`: proposals to keep or discard; pinned, normal and excluded groups; edit; forget (destructive); add. Tests per action on the ViewModel; screenshots for each state.
- [ ] **Step 2:** Commit, push, CI.

### Task 7: Decisions

**Files:** `feature/coach/ui/.../decisions/*`, data additions; section `decisions` and `Route.Decision(id)`; tests, screenshots.

- [ ] **Step 1:** From `DecisionsScreen.swift`: list, new decision sheet, outcome "Did it hold?", a single decision opened by link (`AppDestination.Decision`), calibration. Tests and screenshots.
- [ ] **Step 2:** Commit, push, CI, Fable review of Tasks 4-7, fix.

### Task 8: Flows, parity, docs

- [ ] **Step 1:** Maestro flows (stub keywords from Task 0): `coach-chat` (send, tokens appear, Stop on `slow`, exercise card opens the sheet, thumbs), `coach-approval` (`water`: Allow logs water and the reply follows; a second account: Not Now), `coach-attach` (a photo and a txt; the 8 MB refusal via a seeded large file in Downloads), `ask-coach` (Today's "Ask the coach" opens a draft, unsent), `ai-off` (`--declined`: Coach shows AI is off, no orb), `memories` and `decisions` (opened by `khepri://memories` / `khepri://decisions` until Lane D's More list). Every existing flow still passes. All on `debug` and `minified`.
- [ ] **Step 2:** Tick the rows the flows prove; leave with reasons: "Header ring states" and "Ended reflection thread" (`S`), "Reply interrupted by backgrounding is recovered" (`D`: note the emulator run), the Phase 4 voice rows.
- [ ] **Step 3:** `docs/feature-specs/coach.md` "Where Android differs" (no foreground service; typed quick coach until Phase 4; markdown subset), `CLAUDE.md` if a rule changed, lanes plan Lane A marked.
- [ ] **Step 4:** Commit, push, CI, Fable review of the whole lane, fix.

## Not done in this lane

Dictation and spoken replies (Phase 4). The exercise sheet itself (Lane B). Coach style and tone settings (Lane D). Hiding the tab bar on other full-screen flows (each owner lane). The More list that opens Memories and Decisions (Lane D).

## Done when

- Every Lane A row in `docs/parity-checklist.md` is ticked or left open with a reason; every flow passes on `debug` and `minified`.
- `./gradlew check` and CI are green; each Fable review's findings are fixed.
