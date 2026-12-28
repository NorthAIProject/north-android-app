# Feature spec: friends

> Modules `:feature:friends:domain`, `:data`, `:ui`. Template: `docs/design.md` section 6.3. `K/` = `north-ios-app/khepri/`.
> Read the Swift files listed below before porting; they are the specification.

## What to build


- **Friends:** your profile and leaderboard (four boards, XP and level); feed with kudos, workout cards and awards; invite link (share); handle editor; phone number with a texted code (only if the server says `phone.configured`); "What Followers See" toggles; follow by handle; find contacts (emails and phone numbers hashed with SHA-256 on the phone, only hashes sent: `ContactMatching.swift`); Facebook friends (only if `facebook.configured`); Following, Followers, Blocked with swipe actions.
- **Profiles:** profile, their workouts, their awards, workout detail.
- **Awards:** awards screen, detail sheet, monthly challenge card, unlock celebration (full-screen, pages through new badges, coin flip, "View on Profile"). Coins are drawn on Canvas from `medals.json`.
- **API:** social get, handle, feed, sharing, invites redeem, follows, followers, blocks, friends match, phone verification, Facebook, profiles (3), awards + unseen + seen, kudos, leaderboard.
- **Tests to port:** contact matching, phone numbers, medals.


## Built

Friends, the leaderboard, profiles, their workouts and invite links (Lane E1). Awards: the screen, the sheet, the monthly
challenge, somebody else's, coins in the feed and on profiles, the card on Progress and the celebration (Lane E2).
Contacts, the phone number and Facebook come with E3.

## Where it differs from iOS

- An invite code stays on the device until the server has answered for good. iOS drops it before asking, so a lost
  connection loses it. Signing out while it is being sent drops it, so it cannot connect the next account.
- The reason a handle was refused is shown ("Somebody already has that handle."); iOS shows only that it was.
- Somebody unfollowed, removed or blocked moves at once, before the page is read again.
- A sharing switch shows as it flips and goes back if the server refuses it.
- Kudos show at once and end on the last tap.
- Block is in a row's menu, not in its swipe, so nobody is blocked by a swipe that slipped.
- What was typed in Your Handle and Follow Somebody survives a reload and the app being stopped by the system.
- A person's level on the leaderboard is beside their handle, where it leaves room for the name.
- Awards are read again after any write, since any can earn a badge, and somebody's are read by handle, so the page says
  what they share now. iOS keeps the list it opened with.
- A feed moment's coins are side by side under it, each 48 dp to tap. iOS overlaps them beside its title.
- The awards card on Progress keeps what it shows when a reload fails; iOS empties it.
- A celebration can come up over a sheet a screen holds in its own state (a new decision, a memory being edited); what was
  typed stays under it.
- View on Profile waits 2 s at most for the handle, then opens the awards screen.

## iOS source files

| File | Lines |
|---|---|
| `K/khepri/Features/Awards/AwardCoin.swift` | 20 |
| `K/khepri/Features/Awards/AwardDetailSheet.swift` | 51 |
| `K/khepri/Features/Awards/AwardsCard.swift` | 79 |
| `K/khepri/Features/Awards/AwardsCenter.swift` | 81 |
| `K/khepri/Features/Awards/AwardsModel.swift` | 49 |
| `K/khepri/Features/Awards/AwardsScreen.swift` | 116 |
| `K/khepri/Features/Awards/AwardsService.swift` | 30 |
| `K/khepri/Features/Awards/MonthlyChallengeCard.swift` | 37 |
| `K/khepri/Features/Awards/ProfileAwardsScreen.swift` | 25 |
| `K/khepri/Features/Awards/UnlockCelebrationView.swift` | 132 |
| `K/khepri/Features/Friends/ContactMatching.swift` | 119 |
| `K/khepri/Features/Friends/FacebookFriendsScreen.swift` | 155 |
| `K/khepri/Features/Friends/FindContactsScreen.swift` | 186 |
| `K/khepri/Features/Friends/FriendsScreen.swift` | 441 |
| `K/khepri/Features/Friends/FriendsService.swift` | 174 |
| `K/khepri/Features/Friends/LeaderboardScreen.swift` | 210 |
| `K/khepri/Features/Friends/LeaderboardService.swift` | 167 |
| `K/khepri/Features/Friends/PhoneNumbers.swift` | 116 |
| `K/khepri/Features/Friends/PhoneNumberScreen.swift` | 181 |
| `K/khepri/Features/Profile/ProfileLinks.swift` | 29 |
| `K/khepri/Features/Profile/ProfileModel.swift` | 85 |
| `K/khepri/Features/Profile/ProfileScreen.swift` | 184 |
| `K/khepri/Features/Profile/ProfileService.swift` | 37 |
| `K/khepri/Features/Profile/ProfileWorkoutsScreen.swift` | 95 |
| `K/khepri/Features/Profile/WorkoutCardFormat.swift` | 72 |
| `K/khepri/Features/Profile/WorkoutCardView.swift` | 78 |
| `K/khepri/Features/Profile/WorkoutDetailScreen.swift` | 69 |

## Done when

- Every screen above exists with loading, content, empty and failed states.
- The iOS tests named above are ported (see `docs/ios-test-inventory.md`).
- Screenshots recorded: light/dark, font scale 1.0 and 2.0, en and pt-PT.
- A Maestro flow covers the main path.
- The rows for this module in `docs/parity-checklist.md` are ticked.
- Strings exist in en, es, pt-PT, pt-BR.
