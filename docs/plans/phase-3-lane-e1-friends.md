# Phase 3, Lane E1: Friends, the leaderboard and profiles

> First of five pull requests of Lane E, on branch `feat/phase-3-lane-e1-friends`. iOS files:
> `docs/feature-specs/friends.md`. Module: `:feature:friends` (empty until now).
> E2 awards (coins, monthly challenge, celebration, the awards of a profile and of the feed), E3 finding people (contacts,
> phone number, Facebook), E4 crews and the challenge board, E5 crew chat.

**Goal:** see what friends share and cheer them, invite and follow people, choose what followers see, compare on the
leaderboard, and open anybody's profile and workouts.

## What the server does (read at the pinned SHA)

- Following is open: `POST /follows` takes effect at once. A handle nobody has and one that blocked you are the same 404.
- `POST /invites/{code}/redeem` makes both follow each other, now for an account that was already here too. It is safe to
  repeat. `redeemed: false` (already connected, your own link, a code that leads nowhere) is not an error.
- `PUT /social/handle` trims, lower-cases and drops a leading `@`; an empty one clears it. The answer is what was kept.
- `Sharing`: `xp` and `awards` are optional on the wire. A save that leaves one out keeps it; a server that never sent it
  refuses it. So each is sent only when it was read.
- `GET /feed` is a page of the newest moments. `kind` is an open string. Kudos on your own moment is a 422.
- A profile leaves out what is not shared; `shares` missing means nothing is. The caller's own shows everything.
- `GET /profiles/{handle}/workouts` gives twenty and `before` while there may be more; `shared: false` with no items when
  training is kept private. A card in a list has two exercises; the workout by itself has them all.
- A block answers 404 for the profile, both ways.

## Decisions

- **Nothing here is cached on disk:** it is what other people chose to share, and may stop sharing. iOS keeps nothing.
- **A waiting invite is redeemed by one `PendingInvite`**, from Friends (the link leads there) and after sign-in (the app
  may have been killed since the link was tapped), one at a time. The code stays on disk until the server has answered for good (a refusal that would not change drops it), or the person
  signs out while it is being sent, so
  a dropped connection or a killed app does not lose it, and only that code is then removed. `PendingLinks.take()` gave
  the invite and the crew code together, which would have thrown the crew's away: it becomes one read per kind and a
  removal of what was used. `SessionLifecycle` builds it, and asks again each time the app comes forward.
- **Kudos show at once** and end on the last tap, as in the Daily Post. That logic (`settle`, `KudosTaps`) and the button move to
  `:core:common` and `:core:ui` and both features use them.
- **A sharing switch saves as it flips.** Flips are sent in order, and a refusal puts the switch back with the reason.
- **Unfollow and Remove** are the swipe and a menu row; Block and Unblock are menu rows, so nobody is blocked by a swipe
  that slipped. TalkBack has them as actions. None asks first, as on iOS.
- **Every write emits `DataScope.Social`** except kudos, so the leaderboard and a profile under Friends reload.
- **A workout opens with the card it was tapped from**, as iOS: the repository remembers the last cards it has shown, in
  memory, until sign-out. A route carries only ids and names.
- Badge and monthly moments of the feed show their title and what it took; the coins come with E2, and so does the Awards
  section of a profile. "Your Phone Number", "Find Friends from Contacts" and "Facebook Friends" come with E3.

## Tasks

- [x] **1. Domain and data:** overview, handle, follows, blocks, invites, sharing, feed, kudos, XP and boards, profiles,
  their workouts. The iOS tests ported: profile states, XP words, boards, workout cards. Request tests pin the sharing
  body with and without `xp`.
- [x] **2. Shared kudos** (`:core:common`, `:core:ui`), the Daily Post moved onto it with its goldens unchanged.
- [x] **3. `PendingLinks` by kind, `PendingInvite`,** and its run after sign-in.
- [x] **4. Friends:** profile and leaderboard rows, Recent, Invite, Your Handle, What Followers See, Follow Somebody,
  Following, Followers, Blocked.
- [x] **5. Leaderboard:** level card, this week's XP by kind, four boards, sharing from a board.
- [x] **6. Profile, their workouts, a workout.**
- [x] **7. Flow `friends`** with its seeds (a friend with a workout and a goal, a third account's invite link), docs, gate,
  review.
