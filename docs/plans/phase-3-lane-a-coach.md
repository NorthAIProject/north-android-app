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
- [x] **Step 3:** Commit, push, CI.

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
- [x] **Step 2:** Implement as iOS does: the reply collects on the store's scope (since the lane review, a child of `@AccountScope` that Back ends unless a reply or an approval is under way); `Foreground` (from `LifecycleStartEffect`) first cuts a stream that has been silent for `IDLE_AT_FOREGROUND_MS` (as an interruption, owing a reply), then runs `recoverIfNeeded`; polling stops while in the background (`Background` event). Rotation keeps the ViewModel and the stream.
- [x] **Step 3:** Run, pass. Commit, push, CI.

Built (2026-12-13): 36 tests. State is `onStart { open or refresh }.stateIn(WhileSubscribed(5 s))` (CLAUDE.md): the first subscriber loads, a later one refreshes. A refresh answer is dropped once a reply has started. A failed load over the stored page clears its approval. The idle cut needs the stream silent for 15 s *and* 15 s away (`Background` to `Foreground`), so a rotation or a picker during a quiet tool round does not cut it. Fable review of Tasks 1-2 (2026-12-13), fixed: a refresh answer asked before a reply, decision or recovery is dropped (generation count), a stream closed without `done` is collected, a Stop is never reported as a failure, signing out ends a recovery without the note, 413 is `TooLarge`, a pull clears the note only past its guard, one post-reply fetch at a time; core `isInterruption` no longer counts a refused or unroutable connection (iOS `cannotConnectToHost`), and keeps an unresolvable host (Android's offline, iOS `notConnectedToInternet`); the stub joins a photo turn's text parts and gives each tool call its own id. 41 tests. Accepted: the idle cut can still cut a healthy stream whose model goes quiet 15 s while the app is away 15 s unfrozen (the server sends no heartbeat); recovery then collects it, or after 60 s gives the note and a pull shows it. A removed upload is ignored, not cancelled (it runs on `AccountWrites`), so the server keeps an orphan file. An offline send (an unresolvable host counts as interrupted, as iOS counts `notConnectedToInternet`) shows the coach as working for 60 s, then the note; if a fetch succeeds meanwhile, the unsent message leaves the thread without an error (iOS does the same; device flows reach `10.0.2.2` by IP and do not show it). The conversations prune can drop the cache row of a thread started while the list was in flight (cache only). Not covered: a Decide in flight while the app was frozen keeps its spinner until the long call's timeout (300 s); iOS has the same, and Task 2b's grace keeps the call alive. The `ui` module's buildHealth is ignored in the root `build.gradle.kts` until the screen uses what `khepri.feature.ui` adds; remove that with Task 3. Not yet carried: `onReplyProgress` (voice, Phase 4).

### Task 2b: Background grace (iOS `BackgroundActivity`)

**Checked before building (2026-12-13).** Play Console's App content asks an Android 14+ app to declare each foreground service type it uses, with a description, the user impact and a demo video (Play Console Help 13392821); whether `shortService` is on that list was not confirmed, so the owner's release list says: check in Play Console. The ~3 min window starts at `startForeground`, with no documented restart, so a grace that times out stays ended until the next work starts one while the app is in the foreground. Advisor's build points: call `startForeground` first in every `onStartCommand` and let the service stop itself at zero holders (otherwise start-then-stop crashes); a refused start is an exception meaning no grace; `onTimeout` stops at once; wrap flows without changing context (data test through the real wrapper); never request `POST_NOTIFICATIONS`; while a grace was held through the absence, `Foreground` skips the idle cut (the process was not frozen); `ManifestTest` and `verifyReleaseManifest` updated deliberately; prove on khepri37 with `fail` several times and `slow` + Home > 15 s (the reply arrives by stream, not poll).

**Files:** `core/common/.../BackgroundGrace.kt` (interface), `app/.../background/ReplyGraceService.kt` (a `shortService` foreground service), manifest (`FOREGROUND_SERVICE`, the service with `foregroundServiceType="shortService"`), the notification channel and copy in `tools/strings-android.json`; `CoachRepositoryImpl` wraps reply, resume, decide and upload; tests.

**Interfaces:** `interface BackgroundGrace { suspend fun <T> run(name: String, work: suspend () -> T): T }`, a no-op below API 34.

- [x] **Step 1:** Port `BackgroundActivityTests` by name with a fake service starter: `a finished request ends its grace once`, `a failed request ends its grace once`, `a cancelled request ends its grace once`, `expiry ends the grace and the request does not end it again` (`onTimeout` of a short service, about 3 min), `no grace granted means nothing to end` (below 34, or start refused).
- [x] **Step 2:** Implement: while any graced work runs, the service is started (it holds a quiet ongoing notification, "Your coach is replying"); it stops when the last work ends. The service starts only while the app is in the foreground (Android forbids a later start), so a grace begins with the work, not at backgrounding. Record in the coach spec's "Where Android differs": the notification, and nothing below API 34 (short services start there; recovery collects).
- [x] **Step 3:** Gate, commit, push, CI.

Built (2026-12-13): `BackgroundGrace` + `GraceKeeper` in `:core:common` (holders counted before the start; `heldSince(since)` tells `Foreground` the process ran on, so the idle cut is skipped), `GraceService` + `ServiceGraceStarter` in `:app` (goes foreground first in every `onStartCommand`, stops itself at zero holders via `stopSelfResult(lastStart)`, `onTimeout` both overloads expire it, a refused start is no grace), channel "Coach replies" at `IMPORTANCE_LOW` (a minimum-importance channel under a foreground service makes the system show its own louder notice), the coach tab icon, no `POST_NOTIFICATIONS` request. `CoachRepositoryImpl` wraps reply, resume, decide and upload. The keeper marks the hold before the start and undoes only its own mark on a refusal; the holder is released in `finally`. Tests: 7 keeper (iOS names, held through an absence, a refused start leaves an earlier grace), 4 Robolectric service (foreground then stops at zero holders; stays while held; timeout expires and stops; below 34 no start), 1 data (each long call holds and lets go), 1 thread (a grace held through the absence leaves the stream to finish), 1 manifest (private short service). Accepted: after Allow and leaving, decide's grace ends when it answers; the resume then starts from the background, is likely refused, and that reply arrives by recovery. **Device proof waits for Task 3's screen** (nothing can send before it): on khepri37, `fail` several times in a row (no start-then-stop crash), `slow` + Home > 15 s (the reply arrives by the stream; the notification shows only while it runs). Owner's release list: check in Play Console whether the short service needs a foreground-service declaration.


### Task 3: Thread screen

Expanded 2026-12-13 from `ConversationView.swift` (read in full), `CoachHeader.swift`, `CoachActivity.swift`, `ChatComposer.swift`, `ChatAttachmentViews.swift`, `ExerciseViews.swift`, `ImportSourcePicker.swift`. The header moves here from Task 4: the thread draws it first, and Task 4 reuses it.

**Files:** `feature/coach/ui/.../header/CoachActivity.kt` (pure: `CoachMood { Idle, Listening, Working, Celebrating }`, `CoachActivity(mood, status: CoachStatus)`, `resolve(...)` with iOS's precedence, `flash(from, to, replyFailed, awaitingApproval, stopped)`), `header/CoachHeader.kt` (mark in a 110 dp circle with the ring: working = arc turning every 1.4 s, a static full ring under reduced motion; listening = faint full ring; celebrating = full ring and one 1.06 pop; leading circle button, "New chat" pill with a New Conversation / New Reflection menu; pill with "Khepri" and the status, a heading, `coach-header` tag); `thread/ThreadScreen.kt`, `MessageRow.kt` (user bubble on the right under its attachment chips, a message may be only a file; coach text through `InlineMarkdown`, the typing dots while empty and streaming, exercise cards, thumbs on stored replies with a selection haptic), `ApprovalCard.kt`, `ThreadComposer.kt` (attach, a 1-6 line field `composer` tag, Send, Stop while replying; no dictation, Phase 4), `PendingAttachmentBar.kt` + `AttachmentChip.kt`, `AttachSheet.kt` ("Attach to your message", "A photo, or a PDF, Word, Excel (.xlsx), CSV, text or JSON file. Up to 8 MB.", Photo through `PickVisualMedia(ImageOnly)`, File through `OpenDocument` with the MIME types of pdf, docx, xlsx, csv, tsv, txt, md, json; the picked `Uri` read for name and size through `OpenableColumns`, unreadable is `AttachFailed`), `ExerciseCard.kt`, previews for each; `core/ui/.../InlineMarkdown.kt`; `CoachEntries` registering `Route.CoachThread` as a full-screen entry (no tab bar, as iOS); strings; screenshot tests. Remove the `:feature:coach:ui` buildHealth exclusion.

**Screen behaviour (as iOS):** messages in a lazy column anchored at the bottom, scrolled to the end when the last message's text or the approval changes; pull to refresh; overlays: a spinner while loading with nothing shown, "Could not open this conversation" with the error's text and Try Again when failed, "Ask anything" / "Try “How do I do a push-up?”" when ready and empty; under the messages: the approval card, "Still thinking…" while owed, the gentle note, the reply error (`Said` text or the AppError's); the ended note "This reflection has ended." in place of the composer; `LifecycleStartEffect` sends `Foreground`/`Background`; the header's "is done" flash lasts 1.2 s, held in the screen (UI-only state at screen level). The header's New chat goes back to the list with a New ask (Task 4 opens it); until then it does nothing beyond `Navigator.close`.

**Scope cuts (recorded in the spec's "Where Android differs"):** the exercise card shows the movement's name from its slug and a generic figure, and opens `AppDestination.Exercise(slug)`; its drawn animation and muscle line come with Lane B's exercise renderer (iOS `ExerciseArtView`, `Muscles.summary`). The store-review prompt after a good reply needs Play's in-app review library: a new dependency, so it waits for the owner. Dictation is Phase 4.

**Settled with the advisor before the screen (2026-12-13):**
- A later subscriber does nothing; only the first opens the thread (`Foreground` recovers). A refresh on return would drop an unsent question or a stopped partial reply, and iOS only recovers there.
- The "is done" flash comes from the ViewModel as `ThreadEffect.ReplyDone`, sent when a reply ends by itself (no Stop, no error, no approval asked); the screen times its 1.2 s.
- Photos go up as iOS sends them (`ImportFile.jpeg`): decoded, the longest side at most 2400 px, JPEG at quality 0.85, named `photo.jpg` (an image picked as a file keeps its base name). So an image is never refused locally for its original size. The picker hands over a `Uri`; a `PickedFiles` port in the domain (data: `ContentResolver` on the IO dispatcher) reads its name and size and prepares a photo into the cache, so no resolver call runs on the main thread. Unreadable is `AttachFailed`.
- The exercise card's name and muscle line load through the ViewModel (`ExercisesApi.getExercise`, not cached on disk; iOS `Muscles.summary`: primary, then "· also" secondary, else "Full body"), once per slug; only the drawn animation waits for Lane B.
- The composer binds as sign-in does: `KhepriTextField`-style value plus `ComposerChanged`.

**Split:** 3a the ViewModel and data groundwork above (tests: `a failed send stays when the screen comes back`, `only a reply that finishes by itself earns done`, `each exercise in a reply is looked up once`, `a photo goes up as a JPEG no longer than 2400 px`, `a file the picker cannot read says so`); 3b the header (`CoachActivityTest`); 3c the screen.

**3a built (2026-12-13):** `ExerciseCatalog` (domain) + `RemoteExerciseCatalog` (data, its own class: the repository stays under detekt's function limit), `PickedFiles` + `ContentPickedFiles` (`ImageDecoder` in software memory, so EXIF rotation and HEIC are handled and the bitmap can be compressed; cursor columns by name; one prepared photo in `cacheDir/coach-photos`, deleted by `UploadAttachment` when the upload ends, by the next pick, and at sign-out as a `SignOutCleaner` (its folder resolved lazily on IO: `cacheDir` at graph build tripped StrictMode at launch, caught by `RootContentTest`); `file://` read directly), `ThreadEvent.Attach(uri, photo)` with `preparing` counting as uploading (no Send while a photo is prepared), `ThreadEffect.ReplyDone`, `ThreadUiState.exercises` (`Found` / `Plain`; absent while looking up), only the first subscriber opens. Tests: 6 picked-file (Robolectric native graphics: 4000x3000 goes up 2400x1800 `photo.jpg`; small kept; document kept; unreadable null; release only its own; sign-out empties), 1 catalog, 1 prepared photo through the real multipart body, 7 thread. Mutation-checked: each `earnsDone` clause, the lookup dedupe, the read's Unreadable branch, preparing, release, the 2400 cap, the photo name, release scope, the cleaner, the first-subscriber guard; a Stop guard on `ReplyDone` was dropped as dead (a Stop never reaches `done`).

**Carried into 3b/3c and the device proof:**
- `Foreground` / `Background` come from the thread entry's own lifecycle (`LocalLifecycleOwner` of the nav entry), not the process's, so returning from another in-app screen recovers too.
- `ReplyDone` is buffered: decide in 3b whether one sent while `inBackground` is dropped (iOS shows the flash only on screen).
- Device proof: a real portrait camera photo (HEIC, EXIF-rotated) picked on khepri37; pull the prepared file from `cache/coach-photos` and check orientation and 2400 px.

**3b built (2026-12-13):** `header/CoachActivity.kt` (`resolve` with iOS's precedence, on `ThreadPhase`, and on `ThreadUiState` with the screen's `done`; no `flash()`: the ViewModel's `ReplyDone` decides, and is not sent while the thread is off screen, so a reply that ends behind another screen never flashes on return), `header/CoachHeader.kt` (`HeaderLeading.Conversations` / `Back`; Material's back arrow, not iOS's chevron; "New chat": tap = conversation, long press menu or a TalkBack custom action = reflection; the pill is capped at the 104 dp beside the mark and shrinks, then ellipsizes at font scale 2.0, where iOS's would run under the mark; the name and status read as one heading). Tests: `CoachActivityTest` 3 (iOS's, the store case on the real ViewModel), `CoachHeaderScreenshotTest` 3 (`header_working`, `header_needs_ok` light/dark/2x/pt-PT; the heading; back, tap, menu and action), `a reply that ends off screen earns no done`.

**3c built (2026-12-13):** `thread/ThreadScreen.kt` (`ThreadScreen` holds the 1.2 s flash, the attach sheet and both pickers, and sends `Foreground`/`Background` from the entry's `LifecycleStartEffect`; `ThreadContent` is stateless), `MessageRow.kt` (with the thumbs, the typing dots and `StillThinkingRow`), `ApprovalCard.kt`, `ThreadComposer.kt`, `AttachmentViews.kt` (`AttachmentChip` + `PendingAttachmentBar` in one file, as iOS `ChatAttachmentViews.swift`), `AttachSheet.kt` + `AttachSource.kt`, `ExerciseCardRow.kt`; `core/ui/InlineMarkdown.kt`; `navigation/CoachEntries.kt` (`Route.CoachThread`; Back and, until Task 4, New chat close the thread; an exercise opens `AppDestination.Exercise`, a placeholder until Lane B draws `Sheet.Exercise`); 16 Material vector icons. The list is reversed, so it stays pinned to the newest row as a reply grows or text reflows (iOS `defaultScrollAnchor(.bottom)`); a new row or an approval scrolls back there. The buildHealth exclusion is gone. Tests: `InlineMarkdownTest` 6 (iOS has none for inline; Foundation's rules: flanking delimiters, `_` only at word edges, links without spaces, escapes, unclosed marks plain), `ThreadScreenScreenshotTest` 8 (goldens `thread_content` light/dark/2x/pt-PT, `thread_loading`, `thread_empty`, `thread_failed`, `thread_ended`, `thread_streaming`, `thread_approval`, `thread_note`, `thread_attachment_error`, `thread_attach_choices`; Send/Stop, Send disabled without words or a file and while one is on its way, Allow/Not Now and their wait, thumbs, paperclip, remove, the sheet's two choices).

**Fable review of Tasks 2b–3 (cb3a34b..37dcf4a), fixed:** rows added under the newest message (reply error, gentle note, "Still thinking…") scroll into view; a failed load or pull over a shown page draws "Offline, showing 9:05" / "Not updated, showing …" above the composer (`ThreadStaleness`; `stalenessTime` moved to `:core:ui`); pull to refresh spins while it waits (`refreshing`), its indicator drawn under the header; the header listens while the composer has focus (iOS `composing`); a cached approval stays disabled until the thread loads; `ContentPickedFiles` keeps a pixel on a sliver's short side, treats a provider's `IllegalArgumentException`/`UnsupportedOperationException` as unreadable, names a photo without asking its provider, and deletes only photos left over an hour (a newer one may be another pick still uploading); a photo removed while it is prepared, or too large, is let go at once; the New chat menu's open state is hoisted to the screen; the attach sheet hides through `hideFully()`; `GraceService` tests both `onTimeout` overloads. Carried to the khepri37 proof: the refused-`startForeground` branch (stopSelf after `ForegroundServiceStartNotAllowedException`) must not crash. The spec's "Where Android differs" section is Task 8's.

**Owner questions added:** Take Photo (iOS offers the camera) needs `androidx.core`'s `FileProvider`: a new dependency. The store-review prompt needs Play's in-app review library: a new dependency. Until then the attach sheet offers Photo Library and Files.

- [x] **Step 1:** `CoachActivityTest` from `CoachTests`: `each state has its mood and status`, `a reply being written outranks everything else`, `only a reply that finishes by itself earns done`, `the store drives the header from thinking to writing`. `InlineMarkdownTest` from `MarkdownAndMemoryTests` inline cases (emphasis, strong, code, links, line breaks kept, block syntax left as text, malformed falls back to plain).
- [x] **Step 2:** Implement the files above. Compose UI tests for what screenshots cannot show: Send clears the field and Stop shows while replying; Allow and Not Now are disabled while deciding; a thumb tapped twice clears; the attach sheet's two choices.
- [x] **Step 3:** Screenshots (light, dark, font scale 2.0, pt-PT): `thread_loading`, `thread_streaming`, `thread_approval`, `thread_attachment_error`, `thread_ended`, `thread_failed`, `thread_note`, `thread_empty`; header moods `header_working`, `header_needs_ok`.
- [x] **Step 4:** Gate, commit, push, CI; device proof of Task 2b on khepri37 (see 2b); Fable review of Tasks 2b-3, fix.

**Device proof (2026-12-13, khepri37, debug, `maestro/flows/coach-chat.yaml`):**

- `:app` did not depend on `:feature:coach:ui`, so the tab showed the placeholder and no thread could open, with every test green. Fixed; `HiltGraphTest` now fails when a feature module in `settings.gradle.kts` is missing from the app.
- Coming back after the app had been away showed "Offline" on a working network: Android closes a background app's sockets, and the one retry of a GET took the next dead connection from the pool. `RetryInterceptor` now drops idle connections before it retries. Every screen had this.
- `fail` three times in a row: no start-then-stop crash. `slow` and Home: the stream ran its 20 s to the end with the app away, and the reply was there on return.
- Send and leave at once, four times: each short service was allowed, started and stopped; same process, no crash.
- A 4032 x 3024 HEIC turned by its EXIF orientation, through the system picker: stored upright at 1800 x 2400 as JPEG with no EXIF, and the temporary file gone.
- Not forced: the branch where Android refuses `startForeground`. The emulator image has no root to start the service from the background.

**Tasks 4 to 7 are outlines. Before starting each, expand it in this file from the Swift it names (read in full), with test names and states, and have the advisor check the expansion.**

### Task 4: Coach tab

**Files:** `feature/coach/ui/.../list/CoachScreen.kt`, `CoachViewModel.kt`, `AiOffView.kt` (the header comes from Task 3); tab root through `EntryInstaller.roots`; tests and screenshots.

- [x] **Step 1:** Tests: `the list shows stored conversations first`, `swipe delete removes at once and deletes on the server`, `New and Reflect start a conversation and open it`, `a CoachDraft ask opens a new conversation with the draft in the composer, unsent`, `declined consent shows AI is off and nothing loads`.
- [x] **Step 2:** Implement from `CoachScreen.swift`. Mark the header with `Modifier.tourAnchor(TourStep.Coach)` (Lane F leftover). Read how iOS uses onboarding's `threadId` (`K/.../Onboarding/Wizard/WizardModel.swift`) and mirror it (Lane F leftover).
- [x] **Step 3:** Screenshots: `coach_list`, `coach_empty`, `coach_loading`, `coach_failed`, `coach_ai_off`. Commit, push, CI.

**Built 2026-12-13.** Decisions:

- **Consent across features:** `AiSharing.declined` in `:core:common`, bound by `feature:auth:data`. Declined: nothing loads, New chat is gone from the header, and an "ask the coach" draft starts nothing. Allowing it loads the list. Task 5's orb uses the same interface.
- **Draft hand-off:** `AppDestination.Conversation(id, draft)` raises `ScreenAsk.ThreadDraft`, which the thread's entry takes once into its composer. No singleton holds drafts.
- **New chat**, from the list or a thread, starts one conversation however often that screen's button is tapped and opens it in place of an open thread. While it starts, the header says "is catching up". A row opened meanwhile wins: the new conversation stays in the list and does not open later. An "ask the coach" that comes during a start gives that conversation its draft. A failed start shows the "Coach unavailable" dialog.
- **Delete** hides the row at once and offers Undo. Material deletes on a short flick, where iOS needs a full swipe or a second tap, so the server is told only when the snackbar goes, another row is deleted or the screen is left. Undo is Android's own. iOS swallows a failed delete; here the row comes back with the reason.
- **Failures** follow the template, not iOS's alert: nothing stored shows the error with Try Again, a stored list shows how old it is.
- **Tab tapped again** scrolls to the top and reloads.
- **Onboarding's `threadId`:** iOS never reads it. Nothing to mirror.
- **Open:** "Review AI Data Sharing" opens `AppDestination.Settings`, a placeholder until Lane D ports AI data sharing. Until then an account that declined cannot allow it again on Android.
- **Known limits:** New chat in a thread followed by Back before the answer leaves an empty conversation in the list, as the start outlives the screen. A `ScreenAsk` is kept in memory, so a draft still waiting for its conversation is lost if Android kills the app.

### Task 5: Coach orb and quick coach (typed)

Expanded 2026-12-13 from `QuickCoachSession.swift`, `QuickCoachOverlay.swift`, `CoachOrb.swift`, `TodayScreen.swift:45-72` and `MainTabView.swift:39-47`. Speech (hold to listen, let go to send, read aloud, mute, the microphone primer) is Phase 4; nothing on screen promises it before then.

**5a: one conversation engine, two hosts** (iOS `ConversationStore`)

- Move the body of `ThreadViewModel` to `thread/ConversationStore.kt`: `@AssistedInject ConversationStore(@Assisted id: String, @Assisted scope: CoroutineScope, ...use cases, grace, clock)` with `state: StateFlow<ThreadUiState>`, `effects`, `onEvent(ThreadEvent)` and `open()`. New chat moves with it, so its effects keep one channel; the quick coach never sends that event.
- `ThreadViewModel` keeps the saved composer text, opens the store for its first subscriber, and delegates. `ThreadViewModelTest` and `ThreadRecoveryTest` pass unchanged: that is the proof the move changed nothing.

**5b: the visit** `quick/QuickCoachViewModel.kt`

- `QuickCoachUiState(open, draft, conversationId, thread: ThreadUiState?, submitting, notice: AppError?)`, with `canSend` as iOS (words, not submitting, and no thread yet, or a failed one, or one that takes a message). Events: `Open`, `DraftChanged`, `Send`, `Stop`, `Decide`, `Rate`, `Foreground`, `Background`, `Close`. Effect: `OpenInChat(id)`.
- Each visit has its own child scope and at most one store. The conversation is made by the first Send, so opening and closing leaves nothing behind. Send waits until the new thread is loaded; a failed start or load keeps the words and says why; a second Send while the first starts does nothing. Close cancels the visit's scope, except that a decision being answered goes on to the end of its reply, as iOS: the server writes that reply only when asked to resume.
- The visit also closes when `SignedInState.account` changes. It is kept in memory only: after process death the conversation is in the Coach tab, and unsent words are gone, as on iOS.
- Tests (`QuickCoachTests`, typed cases): `a follow-up stays in the same chat`, `closing without sending makes no chat`, `a new visit is a new chat`, `a failed start keeps the words, and the next send goes`, `a second send while the first is starting sends once`, `an approval is answered from the overlay`, `Open in chat closes the overlay and opens that conversation`, `closing during a start opens and sends nothing`, `another account finds it closed`, `a decision goes on after Close, and everything reloads` (`DecideApproval` and `ResumeReply` emit on the bus; Today never stops under the overlay, so the bus is all that reloads it).

**5c: where it is drawn** (`:core:navigation`, since Today never sees the coach)

- `EntryInstaller.floats: Map<AppTab, @Composable () -> Unit>`: drawn by `TabHost` over that tab's root, bottom end, 16 dp in; a pushed screen has none. One per tab, checked as `roots` is. `TabHost` draws it over the root's content, outside `NavDisplay`, so it lives under the same ViewModel owner as the shell, the activity's: the orb and the overlay share one `QuickCoachViewModel`. `FloatClearance = 88.dp` is the room Today leaves under its last card (iOS `orbClearance`).
- `EntryInstaller.Shell(place: Route, content: @Composable () -> Unit)`, by default just `content()`. `MainTabs` nests every installer's shell around the `Scaffold`, inside `GuidedTourHost`, so the quick coach covers the tab bar and the tour covers the quick coach. `place` is the selected tab's top route that is not a sheet: when it changes (a link, a push tapped), the overlay closes. An exercise card opens its sheet over the overlay, as iOS.
- The overlay is in the tabs' own tree, not a dialog: in Phase 4 the finger that opened it is still on the orb. While it is open, TalkBack and the keyboard do not reach what is under it (share `TourOverlay`'s modifiers), a tap on the scrim or Back closes it, and it stays above the keyboard.

**5d: the orb and the card**

- `quick/CoachOrb.kt`: 60 dp, the mark untinted on a card-coloured circle with the ring. `combinedClickable`: tap opens `AppDestination.Tab(AppTab.Coach)`; a long press (the system's own delay and haptic, where iOS uses 350 ms) opens the overlay. Its long-press label is "Ask your coach", which TalkBack offers as an action. Tag `coach-orb`. Hidden while the tour runs and when consent is declined; shown while the answer is not known yet, as iOS.
- "Hold to ask" beside it until the first hold. The flag is per device, as iOS `quickCoach.hasHeld`; it shares the tour's `device` DataStore behind an interface in `:core:common`.
- `quick/QuickCoachOverlay.kt`: header (mark with its ring, name, status; Open in chat once there is a conversation; Close), then the thread's own rows up to 60% of the height, or "Ask about your training, meals or recovery.", then the field ("Ask your coach", focused on open) with Send or Stop and no attachment button. `MessageField` and the send button are shared with `ThreadComposer`. Reduced motion fades instead of sliding.
- Screenshots: `coach_orb`, `coach_orb_hint`, `quick_coach_empty`, `quick_coach_reply`, `quick_coach_approval`, `quick_coach_notice`, in light, dark, 2.0 and pt-PT; plus Today with the orb at the end of its scroll. The clearance changes Today's goldens: a pixel diff confirms only the bottom moved.
- Tests in `:app` through the real `MainTabs`, since a stand-in host hid the missing `:app` dependency in Task 4: tap opens Coach, hold opens the overlay with the field focused, Back closes it before `TabHost`'s handler and after the tour's, Allow reloads Today, a tab change closes it, no orb on a pushed screen, none while the tour runs, none when declined.

**5e: device proof.** Maestro `quick-coach.yaml`: tap the orb, back to Today, hold it, ask `squat`, see the card, ask again, Open in chat, the same messages are there; then `water`, Allow, and Today's water tile has moved under the overlay. On the emulator by hand: the keyboard with a long reply, and the orb over the last card at font scale 2.0.

- [x] **Step 1:** 5a, existing tests unchanged.
- [x] **Step 2:** 5b, test first.
- [x] **Step 3:** 5c and 5d, tests and screenshots.
- [x] **Step 4:** 5e, gate, commit, push, CI, review. Device proof done on `debug` (2026-12-13), also asked at font scale 2.0 with the keyboard up; `minified` in Task 8 (2026-12-16).

As built:

- The `EntryInstaller` hooks are `floats` (per tab root, beside the tab's stack) and `shell` (around the whole signed-in app, one at most), so the orb and the overlay share the activity's `QuickCoachViewModel`.
- The overlay closes when `NavigationState.place` changes. The ViewModel keeps the last place, so a rotation is not a move; a sheet (the exercise card's) is not one either.
- The tab bar's labels broke mid-word at font scale 2.0 (seen on the device): they are one line now, and grow to 1.3 at most.
- Open in chat is no effect: the host closes the overlay and opens the conversation itself.
- Fable review (2026-12-16) fixes: a visit runs on `@AccountScope` (an approval answered before Close goes on after the activity is gone, and stops at sign-out); a closed visit waits for a cut reply's recovery and still hears foreground and background; words emptied while the chat is made send nothing; the status line is a polite live region; an approval taps like iOS's warning; `TabHost` stacks the float itself; a sheet no feature draws yet (the exercise card until Lane B) opens as a placeholder sheet above the overlay, not under it.
- Known limit: focus does not go back to the orb when the overlay closes.

### Task 6: Memories

**Files:** `feature/coach/ui/.../memories/*`, data additions; More section registration (`EntryInstaller.sections`); tests, screenshots.

- [x] **Step 1:** Port `pinnedIsAlwaysAndExcludedIsNever` (MarkdownAndMemoryTests:129). From `MemoriesScreen.swift`: proposals to keep or discard; two sections as iOS, Waiting for You and Remembered, each row marked Always used or Not used; edit; forget (destructive); add. Tests per action on the ViewModel; screenshots for each state.
- [x] **Step 2:** Commit, push, CI.

As built (2026-12-16):

- iOS's context menu is a touch-and-hold `DropdownMenu` (Use: When Relevant, Always, Never; Edit; Forget), offered to TalkBack as custom actions. A swipe towards the start forgets too, as the conversation list does.
- Forget hides the row at once with an Undo snackbar; the server hears of it when the snackbar goes by itself, a second Forget settles the first, and leaving the screen commits it. iOS confirms with a dialog instead; Undo is the Android way.
- The form is a state-driven sheet whose words and kind survive process death; the server's field message shows under the field. A category the server no longer lists stays offered for the memory that has it.
- A change to a memory gone elsewhere (404) reloads with nothing said. No change announces on the bus: no other screen shows memories.
- Device flow `maestro/flows/memories.yaml` (seed `--consented --memories`).
- A sheet route no feature draws yet opens as a placeholder sheet (see Task 5's review fixes).

### Task 7: Decisions

**Files:** `feature/coach/ui/.../decisions/*`, data additions; section `decisions` and `Route.Decision(id)`; tests, screenshots.

- [x] **Step 1:** From `DecisionsScreen.swift`: list, new decision sheet, outcome "Did it hold?", a single decision opened by link (`AppDestination.Decision`), calibration. Tests and screenshots.

As built (2026-12-16):

- iOS edits a decision in a sheet over the list; here it opens on its own screen (`Route.Decision`), the same one a link opens, as a pushed detail is Android's way. New Decision stays a sheet, as iOS.
- An edit sends `held` back as it is: the server clears it when the field is absent. A `held` this build does not know reads as Not yet, so saving such a decision clears it.
- A save or delete announces `DataScope.Decisions`, so the list (and Today, which reloads on every scope) hears of a save made on the decision's screen.
- iOS deletes on a swipe at once; here the row hides with Undo and the server hears of it when the snackbar goes or the screen is left, as memories.
- The calibration line shows from the first decision looked back on, as iOS.
- Device flow `maestro/flows/decisions.yaml` (seed `--consented --decision`).
- Fable review of b35962b..272e74a (2026-12-16), fixed:
  - The memories error line clears on a good load; a failed action no longer reloads it away.
  - A save that lands after its form was closed only touches that form; its error goes to the screen's line.
  - Live regions on the error lines, selected state and role on the Use menu, no row actions while busy, pane titles and headings on both form sheets.
  - A field error for a field the form does not show is said below the fields.
  - The held picker shrinks its labels, with goldens at 2x and pt-PT.
  - Compose tests for Undo, the snackbar timing out, and leaving the screen.
- Left, with reasons:
  - A forget or delete waiting on Undo is dropped when sign-out resets the stacks: the account's writes stop then anyway.
  - Rotation commits a pending forget early, so Undo ends there.
  - Process death in the middle of a save restores the words with Save offered again. If the first save had landed, a second Save creates a duplicate, which can be deleted. Dropping the words instead would lose them whenever the save had not landed.
  - The row menu and the kind picker hold their own open state (UI-only).
- A decision opened by link is covered by `NavPlannerTest` and the ViewModel tests, not by a flow (the seed's id is not known to the flow).
- [x] **Step 2:** Commit, push, CI, Fable review of Tasks 4-7, fix.

### Task 8: Flows, parity, docs

- [x] **Step 1:** Maestro flows (stub keywords from Task 0): `coach-chat` (send, tokens appear, Stop on `slow`, exercise card opens the sheet, thumbs), `coach-approval` (`water`: Allow logs water and the reply follows; a second account: Not Now), `coach-attach` (a photo and a txt; the 8 MB refusal via a seeded large file in Downloads), `ask-coach` (Today's "Ask the coach" opens a draft, unsent), `ai-off` (`--declined`: Coach shows AI is off, no orb), `memories` and `decisions` (opened by `khepri://memories` / `khepri://decisions` until Lane D's More list). Every existing flow still passes. All on `debug` and `minified`.
- [x] **Step 2:** Tick the rows the flows prove; leave with reasons: "Header ring states" and "Ended reflection thread" (`S`), "Reply interrupted by backgrounding is recovered" (`D`: note the emulator run), the Phase 4 voice rows.
- [x] **Step 3:** `docs/feature-specs/coach.md` "Where Android differs" (no foreground service; typed quick coach until Phase 4; markdown subset), `CLAUDE.md` if a rule changed, lanes plan Lane A marked.

As built (2026-12-16):

  - Every flow passes on `debug` and `minified`, one variant installed at a time (with both, a `khepri://` link opens Android's chooser).
  - `coach-approval` starts a new chat: the onboarding conversation never gets its first reply from the local stub. It covers Allow and Not Now in one account.
  - `coach-attach` pushes its files to the emulator and has MediaStore index them first (`maestro/run.sh`); the 9 MB file is made on the device. Attachments are stored in a local SeaweedFS (`maestro/README.md`).
  - `memories` covers all seven actions; the seed has two proposals, so one is kept and one discarded.
  - Swipe-to-delete needs the row dragged past half its width (as iOS's full swipe). Flows swipe from the right edge, and wait for a row that Undo slides back in; a swipe from the row's middle depends on its speed and failed on a slow emulator. `my-day` goes back to the top before looking for the fast card.
  - No `ask-coach` flow: "Ask the coach about this" sits on the Daily Post, which Lane D draws.
  - Markdown is not a difference: iOS renders inline Markdown only, and so does Android. The background is: Android keeps a reply going with a short foreground service on API 34+.
- [x] **Step 4:** Commit, push, CI, Fable review of the whole lane, fix.

Lane review fixes (2026-12-16, PR after #5):

  - A thread's store, like a quick coach visit's, works on a child of `@AccountScope`. Leaving it (Back, Close, the tabs' owner gone) ends that scope at once unless something the server needs is under way: a reply being sent or written, an approval being answered, or tools whose reply the server waits to be asked for. That goes on unseen (`ConversationStore.leave`), as iOS's unstructured tasks do, stops at sign-out, and fetches the stored page at the end so the next open paints the exchange. Before, Allow then Back left the reply unasked until the thread was opened again, and Send then Back could drop the message.
  - The quick coach's Close stops a reply being written first, as iOS's `close()` calls `store?.stop()`; only an approval being answered, and the reply it leads to, goes on.
  - A store nobody shows does not pause its poll on `Background`, so a 409 or a cut that came while the app was away is still collected and the kept scope ends; it still records when the app left, so a closed quick coach visit's healthy wait is not taken for a frozen one on return.
  - An approval's answer outlasting an absence of 15 s or more (with no grace held) is raced: the server is asked, and the call on a socket that may be dead goes on beside it. Whichever answers first is used; once the server has answered, the call is dropped. A poll paused by the background or given up on (iOS's 30 × 2 s) leaves the call going, to `decideToolCalls`' 300 s read timeout, which counts as a cut and is collected. iOS has no such cut.
  - A resume answered 409 (being written by another asker, or not owed) is collected, not shown as a failure; a send answered 409 (a reflection that has ended) still fails.
  - The quick coach's open-in-full is disabled while an approval is being answered: the server reports it unanswered until its tools finish.
  - `GraceService` stops on a start that arrives after every grace has ended.
  - Left: a decision whose `held` this build does not know would be cleared by an edit. Unreachable while the server adds no response enum value, which CLAUDE.md forbids.
  - Left, as iOS (`ConversationView` makes a store per open): reopening a thread while the store left behind is still answering an approval shows Allow / Not Now again; a second tap is answered 409 and collected.
  - Left: a resume answered 409 whose conversation ends with a coach line before the tool call is taken as answered at once, and the reply shows on the next refresh. iOS shows that 409 as a failure.


## Not done in this lane

Dictation and spoken replies (Phase 4). The exercise sheet itself (Lane B). Coach style and tone settings (Lane D). Hiding the tab bar on other full-screen flows (each owner lane). The More list that opens Memories and Decisions (Lane D).

## Done when

- Every Lane A row in `docs/parity-checklist.md` is ticked or left open with a reason; every flow passes on `debug` and `minified`.
- `./gradlew check` and CI are green; each Fable review's findings are fixed.
