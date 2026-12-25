# Stories

A **story** is a chain of events. How one chapter ends decides what comes next: salvage a wreck and scavengers come
for what is left; leave it alone and they strip it in peace. Stories turn up by themselves between ordinary events, and
every chapter pays its own [rewards](Rewards.md).

![The Stories tab of the Event Console](https://raw.githubusercontent.com/Neroland/neroevents/main/art/gallery/neroevents_gallery_13_story_console_screen.png)

## Wreckfall

The story most servers see first. It needs Neroland Core only, works alone and takes about 25 minutes.

1. **The Crash.** A [wreck](Event-Debris-Crash.md) comes down near players. Salvage it.
2. **Scavengers.** Two minutes later a [scavenger crew](Event-Scavenger-Raid.md) arrives for the rest. Drive them off.
   With NeroCreatures installed it can be a [pirate raid](Event-Pirate-Raid.md) instead.
3. **The Beacon.** Something in the wreck still sends. Hold its [Distress Beacon](Event-Distress-Beacon.md) for five
   minutes and repair it with a Field Repair Kit.
4. **The ending** depends on you:
   - the beacon held with at least half its health: **Rescue**, a heavy supply pod lands on the spot;
   - it only just held: **Answered**, a smaller pod;
   - the wreck was left alone, the scavengers won or the beacon fell: **Picked Clean**. The crew takes the wreck apart
     and leaves. Drive them off and something is still standing.

![A scavenger crew at a fresh wreck](https://raw.githubusercontent.com/Neroland/neroevents/main/art/gallery/neroevents_gallery_11_scavengers.png)

## All stories

| Story | Needs | What happens |
| --- | --- | --- |
| Wreckfall | Neroland Core | A wreck, scavengers, a beacon and one of three endings |
| Salvage Run | Neroland Core | A wreck; salvage it and a supply pod follows as thanks |
| Cinder Trail | NeroCreatures, two players, a space world | A pirate raid; beat it and what they ran from arrives: the [Cinder Tyrant](Event-World-Boss.md). Lose and a relief pod lands |
| Solar Wreck | Nerospace, a space world | A [solar storm](Event-Solar-Storm.md) knocks a satellite down; salvage it and a pod follows |
| Spoils of War | NeroFactions, four players | A [faction war](Event-Faction-War.md); a clear winner brings a heavy pod to the field, a draw brings a small one |
| Salvage Rush | NeroEconomy | A cargo wreck; save the cargo and prices drop, lose it and they rise |

A story whose mods are not installed never comes up.

## Following a story

- **On your screen:** a strip under the countdown shows the story, the chapter and one dot per chapter: green for one
  that went well, amber for fair, red for poor. Between chapters it counts down to the next one.
- **At a console:** the [Stories tab](Console.md#stories) shows every running story with its chapters.
- **In the companion app:** see [NeroLink app and notifications](NeroLink-Companion.md).

## Rules

- A story is picked like any other event, and voted on once, for the whole story, when the server uses votes. Later
  chapters never vote again. A story that can change blocks is never exempt from the vote.
- Every chapter still obeys [the switches and protection rules](Protection-and-Fair-Play.md). If a chapter cannot
  happen, the story uses another event for it or ends there.
- One story runs at a time (`maxConcurrentChains`), and it counts as one running event until it ends.
- Each story has a ceiling on what all its chapters may pay together, inside the server's daily budget.
- A story remembers how each chapter went, never who took part. It carries on after a restart.

Operators can list, preview, start and stop stories with [`/neroevents chain`](Commands.md). To write your own, see
[Writing your own events](Writing-Your-Own-Events.md#tell-a-story).

## See also

- [How events work](Events.md)
- [NeroQuests integration](NeroQuests-Integration.md): two quests count finished stories
