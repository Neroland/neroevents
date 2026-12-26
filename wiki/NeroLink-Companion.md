# NeroLink app and notifications

If a server runs the NeroLink bridge and you pair the NeroLink app, NeroEvents shows up in the app. The
app sees what the Event Console shows, plus your own rewards, and can do three small things for you. It
can never start, cancel, skip or change an event.

## What the app shows

- **Schedule** — what is live now, what is coming up and what happened recently, in short lines such as
  *"Meteor Shower on Cindara — Starts in 4 min."*
- **The live board** — the running events and the announced or voting ones, with what to do, how long
  is left, how many players take part, the vote as numbers while it is open, and progress where the
  event has some. A location appears only for events whose location is public, never for a raid or
  invasion target.
- **Stories** — the [stories](Stories.md) running now: the chapter, how the finished ones went, when the next one starts,
  and the beacon's health or the wave while one runs. Never where it is.
- **History** — the last events (50 by default, up to 200), each as one plain sentence with counts and
  totals. Never a location, never a list of players.
- **Your rewards** — only to you: what you earned recently (unless you opted out of reward history),
  what is waiting in your reward crate (as counts), your own vote on an open vote, the events you asked
  to be reminded about and which running events you are taking part in.
- **This wiki**, for reading in the app.

Nobody else's name, id, vote, share or reward is ever shown.

## What the app can do

| Action | When | Notes |
| --- | --- | --- |
| Vote | Only while you are in the game, the server asks for votes and the vote is open | Voting again changes your vote. |
| Claim rewards | Only while you are in the game | Moves your reward crate into your inventory, exactly like `/neroevents claim`. |
| Remind me | Any time, even offline | For an event that has not started yet. Up to 16 events at once; ask again with "off" to cancel. |

Each action has a rate limit, and tapping twice never applies it twice.

## Notifications

Notifications are **off until you turn them on**, in the app. With them on:

- a **"starts soon"** note (two minutes before the start by default) for an event you asked about;
- a note when such an event **starts** or is **called off**;
- a note when an event **ends and you earned something** from it.

A notification contains only the event's name, the place and a timing phrase — for example *"Meteor
Shower on Cindara"* / *"Starts in 2 min."* — and a link that opens that event in the app. It never
contains another player's name, coordinates, how anyone voted or what anyone earned. Progress and vote
changes never send one; open apps simply update.

A switch for a note about **every** server event is not in this build. The app still shows every event
live while it is open.

## For server operators

All keys are in `config/neroevents.properties`; see [Configuration](Configuration.md).

- `linkModuleEnabled=false` keeps NeroEvents out of the app entirely (read at start-up).
- `pushNotificationsEnabled=false` sends no event notification to anyone; open apps still update.
- `linkPushResolvedToContributors` turns the "you earned something" note on or off.
- `linkActionVoteEnabled`, `linkActionClaimEnabled`, `linkActionRemindEnabled` switch each action.
- `linkRemindLeadTicks`, `linkMaxRemindersPerPlayer` and `linkHistoryDefaultLimit` set the reminder lead
  time, the reminder limit and the default history length.

The developer contract (sections, fields, actions and the live topic) is in
[USING-NEROLINK.md](https://github.com/Neroland/neroevents/blob/main/USING-NEROLINK.md).

## See also

- [Privacy](Privacy.md)
- [Consent and voting](Consent-and-Voting.md)
- [Rewards](Rewards.md)
