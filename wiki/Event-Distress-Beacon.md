# Distress Beacon

A beacon wakes near a wreck, and scavengers come to break it. Keep it standing until help answers. It is the third
chapter of [Wreckfall](Stories.md#wreckfall).

![A Distress Beacon under attack](https://raw.githubusercontent.com/Neroland/neroevents/main/art/gallery/neroevents_gallery_12_distress_beacon.png)

| | |
| --- | --- |
| Severity | **COMBAT** (red crossed blades) |
| Needs | Neroland Core only |
| Can damage | Players in the fight. One block is placed, the beacon, in a free spot, and taken away again at the end |
| Location | Shown: the console and your screen point the way |

## What to do

- **Hold it for five minutes.** The clock only runs while someone is there. The ring above the beacon and the line on
  your screen ("Beacon at 64%") show its health.
- **Fight the crews.** A new one comes every 45 seconds: three scavengers and one more for every player there.
  Cutters go for the beacon. See [who is in a crew](Event-Scavenger-Raid.md#the-crew).
- **Repair it.** Use a **Field Repair Kit** (a Neroland Core item) on the beacon to give back a fifth of its health.
  Repairing counts as taking part.

The beacon takes 200 blows. The more health it has left at the end, the better the story's ending: at least half brings
the heavy pod. If it falls, the event is lost. Players cannot mine an active beacon, and on Peaceful the event is
skipped.

## Your own beacon

A Distress Beacon is also a decoration. It never starts anything and calls nobody.

| | | |
| --- | --- | --- |
| Salvage Plating | Iron Ingot | Salvage Plating |
| | Salvage Conduit | |
| Salvage Plating | Salvage Core Fragment | Salvage Plating |

## Switches

- `eventsDisabled=distress_beacon` stops the event.
- Its health, repair, time and crews are in the event's data file: see
  [Writing your own events](Writing-Your-Own-Events.md).

Operators can start one with `/neroevents start neroevents:core/distress_beacon`.

## See also

- [Stories](Stories.md)
- [Rewards](Rewards.md)
