# Phase 3, Lane E5: Crew chat, its live stream and the unread badges

> Last of the pull requests of Lane E but E3 (finding people), on branch `feat/crew-chat`. iOS files: everything in
> `khepri/Features/Crews/Chat/`. Spec: `docs/feature-specs/crews.md`. Module: `:feature:crews`, after
> `phase-3-lane-e4-crews.md`.

**Goal:** a crew opens on its chat: read a channel, write, reply, react, edit, pin, report, block, mute; new messages
appear while it is open; and the More tab, the Crews row and each crew show what you have not read.

**Not here:** push for crew messages, replying from a notification, and keeping the open channel's notifications quiet
(Phase 4, blocked by B1). Making, renaming and deleting channels: iOS has no screen for it either.

## What the server does (read at the pinned SHA)

- Live events carry ids, never content, and nothing is replayed. The first frame is a `: ping` comment, then one every
  20 s. Your own `removed` ends the stream.
- `GET .../messages` without a cursor is the newest 50, oldest first, and `hasMore` speaks of older ones. With `after`,
  `hasMore` is never set, so a full page of 50 may not be the last.
- The same `clientId` from the same author is the same message, so a send is safe to repeat.
- A first post is a 403 with `terms_required`; a suspended author's is a 403 with `suspended`.
- 20 sends a minute; over that, a 422 on `body`. A body is 1 to 4000 characters, counted as code points.
- What a reader may not see (hidden, reported by them, blocked either way) is a 404, and is left out of every page.
- An owner or admin pins, and deletes anybody's. `reactions` has eight keys; the rest are to be skipped.

## Decisions

- **Two ViewModels on one page.** E4's becomes `CrewBoardViewModel`, for the Challenge half. `CrewSpaceViewModel` holds
  the space, the switch, the open channel and the stream. One `ChannelStore` per open channel, a port of iOS
  `CrewChatStore` with its rules: one fetch after the cursor at a time, a signal during it asks for one more round, and
  a page asked for before a reload is thrown away.
- **Every connection is a reload,** the first too, since nothing is replayed. `SseClient` learns to say that a stream
  opened; the coach's streams see no difference.
- **A dead connection is noticed after 45 s.** The streaming client waits 300 s for a byte, so a connection that died
  without a word would show nothing new for five minutes. The server pings every 20 s: this stream alone waits 45.
- **The stream runs while the page is started,** on either half, and waits 1, 2, 5, then 10 s between tries. A 404 or a
  403 closes the crew.
- **Leaving is not being removed.** The server may tell the stream of your leaving before it answers the request, so
  "You're no longer in this crew" also waits for that answer, on both halves.
- **Read means seen:** the Chat half in front, the app started, and the newest message on screen.
- **The channel knows how far it was read without a gap,** and reads on from there. iOS goes by the newest message it
  shows, so one that crosses yours stays missing until the next connection. A change to a message from before what was
  read stays out, or the messages between would seem not to exist.
- **Somebody blocked anywhere in the app** goes from the open chat at once; the server's stream does not tell.
- **A send outlives the page.** It runs on the account's scope, and what is on its way or failed is kept in memory for
  the account: leaving the page neither cuts it nor loses a failed one. iOS loses it.
- **Offline (Android only):** the list of crews, each opened crew and each opened channel's newest page, cache first on
  `AccountSnapshots`. The list too, or nothing could be reached without a network. A page from disk can be read, not acted
  on, until the server has answered. Nothing hidden comes back from disk: a report, or a block made anywhere in the app,
  drops every stored crew and page; a message of yours deleted drops its crew's pages; and a crew you left, were taken out
  of or no longer find in the list goes whole. An answer asked for before any of these, or before a sign-out, is not
  stored after it. The newest page grows with what is read after it, and follows edits and deletions that are heard of.
- **The unread counts** are an interface in `:core:common`, since the tab bar is in `:app` and More in settings. Asked
  again when the app comes forward, when Crews loads and when a space closes; emptied at sign-out. An older answer never
  overwrites a newer one, and a question waits for what is just being marked as read.
- **No tab bar in a crew.** iOS hides it on the Chat half only. Android hides it by route, and a bar that comes and goes
  with the switch would move the page, so it stays away on both.
- **A long press opens a sheet** with the reactions and what can be done, instead of iOS's context menu. Swiping a
  message right replies; TalkBack has both as actions.

## Tasks

- [x] **1. Data:** space, messages, writes, terms; `SseClient` says it opened; the live stream with its
  reconnects. The contract's goldens are the fixtures.
- [x] **2. `ChannelStore`,** with the iOS store's tests, and the rules of the message menu, mentions and length.
- [x] **3. The page:** the switch, the channel bar, rows, composer, and the rules, report, pins and notification sheets.
- [x] **4. Unread** on the tab, More's row and each crew.
- [x] **5. Offline.**
- [x] **6. Flows:** `crew-chat` (rules before the first post, a second channel, reply, react, edit, pin, report, block,
  mute, badges), a message posted while the channel is open, one posted while the network is off, and the cached page
  offline. The three E4 flows change: a crew now opens on its chat. `debug` and `minified`, Android 17 and 9.
- [x] **7. Docs, parity rows, `check`, review.**
