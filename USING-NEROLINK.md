# Using NeroLink with NeroEvents

NeroLink is the Neroland companion bridge: it lets a paired phone see a server's state and send a few
safe actions. Neroland Core owns the link API (`NeroLinkRegistry`); NeroEvents plugs into it as one
module, registered as the last step of start-up (since 0.12.0). Nothing in NeroEvents depends on NeroLink
being installed: without the bridge the module is registered and simply never asked. If registration
fails for any reason, one warning is logged and events work as before.

## Module

| | |
| --- | --- |
| Module id | `neroevents` |
| Schema version | `2` (`2` added the `chains` section in 0.19.0; nothing else changed) |
| Live topic | `neroevents.events` |
| Deep link | `nerolink://server/{server}/events/<instanceId>` |

Every section object carries `"schema_version": 2` and `"asOf"` (epoch milliseconds). All times are
epoch milliseconds; enum fields are names (`"HAZARD"`, `"ACTIVE"`), never numbers.

## Sections

World state is the same for everyone who asks. Only `me` is personal, and only to the player asking.

| Section | Who sees it | What it holds |
| --- | --- | --- |
| `schedule` | everyone | A short summary: "Live now", "Coming up" and "Recently", at most five lines each, with a headline such as "2 live · 1 coming up · next in 4 min". No personal data. |
| `events` | everyone | The live board: the server's effective consent mode, the running events (`active`) and the announced or voting ones (`upcoming`, soonest first). This is also the live topic's snapshot. |
| `active` | everyone | The running events. |
| `upcoming` | everyone | The announced and voting events. |
| `chains` | everyone | The stories running now, each with its chapter (since schema 2). Never a location, never a participant. |
| `history?limit=1..200` | everyone | The last events, newest first, as counts and totals and one plain sentence each (default 50). Never a location, never a participant. |
| `me` | the requester only | Your own reward rows (newest first, up to 50), your reward crate as counts (entries, stacks, items, XP — never item ids), your opt-out flag and retention days, your own vote on any open vote, the events you asked to be reminded about, and the running events you are taking part in (membership only, no share or rank). |
| `wiki` | everyone | This mod's wiki pages for in-app reading (`?page=<slug>` for one page). |

An event row holds: the event's random instance id and an 8-character short id, the definition and
payload type ids, category, severity, a title such as "Meteor Shower on Cindara", the what-to-do line,
the dimension and its place name, the phase and origin, start and end times, how many players take
part (a number), whether it is destructive, progress (`done` / `total`) when the event has one, the
vote as numbers (`yes`, `no`, quorum, closing time) while it is open, and the outcome when it is over.
A **location** (`x`, `y`, `z`) appears only for events whose definition makes their location public and
that have a public anchor; a raid or invasion target never has one, and the key is then absent.

### `chains`

`stories` is a list, at most as long as the live board. Texts are plain English sentences.

```json
{
  "schema_version": 2,
  "asOf": 1767225600000,
  "stories": [
    {
      "storyId": "0b0c7a52-3a0e-4a55-9a5c-0f5d1f1f8a11",
      "shortId": "0b0c7a52",
      "definition": "neroevents:core/wreckfall",
      "title": "Wreckfall",
      "summary": "A wreck comes down, and you are not the only ones who want it.",
      "dimension": "minecraft:overworld",
      "place": "the Overworld",
      "destructive": true,
      "state": "RUNNING",
      "chapter": {
        "number": 3,
        "total": 4,
        "title": "The Beacon",
        "intro": "Something in the wreck is still sending. Its beacon calls for help, and scavengers hear it too.",
        "ending": false
      },
      "finished": [
        { "score": 84, "band": "GOOD" },
        { "score": 62, "band": "FAIR" }
      ],
      "instanceId": "5f0c3c64-8f1b-4a54-8a43-0a1a7f9f3b52",
      "beacon": { "healthPercent": 64, "scavengers": 5 }
    }
  ]
}
```

| Field | Meaning |
| --- | --- |
| `state` | `RUNNING` while a chapter's event is live, `PAUSED` between two chapters |
| `chapter.total` | How many chapters this telling will have if it takes its longest way |
| `chapter.ending` | Whether this chapter is an ending |
| `finished` | The chapters behind, oldest first: `score` 0 to 100 and `band` `POOR`, `FAIR` or `GOOD` |
| `instanceId` | Only while `RUNNING`: the event's row in `active` |
| `nextAt` | Only while `PAUSED`: when the next chapter starts |
| `beacon` | Only during a holdout: `healthPercent` 0 to 100 and `scavengers`, how many are left |
| `raid` | Only during a scavenger raid: `wave`, `waves` and `scavengers` |

There is no message of its own for a story: refresh `chains` when a broadcast of an event arrives, and at `nextAt`.

## Actions

Three actions, each with its own switch, rate limit and duplicate protection. None of them moves the
world.

| Action | Fields | Rules |
| --- | --- | --- |
| `vote` | `instanceId`, `choice` (`"yes"` / `"no"`), `requestId` | Only while you are **online** in the game, only when the server's consent mode is `vote`, only while that event's vote is open. Voting again changes your vote. 10 per minute. |
| `claim_rewards` | `requestId` | Only while you are **online**: moves your own reward crate into your own inventory, exactly like `/neroevents claim`. An empty crate is an answer, not an error. 6 per minute. |
| `remind` | `instanceId`, `enabled` (default `true`), `requestId` | Works while you are offline. Asks for a "starts soon" notification for one event that has not started yet. At most 16 events at a time. 30 per minute. |

The app can **never** start, cancel, skip or reweight an event, change zones, or use the privacy
commands — those stay in the game.

Action results are the bridge's `data` object. A refused action answers a fixed sentence with the
bridge's error code (`VALIDATION`, `ACTION_DISABLED`, `PLAYER_OFFLINE_REQUIRED`); a rate-limited one
says `rate limited, retry in <s>s`. Repeating a `requestId` (up to 64 characters, remembered for 10
minutes) returns the first answer and applies nothing twice.

## Live topic

`neroevents.events` carries two kinds of message:

- **Broadcasts** (`type` = `ANNOUNCED`, `VOTING_OPENED`, `VOTE_CHANGED`, `VOTE_CLOSED`, `STARTED`,
  `PROGRESS`, `RESOLVED`, `CANCELLED`, `SKIPPED`, `DONE`): the event's ids, definition, phase, the
  number of players taking part, the vote as numbers while it is open and progress as numbers. They
  refresh an open app and never notify a phone. Vote and progress changes come at most once per event
  per second.
- **Notifications** (`type` = `REMINDER_SOON`, `REMINDER_STARTED`, `REMINDER_CALLED_OFF`, `REWARDED`):
  sent to one player only, with the event's instance id and a `_notify` object (`title`, `body`,
  `deepLink`).

## Notifications

Notifications are off until the player turns them on in the app (NeroLink's per-module switch for
NeroEvents). A player who has the app open gets the live update instead of a phone notification.

- **Event reminders** — a "starts soon" note (two minutes before the start by default) for events you
  asked about, a note when such an event starts or is called off, and a note when an event you took
  part in ends and you earned something.

Every notification is built from three things only: the event's name, the place and a timing phrase —
for example *"Meteor Shower on Cindara"* / *"Starts in 2 min."* — plus a link that opens that event. It
never contains another player's name or id, coordinates, how anyone voted, or what anyone earned. Each
event sends at most one notification per step to each player, and progress or vote changes never send
one. NeroEvents raises no stored alerts.

**Not in this build:** a "every server event" notification (a note whenever any event is announced,
starts or ends, for players who never asked). The bridge has one notification switch per module, so it
could not be offered separately from reminders; `linkPushAllEnabled` does not exist. Open apps still see
every event live through the broadcasts.

Which events you asked to be reminded about is kept in memory only, and forgotten when the event
starts, ends or is called off, when the server stops, and when your data is erased. NeroEvents stores
nothing new on disk for the link.

## Server switches

All in `config/neroevents.properties`.

| Key | Default | What it does |
| --- | --- | --- |
| `linkModuleEnabled` | `true` | Offer NeroEvents to the companion app at all (read at start-up). |
| `pushNotificationsEnabled` | `true` | `false` sends no notification about events to anyone; live rows in open apps still update. |
| `linkPushResolvedToContributors` | `true` | The "it ended and you earned something" note. |
| `linkActionVoteEnabled` | `true` | The `vote` action. |
| `linkActionClaimEnabled` | `true` | The `claim_rewards` action. |
| `linkActionRemindEnabled` | `true` | The `remind` action (turning it off also stops new reminders; existing ones still notify). |
| `linkRemindLeadTicks` | `2400` | How long before the start the "starts soon" note goes (200 to 72000 ticks). |
| `linkMaxRemindersPerPlayer` | `16` | Reminders one player may hold at once (1 to 16). |
| `linkHistoryDefaultLimit` | `50` | Rows in `history` when the app does not ask for a number (1 to 200). |
